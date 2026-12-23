package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.MatchRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchFlowData
import com.tanush.bouncer.models.PreMatchData
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.CricBuzzScraper.ScrapedMatchDetails
import com.tanush.bouncer.network.MatchListUnavailableException
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.FailureKind
import java.net.UnknownHostException
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A team page draws on all three lists while Home loads one. Offline with nothing saved it said the
 * team had no matches, and its pull-to-refresh fetched only the status Home happened to be on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveActivityAllStatusesTest {

    @Volatile private var offline = false
    private val fetched = Collections.synchronizedList(mutableListOf<String>())

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        runBlocking { MatchCacheService.clearCache() }
    }

    @After
    fun tearDown() {
        runBlocking { MatchCacheService.clearCache() }
        Dispatchers.resetMain()
    }

    @Test
    fun `offline with nothing saved is a failure, not an empty team, and a retry recovers`() = runBlocking {
        offline = true
        val vm = LiveActivityViewModel(Repo(), readPublishedLive = { emptyPublished() })
        try {
            val failed = withTimeout(TIMEOUT_MS) { vm.allStatuses.first { !it.isLoading } }
            assertEquals(FailureKind.Offline, failed.failure)

            offline = false
            vm.refreshAllStatuses()
            withTimeout(TIMEOUT_MS) { vm.allStatuses.first { !it.isRefreshing && it.failure == null } }
            assertTrue(fetched.containsAll(listOf(MatchCacheService.UPCOMING, MatchCacheService.RECENT)))
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `a refresh fetches every list whichever tab Home is on`() = runBlocking {
        val vm = LiveActivityViewModel(Repo(), readPublishedLive = { emptyPublished() })
        try {
            withTimeout(TIMEOUT_MS) { vm.allStatuses.first { !it.isLoading } }
            assertEquals(MatchCacheService.LIVE, vm.selectedStatus.value)
            fetched.clear()
            vm.refreshAllStatuses()
            withTimeout(TIMEOUT_MS) { vm.allStatuses.first { !it.isRefreshing } }
            assertEquals(setOf(MatchCacheService.UPCOMING, MatchCacheService.RECENT), fetched.toSet())
            assertNull(vm.allStatuses.value.failure)
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `offline is the reason given when the lists failed differently`() {
        assertEquals(FailureKind.Offline, worstFailure(listOf(FailureKind.Server, FailureKind.Offline)))
        assertEquals(FailureKind.Server, worstFailure(listOf(FailureKind.Server)))
        assertNull(worstFailure(emptyList()))
    }

    /** The server's Live list, with nothing on: Live is then never scraped. */
    private fun emptyPublished() = PublishedLiveList(emptyList(), System.currentTimeMillis())

    private inner class Repo : MatchRepository {
        override suspend fun fetchLiveMatches(url: String, status: String): List<CricketMatch> {
            fetched += status
            if (offline) throw MatchListUnavailableException("No internet connection", UnknownHostException())
            return emptyList()
        }

        override suspend fun fetchMatches(url: String, status: String): AppResult<List<CricketMatch>> = unused()
        override suspend fun fetchBallByBallAndBatsmen(matchId: String): ScrapedMatchDetails = unused()
        override suspend fun fetchScorecard(matchId: String): Scorecard = unused()
        override suspend fun fetchLiveCommentary(matchUrl: String): List<String> = unused()
        override suspend fun findCricinfoMatchUrlAndId(matchTitle: String): Pair<String, String>? = unused()
        override suspend fun fetchMatchFlow(matchUrl: String): MatchFlowData = unused()
        override suspend fun fetchPreMatchData(matchUrl: String): PreMatchData? = unused()

        private fun unused(): Nothing = error("not used by the match list")
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
