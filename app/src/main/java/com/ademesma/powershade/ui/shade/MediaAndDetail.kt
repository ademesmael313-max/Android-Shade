package com.ademesma.powershade.ui.shade

import android.content.Context
import android.media.AudioManager
import android.net.wifi.WifiManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.notifications.ShadeNotification
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.tiles.TileController
import com.ademesma.powershade.tiles.TileId
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * Inline media controls.
 *
 * Media notifications (`Notification.CATEGORY_TRANSPORT` / `MediaStyle`) carry
 * their own transport actions. Rather than binding to a `MediaSession` — which
 * requires the token to still be alive and is frequently stale — we simply reuse
 * the notification's PendingIntents, which the owning app keeps up to date.
 * Play/pause state is inferred from the transport action titles.
 */
@Composable
fun MediaCard(theme: PowerTheme, notifications: List<ShadeNotification>) {
    val colors = theme.toShadeColors()
    val media = notifications.firstOrNull { it.category == android.app.Notification.CATEGORY_TRANSPORT }
        ?: return

    val playPause = media.actions.firstOrNull {
        it.title.contains("pause", true) || it.title.contains("play", true)
    }
    val next = media.actions.firstOrNull { it.title.contains("next", true) }
    val previous = media.actions.firstOrNull { it.title.contains("previous", true) || it.title.contains("prev", true) }
    val isPlaying = playPause?.title?.contains("pause", true) == true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(colors.cardCornerRadiusDp.dp))
            .background(colors.cardSurface.copy(alpha = if (colors.isDark) 0.9f else 0.97f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.tileActive),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = colors.tileIconActive,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title ?: media.appName,
                    color = colors.cardTitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = media.text ?: media.appName,
                    color = colors.cardBody,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { previous?.intent?.let { runCatching { it.send() } } },
                enabled = previous != null
            ) {
                Icon(
                    Icons.Filled.SkipPrevious,
                    contentDescription = "Previous",
                    tint = colors.cardTitle.copy(alpha = if (previous != null) 1f else 0.3f)
                )
            }
            IconButton(onClick = { playPause?.intent?.let { runCatching { it.send() } } }) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = colors.cardTitle
                )
            }
            IconButton(
                onClick = { next?.intent?.let { runCatching { it.send() } } },
                enabled = next != null
            ) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = "Next",
                    tint = colors.cardTitle.copy(alpha = if (next != null) 1f else 0.3f)
                )
            }
        }
    }
}

/**
 * The panel that appears when a tile is long-pressed: Wi-Fi network list,
 * Bluetooth devices, and fine-grained volume sliders.
 */
@Composable
fun TileDetailSheet(
    controller: TileController,
    theme: PowerTheme,
    onClose: () -> Unit
) {
    val colors = theme.toShadeColors()
    val expanded by controller.expandedTile.collectAsState()
    val tile = expanded ?: return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(colors.tileCornerRadiusDp.dp))
            .background(colors.tileInactive.copy(alpha = if (colors.isDark) 0.85f else 0.75f))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tile.label,
                color = colors.cardTitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = colors.cardBody,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        when (tile) {
            TileId.WIFI -> WifiDetail(theme = theme)
            TileId.BLUETOOTH -> BluetoothDetail(theme = theme)
            TileId.VOLUME -> VolumeDetail(theme = theme)
            TileId.BRIGHTNESS -> BrightnessDetail(theme = theme)
            else -> Text(
                "No quick controls for this tile.",
                color = colors.cardBody,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun WifiDetail(theme: PowerTheme) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val wifiManager = remember { context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager }
    val enabled = remember { mutableStateOf(wifiManager?.isWifiEnabled == true) }
    val networks = remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        networks.value = runCatching {
            @Suppress("DEPRECATION")
            wifiManager?.scanResults
                ?.map { it.SSID }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.sorted()
                ?: emptyList()
        }.getOrDefault(emptyList())
        runCatching {
            @Suppress("DEPRECATION")
            wifiManager?.startScan()
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Wifi, contentDescription = null, tint = colors.cardTitle, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Wi-Fi", color = colors.cardTitle, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = enabled.value,
            onCheckedChange = { enabled.value = it },
            enabled = false
        )
    }
    if (networks.value.isEmpty()) {
        Text(
            "Open Wi-Fi settings to see available networks.",
            color = colors.cardTime,
            fontSize = 10.5.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    } else {
        networks.value.take(4).forEach { ssid ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { }
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Wifi,
                    contentDescription = null,
                    tint = colors.cardBody,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(ssid, color = colors.cardBody, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BluetoothDetail(theme: PowerTheme) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val paired = remember {
        runCatching {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
            manager?.adapter?.bondedDevices?.map { it.name ?: it.address } ?: emptyList()
        }.getOrDefault(emptyList())
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = colors.cardTitle, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Paired devices", color = colors.cardTitle, fontSize = 11.5.sp)
    }
    if (paired.isEmpty()) {
        Text(
            "No paired devices, or Bluetooth permission not granted.",
            color = colors.cardTime,
            fontSize = 10.5.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    } else {
        paired.take(4).forEach { name ->
            Text(
                name,
                color = colors.cardBody,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp, start = 24.dp)
            )
        }
    }
}

@Composable
private fun VolumeDetail(theme: PowerTheme) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    val streams = listOf(
        "Media" to AudioManager.STREAM_MUSIC,
        "Ring" to AudioManager.STREAM_RING,
        "Alarm" to AudioManager.STREAM_ALARM,
        "Notification" to AudioManager.STREAM_NOTIFICATION,
        "System" to AudioManager.STREAM_SYSTEM
    )

    streams.forEach { (label, stream) ->
        val max = remember(stream) { audio?.getStreamMaxVolume(stream) ?: 1 }
        var value by remember(stream) {
            mutableFloatStateOf((audio?.getStreamVolume(stream) ?: 0).toFloat() / max.coerceAtLeast(1))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = colors.cardBody, fontSize = 10.5.sp, modifier = Modifier.width(72.dp))
            Slider(
                value = value,
                onValueChange = { newValue ->
                    value = newValue
                    runCatching {
                        audio?.setStreamVolume(stream, (newValue * max).toInt().coerceIn(0, max), 0)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BrightnessDetail(theme: PowerTheme) {
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Auto brightness", color = colors.cardTitle, fontSize = 11.5.sp)
            Text(
                if (prefs.brightnessAuto) "Following ambient light" else "Manual brightness",
                color = colors.cardTime,
                fontSize = 10.sp
            )
        }
        Switch(
            checked = prefs.brightnessAuto,
            onCheckedChange = { prefs.brightnessAuto = it }
        )
    }
    AnimatedVisibility(visible = prefs.brightnessAuto) {
        Text(
            "Auto-brightness requires the system setting screen on most devices.",
            color = colors.cardTime,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
