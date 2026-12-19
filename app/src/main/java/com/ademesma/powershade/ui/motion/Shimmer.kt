package com.ademesma.powershade.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * A single shimmering skeleton block: a soft highlight sweeps across it on an
 * infinite loop while data loads.
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    base: Color = Color.White.copy(alpha = 0.10f)
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )
    Box(
        modifier = modifier.drawBehind {
            drawRect(base)
            val w = size.width
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    start = Offset(w * (progress * 2f - 1f), 0f),
                    end = Offset(w * progress * 2f, size.height)
                )
            )
        }
    )
}

/**
 * Skeleton handoff: rather than snapping abruptly from a loading state to live
 * data, the shimmering placeholder dissolves directly into the loaded content.
 */
@Composable
fun SkeletonHandoff(
    showSkeleton: Boolean,
    modifier: Modifier = Modifier,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    AnimatedContent(
        targetState = showSkeleton,
        modifier = modifier,
        transitionSpec = {
            fadeIn(tween(420)) togetherWith fadeOut(tween(180))
        },
        label = "skeletonHandoff"
    ) { loading ->
        if (loading) skeleton() else content()
    }
}
