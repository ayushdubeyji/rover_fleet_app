package com.roverfleet.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.model.MecanumState
import com.roverfleet.app.model.Rover2wdState
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.TofViewMode
import com.roverfleet.app.ui.components.AttitudeHorizonGauge
import com.roverfleet.app.ui.components.ClearanceMeterRow
import com.roverfleet.app.ui.components.GlassPanel
import com.roverfleet.app.ui.components.MetricTile
import com.roverfleet.app.ui.components.StatusPill
import com.roverfleet.app.ui.components.Tof3dRayVisualizer
import com.roverfleet.app.ui.components.Tof8x8Heatmap
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.AetherMetricValue
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.DuskSlate
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.WarmSand
import com.roverfleet.app.ui.theme.accentForRover
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SensorsScreen(
    uiState: RoverFleetUiState,
    onSelectTofView: (TofViewMode) -> Unit = {},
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
            Rover2wdSensorsDeck(uiState.rover2wd, uiState.tofViewMode, onSelectTofView, accent)
        } else {
            MecanumSensorsDeck(uiState.mecanum, accent)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Rover2wdSensorsDeck(
    state: Rover2wdState,
    tofViewMode: TofViewMode,
    onSelectTofView: (TofViewMode) -> Unit,
    accent: Color,
) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), accentRim = accent) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TofViewMode.entries.forEach { mode ->
                    val selected = mode == tofViewMode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectTofView(mode) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) accent.copy(alpha = 0.24f) else InnerWell,
                        border = BorderStroke(1.dp, if (selected) accent else MistBorderBottom),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                text = mode.label.uppercase(),
                                style = AetherHudLabel.copy(fontSize = 9.8.sp),
                                color = if (selected) MistWhite else CloudSlate,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            if (tofViewMode == TofViewMode.SPLIT || tofViewMode == TofViewMode.RAYS_3D) {
                Tof3dRayVisualizer(distancesMm = state.tofGridMm, accent = accent)
            }
            if (tofViewMode == TofViewMode.SPLIT || tofViewMode == TofViewMode.GRID_8X8) {
                Tof8x8Heatmap(distancesMm = state.tofGridMm, accent = accent)
            }
        }
    }

    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("DUAL ULTRASONIC + TOF CORRIDORS", style = AetherHudLabel, color = CloudSlate)
                StatusPill(
                    text = "E-STOP ${state.tuning.emergencyStopMm} mm",
                    dotColor = if (state.frontUsMm < state.tuning.emergencyStopMm) CoralCrimson else SageMint,
                )
            }
            ClearanceMeterRow("FRONT 0° HC-SR04 (5-10cm)", state.frontUsMm, accent, warnMm = state.tuning.emergencyStopMm)
            ClearanceMeterRow("REAR 180° HC-SR04 (5-10cm)", state.rearUsMm, accent, warnMm = state.tuning.emergencyStopMm)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile("TOF LEFT", "${state.clearLeftMm} mm", Modifier.weight(1f), CloudSlate)
                MetricTile("TOF CENTER", "${state.clearCenterMm} mm", Modifier.weight(1f), accent)
                MetricTile("TOF RIGHT", "${state.clearRightMm} mm", Modifier.weight(1f), CloudSlate)
            }
        }
    }

    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AttitudeHorizonGauge(
                rollDeg = state.rollDeg,
                pitchDeg = state.pitchDeg,
                yawDeg = state.yawDeg,
                accent = accent,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile("LEFT ENC / PWM", "${state.leftTicks}", Modifier.weight(1f), accent, "${state.pwmLeftPermille / 10}% PWM")
                MetricTile("RIGHT ENC / PWM", "${state.rightTicks}", Modifier.weight(1f), accent, "${state.pwmRightPermille / 10}% PWM")
                MetricTile("BATTERY RAIL", "${"%.2f".format(state.batteryMv / 1000f)} V", Modifier.weight(0.9f), SageMint, state.runtimeMode)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill("ToF 8×8", if (state.tofOk) SageMint else CoralCrimson)
                StatusPill("IMU 0x68", if (state.imuOk) SageMint else CoralCrimson)
                StatusPill(if (state.useMag) "Mag ON" else "6-DOF Damped", if (state.magOk || !state.useMag) accent else WarmSand)
                StatusPill("ESP-NOW", if (state.espnowReady) SageMint else WarmSand)
                StatusPill(if (state.encDual) "Dual Optical Enc" else "Single Enc", accent)
            }
        }
    }
}

