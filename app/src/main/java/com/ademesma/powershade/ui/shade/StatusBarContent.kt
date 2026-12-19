package com.ademesma.powershade.ui.shade

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.system.SystemRepository
import com.ademesma.powershade.core.util.Formatters
import com.ademesma.powershade.core.util.Haptics
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.ui.motion.RollingNumber
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.theme.toShadeColors
import kotlinx.coroutines.delay

/**
 * The custom status bar strip.
 *
 * Renders entirely with Compose so the clock, battery shape, signal style and
 * colours are all themeable. Battery / signal / Wi-Fi are drawn as vectors rather
 * than icon fonts so the "style" settings (horizontal, circle, capsule, square)
 * are a parameter change rather than four sets of assets.
 */
@Composable
fun StatusBarContent(
    theme: PowerTheme,
    onExpandRequest: () -> Unit
) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    val system = remember { SystemRepository.get(context) }

    val battery by system.batteryLevel.collectAsState()
    val charging by system.batteryCharging.collectAsState()
    val wifi by system.wifiEnabled.collectAsState()
    val signal by system.cellularSignal.collectAsState()
    val bluetooth by system.bluetoothEnabled.collectAsState()
    val airplane by system.airplaneMode.collectAsState()
    val nfc by system.nfcEnabled.collectAsState()
    val speed by system.networkSpeed.collectAsState()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(if (prefs.clockSeconds) 500L else 5_000L)
        }
    }

    val iconColor = colors.statusBarIcon
    val clock = Formatters.clock(now, prefs.clock24h, prefs.clockSeconds)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp, max = 34.dp)
            .background(colors.statusBarSurface)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset -> if (offset.y > size.height * 0.4f) Unit },
                    onDragEnd = { onExpandRequest() }
                ) { _, dragAmount ->
                    if (dragAmount > 12f) onExpandRequest()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onExpandRequest() },
                    onLongPress = {
                        Haptics.longPress(context)
                        onExpandRequest()
                    }
                )
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val clockFirst = prefs.clockPosition == "left"
        val clockCentered = prefs.clockPosition == "center"

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (clockFirst) {
                ClockText(text = clock, theme = theme, sizeSp = prefs.clockSizeSp)
                Spacer(Modifier.width(8.dp))
            }
            if (prefs.showStatusDate) {
                Text(
                    text = Formatters.date(now, prefs.dateFormat),
                    color = iconColor.copy(alpha = 0.75f),
                    fontSize = 9.5.sp
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (airplane) {
                    AirplaneGlyph(iconColor)
                } else {
                    if (prefs.showSignal) {
                        SignalGlyph(
                            level = signal,
                            color = iconColor,
                            style = prefs.signalStyle
                        )
                    }
                    if (prefs.showStatusWifi) {
                        if (wifi) {
                            WifiGlyph(iconColor, style = prefs.wifiStyle)
                        } else {
                            Icon(
                                Icons.Filled.WifiOff,
                                contentDescription = "Wi-Fi off",
                                tint = iconColor.copy(alpha = 0.45f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                if (bluetooth) {
                    Icon(
                        Icons.Filled.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = iconColor,
                        modifier = Modifier.size(11.dp)
                    )
                }
                if (nfc) {
                    Icon(
                        Icons.Filled.Nfc,
                        contentDescription = "NFC",
                        tint = iconColor,
                        modifier = Modifier.size(11.dp)
                    )
                }
                if (prefs.showNetworkSpeed && speed > 1024) {
                    Text(
                        text = Formatters.bytesPerSecond(speed),
                        color = iconColor.copy(alpha = 0.8f),
                        fontSize = 8.5.sp
                    )
                }
                if (prefs.showBattery) {
                    BatteryGlyph(
                        level = battery,
                        charging = charging,
                        color = iconColor,
                        style = prefs.batteryStyle,
                        percentInside = prefs.batteryPercentInside
                    )
                    if (prefs.showBatteryPercent && !prefs.batteryPercentInside) {
                        RollingNumber(
                            text = "$battery%",
                            color = iconColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (!clockFirst && !clockCentered) {
                Spacer(Modifier.width(8.dp))
                ClockText(text = clock, theme = theme, sizeSp = prefs.clockSizeSp)
            }
        }

        if (clockCentered) {
            ClockText(text = clock, theme = theme, sizeSp = prefs.clockSizeSp)
        }
    }
}

@Composable
private fun ClockText(text: String, theme: PowerTheme, sizeSp: Int) {
    val colors = theme.toShadeColors()
    RollingNumber(
        text = text,
        color = colors.clock,
        fontSize = sizeSp.sp,
        fontWeight = FontWeight.Medium
    )
}

/** Signal strength drawn as 4 ascending bars. */
@Composable
private fun SignalGlyph(level: Int, color: Color, style: String) {
    Canvas(modifier = Modifier.size(14.dp)) {
        if (style == "triangle") {
            val path = Path().apply {
                moveTo(size.width * 0.1f, size.height * 0.9f)
                lineTo(size.width * 0.9f, size.height * 0.9f)
                lineTo(size.width * 0.9f, size.height * 0.2f)
                close()
            }
            drawPath(path, color.copy(alpha = 0.35f))
            val fraction = (level / 5f).coerceIn(0f, 1f)
            if (fraction > 0f) {
                val path2 = Path().apply {
                    moveTo(size.width * 0.1f, size.height * 0.9f)
                    lineTo(size.width * (0.1f + 0.8f * fraction), size.height * 0.9f)
                    lineTo(size.width * (0.1f + 0.8f * fraction), size.height * (0.9f - 0.7f * fraction))
                    close()
                }
                drawPath(path2, color)
            }
            return@Canvas
        }
        val barWidth = size.width / 6.5f
        val gap = barWidth * 0.55f
        val active = level.coerceIn(0, 4)
        repeat(4) { index ->
            val barHeight = size.height * (0.32f + index * 0.22f)
            val left = index * (barWidth + gap)
            drawRoundRect(
                color = if (index < active) color else color.copy(alpha = 0.28f),
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 3f, barWidth / 3f)
            )
        }
    }
}

/** Wi-Fi strength drawn as arcs; 0 arcs means "off". */
@Composable
private fun WifiGlyph(color: Color, style: String) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val center = Offset(size.width / 2f, size.height * 0.78f)
        if (style == "dot") {
            drawCircle(color, radius = size.width * 0.11f, center = center)
            drawArc(
                color = color.copy(alpha = 0.6f),
                startAngle = 200f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(size.width * 0.12f, size.height * 0.22f),
                size = Size(size.width * 0.76f, size.height * 0.76f),
                style = Stroke(width = size.width * 0.11f, cap = StrokeCap.Round)
            )
            return@Canvas
        }
        val stroke = size.width * 0.10f
        listOf(0.42f, 0.66f, 0.92f).forEachIndexed { index, radiusFraction ->
            val inset = size.width * (0.5f - radiusFraction / 2f)
            drawArc(
                color = color.copy(alpha = 1f - index * 0.12f),
                startAngle = 205f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(inset, inset * 0.9f),
                size = Size(size.width * radiusFraction, size.width * radiusFraction),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        drawCircle(color, radius = size.width * 0.075f, center = center)
    }
}

@Composable
private fun AirplaneGlyph(color: Color) {
    Icon(
        imageVector = Icons.Filled.AirplanemodeActive,
        contentDescription = "Airplane mode",
        tint = color,
        modifier = Modifier.size(13.dp)
    )
}

/**
 * Battery drawn in the requested style. `percentInside` renders the number within
 * the shape, which forces the wider capsule/horizontal renderers.
 */
@Composable
private fun BatteryGlyph(
    level: Int,
    charging: Boolean,
    color: Color,
    style: String,
    percentInside: Boolean
) {
    val fraction by animateFloatAsState(targetValue = level / 100f, label = "battery")
    val lowColor = if (level <= 15) Color(0xFFEF4444) else color

    when (style) {
        "circle" -> Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = size.width * 0.13f
            drawCircle(
                color = color.copy(alpha = 0.28f),
                radius = size.width / 2f - stroke / 2f,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = lowColor,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        "capsule" -> Canvas(modifier = Modifier.size(width = 24.dp, height = 12.dp)) {
            val radius = size.height / 2f
            drawRoundRect(
                color = color.copy(alpha = 0.22f),
                cornerRadius = CornerRadius(radius, radius)
            )
            drawRoundRect(
                color = lowColor,
                size = Size((size.width * fraction).coerceAtLeast(radius), size.height),
                cornerRadius = CornerRadius(radius, radius)
            )
        }
        "square" -> Canvas(modifier = Modifier.size(width = 20.dp, height = 11.dp)) {
            drawRect(color = color.copy(alpha = 0.25f))
            drawRect(
                color = lowColor,
                size = Size(size.width * fraction, size.height)
            )
            drawRect(
                color = color,
                topLeft = Offset(size.width + size.width * 0.06f, size.height * 0.3f),
                size = Size(size.width * 0.08f, size.height * 0.4f)
            )
        }
        else -> Canvas(modifier = Modifier.size(width = 22.dp, height = 11.dp)) {
            val stroke = size.height * 0.14f
            drawRoundRect(
                color = color.copy(alpha = 0.55f),
                cornerRadius = CornerRadius(stroke, stroke),
                style = Stroke(width = stroke)
            )
            val inset = stroke * 1.8f
            drawRoundRect(
                color = lowColor,
                topLeft = Offset(inset, inset),
                size = Size(
                    ((size.width - inset * 2) * fraction).coerceAtLeast(1f),
                    size.height - inset * 2
                ),
                cornerRadius = CornerRadius(stroke / 1.5f, stroke / 1.5f)
            )
            drawRoundRect(
                color = color.copy(alpha = 0.55f),
                topLeft = Offset(size.width + size.width * 0.02f, size.height * 0.28f),
                size = Size(size.width * 0.05f, size.height * 0.44f),
                cornerRadius = CornerRadius(stroke, stroke)
            )
            if (charging) {
                drawRect(color = Color.White.copy(alpha = 0.9f),
                    topLeft = Offset(size.width * 0.35f, size.height * 0.1f),
                    size = Size(size.width * 0.3f, size.height * 0.8f))
            }
        }
    }
}
