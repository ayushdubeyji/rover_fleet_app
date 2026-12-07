package com.roverfleet.app.data

import com.roverfleet.app.model.DEFAULT_MAP_RESOLUTION_M
import com.roverfleet.app.model.MecanumState
import com.roverfleet.app.model.NavGoalPoint
import com.roverfleet.app.model.Rover2wdState
import com.roverfleet.app.model.Rover2wdTuning
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.SharedHomeMapState
import com.roverfleet.app.model.validateMapResolution
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

object Rover2wdCodec {

    private val modeIdToName = mapOf(
        0 to "MANUAL",
        1 to "HIGH_SPEED_SCURVE",
        2 to "SEMI_AUTO_ASSIST",
        3 to "ROS2_NAV",
        4 to "BENCH_TEST",
        5 to "TABLE",
        6 to "AUTO_MAP",
        7 to "ANIMAL",
        255 to "ESTOP",
    )

    fun parseTelemetry(jsonText: String, current: Rover2wdState): Rover2wdState? {
        val obj = JSONObject(jsonText)
        if (obj.optString("type") != "telemetry") return null

        val poseObj = obj.optJSONObject("pose")
        val velObj = obj.optJSONObject("velocity")
        val statusObj = obj.optJSONObject("status")
        val encObj = obj.optJSONObject("encoders")
        val pwmObj = obj.optJSONObject("pwm")
        val rpyObj = obj.optJSONObject("imu_rpy_deg")
        val clearObj = obj.optJSONObject("clearance_mm")
        val auxObj = obj.optJSONObject("aux_sensors")
        val tuneObj = obj.optJSONObject("tuning")
        val goalObj = obj.optJSONObject("nav_goal")

        val tofArr = obj.optJSONArray("tof_mm")
        val tofGrid = if (tofArr != null && tofArr.length() >= 16) {
            val raw = List(tofArr.length()) { idx -> tofArr.optInt(idx, 4000) }
            if (raw.size == 64) raw else current.tofGridMm
        } else {
            current.tofGridMm
        }

        val crumbsArr = obj.optJSONArray("breadcrumbs")
        val breadcrumbs = if (crumbsArr != null) {
            buildList {
                for (i in 0 until crumbsArr.length()) {
                    val pt = crumbsArr.optJSONArray(i) ?: continue
                    if (pt.length() >= 2) {
                        add(pt.optDouble(0, 0.0).toFloat() to pt.optDouble(1, 0.0).toFloat())
                    }
                }
            }
        } else {
            current.breadcrumbs
        }

        val modeVal = obj.optInt("mode", current.mode)
        val curT = current.tuning
        val updatedTuning = if (tuneObj != null) {
            Rover2wdTuning(
                maxPwmPct = tuneObj.optInt("max_pwm_pct", curT.maxPwmPct).coerceIn(15, 95),
                leftTrimPct = tuneObj.optInt("left_trim_pct", curT.leftTrimPct).coerceIn(-30, 30),
                rightTrimPct = tuneObj.optInt("right_trim_pct", curT.rightTrimPct).coerceIn(-30, 30),
                scurveKp = tuneObj.optDouble("scurve_kp", curT.scurveKp.toDouble()).toFloat(),
                tofPitchDeg = tuneObj.optDouble("tof_pitch_deg", curT.tofPitchDeg.toDouble()).toFloat(),
                wheelSeparationM = tuneObj.optDouble("wheel_separation_m", curT.wheelSeparationM.toDouble()).toFloat(),
                encoderSlots = tuneObj.optInt("encoder_slots", curT.encoderSlots).coerceIn(4, 100),
                emergencyStopMm = tuneObj.optInt("emergency_stop_mm", curT.emergencyStopMm).coerceIn(100, 800),
                useMagnetometer = tuneObj.optBoolean("use_magnetometer", curT.useMagnetometer),
                singleEncoder = tuneObj.optBoolean("single_encoder", curT.singleEncoder),
                i2c1Mhz = tuneObj.optBoolean("i2c_1mhz", curT.i2c1Mhz),
                invertLeft = tuneObj.optBoolean("invert_left", curT.invertLeft),
                invertRight = tuneObj.optBoolean("invert_right", curT.invertRight),
            )
        } else {
            curT
        }

        val parsedGoal = if (goalObj != null && !obj.isNull("nav_goal")) {
            NavGoalPoint(
                x = goalObj.optDouble("x", 0.0).toFloat(),
                y = goalObj.optDouble("y", 0.0).toFloat(),
                yaw = goalObj.optDouble("yaw", 0.0).toFloat(),
                source = goalObj.optString("source", "nav_goal"),
            )
        } else if (obj.has("nav_goal") && obj.isNull("nav_goal")) {
            null
        } else {
            current.navGoal
        }

        val yawRad = poseObj?.optDouble("yaw", current.poseYawRad.toDouble())?.toFloat() ?: current.poseYawRad
        val yawDeg = poseObj?.optDouble("yaw_deg", Math.toDegrees(yawRad.toDouble()))?.toFloat() ?: current.poseYawDeg

        return current.copy(
            connected = obj.optBoolean("connected", true),
            seq = obj.optLong("seq", current.seq),
            runtimeMode = obj.optString("runtime_mode", current.runtimeMode),
            serialPort = obj.optString("serial_port", "").takeIf { it.isNotEmpty() && !obj.isNull("serial_port") },
            mode = modeVal,
            modeName = obj.optString("mode_name", modeIdToName[modeVal] ?: "MANUAL"),
            poseX = poseObj?.optDouble("x", current.poseX.toDouble())?.toFloat() ?: current.poseX,
            poseY = poseObj?.optDouble("y", current.poseY.toDouble())?.toFloat() ?: current.poseY,
            poseYawRad = yawRad,
            poseYawDeg = yawDeg,
            linearVelMps = velObj?.optDouble("linear_mps", current.linearVelMps.toDouble())?.toFloat() ?: current.linearVelMps,
            angularVelRadps = velObj?.optDouble("angular_radps", current.angularVelRadps.toDouble())?.toFloat() ?: current.angularVelRadps,
            batteryMv = obj.optInt("battery_mv", current.batteryMv),
            tofOk = statusObj?.optBoolean("tof_ok", current.tofOk) ?: current.tofOk,
            imuOk = statusObj?.optBoolean("imu_ok", current.imuOk) ?: current.imuOk,
            magOk = statusObj?.optBoolean("mag_ok", current.magOk) ?: current.magOk,
            useMag = statusObj?.optBoolean("use_mag", current.useMag) ?: current.useMag,
            espnowReady = obj.optBoolean("espnow_ready", statusObj?.optBoolean("espnow_ready", current.espnowReady) ?: current.espnowReady),
            encDual = statusObj?.optBoolean("enc_dual", current.encDual) ?: current.encDual,
            estopActive = statusObj?.optBoolean("estop_active", modeVal == 255) ?: (modeVal == 255),
            spin360Active = statusObj?.optBoolean("spin_360_active", current.spin360Active) ?: current.spin360Active,
            leftTicks = encObj?.optLong("left_ticks", current.leftTicks) ?: current.leftTicks,
            rightTicks = encObj?.optLong("right_ticks", current.rightTicks) ?: current.rightTicks,
            pwmLeftPermille = pwmObj?.optInt("left_permille", current.pwmLeftPermille) ?: current.pwmLeftPermille,
            pwmRightPermille = pwmObj?.optInt("right_permille", current.pwmRightPermille) ?: current.pwmRightPermille,
            rollDeg = rpyObj?.optDouble("roll", current.rollDeg.toDouble())?.toFloat() ?: current.rollDeg,
            pitchDeg = rpyObj?.optDouble("pitch", current.pitchDeg.toDouble())?.toFloat() ?: current.pitchDeg,
            yawDeg = rpyObj?.optDouble("yaw", current.yawDeg.toDouble())?.toFloat() ?: current.yawDeg,
            tofGridMm = tofGrid,
            tofYawDeg = obj.optDouble("tof_yaw_deg", current.tofYawDeg.toDouble()).toFloat(),
            clearLeftMm = clearObj?.optInt("left", current.clearLeftMm) ?: current.clearLeftMm,
            clearCenterMm = clearObj?.optInt("center", current.clearCenterMm) ?: current.clearCenterMm,
            clearRightMm = clearObj?.optInt("right", current.clearRightMm) ?: current.clearRightMm,
            frontUsMm = when {
                auxObj != null && auxObj.has("front_us_mm") -> auxObj.optInt("front_us_mm", current.frontUsMm)
                clearObj != null && clearObj.has("front_us") -> clearObj.optInt("front_us", current.frontUsMm)
                else -> current.frontUsMm
            },
            rearUsMm = when {
                auxObj != null && auxObj.has("rear_mm") -> auxObj.optInt("rear_mm", current.rearUsMm)
                clearObj != null && clearObj.has("rear") -> clearObj.optInt("rear", current.rearUsMm)
                else -> current.rearUsMm
            },
            recoveryState = obj.optString("recovery_state", current.recoveryState),
            navGoal = parsedGoal,
            breadcrumbs = breadcrumbs,
            surfelCount = obj.optInt("surfel_count", current.surfelCount),
            tuning = updatedTuning,
        )
    }

