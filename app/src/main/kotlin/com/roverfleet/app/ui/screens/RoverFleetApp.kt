package com.roverfleet.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.roverfleet.app.model.AppTab
import com.roverfleet.app.model.CostmapOverlayMode
import com.roverfleet.app.model.EndpointConfig
import com.roverfleet.app.model.MapBrushMode
import com.roverfleet.app.model.Rover2wdTuning
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.TofViewMode
import com.roverfleet.app.model.VisorMode
import com.roverfleet.app.ui.components.Rover3dDigitalTwinView
import com.roverfleet.app.ui.components.SharedOccupancyMapCanvas
import com.roverfleet.app.ui.components.StatusPill
import com.roverfleet.app.ui.components.TacticalThumbstick
import com.roverfleet.app.ui.components.rememberRoverHaptics
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.CoralCrimsonSoft
import com.roverfleet.app.ui.theme.DeepFjord
import com.roverfleet.app.ui.theme.ElevatedGlass
import com.roverfleet.app.ui.theme.FjordNight
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistBorderTop
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.SlateGlass
import com.roverfleet.app.ui.theme.VoidMist
import com.roverfleet.app.ui.theme.WarmSand
import com.roverfleet.app.ui.theme.accentForRover
import com.roverfleet.app.viewmodel.RoverFleetViewModel

data class FleetScreenCallbacks(
    val onSelectRover: (RoverType) -> Unit = {},
    val onSelectTab: (AppTab) -> Unit = {},
    val onTriggerEstop: () -> Unit = {},
    val onClearEstop: () -> Unit = {},
    val onJoystick: (Float, Float, Float) -> Unit = { _, _, _ -> },
    val onDualJoystick: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    val onNudgeMecanum: (Float, Float) -> Unit = { _, _ -> },
    val onSet2wdMode: (Int) -> Unit = {},
    val onSetMecanumMode: (Int) -> Unit = {},
    val onToggleMecanumCrashProt: () -> Unit = {},
    val onScan360: () -> Unit = {},
    val onReturnHome: () -> Unit = {},
    val onZeroOdom: () -> Unit = {},
    val onSelectBrush: (MapBrushMode) -> Unit = {},
    val onSelectOverlay: (CostmapOverlayMode) -> Unit = {},
    val onMapTapOrStroke: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    val onClearWalls: () -> Unit = {},
    val onZeroHome: () -> Unit = {},
    val onExportNav2: () -> Unit = {},
    val onResetMap: () -> Unit = {},
    val onOpenArCoreSheet: (Boolean) -> Unit = {},
    val onUpdate2wdTuning: ((Rover2wdTuning) -> Rover2wdTuning) -> Unit = {},
    val onSwitch2wdRuntime: (String) -> Unit = {},
    val onToggle2wdTofFlip: () -> Unit = {},
    val onUpdateMecanumSpeed: (Int) -> Unit = {},
    val onUpdateMecanumTrims: (Int, Int, Int) -> Unit = { _, _, _ -> },
    val onUpdateGimbal: (Int, Int) -> Unit = { _, _ -> },
    val onSetPiCamResolution: (String) -> Unit = {},
    val onToggleInvertVrPan: () -> Unit = {},
    val onToggleInvertVrTilt: () -> Unit = {},
    val onToggleVrMode: (Boolean) -> Unit = {},
    val onToggleHeadTrack: () -> Unit = {},
    val onRecenterHead: () -> Unit = {},
    val onSelectTofView: (TofViewMode) -> Unit = {},
    val onToggleFullscreenCam: (Boolean) -> Unit = {},
    val onSelectVisorMode: (VisorMode) -> Unit = {},
    val onTestFleetLinks: (EndpointConfig) -> Unit = {},
    val onApplyEndpoints: (EndpointConfig) -> Unit = {},
    val onDismissBanner: () -> Unit = {},
)

