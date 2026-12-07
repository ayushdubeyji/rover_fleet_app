package com.roverfleet.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.AetherMetricValue
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.DuskSlate
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistBorderTop
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.SlateGlass
import com.roverfleet.app.ui.theme.WarmSand
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    accentRim: Color? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentRim != null) {
        Brush.linearGradient(
            listOf(accentRim.copy(alpha = 0.45f), MistBorderBottom),
        )
    } else {
        Brush.linearGradient(listOf(MistBorderTop, MistBorderBottom))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(SlateGlass)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    bgColor: Color = dotColor.copy(alpha = 0.14f),
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(0.8.dp, dotColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = text,
                style = AetherHudLabel.copy(fontSize = 10.5.sp),
                color = MistWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MistWhite,
    subLabel: String? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(InnerWell)
            .border(0.9.dp, MistBorderBottom, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label.uppercase(),
                style = AetherHudLabel.copy(fontSize = 10.sp),
                color = CloudSlate,
                maxLines = 1,
            )
            Text(
                text = value,
                style = AetherMetricValue.copy(fontSize = 16.5.sp),
                color = accent,
                maxLines = 1,
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = AetherMetricSmall.copy(fontSize = 11.sp),
                    color = CloudSlate,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun TacticalThumbstick(
    title: String,
    accent: Color,
    onVectorChange: (xNorm: Float, yNorm: Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    allowY: Boolean = true,
    allowX: Boolean = true,
    gameStyle: Boolean = false,
    axisHint: String? = null,
) {
    val haptics = rememberRoverHaptics()
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }
    var lastDetentRing by remember { mutableIntStateOf(0) }
    var lastRimHapticMs by remember { mutableLongStateOf(0L) }
    var normVec by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (gameStyle) 4.dp else 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .pointerInput(allowX, allowY) {
                    val maxRadius = (this.size.width.coerceAtMost(this.size.height) * 0.35f)
                        .coerceAtLeast(24f)
                    detectDragGestures(
                        onDragStart = {
                            active = true
                            lastDetentRing = 0
                            haptics.stickEngage()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = Offset(
                                x = if (allowX) knobOffset.x + dragAmount.x else 0f,
                                y = if (allowY) knobOffset.y + dragAmount.y else 0f,
                            )
                            val dist = hypot(next.x, next.y)
                            val hitRim = dist >= maxRadius
                            val clamped = if (hitRim && dist > 0f) {
                                Offset(next.x / dist * maxRadius, next.y / dist * maxRadius)
                            } else {
                                next
                            }
                            knobOffset = clamped
                            val nx = (clamped.x / maxRadius).coerceIn(-1f, 1f)
                            val ny = (-clamped.y / maxRadius).coerceIn(-1f, 1f)
                            normVec = Offset(nx, ny)
                            val mag = hypot(nx, ny).coerceIn(0f, 1f)
                            val ring = when {
                                mag >= 0.95f -> 3
                                mag >= 0.66f -> 2
                                mag >= 0.33f -> 1
                                else -> 0
                            }
                            if (ring != lastDetentRing) {
                                if (ring == 3 && hitRim) {
                                    val nowMs = System.currentTimeMillis()
                                    if (nowMs - lastRimHapticMs > 180L) {
                                        lastRimHapticMs = nowMs
                                        haptics.stickBoundary()
                                    }
                                } else if (ring > 0) {
                                    haptics.stickDetent(ring)
                                }
                                lastDetentRing = ring
                            }
                            onVectorChange(nx, ny)
                        },
                        onDragEnd = {
                            active = false
                            knobOffset = Offset.Zero
                            normVec = Offset.Zero
                            lastDetentRing = 0
                            haptics.stickRelease()
                            onVectorChange(0f, 0f)
                        },
                        onDragCancel = {
                            active = false
                            knobOffset = Offset.Zero
                            normVec = Offset.Zero
                            lastDetentRing = 0
                            haptics.stickRelease()
                            onVectorChange(0f, 0f)
                        },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerR = this.size.minDimension * 0.47f
                val ring66 = outerR * 0.66f
                val ring33 = outerR * 0.33f
                val maxTravel = this.size.minDimension * 0.35f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (active) (if (gameStyle) 0.22f else 0.14f) else (if (gameStyle) 0.10f else 0.06f)),
                            if (gameStyle) Color(0x99070D18) else InnerWell,
                        ),
                        center = center,
                        radius = outerR,
                    ),
                    radius = outerR,
                    center = center,
                )
                drawCircle(
                    color = accent.copy(alpha = if (active) 0.78f else (if (gameStyle) 0.42f else 0.25f)),
                    radius = outerR,
                    center = center,
                    style = Stroke(width = if (gameStyle) 1.8.dp.toPx() else 1.4.dp.toPx()),
                )
                if (gameStyle) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    drawCircle(color = accent.copy(alpha = 0.22f), radius = ring66, center = center, style = Stroke(width = 1.dp.toPx(), pathEffect = dash))
                    drawCircle(color = MistBorderBottom, radius = ring33, center = center, style = Stroke(width = 0.8.dp.toPx()))
                } else {
                    drawCircle(color = MistBorderBottom, radius = ring66, center = center, style = Stroke(width = 0.8.dp.toPx()))
                }

                // Cardinal ticks (filtered for constrained axes)
                for (deg in 0 until 360 step 90) {
                    if (!allowY && (deg == 90 || deg == 270)) continue
                    if (!allowX && (deg == 0 || deg == 180)) continue
                    val rad = Math.toRadians(deg.toDouble())
                    val p0 = Offset(center.x + cos(rad).toFloat() * (outerR - 7.dp.toPx()), center.y + sin(rad).toFloat() * (outerR - 7.dp.toPx()))
                    val p1 = Offset(center.x + cos(rad).toFloat() * outerR, center.y + sin(rad).toFloat() * outerR)
                    drawLine(accent.copy(alpha = if (gameStyle) 0.70f else 0.45f), p0, p1, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                }

                // Active thrust vector arc
                val mag = (hypot(knobOffset.x, knobOffset.y) / maxTravel).coerceIn(0f, 1f)
                if (mag > 0.05f) {
                    val angleDeg = Math.toDegrees(atan2(knobOffset.y.toDouble(), knobOffset.x.toDouble())).toFloat()
                    val sweep = if (gameStyle) 36f + mag * 48f else 52f
                    drawArc(
                        color = accent.copy(alpha = 0.92f),
                        startAngle = angleDeg - sweep * 0.5f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - outerR, center.y - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = if (gameStyle) 3.8.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawLine(
                        color = accent.copy(alpha = if (gameStyle) 0.58f else 0.40f),
                        start = center,
                        end = center + knobOffset,
                        strokeWidth = if (gameStyle) 2.5.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Knob puck with game glow halo
                val puckCenter = center + knobOffset
                val puckR = this.size.minDimension * if (gameStyle) 0.175f else 0.165f
                drawCircle(
                    color = accent.copy(alpha = if (active) (if (gameStyle) 0.36f else 0.28f) else 0.16f),
                    radius = puckR + (if (gameStyle) 7.dp.toPx() else 5.dp.toPx()),
                    center = puckCenter,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2B445E), Color(0xFF101B29)),
                        center = puckCenter,
                        radius = puckR,
                    ),
                    radius = puckR,
                    center = puckCenter,
                )
                drawCircle(
                    color = if (active) accent else accent.copy(alpha = 0.78f),
                    radius = puckR,
                    center = puckCenter,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(
                    color = if (active) MistWhite else accent,
                    radius = 3.8.dp.toPx(),
                    center = puckCenter,
                )
            }
        }
        val pctLabel = if (gameStyle) {
            val dom = if (!allowY) normVec.x else if (!allowX) normVec.y else hypot(normVec.x, normVec.y).let { m -> if (normVec.y < -0.05f) -m else m }
            val pct = (dom * 100f).toInt().coerceIn(-100, 100)
            val txt = if (active && kotlin.math.abs(pct) >= 3) "${if (pct >= 0) "+" else ""}$pct%" else (axisHint ?: title)
            txt.uppercase()
        } else {
            title.uppercase()
        }
        Text(
            text = pctLabel,
            style = AetherHudLabel.copy(fontSize = if (gameStyle) 9.sp else 9.5.sp),
            color = if (active && gameStyle) accent else CloudSlate,
            maxLines = 1,
        )
    }
}

