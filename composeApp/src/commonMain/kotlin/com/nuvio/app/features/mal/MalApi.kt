package com.nuvio.app.features.mal

import com.nuvio.app.features.addons.httpRequestRaw
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val MAL_API = "https://api.myanimelist.net/v2"

internal object MalStatus {
    const val WATCHING = "watching"
    const val COMPLETED = "completed"
    const val PLAN_TO_WATCH = "plan_to_watch"
}

@Serializable
internal data class MalListStatus(
    val status: String? = null,
    @SerialName("num_episodes_watched") val numEpisodesWatched: Int = 0,
    val score: Int = 0,
)

@Serializable
internal data class MalAnimeInfo(
    val id: Long = 0,
    val title: String = "",
    @SerialName("num_episodes") val numEpisodes: Int = 0,
    @SerialName("my_list_status") val myListStatus: MalListStatus? = null,
)

@Serializable
internal data class MalPicture(val medium: String? = null, val large: String? = null)

@Serializable
internal data class MalAnimeNode(
    val id: Long = 0,
    val title: String = "",
    @SerialName("main_picture") val mainPicture: MalPicture? = null,
    @SerialName("start_date") val startDate: String? = null,
    val synopsis: String? = null,
    val genres: List<MalGenre> = emptyList(),
)

@Serializable
internal data class MalGenre(val name: String = "")

@Serializable
internal data class MalListEntry(val node: MalAnimeNode = MalAnimeNode())

@Serializable
internal data class MalListPaging(val next: String? = null)

@Serializable
internal data class MalListPage(
    val data: List<MalListEntry> = emptyList(),
    val paging: MalListPaging? = null,
)

internal class MalApiException(val status: Int) : Exception("MyAnimeList request failed ($status)")

internal object MalApi {
    private val json = Json { ignoreUnknownKeys = true }
    private val formHeaders = mapOf("Content-Type" to "application/x-www-form-urlencoded")

    suspend fun anime(headers: Map<String, String>, malId: Long): MalAnimeInfo? {
        val response = httpRequestRaw(
            method = "GET",
            url = "$MAL_API/anime/$malId?fields=num_episodes,my_list_status",
            headers = headers,
            body = "",
        )
        if (response.status == 404) return null
        if (response.status !in 200..299) throw MalApiException(response.status)
        return json.decodeFromString<MalAnimeInfo>(response.body)
    }

    suspend fun updateStatus(headers: Map<String, String>, malId: Long, update: MalUpdate) {
        val form = buildList {
            add("status=${update.status.encodeURLParameter()}")
            update.numWatchedEpisodes?.let { add("num_watched_episodes=$it") }
        }.joinToString("&")
        val response = httpRequestRaw(
            method = "PUT",
            url = "$MAL_API/anime/$malId/my_list_status",
            headers = headers + formHeaders,
            body = form,
        )
        if (response.status !in 200..299) throw MalApiException(response.status)
    }

    /** Sets only the score (0 clears it); the list status and progress stay as they are. */
    suspend fun setScore(headers: Map<String, String>, malId: Long, score: Int) {
        val response = httpRequestRaw(
            method = "PUT",
            url = "$MAL_API/anime/$malId/my_list_status",
            headers = headers + formHeaders,
            body = malScoreForm(score),
        )
        if (response.status !in 200..299) throw MalApiException(response.status)
    }

    /** Every page of the signed-in user's list for [status]. */
    suspend fun userList(headers: Map<String, String>, status: String): List<MalAnimeNode> {
        val nodes = mutableListOf<MalAnimeNode>()
        var url: String? = "$MAL_API/users/@me/animelist?status=${status.encodeURLParameter()}" +
            "&fields=start_date,synopsis,genres&limit=100&nsfw=true"
        var pages = 0
        while (url != null && pages++ < 50) {
            val response = httpRequestRaw(method = "GET", url = url, headers = headers, body = "")
            if (response.status !in 200..299) throw MalApiException(response.status)
            val page = json.decodeFromString<MalListPage>(response.body)
            nodes += page.data.map { it.node }
            url = page.paging?.next
        }
        return nodes
    }
}
