package com.ademesma.powershade

import com.ademesma.powershade.core.util.Formatters
import com.ademesma.powershade.theming.PresetThemes
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.theming.model.PowerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Pure-JVM tests for the parts of the app that carry real logic without touching
 * the Android framework: theme resolution helpers, formatting, and the preset set.
 */
class ThemeEngineTest {

    @Test
    fun `every preset has a unique id`() {
        val ids = PresetThemes.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `preset gallery ships at least sixteen themes`() {
        assertTrue(PresetThemes.all.size >= 16)
    }

    @Test
    fun `byId falls back to material you for unknown ids`() {
        assertEquals("material_you", PresetThemes.byId("does_not_exist").id)
    }

    @Test
    fun `premium themes are a strict subset of the gallery`() {
        val premium = PresetThemes.all.filter { it.premium }
        assertTrue(premium.isNotEmpty())
        assertTrue(PresetThemes.all.containsAll(premium))
        assertTrue(PresetThemes.free.none { it.premium })
    }

    @Test
    fun `tile active colour stays dark enough to read white icons in dark mode`() {
        PresetThemes.all.filter { it.isDark }.forEach { theme ->
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(theme.tileActiveColor.toInt(), hsv)
            assertTrue(
                "${theme.id} tile active is too bright (${hsv[2]})",
                hsv[2] < 0.95f
            )
        }
    }

    @Test
    fun `contrastFor returns dark text on light accent colours`() {
        val light = ThemeManager.contrastFor(0xFFD0BCFF)
        assertTrue((light shr 16 and 0xFF) < 0x80)
    }

    @Test
    fun `contrastFor returns light text on dark accent colours`() {
        val dark = ThemeManager.contrastFor(0xFF1A1A2E)
        assertTrue((dark shr 16 and 0xFF) > 0x80)
    }

    @Test
    fun `derived twin flips the dark flag and keeps the id`() {
        val base = PresetThemes.MATERIAL_YOU
        val twin = ThemeManager.deriveTwin(base, dark = true)
        assertTrue(twin.isDark)
        assertEquals(base.id, twin.id)
        assertEquals(base.accentColor, twin.accentColor)
    }

    @Test
    fun `deriveTwin light mode produces a bright surface`() {
        val twin = ThemeManager.deriveTwin(PresetThemes.PURE_BLACK, dark = false)
        assertFalse(twin.isDark)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(twin.panelColor.toInt(), hsv)
        assertTrue(hsv[2] > 0.8f)
    }

    @Test
    fun `blendTileActive darkens saturated accents`() {
        val blended = ThemeManager.blendTileActive(0xFFFF0000, dark = true)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(blended.toInt(), hsv)
        assertTrue(hsv[2] < 0.6f)
    }

    @Test
    fun `withAlpha replaces a fully opaque colour`() {
        val result = ThemeManager.withAlpha(0xFFFFFFFF.toInt(), 0x40)
        assertEquals(0x40L, (result shr 24) and 0xFF)
    }

    @Test
    fun `themes serialise through gson without losing fields`() {
        val gson = com.google.gson.Gson()
        PresetThemes.all.forEach { theme ->
            val json = gson.toJson(theme)
            val round = gson.fromJson(json, PowerTheme::class.java)
            assertNotNull("${theme.id} failed to round-trip", round)
            assertEquals(theme, round)
        }
    }

    @Test
    fun `theme transfer format round-trips a custom theme`() {
        val custom = PresetThemes.OCEAN_BLUE.copy(id = "custom_x", name = "Mine")
        val encoded = com.ademesma.powershade.core.util.ThemeTransfer.serialize(custom)
        val decoded = com.ademesma.powershade.core.util.ThemeTransfer.deserialize(encoded)
        assertNotNull(decoded)
        assertEquals(custom.name, decoded?.name)
        assertEquals(custom.panelColor, decoded?.panelColor)
    }

    @Test
    fun `theme transfer rejects foreign files`() {
        val decoded = com.ademesma.powershade.core.util.ThemeTransfer.deserialize("{\"hello\":1}")
        assertEquals(null, decoded)
    }
}

class FormattersTest {

    @Test
    fun `relative time buckets are correct`() {
        val now = 1_700_000_000_000L
        assertEquals("now", Formatters.relative(now - 20_000, now))
        assertEquals("5m", Formatters.relative(now - 5 * 60_000, now))
        assertEquals("3h", Formatters.relative(now - 3 * 3_600_000, now))
        assertEquals("Yesterday", Formatters.relative(now - 26 * 3_600_000, now))
    }

    @Test
    fun `clock honours 12 and 24 hour formats`() {
        Locale.setDefault(Locale.US)
        val ts = 1_700_000_000_000L
        val h24 = Formatters.clock(ts, use24h = true, showSeconds = false)
        val h12 = Formatters.clock(ts, use24h = false, showSeconds = false)
        assertTrue(h24.matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(h12.matches(Regex("\\d{1,2}:\\d{2}")))
    }

    @Test
    fun `byte formatting switches units`() {
        assertEquals("500 B/s", Formatters.bytesPerSecond(500))
        assertEquals("5 KB/s", Formatters.bytesPerSecond(5_000))
        assertTrue(Formatters.bytesPerSecond(5_000_000).contains("MB/s"))
    }

    @Test
    fun `date formatting falls back on a bad pattern`() {
        val formatted = Formatters.date(System.currentTimeMillis(), "not-a-pattern")
        assertTrue(formatted.isNotEmpty())
    }

    @Test
    fun `greeting is non-empty for every hour`() {
        repeat(24) { hour ->
            val calendar = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, hour)
            }
            assertTrue(Formatters.greeting(calendar.timeInMillis).isNotBlank())
        }
    }
}
