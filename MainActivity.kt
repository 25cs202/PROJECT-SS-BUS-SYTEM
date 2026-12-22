package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Traffic
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.Bus
import com.example.data.CampusRepository
import com.example.notifications.TrafficNotificationHelper
import com.example.ui.CampusBusViewModel
import com.example.ui.components.BusTimelineBottomSheet
import com.example.ui.components.ReportTrafficDialog
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusesScreen
import com.example.ui.screens.DriverAccountScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.StopsScreen
import com.example.ui.theme.CampusBusTheme
import com.example.ui.theme.StatusTrafficJam
import com.example.ui.theme.TransitAmber
import com.example.ui.theme.TransitNavy
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TrafficNotificationHelper.ensureChannel(this)
        setContent {
            CampusBusTheme {
                CampusBusRoot()
            }
        }
    }
}

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    MAP(R.string.nav_map, Icons.Rounded.Map, Icons.Outlined.Map, "nav_map"),
    BUSES(R.string.nav_buses, Icons.Rounded.DirectionsBus, Icons.Outlined.DirectionsBus, "nav_buses"),
    STOPS(R.string.nav_stops, Icons.Rounded.Place, Icons.Outlined.Place, "nav_stops"),
    ALERTS(R.string.nav_alerts, Icons.Rounded.Traffic, Icons.Outlined.Traffic, "nav_alerts"),
    ACCOUNT(R.string.nav_account, Icons.Rounded.Person, Icons.Outlined.Person, "nav_account")
}

@Composable
private fun CampusBusRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: CampusBusViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        CampusBusViewModel(
                            repository = CampusRepository(db, Firebase.auth),
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName ?: "College Member",
                            appContext = app.applicationContext
                        )
                    }
                }
            )
            CampusBusShell(
                displayName = user.displayName ?: "College Member",
                email = user.email.orEmpty(),
                viewModel = viewModel
            )
        }
    }
}

@Composable
private fun CampusBusShell(
    displayName: String,
    email: String,
    viewModel: CampusBusViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(AppTab.MAP) }
    var timelineBusId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportDialogBusId by rememberSaveable { mutableStateOf<String?>(null) }
    var showReportDialog by rememberSaveable { mutableStateOf(false) }

    // Return to Map tab on back press from secondary tabs
    BackHandler(enabled = activeTab != AppTab.MAP) {
        activeTab = AppTab.MAP
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    LaunchedEffect(uiState.infoBanner) {
        val msg = uiState.infoBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearInfo()
        }
    }

    val activeAlertCount = uiState.trafficAlerts.count { it.active }
    val timelineBus: Bus? = timelineBusId?.let { id -> uiState.buses.firstOrNull { it.id == id } }
    val reportPreselectedBus: Bus? = reportDialogBusId?.let { id -> uiState.buses.firstOrNull { it.id == id } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    if (tab == AppTab.ALERTS && activeAlertCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = StatusTrafficJam) {
                                                    Text(activeAlertCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TransitNavy,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = TransitAmber.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                when (activeTab) {
                    AppTab.MAP -> MapScreen(
                        uiState = uiState,
                        onSelectBus = { bus -> viewModel.selectBus(bus?.id) },
                        onOpenTimeline = { bus ->
                            viewModel.selectBus(bus.id)
                            timelineBusId = bus.id
                        },
                        onOpenStopsTab = { activeTab = AppTab.STOPS },
                        onToggleTrack = { viewModel.toggleTrackBus(it) },
                        onFilterRoute = { viewModel.setRouteFilter(it) },
                        onFocusCampus = { viewModel.focusCampus() },
                        onZoomWorld = { viewModel.zoomOutToWorld() },
                        onToggleSim = { viewModel.toggleLiveSimulation() },
                        onSyncNow = { viewModel.syncFleetNow() },
                        onMyLocationFound = { lat, lng -> viewModel.updateMyLocation(lat, lng, centerOnMe = true) },
                        onCameraConsumed = { viewModel.consumeCameraCommand() },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.BUSES -> BusesScreen(
                        uiState = uiState,
                        onOpenBusTimeline = { bus ->
                            viewModel.selectBus(bus.id)
                            timelineBusId = bus.id
                        },
                        onToggleTrack = { viewModel.toggleTrackBus(it) },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.STOPS -> StopsScreen(
                        uiState = uiState,
                        onSelectBus = { bus ->
                            viewModel.selectBus(bus.id)
                            timelineBusId = bus.id
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.ALERTS -> AlertsScreen(
                        uiState = uiState,
                        onOpenReportDialog = {
                            reportDialogBusId = null
                            showReportDialog = true
                        },
                        onLocateBusOnMap = { busId ->
                            viewModel.selectBus(busId)
                            activeTab = AppTab.MAP
                        },
                        onResolveAlert = { alertId -> viewModel.resolveTrafficAlert(alertId) },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.ACCOUNT -> DriverAccountScreen(
                        displayName = displayName,
                        email = email,
                        uiState = uiState,
                        onUpdatePreferences = { role, alerts, stopId ->
                            viewModel.updateProfilePreferences(role, alerts, stopId)
                        },
                        onStartBroadcast = { busId -> viewModel.startDriverBroadcast(busId) },
                        onStopBroadcast = { viewModel.stopDriverBroadcast() },
                        onGpsFix = { lat, lng, spd, brg -> viewModel.onDriverGpsFix(lat, lng, spd, brg) },
                        onResetFleet = { viewModel.resetFleetToDemoStart() },
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // "Where is My Train"-style Bus Stop Timeline Sheet
    if (timelineBus != null) {
        val timeline = uiState.selectedBusTimeline.ifEmpty {
            com.example.domain.TransitPredictor.buildStopTimeline(timelineBus, uiState.stops)
        }
        BusTimelineBottomSheet(
            bus = timelineBus,
            timeline = timeline,
            tracked = timelineBus.id in uiState.trackedBusIds,
            onDismiss = { timelineBusId = null },
            onToggleTrack = { viewModel.toggleTrackBus(timelineBus) },
            onLocateOnMap = {
                viewModel.selectBus(timelineBus.id)
                timelineBusId = null
                activeTab = AppTab.MAP
            },
            onReportTraffic = {
                reportDialogBusId = timelineBus.id
                timelineBusId = null
                showReportDialog = true
            }
        )
    }

    // Report Traffic Jam Dialog
    if (showReportDialog) {
        ReportTrafficDialog(
            buses = uiState.buses,
            stops = uiState.stops,
            preselectedBus = reportPreselectedBus,
            onDismiss = { showReportDialog = false },
            onSubmit = { bus, landmark, severity, waitMin, msg ->
                viewModel.reportTrafficAlert(bus, landmark, severity, waitMin, msg)
            }
        )
    }
}
