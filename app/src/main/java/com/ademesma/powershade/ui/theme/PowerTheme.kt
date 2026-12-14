package com.ademesma.powershade.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.sp
import com.ademesma.powershade.theming.model.PowerTheme

/** Colour tokens specific to the shade surfaces (not part of Material3). */
@Immutable
data class ShadeColors(
    val panelSurface: Color,
    val panelGradientStart: Color,
    val panelGradientEnd: Color,
    val gradientAngle: Float,
    val panelOpacity: Float,
    val headerTint: Color,
    val tileActive: Color,
    val tileInactive: Color,
    val tileIconActive: Color,
    val tileIconInactive: Color,
    val tileLabel: Color,
    val cardSurface: Color,
    val cardTitle: Color,
    val cardBody: Color,
    val cardTime: Color,
    val statusBarSurface: Color,
    val statusBarIcon: Color,
    val clock: Color,
    val sliderTrack: Color,
    val sliderActive: Color,
    val sliderThumb: Color,
    val divider: Color,
    val border: Color,
    val borderWidthDp: Int,
    val onAccent: Color,
    val isDark: Boolean,
    val density: PowerTheme.LayoutDensity,
    val blurRadius: Int,
    val dimAmount: Float,
    val panelCornerRadiusDp: Int,
    val tileCornerRadiusDp: Int,
    val cardCornerRadiusDp: Int
) {
    /** Vertical rhythm used by the notification list and tile grid. */
    val cardSpacingDp: Int
        get() = when (density) {
            PowerTheme.LayoutDensity.COMPACT -> 4
            PowerTheme.LayoutDensity.COMFORTABLE -> 7
            PowerTheme.LayoutDensity.SPACIOUS -> 11
        }

    val cardPaddingDp: Int
        get() = when (density) {
            PowerTheme.LayoutDensity.COMPACT -> 11
            PowerTheme.LayoutDensity.COMFORTABLE -> 14
            PowerTheme.LayoutDensity.SPACIOUS -> 17
        }

    val panelPaddingDp: Int
        get() = when (density) {
            PowerTheme.LayoutDensity.COMPACT -> 12
            PowerTheme.LayoutDensity.COMFORTABLE -> 16
            PowerTheme.LayoutDensity.SPACIOUS -> 20
        }

    val bodyLines: Int
        get() = when (density) {
            PowerTheme.LayoutDensity.COMPACT -> 1
            PowerTheme.LayoutDensity.COMFORTABLE -> 2
            PowerTheme.LayoutDensity.SPACIOUS -> 3
        }
}

val LocalShadeColors = staticCompositionLocalOf {
    ShadeColors(
        panelSurface = Color(0xFFF5F1FA),
        panelGradientStart = Color(0xFF6750A4),
        panelGradientEnd = Color(0xFFE8DEF8),
        gradientAngle = 135f,
        panelOpacity = 0.96f,
        headerTint = Color(0x1A6750A4),
        tileActive = Color(0xFFD0BCFF),
        tileInactive = Color(0xFFE7E0EC),
        tileIconActive = Color(0xFF1D1B20),
        tileIconInactive = Color(0xFF49454F),
        tileLabel = Color(0xFF1D1B20),
        cardSurface = Color(0xFFFEF7FF),
        cardTitle = Color(0xFF1D1B20),
        cardBody = Color(0xFF49454F),
        cardTime = Color(0xFF79747E),
        statusBarSurface = Color.Transparent,
        statusBarIcon = Color(0xFF1D1B20),
        clock = Color(0xFF1D1B20),
        sliderTrack = Color(0xFFD0BCFF),
        sliderActive = Color(0xFF6750A4),
        sliderThumb = Color(0xFF6750A4),
        divider = Color(0x14000000),
        border = Color(0x1F000000),
        borderWidthDp = 0,
        onAccent = Color.White,
        isDark = false,
        density = PowerTheme.LayoutDensity.COMFORTABLE,
        blurRadius = 0,
        dimAmount = 0.45f,
        panelCornerRadiusDp = 28,
        tileCornerRadiusDp = 20,
        cardCornerRadiusDp = 18
    )
}

