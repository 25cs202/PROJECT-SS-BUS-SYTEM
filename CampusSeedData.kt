package com.example.data

/**
 * Default college corridors, stops, buses, and active traffic alert seeded into Firestore
 * on first campus initialization so all signed-in college members immediately share a live fleet.
 */
object CampusSeedData {

    const val ROUTE_NORTH = "route_a"
    const val ROUTE_EAST = "route_b"
    const val ROUTE_SOUTH = "route_c"

    fun routeDisplayName(routeId: String): String = when (routeId) {
        ROUTE_NORTH -> "North Express"
        ROUTE_EAST -> "East Metro Link"
        ROUTE_SOUTH -> "South City Line"
        else -> "Campus Loop"
    }

    fun routeShortLabel(routeId: String): String = when (routeId) {
        ROUTE_NORTH -> "A"
        ROUTE_EAST -> "B"
        ROUTE_SOUTH -> "C"
        else -> "L"
    }

    fun defaultStops(ownerUid: String): List<BusStop> = listOf(
        // Route A — North Express
        BusStop(
            id = "stop_a0", campusId = CAMPUS_ID, name = "Hebbal Depot", code = "HBL",
            routeId = ROUTE_NORTH, orderIndex = 0, latitude = 13.0358, longitude = 77.5970,
            scheduledMinutesFromStart = 0, collegeGate = false, busesCrossedCount = 2, busesArrivingCount = 0,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_a1", campusId = CAMPUS_ID, name = "Mekhri Circle", code = "MKC",
            routeId = ROUTE_NORTH, orderIndex = 1, latitude = 13.0127, longitude = 77.5844,
            scheduledMinutesFromStart = 9, collegeGate = false, busesCrossedCount = 2, busesArrivingCount = 0,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_a2", campusId = CAMPUS_ID, name = "Vasanth Nagar", code = "VSN",
            routeId = ROUTE_NORTH, orderIndex = 2, latitude = 12.9906, longitude = 77.5891,
            scheduledMinutesFromStart = 17, collegeGate = false, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_a3", campusId = CAMPUS_ID, name = "Vidhana Gate", code = "VDG",
            routeId = ROUTE_NORTH, orderIndex = 3, latitude = 12.9794, longitude = 77.5906,
            scheduledMinutesFromStart = 23, collegeGate = false, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_a4", campusId = CAMPUS_ID, name = "Campus Main Gate", code = "CMG",
            routeId = ROUTE_NORTH, orderIndex = 4, latitude = CAMPUS_LAT, longitude = CAMPUS_LNG,
            scheduledMinutesFromStart = 28, collegeGate = true, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),

        // Route B — East Metro Link
        BusStop(
            id = "stop_b0", campusId = CAMPUS_ID, name = "Indiranagar Metro", code = "IND",
            routeId = ROUTE_EAST, orderIndex = 0, latitude = 12.9784, longitude = 77.6408,
            scheduledMinutesFromStart = 0, collegeGate = false, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_b1", campusId = CAMPUS_ID, name = "Domlur Flyover", code = "DML",
            routeId = ROUTE_EAST, orderIndex = 1, latitude = 12.9609, longitude = 77.6387,
            scheduledMinutesFromStart = 8, collegeGate = false, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_b2", campusId = CAMPUS_ID, name = "Halasuru Lake", code = "HLR",
            routeId = ROUTE_EAST, orderIndex = 2, latitude = 12.9817, longitude = 77.6205,
            scheduledMinutesFromStart = 15, collegeGate = false, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_b3", campusId = CAMPUS_ID, name = "Trinity Circle", code = "TRC",
            routeId = ROUTE_EAST, orderIndex = 3, latitude = 12.9730, longitude = 77.6170,
            scheduledMinutesFromStart = 21, collegeGate = false, busesCrossedCount = 0, busesArrivingCount = 2,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_b4", campusId = CAMPUS_ID, name = "Campus Main Gate", code = "CMG",
            routeId = ROUTE_EAST, orderIndex = 4, latitude = CAMPUS_LAT, longitude = CAMPUS_LNG,
            scheduledMinutesFromStart = 27, collegeGate = true, busesCrossedCount = 0, busesArrivingCount = 2,
            lastUpdatedByUid = ownerUid
        ),

        // Route C — South City Line
        BusStop(
            id = "stop_c0", campusId = CAMPUS_ID, name = "Jayanagar 4th", code = "JYN",
            routeId = ROUTE_SOUTH, orderIndex = 0, latitude = 12.9299, longitude = 77.5824,
            scheduledMinutesFromStart = 0, collegeGate = false, busesCrossedCount = 2, busesArrivingCount = 0,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_c1", campusId = CAMPUS_ID, name = "Lalbagh West", code = "LBW",
            routeId = ROUTE_SOUTH, orderIndex = 1, latitude = 12.9488, longitude = 77.5800,
            scheduledMinutesFromStart = 9, collegeGate = false, busesCrossedCount = 2, busesArrivingCount = 0,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_c2", campusId = CAMPUS_ID, name = "Shantinagar Hub", code = "STN",
            routeId = ROUTE_SOUTH, orderIndex = 2, latitude = 12.9569, longitude = 77.5980,
            scheduledMinutesFromStart = 16, collegeGate = false, busesCrossedCount = 2, busesArrivingCount = 0,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_c3", campusId = CAMPUS_ID, name = "Richmond Circle", code = "RMC",
            routeId = ROUTE_SOUTH, orderIndex = 3, latitude = 12.9660, longitude = 77.5992,
            scheduledMinutesFromStart = 22, collegeGate = false, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        ),
        BusStop(
            id = "stop_c4", campusId = CAMPUS_ID, name = "Campus Main Gate", code = "CMG",
            routeId = ROUTE_SOUTH, orderIndex = 4, latitude = CAMPUS_LAT, longitude = CAMPUS_LNG,
            scheduledMinutesFromStart = 26, collegeGate = true, busesCrossedCount = 1, busesArrivingCount = 1,
            lastUpdatedByUid = ownerUid
        )
    )

