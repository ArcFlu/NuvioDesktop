package com.nuvio.app.features.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class SkipButtonDurationTest {
    @Test
    fun defaultsToFiveSecondsAndOffersFiveTenFifteen() {
        assertEquals(5, DEFAULT_SKIP_BUTTON_SECONDS)
        assertEquals(listOf(5, 10, 15), SKIP_BUTTON_SECONDS_OPTIONS)
    }

    @Test
    fun missingOrInvalidStoredValueFallsBackToDefault() {
        listOf(null, 0, 3, 7, 20, -5).forEach { assertEquals(5, normalizeSkipButtonSeconds(it), "stored=$it") }
    }

    @Test
    fun validStoredValuesAreKeptIncludingTheOldTenSecondValue() {
        listOf(5, 10, 15).forEach { assertEquals(it, normalizeSkipButtonSeconds(it)) }
    }
}
