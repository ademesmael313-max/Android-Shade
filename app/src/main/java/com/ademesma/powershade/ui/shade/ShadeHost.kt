package com.ademesma.powershade.ui.shade

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ademesma.powershade.core.util.Haptics
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.theme.PowerShadeTheme
import com.ademesma.powershade.ui.theme.ShadeColors
import com.ademesma.powershade.ui.theme.toShadeColors
import kotlinx.coroutines.launch

/**
 * Root of both overlay surfaces.
 *
 * [Mode.STATUS_BAR] renders the thin always-on strip; [Mode.PANEL] renders the
 * full shade. Keeping both in one composable guarantees they always share the
 * same theme, notification state and system-state collectors.
 */
@Composable
fun ShadeHost(
    mode: ShadeHost.Mode,
    trigger: ShadeExpandTrigger? = null,
    onExpandRequest: () -> Unit = {},
    onCollapseRequest: () -> Unit = {},
    onSettled: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val themeManager = remember { ThemeManager(context) }
    val theme by themeManager.current.collectAsState()
    val prefs = remember { Prefs.get() }

    // The overlay window outlives many recompositions; release the preference
    // listener when the composition is torn down (window removed / service stop).
    DisposableEffect(themeManager) {
        onDispose { themeManager.dispose() }
    }

    PowerShadeTheme(theme = theme) {
        when (mode) {
            Mode.STATUS_BAR -> StatusBarContent(
                theme = theme,
                onExpandRequest = onExpandRequest
            )
            Mode.PANEL -> ShadePanelSurface(
                theme = theme,
                trigger = trigger,
                onExpandRequest = onExpandRequest,
                onCollapseRequest = onCollapseRequest,
                onSettled = onSettled,
                masterEnabled = prefs.masterEnabled
            )
        }
    }
}

object ShadeHost {
    enum class Mode { STATUS_BAR, PANEL }
}

/**
 * The sliding panel. Owns expand progress so the whole surface (scrim, blur,
 * content offset) animates from a single value.
 */
@Composable
private fun ShadePanelSurface(
    theme: PowerTheme,
    trigger: ShadeExpandTrigger?,
    onExpandRequest: () -> Unit,
    onCollapseRequest: () -> Unit,
    onSettled: (Boolean) -> Unit,
    masterEnabled: Boolean
) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    val settle: (Boolean) -> Unit = { expanded ->
        onSettled(expanded)
    }

    suspend fun animateTo(target: Float) {
        progress.animateTo(
            target,
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = if (target > progress.value) Spring.StiffnessMediumLow
                else Spring.StiffnessMedium
            )
        )
        settle(target > 0.5f)
    }

    val expand: () -> Unit = {
        onExpandRequest()
        Haptics.tap(context)
        scope.launch { animateTo(1f) }
    }
    val collapse: () -> Unit = {
        onCollapseRequest()
        scope.launch { animateTo(0f) }
    }

    LaunchedEffect(trigger) {
        trigger?.events?.collect { event ->
            when (event) {
                ShadeExpandTrigger.Event.EXPAND -> scope.launch { animateTo(1f) }
                ShadeExpandTrigger.Event.COLLAPSE -> scope.launch { animateTo(0f) }
                ShadeExpandTrigger.Event.TOGGLE -> scope.launch {
                    animateTo(if (progress.value > 0.5f) 0f else 1f)
                }
            }
        }
    }

    // Escape hatch: if the panel is supposed to be closed, make sure we settle.
    LaunchedEffect(masterEnabled) {
        if (!masterEnabled && progress.value > 0f) animateTo(0f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // ---- scrim -------------------------------------------------------
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor(colors, progress.value))
                // Tap the scrim (or drag it) to close, like the system shade.
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { collapse() })
                }
                .shadeDragGesture(
                    onDragStart = {},
                    onDrag = { delta -> dragOffset = (dragOffset + delta).coerceIn(-400f, 200f) },
                    onDragEnd = { velocity ->
                        val shouldCollapse = dragOffset < -with(density) { 80.dp.toPx() } ||
                            velocity < -700f
                        dragOffset = 0f
                        scope.launch { animateTo(if (shouldCollapse) 0f else 1f) }
                    }
                )
        )

        // ---- panel -------------------------------------------------------
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(screenHeightDp().dp)
                .graphicsLayer {
                    translationY = -(1f - progress.value) * size.height + dragOffset
                }
                .shadeDragGesture(
                    onDragStart = {},
                    onDrag = { delta -> dragOffset = (dragOffset + delta).coerceIn(-400f, 200f) },
                    onDragEnd = { velocity ->
                        val shouldCollapse = dragOffset < -with(density) { 120.dp.toPx() } ||
                            velocity < -900f
                        dragOffset = 0f
                        scope.launch { animateTo(if (shouldCollapse) 0f else 1f) }
                    }
                )
        ) {
            PanelBackground(colors = colors, modifier = Modifier.fillMaxSize()) {
                // Only compose the heavy content once the panel is at least peeking,
                // and stop composing close to fully collapsed to keep jank away.
                if (progress.value > 0.02f) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                        ShadeContent(
                            theme = theme,
                            onRequestClose = collapse,
                            onExpand = expand
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun screenHeightDp(): Int {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    return (dm.heightPixels / dm.density).toInt()
}

private fun scrimColor(colors: ShadeColors, progress: Float): Color {
    val base = if (colors.isDark) Color.Black else Color(0xFF06050A)
    return base.copy(alpha = (colors.dimAmount * progress).coerceIn(0f, 1f))
}

/**
 * Vertical drag handling for the shade: dragging down expands, dragging up
 * collapses, with the content following the finger through [onDrag].
 */
private fun Modifier.shadeDragGesture(
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit
): Modifier = this.pointerInput(Unit) {
    var accumulated = 0f
    awaitPointerEventScope {
        while (true) {
            val down = awaitFirstDown(requireUnconsumed = false)
            onDragStart()
            accumulated = 0f
            var lastVelocity = 0f
            var lastY = down.position.y
            drag(down.id) { change ->
                val dy = change.position.y - lastY
                lastY = change.position.y
                accumulated += dy
                lastVelocity = change.velocity.y
                onDrag(dy)
                change.consume()
            }
            onDragEnd(lastVelocity)
        }
    }
}