    fun manualDriveCmd(throttleNorm: Float, steerNorm: Float): String {
        val thrPm = (throttleNorm.coerceIn(-1f, 1f) * 1000f).roundToInt()
        val strPm = (steerNorm.coerceIn(-1f, 1f) * 1000f).roundToInt()
        return JSONObject()
            .put("cmd", "manual_drive")
            .put("throttle_permille", thrPm)
            .put("steer_permille", strPm)
            .toString()
    }

    fun semiAutoDriveCmd(throttleNorm: Float, steerNorm: Float): String {
        val thrPm = (throttleNorm.coerceIn(-1f, 1f) * 1000f).roundToInt()
        val strPm = (steerNorm.coerceIn(-1f, 1f) * 1000f).roundToInt()
        return JSONObject()
            .put("cmd", "semi_auto_drive")
            .put("throttle_permille", thrPm)
            .put("steer_permille", strPm)
            .toString()
    }

    fun setModeCmd(mode: Int): String = JSONObject()
        .put("cmd", "set_mode")
        .put("mode", mode)
        .toString()

    fun setTofYawCmd(yawDeg: Float): String = JSONObject()
        .put("cmd", "set_tof_yaw")
        .put("tof_yaw_deg", yawDeg.toDouble())
        .toString()

    fun simpleCmd(cmd: String): String = JSONObject().put("cmd", cmd).toString()

