package com.ademesma.powershade.services

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ademesma.powershade.PowerShadeApp
import com.ademesma.powershade.R
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ServiceBridge
import com.ademesma.powershade.panel.ShadeWindowManager
import com.ademesma.powershade.ui.MainActivity

/**
 * Keeps the shade resident and gives the user an obvious "this is running" entry
 * point.
 *
 * On Android 12+ a foreground service cannot be started from the background, and
 * on Android 14 the special-use type must be declared (it is, in the manifest).
 * All start attempts are therefore defensive and fall back to a plain
 * `startService` (which still works while the app is in the foreground, e.g. when
 * the user flips the master switch).
 *
 * Note: the overlay windows themselves live in the AccessibilityService, because
 * `TYPE_ACCESSIBILITY_OVERLAY` windows may only be added from there. This service
 * exists to keep the process warm and to reflect the enabled state in the system
 * notification shade.
 */
class ShadeForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startInForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Prefs.getOrNull()?.serviceEnabled = false
                PowerShadeAccessibilityService.setEnabled(false)
                ShadeWindowManager.current()?.removeWindows()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                val prefs = Prefs.get()
                prefs.masterEnabled = !prefs.masterEnabled
                PowerShadeAccessibilityService.setEnabled(prefs.masterEnabled)
                updateNotification()
            }
            ACTION_REFRESH -> {
                ShadeWindowManager.current()?.refreshTheme()
            }
            else -> {
                startInForeground()
            }
        }
        return START_STICKY
    }

    private fun startInForeground() {
        val notification = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    PowerShadeApp.SERVICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(PowerShadeApp.SERVICE_NOTIFICATION_ID, notification)
            }
        }.onFailure {
            android.util.Log.w("ShadeForegroundService", "Unable to enter foreground: ${it.message}")
        }
    }

    private fun updateNotification() {
        runCatching {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager?.notify(PowerShadeApp.SERVICE_NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val masterEnabled = Prefs.getOrNull()?.masterEnabled ?: true
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggle = PendingIntent.getService(
            this,
            1,
            Intent(this, ShadeForegroundService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, ShadeForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, PowerShadeApp.CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.shade_service_title))
            .setContentText(
                if (masterEnabled) getString(R.string.shade_service_text)
                else "Shade is paused — tap to resume"
            )
            .setContentIntent(openApp)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, if (masterEnabled) "Pause" else "Resume", toggle)
            .addAction(0, "Stop", stop)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.ademesma.powershade.action.START"
        const val ACTION_STOP = "com.ademesma.powershade.action.STOP"
        const val ACTION_TOGGLE = "com.ademesma.powershade.action.TOGGLE"
        const val ACTION_REFRESH = "com.ademesma.powershade.action.REFRESH"

        fun start(context: android.content.Context) = ServiceBridge.start(context)
        fun stop(context: android.content.Context) = ServiceBridge.stop(context)
    }
}
