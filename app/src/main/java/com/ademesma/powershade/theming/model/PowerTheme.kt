package com.ademesma.powershade.theming.model

import java.io.Serializable

/**
 * The complete visual description of the shade.
 *
 * Colours are stored as packed ARGB [Long]s rather than Compose `Color` so the
 * model is trivially Gson-serialisable (used for custom themes and theme
 * import/export) and can be persisted into SharedPreferences directly.
 *
 * Every field has a default so that themes saved by older versions of the app
 * deserialise safely when new fields are added.
 */
data class PowerTheme(
    val id: String = "material_you",
    val name: String = "Material You",
    val author: String = "Power Shade",
    val isDark: Boolean = false,
    val premium: Boolean = false,

    // ---- panel surface ------------------------------------------------
    val backgroundType: BackgroundType = BackgroundType.BLUR,
    val panelColor: Long = 0xFFF5F1FA,
    val gradientStart: Long = 0xFF6750A4,
    val gradientEnd: Long = 0xFFE8DEF8,
    val gradientAngle: Float = 135f,
    val panelOpacity: Int = 96,
    val dimAmount: Int = 45,
    val panelCornerRadiusDp: Int = 28,

    // ---- header -------------------------------------------------------
    val headerColor: Long = 0x226750A4,
    val headerTextColor: Long = 0xFF1D1B20,
    val showWeather: Boolean = true,

    // ---- accents & tiles ----------------------------------------------
    val accentColor: Long = 0xFF6750A4,
    val onAccentColor: Long = 0xFFFFFFFF,
    val tileActiveColor: Long = 0xFFD0BCFF,
    val tileInactiveColor: Long = 0xFFE7E0EC,
    val tileTextColor: Long = 0xFF1D1B20,
    val tileCornerRadiusDp: Int = 20,

    // ---- notification cards -------------------------------------------
    val notificationCardColor: Long = 0xFFFEF7FF,
    val notificationTitleColor: Long = 0xFF1D1B20,
    val notificationBodyColor: Long = 0xFF49454F,
    val notificationTimeColor: Long = 0xFF79747E,
    val notificationCornerRadiusDp: Int = 18,

    // ---- status bar ---------------------------------------------------
    val statusBarColor: Long = 0x00000000,
    val statusBarIconColor: Long = 0xFF1D1B20,
    val clockColor: Long = 0xFF1D1B20,

    // ---- sliders ------------------------------------------------------
    val sliderTrackColor: Long = 0xFFD0BCFF,
    val sliderThumbColor: Long = 0xFF6750A4,
    val sliderActiveTrackColor: Long = 0xFF6750A4,

    // ---- misc chrome --------------------------------------------------
    val rippleColor: Long = 0x226750A4,
    val borderColor: Long = 0x1F000000,
    val borderWidthDp: Int = 0,
    val dividerColor: Long = 0x14000000,

    // ---- layout -------------------------------------------------------
    val density: LayoutDensity = LayoutDensity.COMFORTABLE,
    val blurRadius: Int = 24
) : Serializable {

    enum class BackgroundType { SOLID, GRADIENT, BLUR, IMAGE }

    enum class LayoutDensity { COMPACT, COMFORTABLE, SPACIOUS }

    /** Stable identity for list keys / diffing. */
    val key: String get() = id

    fun withPanelColor(color: Long): PowerTheme = copy(panelColor = color)

    companion object {
        fun fromBackgroundType(value: String): BackgroundType =
            runCatching { BackgroundType.valueOf(value.uppercase()) }
                .getOrDefault(BackgroundType.BLUR)

        fun fromDensity(value: String): LayoutDensity =
            runCatching { LayoutDensity.valueOf(value.uppercase()) }
                .getOrDefault(LayoutDensity.COMFORTABLE)
    }
}
