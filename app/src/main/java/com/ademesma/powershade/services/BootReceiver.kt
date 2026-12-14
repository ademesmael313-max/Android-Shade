package com.ademesma.powershade.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ServiceBridge

/**
 * Restores the shade after a reboot or an app update.
 *
 * Starting a foreground service directly from `BOOT_COMPLETED` is allowed on
 * Android 12+ for a handful of exemptions, but several OEM ROMs still block it.
 * We therefore schedule the start through a short delay (giving the system time
 * to settle) and never crash if it is refused — the accessibility service will
 * bring the windows up on its own as soon as it reconnects.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in HANDLED_ACTIONS) return
        val prefs = Prefs.getOrNull() ?: Prefs.init(context).let { Prefs.get() }

        if (!prefs.autoStartOnBoot) return
        if (!prefs.serviceEnabled) {
            // Service was enabled but the process died: restore intent if the user
            // had the master switch on.
            if (!prefs.masterEnabled) return
            prefs.serviceEnabled = true
        }

        val pending = goAsync()
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            runCatching { ServiceBridge.start(context) }
            runCatching { PowerShadeAccessibilityService.setEnabled(prefs.masterEnabled) }
            pending.finish()
        }, BOOT_DELAY_MS)
    }

    companion object {
        private const val BOOT_DELAY_MS = 4_000L
        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON"
        )
    }
}
