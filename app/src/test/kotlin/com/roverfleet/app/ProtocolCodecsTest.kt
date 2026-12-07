package com.roverfleet.app

import com.roverfleet.app.data.HeadTrackerMath
import com.roverfleet.app.data.MecanumCodec
import com.roverfleet.app.data.Rover2wdCodec
import com.roverfleet.app.data.VioMapCodec
import com.roverfleet.app.model.DEFAULT_MAP_RESOLUTION_M
import com.roverfleet.app.model.MecanumState
import com.roverfleet.app.model.Rover2wdState
import com.roverfleet.app.model.Rover2wdTuning
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.SharedHomeMapState
import com.roverfleet.app.model.validateMapResolution
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolCodecsTest {

    @Test
    fun rover2wdParsesTelemetryAndSerializesCommands() {
        val grid = List(64) { 1200 + it }
        val json = """
            {
              "type": "telemetry",
              "connected": true,
              "seq": 42,
              "runtime_mode": "udp_live",
              "mode": 3,
              "mode_name": "ROS2_NAV",
              "pose": { "x": 1.25, "y": -0.45, "yaw": 0.5, "yaw_deg": 28.65 },
              "velocity": { "linear_mps": 0.35, "angular_radps": -0.2 },
              "battery_mv": 7980,
              "encoders": { "left_ticks": 310, "right_ticks": 318 },
              "pwm": { "left_permille": 410, "right_permille": 430 },
              "tof_mm": $grid,
              "clearance_mm": { "left": 900, "center": 1150, "right": 840, "front_us": 780, "rear": 1340 },
              "tuning": { "max_pwm_pct": 90, "scurve_kp": 1.15, "emergency_stop_mm": 280, "invert_left": true }
            }
        """.trimIndent()

        val parsed = Rover2wdCodec.parseTelemetry(json, Rover2wdState())
        assertNotNull(parsed)
        assertEquals(42L, parsed!!.seq)
        assertEquals(1.25f, parsed.poseX, 1e-4f)
        assertEquals(780, parsed.frontUsMm)
        assertEquals(1340, parsed.rearUsMm)
        assertEquals(64, parsed.tofGridMm.size)
        assertEquals(90, parsed.tuning.maxPwmPct)

        val driveObj = JSONObject(Rover2wdCodec.manualDriveCmd(0.6f, -0.25f))
        assertEquals("manual_drive", driveObj.getString("cmd"))
        assertEquals(600, driveObj.getInt("throttle_permille"))
        assertEquals(-250, driveObj.getInt("steer_permille"))

        val tuneObj = JSONObject(Rover2wdCodec.tuningCmd(Rover2wdTuning(maxPwmPct = 105)))
        assertEquals("tuning", tuneObj.getString("cmd"))
        assertEquals(95, tuneObj.getInt("max_pwm_pct"))

        val estopObj = JSONObject(Rover2wdCodec.simpleCmd("estop"))
        assertEquals("estop", estopObj.getString("cmd"))
    }

    @Test
    fun mecanumParsesTelemetryAndSerializesCommands() {
        val json = """
            {
              "mode": 9,
              "mode_name": "Full Auto",
              "link_type": "UDP+ROS2",
              "pos_x": -0.4,
              "pos_y": 0.9,
              "yaw_deg": -45.0,
              "pwm_fl": 38,
              "pwm_fr": 42,
              "pwm_rl": 40,
              "pwm_rr": 44,
              "tof_l_mm": 640,
              "tof_r_mm": 1220,
              "radar_pres": true,
              "radar_mm": 1520,
              "doa_deg": -28.0,
              "doa_conf": 0.91,
              "voice_state": "WAKE_ATTENTIVE",
              "auto_state_name": "CLEAR CRUISE",
              "pi_cam": { "cam_online": true, "fps": 25.0, "cpu_temp_c": 52.3, "vis_f_mm": 1400, "vis_l_mm": 800, "vis_r_mm": 900 }
            }
        """.trimIndent()

        val parsed = MecanumCodec.parseTelemetry(json, MecanumState())
        assertTrue(parsed.connected)
        assertEquals(9, parsed.mode)
        assertEquals(listOf(38, 42, 40, 44), parsed.wheelPwm)
        assertTrue(parsed.radarPresence)
        assertEquals(-28.0f, parsed.doaDeg, 1e-3f)
        assertTrue(parsed.piCamOnline)

        val ctrlObj = JSONObject(MecanumCodec.controlCmd(0.5f, -0.25f, 0.1f, 70, 1, flags = 1))
        assertEquals("control", ctrlObj.getString("type"))
        assertEquals(70, ctrlObj.getInt("speed"))
        assertEquals(1, ctrlObj.getInt("flags"))

        val modeObj = JSONObject(MecanumCodec.setModeCmd(7, false))
        assertEquals("set_mode", modeObj.getString("type"))
        assertEquals(7, modeObj.getInt("mode"))
        assertFalse(modeObj.getBoolean("crash_prot"))

        val gimbalObj = JSONObject(MecanumCodec.panTiltCmd(1650, 1380))
        assertEquals("pan_tilt", gimbalObj.getString("type"))
        assertEquals(1650, gimbalObj.getInt("pan"))
        assertEquals(1380, gimbalObj.getInt("tilt"))
    }

    @Test
    fun vioMapEnforcesResolutionFloorAndBuildsCommands() {
        assertEquals(DEFAULT_MAP_RESOLUTION_M, validateMapResolution(0.02f), 1e-5f)
        var rejected = false
        try {
            validateMapResolution(0.005f)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("Expected < 0.01 m/px resolution to be rejected", rejected)

        val mapJson = """
            {
              "type": "map",
              "width_px": 2,
              "height_px": 2,
              "resolution": 0.02,
              "origin_x_m": -1.0,
              "origin_y_m": -1.0,
              "data": [-1, 0, 95, 12],
              "virtual_walls": [2]
            }
        """.trimIndent()
        val parsed = VioMapCodec.parseMessage(mapJson, SharedHomeMapState())!!
        assertEquals(2, parsed.widthPx)
        assertEquals(0.02f, parsed.resolutionM, 1e-5f)
        assertTrue(parsed.virtualWallIndices.contains(2))

        val profObj = JSONObject(VioMapCodec.profileCmd(RoverType.MECANUM))
        assertEquals("profile", profObj.getString("type"))
        assertEquals("mecanum", profObj.getString("rover_profile"))

        val wallObj = JSONObject(VioMapCodec.virtualWallCmd("draw", 0.1f, 0.2f, 0.5f, 0.2f))
        assertEquals("virtual_wall", wallObj.getString("type"))
        assertEquals("draw", wallObj.getString("action"))

        val exportObj = JSONObject(VioMapCodec.exportMapCmd("home_map", 0.02f))
        assertEquals("export_map", exportObj.getString("type"))
        assertEquals(0.02, exportObj.getDouble("resolution"), 1e-4)
        assertEquals("both", exportObj.getString("rover_profile"))
    }

    @Test
    fun headTrackerMapsYawPitchWithInvertFlags() {
        val (p1, t1) = HeadTrackerMath.mapAnglesToPanTilt(45f, -45f, invertPan = false, invertTilt = false)
        assertEquals(2000, p1)
        assertEquals(1000, t1)

        val (p2, t2) = HeadTrackerMath.mapAnglesToPanTilt(45f, -45f, invertPan = true, invertTilt = true)
        assertEquals(1000, p2)
        assertEquals(2000, t2)
    }

    @Test
    fun rover2wdSupportsAnimalModeAndTofYaw() {
        val animalTelemetry = """
            {
              "type": "telemetry",
              "connected": true,
              "seq": 55,
              "mode": 7,
              "tof_yaw_deg": 180.0,
              "surfel_count": 240
            }
        """.trimIndent()
        val parsedAnimal = Rover2wdCodec.parseTelemetry(animalTelemetry, Rover2wdState())!!
        assertEquals(7, parsedAnimal.mode)
        assertEquals("ANIMAL", parsedAnimal.modeName)
        assertFalse(parsedAnimal.estopActive)
        assertFalse(parsedAnimal.hubConnected)
        assertEquals(180f, parsedAnimal.tofYawDeg, 1e-4f)
        assertEquals(240, parsedAnimal.surfelCount)

        val autoMapTelemetry = """
            {
              "type": "telemetry",
              "connected": true,
              "seq": 56,
              "mode": 6
            }
        """.trimIndent()
        val parsedMap = Rover2wdCodec.parseTelemetry(autoMapTelemetry, Rover2wdState())!!
        assertEquals("AUTO_MAP", parsedMap.modeName)
        assertFalse(parsedMap.estopActive)

        val modeCmdObj = JSONObject(Rover2wdCodec.setModeCmd(7))
        assertEquals("set_mode", modeCmdObj.getString("cmd"))
        assertEquals(7, modeCmdObj.getInt("mode"))

        val tofCmdObj = JSONObject(Rover2wdCodec.setTofYawCmd(180f))
        assertEquals("set_tof_yaw", tofCmdObj.getString("cmd"))
        assertEquals(180.0, tofCmdObj.getDouble("tof_yaw_deg"), 1e-4)
    }
}
