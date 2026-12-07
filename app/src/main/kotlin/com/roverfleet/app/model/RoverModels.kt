package com.roverfleet.app.model

import android.graphics.Bitmap

const val DEFAULT_MAP_RESOLUTION_M = 0.02f
const val MIN_MAP_RESOLUTION_M = 0.01f
const val MAX_MAP_RESOLUTION_M = 0.25f

fun validateMapResolution(resolutionM: Float): Float {
    require(resolutionM.isFinite() && resolutionM >= MIN_MAP_RESOLUTION_M) {
        "Map resolution $resolutionM m/px rejected: minimum is $MIN_MAP_RESOLUTION_M m/px (default $DEFAULT_MAP_RESOLUTION_M m/px)."
    }
    require(resolutionM <= MAX_MAP_RESOLUTION_M) {
        "Map resolution $resolutionM m/px exceeds maximum $MAX_MAP_RESOLUTION_M m/px."
    }
    return resolutionM
}

enum class RoverType(val profileKey: String, val label: String) {
    ROVER_2WD("2wd", "Rover 2WD"),
    MECANUM("mecanum", "Mecanum"),
}

enum class AppTab(val label: String) {
    COCKPIT("Cockpit"),
    HOME_MAP("Home Map"),
    SENSORS("Sensors"),
    TUNE_LINK("Tune & Link"),
}

enum class MapBrushMode(val label: String) {
    NAV_GOAL("Nav Goal"),
    WALL_DRAW("Draw Wall"),
    WALL_ERASE("Erase Wall"),
}

enum class CostmapOverlayMode(val label: String) {
    ACTIVE("Active"),
    ROVER_2WD("2WD 0.28m"),
    MECANUM("Mec 0.20m"),
    BOTH("Both"),
}

enum class TofViewMode(val label: String) {
    SPLIT("Both Views"),
    GRID_8X8("8×8 Grid"),
    RAYS_3D("3D 64-Ray"),
}

enum class VisorMode(val label: String) {
    TWIN_3D("3D TWIN"),
    CAM("CAM"),
}

data class LinkHealthSummary(
    val rover2wdOk: Boolean? = null,
    val mecanumOk: Boolean? = null,
    val piCamOk: Boolean? = null,
    val vioHubOk: Boolean? = null,
    val lastCheckedLabel: String = "Not tested",
)

data class EndpointConfig(
    val rover2wdHost: String = "192.168.0.106",
    val rover2wdPort: Int = 8080,
    val rover2wdCamUrl: String = "",
    val mecanumHost: String = "192.168.0.111",
    val mecanumPort: Int = 8090,
    val piCamHost: String = "192.168.0.103",
    val piCamPort: Int = 8081,
    val vioHubHost: String = "localhost",
    val vioHubHttpPort: Int = 8443,
    val vioHubHttpsPort: Int = 8444,
    val demoMode: Boolean = false,
) {
    val rover2wdWsUrl: String
        get() = "ws://${rover2wdHost.trim()}:$rover2wdPort/ws"

    val mecanumWsUrl: String
        get() = "ws://${mecanumHost.trim()}:$mecanumPort/ws/telemetry"

    val vioMapWsUrl: String
        get() = "ws://${vioHubHost.trim()}:$vioHubHttpPort/ws/ui"

    val vioMapHttpBase: String
        get() = "http://${vioHubHost.trim()}:$vioHubHttpPort"

    val mecanumHttpBase: String
        get() = "http://${mecanumHost.trim()}:$mecanumPort"

    fun activeCameraSnapshotUrl(rover: RoverType): String? {
        return when (rover) {
            RoverType.ROVER_2WD -> rover2wdCamUrl.trim().takeIf { it.isNotEmpty() }
            RoverType.MECANUM -> "$mecanumHttpBase/api/pi_cam/snapshot"
        }
    }
}

data class NavGoalPoint(
    val x: Float,
    val y: Float,
    val yaw: Float = 0f,
    val source: String = "nav_goal",
)