@Composable
fun RoverFleetApp(viewModel: RoverFleetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val callbacks = FleetScreenCallbacks(
        onSelectRover = viewModel::selectRover,
        onSelectTab = viewModel::selectTab,
        onTriggerEstop = viewModel::triggerEstop,
        onClearEstop = viewModel::clear2wdEstop,
        onJoystick = viewModel::onJoystickInput,
        onDualJoystick = viewModel::onDualJoystickInput,
        onNudgeMecanum = { vx, vy -> viewModel.nudgeMecanum(vx, vy) },
        onSet2wdMode = viewModel::set2wdMode,
        onSetMecanumMode = viewModel::setMecanumMode,
        onToggleMecanumCrashProt = viewModel::toggleMecanumCrashProtection,
        onScan360 = viewModel::scan360,
        onReturnHome = viewModel::returnHome,
        onZeroOdom = viewModel::zeroOdom,
        onSelectBrush = viewModel::setMapBrush,
        onSelectOverlay = viewModel::setCostmapOverlay,
        onMapTapOrStroke = viewModel::handleMapTapOrStroke,
        onClearWalls = { viewModel.applyVirtualWallStroke("clear") },
        onZeroHome = viewModel::zeroVioHome,
        onExportNav2 = viewModel::exportNav2Map,
        onResetMap = viewModel::resetSharedMap,
        onOpenArCoreSheet = viewModel::toggleArCoreSheet,
        onUpdate2wdTuning = viewModel::update2wdTuning,
        onSwitch2wdRuntime = viewModel::switch2wdRuntime,
        onToggle2wdTofFlip = viewModel::toggle2wdTofFlip,
        onUpdateMecanumSpeed = viewModel::updateMecanumSpeed,
        onUpdateMecanumTrims = viewModel::updateMecanumTrims,
        onUpdateGimbal = viewModel::updateGimbal,
        onSetPiCamResolution = viewModel::setPiCamResolution,
        onToggleInvertVrPan = viewModel::toggleInvertVrPan,
        onToggleInvertVrTilt = viewModel::toggleInvertVrTilt,
        onToggleVrMode = viewModel::toggleVrMode,
        onToggleHeadTrack = viewModel::toggleHeadTracking,
        onRecenterHead = viewModel::recenterHeadTracker,
        onSelectTofView = viewModel::setTofViewMode,
        onToggleFullscreenCam = viewModel::toggleFullscreenCam,
        onSelectVisorMode = viewModel::setVisorMode,
        onTestFleetLinks = viewModel::testFleetLinks,
        onApplyEndpoints = viewModel::updateEndpoints,
        onDismissBanner = viewModel::dismissBanner,
    )
    RoverFleetRoot(uiState = uiState, callbacks = callbacks)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoverFleetRoot(
    uiState: RoverFleetUiState,
    callbacks: FleetScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(targetValue = accentForRover(uiState.activeRover), label = "roverAccent")
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current

    DisposableEffect(uiState.showFullscreenCam, isInspection) {
        val activity = if (isInspection) null else context.findActivity()
        if (activity != null && uiState.showFullscreenCam) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val ctrl = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (activity != null && uiState.showFullscreenCam) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val ctrl = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoidMist, FjordNight, Color(0xFF101C2A)),
                ),
            ),
    ) {
        val naturalLandscapeCockpit = maxWidth > maxHeight && uiState.activeTab == AppTab.COCKPIT

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            if (!naturalLandscapeCockpit) {
                FleetTopCommandBar(
                    uiState = uiState,
                    accent = accent,
                    onSelectRover = callbacks.onSelectRover,
                    onTriggerEstop = callbacks.onTriggerEstop,
                )
            }

            AnimatedVisibility(visible = uiState.statusBanner != null && !naturalLandscapeCockpit) {
                uiState.statusBanner?.let { banner ->
                    StatusToastStrip(
                        text = banner,
                        accent = accent,
                        onDismiss = callbacks.onDismissBanner,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (uiState.activeTab) {
                    AppTab.COCKPIT -> CockpitScreen(
                        uiState = uiState,
                        actions = CockpitActions(
                            onOpenTab = callbacks.onSelectTab,
                            onJoystick = callbacks.onJoystick,
                            onDualJoystick = callbacks.onDualJoystick,
                            onNudgeMecanum = callbacks.onNudgeMecanum,
                            onSet2wdMode = callbacks.onSet2wdMode,
                            onSetMecanumMode = callbacks.onSetMecanumMode,
                            onToggleMecanumCrashProt = callbacks.onToggleMecanumCrashProt,
                            onScan360 = callbacks.onScan360,
                            onReturnHome = callbacks.onReturnHome,
                            onZeroOdom = callbacks.onZeroOdom,
                            onClearEstop = callbacks.onClearEstop,
                            onTriggerEstop = callbacks.onTriggerEstop,
                            onEnterVrMode = { callbacks.onToggleVrMode(true) },
                            onToggleFullscreenCam = { callbacks.onToggleFullscreenCam(!uiState.showFullscreenCam) },
                            onSelectVisorMode = callbacks.onSelectVisorMode,
                        ),
                    )

                    AppTab.HOME_MAP -> SharedHomeMapScreen(
                        uiState = uiState,
                        actions = HomeMapActions(
                            onSelectBrush = callbacks.onSelectBrush,
                            onSelectOverlay = callbacks.onSelectOverlay,
                            onMapTapOrStroke = callbacks.onMapTapOrStroke,
                            onClearWalls = callbacks.onClearWalls,
                            onZeroHome = callbacks.onZeroHome,
                            onExportNav2 = callbacks.onExportNav2,
                            onResetMap = callbacks.onResetMap,
                            onOpenArCoreSheet = { callbacks.onOpenArCoreSheet(true) },
                            onScan360 = callbacks.onScan360,
                            onReturnHome = callbacks.onReturnHome,
                        ),
                    )

                    AppTab.SENSORS -> SensorsScreen(
                        uiState = uiState,
                        onSelectTofView = callbacks.onSelectTofView,
                    )

                    AppTab.TUNE_LINK -> TuneAndLinkScreen(
                        uiState = uiState,
                        actions = TuneAndLinkActions(
                            onUpdate2wdTuning = callbacks.onUpdate2wdTuning,
                            onSwitch2wdRuntime = callbacks.onSwitch2wdRuntime,
                            onToggle2wdTofFlip = callbacks.onToggle2wdTofFlip,
                            onUpdateMecanumSpeed = callbacks.onUpdateMecanumSpeed,
                            onUpdateMecanumTrims = callbacks.onUpdateMecanumTrims,
                            onUpdateGimbal = callbacks.onUpdateGimbal,
                            onToggleCrashProt = callbacks.onToggleMecanumCrashProt,
                            onSetPiCamResolution = callbacks.onSetPiCamResolution,
                            onToggleInvertVrPan = callbacks.onToggleInvertVrPan,
                            onToggleInvertVrTilt = callbacks.onToggleInvertVrTilt,
                            onApplyEndpoints = callbacks.onApplyEndpoints,
                            onTestFleetLinks = callbacks.onTestFleetLinks,
                        ),
                    )
                }
            }

            if (!naturalLandscapeCockpit) {
                TwilightBottomNavDock(
                    activeTab = uiState.activeTab,
                    accent = accent,
                    onSelectTab = callbacks.onSelectTab,
                )
            }
        }

        if (uiState.showFullscreenCam) {
            FullscreenCameraOverlay(
                uiState = uiState,
                accent = accent,
                callbacks = callbacks,
            )
        }

        if (uiState.showVrMode) {
            VrFpvOverlay(
                uiState = uiState,
                accent = accent,
                onRecenter = callbacks.onRecenterHead,
                onToggleHeadTrack = callbacks.onToggleHeadTrack,
                onToggleInvertPan = callbacks.onToggleInvertVrPan,
                onToggleInvertTilt = callbacks.onToggleInvertVrTilt,
                onExitVr = { callbacks.onToggleVrMode(false) },
            )
        }

        if (uiState.showArCoreSheet && !LocalInspectionMode.current) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { callbacks.onOpenArCoreSheet(false) },
                sheetState = sheetState,
                containerColor = FjordNight,
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            ) {
                ArCoreVioScannerSheet(
                    uiState = uiState,
                    accent = accent,
                    onZeroHome = callbacks.onZeroHome,
                    onClose = { callbacks.onOpenArCoreSheet(false) },
                )
            }
        }
    }
}