    fun clearEstopCmd(resumeMode: Int = 0): String = JSONObject()
        .put("cmd", "clear_estop")
        .put("mode", resumeMode)
        .toString()

    fun navGoalCmd(xM: Float, yM: Float, yawRad: Float? = null): String {
        val obj = JSONObject()
            .put("cmd", "nav_goal")
            .put("x", xM.toDouble())
            .put("y", yM.toDouble())
        if (yawRad != null) obj.put("yaw", yawRad.toDouble())
        return obj.toString()
    }

    fun tuningCmd(tuning: Rover2wdTuning): String = JSONObject()
        .put("cmd", "tuning")
        .put("max_pwm_pct", tuning.maxPwmPct.coerceIn(15, 95))
        .put("left_trim_pct", tuning.leftTrimPct.coerceIn(-30, 30))
        .put("right_trim_pct", tuning.rightTrimPct.coerceIn(-30, 30))
        .put("scurve_kp", tuning.scurveKp.toDouble())
        .put("tof_pitch_deg", tuning.tofPitchDeg.toDouble())
        .put("wheel_separation_m", tuning.wheelSeparationM.toDouble())
        .put("encoder_slots", tuning.encoderSlots.coerceIn(4, 100))
        .put("emergency_stop_mm", tuning.emergencyStopMm.coerceIn(100, 800))
        .put("use_magnetometer", tuning.useMagnetometer)
        .put("single_encoder", tuning.singleEncoder)
        .put("i2c_1mhz", tuning.i2c1Mhz)
        .put("invert_left", tuning.invertLeft)
        .put("invert_right", tuning.invertRight)
        .toString()

