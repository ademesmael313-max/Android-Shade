package com.ademesma.powershade.core.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Haptic feedback that respects the user's preference and degrades gracefully on
 * devices without a vibrator (tablets, emulators, some TVs).
 */
object Haptics {

    fun tap(context: Context) {
        if (!Prefs.getOrNull()?.hapticFeedback.orFalse()) return
        vibrate(context, 12L, 60)
    }

    fun toggle(context: Context) {
        if (!Prefs.getOrNull()?.hapticFeedback.orFalse()) return
        vibrate(context, 18L, 110)
    }

    fun longPress(context: Context) {
        if (!Prefs.getOrNull()?.hapticFeedback.orFalse()) return
        vibrate(context, 28L, 140)
    }

    private fun vibrate(context: Context, durationMs: Long, amplitude: Int) {
        val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    private fun Boolean?.orFalse(): Boolean = this == true
}