@Composable
fun Tof8x8Heatmap(
    distancesMm: List<Int>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val cells = if (distancesMm.size == 64) distancesMm else List(64) { 1800 }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "VL53L5CX 8×8 DEPTH MATRIX",
                style = AetherHudLabel,
                color = CloudSlate,
            )
            val centerDist = ((cells[27] + cells[28] + cells[35] + cells[36]) / 4.0).roundToInt()
            Text(
                text = "CTR ${centerDist} mm",
                style = AetherMetricSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.12f)
                .clip(RoundedCornerShape(14.dp))
                .background(InnerWell)
                .border(0.8.dp, MistBorderBottom, RoundedCornerShape(14.dp))
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (r in 0 until 8) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        for (c in 0 until 8) {
                            val d = cells[r * 8 + c]
                            val cellColor = tofColorForDistance(d, accent)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(cellColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (d in 1..3900) "${d / 10}" else "--",
                                    style = AetherMetricSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = if (d in 1..1400) VoidTextDark else MistWhite,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("UNITS: cm · MOUNT +50mm FWD CASTER", style = AetherHudLabel.copy(fontSize = 9.8.sp), color = CloudSlate)
            Text("45° × 45° FOV", style = AetherHudLabel.copy(fontSize = 9.8.sp), color = accent)
        }
    }
}

