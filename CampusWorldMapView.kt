package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Bus
import com.example.data.BusStatus
import com.example.data.BusStop
import com.example.data.CAMPUS_LAT
import com.example.data.CAMPUS_LNG
import com.example.data.CampusSeedData
import com.example.data.TrafficAlert
import com.example.ui.MapCameraAction
import com.example.ui.MapCameraCommand
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Interactive Rapido-style OSMDroid World Map rendering:
 * - Full pan/zoom world map down to crisp campus streets
 * - Colored route corridor polylines (Route A blue, B emerald, C orange)
 * - Custom pill-shaped live bus markers with status dot and heading pointer
 * - Stop markers + highlighted Campus Main Gate marker
 * - Traffic jam pulsing ring markers
 * - Optional user GPS pin
 */
@Composable
fun CampusWorldMapView(
    buses: List<Bus>,
    stops: List<BusStop>,
    trafficAlerts: List<TrafficAlert>,
    selectedBusId: String?,
    activeRouteFilter: String?,
    myLat: Double?,
    myLng: Double?,
    cameraCommand: MapCameraCommand?,
    onCameraCommandConsumed: () -> Unit,
    onBusSelected: (Bus) -> Unit,
    onStopSelected: (BusStop) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
        }
        true
    }

    // Clean CartoDB Voyager light street map (Rapido-like clean modern look), with world zoom 2..19
    val voyagerSource = remember {
        object : OnlineTileSourceBase(
            "CartoVoyager",
            1, 19, 256, ".png",
            arrayOf(
                "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://c.basemaps.cartocdn.com/rastertiles/voyager/"
            )
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                return baseUrl +
                    MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    MapTileIndex.getX(pMapTileIndex) + "/" +
                    MapTileIndex.getY(pMapTileIndex) + mImageFilenameEnding
            }
        }
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(try { voyagerSource } catch (_: Exception) { TileSourceFactory.MAPNIK })
            setMultiTouchControls(true)
            setBuiltInZoomControls(false)
            isHorizontalMapRepetitionEnabled = true
            isVerticalMapRepetitionEnabled = false
            minZoomLevel = 2.0
            maxZoomLevel = 19.0
            controller.setZoom(13.2)
            controller.setCenter(GeoPoint(CAMPUS_LAT + 0.008, CAMPUS_LNG + 0.008))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { map ->
            map.overlays.clear()

            val visibleStops = if (activeRouteFilter == null) stops else stops.filter { it.routeId == activeRouteFilter }
            val visibleBuses = if (activeRouteFilter == null) buses else buses.filter { it.routeId == activeRouteFilter }

            // 1. Route Corridors
            val routesById = visibleStops.groupBy { it.routeId }
            routesById.forEach { (routeId, routeStops) ->
                val ordered = routeStops.sortedBy { it.orderIndex }
                if (ordered.size >= 2) {
                    val line = Polyline(map).apply {
                        setPoints(ordered.map { GeoPoint(it.latitude, it.longitude) })
                        outlinePaint.color = routeHexColor(routeId)
                        outlinePaint.strokeWidth = 11f
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                    }
                    map.overlays.add(line)
                }
            }

            // 2. Active Traffic Jam Highlights
            trafficAlerts.filter { it.active }.forEach { alert ->
                val jamMarker = Marker(map).apply {
                    position = GeoPoint(alert.latitude, alert.longitude)
                    title = "Traffic: ${alert.busNumber}"
                    snippet = "${alert.stopName} · Est. ${alert.predictedDelayMinutes}m wait"
                    icon = createTrafficBadgeDrawable(context, alert.predictedDelayMinutes.toInt())
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                map.overlays.add(jamMarker)
            }

            // 3. Stop Pins (single Campus Gate pin drawn on top)
            visibleStops.filter { !it.collegeGate }.forEach { stop ->
                val stopMarker = Marker(map).apply {
                    position = GeoPoint(stop.latitude, stop.longitude)
                    title = stop.name
                    snippet = "Code: ${stop.code}"
                    icon = createStopDotDrawable(context, routeHexColor(stop.routeId))
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    setOnMarkerClickListener { _, _ ->
                        onStopSelected(stop)
                        true
                    }
                }
                map.overlays.add(stopMarker)
            }

            // 4. Campus Main Gate Destination Pin
            val campusMarker = Marker(map).apply {
                position = GeoPoint(CAMPUS_LAT, CAMPUS_LNG)
                title = "College Campus Main Gate"
                snippet = "Destination for all routes"
                icon = createCampusGateDrawable(context)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(campusMarker)

            // 5. User GPS Location Pin
            if (myLat != null && myLng != null) {
                val meMarker = Marker(map).apply {
                    position = GeoPoint(myLat, myLng)
                    title = "Your Location"
                    icon = createUserLocationDrawable(context)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                map.overlays.add(meMarker)
            }

            // 6. Live Bus Markers (Rapido-style pill badges!)
            visibleBuses.forEach { bus ->
                val isSelected = bus.id == selectedBusId
                val busMarker = Marker(map).apply {
                    position = GeoPoint(bus.latitude, bus.longitude)
                    title = "${bus.busNumber} · ${bus.busStatus.label}"
                    snippet = if (bus.reachedCollege) {
                        "Reached College Campus"
                    } else {
                        "ETA ${bus.etaToCollegeMinutes}m · Delay +${bus.delayMinutes}m"
                    }
                    icon = createBusPillDrawable(context, bus, isSelected)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    setOnMarkerClickListener { _, _ ->
                        onBusSelected(bus)
                        true
                    }
                }
                map.overlays.add(busMarker)
            }

            // 7. Execute one-shot camera commands
            if (cameraCommand != null) {
                when (cameraCommand.action) {
                    MapCameraAction.CAMPUS -> {
                        map.controller.animateTo(GeoPoint(CAMPUS_LAT + 0.008, CAMPUS_LNG + 0.006), 13.3, 650L)
                    }
                    MapCameraAction.WORLD -> {
                        map.controller.animateTo(GeoPoint(20.0, 20.0), 2.4, 800L)
                    }
                    MapCameraAction.SELECTED_BUS -> {
                        if (cameraCommand.lat != null && cameraCommand.lng != null) {
                            map.controller.animateTo(GeoPoint(cameraCommand.lat, cameraCommand.lng), 15.2, 550L)
                        }
                    }
                    MapCameraAction.MY_LOCATION -> {
                        if (cameraCommand.lat != null && cameraCommand.lng != null) {
                            map.controller.animateTo(GeoPoint(cameraCommand.lat, cameraCommand.lng), 15.5, 550L)
                        }
                    }
                }
                onCameraCommandConsumed()
            }

            map.invalidate()
        }
    )
}

private fun routeHexColor(routeId: String): Int = when (routeId) {
    CampusSeedData.ROUTE_NORTH -> Color.parseColor("#2563EB")
    CampusSeedData.ROUTE_EAST -> Color.parseColor("#059669")
    CampusSeedData.ROUTE_SOUTH -> Color.parseColor("#EA580C")
    else -> Color.parseColor("#0D2137")
}

private fun createBusPillDrawable(context: Context, bus: Bus, isSelected: Boolean): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val w = (if (isSelected) 92 else 82) * density
    val h = (if (isSelected) 40 else 36) * density
    val bmp = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val bgColor = when {
        bus.stuckInTraffic -> Color.parseColor("#DC2626")
        bus.reachedCollege -> Color.parseColor("#059669")
        bus.busStatus == BusStatus.AT_STOP -> Color.parseColor("#0284C7")
        isSelected -> Color.parseColor("#FFB800")
        else -> Color.parseColor("#0D2137")
    }
    val fgColor = if (isSelected && !bus.stuckInTraffic && !bus.reachedCollege) {
        Color.parseColor("#0D2137")
    } else {
        Color.WHITE
    }

    // Shadow
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 15, 23, 42)
    }
    val pad = 3f * density
    canvas.drawRoundRect(RectF(pad, pad + 2 * density, w - pad, h - pad), h / 2, h / 2, shadowPaint)

    // Pill Body
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    val rect = RectF(pad, pad, w - pad, h - pad - 2 * density)
    canvas.drawRoundRect(rect, h / 2, h / 2, bodyPaint)

    // Border highlight
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (if (isSelected) 2.5f else 1.5f) * density
        color = if (isSelected) Color.parseColor("#0D2137") else Color.WHITE
    }
    canvas.drawRoundRect(rect, h / 2, h / 2, strokePaint)

    // Live indicator dot
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (bus.stuckInTraffic) Color.parseColor("#FEF08A")
        else if (bus.reachedCollege) Color.parseColor("#A7F3D0")
        else Color.parseColor("#FFB800")
    }
    val dotX = pad + 11f * density
    val dotY = rect.centerY()
    canvas.drawCircle(dotX, dotY, 4.2f * density, dotPaint)

    // Bus number label
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fgColor
        textSize = (if (isSelected) 12.5f else 11.5f) * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    val textY = rect.centerY() - ((textPaint.descent() + textPaint.ascent()) / 2)
    canvas.drawText(bus.busNumber, dotX + 8f * density, textY, textPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun createStopDotDrawable(context: Context, ringColor: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (16 * density).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val c = size / 2f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        color = ringColor
    }
    canvas.drawCircle(c, c, c - 2f * density, fill)
    canvas.drawCircle(c, c, c - 2.5f * density, ring)
    return BitmapDrawable(context.resources, bmp)
}

