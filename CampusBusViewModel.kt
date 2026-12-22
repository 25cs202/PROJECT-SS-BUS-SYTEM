package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlertSeverity
import com.example.data.Bus
import com.example.data.BusStatus
import com.example.data.BusStop
import com.example.data.CampusRepository
import com.example.data.CampusSeedData
import com.example.data.FleetSummary
import com.example.data.MemberRole
import com.example.data.StopAggregateStatus
import com.example.data.StopTimelineItem
import com.example.data.TrackedBus
import com.example.data.TrafficAlert
import com.example.data.UserProfile
import com.example.domain.TransitPredictor
import com.example.notifications.TrafficNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MapCameraAction {
    CAMPUS, WORLD, SELECTED_BUS, MY_LOCATION
}

data class MapCameraCommand(
    val id: Long,
    val action: MapCameraAction,
    val lat: Double? = null,
    val lng: Double? = null
)

data class CampusUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val infoBanner: String? = null,
    val userProfile: UserProfile? = null,
    val buses: List<Bus> = emptyList(),
    val stops: List<BusStop> = emptyList(),
    val trackedBusIds: Set<String> = emptySet(),
    val trafficAlerts: List<TrafficAlert> = emptyList(),
    val fleetSummary: FleetSummary = FleetSummary(),
    val stopAggregates: List<StopAggregateStatus> = emptyList(),
    val selectedBusId: String? = null,
    val selectedBusTimeline: List<StopTimelineItem> = emptyList(),
    val activeRouteFilter: String? = null, // null = all
    val liveSimRunning: Boolean = true,
    val driverBroadcastBusId: String? = null,
    val myLat: Double? = null,
    val myLng: Double? = null,
    val cameraCommand: MapCameraCommand? = null,
    val lastSyncedMillis: Long = 0L
)

