package com.ademesma.powershade.core.util

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ademesma.powershade.services.PowerShadeAccessibilityService
import com.ademesma.powershade.services.PowerShadeNotificationListener

/** All the special-access checks this app needs, in one place. */
object PermissionUtils {

    fun hasOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun overlayIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    )

    fun hasWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun writeSettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_WRITE_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, PowerShadeNotificationListener::class.java)
        return enabled.split(':').any { entry ->
            ComponentName.unflattenFromString(entry) == expected
        }
    }

    fun notificationListenerIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expected = ComponentName(context, PowerShadeAccessibilityService::class.java)
        return enabled.split(':').any { entry ->
            ComponentName.unflattenFromString(entry) == expected
        }
    }

    fun accessibilityIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun hasDndAccess(context: Context): Boolean {
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        return manager?.isNotificationPolicyAccessGranted == true
    }

    fun dndAccessIntent(context: Context): Intent = Intent(
        Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    @android.annotation.SuppressLint("BatteryLife")
    fun batteryOptimizationIntent(context: Context): Intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    )

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasLocationPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    /** Opens [intent] defensively — some OEMs ship ROMs missing a settings screen. */
    fun launch(context: Context, intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrElse {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        false
    }

    /** Everything required for the shade to actually replace the panel. */
    fun requiredGrants(context: Context): List<Grant> = buildList {
        if (!hasOverlay(context)) add(Grant.Overlay)
        if (!isNotificationListenerEnabled(context)) add(Grant.NotificationAccess)
        if (!isAccessibilityEnabled(context)) add(Grant.Accessibility)
        if (!hasWriteSettings(context)) add(Grant.WriteSettings)
        if (!hasNotificationPermission(context)) add(Grant.PostNotifications)
    }

    fun isReady(context: Context): Boolean = requiredGrants(context).none {
        it == Grant.Overlay || it == Grant.NotificationAccess || it == Grant.Accessibility
    }

    enum class Grant(val title: String, val description: String) {
        Overlay(
            "Display over other apps",
            "Required to draw the custom status bar and panel on top of everything else."
        ),
        NotificationAccess(
            "Notification access",
            "Required to read your notifications so they can be shown in the custom panel."
        ),
        Accessibility(
            "Accessibility service",
            "Required to detect the swipe-down gesture over the status bar."
        ),
        WriteSettings(
            "Modify system settings",
            "Required to toggle Wi-Fi, brightness and other system switches."
        ),
        PostNotifications(
            "Post notifications",
            "Required to keep the shade service running in the background."
        )
    }
}
