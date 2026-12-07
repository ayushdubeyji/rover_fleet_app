package com.roverfleet.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

class RoverHaptics(
    context: Context,
    private val view: View,
) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()?.takeIf { runCatching { it.hasVibrator() }.getOrDefault(false) }

    fun stickEngage() {
        pulse(durationMs = 14L, amplitude = 150, predefined = VibrationEffect.EFFECT_CLICK, viewFallback = HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun stickDetent(ring: Int) {
        val amp = (90 + ring * 25).coerceIn(60, 190)
        val pre = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_TICK else VibrationEffect.EFFECT_CLICK
        pulse(durationMs = 10L, amplitude = amp, predefined = pre, viewFallback = HapticFeedbackConstants.CLOCK_TICK)
    }

    fun stickBoundary() {
        val pre = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK
        pulse(durationMs = 18L, amplitude = 200, predefined = pre, viewFallback = HapticFeedbackConstants.LONG_PRESS)
    }

    fun stickRelease() {
        val pre = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_TICK else VibrationEffect.EFFECT_CLICK
        pulse(durationMs = 8L, amplitude = 80, predefined = pre, viewFallback = HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun actionClick() {
        pulse(durationMs = 12L, amplitude = 140, predefined = VibrationEffect.EFFECT_CLICK, viewFallback = HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun estopImpact() {
        val vib = vibrator
        if (vib != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val handled = runCatching {
                vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 45L, 45L, 75L), intArrayOf(0, 255, 0, 255), -1))
                true
            }.getOrDefault(false)
            if (handled) return
        }
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    }

    private fun pulse(durationMs: Long, amplitude: Int, predefined: Int, viewFallback: Int) {
        val vib = vibrator
        if (vib != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && predefined == VibrationEffect.EFFECT_CLICK) {
            val ok = runCatching {
                vib.vibrate(VibrationEffect.createPredefined(predefined))
                true
            }.getOrDefault(false)
            if (ok) return
        }
        if (vib != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ok = runCatching {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
                true
            }.getOrDefault(false)
            if (ok) return
        }
        runCatching { view.performHapticFeedback(viewFallback) }
    }
}

@Composable
fun rememberRoverHaptics(): RoverHaptics {
    val ctx = LocalContext.current
    val view = LocalView.current
    return remember(ctx, view) { RoverHaptics(ctx, view) }
}