private fun createCampusGateDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val w = (98 * density).toInt()
    val h = (42 * density).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val pill = RectF(2f * density, 2f * density, w - 2f * density, h - 10f * density)
    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFB800") }
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.parseColor("#0D2137")
    }
    canvas.drawRoundRect(pill, 12f * density, 12f * density, bg)
    canvas.drawRoundRect(pill, 12f * density, 12f * density, border)

    val pointer = Path().apply {
        moveTo(w / 2f - 6f * density, pill.bottom - 1f)
        lineTo(w / 2f + 6f * density, pill.bottom - 1f)
        lineTo(w / 2f, h - 1f * density)
        close()
    }
    canvas.drawPath(pointer, bg)

    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D2137")
        textSize = 11f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textY = pill.centerY() - ((text.descent() + text.ascent()) / 2)
    canvas.drawText("COLLEGE", w / 2f, textY, text)
    return BitmapDrawable(context.resources, bmp)
}

private fun createTrafficBadgeDrawable(context: Context, waitMinutes: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (44 * density).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val c = size / 2f
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 220, 38, 38) }
    val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DC2626") }
    canvas.drawCircle(c, c, c, halo)
    canvas.drawCircle(c, c, c * 0.56f, core)
    val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 9.5f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val y = c - ((txt.descent() + txt.ascent()) / 2)
    canvas.drawText("${waitMinutes}m", c, y, txt)
    return BitmapDrawable(context.resources, bmp)
}

private fun createUserLocationDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (28 * density).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val c = size / 2f
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 2, 132, 199) }
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0284C7") }
    canvas.drawCircle(c, c, c, halo)
    canvas.drawCircle(c, c, c * 0.55f, white)
    canvas.drawCircle(c, c, c * 0.40f, blue)
    return BitmapDrawable(context.resources, bmp)
}