    fun switchRuntimeCmd(runtimeMode: String, roverIp: String, serialPort: String? = null): String {
        val obj = JSONObject()
            .put("cmd", "switch_runtime")
            .put("runtime_mode", runtimeMode)
            .put("rover_ip", roverIp)
        if (!serialPort.isNullOrBlank()) {
            obj.put("serial_port", serialPort)
        }
        return obj.toString()
    }
}

object MecanumCodec {

    fun parseTelemetry(jsonText: String, current: MecanumState): MecanumState {
        val obj = JSONObject(jsonText)
        val piCam = obj.optJSONObject("pi_cam")
        val wArr = obj.optJSONArray("wheel_speeds") ?: obj.optJSONArray("w")
        val wheelPwm = if (wArr != null && wArr.length() >= 4) {
            listOf(wArr.optInt(0), wArr.optInt(1), wArr.optInt(2), wArr.optInt(3))
        } else {
            listOf(
                obj.optInt("pwm_fl", current.wheelPwm[0]),
                obj.optInt("pwm_fr", current.wheelPwm[1]),
                obj.optInt("pwm_rl", current.wheelPwm[2]),
                obj.optInt("pwm_rr", current.wheelPwm[3]),
            )
        }

        val dots = parsePairs(obj.optJSONArray("obstacle_dots"), current.obstacleDots)
        val trail = parsePairs(obj.optJSONArray("path_trail"), current.pathTrail)

        return current.copy(
            connected = true,
            linkType = obj.optString("link_type", current.linkType),
            mode = obj.optInt("mode", current.mode),
            modeName = obj.optString("mode_name", current.modeName),
            speedCeilingPct = obj.optInt("speed", current.speedCeilingPct).coerceIn(5, 100),
            panUs = obj.optInt("pan", current.panUs),
            tiltUs = obj.optInt("tilt", current.tiltUs),
            poseX = obj.optDouble("pos_x", current.poseX.toDouble()).toFloat(),
            poseY = obj.optDouble("pos_y", current.poseY.toDouble()).toFloat(),
            poseYawDeg = obj.optDouble("yaw_deg", current.poseYawDeg.toDouble()).toFloat(),
            pitchDeg = obj.optDouble("pitch_deg", current.pitchDeg.toDouble()).toFloat(),
            rollDeg = obj.optDouble("roll_deg", current.rollDeg.toDouble()).toFloat(),
            wheelPwm = wheelPwm,
            tofFrontMm = obj.optInt("tof_l_mm", current.tofFrontMm),
            tofRearMm = obj.optInt("tof_r_mm", current.tofRearMm),
            visFrontMm = piCam?.optInt("vis_f_mm", current.visFrontMm) ?: obj.optInt("virtual_front_mm", current.visFrontMm),
            visLeftMm = piCam?.optInt("vis_l_mm", current.visLeftMm) ?: obj.optInt("virtual_tof_l_mm", current.visLeftMm),
            visRightMm = piCam?.optInt("vis_r_mm", current.visRightMm) ?: obj.optInt("virtual_tof_r_mm", current.visRightMm),
            radarPresence = obj.optBoolean("radar_pres", current.radarPresence),
            radarMm = obj.optInt("radar_mm", current.radarMm),
            doaDeg = obj.optDouble("doa_deg", current.doaDeg.toDouble()).toFloat(),
            doaConf = obj.optDouble("doa_conf", current.doaConf.toDouble()).toFloat(),
            voiceState = obj.optString("voice_state", current.voiceState),
            autoStateId = obj.optInt("auto_state_id", current.autoStateId),
            autoStateName = obj.optString("auto_state_name", current.autoStateName),
            autoStateDesc = obj.optString("auto_state_desc", current.autoStateDesc),
            autoTargetHeadingDeg = obj.optDouble("auto_target_heading", current.autoTargetHeadingDeg.toDouble()).toFloat(),
            piCamOnline = piCam?.optBoolean("cam_online", current.piCamOnline) ?: current.piCamOnline,
            piCamFps = piCam?.optDouble("fps", current.piCamFps.toDouble())?.toFloat() ?: current.piCamFps,
            piCamTempC = piCam?.optDouble("cpu_temp_c", current.piCamTempC.toDouble())?.toFloat() ?: current.piCamTempC,
            obstacleDots = dots,
            pathTrail = trail,
        )
    }

