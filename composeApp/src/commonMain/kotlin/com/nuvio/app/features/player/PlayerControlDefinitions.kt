package com.nuvio.app.features.player

internal enum class PlayerControlId {
    REWIND, PLAY_PAUSE, FAST_FORWARD,
    SWITCH_ENGINE, PARTY, LOCK, CLOSE,
    NEXT_EPISODE, SUBTITLES, AUDIO, CHAPTERS, SOURCES, EPISODES, SPEED, RESIZE_MODE,
    EXTERNAL_PLAYER, STREAM_INFO, VIDEO_SETTINGS, SUBMIT_INTRO,
}

/**
 * Single source of truth for which player controls exist and their order. The control bar renders
 * from these lists, so hiding or dropping a control means changing this file (and its test).
 */
internal object PlayerControlDefinitions {
    val center = listOf(PlayerControlId.REWIND, PlayerControlId.PLAY_PAUSE, PlayerControlId.FAST_FORWARD)

    fun toolbar(hasParty: Boolean, hasSwitchEngine: Boolean): List<PlayerControlId> = listOfNotNull(
        PlayerControlId.SWITCH_ENGINE.takeIf { hasSwitchEngine },
        PlayerControlId.PARTY.takeIf { hasParty },
        PlayerControlId.LOCK,
        PlayerControlId.CLOSE,
    )

    fun actions(
        hasNextEpisode: Boolean,
        hasChapters: Boolean,
        hasSources: Boolean,
        hasEpisodes: Boolean,
        hasExternalPlayer: Boolean,
        hasVideoSettings: Boolean,
        hasSubmitIntro: Boolean,
    ): List<PlayerControlId> = listOfNotNull(
        PlayerControlId.NEXT_EPISODE.takeIf { hasNextEpisode },
        PlayerControlId.SUBTITLES,
        PlayerControlId.AUDIO,
        PlayerControlId.CHAPTERS.takeIf { hasChapters },
        PlayerControlId.SOURCES.takeIf { hasSources },
        PlayerControlId.EPISODES.takeIf { hasEpisodes },
        PlayerControlId.SPEED,
        PlayerControlId.RESIZE_MODE,
        PlayerControlId.EXTERNAL_PLAYER.takeIf { hasExternalPlayer },
        PlayerControlId.STREAM_INFO,
        PlayerControlId.VIDEO_SETTINGS.takeIf { hasVideoSettings },
        PlayerControlId.SUBMIT_INTRO.takeIf { hasSubmitIntro },
    )
}
