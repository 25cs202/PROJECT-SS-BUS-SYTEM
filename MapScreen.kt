package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.Bus
import com.example.data.BusStop
import com.example.data.CampusSeedData
import com.example.ui.CampusUiState
import com.example.ui.components.BusStatusBadge
import com.example.ui.components.CampusWorldMapView
import com.example.ui.components.DelayChip
import com.example.ui.components.RouteBadge
import com.example.ui.theme.StatusOnTime
import com.example.ui.theme.StatusTrafficJam
import com.example.ui.theme.StatusTrafficJamSoft
import com.example.ui.theme.TransitAmber
import com.example.ui.theme.TransitNavy
import com.google.android.gms.location.LocationServices
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    uiState: CampusUiState,
    onSelectBus: (Bus?) -> Unit,
    onOpenTimeline: (Bus) -> Unit,
    onOpenStopsTab: () -> Unit,
    onToggleTrack: (Bus) -> Unit,
    onFilterRoute: (String?) -> Unit,
    onFocusCampus: () -> Unit,
    onZoomWorld: () -> Unit,
    onToggleSim: () -> Unit,
    onSyncNow: () -> Unit,
    onMyLocationFound: (Double, Double) -> Unit,
    onCameraConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedBus = uiState.buses.firstOrNull { it.id == uiState.selectedBusId }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onMyLocationFound(loc.latitude, loc.longitude)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetchCurrentLocation()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Real Interactive OSMDroid World Map
        CampusWorldMapView(
            buses = uiState.buses,
            stops = uiState.stops,
            trafficAlerts = uiState.trafficAlerts,
            selectedBusId = uiState.selectedBusId,
            activeRouteFilter = uiState.activeRouteFilter,
            myLat = uiState.myLat,
            myLng = uiState.myLng,
            cameraCommand = uiState.cameraCommand,
            onCameraCommandConsumed = onCameraConsumed,
            onBusSelected = { onSelectBus(it) },
            onStopSelected = { onOpenStopsTab() },
            modifier = Modifier.fillMaxSize()
        )

        // Floating Top Overlay: Live Fleet Status Pill Bar + Route Filter Chips
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = TransitNavy.copy(alpha = 0.94f),
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TransitAmber),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsBus,
                                contentDescription = stringResource(R.string.cd_app_logo),
                                tint = TransitNavy,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "CampusBus Live",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = if (uiState.liveSimRunning) "Real-time GPS & ML ETA" else "Telemetry paused",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TopCountChip(
                            label = "Reached",
                            count = uiState.fleetSummary.reachedCollegeCount,
                            color = StatusOnTime
                        )
                        TopCountChip(
                            label = "Active",
                            count = uiState.fleetSummary.notReachedCount,
                            color = TransitAmber
                        )
                        if (uiState.fleetSummary.trafficJamCount > 0) {
                            TopCountChip(
                                label = "Jam",
                                count = uiState.fleetSummary.trafficJamCount,
                                color = StatusTrafficJam
                            )
                        }
                    }
                }
            }

            // Route Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MapRouteChip("All Routes", uiState.activeRouteFilter == null) { onFilterRoute(null) }
                MapRouteChip("North A", uiState.activeRouteFilter == CampusSeedData.ROUTE_NORTH) {
                    onFilterRoute(CampusSeedData.ROUTE_NORTH)
                }
                MapRouteChip("East B", uiState.activeRouteFilter == CampusSeedData.ROUTE_EAST) {
                    onFilterRoute(CampusSeedData.ROUTE_EAST)
                }
                MapRouteChip("South C", uiState.activeRouteFilter == CampusSeedData.ROUTE_SOUTH) {
                    onFilterRoute(CampusSeedData.ROUTE_SOUTH)
                }
            }
        }

        // Right-Side Floating Rapido-Style Map Controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MapFloatingButton(
                icon = Icons.Rounded.CenterFocusStrong,
                contentDescription = stringResource(R.string.cd_center_campus),
                onClick = onFocusCampus,
                testTag = "map_focus_campus_button"
            )
            MapFloatingButton(
                icon = Icons.Rounded.Public,
                contentDescription = stringResource(R.string.cd_zoom_world),
                onClick = onZoomWorld,
                testTag = "map_zoom_world_button"
            )
            MapFloatingButton(
                icon = Icons.Rounded.MyLocation,
                contentDescription = stringResource(R.string.cd_my_location),
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        fetchCurrentLocation()
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    }
                },
                testTag = "map_my_location_button"
            )
            MapFloatingButton(
                icon = if (uiState.liveSimRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (uiState.liveSimRunning) "Pause live simulation" else "Resume live simulation",
                containerColor = if (uiState.liveSimRunning) TransitAmber else MaterialTheme.colorScheme.surface,
                contentColor = if (uiState.liveSimRunning) TransitNavy else MaterialTheme.colorScheme.onSurface,
                onClick = onToggleSim,
                testTag = "map_toggle_sim_button"
            )
            MapFloatingButton(
                icon = Icons.Rounded.Sync,
                contentDescription = stringResource(R.string.cd_refresh),
                onClick = onSyncNow,
                testTag = "map_sync_button"
            )
        }

        // Bottom Selected Bus Preview Card OR Compact Quick-Pick Strip
        AnimatedVisibility(
            visible = selectedBus != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            selectedBus?.let { bus ->
                SelectedBusMapCard(
                    bus = bus,
                    tracked = bus.id in uiState.trackedBusIds,
                    onClose = { onSelectBus(null) },
                    onToggleTrack = { onToggleTrack(bus) },
                    onOpenTimeline = { onOpenTimeline(bus) }
                )
            }
        }

        AnimatedVisibility(
            visible = selectedBus == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            QuickBusSelectorStrip(
                buses = uiState.buses.filter { uiState.activeRouteFilter == null || it.routeId == uiState.activeRouteFilter },
                onPickBus = { onSelectBus(it) }
            )
        }
    }
}

