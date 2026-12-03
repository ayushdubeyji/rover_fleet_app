package com.roverfleet.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.model.CostmapOverlayMode
import com.roverfleet.app.model.MapBrushMode
import com.roverfleet.app.model.NavGoalPoint
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.SharedHomeMapState
import com.roverfleet.app.model.VisorMode
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.CelestialIndigo
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.DuskSlate
import com.roverfleet.app.ui.theme.GlacierTeal
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistBorderTop
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.SlateGlass
import com.roverfleet.app.ui.theme.WarmSand
import com.roverfleet.app.ui.theme.accentForRover
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun buildGridImageBitmap(map: SharedHomeMapState): ImageBitmap {
    val w = map.widthPx.coerceAtLeast(1)
    val h = map.heightPx.coerceAtLeast(1)
    val pixels = IntArray(w * h)
    val wallSet = map.virtualWallIndices
    val expected = w * h

    // Color ARGB constants (Nav2/ROS convention: screen top row = world y_max)
    val colUnknown = 0xFF0C141E.toInt()
    val colFree = 0xFF1B2B3D.toInt()
    val colMid = 0xFF334A61.toInt()
    val colOcc = 0xFFE3F1FA.toInt()
    val colWall = 0xFFF5B869.toInt()

    for (gy in 0 until h) {
        val bitmapRow = h - 1 - gy
        val srcRowOffset = gy * w
        val dstRowOffset = bitmapRow * w
        for (gx in 0 until w) {
            val srcIdx = srcRowOffset + gx
            val pixel = when {
                srcIdx in wallSet -> colWall
                srcIdx >= map.cells.size || srcIdx >= expected -> colUnknown
                else -> {
                    val v = map.cells[srcIdx].toInt()
                    when {
                        v < 0 -> colUnknown
                        v >= 65 -> colOcc
                        v <= 20 -> colFree
                        else -> colMid
                    }
                }
            }
            pixels[dstRowOffset + gx] = pixel
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
fun SharedOccupancyMapCanvas(
    uiState: RoverFleetUiState,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onMapTapOrStroke: (x0M: Float, y0M: Float, x1M: Float, y1M: Float) -> Unit = { _, _, _, _ -> },
) {
    val map = uiState.sharedMap
    val mapImage = remember(map.widthPx, map.heightPx, map.mapRevision) {
        buildGridImageBitmap(map)
    }

    var userScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var lastWorldPt by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    val activeAccent = accentForRover(uiState.activeRover)
    val pose2wd = Triple(uiState.rover2wd.poseX, uiState.rover2wd.poseY, uiState.rover2wd.poseYawDeg)
    val poseMec = Triple(uiState.mecanum.poseX, uiState.mecanum.poseY, uiState.mecanum.poseYawDeg)
    val activePose = if (uiState.activeRover == RoverType.ROVER_2WD) pose2wd else poseMec
    val activeTrail = if (uiState.activeRover == RoverType.ROVER_2WD) uiState.rover2wd.breadcrumbs else uiState.mecanum.pathTrail

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0A111A))
            .border(1.dp, MistBorderTop.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .let { base ->
                    if (!interactive) {
                        base
                    } else {
                        base
                            .pointerInput(uiState.mapBrushMode, map.originXM, map.originYM, map.widthPx, map.heightPx) {
                                if (uiState.mapBrushMode == MapBrushMode.NAV_GOAL) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        userScale = (userScale * zoom).coerceIn(0.8f, 4.5f)
                                        panOffset += pan
                                    }
                                }
                            }
                            .pointerInput(uiState.mapBrushMode, map.originXM, map.originYM, map.widthPx, map.heightPx, userScale, panOffset) {
                                if (uiState.mapBrushMode == MapBrushMode.NAV_GOAL) {
                                    detectTapGestures { pos ->
                                        val wPt = screenToWorld(pos, Size(size.width.toFloat(), size.height.toFloat()), map, userScale, panOffset)
                                        onMapTapOrStroke(wPt.first, wPt.second, wPt.first, wPt.second)
                                    }
                                } else {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val wPt = screenToWorld(start, Size(size.width.toFloat(), size.height.toFloat()), map, userScale, panOffset)
                                            lastWorldPt = wPt
                                            onMapTapOrStroke(wPt.first, wPt.second, wPt.first, wPt.second)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val wPt = screenToWorld(change.position, Size(size.width.toFloat(), size.height.toFloat()), map, userScale, panOffset)
                                            val prev = lastWorldPt ?: wPt
                                            onMapTapOrStroke(prev.first, prev.second, wPt.first, wPt.second)
                                            lastWorldPt = wPt
                                        },
                                        onDragEnd = { lastWorldPt = null },
                                        onDragCancel = { lastWorldPt = null },
                                    )
                                }
                            }
                    }
                },
        ) {
            val geom = computeMapViewTransform(size, map, userScale, panOffset)
            // 1. Occupancy bitmap
            drawImage(
                image = mapImage,
                dstOffset = IntOffset(geom.dstLeft.roundToInt(), geom.dstTop.roundToInt()),
                dstSize = IntSize(geom.dstWidth.roundToInt().coerceAtLeast(1), geom.dstHeight.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None,
            )

            // 2. Subtle 0.5m world coordinate grid & origin axes
            drawWorldGrid(geom, map)

            // 3. Mecanum detected obstacle scatter dots
            uiState.mecanum.obstacleDots.forEach { (ox, oy) ->
                val p = worldToScreen(ox, oy, geom, map)
                drawCircle(color = WarmSand.copy(alpha = 0.72f), radius = 3.5.dp.toPx(), center = p)
            }

            // 4. Trajectory ribbon (VIO + Active rover breadcrumbs)
            drawTrail(map.trajectory, CloudSlate.copy(alpha = 0.40f), 1.6.dp.toPx(), geom, map)
            drawTrail(activeTrail, activeAccent.copy(alpha = 0.85f), 2.4.dp.toPx(), geom, map)

            // 5. Nav2 Goal Beacon (when 2WD has an active goal)
            uiState.rover2wd.navGoal?.let { goal ->
                drawGoalBeacon(goal, SageMint, geom, map)
            }

            // 6. Dual-Rover Footprint & Costmap Inflation Preview
            when (uiState.costmapOverlayMode) {
                CostmapOverlayMode.ACTIVE -> {
                    drawRoverFootprint(
                        rover = uiState.activeRover,
                        pose = activePose,
                        pxPerMeter = geom.pxPerMeter,
                        screenPos = worldToScreen(activePose.first, activePose.second, geom, map),
                        accent = activeAccent,
                        isPrimary = true,
                    )
                }

                CostmapOverlayMode.ROVER_2WD -> {
                    drawRoverFootprint(
                        RoverType.ROVER_2WD,
                        pose2wd,
                        geom.pxPerMeter,
                        worldToScreen(pose2wd.first, pose2wd.second, geom, map),
                        GlacierTeal,
                        isPrimary = true,
                    )
                }

                CostmapOverlayMode.MECANUM -> {
                    drawRoverFootprint(
                        RoverType.MECANUM,
                        poseMec,
                        geom.pxPerMeter,
                        worldToScreen(poseMec.first, poseMec.second, geom, map),
                        CelestialIndigo,
                        isPrimary = true,
                    )
                }

                CostmapOverlayMode.BOTH -> {
                    val inactive = if (uiState.activeRover == RoverType.ROVER_2WD) RoverType.MECANUM else RoverType.ROVER_2WD
                    val inactivePose = if (inactive == RoverType.ROVER_2WD) pose2wd else poseMec
                    drawRoverFootprint(
                        inactive,
                        inactivePose,
                        geom.pxPerMeter,
                        worldToScreen(inactivePose.first, inactivePose.second, geom, map),
                        accentForRover(inactive).copy(alpha = 0.65f),
                        isPrimary = false,
                    )
                    drawRoverFootprint(
                        uiState.activeRover,
                        activePose,
                        geom.pxPerMeter,
                        worldToScreen(activePose.first, activePose.second, geom, map),
                        activeAccent,
                        isPrimary = true,
                    )
                }
            }
        }

        if (interactive && (userScale != 1f || panOffset != Offset.Zero)) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SlateGlass)
                    .border(0.8.dp, MistBorderBottom, RoundedCornerShape(999.dp))
                    .clickable {
                        userScale = 1f
                        panOffset = Offset.Zero
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Reset map view", tint = activeAccent, modifier = Modifier.size(14.dp))
                Text("CENTER", style = AetherHudLabel.copy(fontSize = 9.sp), color = MistWhite)
            }
        }
    }
}

