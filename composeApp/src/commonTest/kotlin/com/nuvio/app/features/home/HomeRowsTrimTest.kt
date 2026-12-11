package com.nuvio.app.features.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeRowsTrimTest {
    private fun pref(key: String, order: Int, enabled: Boolean = true, hero: Boolean = false, title: String = "") =
        StoredHomeCatalogPreference(key = key, customTitle = title, enabled = enabled, heroSourceEnabled = hero, order = order)

    @Test
    fun `trim enables only the five rows in order and disables the rest`() {
        val prefs = listOf(
            pref("other:movie:popular", 0),
            pref("collection_abc", 1),
            pref(HOME_ROWS_TRIM_KEYS[3], 2, hero = true),
            pref(HOME_ROWS_TRIM_KEYS[4], 3, hero = true),
            pref(HOME_ROWS_TRIM_KEYS[0], 4, enabled = false),
            pref(HOME_ROWS_TRIM_KEYS[1], 5),
            pref(HOME_ROWS_TRIM_KEYS[2], 6),
            pref("another:series:top", 7),
        ).associateBy { it.key }

        val result = trimHomeRowPreferences(prefs)

        assertEquals(prefs.keys, result.keys)
        val enabled = result.values.filter { it.enabled }.sortedBy { it.order }.map { it.key }
        assertEquals(HOME_ROWS_TRIM_KEYS, enabled)
        assertTrue(result.getValue("other:movie:popular").enabled.not())
        assertFalse(result.getValue("collection_abc").enabled)
        assertEquals((0 until result.size).toList(), result.values.map { it.order }.sorted())
    }

    @Test
    fun `trim keeps hero sources and custom titles untouched`() {
        val prefs = listOf(
            pref(HOME_ROWS_TRIM_KEYS[3], 0, hero = true, title = "Movies"),
            pref(HOME_ROWS_TRIM_KEYS[4], 1, hero = true),
            pref("other:movie:popular", 2, title = "Custom"),
        ).associateBy { it.key }

        val result = trimHomeRowPreferences(prefs)

        assertTrue(result.getValue(HOME_ROWS_TRIM_KEYS[3]).heroSourceEnabled)
        assertTrue(result.getValue(HOME_ROWS_TRIM_KEYS[4]).heroSourceEnabled)
        assertEquals("Movies", result.getValue(HOME_ROWS_TRIM_KEYS[3]).customTitle)
        assertEquals("Custom", result.getValue("other:movie:popular").customTitle)
    }

    @Test
    fun `trim is idempotent`() {
        val prefs = listOf(pref("a:b:c", 0), pref(HOME_ROWS_TRIM_KEYS[2], 1)).associateBy { it.key }
        val once = trimHomeRowPreferences(prefs)
        assertEquals(once, trimHomeRowPreferences(once))
    }
}
