package com.nuvio.app.features.mal

import com.nuvio.app.features.home.MetaPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MalPlanToWatchYearsTest {
    private fun item(id: Long, name: String) = MetaPreview(id = "mal:$id", type = "series", name = name)

    @Test
    fun parsesMalDates() {
        assertEquals(MalStartDate(2024, 4, 7), parseMalStartDate("07-04-24"))
        assertEquals(MalStartDate(1998, 0, 0), parseMalStartDate("00-00-98"))
        assertNull(parseMalStartDate(null))
    }

    @Test
    fun groupsByYearNewestFirstAndSkipsEmptyAndUndated() {
        val dates = MalPlanToWatchDates(
            listOf(
                MalPublicListEntry(1, "New", null, "01-01-27"),
                MalPublicListEntry(2, "Last year", null, "05-10-25"),
                MalPublicListEntry(3, "Old", null, "00-00-98"),
                MalPublicListEntry(4, "Mid", null, "01-04-21"),
                MalPublicListEntry(5, "Undated", null, null),
            ),
        )
        val items = listOf(item(5, "Undated"), item(3, "Old"), item(2, "Last year"), item(4, "Mid"), item(1, "New"))
        val groups = groupPlanToWatchByYear(items, dates, currentYear = 2026)
        assertEquals(listOf("2026+", "2025", "2020-21", "Before 2000"), groups.map { it.first })
        assertEquals(listOf("New"), groups[0].second.map { it.name })
        assertEquals(listOf("New", "Last year", "Mid", "Old"), items.sortedByMalStartDate(dates).map { it.name }.take(4))
    }
}
