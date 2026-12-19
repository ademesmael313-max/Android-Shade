package com.ademesma.powershade.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.ademesma.powershade.theming.model.PowerTheme

/**
 * Bookkeeping for a shared-element morph between two screens: the source
 * element's bounds are [capture]d on tap, the destination reports its bounds
 * via [target], and an overlay animates from one to the other while both real
 * elements stay hidden.
 */
class SharedMorphState {
    var from by mutableStateOf<Rect?>(null)
        private set
    var to by mutableStateOf<Rect?>(null)
        private set
    var theme by mutableStateOf<PowerTheme?>(null)
        private set

    /** True while an element is waiting to be (or being) morphed. */
    val pending: Boolean get() = from != null

    fun capture(rect: Rect, theme: PowerTheme) {
        from = rect
        to = null
        this.theme = theme
    }

    fun target(rect: Rect) {
        if (from != null && to == null) to = rect
    }

    fun clear() {
        from = null
        to = null
        theme = null
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Renders the flying element: scales/translates from the captured source rect
 * into the destination rect, then hands off (the destination screen reveals
 * itself in exactly the place the element landed).
 */
@Composable
fun SharedMorphOverlay(
    state: SharedMorphState,
    modifier: Modifier = Modifier
) {
    val from = state.from ?: return
    val to = state.to ?: return
    val theme = state.theme ?: return

    val t = remember { Animatable(0f) }
    LaunchedEffect(to) {
        t.snapTo(0f)
        t.animateTo(1f, tween(430, easing = FastOutSlowInEasing))
        state.clear()
    }

    val rect = Rect(
        left = lerp(from.left, to.left, t.value),
        top = lerp(from.top, to.top, t.value),
        right = lerp(from.right, to.right, t.value),
        bottom = lerp(from.bottom, to.bottom, t.value)
    )
    val radius = lerp(14f, 20f, t.value)
    val panel = Color(theme.panelColor.toInt())
    val accent = Color(theme.accentColor.toInt())
    val end = Color(theme.gradientEnd.toInt())

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(panel, end.copy(alpha = 0.85f))))
            .border(1.5.dp, accent.copy(alpha = 0.9f), RoundedCornerShape(20.dp))
            .graphicsLayer {
                translationX = rect.left
                translationY = rect.top
                scaleX = rect.width / size.width
                scaleY = rect.height / size.height
                transformOrigin = TransformOrigin(0f, 0f)
            }
    )
}

/** Capture helper: records the bounds of the element it decorates. */
fun Modifier.captureBounds(onCaptured: (Rect) -> Unit): Modifier =
    onGloballyPositioned { coordinates -> onCaptured(coordinates.boundsInRoot()) }
