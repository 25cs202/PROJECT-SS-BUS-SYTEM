package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AlertSeverity
import com.example.data.Bus
import com.example.data.BusStatus
import com.example.data.BusStop
import com.example.data.CampusSeedData
import com.example.ui.theme.RouteEastColor
import com.example.ui.theme.RouteNorthColor
import com.example.ui.theme.RouteSouthColor
import com.example.ui.theme.StatusAtStop
import com.example.ui.theme.StatusAtStopSoft
import com.example.ui.theme.StatusDelayed
import com.example.ui.theme.StatusDelayedSoft
import com.example.ui.theme.StatusOnTime
import com.example.ui.theme.StatusOnTimeSoft
import com.example.ui.theme.StatusTrafficJam
import com.example.ui.theme.StatusTrafficJamSoft
import com.example.ui.theme.TransitNavy
import kotlin.math.roundToInt

fun routeColor(routeId: String): Color = when (routeId) {
    CampusSeedData.ROUTE_NORTH -> RouteNorthColor
    CampusSeedData.ROUTE_EAST -> RouteEastColor
    CampusSeedData.ROUTE_SOUTH -> RouteSouthColor
    else -> TransitNavy
}

@Composable
fun BusStatusBadge(status: BusStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        BusStatus.REACHED_COLLEGE -> Triple(StatusOnTimeSoft, StatusOnTime, Icons.Rounded.CheckCircle)
        BusStatus.TRAFFIC_JAM -> Triple(StatusTrafficJamSoft, StatusTrafficJam, Icons.Rounded.Traffic)
        BusStatus.AT_STOP -> Triple(StatusAtStopSoft, StatusAtStop, Icons.Rounded.DirectionsBus)
        BusStatus.EN_ROUTE -> Triple(StatusOnTimeSoft, StatusOnTime, Icons.Rounded.DirectionsBus)
        BusStatus.NOT_STARTED -> Triple(StatusDelayedSoft, StatusDelayed, Icons.Rounded.Schedule)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg
            )
        }
    }
}

@Composable
fun DelayChip(delayMinutes: Int, modifier: Modifier = Modifier) {
    val isOnTime = delayMinutes <= 1
    val isHeavy = delayMinutes >= 6
    val bg = when {
        isHeavy -> StatusTrafficJamSoft
        isOnTime -> StatusOnTimeSoft
        else -> StatusDelayedSoft
    }
    val fg = when {
        isHeavy -> StatusTrafficJam
        isOnTime -> StatusOnTime
        else -> StatusDelayed
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = if (isOnTime) "On time" else "+${delayMinutes}m delay",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun RouteBadge(routeId: String, compact: Boolean = false, modifier: Modifier = Modifier) {
    val color = routeColor(routeId)
    val label = if (compact) CampusSeedData.routeShortLabel(routeId) else CampusSeedData.routeDisplayName(routeId)
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportTrafficDialog(
    buses: List<Bus>,
    stops: List<BusStop>,
    preselectedBus: Bus? = null,
    onDismiss: () -> Unit,
    onSubmit: (Bus, String, AlertSeverity, Int, String) -> Unit
) {
    var selectedBus by remember { mutableStateOf(preselectedBus ?: buses.firstOrNull { !it.reachedCollege } ?: buses.firstOrNull()) }
    var busMenuExpanded by remember { mutableStateOf(false) }
    var severity by remember { mutableStateOf(AlertSeverity.MODERATE) }
    var waitMinutes by remember { mutableFloatStateOf(7f) }
    val defaultStop = remember(selectedBus, stops) {
        val bus = selectedBus
        if (bus != null) {
            stops.filter { it.routeId == bus.routeId }
                .getOrNull(bus.currentStopIndex.toInt().coerceAtLeast(0))?.name ?: "Main Corridor"
        } else "Main Corridor"
    }
    var landmarkText by remember(defaultStop) { mutableStateOf(defaultStop) }
    var noteText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = StatusTrafficJam
            )
        },
        title = {
            Text(
                text = "Report Traffic Jam",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (buses.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = busMenuExpanded,
                        onExpandedChange = { busMenuExpanded = !busMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedBus?.let { "${it.busNumber} · ${it.routeName}" } ?: "Select bus",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Affected Bus") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = busMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = busMenuExpanded,
                            onDismissRequest = { busMenuExpanded = false }
                        ) {
                            buses.forEach { bus ->
                                DropdownMenuItem(
                                    text = { Text("${bus.busNumber} · ${bus.routeName}") },
                                    onClick = {
                                        selectedBus = bus
                                        busMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = landmarkText,
                    onValueChange = { landmarkText = it },
                    label = { Text("Nearest Stop / Junction") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Severity",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AlertSeverity.entries.forEach { option ->
                        FilterChip(
                            selected = severity == option,
                            onClick = { severity = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StatusTrafficJamSoft,
                                selectedLabelColor = StatusTrafficJam
                            )
                        )
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Predicted Clear Wait",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${waitMinutes.roundToInt()} min",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusTrafficJam
                        )
                    }
                    Slider(
                        value = waitMinutes,
                        onValueChange = { waitMinutes = it },
                        valueRange = 2f..30f,
                        steps = 27
                    )
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Optional Note") },
                    placeholder = { Text("Signal stuck, road repair, heavy rain...") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bus = selectedBus ?: return@Button
                    val message = noteText.trim().ifBlank {
                        "${severity.label} traffic near $landmarkText. Estimated clear-out in ${waitMinutes.roundToInt()} min."
                    }
                    onSubmit(bus, landmarkText.trim().ifBlank { bus.routeName }, severity, waitMinutes.roundToInt(), message)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = StatusTrafficJam),
                enabled = selectedBus != null,
                modifier = Modifier.testTag("submit_traffic_alert_button")
            ) {
                Text("Broadcast Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    accent: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
