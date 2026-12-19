package com.ademesma.powershade.ui.motion

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedScroll.NestedScrollConnection
import androidx.compose.ui.input.nestedScroll.NestedScrollSource
import androidx.compose.ui.input.nestedScroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Rubber-band overscroll: pulling past the end of a list stretches the spacing
 * between individual items instead of dragging the whole container as a rigid
 * block, then springs back when released.
 *
 * Wire it up as:
 * ```
 * val rubber = rememberRubberBand()
 * LazyColumn(
 *     modifier = Modifier.nestedScroll(rubber.connection),
 *     verticalArrangement = Arrangement.spacedBy(base + rubber.spacing)
 * )
 * ```
 */
class RubberBandState internal constructor(
    private val maxPx: Float,
    private val density: Density,
    private val scope: kotlinx.coroutines.CoroutineScope
) {
    private var px: Float by mutableFloatStateOf(0f)

    /** Extra spacing to add between items while rubber-banding (always ≥ 0). */
    val spacing: Dp
        get() = with(density) { abs(px).toDp() }

    private var springJob: Job? = null

    private fun cancelSpring() {
        springJob?.cancel()
        springJob = null
    }

    private fun springBack() {
        if (springJob?.isActive == true) return
        val start = px
        springJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.75f,
                    stiffness = Spring.StiffnessMedium
                )
            ) { value, _ -> px = value }
            px = 0f
        }
    }

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(
            available: Offset,
            source: NestedScrollSource,
            consumed: Offset
        ): Offset {
            val leftover = available.y
            if (leftover == 0f) return Offset.Zero
            if (source == NestedScrollSource.UserInput) {
                // Direct manipulation: take full control, resist the pull.
                cancelSpring()
                val next = (px + leftover * 0.55f).coerceIn(-maxPx, maxPx)
                val applied = next - px
                px = next
                return Offset(0f, applied)
            }
            // Fling past the edge: keep the band taut and let the spring recover.
            val before = px
            px = (px + leftover * 0.35f).coerceIn(-maxPx, maxPx)
            springBack()
            return Offset(0f, px - before)
        }

        override suspend fun onPreFling(available: Offset): Offset {
            if (px != 0f || springJob?.isActive == true) {
                springBack()
                // Absorb the fling while the band recovers.
                return available
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberRubberBand(maxDp: Float = 110f): RubberBandState {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    return remember(density, scope) {
        RubberBandState(maxDp * density.density, density, scope)
    }
}
