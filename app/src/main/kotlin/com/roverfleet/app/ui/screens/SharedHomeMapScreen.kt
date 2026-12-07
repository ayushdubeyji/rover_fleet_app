package com.roverfleet.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roverfleet.app.model.CostmapOverlayMode
import com.roverfleet.app.model.MapBrushMode
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.ui.components.GlassPanel
import com.roverfleet.app.ui.components.Rover3dDigitalTwinView
import com.roverfleet.app.ui.components.SharedOccupancyMapCanvas
import com.roverfleet.app.ui.components.StatusPill
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.AetherMetricSmall
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.CoralCrimson
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
import com.roverfleet.app.ui.theme.VoidMist
import com.roverfleet.app.ui.theme.WarmSand
import com.roverfleet.app.ui.theme.accentForRover

data class HomeMapActions(
    val onSelectBrush: (MapBrushMode) -> Unit,
    val onSelectOverlay: (CostmapOverlayMode) -> Unit,
    val onMapTapOrStroke: (Float, Float, Float, Float) -> Unit,
    val onClearWalls: () -> Unit,
    val onZeroHome: () -> Unit,
    val onExportNav2: () -> Unit,
    val onResetMap: () -> Unit,
    val onOpenArCoreSheet: () -> Unit,
    val onScan360: () -> Unit,
    val onReturnHome: () -> Unit,
)

@Composable
fun SharedHomeMapScreen(
    uiState: RoverFleetUiState,
    actions: HomeMapActions,
    modifier: Modifier = Modifier,
) {
    val accent = accentForRover(uiState.activeRover)
    val map = uiState.sharedMap
    var show3dTwin by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Shared Home Map & ARCore VIO Status Header
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            accentRim = accent,
            contentPadding = 11.dp,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "SHARED HOME MAP · ${"%.2f".format(map.resolutionM)} m/px",
                            style = AetherHudLabel,
                            color = accent,
                        )
                        Text(
                            text = "${map.widthPx}×${map.heightPx} grid · ${map.pointCount3d} pts · ${uiState.activeRover.label}",
                            style = AetherMetricSmall.copy(fontSize = 11.sp),
                            color = CloudSlate,
                            maxLines = 1,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.clickable { show3dTwin = !show3dTwin },
                            shape = RoundedCornerShape(999.dp),
                            color = if (show3dTwin) SageMint.copy(alpha = 0.24f) else InnerWell,
                            border = BorderStroke(1.dp, if (show3dTwin) SageMint else MistBorderBottom),
                        ) {
                            Text(
                                text = if (show3dTwin) "2D MAP" else "3D TWIN",
                                style = AetherHudLabel.copy(fontSize = 9.2.sp),
                                color = if (show3dTwin) MistWhite else SageMint,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                        Surface(
                            modifier = Modifier.clickable { actions.onZeroHome() },
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "ZERO HOME",
                                style = AetherHudLabel.copy(fontSize = 9.2.sp),
                                color = MistWhite,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val poseText = when {
                        map.arcoreConnected -> "ARCore ${map.arcoreTrackingState.uppercase()} ${"%.0f".format(map.arcoreHz)}Hz"
                        map.onboardPoseConnected -> "ONBOARD SLAM ${"%.0f".format(map.onboardPoseHz)}Hz (NO CAM)"
                        else -> "POSE STANDBY (NO CAM)"
                    }
                    val poseDot = if (map.arcoreConnected || map.onboardPoseConnected) SageMint else WarmSand
                    StatusPill(
                        text = poseText,
                        dotColor = poseDot,
                    )
                    StatusPill(
                        text = "ToF ${"%.0f".format(map.tofHz)}Hz",
                        dotColor = if (map.tofConnected) accent else WarmSand,
                    )
                }

                // Segmented Costmap Overlay Selector (all 4 visible without horizontal clipping)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CostmapOverlayMode.entries.forEach { mode ->
                        val selected = uiState.costmapOverlayMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { actions.onSelectOverlay(mode) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) accent.copy(alpha = 0.22f) else InnerWell,
                            border = BorderStroke(0.8.dp, if (selected) accent else MistBorderBottom),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = mode.label.uppercase(),
                                    style = AetherHudLabel.copy(fontSize = 8.4.sp),
                                    color = if (selected) MistWhite else CloudSlate,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive 2D Occupancy Grid or Full 3D Digital Twin
        if (show3dTwin) {
            Rover3dDigitalTwinView(
                uiState = uiState,
                showControls = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            SharedOccupancyMapCanvas(
                uiState = uiState,
                interactive = true,
                onMapTapOrStroke = actions.onMapTapOrStroke,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }

        // Brush & Export Dock
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 10.dp,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BrushChip(
                        label = "Goal",
                        icon = Icons.Rounded.GpsFixed,
                        selected = uiState.mapBrushMode == MapBrushMode.NAV_GOAL,
                        accent = SageMint,
                        modifier = Modifier.weight(1f),
                        onClick = { actions.onSelectBrush(MapBrushMode.NAV_GOAL) },
                    )
                    BrushChip(
                        label = "Wall +",
                        icon = Icons.Rounded.Brush,
                        selected = uiState.mapBrushMode == MapBrushMode.WALL_DRAW,
                        accent = WarmSand,
                        modifier = Modifier.weight(1f),
                        onClick = { actions.onSelectBrush(MapBrushMode.WALL_DRAW) },
                    )
                    BrushChip(
                        label = "Erase",
                        icon = Icons.Rounded.CleaningServices,
                        selected = uiState.mapBrushMode == MapBrushMode.WALL_ERASE,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { actions.onSelectBrush(MapBrushMode.WALL_ERASE) },
                    )
                    BrushChip(
                        label = "Clear",
                        icon = Icons.Rounded.Close,
                        selected = false,
                        accent = CoralCrimson,
                        modifier = Modifier.weight(1f),
                        onClick = actions.onClearWalls,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button(
                        onClick = actions.onOpenArCoreSheet,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidMist),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1.1f),
                    ) {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ARCORE", style = AetherHudLabel.copy(fontSize = 9.sp), maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = actions.onScan360,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, MistBorderBottom),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(0.9f),
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("360°", style = AetherHudLabel.copy(fontSize = 9.sp), color = MistWhite, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = actions.onReturnHome,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, MistBorderBottom),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(0.9f),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("HOME", style = AetherHudLabel.copy(fontSize = 9.sp), color = MistWhite, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = actions.onExportNav2,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, SageMint.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1.05f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = SageMint, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("EXPORT", style = AetherHudLabel.copy(fontSize = 9.sp), color = SageMint, maxLines = 1, softWrap = false)
                    }
                }

                map.lastExportSummary?.let { summary ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(InnerWell, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(summary, style = AetherMetricSmall.copy(fontSize = 10.sp), color = CloudSlate, modifier = Modifier.weight(1f))
                        Text(
                            text = "RESET",
                            style = AetherHudLabel.copy(fontSize = 9.sp),
                            color = WarmSand,
                            modifier = Modifier
                                .clickable { actions.onResetMap() }
                                .padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrushChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else InnerWell,
        border = BorderStroke(1.dp, if (selected) accent else MistBorderBottom),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label.uppercase(),
                style = AetherHudLabel.copy(fontSize = 8.8.sp),
                color = if (selected) MistWhite else CloudSlate,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
