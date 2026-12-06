package com.roverfleet.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.model.AppTab
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.VisorMode
import com.roverfleet.app.ui.components.CameraVisorCard
import com.roverfleet.app.ui.components.GlassPanel
import com.roverfleet.app.ui.components.MetricTile
import com.roverfleet.app.ui.components.StatusPill
import com.roverfleet.app.ui.components.TacticalThumbstick
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.CoralCrimsonSoft
import com.roverfleet.app.ui.theme.DuskSlate
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.VoidMist
import com.roverfleet.app.ui.theme.WarmSand
import com.roverfleet.app.ui.theme.accentForRover

data class CockpitActions(
    val onOpenTab: (AppTab) -> Unit,
    val onJoystick: (xNorm: Float, yNorm: Float, yawNorm: Float) -> Unit,
    val onNudgeMecanum: (vx: Float, vy: Float) -> Unit,
    val onSet2wdMode: (Int) -> Unit,
    val onSetMecanumMode: (Int) -> Unit,
    val onToggleMecanumCrashProt: () -> Unit,
    val onScan360: () -> Unit,
    val onReturnHome: () -> Unit,
    val onZeroOdom: () -> Unit,
    val onClearEstop: () -> Unit,
    val onTriggerEstop: () -> Unit,
    val onEnterVrMode: () -> Unit = {},
    val onToggleFullscreenCam: () -> Unit = {},
    val onSelectVisorMode: (VisorMode) -> Unit = {},
)

@Composable
fun CockpitScreen(
    uiState: RoverFleetUiState,
    actions: CockpitActions,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        if (isLandscape) {
            LandscapeGamingCockpit(uiState = uiState, actions = actions)
        } else {
            PortraitCockpit(uiState = uiState, actions = actions)
        }
    }
}

