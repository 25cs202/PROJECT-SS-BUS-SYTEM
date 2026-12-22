package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TrafficAlert
import com.example.ui.CampusUiState
import com.example.ui.theme.StatusDelayed
import com.example.ui.theme.StatusDelayedSoft
import com.example.ui.theme.StatusOnTime
import com.example.ui.theme.StatusOnTimeSoft
import com.example.ui.theme.StatusTrafficJam
import com.example.ui.theme.StatusTrafficJamSoft
import com.example.ui.theme.TransitNavy

@Composable
fun AlertsScreen(
    uiState: CampusUiState,
    onOpenReportDialog: () -> Unit,
    onLocateBusOnMap: (String) -> Unit,
    onResolveAlert: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAlerts = uiState.trafficAlerts.filter { it.active }
    val resolvedAlerts = uiState.trafficAlerts.filter { !it.active }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Traffic Alerts",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Live jam detections & delay duration forecasts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenReportDialog,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusTrafficJam),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("alerts_report_button")
                ) {
                    Icon(Icons.Rounded.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active Traffic Summary Banner
            Surface(
                color = if (activeAlerts.isNotEmpty()) StatusTrafficJamSoft else StatusOnTimeSoft,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (activeAlerts.isNotEmpty()) Icons.Rounded.Traffic else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (activeAlerts.isNotEmpty()) StatusTrafficJam else StatusOnTime,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeAlerts.isNotEmpty()) {
                                "${activeAlerts.size} active congestion ${if (activeAlerts.size == 1) "alert" else "alerts"}"
                            } else {
                                "All corridors moving smoothly"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (activeAlerts.isNotEmpty()) StatusTrafficJam else StatusOnTime
                        )
                        val maxWait = activeAlerts.maxOfOrNull { it.predictedDelayMinutes } ?: 0L
                        Text(
                            text = if (activeAlerts.isNotEmpty()) {
                                "Longest predicted wait: $maxWait min"
                            } else {
                                "No traffic delays detected right now."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (activeAlerts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Active Incidents",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(activeAlerts, key = { it.id }) { alert ->
                        TrafficAlertCard(
                            alert = alert,
                            onLocate = { onLocateBusOnMap(alert.busId) },
                            onResolve = { onResolveAlert(alert.id) }
                        )
                    }
                }

                if (resolvedAlerts.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Cleared Recently",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(resolvedAlerts, key = { it.id }) { alert ->
                        TrafficAlertCard(
                            alert = alert,
                            onLocate = { onLocateBusOnMap(alert.busId) },
                            onResolve = null
                        )
                    }
                }

                if (activeAlerts.isEmpty() && resolvedAlerts.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusOnTime,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No traffic jams reported",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Report a jam anytime to warn fellow students.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficAlertCard(
    alert: TrafficAlert,
    onLocate: () -> Unit,
    onResolve: (() -> Unit)?
) {
    val active = alert.active
    val accentColor = when {
        !active -> StatusOnTime
        alert.predictedDelayMinutes >= 10 -> StatusTrafficJam
        else -> StatusDelayed
    }
    val softColor = when {
        !active -> StatusOnTimeSoft
        alert.predictedDelayMinutes >= 10 -> StatusTrafficJamSoft
        else -> StatusDelayedSoft
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (active) 2.dp else 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("traffic_alert_card_${alert.id}")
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
                        .background(softColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Traffic else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${alert.busNumber} · ${alert.stopName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (active) "${alert.alertSeverity.label} congestion" else "Cleared",
                        style = MaterialTheme.typography.bodySmall,
                        color = accentColor
                    )
                }
                Surface(color = softColor, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = if (active) "${alert.predictedDelayMinutes}m wait" else "Resolved",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (active) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onLocate,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View on Map")
                    }
                    if (onResolve != null) {
                        Button(
                            onClick = onResolve,
                            colors = ButtonDefaults.buttonColors(containerColor = TransitNavy, contentColor = Color.White),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark Cleared")
                        }
                    }
                }
            }
        }
    }
}