private data class MapCanvasGeom(
    val dstLeft: Float,
    val dstTop: Float,
    val dstWidth: Float,
    val dstHeight: Float,
    val pxPerMeter: Float,
)

private fun computeMapViewTransform(
    canvasSize: Size,
    map: SharedHomeMapState,
    userScale: Float,
    panOffset: Offset,
): MapCanvasGeom {
    val worldW = (map.widthPx * map.resolutionM).coerceAtLeast(0.5f)
    val worldH = (map.heightPx * map.resolutionM).coerceAtLeast(0.5f)
    val fitScale = minOf(canvasSize.width / worldW, canvasSize.height / worldH) * userScale
    val dstW = worldW * fitScale
    val dstH = worldH * fitScale
    val dstLeft = (canvasSize.width - dstW) / 2f + panOffset.x
    val dstTop = (canvasSize.height - dstH) / 2f + panOffset.y
    return MapCanvasGeom(dstLeft, dstTop, dstW, dstH, fitScale)
}

private fun worldToScreen(wx: Float, wy: Float, geom: MapCanvasGeom, map: SharedHomeMapState): Offset {
    val worldH = map.heightPx * map.resolutionM
    val sx = geom.dstLeft + (wx - map.originXM) * geom.pxPerMeter
    val sy = geom.dstTop + (map.originYM + worldH - wy) * geom.pxPerMeter
    return Offset(sx, sy)
}

