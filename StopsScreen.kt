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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Bus
import com.example.data.CampusSeedData
import com.example.data.StopAggregateStatus
import com.example.ui.CampusUiState
import com.example.ui.components.RouteBadge
import com.example.ui.components.routeColor
import com.example.ui.theme.StatusAtStop
import com.example.ui.theme.StatusAtStopSoft
import com.example.ui.theme.StatusOnTime
import com.example.ui.theme.StatusOnTimeSoft
import com.example.ui.theme.TransitAmber
import com.example.ui.theme.TransitNavy

@Composable
fun StopsScreen(
    uiState: CampusUiState,
    onSelectBus: (Bus) -> Unit,
    modifier: Modifier = Modifier
) {
    var routeFilter by remember { mutableStateOf<String?>(null) }

    val filteredStops = remember(uiState.stopAggregates, routeFilter) {
        if (routeFilter == null) uiState.stopAggregates
        else uiState.stopAggregates.filter { it.stop.routeId == routeFilter }
    }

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
                text = "Stop Certainty Board",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "See exactly how many buses crossed vs arriving at each stop",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    null to "All Stops",
                    CampusSeedData.ROUTE_NORTH to "North A",
                    CampusSeedData.ROUTE_EAST to "East B",
                    CampusSeedData.ROUTE_SOUTH to "South C"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = routeFilter == id,
                        onClick = { routeFilter = id },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TransitAmber,
                            selectedLabelColor = TransitNavy
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filteredStops, key = { it.stop.id }) { agg ->
                    StopCertaintyCard(
                        aggregate = agg,
                        onTapBus = onSelectBus
                    )
                }
            }
        }
    }
}

@Composable
private fun StopCertaintyCard(
    aggregate: StopAggregateStatus,
    onTapBus: (Bus) -> Unit
) {
    val stop = aggregate.stop
    val accent = routeColor(stop.routeId)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stop_card_${stop.code}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (stop.collegeGate) TransitAmber.copy(alpha = 0.25f) else accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (stop.collegeGate) Icons.Rounded.School else Icons.Rounded.Place,
                        contentDescription = null,
                        tint = if (stop.collegeGate) TransitNavy else accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stop.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stop.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RouteBadge(stop.routeId, compact = false)
                        if (stop.collegeGate) {
                            Text(
                                text = "Final Gate",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TransitNavy
                            )
                        }
                    }
                }
                if (aggregate.nextBusEtaMinutes != null) {
                    Surface(
                        color = StatusAtStopSoft,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (aggregate.nextBusEtaMinutes == 0) "Here" else "Next ${aggregate.nextBusEtaMinutes}m",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = StatusAtStop,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Side-by-side Crossed vs Arriving Certainty Counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = StatusOnTimeSoft.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusOnTime, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${aggregate.busesCrossed.size} Crossed",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = StatusOnTime
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (aggregate.busesCrossed.isEmpty()) {
                            Text(
                                text = "None passed yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                aggregate.busesCrossed.forEach { bus ->
                                    BusMiniChip(bus.busNumber, StatusOnTime) { onTapBus(bus) }
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = StatusAtStopSoft.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.DirectionsBus, contentDescription = null, tint = StatusAtStop, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${aggregate.busesArriving.size} Arriving",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = StatusAtStop
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (aggregate.busesArriving.isEmpty()) {
                            Text(
                                text = "All passed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                aggregate.busesArriving.forEach { bus ->
                                    BusMiniChip(bus.busNumber, StatusAtStop) { onTapBus(bus) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusMiniChip(label: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = tint,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}
