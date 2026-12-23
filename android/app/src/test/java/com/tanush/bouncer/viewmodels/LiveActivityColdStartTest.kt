package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.FakePreferences
import com.tanush.bouncer.data.AppJson
import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.MatchRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchFlowData
import com.tanush.bouncer.models.PreMatchData
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.CricBuzzScraper.ScrapedMatchDetails
import com.tanush.bouncer.network.MatchListUnavailableException
import com.tanush.bouncer.services.MatchCacheService
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The lists saved on the last poll are what a cold start paints, and a fetch that fails must
 * leave them alone.
 *
 * Both halves were broken together. The saved list was read only after a failure, and the scraper
 * reported "could not fetch" as an empty list — so nothing counted as a failure, the saved list
 * was never read, and the empty one was written over it.
 */
class LiveActivityColdStartTest {

    private val saved = listOf(match("a"), match("b"))

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        runBlocking {
            MatchCacheService.clearCache()
            MatchCacheService.updateCache(saved, MatchCacheService.LIVE)
        }
    }

    @After
    fun tearDown() {
        runBlocking { MatchCacheService.clearCache() }
        Dispatchers.resetMain()
    }

    @Test
    fun `the saved list is on screen before any request has answered`() = runBlocking<Unit> {
        val vm = LiveActivityViewModel(Repo { awaitCancellation() }, readPublishedLive = { null })
        try {
            val shown = withTimeout(TIMEOUT_MS) { vm.currentMatches.first { it.isNotEmpty() } }
            assertEquals(listOf("a", "b"), shown.map { it.id })
            withTimeout(TIMEOUT_MS) { vm.isLoading.first { loading -> !loading } }
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `a fetch that fails keeps the saved list, on screen and in the cache`() = runBlocking {
        val vm = LiveActivityViewModel(
            Repo { throw MatchListUnavailableException("No internet connection", UnknownHostException()) },
            // No server list either: the device is offline, so the fallback scrape is what fails.
            readPublishedLive = { null },
        )
        try {
            val state = withTimeout(TIMEOUT_MS) { vm.loadingState.first { it is LoadingState.Error } }
            assertEquals("Showing cached data — couldn't reach server", (state as LoadingState.Error).message)
            assertEquals(listOf("a", "b"), vm.currentMatches.value.map { it.id })
            // The failure used to arrive as an empty list and be stored as one.
            assertEquals(listOf("a", "b"), MatchCacheService.getOfflineMatches(MatchCacheService.LIVE)?.map { it.id })
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `a list saved hours ago opens the app and says when it was saved, until a fetch replaces it`() = runBlocking<Unit> {
        val now = System.currentTimeMillis()
        saveToDisk(savedAtMs = now - 5 * HOUR_MS)
        val answer = CompletableDeferred<List<CricketMatch>>()
        val vm = LiveActivityViewModel(Repo { answer.await() }, readPublishedLive = { null })
        try {
            withTimeout(TIMEOUT_MS) { vm.currentMatches.first { it.isNotEmpty() } }
            assertEquals(now - 5 * HOUR_MS, vm.savedLists.value[MatchCacheService.LIVE])
            assertTrue("an old list is shown, never acted on", vm.currentLists.value.isEmpty())

            answer.complete(listOf(match("fresh")))
            withTimeout(TIMEOUT_MS) { vm.currentMatches.first { list -> list.map { it.id } == listOf("fresh") } }
            assertTrue(MatchCacheService.LIVE !in vm.savedLists.value)
            withTimeout(TIMEOUT_MS) { vm.currentLists.first { list -> list.map { it.id } == listOf("fresh") } }
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `a list saved over a day ago is not shown`() = runBlocking {
        saveToDisk(savedAtMs = System.currentTimeMillis() - 25 * HOUR_MS)
        assertNull(MatchCacheService.getOfflineMatches(MatchCacheService.LIVE, MatchCacheService.LAUNCH_SEED_MAX_AGE_MS))
    }

    @Test
    fun `a list still in memory is held to the same age rules as the one on disk`() = runBlocking<Unit> {
        val now = System.currentTimeMillis()
        val started = match("started").copy(startDateMs = now - HOUR_MS)
        val ahead = match("ahead").copy(startDateMs = now + HOUR_MS)
        val prefs = FakePreferences()
        MatchCacheService.initDiskCache(mockk { every { getSharedPreferences(any(), any()) } returns prefs })
        MatchCacheService.updateCache(listOf(started, ahead), MatchCacheService.UPCOMING)
        suspend fun reopenedAfter(hours: Int): List<String>? {
            prefs.edit().putLong("timestamp_${MatchCacheService.UPCOMING}", now - hours * HOUR_MS).apply()
            return MatchCacheService
                .getOfflineMatches(MatchCacheService.UPCOMING, MatchCacheService.LAUNCH_SEED_MAX_AGE_MS)?.map { it.id }
        }
        assertEquals(listOf("ahead"), reopenedAfter(hours = 5))
        assertNull(reopenedAfter(hours = 25))
    }

    @Test
    fun `another list answering does not hide that a saved one could not be refreshed`() {
        val upcoming = setOf(MatchCacheService.UPCOMING)
        assertTrue(savedListStillFailing(MatchCacheService.UPCOMING, saved = upcoming, failed = upcoming))
        assertTrue(savedListStillFailing(STATUS_ALL, saved = upcoming, failed = upcoming))
        assertFalse("not on screen", savedListStillFailing(MatchCacheService.LIVE, saved = upcoming, failed = upcoming))
        assertFalse("fetched since", savedListStillFailing(MatchCacheService.UPCOMING, saved = emptySet(), failed = upcoming))
        assertFalse("still loading", savedListStillFailing(MatchCacheService.UPCOMING, saved = upcoming, failed = emptySet()))
    }

    @Test
    fun `the offline fallback still wants a list from the last hour`() = runBlocking {
        saveToDisk(savedAtMs = System.currentTimeMillis() - 5 * HOUR_MS)
        assertNull(MatchCacheService.getOfflineMatches(MatchCacheService.LIVE))
    }

    @Test
    fun `callers asking for one status together share one fetch`() = runBlocking<Unit> {
        val calls = AtomicInteger()
        val answer = CompletableDeferred<List<CricketMatch>>()
        val vm = LiveActivityViewModel(
            Repo { calls.incrementAndGet(); answer.await() },
            readPublishedLive = { PublishedLiveList(listOf(match("live")), System.currentTimeMillis()) },
        )
        try {
            // Upcoming and Recent are being fetched by the start; warming asks for both again.
            withTimeout(TIMEOUT_MS) { while (calls.get() < 2) delay(5) }
            vm.warmAllStatuses()
            vm.warmAllStatuses()
            assertEquals("Upcoming once and Recent once", 2, calls.get())
            answer.complete(listOf(match("x")))
            withTimeout(TIMEOUT_MS) { vm.isLoading.first { !it } }
        } finally {
            vm.stopPolling()
        }
    }

    /** A Live list on disk with nothing in memory, as a new process finds it. */
    private suspend fun saveToDisk(savedAtMs: Long) {
        MatchCacheService.clearCache()
        val prefs = FakePreferences()
        prefs.edit()
            .putString("matches_${MatchCacheService.LIVE}", AppJson.encodeToString(saved))
            .putLong("timestamp_${MatchCacheService.LIVE}", savedAtMs)
            .apply()
        MatchCacheService.initDiskCache(mockk { every { getSharedPreferences(any(), any()) } returns prefs })
    }

    private class Repo(private val list: suspend () -> List<CricketMatch>) : MatchRepository {
        override suspend fun fetchLiveMatches(url: String, status: String): List<CricketMatch> = list()
        override suspend fun fetchMatches(url: String, status: String): AppResult<List<CricketMatch>> = unused()
        override suspend fun fetchBallByBallAndBatsmen(matchId: String): ScrapedMatchDetails = unused()
        override suspend fun fetchScorecard(matchId: String): Scorecard = unused()
        override suspend fun fetchLiveCommentary(matchUrl: String): List<String> = unused()
        override suspend fun findCricinfoMatchUrlAndId(matchTitle: String): Pair<String, String>? = unused()
        override suspend fun fetchMatchFlow(matchUrl: String): MatchFlowData = unused()
        override suspend fun fetchPreMatchData(matchUrl: String): PreMatchData? = unused()

        private fun unused(): Nothing = error("not used by the match list")
    }

    private fun match(id: String) = CricketMatch(
        id = id,
        seriesId = "",
        matchTitle = "match $id",
        matchType = "",
        status = "",
        teams = emptyList(),
        venue = "",
        date = "",
        matchTime = "",
        score = null,
        currentStatus = "",
        info = "",
    )

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val HOUR_MS = 3_600_000L
    }
}
