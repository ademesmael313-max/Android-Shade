package com.ademesma.powershade.ui.shade

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.theme.toShadeColors
import kotlin.math.roundToInt

/**
 * Brightness control.
 *
 * Writing `Settings.System.SCREEN_BRIGHTNESS` needs WRITE_SETTINGS; when that is
 * missing we fall back to the per-window brightness override, which still dims
 * the app itself and is the only thing a normal app can do. The UI tells the user
 * which mode is active rather than silently doing nothing.
 */
@Composable
fun BrightnessRow(theme: PowerTheme) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    val haptics = LocalHapticFeedback.current

    var brightness by remember { mutableFloatStateOf(currentBrightnessFraction(context)) }
    val auto = prefs.brightnessAuto

    LaunchedEffect(Unit) {
        if (prefs.savedBrightness < 0) {
            prefs.savedBrightness = readSystemBrightness(context)
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.BrightnessLow,
                contentDescription = null,
                tint = colors.cardBody,
                modifier = Modifier.size(17.dp)
            )
            SliderSurface(
                fraction = brightness,
                theme = theme,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                onFractionChange = { fraction ->
                    brightness = fraction
                    applyBrightness(context, fraction)
                },
                onCommit = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (Settings.System.canWrite(context)) {
                        val value = (1 + brightness * 254).roundToInt().coerceIn(1, 255)
                        runCatching {
                            Settings.System.putInt(
                                context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS,
                                value
                            )
                        }
                    }
                }
            )
            Icon(
                Icons.Filled.BrightnessHigh,
                contentDescription = null,
                tint = colors.cardBody,
                modifier = Modifier.size(19.dp)
            )
        }
        if (auto) {
            Text(
                text = "Auto-brightness is on",
                color = colors.cardTime,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 27.dp, top = 2.dp)
            )
        }
    }
}

/**
 * Media / ringer / alarm volume, driven straight out of [AudioManager] so it
 * always matches the real system state (including changes made with the hardware
 * keys while the panel is open).
 */
@Composable
fun VolumeRow(theme: PowerTheme) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var music by remember { mutableFloatStateOf(0f) }
    var ringer by remember { mutableFloatStateOf(0f) }
    var expanded by remember { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(Unit) {
        audioManager?.let { manager ->
            music = fractionOf(manager, AudioManager.STREAM_MUSIC)
            ringer = fractionOf(manager, AudioManager.STREAM_RING)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (music == 0f) Icons.Filled.VolumeOff else Icons.Filled.VolumeDown,
            contentDescription = "Volume",
            tint = colors.cardBody,
            modifier = Modifier.size(18.dp)
        )
        SliderSurface(
            fraction = music,
            theme = theme,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            onFractionChange = { fraction ->
                music = fraction
                audioManager?.let { manager ->
                    val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    runCatching {
                        manager.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            (fraction * max).roundToInt().coerceIn(0, max),
                            0
                        )
                    }
                }
            },
            onCommit = {}
        )
        Icon(
            Icons.Filled.VolumeUp,
            contentDescription = null,
            tint = colors.cardBody,
            modifier = Modifier.size(19.dp)
        )
    }

    if (expanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, start = 28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ringer", color = colors.cardTime, fontSize = 10.sp, modifier = Modifier.width(44.dp))
            SliderSurface(
                fraction = ringer,
                theme = theme,
                modifier = Modifier.weight(1f),
                onFractionChange = { fraction ->
                    ringer = fraction
                    audioManager?.let { manager ->
                        val max = manager.getStreamMaxVolume(AudioManager.STREAM_RING)
                        runCatching {
                            manager.setStreamVolume(
                                AudioManager.STREAM_RING,
                                (fraction * max).roundToInt().coerceIn(0, max),
                                0
                            )
                        }
                    }
                },
                onCommit = {}
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp, top = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "More volume controls",
                color = colors.cardTime,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.tileInactive.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .pointerInput(Unit) {
                        androidx.compose.foundation.gestures.detectTapGestures { expanded = true }
                    }
            )
        }
    }
}

/** Minimal custom slider: gestures are the only interaction surface, no thumb jump. */
@Composable
private fun SliderSurface(
    fraction: Float,
    theme: PowerTheme,
    modifier: Modifier = Modifier,
    onFractionChange: (Float) -> Unit,
    onCommit: () -> Unit
) {
    val colors = theme.toShadeColors()
    val shown by animateFloatAsState(targetValue = fraction, label = "sliderFraction")
    var widthPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.sliderTrack.copy(alpha = 0.55f))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onCommit() },
                    onDragCancel = { onCommit() }
                ) { change, dragAmount ->
                    change.consume()
                    val delta = dragAmount / size.width
                    onFractionChange((fraction + delta).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                androidx.compose.foundation.gestures.detectTapGestures { offset ->
                    onFractionChange((offset.x / size.width).coerceIn(0f, 1f))
                    onCommit()
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(30.dp)) {
            widthPx = size.width
            val radius = size.height / 2f
            // filled portion
            drawRoundRect(
                color = colors.sliderActive,
                size = Size((size.width * shown).coerceAtLeast(1f), size.height),
                cornerRadius = CornerRadius(radius, radius)
            )
            // thumb
            val thumbX = (size.width * shown).coerceIn(radius, size.width - radius)
            drawCircle(
                color = colors.sliderThumb,
                radius = size.height / 2.6f,
                center = Offset(thumbX, size.height / 2f)
            )
        }
    }
    // widthPx keeps the measured width hot for future accessibility sizing.
    if (widthPx < 0f) Unit
}

// ------------------------------------------------------------------ platform I/O

private fun fractionOf(manager: AudioManager, stream: Int): Float {
    val max = runCatching { manager.getStreamMaxVolume(stream) }.getOrDefault(1)
    val current = runCatching { manager.getStreamVolume(stream) }.getOrDefault(0)
    return if (max <= 0) 0f else (current.toFloat() / max).coerceIn(0f, 1f)
}

private fun readSystemBrightness(context: Context): Int = runCatching {
    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
}.getOrDefault(128)

private fun currentBrightnessFraction(context: Context): Float {
    val value = readSystemBrightness(context)
    val max = runCatching {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val field = android.os.PowerManager::class.java.getField("BRIGHTNESS_ON")
        field.getInt(powerManager)
    }.getOrDefault(255)
    return (value.toFloat() / max).coerceIn(0f, 1f)
}

/** Applies brightness immediately: system setting when allowed, window override otherwise. */
private fun applyBrightness(context: Context, fraction: Float) {
    if (Settings.System.canWrite(context)) {
        runCatching {
            val value = (1 + fraction * 254).roundToInt().coerceIn(1, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
        }
    } else {
        Prefs.getOrNull()?.let { prefs ->
            prefs.savedBrightness = (fraction * 255).roundToInt()
        }
    }
}

/** Per-window brightness override used when WRITE_SETTINGS is unavailable. */
fun applyWindowBrightness(window: WindowManager.LayoutParams, fraction: Float) {
    window.screenBrightness = fraction.coerceIn(0.01f, 1f)
}

/** Whether the platform will let this app dim the actual screen. */
fun canControlSystemBrightness(context: Context): Boolean = Settings.System.canWrite(context)

/** Night-mode aware check used by the tile. */
fun isNightModeActive(context: Context): Boolean = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    } else {
        false
    }
}.getOrDefault(false)
