package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Bus
import com.example.data.StopPassState
import com.example.data.StopTimelineItem
import com.example.domain.TransitPredictor
import com.example.ui.theme.StatusAtStop
import com.example.ui.theme.StatusDelayed
import com.example.ui.theme.StatusDelayedSoft
import com.example.ui.theme.StatusOnTime
import com.example.ui.theme.StatusOnTimeSoft
import com.example.ui.theme.StatusTrafficJam
import com.example.ui.theme.StatusTrafficJamSoft
import com.example.ui.theme.TransitAmber
import com.example.ui.theme.TransitNavy
import kotlin.math.roundToInt

/**
 * "Where is My Train"-inspired vertical stop-by-stop timeline sheet for a selected bus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusTimelineBottomSheet(
    bus: Bus,
    timeline: List<StopTimelineItem>,
    tracked: Boolean,
    onDismiss: () -> Unit,
    onToggleTrack: () -> Unit,
    onLocateOnMap: () -> Unit,
    onReportTraffic: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val corridorColor = routeColor(bus.routeId)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(corridorColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsBus,
                        contentDescription = null,
                        tint = corridorColor,
                        modifier = Modifier.size(26.dp)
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
                            style = MaterialTheme.typography.headlineSmall
                        )
                        BusStatusBadge(bus.busStatus)
                    }
                    Text(
                        text = "${bus.routeName} · Driver ${bus.driverName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onToggleTrack,
                    modifier = Modifier.testTag("timeline_pin_bus_button")
                ) {
                    Icon(
                        imageVector = if (tracked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (tracked) stringResource(R.string.cd_unpin_bus) else stringResource(R.string.cd_pin_bus),
                        tint = if (tracked) TransitAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Traffic Warning Banner if stuck
            if (bus.stuckInTraffic) {
                Surface(
                    color = StatusTrafficJamSoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Traffic,
                            contentDescription = null,
                            tint = StatusTrafficJam
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stuck in Traffic · Est. ${bus.trafficWaitMinutes} min wait",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusTrafficJam
                            )
                            Text(
                                text = "Congestion model adjusted all downstream stop ETAs automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusTrafficJam.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill(
                    label = "To College",
                    value = if (bus.reachedCollege) "Arrived" else "${bus.etaToCollegeMinutes} min",
                    accent = if (bus.reachedCollege) StatusOnTime else MaterialTheme.colorScheme.primary,
                    bgColor = if (bus.reachedCollege) StatusOnTimeSoft else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Delay",
                    value = if (bus.delayMinutes <= 1) "On time" else "+${bus.delayMinutes}m",
                    accent = when {
                        bus.delayMinutes >= 6 -> StatusTrafficJam
                        bus.delayMinutes <= 1 -> StatusOnTime
                        else -> StatusDelayed
                    },
                    bgColor = when {
                        bus.delayMinutes >= 6 -> StatusTrafficJamSoft
                        bus.delayMinutes <= 1 -> StatusOnTimeSoft
                        else -> StatusDelayedSoft
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Speed",
                    value = "${bus.speedKmh.roundToInt()} km/h",
                    accent = MaterialTheme.colorScheme.onSurface,
                    bgColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Seats",
                    value = "${bus.capacityPct}%",
                    accent = MaterialTheme.colorScheme.onSurface,
                    bgColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLocateOnMap,
                    colors = ButtonDefaults.buttonColors(containerColor = TransitNavy),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timeline_locate_on_map_button")
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Locate Live")
                }
                OutlinedButton(
                    onClick = onReportTraffic,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timeline_report_traffic_button")
                ) {
                    Icon(Icons.Rounded.Traffic, contentDescription = null, tint = StatusTrafficJam, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report Jam", color = StatusTrafficJam)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Stop Timeline",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Heading ${TransitPredictor.formatHeadingCardinal(bus.heading)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(timeline, key = { _, item -> item.stop.id }) { index, item ->
                    val isFirst = index == 0
                    val isLast = index == timeline.lastIndex
                    val showLiveBusMarker =
                        (item.passState == StopPassState.AT_STOP) ||
                            (item.passState == StopPassState.CROSSED &&
                                index < timeline.lastIndex &&
                                timeline[index + 1].passState == StopPassState.UPCOMING)

                    TimelineStopRow(
                        item = item,
                        corridorColor = corridorColor,
                        isFirst = isFirst,
                        isLast = isLast,
                        showLiveBusHere = showLiveBusMarker,
                        stuckInTraffic = bus.stuckInTraffic
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineStopRow(
    item: StopTimelineItem,
    corridorColor: Color,
    isFirst: Boolean,
    isLast: Boolean,
    showLiveBusHere: Boolean,
    stuckInTraffic: Boolean
) {
    val passed = item.passState == StopPassState.CROSSED
    val atStop = item.passState == StopPassState.AT_STOP
    val upcomingColor = Color(0xFFCBD5E1)
    val lineTopColor = if (passed || atStop) corridorColor else upcomingColor
    val lineBottomColor = if (passed && !showLiveBusHere) corridorColor else upcomingColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Time Column
        Column(
            modifier = Modifier.width(68.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = item.estimatedClockLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = item.scheduledClockLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Center Railway/Route Track + Bus Dot
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxHeight().width(36.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                if (!isFirst) {
                    drawLine(
                        color = lineTopColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, cy),
                        strokeWidth = 6f
                    )
                }
                if (!isLast) {
                    drawLine(
                        color = lineBottomColor,
                        start = Offset(cx, cy),
                        end = Offset(cx, size.height),
                        strokeWidth = 6f,
                        pathEffect = if (!passed || showLiveBusHere) {
                            PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        } else null
                    )
                }
            }

            if (showLiveBusHere) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (stuckInTraffic) StatusTrafficJam else TransitAmber),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsBus,
                        contentDescription = "Current bus position",
                        tint = if (stuckInTraffic) Color.White else TransitNavy,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else if (item.stop.collegeGate) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (passed) StatusOnTime else TransitAmber),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = "College campus gate",
                        tint = if (passed) Color.White else TransitNavy,
                        modifier = Modifier.size(13.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (passed || atStop) corridorColor else upcomingColor)
                )
            }
        }

        // Right Stop Details
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.stop.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (atStop || item.stop.collegeGate) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.stop.code,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (item.passState) {
                    StopPassState.CROSSED -> Text(
                        text = if (item.stop.collegeGate) "Reached College" else "Crossed",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusOnTime
                    )
                    StopPassState.AT_STOP -> Text(
                        text = "Arrived · Boarding",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = StatusAtStop
                    )
                    StopPassState.UPCOMING -> Text(
                        text = "In ${item.etaMinutes} min · ${TransitPredictor.formatDistance(item.distanceKm)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!passed && item.delayMinutes > 1) {
                    DelayChip(item.delayMinutes)
                }
            }
        }
    }
}
