package com.ademesma.powershade.tiles

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Static description of every tile the app can show.
 *
 * The catalogue is deliberately declarative: adding a new tile means adding one
 * enum constant here plus one branch in [TileController]. Nothing else in the
 * app hard-codes tile ids.
 */
enum class TileId(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector = icon,
    val opensSettingsOnLongPress: Boolean = true,
    val defaultEnabled: Boolean = false
) {
    WIFI("wifi", "Wi-Fi", Icons.Filled.Wifi),
    BLUETOOTH("bluetooth", "Bluetooth", Icons.Filled.Bluetooth),
    MOBILE_DATA("mobile_data", "Mobile data", Icons.Filled.DataUsage),
    AIRPLANE("airplane", "Airplane mode", Icons.Filled.AirplanemodeActive),
    FLASHLIGHT("flashlight", "Flashlight", Icons.Filled.FlashlightOn, defaultEnabled = true),
    DND("dnd", "Do not disturb", Icons.Filled.DoNotDisturbOn),
    ROTATION("rotation", "Auto-rotate", Icons.Filled.ScreenRotation,
        activeIcon = Icons.Filled.ScreenLockRotation, defaultEnabled = true),
    BATTERY_SAVER("battery_saver", "Battery saver", Icons.Filled.BatterySaver),
    LOCATION("location", "Location", Icons.Filled.LocationOn),
    HOTSPOT("hotspot", "Hotspot", Icons.Filled.WifiTethering),
    CAST("cast", "Cast", Icons.Filled.Cast),
    DARK_MODE("dark_mode", "Dark mode", Icons.Filled.DarkMode,
        activeIcon = Icons.Filled.LightMode, defaultEnabled = true),
    SCREENSHOT("screenshot", "Screenshot", Icons.Filled.Screenshot),
    NFC("nfc", "NFC", Icons.Filled.Nfc),
    SETTINGS("settings", "Settings", Icons.Filled.Settings,
        opensSettingsOnLongPress = false, defaultEnabled = true),
    BRIGHTNESS("brightness", "Brightness", Icons.Filled.Brightness7, defaultEnabled = true),
    VOLUME("volume", "Volume", Icons.Filled.Vibration, defaultEnabled = true),
    THERMAL("thermal", "Thermal", Icons.Filled.Thermostat),
    USB("usb", "USB", Icons.Filled.Usb),
    WALLPAPER("wallpaper", "Wallpaper", Icons.Filled.Wallpaper);

    companion object {
        fun from(id: String): TileId? = entries.firstOrNull { it.id == id }

        val defaultOrder: List<TileId> = listOf(
            WIFI, BLUETOOTH, MOBILE_DATA, FLASHLIGHT, ROTATION, DARK_MODE,
            AIRPLANE, DND, BATTERY_SAVER, LOCATION, HOTSPOT, SCREENSHOT,
            NFC, CAST, SETTINGS
        )
    }
}