private val VoidTextDark = Color(0xFF070A12)

private fun tofColorForDistance(mm: Int, accent: Color): Color {
    return when {
        mm <= 0 || mm >= 3900 -> Color(0xFF151829)
        mm < 350 -> CoralCrimson.copy(alpha = 0.92f)
        mm < 720 -> accent.copy(alpha = 0.90f)
        mm < 1320 -> SageMint.copy(alpha = 0.85f)
        mm < 2100 -> Color(0xFF5B21B6)
        else -> Color(0xFF3B176E)
    }
}

@Composable
fun AttitudeHorizonGauge(
    rollDeg: Float,
    pitchDeg: Float,
    yawDeg: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(InnerWell)
                .border(1.2.dp, accent.copy(alpha = 0.4f), CircleShape),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.45f
                val pitchPx = (pitchDeg.coerceIn(-30f, 30f) / 30f) * (r * 0.55f)
                rotate(degrees = -rollDeg, pivot = c) {
                    // Horizon line
                    drawLine(
                        color = accent.copy(alpha = 0.85f),
                        start = Offset(c.x - r * 0.8f, c.y + pitchPx),
                        end = Offset(c.x + r * 0.8f, c.y + pitchPx),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    // Pitch rungs
                    drawLine(
                        color = CloudSlate.copy(alpha = 0.45f),
                        start = Offset(c.x - r * 0.35f, c.y + pitchPx - 12.dp.toPx()),
                        end = Offset(c.x + r * 0.35f, c.y + pitchPx - 12.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = CloudSlate.copy(alpha = 0.45f),
                        start = Offset(c.x - r * 0.35f, c.y + pitchPx + 12.dp.toPx()),
                        end = Offset(c.x + r * 0.35f, c.y + pitchPx + 12.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                // Fixed center aircraft/rover datum
                drawCircle(color = MistWhite, radius = 3.dp.toPx(), center = c)
                // Yaw indicator needle at rim
                val yawRad = Math.toRadians((yawDeg - 90f).toDouble())
                val tip = Offset(c.x + cos(yawRad).toFloat() * r, c.y + sin(yawRad).toFloat() * r)
                drawCircle(color = SageMint, radius = 4.dp.toPx(), center = tip)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            Text("ATTITUDE · 6-DOF AHRS", style = AetherHudLabel, color = CloudSlate)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactStat("YAW", "${"%.1f".format(yawDeg)}°", accent)
                CompactStat("PITCH", "${"%.1f".format(pitchDeg)}°", MistWhite)
                CompactStat("ROLL", "${"%.1f".format(rollDeg)}°", MistWhite)
            }
        }
    }
}

@Composable
private fun CompactStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = AetherHudLabel.copy(fontSize = 8.5.sp), color = DuskSlate)
        Text(value, style = AetherMetricValue.copy(fontSize = 14.sp), color = color)
    }
}

@Composable
fun ClearanceMeterRow(
    label: String,
    distanceMm: Int,
    accent: Color,
    maxMm: Int = 2500,
    warnMm: Int = 350,
    modifier: Modifier = Modifier,
) {
    val valid = distanceMm in 1..3800
    val frac = if (valid) (distanceMm.toFloat() / maxMm.toFloat()).coerceIn(0.03f, 1f) else 0f
    val barColor = when {
        !valid -> DuskSlate
        distanceMm <= warnMm -> CoralCrimson
        distanceMm <= warnMm * 2 -> WarmSand
        else -> accent
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = AetherHudLabel.copy(fontSize = 9.5.sp), color = CloudSlate)
            Text(
                text = if (valid) "$distanceMm mm" else "N/A",
                style = AetherMetricSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (valid) barColor else DuskSlate,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
        ) {
            drawRoundRect(
                color = InnerWell,
                cornerRadius = CornerRadius(99f, 99f),
            )
            if (frac > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(size.width * frac, size.height),
                    cornerRadius = CornerRadius(99f, 99f),
                )
            }
        }
    }
}
