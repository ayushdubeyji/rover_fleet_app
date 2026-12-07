package com.roverfleet.app.data

import com.roverfleet.app.model.AppTab
import com.roverfleet.app.model.CostmapOverlayMode
import com.roverfleet.app.model.DEFAULT_MAP_RESOLUTION_M
import com.roverfleet.app.model.EndpointConfig
import com.roverfleet.app.model.MapBrushMode
import com.roverfleet.app.model.MecanumState
import com.roverfleet.app.model.NavGoalPoint
import com.roverfleet.app.model.Rover2wdState
import com.roverfleet.app.model.Rover2wdTuning
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.SharedHomeMapState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object SampleFleetData {

    fun createSampleHomeMap(activeProfile: String = "2wd"): SharedHomeMapState {
        val w = 180
        val h = 180
        val res = DEFAULT_MAP_RESOLUTION_M // 0.02 m/px => 3.60 m x 3.60 m room slice
        val originX = -1.80f
        val originY = -1.80f
        val cells = ByteArray(w * h) { -1 }

        fun setCell(gx: Int, gy: Int, value: Int) {
            if (gx in 0 until w && gy in 0 until h) {
                cells[gy * w + gx] = value.toByte()
            }
        }

        fun drawBox(x0m: Float, y0m: Float, x1m: Float, y1m: Float, occ: Int) {
            val minX = ((minOf(x0m, x1m) - originX) / res).roundToInt().coerceIn(0, w - 1)
            val maxX = ((maxOf(x0m, x1m) - originX) / res).roundToInt().coerceIn(0, w - 1)
            val minY = ((minOf(y0m, y1m) - originY) / res).roundToInt().coerceIn(0, h - 1)
            val maxY = ((maxOf(y0m, y1m) - originY) / res).roundToInt().coerceIn(0, h - 1)
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    setCell(x, y, occ)
                }
            }
        }

        // Known serene living-room + corridor free interior
        drawBox(-1.45f, -1.35f, 1.45f, 1.35f, 4)

        // Perimeter walls
        drawBox(-1.48f, -1.38f, 1.48f, -1.30f, 96)
        drawBox(-1.48f, 1.30f, 1.48f, 1.38f, 96)
        drawBox(-1.48f, -1.35f, -1.40f, 1.35f, 96)
        drawBox(1.40f, -1.35f, 1.48f, 1.35f, 96)

        // Living room sofa & coffee table + doorway partition
        drawBox(-1.10f, 0.65f, 0.25f, 1.10f, 92)
        drawBox(0.55f, -0.45f, 1.05f, 0.25f, 90)
        drawBox(-0.65f, -0.95f, -0.20f, -0.55f, 88)
        // Interior dividing wall with doorway gap
        drawBox(-0.10f, -1.30f, -0.02f, -0.35f, 95)
        drawBox(-0.10f, 0.35f, -0.02f, 0.85f, 95)

        // Subtle unknown shadow behind sofa
        drawBox(-1.35f, 1.12f, 0.25f, 1.28f, -1)

        // Virtual no-go keepout line near fragile floor lamp
        val walls = buildSet {
            val yPx = ((0.95f - originY) / res).roundToInt()
            val xStart = ((0.65f - originX) / res).roundToInt()
            val xEnd = ((1.35f - originX) / res).roundToInt()
            for (x in xStart..xEnd) {
                add(yPx * w + x)
                add((yPx + 1) * w + x)
            }
        }

        val trajectory = listOf(
            -0.85f to -0.25f,
            -0.60f to -0.20f,
            -0.35f to -0.10f,
            -0.15f to 0.05f,
            0.05f to 0.12f,
            0.22f to 0.08f,
        )

        return SharedHomeMapState(
            hubConnected = true,
            activeProfile = activeProfile,
            resolutionM = res,
            widthPx = w,
            heightPx = h,
            originXM = originX,
            originYM = originY,
            cells = cells,
            virtualWallIndices = walls,
            arcoreConnected = true,
            arcoreTrackingState = "tracking",
            arcoreHz = 30.0f,
            tofConnected = true,
            tofHz = 15.0f,
            pointCount3d = 18420,
            trajectory = trajectory,
            mapRevision = 1,
            lastExportSummary = "home_map.pgm (180×180 @ 0.02 m/px) synced",
        )
    }

    fun createSampleTof8x8(phase: Float = 0f): List<Int> {
        return List(64) { idx ->
            val r = idx / 8
            val c = idx % 8
            val dx = (c - 3.5f) / 3.5f
            val dy = (r - 3.5f) / 3.5f
            val base = 1550f - (1f - hypot(dx, dy).coerceAtMost(1.2f)) * 420f
            val wave = sin(phase + c * 0.45f) * 55f + cos(phase * 0.7f + r * 0.3f) * 35f
            val cornerObstacle = if (r in 5..7 && c in 5..7) -480f else 0f
            (base + wave + cornerObstacle).roundToInt().coerceIn(140, 3200)
        }
    }

    fun createSample2wdState(): Rover2wdState {
        return Rover2wdState(
            connected = true,
            seq = 1482L,
            runtimeMode = "udp_live",
            mode = 0,
            modeName = "MANUAL",
            poseX = 0.22f,
            poseY = 0.08f,
            poseYawRad = 0.28f,
            poseYawDeg = 16.0f,
            linearVelMps = 0.24f,
            angularVelRadps = 0.12f,
            batteryMv = 7920,
            tofOk = true,
            imuOk = true,
            magOk = false,
            useMag = false,
            espnowReady = true,
            encDual = true,
            estopActive = false,
            spin360Active = false,
            leftTicks = 642L,
            rightTicks = 658L,
            pwmLeftPermille = 320,
            pwmRightPermille = 355,
            rollDeg = 0.6f,
            pitchDeg = -1.2f,
            yawDeg = 16.0f,
            tofGridMm = createSampleTof8x8(0.4f),
            clearLeftMm = 1120,
            clearCenterMm = 1380,
            clearRightMm = 940,
            frontUsMm = 1310,
            rearUsMm = 1680,
            recoveryState = "CLEAR",
            navGoal = NavGoalPoint(0.95f, 0.70f, 0.35f, "nav_goal"),
            breadcrumbs = listOf(
                -0.85f to -0.25f,
                -0.55f to -0.18f,
                -0.28f to -0.05f,
                -0.02f to 0.06f,
                0.22f to 0.08f,
            ),
            surfelCount = 128,
            scene3dJson = createSampleScene3dJson(),
            tuning = Rover2wdTuning(),
        )
    }

    fun createSampleScene3dJson(): String = """
        {
          "type": "scene_3d",
          "tof_yaw_deg": 0.0,
          "walls_3d": [
            {"x0": -1.4, "y0": -1.3, "x1": 1.6, "y1": -1.3, "z0": 0.0, "z1": 0.38},
            {"x0": 1.6, "y0": -1.3, "x1": 1.6, "y1": 1.4, "z0": 0.0, "z1": 0.38},
            {"x0": 1.6, "y0": 1.4, "x1": -1.4, "y1": 1.4, "z0": 0.0, "z1": 0.38},
            {"x0": -1.4, "y0": 1.4, "x1": -1.4, "y1": -1.3, "z0": 0.0, "z1": 0.38},
            {"x0": 0.65, "y0": -0.25, "x1": 1.15, "y1": -0.25, "z0": 0.0, "z1": 0.28}
          ]
        }
    """.trimIndent()

    fun createSampleMecanumState(): MecanumState {
        return MecanumState(
            connected = true,
            linkType = "UDP + ROS2 · PiCam 3B+",
            mode = 1,
            modeName = "Holonomic",
            crashProtOn = true,
            speedCeilingPct = 60,
            trimVx = 0,
            trimVy = 0,
            trimVz = 2,
            panUs = 1520,
            tiltUs = 1460,
            poseX = -0.32f,
            poseY = 0.18f,
            poseYawDeg = -22.0f,
            pitchDeg = 0.4f,
            rollDeg = -0.3f,
            wheelPwm = listOf(42, 48, 45, 39),
            tofFrontMm = 1180,
            tofRearMm = 960,
            visFrontMm = 1420,
            visLeftMm = 780,
            visRightMm = 890,
            radarPresence = true,
            radarMm = 1650,
            doaDeg = -32.0f,
            doaConf = 0.84f,
            voiceState = "WAKE_ATTENTIVE",
            autoStateId = 0,
            autoStateName = "CLEAR CRUISE",
            autoStateDesc = "VFH+ corridor open · Pi Cam + ToF nominal",
            autoTargetHeadingDeg = -18.5f,
            piCamOnline = true,
            piCamFps = 24.8f,
            piCamTempC = 51.4f,
            piCamResolution = "1280x720",
            obstacleDots = listOf(
                0.55f to 0.15f,
                0.62f to -0.30f,
                -0.10f to 0.55f,
            ),
            pathTrail = listOf(
                -0.85f to -0.25f,
                -0.65f to -0.04f,
                -0.48f to 0.12f,
                -0.32f to 0.18f,
            ),
        )
    }

    fun sampleUiState(
        rover: RoverType = RoverType.ROVER_2WD,
        tab: AppTab = AppTab.COCKPIT,
    ): RoverFleetUiState {
        return RoverFleetUiState(
            activeRover = rover,
            activeTab = tab,
            endpoints = EndpointConfig(demoMode = true),
            rover2wd = createSample2wdState(),
            mecanum = createSampleMecanumState(),
            sharedMap = createSampleHomeMap(rover.profileKey),
            mapBrushMode = MapBrushMode.NAV_GOAL,
            costmapOverlayMode = CostmapOverlayMode.ACTIVE,
            cameraBitmap = null,
            cameraStatusLabel = if (rover == RoverType.MECANUM) {
                "PI CAM 3B+ · 24.8 FPS · DEMO OPTICAL HUD"
            } else {
                "CAM READY · SET URL OR STANDBY TOF VISOR"
            },
            statusBanner = null,
        )
    }
}
