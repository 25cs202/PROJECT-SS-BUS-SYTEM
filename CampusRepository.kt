package com.example.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CampusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing CampusBus.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                logIfFirestoreFailure(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    fun observeTrackedBuses(userId: String): Flow<List<TrackedBus>> =
        db.collection("users").document(userId).collection("trackedBuses")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TrackedBus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfFirestoreFailure(error, OperationType.LIST, "users/$userId/trackedBuses", userId)
                throw error
            }

    fun observeBuses(): Flow<List<Bus>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("buses")
                .whereEqualTo("campusId", CAMPUS_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Bus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.busNumber }
                }
                .catch { error ->
                    logIfFirestoreFailure(error, OperationType.LIST, "buses", uid)
                    throw error
                }
        )
    }

    fun observeStops(): Flow<List<BusStop>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stops")
                .whereEqualTo("campusId", CAMPUS_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BusStop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ it.routeId }, { it.orderIndex }))
                }
                .catch { error ->
                    logIfFirestoreFailure(error, OperationType.LIST, "stops", uid)
                    throw error
                }
        )
    }

    fun observeTrafficAlerts(): Flow<List<TrafficAlert>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("trafficAlerts")
                .whereEqualTo("campusId", CAMPUS_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TrafficAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfFirestoreFailure(error, OperationType.LIST, "trafficAlerts", uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        email: String,
        displayName: String
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "College Member" }.take(80)
            val safeEmail = email.trim().ifBlank { "member@college.edu" }.take(160)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "role" to MemberRole.STUDENT.name,
                    "alertsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfilePreferences(
        role: MemberRole,
        alertsEnabled: Boolean,
        preferredStopId: String?
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("role", role.name)
                put("alertsEnabled", alertsEnabled)
                put("updatedAt", FieldValue.serverTimestamp())
                if (!preferredStopId.isNullOrBlank()) {
                    put("preferredStopId", preferredStopId.take(64))
                }
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedCampusFleetIfEmpty(): Result<Boolean> {
        var path = "buses"
        return try {
            val uid = requireUserId()
            val existingBuses = db.collection("buses")
                .whereEqualTo("campusId", CAMPUS_ID)
                .get()
                .await()
            if (!existingBuses.isEmpty) {
                return Result.success(false)
            }

            val batch = db.batch()
            CampusSeedData.defaultStops(uid).forEach { stop ->
                val ref = db.collection("stops").document(stop.id)
                batch.set(ref, stop.toCreateMap(uid))
            }
            CampusSeedData.defaultBuses(uid).forEach { bus ->
                val ref = db.collection("buses").document(bus.id)
                batch.set(ref, bus.toCreateMap(uid))
            }
            CampusSeedData.defaultTrafficAlerts(uid).forEach { alert ->
                val ref = db.collection("trafficAlerts").document(alert.id)
                batch.set(ref, alert.toCreateMap(uid))
            }
            path = "batch(stops,buses,trafficAlerts)"
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushBusTelemetry(bus: Bus, liveGpsBroadcast: Boolean): Result<Unit> {
        var path = "buses/${bus.id}"
        return try {
            val uid = requireUserId()
            require(bus.id.isNotBlank()) { "Bus ID cannot be blank" }
            val docRef = db.collection("buses").document(bus.id)
            path = docRef.path
            val payload = mapOf(
                "latitude" to bus.latitude.coerceIn(-90.0, 90.0),
                "longitude" to bus.longitude.coerceIn(-180.0, 180.0),
                "speedKmh" to bus.speedKmh.coerceIn(0.0, 140.0),
                "heading" to ((bus.heading % 360.0) + 360.0) % 360.0,
                "currentStopIndex" to bus.currentStopIndex.coerceIn(0L, 50L),
                "status" to BusStatus.fromRaw(bus.status).name,
                "delayMinutes" to bus.delayMinutes.coerceIn(0L, 180L),
                "etaToCollegeMinutes" to bus.etaToCollegeMinutes.coerceIn(0L, 240L),
                "trafficWaitMinutes" to bus.trafficWaitMinutes.coerceIn(0L, 120L),
                "capacityPct" to bus.capacityPct.coerceIn(0L, 100L),
                "reachedCollege" to bus.reachedCollege,
                "stuckInTraffic" to bus.stuckInTraffic,
                "liveGpsBroadcast" to liveGpsBroadcast,
                "lastUpdatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStopCounts(stopId: String, crossed: Long, arriving: Long): Result<Unit> {
        var path = "stops/$stopId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("stops").document(stopId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "busesCrossedCount" to crossed.coerceIn(0L, 100L),
                    "busesArrivingCount" to arriving.coerceIn(0L, 100L),
                    "lastUpdatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTrackedBus(
        bus: Bus,
        currentlyTracked: Boolean,
        notifyStopId: String? = null
    ): Result<Unit> {
        var path = "users/unknown/trackedBuses/${bus.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("trackedBuses").document(bus.id)
            path = docRef.path
            if (currentlyTracked) {
                docRef.delete().await()
            } else {
                val payload = buildMap<String, Any> {
                    put("busNumber", bus.busNumber.take(24))
                    put("routeId", bus.routeId.take(40))
                    if (!notifyStopId.isNullOrBlank()) {
                        put("notifyStopId", notifyStopId.take(64))
                    }
                    put("trafficAlerts", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reportTrafficAlert(
        bus: Bus,
        stopName: String,
        severity: AlertSeverity,
        predictedDelayMinutes: Int,
        message: String
    ): Result<Unit> {
        var path = "trafficAlerts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("trafficAlerts").document()
            path = docRef.path
            val payload = mapOf(
                "campusId" to CAMPUS_ID,
                "busId" to bus.id.take(64),
                "busNumber" to bus.busNumber.take(24),
                "stopName" to stopName.trim().ifBlank { "Main Corridor" }.take(80),
                "severity" to severity.name,
                "predictedDelayMinutes" to predictedDelayMinutes.coerceIn(0, 180),
                "message" to message.trim().ifBlank { "Congestion detected on route." }.take(240),
                "latitude" to bus.latitude.coerceIn(-90.0, 90.0),
                "longitude" to bus.longitude.coerceIn(-180.0, 180.0),
                "active" to true,
                "reportedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveTrafficAlert(alertId: String): Result<Unit> {
        var path = "trafficAlerts/$alertId"
        return try {
            requireUserId()
            val docRef = db.collection("trafficAlerts").document(alertId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logIfFirestoreFailure(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    private fun Bus.toCreateMap(uid: String): Map<String, Any> = mapOf(
        "campusId" to campusId,
        "busNumber" to busNumber,
        "routeId" to routeId,
        "routeName" to routeName,
        "driverName" to driverName,
        "latitude" to latitude,
        "longitude" to longitude,
        "speedKmh" to speedKmh,
        "heading" to heading,
        "currentStopIndex" to currentStopIndex,
        "status" to status,
        "delayMinutes" to delayMinutes,
        "etaToCollegeMinutes" to etaToCollegeMinutes,
        "trafficWaitMinutes" to trafficWaitMinutes,
        "capacityPct" to capacityPct,
        "reachedCollege" to reachedCollege,
        "stuckInTraffic" to stuckInTraffic,
        "liveGpsBroadcast" to liveGpsBroadcast,
        "lastUpdatedByUid" to uid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun BusStop.toCreateMap(uid: String): Map<String, Any> = mapOf(
        "campusId" to campusId,
        "name" to name,
        "code" to code,
        "routeId" to routeId,
        "orderIndex" to orderIndex,
        "latitude" to latitude,
        "longitude" to longitude,
        "scheduledMinutesFromStart" to scheduledMinutesFromStart,
        "collegeGate" to collegeGate,
        "busesCrossedCount" to busesCrossedCount,
        "busesArrivingCount" to busesArrivingCount,
        "lastUpdatedByUid" to uid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun TrafficAlert.toCreateMap(uid: String): Map<String, Any> = mapOf(
        "campusId" to campusId,
        "busId" to busId,
        "busNumber" to busNumber,
        "stopName" to stopName,
        "severity" to severity,
        "predictedDelayMinutes" to predictedDelayMinutes,
        "message" to message,
        "latitude" to latitude,
        "longitude" to longitude,
        "active" to active,
        "reportedByUid" to uid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