class CampusBusViewModel(
    private val repository: CampusRepository,
    private val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
    private val appContext: Context
) : ViewModel() {

    private val _localBuses = MutableStateFlow<List<Bus>>(emptyList())
    private val _selectedBusId = MutableStateFlow<String?>(null)
    private val _activeRouteFilter = MutableStateFlow<String?>(null)
    private val _liveSimRunning = MutableStateFlow(true)
    private val _driverBroadcastBusId = MutableStateFlow<String?>(null)
    private val _myLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    private val _cameraCommand = MutableStateFlow<MapCameraCommand?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _infoBanner = MutableStateFlow<String?>(null)
    private val _lastSyncedMillis = MutableStateFlow(0L)

    // In-memory simulation progress per bus to glide smoothly between road waypoints
    private val simProgress = mutableMapOf<String, Double>()
    private val notifiedJamBusIds = mutableSetOf<String>()
    private var lastCloudSyncAt = 0L
    private var commandCounter = 0L

    private val remoteProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { err -> handleStreamError("profile", err); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val remoteTracked: StateFlow<List<TrackedBus>> = repository.observeTrackedBuses(currentUserId)
        .catch { err -> handleStreamError("trackedBuses", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val remoteStops: StateFlow<List<BusStop>> = repository.observeStops()
        .catch { err -> handleStreamError("stops", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val remoteAlerts: StateFlow<List<TrafficAlert>> = repository.observeTrafficAlerts()
        .catch { err -> handleStreamError("trafficAlerts", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isLoading: StateFlow<Boolean> = _localBuses.asStateFlow()
        .let { flow ->
            combine(flow, remoteStops) { b, s -> b.isEmpty() && s.isEmpty() }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)
        }

    val uiState: StateFlow<CampusUiState> = combine(
        combine(remoteProfile, remoteTracked, _localBuses, remoteStops, remoteAlerts) {
                profile, tracked, buses, stops, alerts ->
            Quintuple(profile, tracked, buses, stops, alerts)
        },
        combine(_selectedBusId, _activeRouteFilter, _liveSimRunning, _driverBroadcastBusId, _myLocation) {
                selId, filter, simRunning, broadcastId, loc ->
            Quintuple(selId, filter, simRunning, broadcastId, loc)
        },
        combine(_cameraCommand, _errorMessage, _infoBanner, _lastSyncedMillis) {
                cam, err, info, synced ->
            Quadruple(cam, err, info, synced)
        }
    ) { core, controls, meta ->
        val (profile, tracked, buses, stops, alerts) = core
        val (selId, routeFilter, simRunning, broadcastId, loc) = controls
        val (cam, err, info, synced) = meta

        val resolvedBuses = if (buses.isNotEmpty()) buses else CampusSeedData.defaultBuses(currentUserId)
        val resolvedStops = if (stops.isNotEmpty()) stops else CampusSeedData.defaultStops(currentUserId)
        val selectedBus = resolvedBuses.firstOrNull { it.id == selId }
        val timeline = selectedBus?.let { TransitPredictor.buildStopTimeline(it, resolvedStops) } ?: emptyList()

        CampusUiState(
            isLoading = buses.isEmpty() && err == null,
            errorMessage = err,
            infoBanner = info,
            userProfile = profile,
            buses = resolvedBuses,
            stops = resolvedStops,
            trackedBusIds = tracked.map { it.id }.toSet(),
            trafficAlerts = alerts,
            fleetSummary = TransitPredictor.summarizeFleet(resolvedBuses),
            stopAggregates = TransitPredictor.computeStopAggregates(resolvedBuses, resolvedStops),
            selectedBusId = selId,
            selectedBusTimeline = timeline,
            activeRouteFilter = routeFilter,
            liveSimRunning = simRunning,
            driverBroadcastBusId = broadcastId,
            myLat = loc?.first,
            myLng = loc?.second,
            cameraCommand = cam,
            lastSyncedMillis = synced
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CampusUiState()
    )

    init {
        bootstrapCampusSession()
        observeRemoteBuses()
        startLiveTelemetryLoop()
    }

    private fun bootstrapCampusSession() {
        viewModelScope.launch {
            val profileResult = repository.ensureUserProfile(userEmail, userDisplayName)
            profileResult.onFailure {
                _errorMessage.value = "Could not sync your college profile. Check your connection."
            }
            val seedResult = repository.seedCampusFleetIfEmpty()
            seedResult.onSuccess { seeded ->
                if (seeded) {
                    _infoBanner.value = "Live college fleet initialized and synced."
                }
            }.onFailure { err ->
                Log.w(TAG, "Fleet seed skipped or failed: ${err.message}")
            }
        }
    }

    private fun observeRemoteBuses() {
        viewModelScope.launch {
            repository.observeBuses()
                .catch { err ->
                    handleStreamError("buses", err)
                    if (_localBuses.value.isEmpty()) {
                        _localBuses.value = CampusSeedData.defaultBuses(currentUserId)
                    }
                }
                .collect { remote ->
                    if (remote.isNotEmpty()) {
                        val currentLocal = _localBuses.value
                        val merged = if (currentLocal.isEmpty() || !_liveSimRunning.value) {
                            remote
                        } else {
                            // Prefer real GPS-broadcasted buses from cloud, keep smooth local sim ticks otherwise
                            remote.map { cloudBus ->
                                val local = currentLocal.firstOrNull { it.id == cloudBus.id }
                                if (cloudBus.liveGpsBroadcast || local == null || cloudBus.id == _driverBroadcastBusId.value) {
                                    cloudBus
                                } else {
                                    local
                                }
                            }
                        }
                        _localBuses.value = merged
                        _lastSyncedMillis.value = System.currentTimeMillis()
                    }
                }
        }
    }

    private fun startLiveTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(2400L)
                if (!_liveSimRunning.value) continue
                val currentBuses = _localBuses.value
                val stops = remoteStops.value.ifEmpty { CampusSeedData.defaultStops(currentUserId) }
                if (currentBuses.isEmpty() || stops.isEmpty()) continue

                val broadcastId = _driverBroadcastBusId.value
                val updated = currentBuses.map { bus ->
                    if (bus.id == broadcastId || bus.liveGpsBroadcast || bus.reachedCollege) {
                        bus
                    } else {
                        advanceBusSimulation(bus, stops)
                    }
                }
                _localBuses.value = updated

                // Fire local traffic jam notification once per newly detected jam
                if (remoteProfile.value?.alertsEnabled != false) {
                    updated.forEach { bus ->
                        if (bus.stuckInTraffic && notifiedJamBusIds.add(bus.id)) {
                            val nearest = stops
                                .filter { it.routeId == bus.routeId }
                                .minByOrNull { TransitPredictor.haversineKm(bus.latitude, bus.longitude, it.latitude, it.longitude) }
                            TrafficNotificationHelper.showTrafficAlert(
                                context = appContext,
                                notificationId = bus.id.hashCode(),
                                busNumber = bus.busNumber,
                                stopName = nearest?.name ?: bus.routeName,
                                predictedWaitMinutes = bus.trafficWaitMinutes.toInt().coerceAtLeast(3)
                            )
                        } else if (!bus.stuckInTraffic) {
                            notifiedJamBusIds.remove(bus.id)
                        }
                    }
                }

                // Throttle cloud writes (~45s) so real-time shared state stays fresh without burning quota
                val now = System.currentTimeMillis()
                if (now - lastCloudSyncAt > 45_000L && broadcastId == null) {
                    lastCloudSyncAt = now
                    val movingSample = updated.firstOrNull { !it.reachedCollege }
                    if (movingSample != null) {
                        repository.pushBusTelemetry(movingSample, liveGpsBroadcast = false)
                    }
                }
            }
        }
    }

    private fun advanceBusSimulation(bus: Bus, allStops: List<BusStop>): Bus {
        val routeStops = allStops.filter { it.routeId == bus.routeId }.sortedBy { it.orderIndex }
        if (routeStops.size < 2) return bus

        var idx = bus.currentStopIndex.toInt().coerceIn(0, routeStops.lastIndex)
        if (idx >= routeStops.lastIndex) {
            return bus.copy(
                latitude = routeStops.last().latitude,
                longitude = routeStops.last().longitude,
                speedKmh = 0.0,
                status = BusStatus.REACHED_COLLEGE.name,
                etaToCollegeMinutes = 0,
                trafficWaitMinutes = 0,
                reachedCollege = true,
                stuckInTraffic = false
            )
        }

        val currentStop = routeStops[idx]
        val nextStop = routeStops[idx + 1]
        val currentProgress = simProgress.getOrPut(bus.id) {
            val segLen = TransitPredictor.haversineKm(currentStop.latitude, currentStop.longitude, nextStop.latitude, nextStop.longitude).coerceAtLeast(0.05)
            val distFromCurr = TransitPredictor.haversineKm(currentStop.latitude, currentStop.longitude, bus.latitude, bus.longitude)
            (distFromCurr / segLen).coerceIn(0.0, 0.95)
        }

        // CB-03 intentionally fluctuates slowly near Trinity Circle to showcase live traffic jam prediction
        val isCongestedZone = bus.id == "bus_cb03" && idx == 2 && currentProgress < 0.72
        val rawSpeed = when {
            isCongestedZone -> 4.0 + (Math.random() * 2.5)
            bus.id == "bus_cb04" && idx == 0 && currentProgress < 0.08 -> 12.0
            else -> 27.0 + (Math.random() * 11.0)
        }
        val smoothedSpeed = TransitPredictor.smoothSpeed(bus.speedKmh, rawSpeed)
        val stepFraction = if (isCongestedZone) 0.015 else 0.055
        val nextProgress = currentProgress + stepFraction

        return if (nextProgress >= 1.0) {
            idx += 1
            simProgress[bus.id] = 0.0
            val arrivedAtGate = idx >= routeStops.lastIndex
            val stopPos = routeStops[idx]
            bus.copy(
                latitude = stopPos.latitude,
                longitude = stopPos.longitude,
                speedKmh = if (arrivedAtGate) 0.0 else 0.0,
                currentStopIndex = idx.toLong(),
                status = if (arrivedAtGate) BusStatus.REACHED_COLLEGE.name else BusStatus.AT_STOP.name,
                etaToCollegeMinutes = if (arrivedAtGate) 0L else bus.etaToCollegeMinutes,
                trafficWaitMinutes = 0L,
                reachedCollege = arrivedAtGate,
                stuckInTraffic = false
            )
        } else {
            simProgress[bus.id] = nextProgress
            val (newLat, newLng) = TransitPredictor.interpolate(
                currentStop.latitude, currentStop.longitude,
                nextStop.latitude, nextStop.longitude,
                nextProgress
            )
            val heading = TransitPredictor.bearingDegrees(bus.latitude, bus.longitude, newLat, newLng)
            val distToGate = computeRemainingRouteDistanceKm(newLat, newLng, routeStops, idx + 1)
            val candidate = bus.copy(
                latitude = newLat,
                longitude = newLng,
                speedKmh = smoothedSpeed,
                heading = heading
            )
            val stuck = TransitPredictor.detectTrafficJam(candidate, routeStops) || isCongestedZone
            val waitMin = if (stuck) TransitPredictor.predictTrafficWaitMinutes(smoothedSpeed, distToGate) else 0
            val etaGate = TransitPredictor.predictEtaMinutes(
                distanceKm = distToGate,
                smoothedSpeedKmh = smoothedSpeed,
                remainingStopsCount = (routeStops.lastIndex - (idx + 1)).coerceAtLeast(0),
                stuckInTraffic = stuck
            )
            val delayMin = TransitPredictor.predictDelayMinutes(routeStops, candidate, etaGate)
            val status = when {
                stuck -> BusStatus.TRAFFIC_JAM
                nextProgress < 0.06 -> BusStatus.AT_STOP
                else -> BusStatus.EN_ROUTE
            }
            candidate.copy(
                status = status.name,
                etaToCollegeMinutes = etaGate.toLong(),
                delayMinutes = delayMin.toLong(),
                trafficWaitMinutes = waitMin.toLong(),
                stuckInTraffic = stuck
            )
        }
    }

    private fun computeRemainingRouteDistanceKm(
        lat: Double,
        lng: Double,
        orderedStops: List<BusStop>,
        nextStopIdx: Int
    ): Double {
        if (nextStopIdx >= orderedStops.size) return 0.0
        var total = TransitPredictor.haversineKm(lat, lng, orderedStops[nextStopIdx].latitude, orderedStops[nextStopIdx].longitude)
        for (i in nextStopIdx until orderedStops.lastIndex) {
            val a = orderedStops[i]
            val b = orderedStops[i + 1]
            total += TransitPredictor.haversineKm(a.latitude, a.longitude, b.latitude, b.longitude)
        }
        return total
    }

    // --- UI Actions ---

    fun selectBus(busId: String?) {
        _selectedBusId.value = busId
        if (busId != null) {
            val bus = _localBuses.value.firstOrNull { it.id == busId }
            if (bus != null) {
                issueCameraCommand(MapCameraAction.SELECTED_BUS, bus.latitude, bus.longitude)
            }
        }
    }

    fun setRouteFilter(routeId: String?) {
        _activeRouteFilter.value = routeId
    }

    fun toggleLiveSimulation() {
        _liveSimRunning.update { !it }
        _infoBanner.value = if (_liveSimRunning.value) "Live telemetry resumed." else "Live telemetry paused."
    }

    fun focusCampus() = issueCameraCommand(MapCameraAction.CAMPUS)

    fun zoomOutToWorld() = issueCameraCommand(MapCameraAction.WORLD)

    fun updateMyLocation(lat: Double, lng: Double, centerOnMe: Boolean = false) {
        _myLocation.value = lat to lng
        if (centerOnMe) {
            issueCameraCommand(MapCameraAction.MY_LOCATION, lat, lng)
        }
    }

    fun syncFleetNow() {
        viewModelScope.launch {
            val sample = _localBuses.value.filter { !it.reachedCollege }.take(2)
            sample.forEach { bus ->
                repository.pushBusTelemetry(bus, liveGpsBroadcast = bus.id == _driverBroadcastBusId.value)
            }
            _lastSyncedMillis.value = System.currentTimeMillis()
            _infoBanner.value = "Synced live fleet telemetry to cloud."
        }
    }

    fun toggleTrackBus(bus: Bus) {
        val currentlyTracked = remoteTracked.value.any { it.id == bus.id }
        viewModelScope.launch {
            val res = repository.toggleTrackedBus(bus, currentlyTracked)
            res.onSuccess {
                _infoBanner.value = if (currentlyTracked) {
                    "Removed ${bus.busNumber} from tracked buses."
                } else {
                    "Tracking ${bus.busNumber} with traffic alerts."
                }
            }.onFailure {
                _errorMessage.value = "Could not update tracked buses."
            }
        }
    }

    fun reportTrafficAlert(
        bus: Bus,
        stopName: String,
        severity: AlertSeverity,
        predictedDelayMinutes: Int,
        message: String
    ) {
        viewModelScope.launch {
            val res = repository.reportTrafficAlert(bus, stopName, severity, predictedDelayMinutes, message)
            res.onSuccess {
                val updatedBus = bus.copy(
                    status = BusStatus.TRAFFIC_JAM.name,
                    stuckInTraffic = true,
                    trafficWaitMinutes = predictedDelayMinutes.toLong(),
                    delayMinutes = (bus.delayMinutes + predictedDelayMinutes / 2).coerceAtMost(90L)
                )
                _localBuses.update { list -> list.map { if (it.id == bus.id) updatedBus else it } }
                repository.pushBusTelemetry(updatedBus, liveGpsBroadcast = bus.id == _driverBroadcastBusId.value)
                TrafficNotificationHelper.showTrafficAlert(
                    context = appContext,
                    notificationId = bus.id.hashCode() + 17,
                    busNumber = bus.busNumber,
                    stopName = stopName,
                    predictedWaitMinutes = predictedDelayMinutes
                )
                _infoBanner.value = "Traffic alert broadcast for ${bus.busNumber}."
            }.onFailure {
                _errorMessage.value = "Failed to broadcast traffic alert."
            }
        }
    }

    fun resolveTrafficAlert(alertId: String) {
        viewModelScope.launch {
            val res = repository.resolveTrafficAlert(alertId)
            res.onSuccess {
                _infoBanner.value = "Marked traffic alert as cleared."
            }.onFailure {
                _errorMessage.value = "Failed to update traffic alert."
            }
        }
    }

    fun updateProfilePreferences(role: MemberRole, alertsEnabled: Boolean, preferredStopId: String?) {
        viewModelScope.launch {
            val res = repository.updateUserProfilePreferences(role, alertsEnabled, preferredStopId)
            res.onSuccess {
                _infoBanner.value = "Preferences saved."
            }.onFailure {
                _errorMessage.value = "Could not save profile preferences."
            }
        }
    }

    fun startDriverBroadcast(busId: String) {
        _driverBroadcastBusId.value = busId
        _infoBanner.value = "Broadcasting live device GPS for selected bus."
    }

    fun stopDriverBroadcast() {
        val activeId = _driverBroadcastBusId.value
        _driverBroadcastBusId.value = null
        if (activeId != null) {
            val bus = _localBuses.value.firstOrNull { it.id == activeId }
            if (bus != null) {
                viewModelScope.launch {
                    repository.pushBusTelemetry(bus, liveGpsBroadcast = false)
                }
            }
        }
        _infoBanner.value = "Stopped live GPS broadcast."
    }

    fun onDriverGpsFix(lat: Double, lng: Double, speedMps: Float, bearing: Float) {
        _myLocation.value = lat to lng
        val busId = _driverBroadcastBusId.value ?: return
        val current = _localBuses.value.firstOrNull { it.id == busId } ?: return
        val stops = remoteStops.value.filter { it.routeId == current.routeId }.sortedBy { it.orderIndex }
        val speedKmh = TransitPredictor.smoothSpeed(current.speedKmh, (speedMps * 3.6).toDouble())
        val gate = stops.lastOrNull()
        val distToGate = if (gate != null) TransitPredictor.haversineKm(lat, lng, gate.latitude, gate.longitude) else 0.0
        val reached = distToGate < 0.15
        val stuck = TransitPredictor.detectTrafficJam(current.copy(latitude = lat, longitude = lng, speedKmh = speedKmh), stops)
        val waitMin = if (stuck) TransitPredictor.predictTrafficWaitMinutes(speedKmh, distToGate) else 0
        val etaGate = if (reached) 0 else TransitPredictor.predictEtaMinutes(distToGate, speedKmh, 1, stuck)
        val updated = current.copy(
            latitude = lat,
            longitude = lng,
            speedKmh = speedKmh,
            heading = if (bearing > 0f) bearing.toDouble() else current.heading,
            etaToCollegeMinutes = etaGate.toLong(),
            trafficWaitMinutes = waitMin.toLong(),
            reachedCollege = reached,
            stuckInTraffic = stuck,
            liveGpsBroadcast = true,
            status = when {
                reached -> BusStatus.REACHED_COLLEGE.name
                stuck -> BusStatus.TRAFFIC_JAM.name
                else -> BusStatus.EN_ROUTE.name
            }
        )
        _localBuses.update { list -> list.map { if (it.id == busId) updated else it } }
        viewModelScope.launch {
            repository.pushBusTelemetry(updated, liveGpsBroadcast = true)
        }
    }

    fun resetFleetToDemoStart() {
        viewModelScope.launch {
            val defaults = CampusSeedData.defaultBuses(currentUserId)
            simProgress.clear()
            _localBuses.value = defaults
            defaults.forEach { bus ->
                repository.pushBusTelemetry(bus, liveGpsBroadcast = false)
            }
            _infoBanner.value = "Fleet positions reset."
        }
    }

    fun clearError() { _errorMessage.value = null }
    fun clearInfo() { _infoBanner.value = null }
    fun consumeCameraCommand() { _cameraCommand.value = null }

    private fun issueCameraCommand(action: MapCameraAction, lat: Double? = null, lng: Double? = null) {
        commandCounter += 1L
        _cameraCommand.value = MapCameraCommand(commandCounter, action, lat, lng)
    }

    private fun handleStreamError(streamName: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error on $streamName: ${root.message}")
        _errorMessage.value = root.localizedMessage ?: "Connection interrupted while syncing $streamName."
    }

    private data class Quintuple<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private companion object {
        const val TAG = "CampusBusVM"
    }
}
