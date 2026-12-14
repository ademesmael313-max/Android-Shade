package com.ademesma.powershade.core.util

import android.content.Context
import android.content.Intent
import android.os.Build
import com.ademesma.powershade.services.ShadeForegroundService

/**
 * Entry points for starting/stopping the resident shade service. All calls are
 * defensive: Android 12+ forbids starting foreground services from the
 * background, so failures are swallowed rather than crashing the caller.
 */
object ServiceBridge {

    fun start(context: Context) {
        val prefs = Prefs.getOrNull() ?: return
        prefs.serviceEnabled = true
        val intent = Intent(context, ShadeForegroundService::class.java).apply {
            action = ShadeForegroundService.ACTION_START
        }
        val ok = runCatching { context.startForegroundService(intent) }.isSuccess ||
            runCatching { context.startService(intent) }.isSuccess
        if (!ok) {
            // Most commonly a background-start restriction; the boot receiver will retry.
            android.util.Log.w("ServiceBridge", "Unable to start shade service from this context")
        }
    }

    fun stop(context: Context) {
        Prefs.getOrNull()?.serviceEnabled = false
        runCatching {
            context.startService(
                Intent(context, ShadeForegroundService::class.java).apply {
                    action = ShadeForegroundService.ACTION_STOP
                }
            )
        }
    }

    fun restartIfEnabled(context: Context) {
        if (Prefs.getOrNull()?.serviceEnabled == true) start(context)
    }

    fun isServiceSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
}
