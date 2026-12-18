package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals

/** Hiding or dropping a player control changes these lists and fails here. */
class PlayerControlDefinitionsTest {
    @Test
    fun centerControlsAreRewindPlayPauseFastForward() {
        assertEquals(
            listOf(PlayerControlId.REWIND, PlayerControlId.PLAY_PAUSE, PlayerControlId.FAST_FORWARD),
            PlayerControlDefinitions.center,
        )
    }

    @Test
    fun toolbarHasLockAndCloseAlwaysPlusOptionalPartyAndEngine() {
        assertEquals(
            listOf(PlayerControlId.LOCK, PlayerControlId.CLOSE),
            PlayerControlDefinitions.toolbar(hasParty = false, hasSwitchEngine = false),
        )
        assertEquals(
            listOf(PlayerControlId.SWITCH_ENGINE, PlayerControlId.PARTY, PlayerControlId.LOCK, PlayerControlId.CLOSE),
            PlayerControlDefinitions.toolbar(hasParty = true, hasSwitchEngine = true),
        )
    }

    @Test
    fun actionBarHasTheFullExpectedSetInOrder() {
        assertEquals(
            listOf(
                PlayerControlId.NEXT_EPISODE, PlayerControlId.SUBTITLES, PlayerControlId.AUDIO, PlayerControlId.CHAPTERS,
                PlayerControlId.SOURCES, PlayerControlId.EPISODES, PlayerControlId.SPEED, PlayerControlId.RESIZE_MODE,
                PlayerControlId.EXTERNAL_PLAYER, PlayerControlId.STREAM_INFO, PlayerControlId.VIDEO_SETTINGS,
                PlayerControlId.SUBMIT_INTRO,
            ),
            PlayerControlDefinitions.actions(true, true, true, true, true, true, true),
        )
    }

    @Test
    fun actionBarKeepsCoreControlsEvenWhenOptionalOnesAreAbsent() {
        assertEquals(
            listOf(
                PlayerControlId.SUBTITLES, PlayerControlId.AUDIO, PlayerControlId.SPEED,
                PlayerControlId.RESIZE_MODE, PlayerControlId.STREAM_INFO,
            ),
            PlayerControlDefinitions.actions(false, false, false, false, false, false, false),
        )
    }

    @Test
    fun everyControlIdIsRenderedBySomeBar() {
        val rendered = PlayerControlDefinitions.center +
            PlayerControlDefinitions.toolbar(true, true) +
            PlayerControlDefinitions.actions(true, true, true, true, true, true, true)
        assertEquals(PlayerControlId.entries.toSet(), rendered.toSet())
    }
}
