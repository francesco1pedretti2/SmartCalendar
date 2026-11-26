package com.example

import com.example.model.EventCategory
import com.example.ui.theme.AppAppearance
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CrystalColorPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelGlitchThemeTest {

    @Test
    fun testPixelGlitchPresetTokens() {
        val preset = AppThemePreset.PIXEL_GLITCH
        assertEquals("Pixel Glitch", preset.displayName)
        assertEquals("#00FFCC", preset.primaryHex)
        assertEquals("#FF007F", preset.secondaryHex)
        assertEquals("#00E5FF", preset.tertiaryHex)
        assertEquals("#050508", preset.deepHex)

        val parsed = AppThemePreset.fromRaw("PIXEL_GLITCH")
        assertEquals(AppThemePreset.PIXEL_GLITCH, parsed)
    }

    @Test
    fun testPixelGlitchCategoryColorsMatchCssTokens() {
        val appearance = AppAppearance(themePreset = AppThemePreset.PIXEL_GLITCH)
        assertTrue(appearance.isPixelGlitchTheme)

        // Verifiche: Neon Amber #FFAA00
        assertEquals("#FFAA00", appearance.hexFor(EventCategory.EXAM))
        // Compiti: Neon Cyan #00FFCC
        assertEquals("#00FFCC", appearance.hexFor(EventCategory.HOMEWORK))
        // Compleanni: Neon Pink #FF007F
        assertEquals("#FF007F", appearance.hexFor(EventCategory.BIRTHDAY))
        // Eventi Generali: Neon Blue #00E5FF
        assertEquals("#00E5FF", appearance.hexFor(EventCategory.GENERAL))
    }

    @Test
    fun testPixelGlitchSwatchesAvailable() {
        val swatchNames = CrystalColorPalette.swatches.map { it.name }
        assertTrue(swatchNames.contains("Neon Cyan"))
        assertTrue(swatchNames.contains("Neon Pink"))
        assertTrue(swatchNames.contains("Neon Blue"))
        assertTrue(swatchNames.contains("Neon Amber"))
    }
}