/** Converts the persisted [PowerTheme] into Compose colour tokens. */
fun PowerTheme.toShadeColors(): ShadeColors {
    fun argb(value: Long): Color = Color(value.toInt())
    val surface = argb(panelColor)
    val dark = isDark
    return ShadeColors(
        panelSurface = surface,
        panelGradientStart = argb(gradientStart),
        panelGradientEnd = argb(gradientEnd),
        gradientAngle = gradientAngle,
        panelOpacity = (panelOpacity / 100f).coerceIn(0f, 1f),
        headerTint = argb(headerColor),
        tileActive = argb(tileActiveColor),
        tileInactive = argb(tileInactiveColor),
        tileIconActive = argb(onAccentColor),
        tileIconInactive = argb(tileTextColor),
        tileLabel = argb(tileTextColor),
        cardSurface = argb(notificationCardColor),
        cardTitle = argb(notificationTitleColor),
        cardBody = argb(notificationBodyColor),
        cardTime = argb(notificationTimeColor),
        statusBarSurface = argb(statusBarColor),
        statusBarIcon = argb(statusBarIconColor),
        clock = argb(clockColor),
        sliderTrack = argb(sliderTrackColor),
        sliderActive = argb(sliderActiveTrackColor),
        sliderThumb = argb(sliderThumbColor),
        divider = argb(dividerColor),
        border = argb(borderColor),
        borderWidthDp = borderWidthDp,
        onAccent = argb(onAccentColor),
        isDark = dark,
        density = density,
        blurRadius = blurRadius,
        dimAmount = (dimAmount / 100f).coerceIn(0f, 1f),
        panelCornerRadiusDp = panelCornerRadiusDp,
        tileCornerRadiusDp = tileCornerRadiusDp,
        cardCornerRadiusDp = notificationCornerRadiusDp
    )
}

private val ShadeTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.3.sp
    )
)

/**
 * Applies the shade palette to Material3 so stock components (buttons, switches,
 * sheets) inherit the theme automatically.
 */
@Composable
fun PowerShadeTheme(
    theme: PowerTheme,
    content: @Composable () -> Unit
) {
    val shade = theme.toShadeColors()
    val fallbackDark = isSystemInDarkTheme()
    val dark = shade.isDark || (fallbackDark && theme.id == "system")

    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(theme.accentColor.toInt()),
            onPrimary = shade.onAccent,
            primaryContainer = shade.tileActive,
            onPrimaryContainer = shade.tileIconActive,
            secondary = Color(theme.sliderThumbColor.toInt()),
            background = shade.panelSurface,
            onBackground = shade.cardTitle,
            surface = shade.cardSurface,
            onSurface = shade.cardTitle,
            surfaceVariant = shade.tileInactive,
            onSurfaceVariant = shade.cardBody,
            outline = shade.border,
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = Color(theme.accentColor.toInt()),
            onPrimary = shade.onAccent,
            primaryContainer = shade.tileActive,
            onPrimaryContainer = shade.tileIconActive,
            secondary = Color(theme.sliderThumbColor.toInt()),
            background = shade.panelSurface,
            onBackground = shade.cardTitle,
            surface = shade.cardSurface,
            onSurface = shade.cardTitle,
            surfaceVariant = shade.tileInactive,
            onSurfaceVariant = shade.cardBody,
            outline = shade.border,
            error = Color(0xFFDC2626)
        )
    }

    CompositionLocalProvider(LocalShadeColors provides shade) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ShadeTypography,
            content = content
        )
    }
}

/** Convenience accessor used throughout the UI. */
val shadeColors: ShadeColors
    @Composable get() = LocalShadeColors.current
