package com.ademesma.powershade.ui.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Toggle squash: instead of sliding rigidly, the switch knob stretches in the
 * direction of travel and squashes back into shape as it lands (perpendicular
 * axis compensates so the knob keeps its area), settling with spring physics.
 */
@Composable
fun SquashSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color,
    trackColor: Color,
    thumbColor: Color
) {
    val fraction = remember { Animatable(if (checked) 1f else 0f) }
    var stretch by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        coroutineScope {
            val anim = launch {
                fraction.animateTo(
                    target,
                    spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)
                )
            }
            var previous = fraction.value
            while (anim.isActive) {
                androidx.compose.runtime.withFrameNanos { }
                val current = fraction.value
                val delta = current - previous
                previous = current
                // Per-frame velocity drives the squash; capped so a violent
                // spring never inverts the knob.
                stretch = (delta * 14f).coerceIn(-0.40f, 0.40f)
            }
            stretch = 0f
        }
    }

    val trackColorAnimated by animateColorAsState(
        targetValue = if (checked) activeColor else trackColor,
        label = "squashTrack"
    )

    val trackWidth = 40.dp
    val trackHeight = 22.dp
    val thumbSize = 17.dp
    val thumbTravel = with(LocalDensity.current) { (trackWidth - thumbSize - 3.dp).toPx() }
    val thumbStart = with(LocalDensity.current) { 1.5.dp.toPx() }

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(RoundedCornerShape(50))
            .background(trackColorAnimated.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(thumbSize)
                .graphicsLayer {
                    translationX = thumbStart + fraction.value * thumbTravel
                    scaleX = 1f + stretch * 0.85f
                    scaleY = 1f - abs(stretch) * 0.55f
                    transformOrigin = TransformOrigin.Center
                }
                .clip(CircleShape)
                .background(if (enabled) thumbColor else thumbColor.copy(alpha = 0.6f))
        )
    }
}
