package com.ademesma.powershade.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class MorphStage { IDLE, WORKING, SUCCESS }

/**
 * Button-to-progress morph: pressing crossfades the label into a loading
 * progress bar that fills while the work runs, then springs into a checkmark
 * before settling back to the label.
 *
 * [onClick] is invoked immediately; the morph holds for at least
 * [minWorkMillis] so quick operations still read as a transition.
 */
@Composable
fun MorphActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    minWorkMillis: Long = 700L,
    container: Color,
    contentColor: Color,
    successColor: Color
) {
    var stage by remember { mutableStateOf(MorphStage.IDLE) }
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val corner by animateFloatAsState(
        targetValue = if (stage == MorphStage.IDLE) 10f else 50f,
        animationSpec = tween(320),
        label = "morphCorner"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner.dp))
            .background(container)
            .height(36.dp)
            .clickable(enabled = stage == MorphStage.IDLE) {
                scope.launch {
                    stage = MorphStage.WORKING
                    progress.snapTo(0f)
                    val work = async { onClick() }
                    progress.animateTo(
                        1f,
                        tween(minWorkMillis.toInt(), easing = LinearEasing)
                    )
                    work.await()
                    stage = MorphStage.SUCCESS
                    delay(950)
                    progress.snapTo(0f)
                    stage = MorphStage.IDLE
                }
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
            label = "morphStage"
        ) { current ->
            when (current) {
                MorphStage.IDLE -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                MorphStage.WORKING -> Box(
                    modifier = Modifier
                        .width(104.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(contentColor.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(104.dp)
                            .graphicsLayer {
                                scaleX = progress.value.coerceIn(0f, 1f)
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                            .background(successColor)
                    )
                }

                MorphStage.SUCCESS -> {
                    val pop = remember { Animatable(0.55f) }
                    LaunchedEffect(Unit) {
                        pop.animateTo(
                            1f,
                            spring(
                                dampingRatio = 0.45f,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Done",
                        tint = successColor,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = pop.value
                                scaleY = pop.value
                            }
                    )
                }
            }
        }
    }
}
