package com.nuvio.app.features.home

import com.nuvio.app.features.catalog.CatalogPage
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.coroutines.runBlocking

class PlanToWatchShuffleTest {
    private fun item(id: Int) = MetaPreview(id = "mal:$id", type = "series", name = "t$id")

    @Test
    fun orderHoldsForTheSession() {
        val items = (1..50).map(::item)
        val shuffle = SessionShuffle(Random(1))
        val first = shuffle.order(items)
        assertNotEquals(items, first)
        assertEquals(first, shuffle.order(items))
    }

    @Test
    fun loadsEveryPage() = runBlocking {
        val whole = fetchWholeCatalog { skip ->
            val from = skip ?: 0
            val page = (from until minOf(from + 100, 239)).map(::item)
            CatalogPage(page, page.size, if (page.isEmpty()) null else from + page.size)
        }
        assertEquals(239, whole.items.size)
        assertEquals(null, whole.nextSkip)
    }
}