    private fun parsePairs(arr: JSONArray?, fallback: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        arr ?: return fallback
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONArray(i) ?: continue
                if (p.length() >= 2) {
                    add(p.optDouble(0, 0.0).toFloat() to p.optDouble(1, 0.0).toFloat())
                }
            }
        }
    }

    fun controlCmd(
        vx: Float,
        vy: Float,
        vz: Float,
        speedPct: Int,
        mode: Int,
        flags: Int = 0,
        panUs: Int = 1500,
        tiltUs: Int = 1500,
    ): String = JSONObject()
        .put("type", "control")
        .put("vx", vx.coerceIn(-1f, 1f).toDouble())
        .put("vy", vy.coerceIn(-1f, 1f).toDouble())
        .put("vz", vz.coerceIn(-1f, 1f).toDouble())
        .put("speed", speedPct.coerceIn(5, 100))
        .put("mode", mode)
        .put("flags", flags)
        .put("pan", panUs.coerceIn(1000, 2000))
        .put("tilt", tiltUs.coerceIn(1000, 2000))
        .toString()

    fun setModeCmd(mode: Int, crashProtOn: Boolean): String = JSONObject()
        .put("type", "set_mode")
        .put("mode", mode)
        .put("crash_prot", crashProtOn)
        .toString()

    fun panTiltCmd(panUs: Int, tiltUs: Int): String = JSONObject()
        .put("type", "pan_tilt")
        .put("pan", panUs.coerceIn(1000, 2000))
        .put("tilt", tiltUs.coerceIn(1000, 2000))
        .toString()
}

object VioMapCodec {

    fun parseMessage(jsonText: String, current: SharedHomeMapState): SharedHomeMapState? {
        val obj = JSONObject(jsonText)
        return when (obj.optString("type")) {
            "state" -> parseStatusFrame(obj, current)
            "map" -> parseMapGrid(obj, current)
            "export_result" -> parseExportResult(obj, current)
            else -> null
        }
    }

    fun parseStatusFrame(obj: JSONObject, current: SharedHomeMapState): SharedHomeMapState {
        val res = validateMapResolution(obj.optDouble("resolution", current.resolutionM.toDouble()).toFloat())
        val trajArr = obj.optJSONArray("trajectory")
        val trajectory = if (trajArr != null) {
            buildList {
                for (i in 0 until trajArr.length()) {
                    val pt = trajArr.optJSONArray(i) ?: continue
                    if (pt.length() >= 2) {
                        add(pt.optDouble(0, 0.0).toFloat() to pt.optDouble(1, 0.0).toFloat())
                    }
                }
            }
        } else {
            current.trajectory
        }
        return current.copy(
            hubConnected = true,
            activeProfile = obj.optString("rover_profile", current.activeProfile),
            resolutionM = res,
            arcoreConnected = obj.optBoolean("arcore_connected", current.arcoreConnected),
            arcoreTrackingState = obj.optString("arcore_tracking_state", current.arcoreTrackingState),
            arcoreHz = obj.optDouble("arcore_hz", current.arcoreHz.toDouble()).toFloat(),
            poseSource = obj.optString("pose_source", current.poseSource),
            onboardPoseConnected = obj.optBoolean("onboard_pose_connected", current.onboardPoseConnected),
            onboardPoseHz = obj.optDouble("onboard_pose_hz", current.onboardPoseHz.toDouble()).toFloat(),
            tofConnected = obj.optBoolean("tof_connected", current.tofConnected),
            tofHz = obj.optDouble("tof_hz", current.tofHz.toDouble()).toFloat(),
            pointCount3d = obj.optInt("point_count_3d", current.pointCount3d),
            trajectory = trajectory,
        )
    }

