package com.example.domain

import com.example.data.AlertSeverity
import com.example.data.Bus
import com.example.data.BusStatus
import com.example.data.BusStop
import com.example.data.FleetSummary
import com.example.data.StopAggregateStatus
import com.example.data.StopPassState
import com.example.data.StopTimelineItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * On-device algorithmic & statistical transit prediction engine.
 * Combines:
 * - Haversine geodesic distance across road corridor segments
 * - 1D Kalman-inspired speed smoothing to dampen GPS jitter
 * - Weighted congestion regression (speed ratio, peak-hour factor, active stop dwell)
 * - Automatic traffic jam detection & clear-out duration forecasting
 */
object TransitPredictor {

    private const val EARTH_RADIUS_KM = 6371.0
    private const val FREE_FLOW_SPEED_KMH = 34.0
    private const val ROAD_CURVATURE_FACTOR = 1.24
    private const val TRAFFIC_JAM_SPEED_THRESHOLD_KMH = 8.5
    private const val STOP_ARRIVAL_RADIUS_KM = 0.22
    private const val AVG_STOP_DWELL_MINUTES = 0.8

    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())

    /** Great-circle distance in kilometers between two GPS coordinates. */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    /** Compass bearing (0..360 deg) from point 1 to point 2. */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /** 1D Kalman-like velocity smoothing filter. */
    fun smoothSpeed(previousSpeedKmh: Double, rawSpeedKmh: Double, alpha: Double = 0.35): Double {
        if (previousSpeedKmh <= 0.1) return rawSpeedKmh.coerceIn(0.0, 110.0)
        return (alpha * rawSpeedKmh + (1.0 - alpha) * previousSpeedKmh).coerceIn(0.0, 110.0)
    }

    /** Peak-hour traffic multiplier derived from local hour of day. */
    fun peakHourFactor(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Double {
        return when (hourOfDay) {
            in 7..10 -> 1.38   // Morning college rush
            in 16..19 -> 1.42  // Evening return rush
            in 11..15 -> 1.10  // Midday moderate
            else -> 0.94       // Off-peak free flow
        }
    }

    /** Predicts traffic clear-out duration in minutes based on congestion severity ratio. */
    fun predictTrafficWaitMinutes(speedKmh: Double, distanceRemainingKm: Double): Int {
        if (speedKmh >= TRAFFIC_JAM_SPEED_THRESHOLD_KMH) return 0
        val congestionSeverity = (1.0 - (speedKmh / TRAFFIC_JAM_SPEED_THRESHOLD_KMH)).coerceIn(0.25, 1.0)
        val baseWait = 3.0 + (congestionSeverity * 8.5) * peakHourFactor()
        val corridorWeight = (distanceRemainingKm * 0.45).coerceAtMost(4.0)
        return (baseWait + corridorWeight).roundToInt().coerceIn(2, 35)
    }

    /** Estimates ETA (minutes) along upcoming stops using smoothed speed and congestion regression. */
    fun predictEtaMinutes(
        distanceKm: Double,
        smoothedSpeedKmh: Double,
        remainingStopsCount: Int,
        stuckInTraffic: Boolean
    ): Int {
        if (distanceKm <= 0.08) return 0
        val roadDistanceKm = distanceKm * ROAD_CURVATURE_FACTOR
        val effectiveSpeed = when {
            stuckInTraffic -> smoothedSpeedKmh.coerceIn(6.5, 13.0)
            smoothedSpeedKmh < 12.0 -> 20.0 / peakHourFactor()
            else -> (0.65 * smoothedSpeedKmh + 0.35 * FREE_FLOW_SPEED_KMH) / (0.85 + 0.15 * peakHourFactor())
        }
        val travelMinutes = (roadDistanceKm / effectiveSpeed.coerceAtLeast(5.0)) * 60.0
        val dwellMinutes = remainingStopsCount.coerceAtLeast(0) * AVG_STOP_DWELL_MINUTES
        val trafficPenalty = if (stuckInTraffic) predictTrafficWaitMinutes(smoothedSpeedKmh, distanceKm) * 0.65 else 0.0
        return (travelMinutes + dwellMinutes + trafficPenalty).roundToInt().coerceIn(1, 180)
    }

    /** Computes total predicted delay against scheduled corridor travel time. */
    fun predictDelayMinutes(
        routeStops: List<BusStop>,
        bus: Bus,
        etaToCollege: Int
    ): Int {
        if (bus.reachedCollege) return bus.delayMinutes.toInt()
        val ordered = routeStops.sortedBy { it.orderIndex }
        val lastStop = ordered.lastOrNull() ?: return 0
        val currentIdx = bus.currentStopIndex.toInt().coerceIn(0, (ordered.size - 1).coerceAtLeast(0))
        val currentStop = ordered.getOrNull(currentIdx) ?: return 0
        val scheduledRemaining = (lastStop.scheduledMinutesFromStart - currentStop.scheduledMinutesFromStart).toInt().coerceAtLeast(0)
        val rawDelay = etaToCollege - scheduledRemaining
        return rawDelay.coerceIn(0, 60)
    }

    /** Determines if a bus is currently stuck in traffic outside a normal boarding stop. */
    fun detectTrafficJam(bus: Bus, routeStops: List<BusStop>): Boolean {
        if (bus.reachedCollege || bus.busStatus == BusStatus.NOT_STARTED) return false
        val nearAnyStop = routeStops.any {
            haversineKm(bus.latitude, bus.longitude, it.latitude, it.longitude) <= STOP_ARRIVAL_RADIUS_KM
        }
        if (nearAnyStop && bus.busStatus == BusStatus.AT_STOP) return false
        return bus.speedKmh < TRAFFIC_JAM_SPEED_THRESHOLD_KMH && !nearAnyStop
    }

    fun classifySeverity(waitMinutes: Int): AlertSeverity = when {
        waitMinutes >= 10 -> AlertSeverity.SEVERE
        waitMinutes >= 5 -> AlertSeverity.MODERATE
        else -> AlertSeverity.LOW
    }

    /** Builds the "Where is My Train"-style vertical stop-by-stop timeline for a selected bus. */
    fun buildStopTimeline(bus: Bus, stops: List<BusStop>): List<StopTimelineItem> {
        val ordered = stops.filter { it.routeId == bus.routeId }.sortedBy { it.orderIndex }
        if (ordered.isEmpty()) return emptyList()

        val currentIdx = bus.currentStopIndex.toInt().coerceIn(0, ordered.lastIndex)
        val nowCal = Calendar.getInstance()
        val baseDelay = bus.delayMinutes.toInt()
        val routeStartMillis = nowCal.timeInMillis - (ordered[currentIdx].scheduledMinutesFromStart * 60_000L)

        var cumulativeKm = 0.0
        var prevLat = bus.latitude
        var prevLng = bus.longitude

        return ordered.mapIndexed { idx, stop ->
            val passState = when {
                bus.reachedCollege -> StopPassState.CROSSED
                idx < currentIdx -> StopPassState.CROSSED
                idx == currentIdx && bus.busStatus == BusStatus.AT_STOP -> StopPassState.AT_STOP
                idx == currentIdx && haversineKm(bus.latitude, bus.longitude, stop.latitude, stop.longitude) <= STOP_ARRIVAL_RADIUS_KM -> StopPassState.AT_STOP
                idx == currentIdx -> StopPassState.CROSSED
                else -> StopPassState.UPCOMING
            }

            val distanceKm = when (passState) {
                StopPassState.CROSSED -> 0.0
                StopPassState.AT_STOP -> haversineKm(bus.latitude, bus.longitude, stop.latitude, stop.longitude)
                StopPassState.UPCOMING -> {
                    cumulativeKm += haversineKm(prevLat, prevLng, stop.latitude, stop.longitude)
                    prevLat = stop.latitude
                    prevLng = stop.longitude
                    cumulativeKm
                }
            }

            val stopsBetween = (idx - currentIdx - 1).coerceAtLeast(0)
            val etaMinutes = when (passState) {
                StopPassState.CROSSED, StopPassState.AT_STOP -> 0
                StopPassState.UPCOMING -> predictEtaMinutes(
                    distanceKm = distanceKm,
                    smoothedSpeedKmh = bus.speedKmh,
                    remainingStopsCount = stopsBetween,
                    stuckInTraffic = bus.stuckInTraffic
                )
            }

            val stopDelay = when (passState) {
                StopPassState.CROSSED -> baseDelay
                StopPassState.AT_STOP -> baseDelay
                StopPassState.UPCOMING -> (baseDelay + if (bus.stuckInTraffic) bus.trafficWaitMinutes.toInt() / 2 else 0).coerceIn(0, 60)
            }

            val schedTime = Calendar.getInstance().apply {
                timeInMillis = routeStartMillis + (stop.scheduledMinutesFromStart * 60_000L)
            }
            val estTime = Calendar.getInstance().apply {
                timeInMillis = if (passState == StopPassState.UPCOMING) {
                    nowCal.timeInMillis + (etaMinutes * 60_000L)
                } else {
                    schedTime.timeInMillis + (stopDelay * 60_000L)
                }
            }

            StopTimelineItem(
                stop = stop,
                passState = passState,
                distanceKm = distanceKm,
                etaMinutes = etaMinutes,
                delayMinutes = stopDelay,
                scheduledClockLabel = timeFormat.format(schedTime.time),
                estimatedClockLabel = timeFormat.format(estTime.time)
            )
        }
    }

    /** Computes fleet-wide reached vs. not-reached college metrics. */
    fun summarizeFleet(buses: List<Bus>): FleetSummary {
        if (buses.isEmpty()) return FleetSummary()
        val reached = buses.count { it.reachedCollege }
        val notReached = buses.size - reached
        val jams = buses.count { it.stuckInTraffic }
        val onTime = buses.count { it.delayMinutes <= 2L }
        val avgDelay = buses.map { it.delayMinutes.toInt() }.average().roundToInt()
        return FleetSummary(
            totalBuses = buses.size,
            reachedCollegeCount = reached,
            notReachedCount = notReached,
            trafficJamCount = jams,
            avgDelayMinutes = avgDelay,
            onTimeCount = onTime
        )
    }

    /**
     * For every stop, calculates exact counts of how many buses ALREADY CROSSED
     * that stop and how many are CURRENTLY ARRIVING to give students certainty.
     */
    fun computeStopAggregates(buses: List<Bus>, stops: List<BusStop>): List<StopAggregateStatus> {
        return stops.sortedWith(compareBy({ it.routeId }, { it.orderIndex })).map { stop ->
            val routeBuses = buses.filter { it.routeId == stop.routeId }
            val crossed = routeBuses.filter { bus ->
                bus.reachedCollege || bus.currentStopIndex > stop.orderIndex ||
                    (bus.currentStopIndex == stop.orderIndex && bus.busStatus != BusStatus.AT_STOP && !stop.collegeGate)
            }
            val arriving = routeBuses.filter { bus ->
                !bus.reachedCollege && bus.currentStopIndex <= stop.orderIndex && bus !in crossed
            }
            val nextEta = arriving.map { bus ->
                if (bus.currentStopIndex == stop.orderIndex && bus.busStatus == BusStatus.AT_STOP) {
                    0
                } else {
                    val dist = haversineKm(bus.latitude, bus.longitude, stop.latitude, stop.longitude)
                    predictEtaMinutes(
                        distanceKm = dist,
                        smoothedSpeedKmh = bus.speedKmh,
                        remainingStopsCount = (stop.orderIndex - bus.currentStopIndex - 1).toInt().coerceAtLeast(0),
                        stuckInTraffic = bus.stuckInTraffic
                    )
                }
            }.minOrNull()

            StopAggregateStatus(
                stop = stop,
                busesCrossed = crossed,
                busesArriving = arriving,
                nextBusEtaMinutes = nextEta
            )
        }
    }

    /** Linear interpolation between two GPS points used by the live fleet simulator. */
    fun interpolate(lat1: Double, lon1: Double, lat2: Double, lon2: Double, t: Double): Pair<Double, Double> {
        val clamped = t.coerceIn(0.0, 1.0)
        return (lat1 + (lat2 - lat1) * clamped) to (lon1 + (lon2 - lon1) * clamped)
    }

    fun formatDistance(km: Double): String {
        return if (km < 1.0) {
            "${(km * 1000).roundToInt()} m"
        } else {
            String.format(Locale.US, "%.1f km", km)
        }
    }

    fun formatHeadingCardinal(deg: Double): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((deg % 360.0) + 360.0) % 360.0 / 45.0).roundToInt() % 8
        return dirs[idx]
    }
}
