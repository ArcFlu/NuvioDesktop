package com.nuvio.app.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemePalettesTest {
    private val themed = listOf(AppTheme.MUJI, AppTheme.ACNH, AppTheme.DARK_FOREST)

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun hex(c: Color) = "%06X".format((c.red * 255f + 0.5f).toInt() shl 16 or ((c.green * 255f + 0.5f).toInt() shl 8) or (c.blue * 255f + 0.5f).toInt())

    @Test
    fun everyThemeResolvesAPalette() {
        AppTheme.entries.forEach { theme ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue(p.nativeAccentHex.startsWith("#") && p.nativeAccentHex.length == 7, "$theme accent hex")
            assertTrue(p.background != p.backgroundElevated, "$theme surfaces must differ from background")
        }
    }

    @Test
    fun canonicalHexValuesAreUsed() {
        val muji = ThemeColors.getColorPalette(AppTheme.MUJI)
        assertEquals(listOf("F4F0E8", "EAE4D8", "3A3834", "8A857B", "7F0019", "B79F7F"),
            listOf(muji.background, muji.backgroundElevated, muji.textPrimary, muji.textSecondary, muji.secondary, muji.secondaryVariant).map(::hex))
        val acnh = ThemeColors.getColorPalette(AppTheme.ACNH)
        assertEquals(listOf("FBF4DC", "F3E9C6", "5B4636", "6DBE6A", "8CCBEB"),
            listOf(acnh.background, acnh.backgroundElevated, acnh.textPrimary, acnh.secondary, acnh.secondaryVariant).map(::hex))
        val dark = ThemeColors.getColorPalette(AppTheme.DARK_FOREST)
        assertEquals(listOf("23211E", "2E2B27", "EFE8D8", "9DB496", "C9A27E"),
            listOf(dark.background, dark.backgroundElevated, dark.textPrimary, dark.secondary, dark.secondaryVariant).map(::hex))
    }

    @Test
    fun primaryTextHasAtLeast4_5ContrastOnEverySurface() {
        themed.forEach { theme ->
            val p = ThemeColors.getColorPalette(theme)
            listOf(p.background, p.backgroundElevated, p.backgroundCard).forEach {
                assertTrue(contrast(p.textPrimary, it) >= 4.5f, "$theme text on ${hex(it)} = ${contrast(p.textPrimary, it)}")
            }
        }
    }

    @Test
    fun secondaryTextIsReadableOnBackground() {
        // Muji's canonical secondary (8A857B) is 3.2:1, so large/secondary text only needs 3:1 there.
        themed.forEach { theme ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue(contrast(p.textSecondary, p.background) >= 3f, "$theme secondary text = ${contrast(p.textSecondary, p.background)}")
        }
    }

    @Test
    fun textOnAccentHasAtLeast4_5Contrast() {
        themed.forEach { theme ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue(contrast(p.onSecondary, p.secondary) >= 4.5f, "$theme onSecondary = ${contrast(p.onSecondary, p.secondary)}")
            assertTrue(contrast(p.onSecondaryVariant, p.secondaryVariant) >= 4.5f, "$theme onSecondaryVariant")
        }
    }

    @Test
    fun focusRingHasAtLeast3ContrastOnBackground() {
        themed.forEach { theme ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue(contrast(p.focusRing, p.background) >= 3f, "$theme focus = ${contrast(p.focusRing, p.background)}")
        }
    }

    @Test
    fun mujiUsesBrandRedAccentWithCreamOnPrimary() {
        val muji = ThemeColors.getColorPalette(AppTheme.MUJI)
        assertEquals("7F0019", hex(muji.secondary))
        assertEquals("#7F0019", muji.nativeAccentHex)
        assertEquals("F4F0E8", hex(muji.onSecondary))
        assertEquals("7F0019", hex(muji.focusRing))
    }

    @Test
    fun lightThemesAreFlaggedLight() {
        assertTrue(ThemeColors.getColorPalette(AppTheme.MUJI).isLight)
        assertTrue(ThemeColors.getColorPalette(AppTheme.ACNH).isLight)
        assertTrue(!ThemeColors.getColorPalette(AppTheme.DARK_FOREST).isLight)
        assertTrue(!ThemeColors.getColorPalette(AppTheme.WHITE).isLight)
    }
}
