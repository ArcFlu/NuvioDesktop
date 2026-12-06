package com.nuvio.app.features.mal

import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.home.MetaPreview
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Home catalog key of the MAL Plan To Watch row (mal-stremio addon). */
const val MAL_PLAN_TO_WATCH_CATALOG_KEY = "com.sagetendo.mal-stremio-addon:anime:plan_to_watch"

@Serializable
internal data class MalPublicListEntry(
    @SerialName("anime_id") val animeId: Long = 0,
    @SerialName("anime_title") val title: String? = null,
    @SerialName("anime_title_eng") val titleEnglish: String? = null,
    @SerialName("anime_start_date_string") val startDate: String? = null,
)

/** A MAL start date. [month] and [day] are 0 when MAL shows "00" (unknown). */
internal data class MalStartDate(val year: Int, val month: Int, val day: Int)

/** Parses MAL's dd-mm-yy ("00" = unknown); null when the title has no announced date. */
internal fun parseMalStartDate(raw: String?): MalStartDate? {
    val parts = raw?.split("-") ?: return null
    if (parts.size != 3) return null
    val day = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val yy = parts[2].toIntOrNull() ?: return null
    if (parts[2] == "00" && day == 0 && month == 0) return null
    val year = if (parts[2].length == 4) yy else if (yy >= 70) 1900 + yy else 2000 + yy
    return MalStartDate(year, month, day)
}

internal class PlanToWatchBucket(val label: String, val range: IntRange)

/** This year and later, the previous four years one by one, then fixed ranges. */
internal fun planToWatchBuckets(currentYear: Int): List<PlanToWatchBucket> = buildList {
    add(PlanToWatchBucket("$currentYear+", currentYear..Int.MAX_VALUE))
    for (year in currentYear - 1 downTo currentYear - 4) add(PlanToWatchBucket("$year", year..year))
    add(PlanToWatchBucket("2020-21", 2020..2021))
    add(PlanToWatchBucket("2015-19", 2015..2019))
    add(PlanToWatchBucket("2010-14", 2010..2014))
    add(PlanToWatchBucket("2000-09", 2000..2009))
    add(PlanToWatchBucket("Before 2000", Int.MIN_VALUE..1999))
}

private fun normalizeTitle(title: String): String = title.lowercase().filter { it.isLetterOrDigit() }

/** Start dates of the user's public Plan To Watch list, looked up by MAL id or title. */
internal class MalPlanToWatchDates(entries: List<MalPublicListEntry>) {
    private val byId = entries.associate { it.animeId to parseMalStartDate(it.startDate) }
    private val byTitle = buildMap<String, MalStartDate?> {
        entries.forEach { entry ->
            val date = parseMalStartDate(entry.startDate)
            listOfNotNull(entry.title, entry.titleEnglish).forEach { putIfAbsent(normalizeTitle(it), date) }
        }
    }

    fun dateOf(item: MetaPreview): MalStartDate? {
        item.id.substringAfterLast(':').toLongOrNull()?.let { id -> if (id in byId) return byId[id] }
        return byTitle[normalizeTitle(item.name)]
    }
}

/** Newest first by start date; titles without one keep their order at the end. */
internal fun List<MetaPreview>.sortedByMalStartDate(dates: MalPlanToWatchDates): List<MetaPreview> =
    sortedWith(
        compareByDescending<MetaPreview> { dates.dateOf(it)?.year ?: Int.MIN_VALUE }
            .thenByDescending { dates.dateOf(it)?.month ?: 0 }
            .thenByDescending { dates.dateOf(it)?.day ?: 0 },
    )

/** Year groups of [items], newest first, only groups that have a title. Undated titles are left out. */
internal fun groupPlanToWatchByYear(
    items: List<MetaPreview>,
    dates: MalPlanToWatchDates,
    currentYear: Int,
): List<Pair<String, List<MetaPreview>>> {
    val sorted = items.sortedByMalStartDate(dates)
    val buckets = planToWatchBuckets(currentYear)
    val groups = buckets.associateWith { mutableListOf<MetaPreview>() }
    sorted.forEach { item ->
        val year = dates.dateOf(item)?.year ?: return@forEach
        buckets.firstOrNull { year in it.range }?.let { groups.getValue(it) += item }
    }
    return buckets.mapNotNull { bucket -> groups.getValue(bucket).takeIf { it.isNotEmpty() }?.let { bucket.label to it } }
}

internal object MalPublicList {
    private val json = Json { ignoreUnknownKeys = true }

    /** The public Plan To Watch list (status 6) of [username]; null when it cannot be read. */
    suspend fun planToWatch(username: String): MalPlanToWatchDates? {
        val entries = mutableListOf<MalPublicListEntry>()
        var offset = 0
        while (offset < 3000) {
            val response = httpRequestRaw(
                method = "GET",
                url = "https://myanimelist.net/animelist/${username.encodeURLParameter()}/load.json?status=6&offset=$offset",
                headers = emptyMap(),
                body = "",
            )
            if (response.status !in 200..299) return null
            val page = runCatching { json.decodeFromString<List<MalPublicListEntry>>(response.body) }.getOrNull()
                ?: return null
            entries += page
            if (page.size < 300) break
            offset += page.size
        }
        return MalPlanToWatchDates(entries)
    }
}