@Composable
private fun FleetTopCommandBar(
    uiState: RoverFleetUiState,
    accent: Color,
    onSelectRover: (RoverType) -> Unit,
    onTriggerEstop: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Segmented Fleet Switcher Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(SlateGlass)
                .border(0.9.dp, MistBorderTop, RoundedCornerShape(999.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            RoverType.entries.forEach { rover ->
                val selected = uiState.activeRover == rover
                val rAccent = accentForRover(rover)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) rAccent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onSelectRover(rover) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (rover == RoverType.ROVER_2WD) "2WD" else "MECANUM",
                        style = AetherHudLabel.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = if (selected) rAccent else CloudSlate,
                    )
                }
            }
        }

        // Connection / Battery / Demo Indicator
        val linkText = when {
            uiState.endpoints.demoMode -> "DEMO · ${"%.1f".format(uiState.rover2wd.batteryMv / 1000f)}V"
            uiState.activeRover == RoverType.ROVER_2WD && uiState.rover2wd.connected ->
                "${"%.1f".format(uiState.rover2wd.batteryMv / 1000f)}V · LIVE"
            uiState.activeRover == RoverType.ROVER_2WD && uiState.rover2wd.hubConnected ->
                "HUB · WAIT"
            uiState.activeRover == RoverType.MECANUM && uiState.mecanum.connected -> "MEC · LIVE"
            else -> "SCANNING"
        }
        StatusPill(
            text = linkText,
            dotColor = when {
                uiState.endpoints.demoMode -> WarmSand
                uiState.activeRover == RoverType.ROVER_2WD && uiState.rover2wd.connected -> SageMint
                uiState.activeRover == RoverType.ROVER_2WD && uiState.rover2wd.hubConnected -> WarmSand
                uiState.activeConnected -> SageMint
                else -> CoralCrimson
            },
        )

        // Immediate Tactile E-STOP Button
        Surface(
            modifier = Modifier.clickable { onTriggerEstop() },
            shape = RoundedCornerShape(999.dp),
            color = if (uiState.isEstopActive) CoralCrimson else CoralCrimsonSoft,
            border = BorderStroke(1.dp, CoralCrimson),
        ) {
            Text(
                text = "E-STOP",
                style = AetherHudLabel.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (uiState.isEstopActive) VoidMist else CoralCrimson,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun TwilightBottomNavDock(
    activeTab: AppTab,
    accent: Color,
    onSelectTab: (AppTab) -> Unit,
) {
    val items: List<Pair<AppTab, ImageVector>> = listOf(
        AppTab.COCKPIT to Icons.Rounded.Gamepad,
        AppTab.HOME_MAP to Icons.Rounded.Map,
        AppTab.SENSORS to Icons.Rounded.Sensors,
        AppTab.TUNE_LINK to Icons.Rounded.Tune,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(ElevatedGlass)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(MistBorderTop, MistBorderBottom)),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (tab, icon) ->
                val selected = tab == activeTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) accent else CloudSlate,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = tab.label.uppercase(),
                        style = AetherHudLabel.copy(fontSize = 8.8.sp),
                        color = if (selected) MistWhite else CloudSlate,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusToastStrip(
    text: String,
    accent: Color,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DeepFjord)
            .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = AetherMetricSmall.copy(fontSize = 11.sp),
            color = MistWhite,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(20.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = CloudSlate, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ArCoreVioScannerSheet(
    uiState: RoverFleetUiState,
    accent: Color,
    onZeroHome: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val httpUrl = "${uiState.endpoints.vioMapHttpBase}/arcore"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("ARCORE VIO + 8×8 TOF MAPPER", style = AetherHudLabel, color = accent)
                Text("Landscape mount · 6-DOF WebXR pose -> 0.02 m/px Map", style = AetherMetricSmall, color = CloudSlate)
            }
            IconButton(onClick = onClose, modifier = Modifier.clip(CircleShape).background(InnerWell)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MistWhite)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val chromeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(httpUrl)).apply {
                        setPackage("com.android.chrome")
                    }
                    runCatching { context.startActivity(chromeIntent) }.onFailure {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(httpUrl)))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidMist),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                modifier = Modifier.weight(1.3f),
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("OPEN CHROME WEBXR", style = AetherHudLabel.copy(fontSize = 10.sp))
            }
            OutlinedButton(
                onClick = onZeroHome,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MistBorderBottom),
                modifier = Modifier.weight(0.9f),
            ) {
                Text("ZERO HOME", style = AetherHudLabel.copy(fontSize = 10.sp), color = MistWhite, maxLines = 1)
            }
        }
        val lanHttpsUrl = "https://${uiState.endpoints.rover2wdHost}:${uiState.endpoints.vioHubHttpsPort}/arcore"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(InnerWell)
                .clickable {
                    val chromeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(lanHttpsUrl)).apply {
                        setPackage("com.android.chrome")
                    }
                    runCatching { context.startActivity(chromeIntent) }.onFailure {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lanHttpsUrl)))
                    }
                }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("LAN Fallback: $lanHttpsUrl", style = AetherMetricSmall.copy(fontSize = 11.sp), color = CloudSlate, modifier = Modifier.weight(1f))
            Text("LAUNCH", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = accent)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(InnerWell)
                .border(1.dp, MistBorderBottom, RoundedCornerShape(16.dp)),
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        webViewClient = WebViewClient()
                        webChromeClient = object : WebChromeClient() {
                            override fun onPermissionRequest(request: PermissionRequest?) {
                                request?.grant(request.resources)
                            }
                        }
                        loadUrl(httpUrl)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun VrFpvOverlay(
    uiState: RoverFleetUiState,
    accent: Color,
    onRecenter: () -> Unit,
    onToggleHeadTrack: () -> Unit,
    onToggleInvertPan: () -> Unit,
    onToggleInvertTilt: () -> Unit,
    onExitVr: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04080D))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Stereo Split Eye Viewports
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 48.dp, bottom = 58.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(2) { eyeIdx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(6.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(FjordNight)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
                ) {
                    val bmp = uiState.cameraBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "VR Eye ${eyeIdx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(accent.copy(alpha = 0.25f), radius = 34.dp.toPx(), center = c, style = Stroke(1.2.dp.toPx()))
                            drawLine(accent.copy(alpha = 0.35f), Offset(c.x - 52.dp.toPx(), c.y), Offset(c.x - 18.dp.toPx(), c.y), 1.4.dp.toPx())
                            drawLine(accent.copy(alpha = 0.35f), Offset(c.x + 18.dp.toPx(), c.y), Offset(c.x + 52.dp.toPx(), c.y), 1.4.dp.toPx())
                            drawCircle(accent, radius = 3.dp.toPx(), center = c)
                        }
                    }
                    Text(
                        text = if (eyeIdx == 0) "L EYE · ${uiState.activeRover.label.uppercase()}" else "R EYE · PAN ${uiState.mecanum.panUs} · TILT ${uiState.mecanum.tiltUs}",
                        style = AetherHudLabel.copy(fontSize = 8.5.sp),
                        color = MistWhite.copy(alpha = 0.8f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SlateGlass)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // Top VR Telemetry Strip
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                text = if (uiState.headTrackActive) "HEAD TRACK ON" else "HEAD TRACK OFF",
                dotColor = if (uiState.headTrackActive) SageMint else WarmSand,
            )
            StatusPill(
                text = "${uiState.activeRover.label} · ${"%.0f".format(uiState.activePose.third)}°",
                dotColor = accent,
            )
            Surface(
                modifier = Modifier.clickable { onExitVr() },
                shape = RoundedCornerShape(999.dp),
                color = CoralCrimsonSoft,
                border = BorderStroke(1.dp, CoralCrimson),
            ) {
                Text(
                    text = "EXIT VR",
                    style = AetherHudLabel.copy(fontSize = 9.5.sp),
                    color = CoralCrimson,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                )
            }
        }

        // Bottom VR Gimbal & Orientation Controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VrControlPill("RECENTER", accent, true, Modifier.weight(1f), onRecenter)
            VrControlPill(
                if (uiState.headTrackActive) "TRACK ON" else "TRACK OFF",
                SageMint,
                uiState.headTrackActive,
                Modifier.weight(1f),
                onToggleHeadTrack,
            )
            VrControlPill("INV PAN", WarmSand, uiState.invertVrPan, Modifier.weight(1f), onToggleInvertPan)
            VrControlPill("INV TILT", WarmSand, uiState.invertVrTilt, Modifier.weight(1f), onToggleInvertTilt)
        }
    }
}

