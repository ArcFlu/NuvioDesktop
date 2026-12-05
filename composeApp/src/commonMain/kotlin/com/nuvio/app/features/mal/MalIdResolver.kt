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
private data class AniZipMappings(@SerialName("mal_id") val malId: Long? = null)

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

/** Maps IMDb/Kitsu/MAL ids to a MAL id. A 404 from ani.zip means the title is not an anime. */
internal object MalIdResolver {
    private val cache = mutableMapOf<String, Long?>()
    private val lock = Mutex()

    suspend fun resolve(ids: TrackingExternalIds, season: Int?): Long? {
        ids.mal?.let { return it }
        val query = aniZipQueryFor(ids, season) ?: return null
        lock.withLock { if (cache.containsKey(query)) return cache[query] }
        val response = runCatching {
            httpRequestRaw(
                method = "GET",
                url = "$ANI_ZIP_MAPPINGS?$query",
                headers = mapOf("Accept" to "application/json"),
                body = "",
            )
        }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return null
        val malId = when {
            response.status == 404 -> null
            response.status in 200..299 -> parseAniZipMalId(response.body)
            else -> return null // transient: do not cache
        }
        lock.withLock { cache[query] = malId }
        return malId
    }
}
