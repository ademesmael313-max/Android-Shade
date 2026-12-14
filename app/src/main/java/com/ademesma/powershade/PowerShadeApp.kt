package com.ademesma.powershade

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ademesma.powershade.core.util.Prefs

/**
 * Application entry point. Everything that must survive process death is
 * persisted through [Prefs]; there is deliberately no global singleton state.
 */
class PowerShadeApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        Prefs.init(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val service = NotificationChannel(
            CHANNEL_SERVICE,
            getString(R.string.shade_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.shade_channel_description)
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET
        }
        manager.createNotificationChannel(service)

        val interactive = NotificationChannel(
            CHANNEL_NOTIFICATIONS,
            "Notification actions",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { setShowBadge(false) }
        manager.createNotificationChannel(interactive)
    }

    companion object {
        const val CHANNEL_SERVICE = "power_shade_service"
        const val CHANNEL_NOTIFICATIONS = "power_shade_actions"
        const val SERVICE_NOTIFICATION_ID = 0x5ADE

        lateinit var instance: PowerShadeApp
            private set
    }
}
