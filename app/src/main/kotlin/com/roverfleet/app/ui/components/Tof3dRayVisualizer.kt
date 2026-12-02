package com.roverfleet.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.DuskSlate
import com.roverfleet.app.ui.theme.ElectricViolet
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.SharpOrange
import com.roverfleet.app.ui.theme.WarmSand
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private data class Vec3f(val x: Float, val y: Float, val z: Float)

private data class RayEndpoint(
    val endCam: Vec3f,
    val startScreen: Offset,
    val endScreen: Offset,
    val color: Color,
    val distMm: Int,
)

private fun timBeamColor(distMm: Int, maxRangeMm: Int): Color {
    if (distMm <= 0 || distMm >= 3900) return ElectricViolet.copy(alpha = 0.55f)
    val t = (distMm.toFloat() / maxRangeMm.toFloat()).coerceIn(0f, 1f)
    return when {
        t < 0.35f -> SageMint
        t < 0.62f -> WarmSand
        t < 0.85f -> SharpOrange
        else -> CoralCrimson
    }
}

@Composable
fun Tof3dRayVisualizer(
    distancesMm: List<Int>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val cells = if (distancesMm.size == 64) distancesMm else List(64) { 1800 }
    var azimuthDeg by remember { mutableFloatStateOf(-42f) }
    var elevationDeg by remember { mutableFloatStateOf(24f) }
    var maxWorkingMm by remember { mutableIntStateOf(2200) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "3D 64-RAY PERSPECTIVE FRUSTUM",
                style = AetherHudLabel,
                color = MistWhite,
            )
            Text(
                text = "AZ ${azimuthDeg.roundToInt()}° · EL ${elevationDeg.roundToInt()}°",
                style = AetherMetricSmall,
                color = accent,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF04070D))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        azimuthDeg = (azimuthDeg + dragAmount.x * 0.45f).coerceIn(-135f, 135f)
                        elevationDeg = (elevationDeg + dragAmount.y * 0.35f).coerceIn(-55f, 65f)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val yaw = Math.toRadians(azimuthDeg.toDouble()).toFloat()
                val pitch = Math.toRadians(elevationDeg.toDouble()).toFloat()
                val cy = cos(yaw)
                val sy = sin(yaw)
                val cp = cos(pitch)
                val sp = sin(pitch)

                // Pivot at mid-beam forward from PCB sensor so sensor sits near lower foreground
                val pivot = Vec3f(0f, 0f, 0.55f)
                val camDist = 2.65f
                val focal = size.minDimension * 1.15f
                val cxScreen = size.width * 0.50f
                val cyScreen = size.height * 0.54f

                fun toCam(p: Vec3f): Vec3f {
                    val dx = p.x - pivot.x
                    val dy = p.y - pivot.y
                    val dz = p.z - pivot.z
                    // Rotate Y (azimuth)
                    val x1 = dx * cy + dz * sy
                    val z1 = -dx * sy + dz * cy
                    // Rotate X (elevation)
                    val y2 = dy * cp - z1 * sp
                    val z2 = dy * sp + z1 * cp + camDist
                    return Vec3f(x1, y2, z2.coerceAtLeast(0.25f))
                }

                fun proj(camPt: Vec3f): Offset {
                    val scale = focal / camPt.z
                    return Offset(cxScreen + camPt.x * scale, cyScreen - camPt.y * scale)
                }

                fun drawLine3d(a: Vec3f, b: Vec3f, color: Color, widthDp: Float = 1.4f) {
                    val pa = proj(toCam(a))
                    val pb = proj(toCam(b))
                    drawLine(color = color, start = pa, end = pb, strokeWidth = widthDp.dp.toPx(), cap = StrokeCap.Round)
                }

                // Subtle 3D floor grid plane at Z = 0..2.2m, Y = -0.35m
                val floorY = -0.26f
                val gridColor = MistBorderBottom.copy(alpha = 0.28f)
                for (gx in -4..4) {
                    val xm = gx * 0.35f
                    drawLine3d(Vec3f(xm, floorY, -0.3f), Vec3f(xm, floorY, 2.4f), gridColor, 0.8f)
                }
                for (gz in 0..7) {
                    val zm = -0.3f + gz * 0.35f
                    drawLine3d(Vec3f(-1.4f, floorY, zm), Vec3f(1.4f, floorY, zm), gridColor, 0.8f)
                }

                // Draw Tim-style Wireframe VL53L5CX PCB at Z = 0 (neon mint wireframe)
                val pcbColor = SageMint.copy(alpha = 0.92f)
                val pw = 0.19f
                val ph = 0.11f
                val pt = -0.025f
                val boardPts = listOf(
                    Vec3f(-pw, -ph, pt), Vec3f(pw, -ph, pt),
                    Vec3f(pw, ph, pt), Vec3f(-pw, ph, pt),
                )
                for (i in 0 until 4) {
                    val a = boardPts[i]
                    val b = boardPts[(i + 1) % 4]
                    drawLine3d(a, b, pcbColor, 1.5f)
                    drawLine3d(Vec3f(a.x, a.y, 0f), Vec3f(b.x, b.y, 0f), pcbColor, 1.5f)
                    drawLine3d(a, Vec3f(a.x, a.y, 0f), pcbColor, 1.2f)
                }
                // Optical emitter/receiver module box on front face of PCB
                val mw = 0.055f
                val mh = 0.032f
                val md = 0.028f
                val modFront = listOf(
                    Vec3f(-mw, -mh, md), Vec3f(mw, -mh, md),
                    Vec3f(mw, mh, md), Vec3f(-mw, mh, md),
                )
                for (i in 0 until 4) {
                    val a = modFront[i]
                    val b = modFront[(i + 1) % 4]
                    drawLine3d(Vec3f(a.x, a.y, 0f), a, pcbColor, 1.3f)
                    drawLine3d(a, b, pcbColor, 1.4f)
                }
                // Mounting ear loops on left & right sides
                listOf(-pw - 0.045f, pw + 0.045f).forEach { ex ->
                    for (s in 0 until 12) {
                        val a0 = (s / 12.0 * 2.0 * Math.PI).toFloat()
                        val a1 = ((s + 1) / 12.0 * 2.0 * Math.PI).toFloat()
                        drawLine3d(
                            Vec3f(ex + cos(a0) * 0.042f, sin(a0) * 0.042f, 0f),
                            Vec3f(ex + cos(a1) * 0.042f, sin(a1) * 0.042f, 0f),
                            pcbColor,
                            1.2f,
                        )
                    }
                }
                // Rear header pin leads (6 pins extending behind Z < 0)
                for (pin in 0 until 6) {
                    val px = -0.10f + pin * 0.04f
                    drawLine3d(Vec3f(px, -ph * 0.72f, pt), Vec3f(px, -ph * 0.72f - 0.16f, pt - 0.24f), pcbColor, 1.1f)
                }

                // Compute 64 laser rays & sort far-to-near (painter's algorithm)
                val originCam = toCam(Vec3f(0f, 0f, md))
                val originScreen = proj(originCam)
                val zoneStepDeg = 5.625f
                val maxM = (maxWorkingMm / 1000f).coerceAtLeast(0.3f)
                val rays = ArrayList<RayEndpoint>(64)

                for (r in 0 until 8) {
                    val pitchZoneRad = Math.toRadians(((3.5f - r) * zoneStepDeg).toDouble()).toFloat()
                    val ty = tan(pitchZoneRad)
                    for (c in 0 until 8) {
                        val yawZoneRad = Math.toRadians(((c - 3.5f) * zoneStepDeg).toDouble()).toFloat()
                        val tx = tan(yawZoneRad)
                        val invNorm = 1f / sqrt(tx * tx + ty * ty + 1f)
                        val rawMm = cells[r * 8 + c]
                        val clippedM = (rawMm / 1000f).coerceIn(0.05f, maxM)
                        val worldEnd = Vec3f(tx * invNorm * clippedM, ty * invNorm * clippedM, invNorm * clippedM + md)
                        val endCam = toCam(worldEnd)
                        rays.add(
                            RayEndpoint(
                                endCam = endCam,
                                startScreen = originScreen,
                                endScreen = proj(endCam),
                                color = timBeamColor(rawMm, maxWorkingMm),
                                distMm = rawMm,
                            ),
                        )
                    }
                }

                rays.sortedByDescending { it.endCam.z }.forEach { ray ->
                    drawLine(
                        color = ray.color.copy(alpha = 0.78f),
                        start = ray.startScreen,
                        end = ray.endScreen,
                        strokeWidth = 1.25.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    val dotSz = 5.dp.toPx()
                    drawRect(
                        color = ray.color,
                        topLeft = Offset(ray.endScreen.x - dotSz / 2f, ray.endScreen.y - dotSz / 2f),
                        size = Size(dotSz, dotSz),
                    )
                }
            }

            Text(
                text = "DRAG TO ORBIT · 64 BEAMS",
                style = AetherHudLabel.copy(fontSize = 9.5.sp),
                color = DuskSlate,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            )
            Text(
                text = "RANGE CAP ${maxWorkingMm} mm",
                style = AetherHudLabel.copy(fontSize = 9.5.sp),
                color = SageMint,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            )
        }

        // Orbit & Range Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Orbit Azimuth (${azimuthDeg.roundToInt()}°)", style = AetherMetricSmall.copy(fontSize = 11.5.sp), color = CloudSlate)
                Slider(
                    value = azimuthDeg,
                    onValueChange = { azimuthDeg = it },
                    valueRange = -135f..135f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = InnerWell),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Max Working Dist (${maxWorkingMm} mm)", style = AetherMetricSmall.copy(fontSize = 11.5.sp), color = CloudSlate)
                Slider(
                    value = maxWorkingMm.toFloat(),
                    onValueChange = { maxWorkingMm = ((it / 100f).roundToInt() * 100).coerceIn(400, 3500) },
                    valueRange = 400f..3500f,
                    colors = SliderDefaults.colors(thumbColor = SageMint, activeTrackColor = SageMint, inactiveTrackColor = InnerWell),
                )
            }
        }

        // Accurate Hardware Spec & Beam Legend
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(InnerWell)
                .border(0.8.dp, MistBorderBottom, RoundedCornerShape(12.dp))
                .padding(horizontal = 11.dp, vertical = 9.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "SPEC: VL53L5CX 8×8 Multizone · 45°×45° FoV (5.625°/ray) · 1 MHz I²C",
                    style = AetherMetricSmall.copy(fontSize = 12.sp),
                    color = MistWhite,
                )
                Text(
                    text = "MOUNT: Front midline (+50 mm fwd, 15 mm aft of nose above caster) · Pitch-compensated",
                    style = AetherMetricSmall.copy(fontSize = 11.5.sp),
                    color = CloudSlate,
                )
                Text(
                    text = "BEAMS: Near (<35%) Mint · Mid Sand · Alert Orange · Far (>85%) Crimson",
                    style = AetherHudLabel.copy(fontSize = 10.sp),
                    color = WarmSand,
                )
            }
        }
    }
}
