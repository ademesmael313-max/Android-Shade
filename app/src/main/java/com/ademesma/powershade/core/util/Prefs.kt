package com.ademesma.powershade.core.util

import android.content.Context
import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * A single, typed facade over [SharedPreferences].
 *
 * The overlay constantly re-reads configuration (it lives outside any Activity),
 * so the preferences instance is cached statically and exposed through
 * [Prefs.get]. Every property is declared with [pref] / [stored], which keeps the
 * whole configuration surface readable and impossible to typo (no raw string keys
 * sprinkled through the codebase).
 */
class Prefs private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun bool(key: String, default: Boolean) = prefs.getBoolean(key, default)
    private fun int(key: String, default: Int) = prefs.getInt(key, default)
    private fun long(key: String, default: Long) = prefs.getLong(key, default)
    private fun float(key: String, default: Float) = prefs.getFloat(key, default)
    private fun str(key: String, default: String?) = prefs.getString(key, default)

    private fun putBool(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    private fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    private fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }

    private fun putFloat(key: String, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }

    private fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
    }

    private fun <T> pref(default: T, get: (String) -> T, put: (String, T) -> Unit) =
        object : ReadWriteProperty<Any?, T> {
            override fun getValue(thisRef: Any?, property: KProperty<*>): T = get(property.name)
            override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) =
                put(property.name, value)
        }

    // ---------------------------------------------------------------------
    // General / service
    // ---------------------------------------------------------------------
    var masterEnabled: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var serviceEnabled: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var autoStartOnBoot: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var startOnLockScreen: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var panelEnabled: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var statusBarEnabled: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var quickSettingsEnabled: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var onboardingDone: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var batteryPromptShown: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }

    // ---------------------------------------------------------------------
    // Status bar
    // ---------------------------------------------------------------------
    var clock24h: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var clockPosition: String by pref("left") { str(it, "left") ?: "left" } { k, v -> putString(k, v) }
    var clockSeconds: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var clockSizeSp: Int by pref(13) { int(it, 13) } { k, v -> putInt(k, v) }
    var showStatusDate: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var dateFormat: String by pref("EEE, d MMM") { str(it, "EEE, d MMM") ?: "EEE, d MMM" } { k, v ->
        putString(k, v)
    }
    var showBattery: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var batteryStyle: String by pref("horizontal") { str(it, "horizontal") ?: "horizontal" } { k, v ->
        putString(k, v)
    }
    var showBatteryPercent: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var batteryPercentInside: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var showSignal: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var signalStyle: String by pref("bars") { str(it, "bars") ?: "bars" } { k, v -> putString(k, v) }
    var showStatusWifi: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var wifiStyle: String by pref("waves") { str(it, "waves") ?: "waves" } { k, v -> putString(k, v) }
    var showNetworkSpeed: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var showCarrier: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var showStatusNotificationIcons: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var statusBarHeightDp: Int by pref(28) { int(it, 28) } { k, v -> putInt(k, v) }

    // ---------------------------------------------------------------------
    // Panel / header
    // ---------------------------------------------------------------------
    var showHeaderDate: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var showHeaderAvatar: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var showHeaderSearch: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var showHeaderWeather: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var headerWeatherCity: String by pref("") { str(it, "") ?: "" } { k, v -> putString(k, v) }
    var panelLayoutDensity: String by pref("comfortable") { str(it, "comfortable") ?: "comfortable" } { k, v ->
        putString(k, v)
    }
    var panelCornerRadiusDp: Int by pref(28) { int(it, 28) } { k, v -> putInt(k, v) }
    var showBrightnessSlider: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var showVolumePanel: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var weatherCacheJson: String? by pref<String?>(null) { str(it, null) } { k, v -> putString(k, v) }
    var panelBackgroundPath: String? by pref<String?>(null) { str(it, null) } { k, v -> putString(k, v) }
    var backgroundImageDim: Int by pref(35) { int(it, 35) } { k, v -> putInt(k, v) }
    var panelOpacity: Int by pref(96) { int(it, 96) } { k, v -> putInt(k, v) }
    var blurRadius: Int by pref(0) { int(it, 0) } { k, v -> putInt(k, v) }
    var dimBehindPanel: Int by pref(45) { int(it, 45) } { k, v -> putInt(k, v) }
    var extractWallpaperColors: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }

    // ---------------------------------------------------------------------
    // Quick settings
    // ---------------------------------------------------------------------
    var qsColumns: Int by pref(4) { int(it, 4) } { k, v -> putInt(k, v) }
    var qsRows: Int by pref(2) { int(it, 2) } { k, v -> putInt(k, v) }
    var tileSize: String by pref("medium") { str(it, "medium") ?: "medium" } { k, v -> putString(k, v) }
    var tileCornerRadiusDp: Int by pref(20) { int(it, 20) } { k, v -> putInt(k, v) }
    var hapticFeedback: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var tileLabelsVisible: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var brightnessAuto: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var savedBrightness: Int by pref(-1) { int(it, -1) } { k, v -> putInt(k, v) }

    var activeTileIds: List<String>?
        get() = str(KEY_TILES, null)?.split(',')?.filter { it.isNotBlank() }
        set(value) = putString(KEY_TILES, value?.joinToString(","))

    // ---------------------------------------------------------------------
    // Notifications
    // ---------------------------------------------------------------------
    var showTimestamps: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var notificationCornerRadiusDp: Int by pref(18) { int(it, 18) } { k, v -> putInt(k, v) }
    var hideSilent: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var groupByApp: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var sortMode: String by pref("time") { str(it, "time") ?: "time" } { k, v -> putString(k, v) }
    var maxNotifications: Int by pref(40) { int(it, 40) } { k, v -> putInt(k, v) }
    var showOngoing: Boolean by pref(true) { bool(it, true) } { k, v -> putBool(k, v) }
    var notificationIconsExpanded: Int by pref(5) { int(it, 5) } { k, v -> putInt(k, v) }

    // ---------------------------------------------------------------------
    // Theme
    // ---------------------------------------------------------------------
    var themeMode: String by pref("system") { str(it, "system") ?: "system" } { k, v -> putString(k, v) }
    var activePresetId: String by pref("material_you") { str(it, "material_you") ?: "material_you" } { k, v ->
        putString(k, v)
    }
    var customThemeJson: String? by pref<String?>(null) { str(it, null) } { k, v -> putString(k, v) }
    var useDynamicColor: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }
    var accentColorOverride: Long by pref(0L) { long(it, 0L) } { k, v -> putLong(k, v) }
    var wallpaperThemeSync: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }

    // ---------------------------------------------------------------------
    // Premium (local only — no billing backend wired up)
    // ---------------------------------------------------------------------
    var premiumUnlocked: Boolean by pref(false) { bool(it, false) } { k, v -> putBool(k, v) }

    // ---------------------------------------------------------------------
    // Usage statistics
    // ---------------------------------------------------------------------
    var shadeOpenCount: Long by pref(0L) { long(it, 0L) } { k, v -> putLong(k, v) }
    var lastExpandedAt: Long by pref(0L) { long(it, 0L) } { k, v -> putLong(k, v) }

    /** Register a listener that fires on *any* preference change. */
    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun resetAll() {
        prefs.edit().clear().apply()
    }

    /** Snapshot of everything for export. */
    fun exportEntries(): Map<String, *> = prefs.all

    companion object {
        private const val FILE = "power_shade_prefs"
        private const val KEY_TILES = "active_tile_ids"

        @Volatile
        private var instanceRef: Prefs? = null

        fun init(context: Context) {
            if (instanceRef == null) {
                synchronized(this) {
                    if (instanceRef == null) instanceRef = Prefs(context)
                }
            }
        }

        fun get(): Prefs = instanceRef ?: throw IllegalStateException("Prefs.init() not called")

        fun getOrNull(): Prefs? = instanceRef
    }
}
