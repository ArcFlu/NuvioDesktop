package com.nuvio.app.features.details

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EpisodeDescriptionSpoilerTest {
    private fun hidden(
        description: String? = "Plot",
        blur: Boolean = true,
        watched: Boolean = false,
        current: Boolean = false,
        revealed: Boolean = false,
    ) = shouldHideEpisodeDescription(description, blur, watched, current, revealed)

    @Test
    fun futureEpisodeIsHidden() = assertTrue(hidden())

    @Test
    fun watchedCurrentAndRevealedEpisodesAreReadable() {
        assertFalse(hidden(watched = true))
        assertFalse(hidden(current = true))
        assertFalse(hidden(revealed = true))
    }

    @Test
    fun nothingIsHiddenWhenTheSettingIsOffOrThereIsNoDescription() {
        assertFalse(hidden(blur = false))
        assertFalse(hidden(description = " "))
        assertFalse(hidden(description = null))
    }
}