@Composable
private fun VrControlPill(
    label: String,
    accent: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (active) accent.copy(alpha = 0.20f) else InnerWell,
        border = BorderStroke(0.9.dp, if (active) accent else MistBorderBottom),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
                text = label,
                style = AetherHudLabel.copy(fontSize = 10.sp),
                color = if (active) MistWhite else CloudSlate,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun FullscreenCameraOverlay(
    uiState: RoverFleetUiState,
    accent: Color,
    callbacks: FleetScreenCallbacks,
) {
    val haptics = rememberRoverHaptics()
    var camPreset by remember { mutableStateOf("follow") }
    var showLayers by remember { mutableStateOf(true) }
    var showRadar by remember { mutableStateOf(false) }
    var lx by remember { mutableFloatStateOf(0f) }
    var ly by remember { mutableFloatStateOf(0f) }
    var rx by remember { mutableFloatStateOf(0f) }
    var ry by remember { mutableFloatStateOf(0f) }
    val bmp = uiState.cameraBitmap
    val showCameraFull = bmp != null && uiState.visorMode == VisorMode.CAM

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidMist),
    ) {
        if (bmp != null && uiState.visorMode == VisorMode.CAM) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Fullscreen Rover Optical Feed",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Rover3dDigitalTwinView(
                uiState = uiState,
                showControls = false,
                camPresetOverride = camPreset,
                showLayersOverride = showLayers,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top Floating Telemetry + 3D Camera + Actions Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val r2 = uiState.rover2wd
                StatusPill(
                    text = if (uiState.activeRover == RoverType.ROVER_2WD) {
                        "${"%.1f".format(r2.batteryMv / 1000f)}V · ${"%.2f".format(r2.linearVelMps)}m/s · TOF ${r2.clearCenterMm}mm"
                    } else {
                        "MEC · TOF ${uiState.mecanum.tofFrontMm}/${uiState.mecanum.tofRearMm}mm"
                    },
                    dotColor = if (uiState.activeConnected) SageMint else WarmSand,
                )
                StatusPill(
                    text = "${"%.2f".format(uiState.activePose.first)}, ${"%.2f".format(uiState.activePose.second)} · ${"%.0f".format(uiState.activePose.third)}°",
                    dotColor = accent,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                val presets = listOf("follow" to "FOLLOW", "orbit" to "ORBIT", "top" to "TOP", "fpv" to "FPV")
                val nextIdx = (presets.indexOfFirst { it.first == camPreset } + 1) % presets.size
                val curLbl = presets.firstOrNull { it.first == camPreset }?.second ?: "FOLLOW"
                Surface(
                    modifier = Modifier.clickable {
                        haptics.actionClick()
                        camPreset = presets[nextIdx].first
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, accent),
                ) {
                    Text(curLbl, style = AetherHudLabel.copy(fontSize = 9.5.sp), color = MistWhite, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
                if (uiState.activeRover == RoverType.ROVER_2WD) {
                    Surface(
                        modifier = Modifier.clickable {
                            haptics.actionClick()
                            showLayers = !showLayers
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (showLayers) SageMint.copy(alpha = 0.22f) else SlateGlass,
                        border = BorderStroke(1.dp, if (showLayers) SageMint else MistBorderBottom),
                    ) {
                        Text("3D MAP", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = MistWhite, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }
                }
                Surface(
                    modifier = Modifier.clickable {
                        haptics.actionClick()
                        showRadar = !showRadar
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (showRadar) accent.copy(alpha = 0.24f) else SlateGlass,
                    border = BorderStroke(1.dp, if (showRadar) accent else MistBorderBottom),
                ) {
                    Text("RADAR", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = MistWhite, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
                if (bmp != null) {
                    Surface(
                        modifier = Modifier.clickable {
                            haptics.actionClick()
                            callbacks.onSelectVisorMode(if (showCameraFull) VisorMode.TWIN_3D else VisorMode.CAM)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = SlateGlass,
                        border = BorderStroke(1.dp, SageMint),
                    ) {
                        Text(if (showCameraFull) "3D" else "CAM", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = SageMint, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }
                }
                Surface(
                    modifier = Modifier.clickable {
                        haptics.actionClick()
                        callbacks.onToggleVrMode(true)
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, accent),
                ) {
                    Text("VR", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = MistWhite, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
                Surface(
                    modifier = Modifier.clickable {
                        haptics.estopImpact()
                        callbacks.onTriggerEstop()
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = CoralCrimsonSoft,
                    border = BorderStroke(1.dp, CoralCrimson),
                ) {
                    Text("E-STOP", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = CoralCrimson, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
                Surface(
                    modifier = Modifier.clickable {
                        haptics.actionClick()
                        callbacks.onToggleFullscreenCam(false)
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = SlateGlass,
                    border = BorderStroke(1.dp, MistBorderTop),
                ) {
                    Text("EXIT", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = MistWhite, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
        }

        if (showRadar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 52.dp)
                    .size(112.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xCC070D18))
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .clickable {
                        callbacks.onToggleFullscreenCam(false)
                        callbacks.onSelectTab(AppTab.HOME_MAP)
                    },
            ) {
                SharedOccupancyMapCanvas(
                    uiState = uiState,
                    interactive = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Conditional Camera PiP ONLY when a live camera feed is detected
        if (bmp != null && !showCameraFull) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 52.dp, end = 16.dp)
                    .width(136.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.2.dp, SageMint, RoundedCornerShape(12.dp))
                    .clickable {
                        haptics.actionClick()
                        callbacks.onSelectVisorMode(VisorMode.CAM)
                    },
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Detected Camera Feed",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Bottom Dual-Joypad Gamepad Controls & Quick Actions
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            TacticalThumbstick(
                title = if (uiState.activeRover == RoverType.ROVER_2WD) "Fwd · Rev" else "Translate XY",
                accent = accent,
                size = 154.dp,
                allowX = uiState.activeRover == RoverType.MECANUM,
                gameStyle = true,
                axisHint = if (uiState.activeRover == RoverType.ROVER_2WD) "THROTTLE" else "STRAFE XY",
                onVectorChange = { x, y ->
                    lx = x
                    ly = y
                    callbacks.onDualJoystick(lx, ly, rx, ry)
                },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VrControlPill("360°", accent, uiState.rover2wd.spin360Active, Modifier.weight(1f)) {
                        haptics.actionClick()
                        callbacks.onScan360()
                    }
                    VrControlPill("HOME", accent, uiState.rover2wd.navGoal?.source == "return_home", Modifier.weight(1f)) {
                        haptics.actionClick()
                        callbacks.onReturnHome()
                    }
                    VrControlPill("ZERO", CloudSlate, false, Modifier.weight(1f)) {
                        haptics.actionClick()
                        callbacks.onZeroOdom()
                    }
                }
                if (uiState.activeRover == RoverType.ROVER_2WD) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VrControlPill("MANUAL", accent, uiState.rover2wd.mode == 0, Modifier.weight(1f)) { haptics.actionClick(); callbacks.onSet2wdMode(0) }
                        VrControlPill("S-CURVE", accent, uiState.rover2wd.mode == 1, Modifier.weight(1f)) { haptics.actionClick(); callbacks.onSet2wdMode(1) }
                        VrControlPill("ANIMAL", SageMint, uiState.rover2wd.mode == 7, Modifier.weight(1f)) { haptics.actionClick(); callbacks.onSet2wdMode(7) }
                        VrControlPill("AUTO-NAV", SageMint, uiState.rover2wd.mode == 3, Modifier.weight(1f)) { haptics.actionClick(); callbacks.onSet2wdMode(3) }
                        VrControlPill("MAP", accent, uiState.rover2wd.mode == 6, Modifier.weight(1f)) { haptics.actionClick(); callbacks.onSet2wdMode(6) }
                    }
                    if (uiState.rover2wd.estopActive || uiState.rover2wd.mode == 255) {
                        VrControlPill("CLEAR E-STOP", SageMint, true, Modifier.fillMaxWidth()) {
                            haptics.actionClick()
                            callbacks.onClearEstop()
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VrControlPill("←", accent, false, Modifier.weight(1f)) { callbacks.onNudgeMecanum(0f, 0.25f) }
                        VrControlPill("↑", accent, false, Modifier.weight(1f)) { callbacks.onNudgeMecanum(0.25f, 0f) }
                        VrControlPill("↓", accent, false, Modifier.weight(1f)) { callbacks.onNudgeMecanum(-0.25f, 0f) }
                        VrControlPill("→", accent, false, Modifier.weight(1f)) { callbacks.onNudgeMecanum(0f, -0.25f) }
                    }
                }
            }

            TacticalThumbstick(
                title = if (uiState.activeRover == RoverType.ROVER_2WD) "Steer · Spin" else "Yaw · Tilt",
                accent = SageMint,
                size = 154.dp,
                allowY = uiState.activeRover == RoverType.MECANUM,
                gameStyle = true,
                axisHint = if (uiState.activeRover == RoverType.ROVER_2WD) "STEERING" else "YAW · TILT",
                onVectorChange = { x, y ->
                    rx = x
                    ry = y
                    callbacks.onDualJoystick(lx, ly, rx, ry)
                },
            )
        }
    }
}
