package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Bus
import com.example.data.CampusSeedData
import com.example.ui.CampusUiState
import com.example.ui.components.BusStatusBadge
import com.example.ui.components.DelayChip
import com.example.ui.components.RouteBadge
import com.example.ui.components.routeColor
import com.example.ui.theme.StatusOnTime
import com.example.ui.theme.StatusTrafficJam
import com.example.ui.theme.StatusTrafficJamSoft
import com.example.ui.theme.TransitAmber
import com.example.ui.theme.TransitNavy
import com.example.ui.theme.TransitNavyLight
import kotlin.math.roundToInt

private enum class BusFilter(val label: String) {
    ALL("All"),
    TRACKED("Pinned"),
    REACHED("Reached"),
    NOT_REACHED("En Route"),
    TRAFFIC("Traffic Jam"),
    ROUTE_A("North A"),
    ROUTE_B("East B"),
    ROUTE_C("South C")
}

@Composable
fun BusesScreen(
    uiState: CampusUiState,
    onOpenBusTimeline: (Bus) -> Unit,
    onToggleTrack: (Bus) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(BusFilter.ALL) }

    val filteredBuses = remember(uiState.buses, uiState.trackedBusIds, query, filter) {
        uiState.buses.filter { bus ->
            val matchesQuery = query.isBlank() ||
                bus.busNumber.contains(query, ignoreCase = true) ||
                bus.routeName.contains(query, ignoreCase = true) ||
                bus.driverName.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                BusFilter.ALL -> true
                BusFilter.TRACKED -> bus.id in uiState.trackedBusIds
                BusFilter.REACHED -> bus.reachedCollege
                BusFilter.NOT_REACHED -> !bus.reachedCollege
                BusFilter.TRAFFIC -> bus.stuckInTraffic
                BusFilter.ROUTE_A -> bus.routeId == CampusSeedData.ROUTE_NORTH
                BusFilter.ROUTE_B -> bus.routeId == CampusSeedData.ROUTE_EAST
                BusFilter.ROUTE_C -> bus.routeId == CampusSeedData.ROUTE_SOUTH
            }
            matchesQuery && matchesFilter
        }
    }

    val summary = uiState.fleetSummary
    val arrivalRatio = if (summary.totalBuses > 0) {
        summary.reachedCollegeCount.toFloat() / summary.totalBuses.toFloat()
    } else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "College Fleet",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Live arrival counts, ETA predictions & delays",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            // College Arrival Summary Hero Card (Reached vs Not Reached)
            Surface(
                color = TransitNavy,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Reached College Campus",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${summary.reachedCollegeCount}",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = TransitAmber
                                )
                                Text(
                                    text = "/ ${summary.totalBuses} buses",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${summary.notReachedCount} not yet reached",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Avg delay +${summary.avgDelayMinutes}m · ${summary.onTimeCount} on time",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { arrivalRatio },
                        color = StatusOnTime,
                        trackColor = TransitNavyLight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search bus number, route, driver") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("buses_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BusFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TransitAmber,
                            selectedLabelColor = TransitNavy
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredBuses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsBus,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No buses match this filter",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Try switching back to All or clearing search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredBuses, key = { it.id }) { bus ->
                        val nextStop = remember(bus, uiState.stops) {
                            val routeStops = uiState.stops.filter { it.routeId == bus.routeId }.sortedBy { it.orderIndex }
                            if (bus.reachedCollege) routeStops.lastOrNull()
                            else routeStops.getOrNull((bus.currentStopIndex.toInt() + 1).coerceAtMost(routeStops.lastIndex))
                        }
                        BusListCard(
                            bus = bus,
                            nextStopName = nextStop?.name ?: "Campus Main Gate",
                            tracked = bus.id in uiState.trackedBusIds,
                            onClick = { onOpenBusTimeline(bus) },
                            onToggleTrack = { onToggleTrack(bus) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BusListCard(
    bus: Bus,
    nextStopName: String,
    tracked: Boolean,
    onClick: () -> Unit,
    onToggleTrack: () -> Unit
) {
    val accent = routeColor(bus.routeId)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("bus_card_${bus.busNumber}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (bus.reachedCollege) Icons.Rounded.CheckCircle else Icons.Rounded.DirectionsBus,
                        contentDescription = null,
                        tint = if (bus.reachedCollege) StatusOnTime else accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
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
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Stuck in traffic · Clear-out est. ${bus.trafficWaitMinutes} min",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = StatusTrafficJam
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (bus.reachedCollege) "Arrived at destination" else "Next: $nextStopName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (bus.reachedCollege) "Reached College Campus" else "ETA to College: ${bus.etaToCollegeMinutes} min",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (bus.reachedCollege) StatusOnTime else MaterialTheme.colorScheme.primary
                    )
                }
                DelayChip(bus.delayMinutes.toInt())
            }
        }
    }
}
