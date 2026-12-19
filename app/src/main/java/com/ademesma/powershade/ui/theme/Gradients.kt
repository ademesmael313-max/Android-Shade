package com.ademesma.powershade.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Thin wrappers around [Brush] gradients so call sites can build gradients
 * without importing `Brush` themselves (which would clash with the `Brush`
 * material icon that several screens use).
 */
object GradientBrush {
    fun linearGradient(colors: List<Color>): Brush = Brush.linearGradient(colors)

    fun verticalGradient(colors: List<Color>): Brush = Brush.verticalGradient(colors)
}