    fun defaultBuses(ownerUid: String): List<Bus> = listOf(
        Bus(
            id = "bus_cb01", campusId = CAMPUS_ID, busNumber = "CB-01",
            routeId = ROUTE_NORTH, routeName = "North Express", driverName = "R. Kumar",
            latitude = 12.9852, longitude = 77.5898, speedKmh = 33.4, heading = 172.0,
            currentStopIndex = 2, status = BusStatus.EN_ROUTE.name,
            delayMinutes = 1, etaToCollegeMinutes = 7, trafficWaitMinutes = 0,
            capacityPct = 68, reachedCollege = false, stuckInTraffic = false,
            liveGpsBroadcast = false, lastUpdatedByUid = ownerUid
        ),
        Bus(
            id = "bus_cb02", campusId = CAMPUS_ID, busNumber = "CB-02",
            routeId = ROUTE_NORTH, routeName = "North Express", driverName = "S. Nair",
            latitude = CAMPUS_LAT, longitude = CAMPUS_LNG, speedKmh = 0.0, heading = 90.0,
            currentStopIndex = 4, status = BusStatus.REACHED_COLLEGE.name,
            delayMinutes = 0, etaToCollegeMinutes = 0, trafficWaitMinutes = 0,
            capacityPct = 0, reachedCollege = true, stuckInTraffic = false,
            liveGpsBroadcast = false, lastUpdatedByUid = ownerUid
        ),
        Bus(
            id = "bus_cb03", campusId = CAMPUS_ID, busNumber = "CB-03",
            routeId = ROUTE_EAST, routeName = "East Metro Link", driverName = "A. Verma",
            latitude = 12.9768, longitude = 77.6186, speedKmh = 4.2, heading = 212.0,
            currentStopIndex = 2, status = BusStatus.TRAFFIC_JAM.name,
            delayMinutes = 9, etaToCollegeMinutes = 16, trafficWaitMinutes = 7,
            capacityPct = 86, reachedCollege = false, stuckInTraffic = true,
            liveGpsBroadcast = false, lastUpdatedByUid = ownerUid
        ),
        Bus(
            id = "bus_cb04", campusId = CAMPUS_ID, busNumber = "CB-04",
            routeId = ROUTE_EAST, routeName = "East Metro Link", driverName = "M. Joseph",
            latitude = 12.9784, longitude = 77.6408, speedKmh = 0.0, heading = 188.0,
            currentStopIndex = 0, status = BusStatus.AT_STOP.name,
            delayMinutes = 2, etaToCollegeMinutes = 29, trafficWaitMinutes = 0,
            capacityPct = 42, reachedCollege = false, stuckInTraffic = false,
            liveGpsBroadcast = false, lastUpdatedByUid = ownerUid
        ),
        Bus(
            id = "bus_cb05", campusId = CAMPUS_ID, busNumber = "CB-05",
            routeId = ROUTE_SOUTH, routeName = "South City Line", driverName = "K. Reddy",
            latitude = 12.9614, longitude = 77.5986, speedKmh = 28.5, heading = 8.0,
            currentStopIndex = 2, status = BusStatus.EN_ROUTE.name,
            delayMinutes = 2, etaToCollegeMinutes = 6, trafficWaitMinutes = 0,
            capacityPct = 74, reachedCollege = false, stuckInTraffic = false,
            liveGpsBroadcast = false, lastUpdatedByUid = ownerUid
        ),
        Bus(
            id = "bus_cb06", campusId = CAMPUS_ID, busNumber = "CB-06",
            routeId = ROUTE_SOUTH, routeName = "South City Line", driverName = "P. Deshmukh",
            latitude = CAMPUS_LAT + 0.0005, longitude = CAMPUS_LNG - 0.0006, speedKmh = 0.0, heading = 270.0,
            currentStopIndex = 4, status = BusStatus.REACHED_COLLEGE.name,
            delayMinutes = 1, etaToCollegeMinutes = 0, trafficWaitMinutes = 0,
            capacityPct = 0, reachedCollege = true, stuckInTraffic = false,
            liveGpsBroadcast = false, lastUpdatedByUid = ownerUid
        )
    )

    fun defaultTrafficAlerts(ownerUid: String): List<TrafficAlert> = listOf(
        TrafficAlert(
            id = "alert_trinity_cb03",
            campusId = CAMPUS_ID,
            busId = "bus_cb03",
            busNumber = "CB-03",
            stopName = "Trinity Circle",
            severity = AlertSeverity.MODERATE.name,
            predictedDelayMinutes = 7,
            message = "Slow junction near Trinity Circle signal. Estimated clear-out in 7 min.",
            latitude = 12.9768,
            longitude = 77.6186,
            active = true,
            reportedByUid = ownerUid
        )
    )
}