@Composable
private fun TopCountChip(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun MapRouteChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            selectedContainerColor = TransitAmber,
            selectedLabelColor = TransitNavy
        ),
        border = null
    )
}

@Composable
private fun MapFloatingButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 5.dp,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun QuickBusSelectorStrip(
    buses: List<Bus>,
    onPickBus: (Bus) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        buses.forEach { bus ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 5.dp,
                modifier = Modifier
                    .clickable { onPickBus(bus) }
                    .testTag("map_bus_chip_${bus.busNumber}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    bus.stuckInTraffic -> StatusTrafficJam
                                    bus.reachedCollege -> StatusOnTime
                                    else -> TransitAmber
                                }
                            )
                    )
                    Column {
                        Text(
                            text = bus.busNumber,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = when {
                                bus.reachedCollege -> "At College"
                                bus.stuckInTraffic -> "Jam · ${bus.trafficWaitMinutes}m"
                                else -> "ETA ${bus.etaToCollegeMinutes}m"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (bus.stuckInTraffic) StatusTrafficJam else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedBusMapCard(
    bus: Bus,
    tracked: Boolean,
    onClose: () -> Unit,
    onToggleTrack: () -> Unit,
    onOpenTimeline: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = bus.busNumber,
                            style = MaterialTheme.typography.titleLarge
                        )
                        RouteBadge(bus.routeId, compact = true)
                        BusStatusBadge(bus.busStatus)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${bus.routeName} · ${bus.speedKmh.roundToInt()} km/h",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleTrack) {
                    Icon(
                        imageVector = if (tracked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (tracked) stringResource(R.string.cd_unpin_bus) else stringResource(R.string.cd_pin_bus),
                        tint = if (tracked) TransitAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            if (bus.stuckInTraffic) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = StatusTrafficJamSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Traffic,
                            contentDescription = null,
                            tint = StatusTrafficJam,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Traffic jam predicted wait: ${bus.trafficWaitMinutes} min",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = StatusTrafficJam
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (bus.reachedCollege) "Reached College" else "ETA ${bus.etaToCollegeMinutes} min",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (bus.reachedCollege) StatusOnTime else MaterialTheme.colorScheme.primary
                    )
                    DelayChip(bus.delayMinutes.toInt())
                }
                Button(
                    onClick = onOpenTimeline,
                    colors = ButtonDefaults.buttonColors(containerColor = TransitNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("map_open_timeline_button")
                ) {
                    Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Live Stops")
                }
            }
        }
    }
}
