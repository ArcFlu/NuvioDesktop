package com.nuvio.app.features.library

import com.nuvio.app.features.watchprogress.WatchProgressPlaybackSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LibrarySaveFromPlaybackTest {
    @Test
    fun `playing an unsaved show saves the show and not the episode`() {
        val item = assertNotNull(itemFor(session()))

        assertEquals("tt1", item.id)
        assertEquals("series", item.type)
        assertEquals("Show", item.name)
        assertEquals("poster", item.poster)
        assertEquals("background", item.banner)
        assertEquals("tt1", item.imdbId)
    }

    @Test
    fun `an already saved title is left alone`() {
        assertNull(itemFor(session(), isSaved = true))
    }

    @Test
    fun `a tracker library is never written to`() {
        assertNull(itemFor(session(), isLocalSource = false))
    }

    @Test
    fun `live channels cloud files and untitled playback are skipped`() {
        assertNull(itemFor(session(type = "channel")))
        assertNull(itemFor(session(type = "tv").copy(seasonNumber = null, episodeNumber = null)))
        assertNull(itemFor(session(type = "cloud")))
        assertNull(itemFor(session(title = " ")))
        assertNull(itemFor(session(id = "")))
    }

    @Test
    fun `a tv typed episode saves its show`() {
        assertEquals("tv", assertNotNull(itemFor(session(type = "tv"))).type)
    }

    private fun itemFor(
        session: WatchProgressPlaybackSession,
        isLocalSource: Boolean = true,
        isSaved: Boolean = false,
    ) = libraryItemToSaveFromPlayback(session, isLocalSource) { _, _ -> isSaved }

    private fun session(id: String = "tt1", type: String = "series", title: String = "Show") =
        WatchProgressPlaybackSession(
            profileId = 1,
            contentType = type,
            parentMetaId = id,
            parentMetaType = type,
            videoId = "$id:1:2",
            title = title,
            poster = "poster",
            background = "background",
            seasonNumber = 1,
            episodeNumber = 2,
            episodeTitle = "Episode",
        )
}