private fun screenToWorld(pos: Offset, canvasSize: Size, map: SharedHomeMapState, userScale: Float, panOffset: Offset): Pair<Float, Float> {
    val geom = computeMapViewTransform(canvasSize, map, userScale, panOffset)
    val worldH = map.heightPx * map.resolutionM
    val wx = map.originXM + (pos.x - geom.dstLeft) / geom.pxPerMeter
    val wy = map.originYM + worldH - (pos.y - geom.dstTop) / geom.pxPerMeter
    return wx to wy
}

private fun DrawScope.drawWorldGrid(geom: MapCanvasGeom, map: SharedHomeMapState) {
    val worldW = map.widthPx * map.resolutionM
    val worldH = map.heightPx * map.resolutionM
    val step = 0.5f
    var x = kotlin.math.ceil((map.originXM / step).toDouble()).toFloat() * step
    while (x <= map.originXM + worldW) {
        val sx = geom.dstLeft + (x - map.originXM) * geom.pxPerMeter
        drawLine(
            color = MistBorderBottom.copy(alpha = 0.25f),
            start = Offset(sx, geom.dstTop),
            end = Offset(sx, geom.dstTop + geom.dstHeight),
            strokeWidth = 0.7.dp.toPx(),
        )
        x += step
    }
    var y = kotlin.math.ceil((map.originYM / step).toDouble()).toFloat() * step
    while (y <= map.originYM + worldH) {
        val sy = geom.dstTop + (map.originYM + worldH - y) * geom.pxPerMeter
        drawLine(
            color = MistBorderBottom.copy(alpha = 0.25f),
            start = Offset(geom.dstLeft, sy),
            end = Offset(geom.dstLeft + geom.dstWidth, sy),
            strokeWidth = 0.7.dp.toPx(),
        )
        y += step
    }
    val originPt = worldToScreen(0f, 0f, geom, map)
    drawLine(CloudSlate.copy(alpha = 0.45f), originPt - Offset(8.dp.toPx(), 0f), originPt + Offset(8.dp.toPx(), 0f), strokeWidth = 1.dp.toPx())
    drawLine(CloudSlate.copy(alpha = 0.45f), originPt - Offset(0f, 8.dp.toPx()), originPt + Offset(0f, 8.dp.toPx()), strokeWidth = 1.dp.toPx())
}

private fun DrawScope.drawTrail(
    pts: List<Pair<Float, Float>>,
    color: Color,
    strokePx: Float,
    geom: MapCanvasGeom,
    map: SharedHomeMapState,
) {
    if (pts.size < 2) return
    val path = Path()
    pts.forEachIndexed { i, (x, y) ->
        val p = worldToScreen(x, y, geom, map)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, color = color, style = Stroke(width = strokePx, cap = StrokeCap.Round))
}

private fun DrawScope.drawGoalBeacon(
    goal: NavGoalPoint,
    color: Color,
    geom: MapCanvasGeom,
    map: SharedHomeMapState,
) {
    val p = worldToScreen(goal.x, goal.y, geom, map)
    drawCircle(color = color.copy(alpha = 0.18f), radius = 14.dp.toPx(), center = p)
    drawCircle(color = color, radius = 9.dp.toPx(), center = p, style = Stroke(width = 1.6.dp.toPx()))
    drawCircle(color = color, radius = 4.dp.toPx(), center = p)
}

