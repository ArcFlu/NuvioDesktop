package com.nuvio.app.features.details

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/**
 * Whether an episode description is hidden as a spoiler: only episodes still ahead of the viewer.
 * Watched episodes, the one being watched or up next ([isCurrent]) and revealed ones stay readable.
 */
internal fun shouldHideEpisodeDescription(
    description: String?,
    blurUnwatched: Boolean,
    isWatched: Boolean,
    isCurrent: Boolean,
    isRevealed: Boolean,
): Boolean = blurUnwatched && !isWatched && !isCurrent && !isRevealed && !description.isNullOrBlank()

internal fun Modifier.episodeDescriptionSpoiler(hidden: Boolean): Modifier =
    if (hidden) clearAndSetSemantics { }.blur(8.dp) else this
