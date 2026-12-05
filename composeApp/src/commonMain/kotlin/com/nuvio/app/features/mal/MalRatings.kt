package com.nuvio.app.features.mal

import co.touchlab.kermit.Logger
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tracking.TrackingMediaReference
import com.nuvio.app.features.tracking.TrackingMutationResult
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingRatingProvider
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** MAL stores 0 for "not rated"; Nuvio models that as null. */
internal fun malScoreToRating(score: Int): Double? = score.takeIf { it in 1..10 }?.toDouble()

/** Form body for a score-only update, like the TV app's manual rating (status is left alone). */
internal fun malScoreForm(score: Int?): String = "score=${(score ?: 0).coerceIn(0, 10)}"

/**
 * Lets Nuvio's rate action write the user's MyAnimeList score for anime. Ids resolve through
 * ani.zip and scores are read from the user's list entry, both lazily and cached.
 */
internal object MalRatings : TrackingRatingProvider {
    override val providerId: TrackingProviderId = TrackingProviderId.MAL

    private val log = Logger.withTag("MalRatings")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = SynchronizedObject()
    private val malIds = mutableMapOf<String, Long?>()
    private val resolving = mutableSetOf<String>()
    private val scores = mutableMapOf<Long, Int>()
    private val loadingScores = mutableSetOf<Long>()
    private val version = MutableStateFlow(0)

    override val changes: Flow<Any?> = version

    init {
        TrackingProviderRegistry.registerRatingProvider(this)
    }

    fun ensureRegistered() = Unit

    override fun supports(media: TrackingMediaReference): Boolean {
        if (media.episode != null || !media.hasResolvableIdentity) return false
        return malIdOrResolve(media) != null
    }

    override fun rating(media: TrackingMediaReference): Double? {
        val malId = malIdOrResolve(media) ?: return null
        val known = synchronized(lock) { scores[malId] }
        if (known == null) loadScore(malId)
        return known?.let(::malScoreToRating)
    }

    override suspend fun rate(profileId: Int, media: TrackingMediaReference, rating: Int?): TrackingMutationResult {
        if (profileId != ProfileRepository.activeProfileId) return TrackingMutationResult(1, notFoundCount = 1)
        val malId = MalIdResolver.resolve(media.ids, season = null)
            ?: return TrackingMutationResult(1, notFoundCount = 1)
        val headers = MalAuthRepository.authorizedHeaders()
            ?: return TrackingMutationResult(1, notFoundCount = 1)
        MalApi.setScore(headers, malId, rating ?: 0)
        synchronized(lock) { scores[malId] = rating ?: 0 }
        version.value += 1
        return TrackingMutationResult(attemptedCount = 1)
    }

    private fun malIdOrResolve(media: TrackingMediaReference): Long? {
        media.ids.mal?.let { return it }
        val key = media.stableKey
        val (known, cached, start) = synchronized(lock) {
            val has = malIds.containsKey(key)
            Triple(has, malIds[key], !has && resolving.add(key))
        }
        if (known) return cached
        if (start) {
            scope.launch {
                val id = try {
                    MalIdResolver.resolve(media.ids, season = null)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    log.w(error) { "MyAnimeList id lookup failed" }
                    synchronized(lock) { resolving.remove(key) }
                    return@launch
                }
                synchronized(lock) {
                    malIds[key] = id
                    resolving.remove(key)
                }
                version.value += 1
            }
        }
        return null
    }

    private fun loadScore(malId: Long) {
        if (!synchronized(lock) { loadingScores.add(malId) }) return
        scope.launch {
            try {
                val headers = MalAuthRepository.authorizedHeaders() ?: return@launch
                val score = MalApi.anime(headers, malId)?.myListStatus?.score ?: 0
                synchronized(lock) { scores[malId] = score }
                version.value += 1
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                log.w(error) { "MyAnimeList score lookup failed" }
            } finally {
                synchronized(lock) { loadingScores.remove(malId) }
            }
        }
    }
}
