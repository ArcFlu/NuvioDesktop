package com.nuvio.app.features.mal

import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.tracking.TrackingExternalIds
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json

private const val ANI_ZIP_MAPPINGS = "https://api.ani.zip/mappings"

@Serializable
private data class AniZipResponse(val mappings: AniZipMappings? = null)

@Serializable
private data class AniZipMappings(
    @SerialName("mal_id") val malId: Long? = null,
    val type: String? = null,
)

/** ani.zip's media type for the mapped entry ("TV", "MOVIE", "OVA", "SPECIAL", ...), upper-cased. */
internal fun parseAniZipType(body: String): String? =
    runCatching {
        Json { ignoreUnknownKeys = true }.decodeFromString<AniZipResponse>(body).mappings?.type
    }.getOrNull()?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

/** True for the entries that are the show itself; OVAs, specials and music videos are side stories. */
internal fun isMainAniZipType(type: String?): Boolean = type == null || type == "TV" || type == "MOVIE"

internal fun parseAniZipMalId(body: String): Long? =
    runCatching {
        Json { ignoreUnknownKeys = true }.decodeFromString<AniZipResponse>(body).mappings?.malId
    }.getOrNull()?.takeIf { it > 0 }

/** The ani.zip query for [ids], or null when none of them can identify an anime there. */
internal fun aniZipQueryFor(ids: TrackingExternalIds, season: Int?): String? = when {
    ids.kitsu != null -> "kitsu_id=${ids.kitsu}"
    // IMDb ids name the whole show, which ani.zip maps to its first season only.
    !ids.imdb.isNullOrBlank() && (season == null || season <= 1) ->
        "imdb_id=${ids.imdb.encodeURLParameter()}"
    else -> null
}

/**
 * Maps IMDb/Kitsu/MAL ids to a MAL id. A 404 from ani.zip means the title is not an anime. An IMDb
 * id can map to an OVA or special that shares the show's id, so a side story found that way is
 * replaced by its main series through [mainSeriesOf] (the entry itself is kept when it has none).
 */
internal class MalIdLookup(
    private val request: suspend (String) -> Pair<Int, String>?,
    private val mainSeriesOf: suspend (Long) -> Long?,
) {
    private val cache = mutableMapOf<String, Long?>()
    private val lock = Mutex()

    suspend fun resolve(ids: TrackingExternalIds, season: Int?): Long? {
        ids.mal?.let { return it }
        val query = aniZipQueryFor(ids, season) ?: return null
        lock.withLock { if (cache.containsKey(query)) return cache[query] }
        val (status, body) = runCatching { request("$ANI_ZIP_MAPPINGS?$query") }
            .onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return null
        var malId = when {
            status == 404 -> null
            status in 200..299 -> parseAniZipMalId(body)
            else -> return null // transient: do not cache
        }
        if (malId != null && query.startsWith("imdb_id=") && !isMainAniZipType(parseAniZipType(body))) {
            val main = try {
                mainSeriesOf(malId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return malId // transient: use the entry now, look again next time
            }
            if (main != null) malId = main
        }
        lock.withLock { cache[query] = malId }
        return malId
    }
}

private suspend fun aniZipRequest(url: String): Pair<Int, String> {
    val response = httpRequestRaw(
        method = "GET",
        url = url,
        headers = mapOf("Accept" to "application/json"),
        body = "",
    )
    return response.status to response.body
}

internal object MalIdResolver {
    private val lookup = MalIdLookup(::aniZipRequest) { malId ->
        MalAuthRepository.authorizedHeaders()?.let { MalApi.mainSeriesOf(it, malId) }
    }

    suspend fun resolve(ids: TrackingExternalIds, season: Int?): Long? = lookup.resolve(ids, season)
}
