package com.nuvio.app.features.mal

import com.nuvio.app.features.tracking.TrackingExternalIds
import com.nuvio.app.features.tracking.TrackingScrobbleAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MalAuthRepositoryTest {

    @Test
    fun `authorize url uses plain PKCE with the verifier as challenge`() {
        val url = buildMalAuthorizeUrl("cid", "http://localhost/callback", "verifier-123", "st")
        assertTrue(url.startsWith("https://myanimelist.net/v1/oauth2/authorize?response_type=code"))
        assertTrue("code_challenge=verifier-123" in url)
        assertTrue("code_challenge_method=plain" in url)
        assertTrue("state=st" in url)
        assertTrue("redirect_uri=http%3A%2F%2Flocalhost%2Fcallback" in url)
    }

    @Test
    fun `callback with matching state yields the code`() {
        val result = parseMalCallback("http://localhost/callback?code=abc&state=st", "st")
        assertEquals(MalCallback.Code("abc"), result)
    }

    @Test
    fun `callback with wrong state or error is rejected`() {
        assertIs<MalCallback.Failure>(parseMalCallback("http://localhost/callback?code=abc&state=other", "st"))
        assertIs<MalCallback.Failure>(parseMalCallback("http://localhost/callback?error=access_denied", "st"))
        assertIs<MalCallback.Failure>(parseMalCallback("http://localhost/callback?code=abc&state=st", null))
    }

    @Test
    fun `only 400 and 401 invalidate a refresh token`() {
        assertEquals(MalTokenResponseAction.ACCEPT, malTokenResponseAction(200))
        assertEquals(MalTokenResponseAction.INVALIDATE, malTokenResponseAction(400))
        assertEquals(MalTokenResponseAction.INVALIDATE, malTokenResponseAction(401))
        listOf(429, 500, 503).forEach {
            assertEquals(MalTokenResponseAction.TRANSIENT_FAILURE, malTokenResponseAction(it))
        }
    }
}

class MalProgressTest {
    private val stop = TrackingScrobbleAction.STOP

    @Test
    fun `watching an episode sets progress and watching status`() {
        assertEquals(
            MalUpdate(MalStatus.WATCHING, 3),
            planMalUpdate(MalListStatus(MalStatus.WATCHING, 2), 12, 3, stop, 95.0),
        )
    }

    @Test
    fun `final episode completes the entry`() {
        assertEquals(
            MalUpdate(MalStatus.COMPLETED, 12),
            planMalUpdate(MalListStatus(MalStatus.WATCHING, 11), 12, 12, stop, 90.0),
        )
    }

    @Test
    fun `progress never moves backwards`() {
        assertNull(planMalUpdate(MalListStatus(MalStatus.WATCHING, 5), 12, 3, stop, 99.0))
        assertNull(planMalUpdate(MalListStatus(MalStatus.COMPLETED, 12), 12, 12, stop, 99.0))
    }

    @Test
    fun `stopping early writes nothing`() {
        assertNull(planMalUpdate(null, 12, 3, stop, 40.0))
    }

    @Test
    fun `starting an unlisted or planned anime marks it watching`() {
        val start = TrackingScrobbleAction.START
        assertEquals(MalUpdate(MalStatus.WATCHING, null), planMalUpdate(null, 12, 1, start, 0.0))
        assertEquals(
            MalUpdate(MalStatus.WATCHING, null),
            planMalUpdate(MalListStatus(MalStatus.PLAN_TO_WATCH, 0), 12, 1, start, 0.0),
        )
        assertNull(planMalUpdate(MalListStatus(MalStatus.COMPLETED, 12), 12, 1, start, 0.0))
    }

    @Test
    fun `anime movie completes on stop`() {
        assertEquals(MalUpdate(MalStatus.COMPLETED, 1), planMalUpdate(null, 1, null, stop, 95.0))
    }
}

class MalIdResolverTest {
    @Test
    fun `ani zip response yields the mal id`() {
        assertEquals(5114L, parseAniZipMalId("""{"titles":{},"mappings":{"mal_id":5114,"kitsu_id":3936}}"""))
        assertNull(parseAniZipMalId("""{"mappings":{"kitsu_id":1}}"""))
        assertNull(parseAniZipMalId("not json"))
    }

    @Test
    fun `query prefers kitsu and limits imdb to the first season`() {
        assertEquals("kitsu_id=7", aniZipQueryFor(TrackingExternalIds(kitsu = 7, imdb = "tt1"), 2))
        assertEquals("imdb_id=tt1", aniZipQueryFor(TrackingExternalIds(imdb = "tt1"), 1))
        assertEquals("imdb_id=tt1", aniZipQueryFor(TrackingExternalIds(imdb = "tt1"), null))
        assertNull(aniZipQueryFor(TrackingExternalIds(imdb = "tt1"), 2))
        assertNull(aniZipQueryFor(TrackingExternalIds(tmdb = 5), null))
    }
}

class MalLibrarySourceTest {
    @Test
    fun `MAL library source stays selected while MAL is connected`() {
        val connected = com.nuvio.app.features.settings.connectedTrackingProviders(
            trakt = false, simkl = false, mdblist = false, mal = true,
        )
        assertEquals(
            com.nuvio.app.features.library.LibrarySourceMode.MAL,
            com.nuvio.app.features.tracking.effectiveLibrarySourceMode(
                com.nuvio.app.features.library.LibrarySourceMode.MAL,
            ) { it in connected },
        )
    }

    @Test
    fun `MAL library source falls back to local when MAL is not connected`() {
        val connected = com.nuvio.app.features.settings.connectedTrackingProviders(
            trakt = true, simkl = false, mdblist = false, mal = false,
        )
        assertEquals(
            com.nuvio.app.features.library.LibrarySourceMode.LOCAL,
            com.nuvio.app.features.tracking.effectiveLibrarySourceMode(
                com.nuvio.app.features.library.LibrarySourceMode.MAL,
            ) { it in connected },
        )
    }
}

class MalRatingsTest {
    @Test
    fun `score zero means unrated`() {
        assertNull(malScoreToRating(0))
        assertEquals(8.0, malScoreToRating(8))
        assertNull(malScoreToRating(11))
    }

    @Test
    fun `score form only carries the score and clamps to MAL's range`() {
        assertEquals("score=7", malScoreForm(7))
        assertEquals("score=0", malScoreForm(null))
        assertEquals("score=10", malScoreForm(14))
        assertTrue("status" !in malScoreForm(7))
    }
}
