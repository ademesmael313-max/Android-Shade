package com.ademesma.powershade.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.ui.motion.RollingNumber
import com.ademesma.powershade.ui.motion.SquashSwitch
import com.ademesma.powershade.ui.motion.pressScale
import com.ademesma.powershade.ui.theme.shadeColors
import kotlin.math.roundToInt

/** A titled card grouping related settings. */
@Composable
fun SectionCard(
    title: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = shadeColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.cardSurface.copy(alpha = 0.92f))
            .border(1.dp, colors.border.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(vertical = 10.dp)
    ) {
        if (title != null) {
            Text(
                text = title,
                color = colors.cardTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = colors.cardTime,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
        }
        content()
    }
}

/** Switch row. */
@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val colors = shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (enabled) it.clickable { onCheckedChange(!checked) } else it }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = if (enabled) colors.cardTitle else colors.cardTitle.copy(alpha = 0.5f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            if (subtitle != null) {
                Text(subtitle, color = colors.cardBody, fontSize = 11.sp, lineHeight = 14.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        SquashSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            activeColor = colors.sliderActive,
            trackColor = colors.tileInactive,
            thumbColor = colors.onAccent
        )
    }
}

/** Slider row with a live value readout. */
@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    steps: Int = 0,
    valueLabel: (Float) -> String = { it.roundToInt().toString() },
    enabled: Boolean = true
) {
    val colors = shadeColors
    var local by remember(value) { mutableFloatStateOf(value) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                color = colors.cardTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            RollingNumber(
                text = valueLabel(local),
                color = colors.cardBody,
                fontSize = 12.sp
            )
        }
        Slider(
            value = local,
            onValueChange = {
                local = it
                onChange(it)
            },
            valueRange = range,
            steps = steps,
            enabled = enabled
        )
    }
}

/** Segmented choice row (used for clock position, battery style, etc.). */
@Composable
fun ChoiceRow(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    subtitle: String? = null
) {
    val colors = shadeColors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text(title, color = colors.cardTitle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (subtitle != null) {
            Text(subtitle, color = colors.cardTime, fontSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, label) ->
                val active = value == selected
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressScale(interaction)
                        .clip(RoundedCornerShape(50))
                        .background(if (active) colors.sliderActive else colors.tileInactive.copy(alpha = 0.8f))
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current
                        ) { onSelect(value) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.onAccent else colors.tileLabel,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** A tap target that shows a colour swatch and opens the picker. */
@Composable
fun ColorRow(
    title: String,
    color: Long,
    onColorChange: (Long) -> Unit
) {
    val colors = shadeColors
    var showPicker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = colors.cardTitle,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(color.toInt()))
                .border(1.dp, colors.border, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = String.format("#%08X", color),
            color = colors.cardTime,
            fontSize = 10.sp
        )
    }
    if (showPicker) {
        ColorPickerDialog(
            initial = Color(color.toInt()),
            onDismiss = { showPicker = false },
            onPick = {
                onColorChange(it)
                showPicker = false
            }
        )
    }
}

/**
 * A from-scratch HSV colour picker.
 *
 * Compose has no built-in picker and pulling in a third-party library just for
 * this would add a dependency to an app that otherwise needs almost none. The
 * HSV wheel is drawn with a gradient brush; saturation/value are two sliders.
 */
@Composable
fun ColorPickerDialog(
    initial: Color,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    val colors = shadeColors
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var alpha by remember { mutableFloatStateOf(initial.alpha) }

    val current = Color(
        android.graphics.Color.HSVToColor(
            (alpha * 255).roundToInt(),
            floatArrayOf(hue, saturation, value)
        )
    )

    val presets = listOf(
        0xFF6750A4, 0xFF00B4D8, 0xFF4CAF50, 0xFF9C6BFF, 0xFFEF4444,
        0xFFFF6B35, 0xFFFFE600, 0xFF009688, 0xFFE91E63, 0xFF64B5F6,
        0xFFFFFFFF, 0xFF9E9E9E, 0xFF212121, 0xFF000000
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        title = { Text("Pick a colour", color = colors.cardTitle) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(current)
                            .border(1.dp, colors.border, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        String.format("#%08X", current.toArgb()),
                        color = colors.cardBody,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Red, Color.Yellow, Color.Green,
                                    Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                )
                            )
                        )
                )
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text("Saturation", color = colors.cardBody, fontSize = 11.sp)
                Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..1f)
                Text("Brightness", color = colors.cardBody, fontSize = 11.sp)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)
                Text("Opacity", color = colors.cardBody, fontSize = 11.sp)
                Slider(value = alpha, onValueChange = { alpha = it }, valueRange = 0.05f..1f)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.take(7).forEach { preset ->
                        Swatch(Color(preset.toInt())) {
                            val h = FloatArray(3)
                            android.graphics.Color.colorToHSV(preset.toInt(), h)
                            hue = h[0]
                            saturation = h[1]
                            value = h[2]
                            alpha = 1f
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.drop(7).forEach { preset ->
                        Swatch(Color(preset.toInt())) {
                            val h = FloatArray(3)
                            android.graphics.Color.colorToHSV(preset.toInt(), h)
                            hue = h[0]
                            saturation = h[1]
                            value = h[2]
                            alpha = 1f
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(current.toArgb().toLong() and 0xFFFFFFFFL) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun Swatch(color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onClick)
    )
}

/** Small pill used for "NEW"/"PRO" badges. */
@Composable
fun Badge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Checkmark row used by the permission checklist. */
@Composable
fun GrantRow(
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val colors = shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    if (granted) Color(0xFF22C55E) else colors.tileInactive
                ),
            contentAlignment = Alignment.Center
        ) {
            if (granted) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.cardTitle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(description, color = colors.cardBody, fontSize = 11.sp, lineHeight = 14.sp)
        }
        if (!granted) {
            Text("Grant", color = colors.sliderActive, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
