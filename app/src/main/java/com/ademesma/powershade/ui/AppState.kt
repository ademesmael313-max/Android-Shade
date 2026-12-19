package com.ademesma.powershade.ui

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ademesma.powershade.core.util.PermissionUtils
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ServiceBridge
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.theming.model.PowerTheme

/**
 * Observable app-level state for the settings UI.
 *
 * Deliberately a plain class rather than a ViewModel: the settings app has no
 * async data source beyond SharedPreferences, and holding it in the Activity's
 * composition keeps theme changes instantly visible (including when the overlay
 * edits the same values).
 */
@Stable
class AppState(
    private val context: Context,
    val themeManager: ThemeManager
) {
    val prefs: Prefs = Prefs.get()

    var theme by mutableStateOf(themeManager.current.value)
        private set

    var grantsVersion by mutableIntStateOf(0)
        private set

    var serviceRunning by mutableStateOf(prefs.serviceEnabled)

    /**
     * Keeps [theme] in lock-step with the `ThemeManager` flow collected by the
     * shell. Screens read `appState.theme`, so this closes the gap where the
     * overlay changes a preference behind the Activity's back.
     */
    fun syncTheme(newTheme: PowerTheme) {
        if (theme != newTheme) theme = newTheme
    }

    fun refreshTheme() {
        themeManager.refresh()
        theme = themeManager.current.value
    }

    /**
     * Persists [newTheme] as the custom theme. Named [setCustomTheme] rather
     * than `setTheme` because the `theme` property already owns that JVM
     * setter signature (`setTheme(PowerTheme)V` = platform declaration clash).
     */
    fun setCustomTheme(newTheme: PowerTheme) {
        themeManager.saveCustomTheme(newTheme)
        refreshTheme()
    }

    fun applyPreset(id: String) {
        themeManager.selectPreset(id)
        refreshTheme()
    }

    /** Increments a counter so every screen recomposes after returning from Settings. */
    fun refreshGrants() {
        grantsVersion++
    }

    fun grants(): List<PermissionUtils.Grant> = PermissionUtils.requiredGrants(context)

    fun isReady(): Boolean = PermissionUtils.isReady(context)

    fun setServiceEnabled(enabled: Boolean) {
        if (enabled) {
            ServiceBridge.start(context)
        } else {
            ServiceBridge.stop(context)
        }
        serviceRunning = enabled
    }
}
