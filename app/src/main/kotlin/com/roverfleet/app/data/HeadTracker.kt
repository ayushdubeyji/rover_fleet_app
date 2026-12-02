package com.roverfleet.app.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.asin
import kotlin.math.roundToInt

object HeadTrackerMath {
    fun wrapAngleDeg(deg: Float): Float {
        var d = (deg + 180f) % 360f
        if (d < 0f) d += 360f
        return d - 180f
    }

    /** Maps relative head yaw/pitch degrees into 1000..2000 us gimbal servo targets. */
    fun mapAnglesToPanTilt(
        deltaYawDeg: Float,
        deltaPitchDeg: Float,
        invertPan: Boolean,
        invertTilt: Boolean,
        maxDeflectionDeg: Float = 45f,
    ): Pair<Int, Int> {
        val panSign = if (invertPan) -1f else 1f
        val tiltSign = if (invertTilt) -1f else 1f
        val panNorm = (deltaYawDeg / maxDeflectionDeg).coerceIn(-1f, 1f) * panSign
        val tiltNorm = (deltaPitchDeg / maxDeflectionDeg).coerceIn(-1f, 1f) * tiltSign
        val panUs = (1500f + panNorm * 500f).roundToInt().coerceIn(1000, 2000)
        val tiltUs = (1500f + tiltNorm * 500f).roundToInt().coerceIn(1000, 2000)
        return panUs to tiltUs
    }
}

class HeadTracker(
    context: Context,
    private val onAnglesChanged: (deltaYawDeg: Float, deltaPitchDeg: Float) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private var baseYawDeg: Float? = null
    private var basePitchDeg: Float? = null
    private var lastYawDeg = 0f
    private var lastPitchDeg = 0f

    fun start() {
        baseYawDeg = null
        basePitchDeg = null
        rotationSensor?.let { sensor ->
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    fun recenter() {
        baseYawDeg = lastYawDeg
        basePitchDeg = lastPitchDeg
        onAnglesChanged(0f, 0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rotMatrix = FloatArray(9)
        val orient = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        SensorManager.getOrientation(rotMatrix, orient)

        val yawDeg = Math.toDegrees(orient[0].toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(orient[1].toDouble()).toFloat()
        lastYawDeg = yawDeg
        lastPitchDeg = pitchDeg

        if (baseYawDeg == null || basePitchDeg == null) {
            baseYawDeg = yawDeg
            basePitchDeg = pitchDeg
        }
        val dYaw = HeadTrackerMath.wrapAngleDeg(yawDeg - (baseYawDeg ?: yawDeg))
        val dPitch = HeadTrackerMath.wrapAngleDeg(pitchDeg - (basePitchDeg ?: pitchDeg))
        onAnglesChanged(dYaw, dPitch)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
