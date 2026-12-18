package com.nuvio.app.features.player

import com.nuvio.app.features.player.skip.DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS
import com.nuvio.app.features.player.skip.NEXT_EPISODE_COUNTDOWN_OPTIONS
import com.nuvio.app.features.player.skip.NextEpisodeThresholdMode
import com.nuvio.app.features.player.skip.PlayerNextEpisodeRules
import com.nuvio.app.features.player.skip.SkipInterval
import com.nuvio.app.features.player.skip.TAIL_OUTRO_PROVIDER
import com.nuvio.app.features.player.skip.normalizeNextEpisodeCountdownSeconds
import com.nuvio.app.features.player.skip.runNextEpisodeCountdown
import com.nuvio.app.features.player.skip.shouldRunNextEpisodeCountdown
import com.nuvio.app.features.player.skip.withTailOutroFallback
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NextEpisodeCountdownTest {
    private val fortyFiveMin = 45 * 60_000L

    @Test
    fun countdownOptionsAndDefault() {
        assertEquals(listOf(5, 10, 15), NEXT_EPISODE_COUNTDOWN_OPTIONS)
        assertEquals(10, DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS)
        assertEquals(10, normalizeNextEpisodeCountdownSeconds(null))
        assertEquals(10, normalizeNextEpisodeCountdownSeconds(7))
        assertEquals(15, normalizeNextEpisodeCountdownSeconds(15))
    }

    @Test
    fun tailOutroIsAddedOnlyWhenThereIsNoOutroData() {
        val withTail = withTailOutroFallback(emptyList(), fortyFiveMin, isMovie = false)
        val tail = withTail.single()
        assertEquals("outro", tail.type)
        assertEquals(TAIL_OUTRO_PROVIDER, tail.provider)
        assertEquals((fortyFiveMin - 35_000L) / 1000.0, tail.startTime)

        val real = listOf(SkipInterval(2500.0, 2650.0, "outro", "aniskip"))
        assertEquals(real, withTailOutroFallback(real, fortyFiveMin, isMovie = false))
    }

    @Test
    fun noTailOutroForMoviesOrShortFiles() {
        assertTrue(withTailOutroFallback(emptyList(), fortyFiveMin, isMovie = true).isEmpty())
        assertTrue(withTailOutroFallback(emptyList(), 2 * 60_000L, isMovie = false).isEmpty())
    }

    @Test
    fun tailOutroDoesNotMoveTheNextEpisodeCardEarlier() {
        val tail = withTailOutroFallback(emptyList(), fortyFiveMin, isMovie = false)
        val positionAtTailStart = fortyFiveMin - 35_000L
        val shown = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
            positionMs = positionAtTailStart,
            durationMs = fortyFiveMin,
            skipIntervals = tail,
            thresholdMode = NextEpisodeThresholdMode.PERCENTAGE,
            thresholdPercent = 99f,
            thresholdMinutesBeforeEnd = 2f,
        )
        assertFalse(shown, "the synthetic outro must not trigger the card; the user threshold does")
    }

    @Test
    fun countdownRunsOnlyWhenEverythingAllowsIt() {
        assertTrue(shouldRunNextEpisodeCountdown(true, true, true, false, false))
        assertFalse(shouldRunNextEpisodeCountdown(false, true, true, false, false), "autoplay is the master switch")
        assertFalse(shouldRunNextEpisodeCountdown(true, false, true, false, false), "unaired")
        assertFalse(shouldRunNextEpisodeCountdown(true, true, false, false, false), "before the threshold or after seeking back")
        assertFalse(shouldRunNextEpisodeCountdown(true, true, true, true, false), "cancelled")
        assertFalse(shouldRunNextEpisodeCountdown(true, true, true, false, true), "party guest")
    }

    @Test
    fun countdownReportsEverySecondAndFinishesOnlyAtZero() = runTest {
        val ticks = mutableListOf<Int>()
        runNextEpisodeCountdown(totalSeconds = 3, isPaused = { false }, onTick = { ticks += it }, tick = {})
        assertEquals(listOf(3, 2, 1, 0), ticks)
    }

    @Test
    fun pauseHoldsTheTimer() = runTest {
        val ticks = mutableListOf<Int>()
        var tickCalls = 0
        runNextEpisodeCountdown(
            totalSeconds = 2,
            isPaused = { tickCalls in 2..4 },
            onTick = { ticks += it },
            tick = { tickCalls++ },
        )
        // Calls 2..4 happen while paused (after the tick), so the value stays put for three ticks.
        assertEquals(listOf(2, 1, 0), ticks)
        assertTrue(tickCalls >= 5, "paused ticks must not count down (ticks=$tickCalls)")
    }

    @Test
    fun stingerHoldsTheCardUntilTheLastCountdown() {
        val duration = 45 * 60_000L
        val intervals = listOf(SkipInterval(2560.0, 2640.0, "outro", "aniskip"))
        fun shown(positionMs: Long) = PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
            positionMs = positionMs, durationMs = duration, skipIntervals = intervals,
            thresholdMode = NextEpisodeThresholdMode.PERCENTAGE, thresholdPercent = 99f,
            thresholdMinutesBeforeEnd = 2f, countdownSeconds = 10,
        )
        assertFalse(shown(2645_000L), "just after the outro, 55 s remain")
        assertFalse(shown(duration - 11_000L))
        assertTrue(shown(duration - 10_000L))
    }

    @Test
    fun shortTailAfterTheOutroKeepsTheExistingRule() {
        val duration = 45 * 60_000L
        val intervals = listOf(SkipInterval(2640.0, 2698.0, "outro", "aniskip"))
        assertTrue(
            PlayerNextEpisodeRules.shouldShowNextEpisodeCard(
                positionMs = 2699_000L, durationMs = duration, skipIntervals = intervals,
                thresholdMode = NextEpisodeThresholdMode.PERCENTAGE, thresholdPercent = 99f,
                thresholdMinutesBeforeEnd = 2f, countdownSeconds = 10,
            ),
            "credits run to the end, so the existing rule applies",
        )
    }
}