data class Rover2wdTuning(
    val maxPwmPct: Int = 85,
    val leftTrimPct: Int = 0,
    val rightTrimPct: Int = 0,
    val scurveKp: Float = 0.85f,
    val tofPitchDeg: Float = 0f,
    val wheelSeparationM: Float = 0.136f,
    val encoderSlots: Int = 20,
    val emergencyStopMm: Int = 250,
    val useMagnetometer: Boolean = false,
    val singleEncoder: Boolean = false,
    val i2c1Mhz: Boolean = true,
    val invertLeft: Boolean = true,
    val invertRight: Boolean = false,
)

data class Rover2wdState(
    val connected: Boolean = false,
    val hubConnected: Boolean = false,
    val seq: Long = 0L,
    val runtimeMode: String = "udp_live",
    val serialPort: String? = null,
    val mode: Int = 0,
    val modeName: String = "MANUAL",
    val poseX: Float = 0f,
    val poseY: Float = 0f,
    val poseYawRad: Float = 0f,
    val poseYawDeg: Float = 0f,
    val linearVelMps: Float = 0f,
    val angularVelRadps: Float = 0f,
    val batteryMv: Int = 7860,
    val tofOk: Boolean = true,
    val imuOk: Boolean = true,
    val magOk: Boolean = false,
    val useMag: Boolean = false,
    val espnowReady: Boolean = true,
    val encDual: Boolean = true,
    val estopActive: Boolean = false,
    val spin360Active: Boolean = false,
    val leftTicks: Long = 0L,
    val rightTicks: Long = 0L,
    val pwmLeftPermille: Int = 0,
    val pwmRightPermille: Int = 0,
    val rollDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val yawDeg: Float = 0f,
    val tofGridMm: List<Int> = List(64) { 1800 },
    val tofYawDeg: Float = 0f,
    val clearLeftMm: Int = 1420,
    val clearCenterMm: Int = 1650,
    val clearRightMm: Int = 1380,
    val frontUsMm: Int = 1520,
    val rearUsMm: Int = 1840,
    val recoveryState: String = "IDLE",
    val navGoal: NavGoalPoint? = null,
    val breadcrumbs: List<Pair<Float, Float>> = emptyList(),
    val surfelCount: Int = 0,
    val scene3dJson: String? = null,
    val tuning: Rover2wdTuning = Rover2wdTuning(),
)

data class MecanumState(
    val connected: Boolean = false,
    val linkType: String = "UDP + ROS2",
    val mode: Int = 1,
    val modeName: String = "Holonomic",
    val crashProtOn: Boolean = true,
    val speedCeilingPct: Int = 50,
    val trimVx: Int = 0,
    val trimVy: Int = 0,
    val trimVz: Int = 0,
    val panUs: Int = 1500,
    val tiltUs: Int = 1500,
    val poseX: Float = 0f,
    val poseY: Float = 0f,
    val poseYawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val wheelPwm: List<Int> = listOf(0, 0, 0, 0),
    val tofFrontMm: Int = 940,
    val tofRearMm: Int = 1180,
    val visFrontMm: Int = 1320,
    val visLeftMm: Int = 860,
    val visRightMm: Int = 910,
    val radarPresence: Boolean = false,
    val radarMm: Int = 0,
    val doaDeg: Float = 0f,
    val doaConf: Float = 0f,
    val voiceState: String = "IDLE_LISTEN",
    val autoStateId: Int = 0,
    val autoStateName: String = "CLEAR CRUISE",
    val autoStateDesc: String = "Full corridor clear cruise",
    val autoTargetHeadingDeg: Float = 0f,
    val piCamOnline: Boolean = false,
    val piCamFps: Float = 0f,
    val piCamTempC: Float = 0f,
    val piCamResolution: String = "1280x720",
    val obstacleDots: List<Pair<Float, Float>> = emptyList(),
    val pathTrail: List<Pair<Float, Float>> = emptyList(),
)

