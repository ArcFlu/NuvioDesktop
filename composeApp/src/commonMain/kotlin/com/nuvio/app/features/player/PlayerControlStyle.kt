package com.nuvio.app.features.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp

/** Playback bar look: light and translucent so the video shows through. Keep in sync with the TV app. */
internal object PlayerControlStyle {
    /** Bottom scrim: max alpha at the bottom edge, fading to 0 over [BottomScrimHeight]. */
    const val BottomScrimMaxAlpha = 0.35f
    val BottomScrimHeight = 180.dp

    /** Top scrim: just enough behind the toolbar/title. */
    const val TopScrimMaxAlpha = 0.20f
    val TopScrimHeight = 100.dp

    /** Seek track (unplayed portion), white at this alpha. */
    const val SeekTrackAlpha = 0.28f

    /** Soft shadow that keeps text readable without a panel. */
    val TextShadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1.5f), blurRadius = 6f)
}
