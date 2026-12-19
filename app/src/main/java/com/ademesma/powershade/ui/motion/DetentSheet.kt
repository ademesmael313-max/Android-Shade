package com.ademesma.powershade.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Interactive sheet with detents: dragging the grabber tracks the finger 1:1
 * and the release velocity decides whether to snap to half-height, full-screen,
 * or dismiss. A tap on the scrim dismisses.
 */
@Composable
fun DetentSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    grabberColor: Color,
    scrimColor: Color = Color.Black.copy(alpha = 0.38f),
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var maxHeightPx by remember { mutableFloatStateOf(0f) }
    val height = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }

    val half: Float get() = maxHeightPx * 0.52f
    val full: Float get() = maxHeightPx * 0.94f

    fun animateTo(target: Float) {
        scope.launch {
            height.animateTo(
                target,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    fun dismiss() {
        scope.launch {
            height.animateTo(0f, tween(220))
            onDismiss()
        }
    }

    // Slide up into the half detent once the sheet knows how tall it is.
    LaunchedEffect(maxHeightPx) {
        if (maxHeightPx > 0f && height.value == 0f && !dragging) {
            height.animateTo(
                half,
                spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { maxHeightPx = it.height.toFloat() }
    ) {
        // Scrim: tap to dismiss.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .pointerInput(Unit) { detectTapGestures { dismiss() } }
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(with(density) { height.value.toDp() })
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(containerColor)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Grabber: the 1:1 drag surface.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    dragging = true
                                    var lastY = down.position.y
                                    var lastVelocity = 0f
                                    drag(down.id) { change ->
                                        val dy = change.position.y - lastY
                                        lastY = change.position.y
                                        lastVelocity = change.velocity.y
                                        // Drag down shrinks, drag up grows: 1:1.
                                        height.snapTo((height.value - dy).coerceIn(0f, full))
                                    }
                                    dragging = false

                                    val current = height.value
                                    when {
                                        lastVelocity > 1600f && current <= half + with(density) { 48.dp.toPx() } ->
                                            dismiss()

                                        lastVelocity > 1600f -> animateTo(half)
                                        lastVelocity < -1600f -> animateTo(full)
                                        current < half * 0.6f -> dismiss()
                                        else -> {
                                            val nearest =
                                                if (current < (half + full) / 2f) half else full
                                            animateTo(nearest)
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 38.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(grabberColor.copy(alpha = 0.45f))
                    )
                }

                // Scrollable body so tall detail content stays reachable at
                // either detent without fighting the drag handle.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    content()
                }
            }
        }
    }
}
