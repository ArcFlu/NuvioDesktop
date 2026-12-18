package com.nuvio.app.features.player.skip

import kotlinx.coroutines.delay

/** Provider tag of the synthetic "Skip outro" interval used when a file has no outro data. */
internal const val TAIL_OUTRO_PROVIDER = "tail-fallback"

/** Length of the synthetic outro at the end of the file (mid of the 30-40 s range). */
internal const val TAIL_OUTRO_MS = 35_000L

/** Files shorter than this get no synthetic outro. */
private const val TAIL_OUTRO_MIN_DURATION_MS = 3 * 60_000L

val NEXT_EPISODE_COUNTDOWN_OPTIONS = listOf(5, 10, 15)
const val DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS = 10

internal fun normalizeNextEpisodeCountdownSeconds(stored: Int?): Int =
    stored?.takeIf { it in NEXT_EPISODE_COUNTDOWN_OPTIONS } ?: DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS

/**
 * Adds a synthetic outro over the last [TAIL_OUTRO_MS] when the file has no outro/ending segment, so
 * the Skip outro button still appears near the end. Movies and short files are left alone.
 */
internal fun withTailOutroFallback(
    intervals: List<SkipInterval>,
    durationMs: Long,
    isMovie: Boolean,
): List<SkipInterval> {
    if (isMovie || durationMs < TAIL_OUTRO_MIN_DURATION_MS) return intervals
    if (intervals.any { it.type in PlayerNextEpisodeRules.OUTRO_SEGMENT_TYPES }) return intervals
    return intervals + SkipInterval(
        startTime = (durationMs - TAIL_OUTRO_MS) / 1000.0,
        endTime = (durationMs - 1_000L) / 1000.0,
        type = "outro",
        provider = TAIL_OUTRO_PROVIDER,
    )
}

/** The countdown only runs while the master autoplay switch is on and an aired next episode is at its threshold. */
internal fun shouldRunNextEpisodeCountdown(
    autoPlayEnabled: Boolean,
    nextEpisodeAired: Boolean,
    atThreshold: Boolean,
    dismissed: Boolean,
    partyGuest: Boolean,
): Boolean = autoPlayEnabled && nextEpisodeAired && atThreshold && !dismissed && !partyGuest

/**
 * Ticks [totalSeconds] down once per second, holding while [isPaused]. Reports the remaining seconds
 * (total, ..., 1, 0) and returns only once 0 is reported, so callers cannot advance earlier.
 */
internal suspend fun runNextEpisodeCountdown(
    totalSeconds: Int,
    isPaused: () -> Boolean,
    onTick: (Int) -> Unit,
    tick: suspend () -> Unit = { delay(1_000L) },
) {
    var remaining = totalSeconds.coerceAtLeast(0)
    onTick(remaining)
    while (remaining > 0) {
        tick()
        if (isPaused()) continue
        remaining -= 1
        onTick(remaining)
    }
}
