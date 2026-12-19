package com.ademesma.powershade.ui.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

data class GlideTab(
    val label: String,
    /** Icon shown while unselected (typically the outlined variant). */
    val icon: ImageVector,
    /** Icon shown while selected (typically the filled variant). */
    val selectedIcon: ImageVector
)

/**
 * Tab pill glide: when switching tabs the front edge of the active background
 * pill accelerates first while the trailing edge catches up a fraction of a
 * second later — a rubbery stretch that settles with spring physics.
 */
@Composable
fun GlideTabBar(
    tabs: List<GlideTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    pillColor: Color,
    activeColor: Color,
    inactiveColor: Color
) {
    var centers by remember { mutableStateOf(List(tabs.size) { -1f }) }
    var boxHeightPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val pillCenter = remember { Animatable(-1f) }
    val stretch = remember { Animatable(0f) }
    var stretchOriginLeft by remember { androidx.compose.runtime.mutableStateOf(true) }

    val tabWidthPx = if (centers.size > 1 && centers[0] >= 0f && centers[1] >= 0f) {
        abs(centers[1] - centers[0])
    } else {
        0f
    }
    val pillHeightPx = 34f * androidx.compose.ui.platform.LocalDensity.current.density

    LaunchedEffect(selectedIndex, centers) {
        val target = centers.getOrNull(selectedIndex) ?: return@LaunchedEffect
        if (target < 0f || tabWidthPx <= 0f) return@LaunchedEffect
        val previous = pillCenter.value
        if (previous < 0f) {
            pillCenter.snapTo(target)
            return@LaunchedEffect
        }
        val distance = target - previous
        if (abs(distance) < 1f) return@LaunchedEffect
        stretchOriginLeft = distance > 0f
        coroutineScope {
            launch {
                pillCenter.animateTo(
                    target,
                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
                )
            }
            launch {
                // Kick: the front edge leads, then the whole pill springs back.
                stretch.snapTo(((distance / tabWidthPx) * 0.5f).coerceIn(-0.55f, 0.55f))
                stretch.animateTo(
                    0f,
                    spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth().background(containerColor)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .onGloballyPositioned { boxHeightPx = it.size.height.toFloat() }
        ) {
            if (pillCenter.value >= 0f && tabWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .size(
                            width = with(androidx.compose.ui.platform.LocalDensity.current) { tabWidthPx.toDp() },
                            height = 34.dp
                        )
                        .graphicsLayer {
                            translationX = pillCenter.value - tabWidthPx / 2f
                            translationY = (boxHeightPx - pillHeightPx) / 2f
                            scaleX = 1f + abs(stretch.value)
                            scaleY = 1f - abs(stretch.value) * 0.18f
                            transformOrigin =
                                if (stretchOriginLeft) TransformOrigin(0f, 0.5f)
                                else TransformOrigin(1f, 0.5f)
                        }
                        .background(pillColor, RoundedCornerShape(50))
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, tab ->
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(
                        targetValue = if (selected) activeColor else inactiveColor,
                        label = "tabTint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(index) }
                            .onGloballyPositioned { coords ->
                                val center =
                                    coords.positionInParent().x + coords.size.width / 2f
                                if (centers.getOrNull(index) != center) {
                                    centers = centers.toMutableList().also { it[index] = center }
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}
