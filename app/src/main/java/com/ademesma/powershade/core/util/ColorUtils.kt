package com.ademesma.powershade.core.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

/** Small, dependency-free colour helpers used by both the theme engine and the UI. */
object ColorUtils {

    fun parse(hex: String, fallback: Int = 0xFF6750A4.toInt()): Int = runCatching {
        android.graphics.Color.parseColor(hex)
    }.getOrDefault(fallback)

    fun toHex(argb: Int): String = String.format("#%08X", argb)

    /** Relative luminance, matching [androidx.compose.ui.graphics.luminance]. */
    fun isLight(color: Color): Boolean = color.luminance() > 0.5f

    /** Pick black or white text depending on how bright the background is. */
    fun readableOn(background: Color): Color =
        if (isLight(background)) Color(0xFF101014) else Color(0xFFF4F4F8)

    /** A secondary text colour that still reads on [background]. */
    fun subtleOn(background: Color, alpha: Float = 0.64f): Color =
        readableOn(background).copy(alpha = alpha)

    fun withAlpha(color: Color, alpha: Int): Color =
        color.copy(alpha = (alpha.coerceIn(0, 100) / 100f))

    /** Blend [base] toward [overlay] by [fraction] (0f..1f). */
    fun blend(base: Color, overlay: Color, fraction: Float): Color =
        lerp(base, overlay, fraction.coerceIn(0f, 1f))

    /** Returns a colour that is guaranteed to be distinguishable from [background]. */
    fun ensureContrast(foreground: Color, background: Color, minDistance: Float = 0.25f): Color {
        val diff = kotlin.math.abs(foreground.luminance() - background.luminance())
        if (diff >= minDistance) return foreground
        return if (isLight(background)) Color(0xFF141418) else Color(0xFFF6F6FA)
    }

    /** Hue rotation used by the "wallpaper accent" feature. */
    fun rotateHue(color: Color, degrees: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[0] = (hsv[0] + degrees).mod(360f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    fun fromHsv(hue: Float, saturation: Float, value: Float, alpha: Float = 1f): Color =
        Color(android.graphics.Color.HSVToColor(((alpha * 255).toInt().coerceIn(0, 255)), floatArrayOf(hue, saturation, value)))

    fun toArgbInt(color: Color): Int = color.toArgb()

    /** Linear gradient stops for a 0..360 degree angle. */
    fun gradientOffsets(angleDegrees: Float): Pair<Float, Float> {
        val rad = Math.toRadians(angleDegrees.toDouble())
        val dx = kotlin.math.cos(rad).toFloat()
        val dy = kotlin.math.sin(rad).toFloat()
        val startX = if (dx >= 0) 0f else 1f
        val startY = if (dy >= 0) 0f else 1f
        return startX to startY
    }
}
