package com.ademesma.powershade.theming

import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.palette.graphics.Palette
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.theming.model.PowerTheme.BackgroundType
import com.ademesma.powershade.theming.model.PowerTheme.LayoutDensity
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Resolves the live [PowerTheme] from the saved preset + user overrides and
 * publishes it as a [StateFlow] so the overlay window and every Compose screen
 * repaint together the moment anything changes.
 *
 * Resolution order
 *  1. Saved custom theme (if `activePresetId == "custom"`).
 *  2. Otherwise the selected preset.
 *  3. The theme is then coerced into light or dark according to `themeMode`
 *     (producing a derived twin when the pivot differs from the preset's own).
 *  4. Dynamic (system/wallpaper) colours, accent override, opacity, blur and
 *     radius preferences are layered on top — these are *user* choices and must
 *     win over the preset.
 */
class ThemeManager(private val context: Context) {

    private val prefs = Prefs.get()
    private val gson: Gson = GsonBuilder().serializeNulls().create()

    // Declared before `_current` because the initial theme resolution reads it.
    private val _wallpaperAccent = MutableStateFlow<Long?>(null)
    val wallpaperAccent: StateFlow<Long?> = _wallpaperAccent.asStateFlow()

    private val _current = MutableStateFlow(loadTheme())
    val current: StateFlow<PowerTheme> = _current.asStateFlow()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in RELEVANT_KEYS || key.startsWith("accent") || key.startsWith("panel")) {
            refresh()
        }
    }

    init {
        prefs.registerListener(prefListener)
    }

    fun dispose() {
        prefs.unregisterListener(prefListener)
    }

    fun refresh() {
        _current.value = loadTheme()
    }

    // ------------------------------------------------------------- presets
    fun selectPreset(id: String) {
        prefs.activePresetId = id
        prefs.customThemeJson = null
        refresh()
    }

    fun saveCustomTheme(theme: PowerTheme): PowerTheme {
        val custom = theme.copy(id = "custom", author = "You")
        prefs.customThemeJson = gson.toJson(custom)
        prefs.activePresetId = "custom"
        refresh()
        return custom
    }

    fun customTheme(): PowerTheme? = prefs.customThemeJson?.let {
        runCatching { gson.fromJson(it, PowerTheme::class.java) }.getOrNull()
    }

    fun updateActiveTheme(transform: (PowerTheme) -> PowerTheme) {
        saveCustomTheme(transform(_current.value))
    }

    /** Starts a custom theme from the currently active one. */
    fun forkCurrentTheme(): PowerTheme = saveCustomTheme(_current.value.copy(name = "${_current.value.name} copy"))

    fun resetToDefault() {
        prefs.resetAll()
        refresh()
    }

    // ------------------------------------------------------------ resolution
    private fun loadTheme(): PowerTheme {
        val base = when {
            prefs.activePresetId == "custom" -> customTheme() ?: PresetThemes.MATERIAL_YOU
            else -> PresetThemes.byId(prefs.activePresetId)
        }
        val pivoted = applyThemeMode(base)
        val dynamic = if (prefs.useDynamicColor) dynamicFromSystem(pivoted) else pivoted
        return applyUserOverrides(dynamic)
    }

    private fun applyThemeMode(theme: PowerTheme): PowerTheme {
        val targetDark = when (prefs.themeMode) {
            "dark" -> true
            "light" -> false
            "amoled" -> true
            else -> theme.isDark
        }
        val pivoted = if (targetDark == theme.isDark) theme else deriveTwin(theme, targetDark)
        return if (prefs.themeMode == "amoled") {
            pivoted.copy(
                id = pivoted.id,
                isDark = true,
                backgroundType = BackgroundType.SOLID,
                panelColor = 0xFF000000,
                notificationCardColor = 0xFF0B0B0B,
                gradientStart = 0xFF000000,
                gradientEnd = 0xFF000000,
                panelOpacity = 100
            )
        } else {
            pivoted
        }
    }

    private fun applyUserOverrides(theme: PowerTheme): PowerTheme {
        var result = theme
        if (prefs.accentColorOverride != 0L) {
            val accent = prefs.accentColorOverride
            result = result.copy(
                accentColor = accent,
                sliderThumbColor = accent,
                sliderActiveTrackColor = accent,
                tileActiveColor = blendTileActive(accent, result.isDark),
                onAccentColor = contrastFor(accent)
            )
        }
        _wallpaperAccent.value?.let { wall ->
            if (prefs.wallpaperThemeSync) {
                result = result.copy(
                    accentColor = wall,
                    sliderThumbColor = wall,
                    sliderActiveTrackColor = wall,
                    tileActiveColor = blendTileActive(wall, result.isDark)
                )
            }
        }
        return result.copy(
            panelOpacity = if (result.backgroundType == BackgroundType.SOLID) 100 else prefs.panelOpacity,
            dimAmount = prefs.dimBehindPanel,
            blurRadius = prefs.blurRadius,
            panelCornerRadiusDp = prefs.panelCornerRadiusDp,
            tileCornerRadiusDp = prefs.tileCornerRadiusDp,
            notificationCornerRadiusDp = prefs.notificationCornerRadiusDp,
            density = PowerTheme.fromDensity(prefs.panelLayoutDensity)
        )
    }

    /**
     * Builds a light/dark sibling of [theme] by flipping surface luminance while
     * keeping the accent hue intact, so every preset can be used in both modes.
     */
    fun deriveTwin(theme: PowerTheme, dark: Boolean): PowerTheme {
        fun surface(alpha: Int = 255): Long {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(theme.accentColor.toInt(), hsv)
            hsv[1] = (hsv[1] * 0.18f).coerceAtMost(0.25f)
            hsv[2] = if (dark) 0.075f else 0.975f
            val color = android.graphics.Color.HSVToColor(hsv)
            return withAlpha(android.graphics.Color.rgb(
                android.graphics.Color.red(color),
                android.graphics.Color.green(color),
                android.graphics.Color.blue(color)
            ), alpha)
        }

        val panel = surface()
        val card = if (dark) lighten(panel, 0.04f) else lighten(panel, 0.0f)
        val title = if (dark) 0xFFF4F2F8 else 0xFF14121A
        val body = if (dark) 0xFFA9A5B6 else 0xFF4E4A57
        val subtle = if (dark) 0xFF7A7687 else 0xFF807B8A
        val icon = if (dark) 0xFFF4F2F8 else 0xFF14121A

        return theme.copy(
            isDark = dark,
            panelColor = panel,
            gradientStart = panel,
            gradientEnd = surface(),
            headerColor = withAlpha(theme.accentColor.toInt(), 0x1F),
            headerTextColor = icon,
            tileActiveColor = blendTileActive(theme.accentColor, dark),
            tileInactiveColor = if (dark) 0xFF1D1A24 else 0xFFEDEAF2,
            tileTextColor = icon,
            notificationCardColor = card,
            notificationTitleColor = title,
            notificationBodyColor = body,
            notificationTimeColor = subtle,
            statusBarIconColor = icon,
            clockColor = icon,
            sliderTrackColor = if (dark) 0xFF2A2633 else 0xFFDDD7E6,
            borderColor = if (dark) 0x1AFFFFFF else 0x1F000000,
            dividerColor = if (dark) 0x14FFFFFF else 0x14000000
        )
    }

    /** Material You style palette straight from the platform's system colours (API 31+). */
    private fun dynamicFromSystem(theme: PowerTheme): PowerTheme {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return theme
        val accent = resolveSystemColor("system_accent1_500", theme.accentColor.toInt())
        val neutral = resolveSystemColor(
            if (theme.isDark) "system_neutral1_900" else "system_neutral1_50",
            theme.panelColor.toInt()
        )
        return theme.copy(
            accentColor = accent.toLong() and 0xFFFFFFFFL,
            tileActiveColor = blendTileActive(accent, theme.isDark),
            sliderThumbColor = accent.toLong() and 0xFFFFFFFFL,
            sliderActiveTrackColor = accent.toLong() and 0xFFFFFFFFL,
            panelColor = if (theme.backgroundType == BackgroundType.SOLID) {
                neutral.toLong() and 0xFFFFFFFFL
            } else {
                theme.panelColor
            },
            onAccentColor = contrastFor(accent.toLong() and 0xFFFFFFFFL)
        )
    }

    private fun resolveSystemColor(name: String, fallback: Int): Int = runCatching {
        val id = context.resources.getIdentifier(name, "color", "android")
        if (id == 0) fallback else context.getColor(id)
    }.getOrDefault(fallback)

    /**
     * Extracts a pleasing accent from the current wallpaper. Runs on IO because
     * decoding a full-screen wallpaper is expensive.
     */
    suspend fun refreshWallpaperAccent(): Long? = withContext(Dispatchers.IO) {
        val accent = runCatching {
            val manager = WallpaperManager.getInstance(context)
            val drawable = manager.drawable ?: return@runCatching null
            val size = 256
            val bitmap = android.graphics.Bitmap.createScaledBitmap(
                drawable.toBitmapCompat(),
                size,
                size,
                true
            )
            val palette = Palette.from(bitmap).clearFilters().generate()
            val swatch = palette.vibrantSwatch ?: palette.dominantSwatch ?: palette.mutedSwatch
            swatch?.rgb?.toLong()?.and(0xFFFFFFFFL)
        }.getOrNull()
        _wallpaperAccent.value = accent
        if (prefs.useDynamicColor) refresh()
        accent
    }

    fun clearWallpaperAccent() {
        _wallpaperAccent.value = null
    }

    // ---------------------------------------------------------------- export
    fun allThemes(): List<PowerTheme> = buildList {
        addAll(PresetThemes.all)
        customTheme()?.let { add(it.copy(name = if (it.name.isBlank()) "My theme" else it.name)) }
    }

    fun exportJson(theme: PowerTheme): String = gson.toJson(theme)

    fun importJson(json: String): PowerTheme? = runCatching {
        gson.fromJson(json, PowerTheme::class.java)
    }.getOrNull()

    companion object {
        private val RELEVANT_KEYS = setOf(
            "themeMode", "activePresetId", "customThemeJson", "useDynamicColor",
            "accentColorOverride", "wallpaperThemeSync", "panelOpacity", "blurRadius",
            "dimBehindPanel", "panelCornerRadiusDp", "tileCornerRadiusDp",
            "notificationCornerRadiusDp", "panelLayoutDensity"
        )

        fun densityOf(theme: PowerTheme): LayoutDensity = theme.density

        fun withAlpha(color: Int, alpha: Int): Long {
            val a = (color ushr 24) and 0xFF
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF
            val outAlpha = if (a == 0xFF) alpha else a
            return ((outAlpha.toLong() shl 24) or
                (r.toLong() shl 16) or
                (g.toLong() shl 8) or
                b.toLong()) and 0xFFFFFFFFL
        }

        /** Tile fill for an accent: saturated in dark mode, tinted in light mode. */
        fun blendTileActive(accent: Long, dark: Boolean): Long {
            val argb = accent.toInt()
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(argb, hsv)
            hsv[1] = if (dark) (hsv[1] * 0.55f) else (hsv[1] * 0.30f)
            hsv[2] = if (dark) (hsv[2] * 0.55f) else 0.88f
            return android.graphics.Color.HSVToColor(hsv).toLong() and 0xFFFFFFFFL
        }

        /** Black or white, whichever reads on [color]. */
        fun contrastFor(color: Long): Long {
            val argb = color.toInt()
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(argb, hsv)
            return if (hsv[2] > 0.55f && hsv[1] < 0.75f) 0xFF101014 else 0xFFF7F7FB
        }

        private fun lighten(argb: Long, amount: Float): Long {
            val color = argb.toInt()
            val a = (color ushr 24) and 0xFF
            fun ch(shift: Int): Int {
                val v = (color shr shift) and 0xFF
                return (v + (255 - v) * amount).toInt().coerceIn(0, 255)
            }
            return ((a.toLong() shl 24) or (ch(16).toLong() shl 16) or
                (ch(8).toLong() shl 8) or ch(0).toLong()) and 0xFFFFFFFFL
        }

        private fun android.graphics.drawable.Drawable.toBitmapCompat(): android.graphics.Bitmap {
            if (this is android.graphics.drawable.BitmapDrawable) {
                bitmap?.let { return it }
            }
            val w = intrinsicWidth.takeIf { it > 0 } ?: 512
            val h = intrinsicHeight.takeIf { it > 0 } ?: 512
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            setBounds(0, 0, canvas.width, canvas.height)
            draw(canvas)
            return bmp
        }

        fun nearestPreset(theme: PowerTheme): PowerTheme? = PresetThemes.all.minByOrNull {
            abs(it.panelColor - theme.panelColor) + abs(it.accentColor - theme.accentColor)
        }
    }
}