private fun DrawScope.drawRoverFootprint(
    rover: RoverType,
    pose: Triple<Float, Float, Float>,
    pxPerMeter: Float,
    screenPos: Offset,
    accent: Color,
    isPrimary: Boolean,
) {
    val lengthM = if (rover == RoverType.ROVER_2WD) 0.21f else 0.26f
    val widthM = if (rover == RoverType.ROVER_2WD) 0.17f else 0.22f
    val inflationRadiusM = if (rover == RoverType.ROVER_2WD) 0.28f else 0.20f

    val inflationPx = inflationRadiusM * pxPerMeter
    // Nav2 costmap inflation halo
    drawCircle(
        color = accent.copy(alpha = if (isPrimary) 0.14f else 0.08f),
        radius = inflationPx,
        center = screenPos,
    )
    drawCircle(
        color = accent.copy(alpha = if (isPrimary) 0.45f else 0.28f),
        radius = inflationPx,
        center = screenPos,
        style = Stroke(
            width = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
        ),
    )

    val wPx = (lengthM * pxPerMeter).coerceAtLeast(14.dp.toPx())
    val hPx = (widthM * pxPerMeter).coerceAtLeast(11.dp.toPx())

    // Canvas rotation clockwise for world CCW yaw (+Y up => screen yaw inverted)
    rotate(degrees = -pose.third, pivot = screenPos) {
        if (isPrimary) {
            // 45 deg ToF forward frustum cone
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                    center = screenPos,
                    radius = (0.85f * pxPerMeter).coerceAtLeast(38.dp.toPx()),
                ),
                startAngle = -22.5f,
                sweepAngle = 45f,
                useCenter = true,
                topLeft = screenPos - Offset(
                    (0.85f * pxPerMeter).coerceAtLeast(38.dp.toPx()),
                    (0.85f * pxPerMeter).coerceAtLeast(38.dp.toPx()),
                ),
                size = Size(
                    (1.7f * pxPerMeter).coerceAtLeast(76.dp.toPx()),
                    (1.7f * pxPerMeter).coerceAtLeast(76.dp.toPx()),
                ),
            )
        }
        drawRoundRect(
            color = Color(0xFF102030),
            topLeft = Offset(screenPos.x - wPx / 2f, screenPos.y - hPx / 2f),
            size = Size(wPx, hPx),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(screenPos.x - wPx / 2f, screenPos.y - hPx / 2f),
            size = Size(wPx, hPx),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = if (isPrimary) 2.dp.toPx() else 1.2.dp.toPx()),
        )
        // Heading vector triangle/line
        drawLine(
            color = MistWhite,
            start = screenPos,
            end = Offset(screenPos.x + wPx * 0.45f, screenPos.y),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun CameraVisorCard(
    uiState: RoverFleetUiState,
    onOpenFullMap: () -> Unit,
    onOpenCameraSetup: () -> Unit,
    modifier: Modifier = Modifier,
    onEnterVrMode: () -> Unit = {},
    onToggleFullscreen: () -> Unit = {},
    onSelectVisorMode: (VisorMode) -> Unit = {},
) {
    val accent = accentForRover(uiState.activeRover)
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A131F), Color(0xFF101F30), Color(0xFF0A121C)),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), MistBorderBottom)), shape),
    ) {
        val bmp = uiState.cameraBitmap
        val showTwin3d = uiState.visorMode == VisorMode.TWIN_3D
        if (showTwin3d) {
            Rover3dDigitalTwinView(
                uiState = uiState,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Live Rover Camera Feed",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Serene Optical Visor HUD when camera is in standby / 2WD future cam mode
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val bracketLen = 14.dp.toPx()
                val sidePad = 14.dp.toPx()
                val topPad = 42.dp.toPx()
                val botPad = 42.dp.toPx()
                val bracketColor = accent.copy(alpha = 0.55f)
                val sw = 1.4.dp.toPx()

                // 4 corner optical reticle brackets (clear of top/bottom HUD pills)
                drawLine(bracketColor, Offset(sidePad, topPad), Offset(sidePad + bracketLen, topPad), sw)
                drawLine(bracketColor, Offset(sidePad, topPad), Offset(sidePad, topPad + bracketLen), sw)
                drawLine(bracketColor, Offset(size.width - sidePad, topPad), Offset(size.width - sidePad - bracketLen, topPad), sw)
                drawLine(bracketColor, Offset(size.width - sidePad, topPad), Offset(size.width - sidePad, topPad + bracketLen), sw)
                drawLine(bracketColor, Offset(sidePad, size.height - botPad), Offset(sidePad + bracketLen, size.height - botPad), sw)
                drawLine(bracketColor, Offset(sidePad, size.height - botPad), Offset(sidePad, size.height - botPad - bracketLen), sw)
                drawLine(bracketColor, Offset(size.width - sidePad, size.height - botPad), Offset(size.width - sidePad - bracketLen, size.height - botPad), sw)
                drawLine(bracketColor, Offset(size.width - sidePad, size.height - botPad), Offset(size.width - sidePad, size.height - botPad - bracketLen), sw)

                // Artificial horizon & subtle center range ring
                val pitchOffset = if (uiState.activeRover == RoverType.ROVER_2WD) {
                    uiState.rover2wd.pitchDeg * 1.4f
                } else {
                    uiState.mecanum.pitchDeg * 1.4f
                }
                drawLine(
                    color = accent.copy(alpha = 0.25f),
                    start = Offset(c.x - 86.dp.toPx(), c.y + pitchOffset),
                    end = Offset(c.x - 24.dp.toPx(), c.y + pitchOffset),
                    strokeWidth = 1.2.dp.toPx(),
                )
                drawLine(
                    color = accent.copy(alpha = 0.25f),
                    start = Offset(c.x + 24.dp.toPx(), c.y + pitchOffset),
                    end = Offset(c.x + 86.dp.toPx(), c.y + pitchOffset),
                    strokeWidth = 1.2.dp.toPx(),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.24f),
                    radius = 24.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(color = accent.copy(alpha = 0.8f), radius = 2.5.dp.toPx(), center = c)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 38.dp, end = 98.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SlateGlass)
                    .border(0.6.dp, MistBorderBottom, RoundedCornerShape(999.dp))
                    .clickable { onOpenCameraSetup() }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text(
                    text = uiState.cameraStatusLabel,
                    style = AetherHudLabel.copy(fontSize = 8.8.sp),
                    color = CloudSlate,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }

        // Top HUD Overlay Pill Bar inside Optical Visor
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                text = if (uiState.activeRover == RoverType.MECANUM) {
                    "PI CAM · ${"%.1f".format(uiState.mecanum.piCamFps)} FPS"
                } else {
                    "2WD VISOR · TOF ${uiState.rover2wd.clearCenterMm}mm"
                },
                dotColor = if (bmp != null || uiState.endpoints.demoMode) SageMint else WarmSand,
            )

            val frontRangeText = if (uiState.activeRover == RoverType.ROVER_2WD) {
                "US 0°: ${uiState.rover2wd.frontUsMm}mm · 180°: ${uiState.rover2wd.rearUsMm}mm"
            } else {
                "TOF F:${uiState.mecanum.tofFrontMm} · R:${uiState.mecanum.tofRearMm}mm"
            }
            StatusPill(text = frontRangeText, dotColor = accent)
        }

        // Bottom-left pose & heading overlay + 3D/CAM + VR + FULL toggles
        val pose = uiState.activePose
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateGlass)
                    .border(0.8.dp, MistBorderBottom, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "X ${"%.2f".format(pose.first)} · Y ${"%.2f".format(pose.second)} · ${"%.0f".format(pose.third)}°",
                    style = AetherMetricSmall.copy(fontSize = 11.5.sp),
                    color = MistWhite,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (showTwin3d) accent.copy(alpha = 0.30f) else SlateGlass)
                    .border(1.dp, accent.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                    .clickable {
                        onSelectVisorMode(if (showTwin3d) VisorMode.CAM else VisorMode.TWIN_3D)
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    text = if (showTwin3d) "CAM" else "3D",
                    style = AetherHudLabel.copy(fontSize = 10.sp),
                    color = if (showTwin3d) MistWhite else accent,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.28f))
                    .border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .clickable { onEnterVrMode() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "VR",
                    style = AetherHudLabel.copy(fontSize = 10.sp),
                    color = MistWhite,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateGlass)
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .clickable { onToggleFullscreen() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "FULL",
                    style = AetherHudLabel.copy(fontSize = 10.sp),
                    color = accent,
                    maxLines = 1,
                )
            }
        }

        // Floating Mini Shared Home Map Radar (bottom-right, tap to expand)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(82.dp)
                .clickable { onOpenFullMap() },
        ) {
            SharedOccupancyMapCanvas(
                uiState = uiState,
                interactive = false,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = "HOME",
                style = AetherHudLabel.copy(fontSize = 7.sp),
                color = MistWhite,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(SlateGlass)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}
