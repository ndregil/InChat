package com.ndregil.inchat.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.i18n.EnglishStrings
import com.ndregil.inchat.ui.i18n.IndonesianStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class BubbleThemePaletteTest {

    @Test
    fun violetTheme_hasUpdatedLabelWithoutDregilPrefix() {
        val defaultOption = BUBBLE_THEMES.first { it.id == "dregil-theme" }
        assertEquals("Violet", defaultOption.name)
        assertEquals("Violet", IndonesianStrings.themeDregilViolet)
        assertEquals("Violet", EnglishStrings.themeDregilViolet)
    }

    @Test
    fun getBubblePalette_customHexColor_producesDistinctContrastSafePalettes() {
        val defaultDark = getBubblePalette("dregil-theme", isDark = true)
        val defaultLight = getBubblePalette("dregil-theme", isDark = false)

        val customDark = getBubblePalette("#10B981", isDark = true)
        val customLight = getBubblePalette("#10B981", isDark = false)

        assertNotEquals(defaultDark, customDark)
        assertNotEquals(defaultLight, customLight)

        assertTrue(contrastRatio(customDark.mineBg, customDark.mineText) >= 4.5f)
        assertTrue(contrastRatio(customLight.mineBg, customLight.mineText) >= 4.5f)

        val brightYellowDark = getBubblePalette("#FACC15", isDark = true)
        assertEquals(Color(0xFF0F172A), brightYellowDark.mineText)
    }

    private fun contrastRatio(a: Color, b: Color): Float {
        val l1 = maxOf(a.luminance(), b.luminance())
        val l2 = minOf(a.luminance(), b.luminance())
        return (l1 + 0.05f) / (l2 + 0.05f)
    }

    @Test
    fun getBubblePalette_invalidHex_fallsBackToDefaultViolet() {
        val defaultLight = getBubblePalette("dregil-theme", isDark = false)
        val invalidLight = getBubblePalette("#NOTHEX", isDark = false)
        assertEquals(defaultLight, invalidLight)
    }

    @Test
    fun colorPickerHelpers_parseAndFormatHex6Correctly() {
        val parsed = parseHexColorOrNull(" #2563eb ")
        assertEquals(Color(0xFF2563EB), parsed)
        assertEquals("#2563EB", colorToHex6(parsed!!))
        assertEquals(null, parseHexColorOrNull("2563EB"))
        assertEquals(null, parseHexColorOrNull("#XYZ"))
    }
}