@Composable
private fun PortraitCockpit(
    uiState: RoverFleetUiState,
    actions: CockpitActions,
) {
    val accent = accentForRover(uiState.activeRover)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CameraVisorCard(
            uiState = uiState,
            onOpenFullMap = { actions.onOpenTab(AppTab.HOME_MAP) },
            onOpenCameraSetup = { actions.onOpenTab(AppTab.TUNE_LINK) },
            onEnterVrMode = actions.onEnterVrMode,
            onToggleFullscreen = actions.onToggleFullscreenCam,
            onSelectVisorMode = actions.onSelectVisorMode,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
        )

        // Compact Telemetry Readout Ribbon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (uiState.activeRover == RoverType.ROVER_2WD) {
                val r2 = uiState.rover2wd
                MetricTile(
                    label = "Linear / Yaw",
                    value = "${"%.2f".format(r2.linearVelMps)} m/s",
                    subLabel = "ω ${"%.2f".format(r2.angularVelRadps)} r/s",
                    accent = accent,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "US 0° / 180°",
                    value = "${r2.frontUsMm} / ${r2.rearUsMm}",
                    subLabel = "REC ${r2.recoveryState}",
                    accent = if (r2.frontUsMm < r2.tuning.emergencyStopMm) CoralCrimson else SageMint,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "PWM Cap",
                    value = "${r2.tuning.maxPwmPct}%",
                    subLabel = if (r2.tuning.maxPwmPct > 85) "BOOST ACTIVE" else "NOMINAL",
                    accent = if (r2.tuning.maxPwmPct > 85) WarmSand else MistWhite,
                    modifier = Modifier.weight(0.82f),
                )
            } else {
                val m = uiState.mecanum
                MetricTile(
                    label = "Autonomy State",
                    value = m.autoStateName,
                    subLabel = "HDG ${"%.0f".format(m.autoTargetHeadingDeg)}°",
                    accent = SageMint,
                    modifier = Modifier.weight(1.25f),
                )
                MetricTile(
                    label = "ToF F / R",
                    value = "${m.tofFrontMm} / ${m.tofRearMm}",
                    subLabel = if (m.radarPresence) "RADAR LOCK" else "CLEAR",
                    accent = accent,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Speed Cap",
                    value = "${m.speedCeilingPct}%",
                    subLabel = "DoA ${"%.0f".format(m.doaDeg)}°",
                    accent = MistWhite,
                    modifier = Modifier.weight(0.8f),
                )
            }
        }

        // Mode Chips Strip
        ModeSelectorStrip(uiState = uiState, actions = actions, accent = accent)

        // Drive Deck
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            accentRim = accent,
            contentPadding = 14.dp,
        ) {
            if (uiState.activeRover == RoverType.ROVER_2WD) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TacticalThumbstick(
                        title = "Throttle · Steer",
                        accent = accent,
                        size = 152.dp,
                        onVectorChange = { x, y -> actions.onJoystick(x, y, x) },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickTacticalButton(
                            label = "360° Scan",
                            icon = Icons.Rounded.Radar,
                            accent = accent,
                            active = uiState.rover2wd.spin360Active,
                            onClick = actions.onScan360,
                        )
                        QuickTacticalButton(
                            label = "Return Home",
                            icon = Icons.Rounded.Home,
                            accent = accent,
                            active = uiState.rover2wd.navGoal?.source == "return_home",
                            onClick = actions.onReturnHome,
                        )
                        QuickTacticalButton(
                            label = "Zero Odom",
                            icon = Icons.Rounded.RestartAlt,
                            accent = CloudSlate,
                            onClick = actions.onZeroOdom,
                        )
                        if (uiState.rover2wd.estopActive || uiState.rover2wd.mode == 255) {
                            Button(
                                onClick = actions.onClearEstop,
                                colors = ButtonDefaults.buttonColors(containerColor = SageMint, contentColor = VoidMist),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("CLEAR E-STOP", style = AetherHudLabel)
                            }
                        } else {
                            QuickTacticalButton(
                                label = "Tune PWM / ToF",
                                icon = Icons.Rounded.Tune,
                                accent = CloudSlate,
                                onClick = { actions.onOpenTab(AppTab.TUNE_LINK) },
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TacticalThumbstick(
                            title = "Translate X · Y",
                            accent = accent,
                            size = 136.dp,
                            onVectorChange = { x, y -> actions.onJoystick(x, y, 0f) },
                        )
                        TacticalThumbstick(
                            title = "Yaw · Gimbal",
                            accent = SageMint,
                            size = 136.dp,
                            allowY = false,
                            onVectorChange = { yawX, _ -> actions.onJoystick(0f, 0f, yawX) },
                        )
                    }

                    // Micro-Docking Nudge Strip & Quick Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("DOCK", style = AetherHudLabel.copy(fontSize = 9.sp), color = DuskSlate)
                        NudgeChip("← L", Modifier.weight(1f)) { actions.onNudgeMecanum(0f, 0.25f) }
                        NudgeChip("↑ F", Modifier.weight(1f)) { actions.onNudgeMecanum(0.25f, 0f) }
                        NudgeChip("↓ B", Modifier.weight(1f)) { actions.onNudgeMecanum(-0.25f, 0f) }
                        NudgeChip("→ R", Modifier.weight(1f)) { actions.onNudgeMecanum(0f, -0.25f) }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun LandscapeGamingCockpit(
    uiState: RoverFleetUiState,
    actions: CockpitActions,
) {
    val accent = accentForRover(uiState.activeRover)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Controller Wing
        GlassPanel(
            modifier = Modifier
                .width(156.dp)
                .fillMaxHeight(),
            accentRim = accent,
            contentPadding = 10.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StatusPill(
                    text = if (uiState.activeRover == RoverType.ROVER_2WD) "DRIVE STICK" else "TRANSLATE XY",
                    dotColor = accent,
                )
                TacticalThumbstick(
                    title = if (uiState.activeRover == RoverType.ROVER_2WD) "Throttle · Steer" else "Strafe · Fwd",
                    accent = accent,
                    size = 124.dp,
                    onVectorChange = { x, y ->
                        if (uiState.activeRover == RoverType.ROVER_2WD) actions.onJoystick(x, y, x)
                        else actions.onJoystick(x, y, 0f)
                    },
                )
                QuickTacticalButton(
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    accent = accent,
                    onClick = actions.onReturnHome,
                )
            }
        }

        // Center Optical Visor & Mode Strip
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CameraVisorCard(
                uiState = uiState,
                onOpenFullMap = { actions.onOpenTab(AppTab.HOME_MAP) },
                onOpenCameraSetup = { actions.onOpenTab(AppTab.TUNE_LINK) },
                onEnterVrMode = actions.onEnterVrMode,
                onToggleFullscreen = actions.onToggleFullscreenCam,
                onSelectVisorMode = actions.onSelectVisorMode,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            ModeSelectorStrip(uiState = uiState, actions = actions, accent = accent)
        }

        // Right Controller Wing
        GlassPanel(
            modifier = Modifier
                .width(156.dp)
                .fillMaxHeight(),
            accentRim = accent,
            contentPadding = 10.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (uiState.activeRover == RoverType.MECANUM) {
                    StatusPill(text = "YAW / DOCK", dotColor = SageMint)
                    TacticalThumbstick(
                        title = "Yaw Rotate",
                        accent = SageMint,
                        size = 124.dp,
                        allowY = false,
                        onVectorChange = { yawX, _ -> actions.onJoystick(0f, 0f, yawX) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        NudgeChip("←", Modifier.weight(1f)) { actions.onNudgeMecanum(0f, 0.25f) }
                        NudgeChip("↑", Modifier.weight(1f)) { actions.onNudgeMecanum(0.25f, 0f) }
                        NudgeChip("↓", Modifier.weight(1f)) { actions.onNudgeMecanum(-0.25f, 0f) }
                        NudgeChip("→", Modifier.weight(1f)) { actions.onNudgeMecanum(0f, -0.25f) }
                    }
                } else {
                    StatusPill(text = "ACTIONS", dotColor = accent)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickTacticalButton("360° Scan", Icons.Rounded.Radar, accent, uiState.rover2wd.spin360Active, actions.onScan360)
                        QuickTacticalButton("Zero Odom", Icons.Rounded.RestartAlt, CloudSlate, false, actions.onZeroOdom)
                        if (uiState.rover2wd.estopActive || uiState.rover2wd.mode == 255) {
                            QuickTacticalButton("Clear Stop", Icons.Rounded.Shield, SageMint, true, actions.onClearEstop)
                        } else {
                            QuickTacticalButton("Tuning", Icons.Rounded.Tune, CloudSlate, false) {
                                actions.onOpenTab(AppTab.TUNE_LINK)
                            }
                        }
                    }
                    Text(
                        text = "US ${uiState.rover2wd.frontUsMm}/${uiState.rover2wd.rearUsMm}mm",
                        style = AetherMetricSmall,
                        color = CloudSlate,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorStrip(
    uiState: RoverFleetUiState,
    actions: CockpitActions,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (uiState.activeRover == RoverType.ROVER_2WD) {
            val modes = listOf(
                0 to "Manual",
                1 to "Auto S-Curve",
                6 to "Auto Map",
                7 to "Animal",
                2 to "Eyes-Closed",
                3 to "Auto-Nav",
                5 to "Table Guard",
            )
            modes.forEach { (id, label) ->
                ModePill(
                    label = label,
                    selected = uiState.rover2wd.mode == id,
                    accent = if (id == 7) SageMint else accent,
                    onClick = { actions.onSet2wdMode(id) },
                )
            }
        } else {
            val modes = listOf(
                1 to "Holonomic",
                2 to "Strafe",
                3 to "Pivot",
                4 to "Diagonal",
                5 to "Head-Lock",
                7 to "Semi-Auto",
                9 to "VFH+ Auto",
            )
            modes.forEach { (id, label) ->
                ModePill(
                    label = label,
                    selected = uiState.mecanum.mode == id,
                    accent = accent,
                    onClick = { actions.onSetMecanumMode(id) },
                )
            }
            ModePill(
                label = if (uiState.mecanum.crashProtOn) "Crash Prot ON" else "Crash Prot OFF",
                selected = uiState.mecanum.crashProtOn,
                accent = if (uiState.mecanum.crashProtOn) SageMint else WarmSand,
                onClick = actions.onToggleMecanumCrashProt,
            )
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.20f) else InnerWell,
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.7.dp,
            color = if (selected) accent else MistBorderBottom,
        ),
    ) {
        Text(
            text = label.uppercase(),
            style = AetherHudLabel.copy(fontSize = 10.sp),
            color = if (selected) MistWhite else CloudSlate,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickTacticalButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) accent else MistBorderBottom),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (active) accent.copy(alpha = 0.16f) else InnerWell,
            contentColor = if (active) MistWhite else CloudSlate,
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, style = AetherMetricSmall.copy(fontSize = 11.5.sp), maxLines = 1)
    }
}

@Composable
private fun NudgeChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(InnerWell)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AetherMetricSmall.copy(fontSize = 11.sp), color = MistWhite)
    }
}