@Composable
private fun MecanumSensorsDeck(
    state: MecanumState,
    accent: Color,
) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), accentRim = accent) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("VFH+ 12-STATE AUTONOMY", style = AetherHudLabel, color = CloudSlate)
                    Text(state.autoStateDesc, style = AetherMetricSmall, color = MistWhite)
                }
                StatusPill(state.autoStateName, SageMint)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val labels = listOf("FL PWM", "FR PWM", "RL PWM", "RR PWM")
                labels.forEachIndexed { idx, lbl ->
                    val pwm = state.wheelPwm.getOrElse(idx) { 0 }
                    MetricTile(
                        label = lbl,
                        value = "${pwm}%",
                        modifier = Modifier.weight(1f),
                        accent = if (abs(pwm) > 75) WarmSand else accent,
                    )
                }
            }
        }
    }

    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("FRONT / REAR TOF + PI CAM VISION", style = AetherHudLabel, color = CloudSlate)
                StatusPill(
                    text = if (state.radarPresence) "RADAR LOCK ${state.radarMm}mm" else "RADAR CLEAR",
                    dotColor = if (state.radarPresence) WarmSand else SageMint,
                )
            }
            ClearanceMeterRow("FRONT 0° VL53L0X", state.tofFrontMm, accent)
            ClearanceMeterRow("REAR 180° VL53L0X", state.tofRearMm, accent)
            ClearanceMeterRow("PI VISION CORRIDOR F", state.visFrontMm, SageMint)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("VIS LEFT", "${state.visLeftMm} mm", Modifier.weight(1f), CloudSlate)
                MetricTile("VIS RIGHT", "${state.visRightMm} mm", Modifier.weight(1f), CloudSlate)
                MetricTile(
                    "PI 3B+ TEMP",
                    "${"%.1f".format(state.piCamTempC)}°C",
                    Modifier.weight(1f),
                    if (state.piCamTempC > 72f) CoralCrimson else SageMint,
                    "${state.piCamResolution}",
                )
            }
        }
    }

    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Option B 3-Mic Array Acoustic DoA Radar + Attitude Horizon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DoACompassDial(doaDeg = state.doaDeg, confidence = state.doaConf, accent = accent)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("3-MIC ARRAY · DOA & VOICE AI", style = AetherHudLabel, color = CloudSlate)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column {
                            Text("AZIMUTH", style = AetherHudLabel.copy(fontSize = 8.5.sp), color = DuskSlate)
                            Text("${"%.0f".format(state.doaDeg)}°", style = AetherMetricValue.copy(fontSize = 15.sp), color = accent)
                        }
                        Column {
                            Text("CONFIDENCE", style = AetherHudLabel.copy(fontSize = 8.5.sp), color = DuskSlate)
                            Text("${(state.doaConf * 100f).toInt()}%", style = AetherMetricValue.copy(fontSize = 15.sp), color = SageMint)
                        }
                    }
                    StatusPill(text = state.voiceState, dotColor = accent)
                }
            }
            AttitudeHorizonGauge(
                rollDeg = state.rollDeg,
                pitchDeg = state.pitchDeg,
                yawDeg = state.poseYawDeg,
                accent = accent,
            )
        }
    }
}

@Composable
private fun DoACompassDial(
    doaDeg: Float,
    confidence: Float,
    accent: Color,
) {
    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(InnerWell)
            .border(1.dp, MistBorderBottom, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.42f
            drawCircle(accent.copy(alpha = 0.25f), radius = r, center = c, style = Stroke(1.dp.toPx()))
            // Mic triangle nodes (0, -120, +120)
            listOf(-90, 30, 150).forEach { a ->
                val rad = Math.toRadians(a.toDouble())
                val pt = Offset(c.x + cos(rad).toFloat() * (r * 0.55f), c.y + sin(rad).toFloat() * (r * 0.55f))
                drawCircle(CloudSlate.copy(alpha = 0.7f), radius = 2.5.dp.toPx(), center = pt)
            }
            drawArc(
                color = accent.copy(alpha = 0.35f + confidence.coerceIn(0f, 1f) * 0.5f),
                startAngle = doaDeg - 90f - 18f,
                sweepAngle = 36f,
                useCenter = true,
                topLeft = c - Offset(r, r),
                size = Size(r * 2f, r * 2f),
            )
            val azRad = Math.toRadians((doaDeg - 90f).toDouble())
            val tip = Offset(c.x + cos(azRad).toFloat() * r, c.y + sin(azRad).toFloat() * r)
            drawLine(accent, c, tip, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
