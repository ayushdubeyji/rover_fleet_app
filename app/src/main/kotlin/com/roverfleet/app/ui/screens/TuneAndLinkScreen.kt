package com.roverfleet.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.model.EndpointConfig
import com.roverfleet.app.model.Rover2wdState
import com.roverfleet.app.model.Rover2wdTuning
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.ui.components.GlassPanel
import com.roverfleet.app.ui.components.StatusPill
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.DuskSlate
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.VoidMist
import com.roverfleet.app.ui.theme.WarmSand
import com.roverfleet.app.ui.theme.accentForRover
import kotlin.math.roundToInt

data class TuneAndLinkActions(
    val onUpdate2wdTuning: ((Rover2wdTuning) -> Rover2wdTuning) -> Unit,
    val onSwitch2wdRuntime: (String) -> Unit,
    val onToggle2wdTofFlip: () -> Unit = {},
    val onUpdateMecanumSpeed: (Int) -> Unit,
    val onUpdateMecanumTrims: (Int, Int, Int) -> Unit,
    val onUpdateGimbal: (Int, Int) -> Unit,
    val onToggleCrashProt: () -> Unit,
    val onSetPiCamResolution: (String) -> Unit,
    val onToggleInvertVrPan: () -> Unit = {},
    val onToggleInvertVrTilt: () -> Unit = {},
    val onApplyEndpoints: (EndpointConfig) -> Unit,
    val onTestFleetLinks: (EndpointConfig) -> Unit = {},
)