    fun parseMapGrid(obj: JSONObject, current: SharedHomeMapState): SharedHomeMapState {
        val res = validateMapResolution(obj.optDouble("resolution", current.resolutionM.toDouble()).toFloat())
        val width = obj.optInt("width_px", obj.optInt("width", current.widthPx)).coerceAtLeast(1)
        val height = obj.optInt("height_px", obj.optInt("height", current.heightPx)).coerceAtLeast(1)
        val originObj = obj.optJSONObject("origin")
        val originX = if (obj.has("origin_x_m")) {
            obj.optDouble("origin_x_m", current.originXM.toDouble()).toFloat()
        } else {
            originObj?.optDouble("x", current.originXM.toDouble())?.toFloat() ?: current.originXM
        }
        val originY = if (obj.has("origin_y_m")) {
            obj.optDouble("origin_y_m", current.originYM.toDouble()).toFloat()
        } else {
            originObj?.optDouble("y", current.originYM.toDouble())?.toFloat() ?: current.originYM
        }

        val dataArr = obj.optJSONArray("data")
        val expectedCount = width * height
        val cells = if (dataArr != null && dataArr.length() == expectedCount) {
            ByteArray(expectedCount) { i -> dataArr.optInt(i, -1).coerceIn(-1, 100).toByte() }
        } else {
            current.cells
        }

        val wallsArr = obj.optJSONArray("virtual_walls")
        val walls = if (wallsArr != null) {
            buildSet {
                for (i in 0 until wallsArr.length()) {
                    add(wallsArr.optInt(i))
                }
            }
        } else {
            current.virtualWallIndices
        }

        return current.copy(
            hubConnected = true,
            resolutionM = res,
            widthPx = width,
            heightPx = height,
            originXM = originX,
            originYM = originY,
            cells = cells,
            virtualWallIndices = walls,
            mapRevision = current.mapRevision + 1,
        )
    }

    private fun parseExportResult(obj: JSONObject, current: SharedHomeMapState): SharedHomeMapState {
        val name = obj.optString("map_name", "home_map")
        val w = obj.optInt("width_px", current.widthPx)
        val h = obj.optInt("height_px", current.heightPx)
        val occ = obj.optInt("occupied_cells", 0)
        return current.copy(
            lastExportSummary = "Exported $name.pgm ($w×$h @ 0.02 m/px, $occ occ + 2wd/mecanum overlays)",
        )
    }

    fun virtualWallCmd(
        action: String,
        x0M: Float = 0f,
        y0M: Float = 0f,
        x1M: Float = 0f,
        y1M: Float = 0f,
        widthM: Float = 0.06f,
    ): String = JSONObject()
        .put("type", "virtual_wall")
        .put("action", action)
        .put("x0_m", x0M.toDouble())
        .put("y0_m", y0M.toDouble())
        .put("x1_m", x1M.toDouble())
        .put("y1_m", y1M.toDouble())
        .put("width_m", widthM.coerceIn(0.02f, 0.50f).toDouble())
        .toString()

    fun zeroHomeCmd(originXM: Float = 0f, originYM: Float = 0f): String = JSONObject()
        .put("type", "zero_home")
        .put("origin_x_m", originXM.toDouble())
        .put("origin_y_m", originYM.toDouble())
        .toString()

    fun profileCmd(rover: RoverType): String = JSONObject()
        .put("type", "profile")
        .put("rover_profile", rover.profileKey)
        .toString()

    fun exportMapCmd(mapName: String = "home_map", resolutionM: Float = DEFAULT_MAP_RESOLUTION_M): String {
        val validRes = validateMapResolution(resolutionM)
        return JSONObject()
            .put("type", "export_map")
            .put("map_name", mapName)
            .put("resolution", validRes.toDouble())
            .put("include_virtual_walls", true)
            .put("export_ply", true)
            .put("rover_profile", "both")
            .toString()
    }

    fun resetMapCmd(): String = JSONObject().put("type", "reset_map").toString()
}
