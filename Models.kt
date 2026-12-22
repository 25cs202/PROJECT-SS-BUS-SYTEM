package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MemberRole(val label: String) {
    STUDENT("Student"),
    FACULTY("Faculty"),
    DRIVER("Driver");

    companion object {
        fun fromRaw(raw: String?): MemberRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class BusStatus(val label: String) {
    NOT_STARTED("Depot"),
    EN_ROUTE("En Route"),
    AT_STOP("At Stop"),
    TRAFFIC_JAM("Traffic Jam"),
    REACHED_COLLEGE("Reached");

    companion object {
        fun fromRaw(raw: String?): BusStatus =
            entries.firstOrNull { it.name == raw } ?: EN_ROUTE
    }
}

enum class AlertSeverity(val label: String) {
    LOW("Light"),
    MODERATE("Moderate"),
    SEVERE("Heavy");

    companion object {
        fun fromRaw(raw: String?): AlertSeverity =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = MemberRole.STUDENT.name,
    val preferredStopId: String = "",
    val alertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrackedBus(
    @DocumentId val id: String = "",
    val busNumber: String = "",
    val routeId: String = "",
    val notifyStopId: String = "",
    val trafficAlerts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Bus(
    @DocumentId val id: String = "",
    val campusId: String = CAMPUS_ID,
    val busNumber: String = "",
    val routeId: String = "",
    val routeName: String = "",
    val driverName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val heading: Double = 0.0,
    val currentStopIndex: Long = 0L,
    val status: String = BusStatus.EN_ROUTE.name,
    val delayMinutes: Long = 0L,
    val etaToCollegeMinutes: Long = 0L,
    val trafficWaitMinutes: Long = 0L,
    val capacityPct: Long = 45L,
    val reachedCollege: Boolean = false,
    val stuckInTraffic: Boolean = false,
    val liveGpsBroadcast: Boolean = false,
    val lastUpdatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val busStatus: BusStatus get() = BusStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class BusStop(
    @DocumentId val id: String = "",
    val campusId: String = CAMPUS_ID,
    val name: String = "",
    val code: String = "",
    val routeId: String = "",
    val orderIndex: Long = 0L,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val scheduledMinutesFromStart: Long = 0L,
    val collegeGate: Boolean = false,
    val busesCrossedCount: Long = 0L,
    val busesArrivingCount: Long = 0L,
    val lastUpdatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrafficAlert(
    @DocumentId val id: String = "",
    val campusId: String = CAMPUS_ID,
    val busId: String = "",
    val busNumber: String = "",
    val stopName: String = "",
    val severity: String = AlertSeverity.MODERATE.name,
    val predictedDelayMinutes: Long = 0L,
    val message: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val active: Boolean = true,
    val reportedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val alertSeverity: AlertSeverity get() = AlertSeverity.fromRaw(severity)
}

enum class StopPassState {
    CROSSED,
    AT_STOP,
    UPCOMING
}

data class StopTimelineItem(
    val stop: BusStop,
    val passState: StopPassState,
    val distanceKm: Double,
    val etaMinutes: Int,
    val delayMinutes: Int,
    val scheduledClockLabel: String,
    val estimatedClockLabel: String
)

data class StopAggregateStatus(
    val stop: BusStop,
    val busesCrossed: List<Bus>,
    val busesArriving: List<Bus>,
    val nextBusEtaMinutes: Int?
)

data class FleetSummary(
    val totalBuses: Int = 0,
    val reachedCollegeCount: Int = 0,
    val notReachedCount: Int = 0,
    val trafficJamCount: Int = 0,
    val avgDelayMinutes: Int = 0,
    val onTimeCount: Int = 0
)

const val CAMPUS_ID = "main_campus"
const val CAMPUS_LAT = 12.9716
const val CAMPUS_LNG = 77.5946
