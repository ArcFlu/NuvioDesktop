package com.nuvio.app.features.mal

import co.touchlab.kermit.Logger
import com.nuvio.app.features.tracking.TrackingHistoryItem
import com.nuvio.app.features.tracking.TrackingHistoryWriter
import com.nuvio.app.features.tracking.TrackingMediaReference
import com.nuvio.app.features.tracking.TrackingMutationResult
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingScrobbleAction
import com.nuvio.app.features.tracking.TrackingScrobbleEvent
import com.nuvio.app.features.tracking.TrackingScrobbler

private const val WATCHED_THRESHOLD_PERCENT = 80.0

internal data class MalUpdate(val status: String, val numWatchedEpisodes: Int?)

/**
 * Decides what to write to the user's MAL list. Never moves progress backwards and never
 * touches a completed entry that is already at or past [episode].
 */
internal fun planMalUpdate(
    current: MalListStatus?,
    totalEpisodes: Int,
    episode: Int?,
    action: TrackingScrobbleAction,
    progressPercent: Double,
): MalUpdate? {
    val currentStatus = current?.status
    val watched = current?.numEpisodesWatched ?: 0
    return when {
        action == TrackingScrobbleAction.START ->
            if (currentStatus == null || currentStatus == MalStatus.PLAN_TO_WATCH) {
                MalUpdate(MalStatus.WATCHING, null)
            } else {
                null
            }
        action == TrackingScrobbleAction.STOP && progressPercent >= WATCHED_THRESHOLD_PERCENT -> {
            val target = (episode ?: 1).let { if (totalEpisodes > 0) it.coerceAtMost(totalEpisodes) else it }
            val finished = totalEpisodes > 0 && target >= totalEpisodes
            when {
                currentStatus == MalStatus.COMPLETED && watched >= target -> null
                target <= watched && !(finished && currentStatus != MalStatus.COMPLETED) -> null
                finished -> MalUpdate(MalStatus.COMPLETED, target)
                else -> MalUpdate(MalStatus.WATCHING, target)
            }
        }
        else -> null
    }
}

object MalScrobbler : TrackingScrobbler, TrackingHistoryWriter {
    override val providerId: TrackingProviderId = TrackingProviderId.MAL
    private val log = Logger.withTag("MalScrobbler")

    init {
        TrackingProviderRegistry.registerScrobbler(this)
        TrackingProviderRegistry.registerHistoryWriter(this)
    }

    fun ensureRegistered() = Unit

    override suspend fun scrobble(
        profileId: Int,
        action: TrackingScrobbleAction,
        event: TrackingScrobbleEvent,
    ) {
        if (action == TrackingScrobbleAction.PAUSE) return
        apply(event.media, action, event.progressPercent)
    }

    override suspend fun addToHistory(
        profileId: Int,
        items: Collection<TrackingHistoryItem>,
    ): TrackingMutationResult {
        var notFound = 0
        items.forEach { item ->
            if (!apply(item.media, TrackingScrobbleAction.STOP, 100.0)) notFound++
        }
        return TrackingMutationResult(attemptedCount = items.size, notFoundCount = notFound)
    }

    override suspend fun removeFromHistory(
        profileId: Int,
        items: Collection<TrackingMediaReference>,
    ): TrackingMutationResult = TrackingMutationResult(attemptedCount = 0)

    /** Returns false when the title is not an anime or the user is signed out. */
    private suspend fun apply(media: TrackingMediaReference, action: TrackingScrobbleAction, progress: Double): Boolean {
        val malId = MalIdResolver.resolve(media.ids, media.episode?.season) ?: return false
        val headers = MalAuthRepository.authorizedHeaders() ?: return false
        val info = MalApi.anime(headers, malId) ?: return false
        val update = planMalUpdate(
            current = info.myListStatus,
            totalEpisodes = info.numEpisodes,
            episode = media.episode?.number,
            action = action,
            progressPercent = progress,
        )
        log.i {
            "mal=$malId action=${action.wireValue} episode=${media.episode?.number} " +
                "season=${media.episode?.season} progress=$progress current=${info.myListStatus?.status}/" +
                "${info.myListStatus?.numEpisodesWatched} total=${info.numEpisodes} -> ${update ?: "no change"}"
        }
        if (update != null) MalApi.updateStatus(headers, malId, update)
        return true
    }
}
