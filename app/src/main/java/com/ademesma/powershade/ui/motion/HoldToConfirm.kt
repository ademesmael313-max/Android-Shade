package com.ademesma.powershade.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/**
 * Hold-to-confirm: [fill] rises from the bottom while the element is held and
 * smoothly drains back if released early, so destructive actions can't fire on
 * a stray tap. [onConfirmed] fires the moment the hold completes.
 *
 * [content] receives the live progress (0f..1f) so it can react (for example
 * switching its label colour once the fill is behind it).
 */
@Composable
fun HoldToConfirm(
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    holdMillis: Int = 800,
    fill: Color,
    background: Color = Color.Transparent,
    shape: Shape = CircleShape,
    content: @Composable (progress: Float) -> Unit
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .pointerInput(onConfirmed) {
                detectTapGestures(
                    onPress = {
                        var confirmed = false
                        val fillJob = scope.launch {
                            progress.animateTo(1f, tween(holdMillis, easing = LinearEasing))
                            confirmed = true
                            onConfirmed()
                        }
                        awaitRelease()
                        fillJob.cancel()
                        // Drain smoothly back when released early; snap away
                        // quickly right after a confirmed hold.
                        progress.animateTo(0f, tween(if (confirmed) 220 else 300))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Fill rises from the bottom edge as the hold progresses.
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = size.height * (1f - progress.value)
                }
                .background(fill)
        )
        content(progress.value)
    }
}
