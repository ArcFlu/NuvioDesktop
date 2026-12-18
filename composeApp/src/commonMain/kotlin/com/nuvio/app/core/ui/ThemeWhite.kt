package com.nuvio.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Replacement for a hard-coded `Color.White.copy(alpha)` that sits on a theme background or surface
 * (dividers, borders, subtle fills, secondary text, icons). Dark themes keep exactly the old white;
 * light themes (Muji, ACNH) use the theme's primary text color at the same alpha so it stays visible.
 * Keep plain `Color.White` for text/icons over images, scrims and the player overlay.
 */
@Composable
internal fun themeWhite(alpha: Float = 1f): Color {
    val palette = LocalThemePalette.current
    return (if (palette.isLight) palette.textPrimary else Color.White).copy(alpha = alpha)
}

/** Dark frosted chrome (nav bars, popups): unchanged on dark themes, theme surface on light themes. */
@Composable
internal fun themeChrome(dark: Color): Color {
    val palette = LocalThemePalette.current
    return if (palette.isLight) palette.backgroundElevated else dark
}
