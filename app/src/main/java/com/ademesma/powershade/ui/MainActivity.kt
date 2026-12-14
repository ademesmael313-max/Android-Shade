package com.ademesma.powershade.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.ademesma.powershade.core.system.SystemRepository
import com.ademesma.powershade.core.util.PermissionUtils
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ServiceBridge
import com.ademesma.powershade.theming.ThemeManager
import kotlinx.coroutines.launch

/**
 * The onboarding + settings app. Everything the user configures here is written
 * straight to [Prefs]; the overlay observes those preferences and repaints.
 */
class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                android.util.Log.i("MainActivity", "POST_NOTIFICATIONS declined; service stays silent")
            }
        }

    /** API 33+ requires a runtime grant before the resident service can post. */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (PermissionUtils.hasNotificationPermission(this)) return
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = Prefs.get()
        val themeManager = ThemeManager(this)

        // Pre-resolve the wallpaper accent in the background so the theme picker
        // has something to show without blocking the first frame.
        lifecycleScope.launch {
            if (prefs.wallpaperThemeSync || prefs.useDynamicColor) {
                runCatching { themeManager.refreshWallpaperAccent() }
            }
        }

        // Warm up system state so tiles are already populated on first open.
        SystemRepository.get(this).start()

        // If the service was left enabled but the process died, restore it.
        if (prefs.serviceEnabled && PermissionUtils.isReady(this)) {
            ServiceBridge.restartIfEnabled(this)
        }

        requestNotificationPermissionIfNeeded()

        setContent {
            PowerShadeApp(
                onFinish = { finish() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // The shade may have been enabled/disabled in system settings while we
        // were away; make sure the resident state matches.
        val prefs = Prefs.get()
        if (prefs.serviceEnabled && PermissionUtils.isReady(this)) {
            ServiceBridge.restartIfEnabled(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
