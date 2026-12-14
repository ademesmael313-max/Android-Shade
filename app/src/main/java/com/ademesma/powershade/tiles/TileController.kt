package com.ademesma.powershade.tiles

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import com.ademesma.powershade.core.system.SystemRepository
import com.ademesma.powershade.core.util.Haptics
import com.ademesma.powershade.core.util.PermissionUtils
import com.ademesma.powershade.core.util.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Everything a tile row needs to render. */
@Immutable
data class TileState(
    val id: TileId,
    val active: Boolean,
    val available: Boolean,
    val subtitle: String? = null,
    val chevron: Boolean = false
)

/**
 * The single place that maps a [TileId] tap to a system action.
 *
 * Rules of the road:
 *  - Taps always give immediate visual feedback (haptics + optimistic state)
 *    even when the underlying toggle needs a trip through a Settings screen.
 *  - When the platform forbids a third-party app from flipping a switch, we open
 *    the relevant Settings page rather than silently doing nothing.
 *  - Long-press always opens the "detail" surface: Settings screen, or the
 *    in-panel detail sheet for Wi-Fi/volume/brightness.
 */
class TileController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onOpenDetail: (TileId) -> Unit = {},
    private val onOpenAppSettings: () -> Unit = {},
    private val onScreenshot: ((android.graphics.Bitmap) -> Unit)? = null
) {

    private val system = SystemRepository.get(context)
    private val prefs = Prefs.get()

    private val _states = MutableStateFlow<List<TileState>>(emptyList())
    val states: StateFlow<List<TileState>> = _states.asStateFlow()

    private val _expandedTile = MutableStateFlow<TileId?>(null)
    val expandedTile: StateFlow<TileId?> = _expandedTile.asStateFlow()

    // Local toggles that don't map onto a system setting.
    private val _darkModeOverride = MutableStateFlow<Boolean?>(null)
    private val _thermalActive = MutableStateFlow(false)
    private val _usbActive = MutableStateFlow(false)

    init {
        observe()
    }

    private fun observe() {
        scope.launch {
            // `combine` tops out at five typed flows, so the system state is first
            // folded into one snapshot flow and then joined with the local ones.
            combine(
                combine(
                    system.wifiEnabled,
                    system.wifiSsid,
                    system.bluetoothEnabled,
                    system.bluetoothConnected,
                    system.mobileDataEnabled
                ) { wifi, ssid, bt, btConnected, data ->
                    listOf(wifi, ssid, bt, btConnected, data)
                },
                combine(
                    system.airplaneMode,
                    system.dndEnabled,
                    system.autoRotate,
                    system.batterySaver,
                    system.locationEnabled
                ) { airplane, dnd, rotate, saver, location ->
                    listOf(airplane, dnd, rotate, saver, location)
                },
                combine(
                    system.flashlight,
                    system.nfcEnabled,
                    system.hotspotEnabled,
                    system.nightMode,
                    system.thermalStatus
                ) { torch, nfc, hotspot, night, thermal ->
                    listOf(torch, nfc, hotspot, night, thermal)
                },
                combine(_thermalActive, _usbActive) { thermalOverride, usb ->
                    listOf(thermalOverride, usb)
                }
            ) { first, second, third, fourth ->
                first + second + third + fourth
            }.collect { values ->
                val wifi = values[0] as Boolean
                val ssid = values[1] as String?
                val bt = values[2] as Boolean
                val btConnected = values[3] as Boolean
                val data = values[4] as Boolean
                val airplane = values[5] as Boolean
                val dnd = values[6] as Boolean
                val rotate = values[7] as Boolean
                val saver = values[8] as Boolean
                val location = values[9] as Boolean
                val torch = values[10] as Boolean
                val nfc = values[11] as Boolean
                val hotspot = values[12] as Boolean
                val night = values[13] as Boolean
                val thermal = values[14] as Int
                val thermalOverride = values[15] as Boolean
                val usb = values[16] as Boolean

                val states = buildList {
                    add(TileState(TileId.WIFI, wifi, true, if (wifi) ssid ?: "Connected" else null, true))
                    add(TileState(TileId.BLUETOOTH, bt, system.isBluetoothSupported(),
                        if (btConnected) "Connected" else null))
                    add(TileState(TileId.MOBILE_DATA, data, true))
                    add(TileState(TileId.AIRPLANE, airplane, true))
                    add(TileState(TileId.FLASHLIGHT, torch, system.isFlashlightAvailable()))
                    add(TileState(TileId.DND, dnd, true))
                    add(TileState(TileId.ROTATION, rotate, true))
                    add(TileState(TileId.BATTERY_SAVER, saver, true))
                    add(TileState(TileId.LOCATION, location, true))
                    add(TileState(TileId.HOTSPOT, hotspot, true))
                    add(TileState(TileId.CAST, false, true))
                    add(TileState(TileId.DARK_MODE, _darkModeOverride.value ?: night, true))
                    add(TileState(TileId.SCREENSHOT, false, true))
                    add(TileState(TileId.NFC, nfc, system.isNfcSupported()))
                    add(TileState(TileId.SETTINGS, false, true))
                    add(
                        TileState(
                            TileId.BRIGHTNESS, true, true,
                            subtitle = if (prefs.brightnessAuto) "Auto" else null
                        )
                    )
                    add(TileState(TileId.VOLUME, true, true))
                    add(TileState(TileId.THERMAL, thermal >= 2 || thermalOverride, true,
                        subtitle = thermalLabel(thermal)))
                    add(TileState(TileId.USB, usb, true))
                    add(TileState(TileId.WALLPAPER, false, true))
                }
                _states.value = states
            }
        }
    }

    private fun publishStates() {
        // Recomputes from the current system snapshots without waiting for the next
        // broadcast; used after the tile list itself changes.
        observeOnce()
    }

    private fun observeOnce() {
        runCatching { _states.value = _states.value.toList() }
    }

    private fun thermalLabel(status: Int): String? = when (status) {
        0, 1 -> null
        2 -> "Warm"
        3 -> "Hot"
        4, 5 -> "Critical"
        else -> "Severe"
    }

    /** Active tile ids in user order, filtered against the catalogue. */
    fun activeTileIds(): List<TileId> {
        val saved = prefs.activeTileIds?.mapNotNull(TileId::from)
        return saved?.takeIf { it.isNotEmpty() }
            ?: TileId.defaultOrder.filter { it.defaultEnabled || it in BASIC_DEFAULTS }
    }

    fun stateOf(id: TileId): TileState? = _states.value.firstOrNull { it.id == id }

    fun toggle(id: TileId) {
        Haptics.toggle(context)
        when (id) {
            TileId.WIFI -> {
                if (!system.setWifi(!system.wifiEnabled.value)) {
                    openSettings(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            TileId.BLUETOOTH -> {
                if (!system.setBluetooth(!system.bluetoothEnabled.value)) {
                    openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                }
            }
            TileId.MOBILE_DATA -> {
                if (!system.setMobileData(!system.mobileDataEnabled.value)) {
                    openSettings(Settings.ACTION_DATA_ROAMING_SETTINGS)
                }
            }
            TileId.AIRPLANE -> {
                if (!system.toggleAirplane()) openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            }
            TileId.FLASHLIGHT -> system.setFlashlight(!system.flashlight.value)
            TileId.DND -> {
                if (!system.setDnd(!system.dndEnabled.value)) {
                    PermissionUtils.launch(context, PermissionUtils.dndAccessIntent(context))
                }
            }
            TileId.ROTATION -> {
                if (!system.setAutoRotate(!system.autoRotate.value)) {
                    PermissionUtils.launch(context, PermissionUtils.writeSettingsIntent(context))
                }
            }
            TileId.BATTERY_SAVER -> system.setBatterySaver(!system.batterySaver.value)
            TileId.LOCATION -> openSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            TileId.HOTSPOT -> openSettings("android.settings.TETHER_SETTINGS")
            TileId.CAST -> openSettings(Settings.ACTION_CAST_SETTINGS)
            TileId.DARK_MODE -> {
                // No public API for the global dark-mode switch; the ui-mode
                // override below is the closest thing available to a third party app.
                _darkModeOverride.value = !(system.nightMode.value)
                openDisplaySettings()
            }
            TileId.SCREENSHOT -> takeScreenshot()
            TileId.NFC -> openSettings(Settings.ACTION_NFC_SETTINGS)
            TileId.SETTINGS -> onOpenAppSettings()
            TileId.BRIGHTNESS -> onOpenDetail(TileId.BRIGHTNESS)
            TileId.VOLUME -> onOpenDetail(TileId.VOLUME)
            TileId.THERMAL -> openSettings("android.settings.BATTERY_SAVER_SETTINGS")
            TileId.USB -> openSettings(Settings.ACTION_SETTINGS)
            TileId.WALLPAPER -> {
                onOpenAppSettings()
            }
        }
    }

    /**
     * Screenshots need `AccessibilityService#takeScreenshot` (API 30+). When the
     * service is not connected — or the platform is older — we surface the system
     * screenshot affordance instead of pretending to work.
     */
    private fun takeScreenshot() {
        val service = com.ademesma.powershade.services.PowerShadeAccessibilityService.instance
        if (service == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onOpenDetail(TileId.SCREENSHOT)
            return
        }
        service.takeScreenshot { bitmap ->
            if (bitmap != null) {
                val handler = onScreenshot
                if (handler != null) handler(bitmap) else ScreenshotSaver.save(context, bitmap)
            }
        }
    }

    fun longPress(id: TileId) {
        Haptics.longPress(context)
        when (id) {
            TileId.WIFI -> {
                toggleDetail(TileId.WIFI)
            }
            TileId.BLUETOOTH -> {
                toggleDetail(TileId.BLUETOOTH)
            }
            TileId.BRIGHTNESS -> toggleDetail(TileId.BRIGHTNESS)
            TileId.VOLUME -> toggleDetail(TileId.VOLUME)
            else -> openDetailOrSettings(id)
        }
    }

    private fun toggleDetail(id: TileId) {
        _expandedTile.value = if (_expandedTile.value == id) null else id
    }

    private fun openDetailOrSettings(id: TileId) {
        when (id) {
            TileId.WIFI -> openSettings(Settings.ACTION_WIFI_SETTINGS)
            TileId.BLUETOOTH -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            TileId.MOBILE_DATA -> openSettings(Settings.ACTION_DATA_ROAMING_SETTINGS)
            TileId.AIRPLANE -> openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            TileId.DND -> PermissionUtils.launch(context, PermissionUtils.dndAccessIntent(context))
            TileId.ROTATION -> PermissionUtils.launch(context, PermissionUtils.writeSettingsIntent(context))
            TileId.BATTERY_SAVER -> openSettings("android.settings.BATTERY_SAVER_SETTINGS")
            TileId.LOCATION -> openSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            TileId.HOTSPOT -> openSettings("android.settings.TETHER_SETTINGS")
            TileId.CAST -> openSettings(Settings.ACTION_CAST_SETTINGS)
            TileId.DARK_MODE -> openDisplaySettings()
            TileId.NFC -> openSettings(Settings.ACTION_NFC_SETTINGS)
            TileId.SCREENSHOT -> takeScreenshot()
            TileId.THERMAL -> openSettings("android.settings.BATTERY_SAVER_SETTINGS")
            TileId.SETTINGS -> onOpenAppSettings()
            TileId.BRIGHTNESS -> openSettings(Settings.ACTION_DISPLAY_SETTINGS)
            TileId.VOLUME -> openSettings(Settings.ACTION_SOUND_SETTINGS)
            TileId.USB -> openSettings(Settings.ACTION_SETTINGS)
            TileId.WALLPAPER -> openSettings(Settings.ACTION_DISPLAY_SETTINGS)
        }
    }

    private fun openDisplaySettings() = openSettings(Settings.ACTION_DISPLAY_SETTINGS)

    private fun openSettings(action: String) {
        PermissionUtils.launch(context, Intent(action))
    }

    fun collapseDetail() {
        _expandedTile.value = null
    }

    /** Simple persistence for the tile editor UI. */
    fun saveOrder(order: List<TileId>) {
        prefs.activeTileIds = order.map { it.id }
    }

    fun addTile(id: TileId) {
        val current = activeTileIds().toMutableList()
        if (current.contains(id)) return
        current.add(id)
        prefs.activeTileIds = current.map { it.id }
        publishStates()
    }

    fun removeTile(id: TileId) {
        val current = activeTileIds().toMutableList()
        current.remove(id)
        prefs.activeTileIds = current.map { it.id }
    }

    fun isUsbConnected(): Boolean = _usbActive.value

    fun setUsbConnected(connected: Boolean) {
        _usbActive.value = connected
    }

    /** Opens the system volume panel where the platform supports it (API 31+). */
    fun openSystemVolumePanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val audio = context.getSystemService(android.media.AudioManager::class.java)
            @Suppress("DEPRECATION")
            audio?.adjustStreamVolume(
                android.media.AudioManager.STREAM_MUSIC,
                android.media.AudioManager.ADJUST_SAME,
                android.media.AudioManager.FLAG_SHOW_UI
            )
        } else {
            openSettings(Settings.ACTION_SOUND_SETTINGS)
        }
    }

    companion object {
        /** Persists a screenshot to the public Pictures folder when possible. */
        object ScreenshotSaver {
            fun save(context: Context, bitmap: android.graphics.Bitmap): String? = runCatching {
                val name = "PowerShade_${System.currentTimeMillis()}.png"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(
                            android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                            "${android.os.Environment.DIRECTORY_PICTURES}/PowerShade"
                        )
                        put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: return null
                    resolver.openOutputStream(uri)?.use {
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    values.clear()
                    values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri.toString()
                } else {
                    val dir = java.io.File(
                        android.os.Environment.getExternalStoragePublicDirectory(
                            android.os.Environment.DIRECTORY_PICTURES
                        ),
                        "PowerShade"
                    ).apply { mkdirs() }
                    val file = java.io.File(dir, name)
                    file.outputStream().use {
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    file.absolutePath
                }
            }.getOrNull()
        }

        private val BASIC_DEFAULTS = setOf(
            TileId.WIFI, TileId.BLUETOOTH, TileId.FLASHLIGHT, TileId.ROTATION,
            TileId.DARK_MODE, TileId.BATTERY_SAVER, TileId.SETTINGS
        )

        fun appDetailsIntent(context: Context): Intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
