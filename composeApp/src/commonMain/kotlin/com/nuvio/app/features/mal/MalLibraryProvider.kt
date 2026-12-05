package com.nuvio.app.features.mal

import co.touchlab.kermit.Logger
import com.nuvio.app.features.library.LibraryItem
import com.nuvio.app.features.library.LibrarySection
import com.nuvio.app.features.simkl.SimklPlatformClock
import com.nuvio.app.features.tracking.TrackingLibraryProvider
import com.nuvio.app.features.tracking.TrackingLibrarySnapshot
import com.nuvio.app.features.tracking.TrackingLibraryTab
import com.nuvio.app.features.tracking.TrackingLibraryTabKind
import com.nuvio.app.features.tracking.TrackingMembershipResolution
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingRefreshIntent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class MalListDefinition(val status: String, val title: String) {
    val key: String get() = "mal:$status"
}

internal val MalLists = listOf(
    MalListDefinition(MalStatus.WATCHING, "Watching"),
    MalListDefinition(MalStatus.PLAN_TO_WATCH, "Plan to Watch"),
    MalListDefinition(MalStatus.COMPLETED, "Completed"),
)

internal fun MalAnimeNode.toLibraryItem(listKey: String, savedAtEpochMs: Long): LibraryItem =
    LibraryItem(
        id = "mal:$id",
        type = "series",
        name = title,
        poster = mainPicture?.large ?: mainPicture?.medium,
        description = synopsis,
        releaseInfo = startDate?.take(4),
        genres = genres.map(MalGenre::name),
        listKeys = setOf(listKey),
        mediaCategory = "anime",
        trackingProviderId = TrackingProviderId.MAL.storageId,
        trackingProviderItemId = id.toString(),
        savedAtEpochMs = savedAtEpochMs,
    )

/** Read-only view of the user's MAL Watching, Plan to Watch and Completed lists. */
object MalLibraryProvider : TrackingLibraryProvider {
    override val providerId: TrackingProviderId = TrackingProviderId.MAL
    override val connectionRefreshIntent: TrackingRefreshIntent = TrackingRefreshIntent.INVALIDATED

    private val log = Logger.withTag("MalLibrary")
    private val state = MutableStateFlow(TrackingLibrarySnapshot(tabs = tabs()))
    private val refreshMutex = Mutex()
    override val changes: Flow<Unit> = state.map { Unit }

    init {
        TrackingProviderRegistry.registerLibraryProvider(this)
    }

    override fun ensureLoaded() = MalAuthRepository.ensureLoaded()

    override fun clearLocalState() {
        state.value = TrackingLibrarySnapshot(tabs = tabs())
    }

    override fun onProfileChanged() = clearLocalState()

    override suspend fun refresh(intent: TrackingRefreshIntent) {
        if (intent == TrackingRefreshIntent.AUTOMATIC && state.value.hasLoaded) return
        refreshMutex.withLock {
            val headers = MalAuthRepository.authorizedHeaders() ?: return
            state.value = state.value.copy(isLoading = true, errorMessage = null)
            try {
                val now = SimklPlatformClock.nowEpochMs()
                val sections = MalLists.map { list ->
                    LibrarySection(
                        type = list.key,
                        displayTitle = list.title,
                        items = MalApi.userList(headers, list.status).map { it.toLibraryItem(list.key, now) },
                    )
                }
                state.value = TrackingLibrarySnapshot(
                    items = sections.flatMap(LibrarySection::items).distinctBy(LibraryItem::id),
                    sections = sections.filter { it.items.isNotEmpty() },
                    tabs = tabs(),
                    hasLoaded = true,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                log.w(error) { "MyAnimeList library refresh failed" }
                state.value = state.value.copy(isLoading = false, errorMessage = error.message)
            }
        }
    }

    override fun snapshot(): TrackingLibrarySnapshot = state.value

    override fun contains(contentId: String, contentType: String?): Boolean = find(contentId) != null

    override fun find(contentId: String): LibraryItem? =
        state.value.items.firstOrNull { it.id == contentId }

    override suspend fun membership(item: LibraryItem): Map<String, Boolean> =
        item.listKeys.associateWith { true }

    override fun toggledDefaultMembership(currentMembership: Map<String, Boolean>): Map<String, Boolean> =
        currentMembership

    override suspend fun applyMembership(
        profileId: Int,
        item: LibraryItem,
        desiredMembership: Map<String, Boolean>,
        destructiveRemovalConfirmed: Boolean,
    ): TrackingMembershipResolution? = null

    private fun tabs(): List<TrackingLibraryTab> = MalLists.map { list ->
        TrackingLibraryTab(
            key = list.key,
            title = list.title,
            providerId = TrackingProviderId.MAL,
            kind = TrackingLibraryTabKind.STATUS,
            isMembershipDestination = false,
        )
    }
}