@Composable
fun TuneAndLinkScreen(
    uiState: RoverFleetUiState,
    actions: TuneAndLinkActions,
    modifier: Modifier = Modifier,
) {
    val accent = accentForRover(uiState.activeRover)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (uiState.activeRover == RoverType.ROVER_2WD) {
            Rover2wdTuningCard(
                state = uiState.rover2wd,
                accent = accent,
                onUpdate = actions.onUpdate2wdTuning,
                onSwitchRuntime = actions.onSwitch2wdRuntime,
                onToggleTofFlip = actions.onToggle2wdTofFlip,
            )
        } else {
            MecanumTuningCard(
                uiState = uiState,
                accent = accent,
                actions = actions,
            )
        }

        FleetConnectionsCard(
            uiState = uiState,
            accent = accent,
            onApply = actions.onApplyEndpoints,
            onTestLinks = actions.onTestFleetLinks,
        )

        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun Rover2wdTuningCard(
    state: Rover2wdState,
    accent: Color,
    onUpdate: ((Rover2wdTuning) -> Rover2wdTuning) -> Unit,
    onSwitchRuntime: (String) -> Unit,
    onToggleTofFlip: () -> Unit = {},
) {
    val t = state.tuning
    GlassPanel(modifier = Modifier.fillMaxWidth(), accentRim = accent) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("2WD MOTOR & SENSOR TUNING", style = AetherHudLabel, color = accent)
                if (t.maxPwmPct > 85) {
                    StatusPill("BOOST >85%", WarmSand)
                }
            }

            // Max PWM Cap 15..95% + Presets
            LabeledSlider(
                label = "Max PWM Cap",
                valueText = "${t.maxPwmPct}%",
                value = t.maxPwmPct.toFloat(),
                range = 15f..95f,
                accent = if (t.maxPwmPct > 85) WarmSand else accent,
                onValueChange = { v -> onUpdate { it.copy(maxPwmPct = v.roundToInt().coerceIn(15, 95)) } },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onUpdate { it.copy(maxPwmPct = 85) } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, if (t.maxPwmPct == 85) accent else MistBorderBottom),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("85% Default", style = AetherMetricSmall, color = MistWhite)
                }
                OutlinedButton(
                    onClick = { onUpdate { it.copy(maxPwmPct = 95) } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, if (t.maxPwmPct == 95) WarmSand else MistBorderBottom),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("95% Boost", style = AetherMetricSmall, color = WarmSand)
                }
            }

            LabeledSlider(
                label = "S-Curve Gain (Kp)",
                valueText = "%.2f".format(t.scurveKp),
                value = t.scurveKp,
                range = 0.10f..2.50f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(scurveKp = (v * 20f).roundToInt() / 20f) } },
            )
            LabeledSlider(
                label = "E-Stop Dist",
                valueText = "${t.emergencyStopMm} mm",
                value = t.emergencyStopMm.toFloat(),
                range = 100f..800f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(emergencyStopMm = (v / 10f).roundToInt() * 10) } },
            )
            LabeledSlider(
                label = "ToF Pitch Offset",
                valueText = "${"%.1f".format(t.tofPitchDeg)}°",
                value = t.tofPitchDeg,
                range = -25f..25f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(tofPitchDeg = (v * 2f).roundToInt() / 2f) } },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    LabeledSlider(
                        label = "Left Trim",
                        valueText = "${t.leftTrimPct}%",
                        value = t.leftTrimPct.toFloat(),
                        range = -30f..30f,
                        accent = accent,
                        onValueChange = { v -> onUpdate { it.copy(leftTrimPct = v.roundToInt()) } },
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    LabeledSlider(
                        label = "Right Trim",
                        valueText = "${t.rightTrimPct}%",
                        value = t.rightTrimPct.toFloat(),
                        range = -30f..30f,
                        accent = accent,
                        onValueChange = { v -> onUpdate { it.copy(rightTrimPct = v.roundToInt()) } },
                    )
                }
            }

            // Track width + Encoder slots
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    LabeledSlider(
                        label = "Wheel Track",
                        valueText = "${"%.3f".format(t.wheelSeparationM)} m",
                        value = t.wheelSeparationM,
                        range = 0.08f..0.30f,
                        accent = accent,
                        onValueChange = { v -> onUpdate { it.copy(wheelSeparationM = (v * 500f).roundToInt() / 500f) } },
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    LabeledSlider(
                        label = "Encoder Slots",
                        valueText = "${t.encoderSlots}",
                        value = t.encoderSlots.toFloat(),
                        range = 4f..60f,
                        accent = accent,
                        onValueChange = { v -> onUpdate { it.copy(encoderSlots = v.roundToInt()) } },
                    )
                }
            }

            ToggleRow("Left Motor Invert", t.invertLeft, accent) { chk -> onUpdate { it.copy(invertLeft = chk) } }
            ToggleRow("Right Motor Invert", t.invertRight, accent) { chk -> onUpdate { it.copy(invertRight = chk) } }
            ToggleRow("Mag Yaw Fusion (false = 6-DOF Damped)", t.useMagnetometer, accent) { chk -> onUpdate { it.copy(useMagnetometer = chk) } }
            ToggleRow("Single Encoder Mirror", t.singleEncoder, accent) { chk -> onUpdate { it.copy(singleEncoder = chk) } }
            ToggleRow("I2C Fast Mode+ 1 MHz", t.i2c1Mhz, accent) { chk -> onUpdate { it.copy(i2c1Mhz = chk) } }
            ToggleRow("ToF Mount Flip 180°", state.tofYawDeg >= 90f, accent) { onToggleTofFlip() }

            // 2WD Runtime Transport Mode Switcher
            Text("2WD TRANSPORT BRIDGE", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = DuskSlate)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("udp_live" to "UDP / ESP32", "serial_live" to "USB Serial", "sim" to "Sim").forEach { (id, lbl) ->
                    val active = state.runtimeMode == id
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSwitchRuntime(id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) accent.copy(alpha = 0.20f) else InnerWell,
                        border = BorderStroke(0.9.dp, if (active) accent else MistBorderBottom),
                    ) {
                        Text(
                            text = lbl,
                            style = AetherMetricSmall.copy(fontSize = 11.sp),
                            color = if (active) MistWhite else CloudSlate,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MecanumTuningCard(
    uiState: RoverFleetUiState,
    accent: Color,
    actions: TuneAndLinkActions,
) {
    val m = uiState.mecanum
    GlassPanel(modifier = Modifier.fillMaxWidth(), accentRim = accent) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("MECANUM KINEMATICS, GIMBAL & PI CAM", style = AetherHudLabel, color = accent)

            LabeledSlider(
                label = "Speed Ceiling",
                valueText = "${m.speedCeilingPct}%",
                value = m.speedCeilingPct.toFloat(),
                range = 5f..100f,
                accent = accent,
                onValueChange = { v -> actions.onUpdateMecanumSpeed(((v / 5f).roundToInt() * 5).coerceIn(5, 100)) },
            )
            LabeledSlider(
                label = "Forward Trim",
                valueText = "${m.trimVx}%",
                value = m.trimVx.toFloat(),
                range = -20f..20f,
                accent = accent,
                onValueChange = { v -> actions.onUpdateMecanumTrims(v.roundToInt(), m.trimVy, m.trimVz) },
            )
            LabeledSlider(
                label = "Strafe Trim",
                valueText = "${m.trimVy}%",
                value = m.trimVy.toFloat(),
                range = -20f..20f,
                accent = accent,
                onValueChange = { v -> actions.onUpdateMecanumTrims(m.trimVx, v.roundToInt(), m.trimVz) },
            )
            LabeledSlider(
                label = "Yaw Drift Trim",
                valueText = "${m.trimVz}%",
                value = m.trimVz.toFloat(),
                range = -20f..20f,
                accent = accent,
                onValueChange = { v -> actions.onUpdateMecanumTrims(m.trimVx, m.trimVy, v.roundToInt()) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { actions.onUpdateMecanumTrims(0, 0, 0) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, MistBorderBottom),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Zero Trims", style = AetherMetricSmall, color = CloudSlate)
                }
                OutlinedButton(
                    onClick = { actions.onUpdateGimbal(1500, 1500) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Center Gimbal", style = AetherMetricSmall, color = MistWhite)
                }
            }

            LabeledSlider(
                label = "Gimbal Pan (GP4)",
                valueText = "${m.panUs} µs",
                value = m.panUs.toFloat(),
                range = 1000f..2000f,
                accent = SageMint,
                onValueChange = { v -> actions.onUpdateGimbal(v.roundToInt(), m.tiltUs) },
            )
            LabeledSlider(
                label = "Gimbal Tilt (GP5)",
                valueText = "${m.tiltUs} µs",
                value = m.tiltUs.toFloat(),
                range = 1000f..2000f,
                accent = SageMint,
                onValueChange = { v -> actions.onUpdateGimbal(m.panUs, v.roundToInt()) },
            )
            ToggleRow("Crash Protection (ToF + Pi Cam Reflex)", m.crashProtOn, SageMint) {
                actions.onToggleCrashProt()
            }
            ToggleRow("Invert VR Head-Track Pan", uiState.invertVrPan, accent) {
                actions.onToggleInvertVrPan()
            }
            ToggleRow("Invert VR Head-Track Tilt", uiState.invertVrTilt, accent) {
                actions.onToggleInvertVrTilt()
            }
            Text("PI 3B+ CAMERA RESOLUTION", style = AetherHudLabel.copy(fontSize = 9.5.sp), color = DuskSlate)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("1280x720", "640x480").forEach { res ->
                    val sel = m.piCamResolution == res
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { actions.onSetPiCamResolution(res) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) accent.copy(alpha = 0.2f) else InnerWell,
                        border = BorderStroke(0.9.dp, if (sel) accent else MistBorderBottom),
                    ) {
                        Text(
                            text = res,
                            style = AetherMetricSmall,
                            color = if (sel) MistWhite else CloudSlate,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FleetConnectionsCard(
    uiState: RoverFleetUiState,
    accent: Color,
    onApply: (EndpointConfig) -> Unit,
    onTestLinks: (EndpointConfig) -> Unit,
) {
    val config = uiState.endpoints
    val health = uiState.linkHealth
    var draft by remember(config) { mutableStateOf(config) }

    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("FLEET NETWORK & CAMERA LINKS", style = AetherHudLabel, color = CloudSlate)
                StatusPill(
                    text = if (draft.demoMode) "DEMO SIM" else "LIVE LAN",
                    dotColor = if (draft.demoMode) WarmSand else SageMint,
                )
            }

            ToggleRow("Interactive Demo Simulator (No Hardware Required)", draft.demoMode, WarmSand) { chk ->
                draft = draft.copy(demoMode = chk)
                onApply(draft)
            }

            EndpointField("Rover 2WD Host (:8080)", draft.rover2wdHost) { draft = draft.copy(rover2wdHost = it) }
            EndpointField("Rover 2WD Camera Snapshot / MJPEG URL (optional)", draft.rover2wdCamUrl) {
                draft = draft.copy(rover2wdCamUrl = it)
            }
            EndpointField("Mecanum Hub Host (:8090)", draft.mecanumHost) { draft = draft.copy(mecanumHost = it) }
            EndpointField("Pi 3B+ Camera Host (:8081)", draft.piCamHost) { draft = draft.copy(piCamHost = it) }
            EndpointField("Shared Home VIO Hub (localhost via ADB / LAN IP)", draft.vioHubHost) {
                draft = draft.copy(vioHubHost = it)
            }

            // Live Link Diagnostic Pills
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill("2WD", linkDotColor(health.rover2wdOk), Modifier.weight(1f))
                StatusPill("MEC", linkDotColor(health.mecanumOk), Modifier.weight(1f))
                StatusPill("CAM", linkDotColor(health.piCamOk), Modifier.weight(1f))
                StatusPill("VIO", linkDotColor(health.vioHubOk), Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onTestLinks(draft) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(0.95f),
                ) {
                    Text("TEST LINKS", style = AetherHudLabel, color = accent, maxLines = 1)
                }
                Button(
                    onClick = { onApply(draft.copy(demoMode = false)) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidMist),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.25f),
                ) {
                    Text("APPLY & CONNECT LIVE", style = AetherHudLabel, maxLines = 1)
                }
            }
        }
    }
}

private fun linkDotColor(ok: Boolean?): Color = when (ok) {
    true -> SageMint
    false -> com.roverfleet.app.ui.theme.CoralCrimson
    null -> DuskSlate
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = AetherMetricSmall, color = CloudSlate)
            Text(valueText, style = AetherMetricSmall, color = MistWhite)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = InnerWell,
            ),
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AetherMetricSmall, color = CloudSlate, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidMist,
                checkedTrackColor = accent,
                uncheckedThumbColor = CloudSlate,
                uncheckedTrackColor = InnerWell,
            ),
        )
    }
}

@Composable
private fun EndpointField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = AetherHudLabel.copy(fontSize = 9.sp)) },
        singleLine = true,
        textStyle = AetherMetricSmall.copy(color = MistWhite),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SageMint,
            unfocusedBorderColor = MistBorderBottom,
            focusedLabelColor = SageMint,
            unfocusedLabelColor = DuskSlate,
            cursorColor = SageMint,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
