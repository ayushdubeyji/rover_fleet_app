package com.roverfleet.app.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.roverfleet.app.data.SampleFleetData
import com.roverfleet.app.model.AppTab
import com.roverfleet.app.model.CostmapOverlayMode
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.ui.screens.FleetScreenCallbacks
import com.roverfleet.app.ui.screens.RoverFleetRoot
import com.roverfleet.app.ui.theme.AetherRoverTheme

@Preview(
    name = "2WD Cockpit Portrait",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF080D14,
)
@Composable
fun Cockpit2wdPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.ROVER_2WD, AppTab.COCKPIT),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "Mecanum Cockpit Portrait",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF080D14,
)
@Composable
fun CockpitMecanumPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.MECANUM, AppTab.COCKPIT),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "Shared Home Map 0.02m/px",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF080D14,
)
@Composable
fun SharedHomeMapPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.ROVER_2WD, AppTab.HOME_MAP).copy(
                costmapOverlayMode = CostmapOverlayMode.BOTH,
            ),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "2WD Sensors & Ultrasonic/ToF",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF080D14,
)
@Composable
fun SensorsAndTuningPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.ROVER_2WD, AppTab.SENSORS),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "Gaming Landscape Controller",
    showBackground = true,
    widthDp = 890,
    heightDp = 412,
    backgroundColor = 0xFF080D14,
)
@Composable
fun LandscapeCockpitPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.MECANUM, AppTab.COCKPIT),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "Tune PWM & Fleet Links",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF080D14,
)
@Composable
fun TuneAndLinkPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.ROVER_2WD, AppTab.TUNE_LINK),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "VR FPV Stereo Mode",
    showBackground = true,
    widthDp = 890,
    heightDp = 412,
    backgroundColor = 0xFF04080D,
)
@Composable
fun VrFpvModePreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.MECANUM, AppTab.COCKPIT).copy(
                showVrMode = true,
            ),
            callbacks = FleetScreenCallbacks(),
        )
    }
}

@Preview(
    name = "Fullscreen Cam & Joysticks",
    showBackground = true,
    widthDp = 890,
    heightDp = 412,
    backgroundColor = 0xFF060911,
)
@Composable
fun FullscreenCam2wdPreview() {
    AetherRoverTheme {
        RoverFleetRoot(
            uiState = SampleFleetData.sampleUiState(RoverType.MECANUM, AppTab.COCKPIT).copy(
                showFullscreenCam = true,
            ),
            callbacks = FleetScreenCallbacks(),
        )
    }
}
