package com.ademesma.powershade.ui.motion

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity

/**
 * Squishy press state: the element eases inward to [targetScale] while pressed
 * and springs back with a crisp snap when lifted. Wire the same
 * [interactionSource] into the click detector so press and click stay in sync.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    targetScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Magnetic lean: the element eases a few dp toward the pointer as it
 * approaches (mouse hover or touch press) and settles back when it leaves,
 * with the label area shifting slightly further for depth.
 */
@Composable
fun Modifier.magnetic(maxLeanDp: Float = 5f): Modifier {
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    val dx by animateFloatAsState(
        targetX,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "magnetX"
    )
    val dy by animateFloatAsState(
        targetY,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "magnetY"
    )
    val density = LocalDensity.current

    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                val s = size
                if (s.width == 0 || s.height == 0) continue
                val pos = change.position
                val inside = pos.x in 0f..s.width.toFloat() && pos.y in 0f..s.height.toFloat()
                when {
                    change.changedToUp() || !inside -> {
                        targetX = 0f
                        targetY = 0f
                    }
                    else -> {
                        val nx = ((pos.x / s.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((pos.y / s.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetX = nx * maxLeanDp
                        targetY = ny * maxLeanDp
                    }
                }
            }
        }
    }.graphicsLayer {
        translationX = dx * density.density
        translationY = dy * density.density
    }
}

/**
 * Staggered cascade: the element eases in with a tiny delay derived from its
 * [index] so lists enter one-by-one (about [stepMillis] apart) instead of as a
 * single flat block. The index is taken modulo 12 so re-entering items never
 * wait long.
 */
@Composable
fun Modifier.staggered(
    index: Int,
    stepMillis: Int = 26,
    initialOffsetDp: Float = 14f
): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index % 12) * stepMillis.toLong())
        shown = true
    }
    val alpha by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(300),
        label = "staggerAlpha"
    )
    val shift by animateFloatAsState(
        if (shown) 0f else initialOffsetDp,
        tween(340),
        label = "staggerShift"
    )
    return graphicsLayer {
        this.alpha = alpha
        translationY = shift * density
    }
}