data class SharedHomeMapState(
    val hubConnected: Boolean = false,
    val activeProfile: String = "2wd",
    val resolutionM: Float = DEFAULT_MAP_RESOLUTION_M,
    val widthPx: Int = 200,
    val heightPx: Int = 200,
    val originXM: Float = -2.0f,
    val originYM: Float = -2.0f,
    val cells: ByteArray = ByteArray(40000) { -1 },
    val virtualWallIndices: Set<Int> = emptySet(),
    val arcoreConnected: Boolean = false,
    val arcoreTrackingState: String = "disconnected",
    val arcoreHz: Float = 0f,
    val poseSource: String = "none",
    val onboardPoseConnected: Boolean = false,
    val onboardPoseHz: Float = 0f,
    val tofConnected: Boolean = false,
    val tofHz: Float = 0f,
    val pointCount3d: Int = 0,
    val trajectory: List<Pair<Float, Float>> = emptyList(),
    val mapRevision: Int = 0,
    val lastExportSummary: String? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SharedHomeMapState) return false
        return hubConnected == other.hubConnected &&
            activeProfile == other.activeProfile &&
            resolutionM == other.resolutionM &&
            widthPx == other.widthPx &&
            heightPx == other.heightPx &&
            originXM == other.originXM &&
            originYM == other.originYM &&
            mapRevision == other.mapRevision &&
            arcoreConnected == other.arcoreConnected &&
            arcoreTrackingState == other.arcoreTrackingState &&
            arcoreHz == other.arcoreHz &&
            poseSource == other.poseSource &&
            onboardPoseConnected == other.onboardPoseConnected &&
            onboardPoseHz == other.onboardPoseHz &&
            tofConnected == other.tofConnected &&
            tofHz == other.tofHz &&
            pointCount3d == other.pointCount3d &&
            lastExportSummary == other.lastExportSummary &&
            virtualWallIndices == other.virtualWallIndices &&
            trajectory == other.trajectory &&
            cells.contentEquals(other.cells)
    }

    override fun hashCode(): Int {
        var result = hubConnected.hashCode()
        result = 31 * result + activeProfile.hashCode()
        result = 31 * result + resolutionM.hashCode()
        result = 31 * result + widthPx
        result = 31 * result + heightPx
        result = 31 * result + mapRevision
        result = 31 * result + cells.contentHashCode()
        result = 31 * result + virtualWallIndices.hashCode()
        return result
    }
}

data class RoverFleetUiState(
    val activeRover: RoverType = RoverType.ROVER_2WD,
    val activeTab: AppTab = AppTab.COCKPIT,
    val endpoints: EndpointConfig = EndpointConfig(),
    val rover2wd: Rover2wdState = Rover2wdState(),
    val mecanum: MecanumState = MecanumState(),
    val sharedMap: SharedHomeMapState = SharedHomeMapState(),
    val mapBrushMode: MapBrushMode = MapBrushMode.NAV_GOAL,
    val costmapOverlayMode: CostmapOverlayMode = CostmapOverlayMode.ACTIVE,
    val cameraBitmap: Bitmap? = null,
    val cameraStatusLabel: String = "OPTICAL FEED STANDBY",
    val showArCoreSheet: Boolean = false,
    val showFullscreenCam: Boolean = false,
    val showVrMode: Boolean = false,
    val headTrackActive: Boolean = true,
    val invertVrPan: Boolean = false,
    val invertVrTilt: Boolean = false,
    val tofViewMode: TofViewMode = TofViewMode.SPLIT,
    val visorMode: VisorMode = VisorMode.TWIN_3D,
    val linkHealth: LinkHealthSummary = LinkHealthSummary(),
    val statusBanner: String? = null,
) {
    val activeConnected: Boolean
        get() = when (activeRover) {
            RoverType.ROVER_2WD -> rover2wd.hubConnected || rover2wd.connected || endpoints.demoMode
            RoverType.MECANUM -> mecanum.connected || endpoints.demoMode
        }

    val activePose: Triple<Float, Float, Float>
        get() = when (activeRover) {
            RoverType.ROVER_2WD -> Triple(rover2wd.poseX, rover2wd.poseY, rover2wd.poseYawDeg)
            RoverType.MECANUM -> Triple(mecanum.poseX, mecanum.poseY, mecanum.poseYawDeg)
        }

    val isEstopActive: Boolean
        get() = when (activeRover) {
            RoverType.ROVER_2WD -> rover2wd.estopActive || rover2wd.mode == 255
            RoverType.MECANUM -> mecanum.mode == 0 && !mecanum.crashProtOn
        }
}
