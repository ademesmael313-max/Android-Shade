package com.ademesma.powershade.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Rolling number counter: instead of snapping to a new digit, each digit rolls
 * vertically like a mechanical odometer. Non-digit characters (%, °, :, letters)
 * are rendered statically.
 *
 * Digit slots are sized for Roboto's fixed-width figures (0.62em) so the row
 * never jitters as values change.
 */
@Composable
fun RollingNumber(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight? = null
) {
    val fontScale = LocalDensity.current.fontScale
    val slotWidth = (0.62f * fontSize.value * fontScale).dp

    Row(modifier = modifier) {
        text.forEach { char ->
            if (char.isDigit()) {
                Box(
                    modifier = Modifier.width(slotWidth),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = char,
                        transitionSpec = {
                            (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith
                                (slideOutVertically(tween(190)) { -it / 2 } + fadeOut(tween(150)))
                        },
                        label = "rollDigit"
                    ) { digit ->
                        androidx.compose.material3.Text(
                            text = digit.toString(),
                            color = color,
                            fontSize = fontSize,
                            fontWeight = fontWeight
                        )
                    }
                }
            } else {
                androidx.compose.material3.Text(
                    text = char.toString(),
                    color = color,
                    fontSize = fontSize,
                    fontWeight = fontWeight
                )
            }
        }
    }
}
