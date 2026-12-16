package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.MatchRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchFlowData
import com.tanush.bouncer.models.PreMatchData
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.CricBuzzScraper.ScrapedMatchDetails
import com.tanush.bouncer.services.MatchCacheService
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Home's Live tab reads the list the server publishes. It used to scrape Cricbuzz's live-scores
 * page on the phone every six seconds, with a rotating browser user agent, from every install.
 */
class LiveActivityPublishedListTest {

    private val scrapedStatuses = Collections.synchronizedList(mutableListOf<String>())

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
    fun `the Live list is the server's and Cricbuzz is not scraped for it`() = runBlocking {
        val vm = LiveActivityViewModel(
            Repo { listOf(match("scraped")) },
            readPublishedLive = { PublishedLiveList(listOf(match("s1"), match("s2")), System.currentTimeMillis()) },
        )
        try {
            val shown = withTimeout(TIMEOUT_MS) { vm.currentMatches.first { it.isNotEmpty() } }
            assertEquals(listOf("s1", "s2"), shown.map { it.id })
            assertFalse("Live must not be scraped while the server list is fresh", MatchCacheService.LIVE in scrapedStatuses)
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `with no server list the Live tab falls back to the scrape`() = runBlocking {
        val vm = LiveActivityViewModel(
            Repo { listOf(match("scraped")) },
            readPublishedLive = { null },
        )
        try {
            val shown = withTimeout(TIMEOUT_MS) { vm.currentMatches.first { it.isNotEmpty() } }
            assertEquals(listOf("scraped"), shown.map { it.id })
            assertTrue(MatchCacheService.LIVE in scrapedStatuses)
        } finally {
            vm.stopPolling()
        }
    }

    @Test
    fun `a server list past its age falls back to the scrape`() = runBlocking {
        val stale = System.currentTimeMillis() - PUBLISHED_LIST_MAX_AGE_MS - 60_000
        val vm = LiveActivityViewModel(
            Repo { listOf(match("scraped")) },
            readPublishedLive = { PublishedLiveList(listOf(match("old")), stale) },
        )
        try {
            val shown = withTimeout(TIMEOUT_MS) { vm.currentMatches.first { it.isNotEmpty() } }
            assertEquals(listOf("scraped"), shown.map { it.id })
        } finally {
            vm.stopPolling()
        }
    }

    private inner class Repo(private val list: suspend () -> List<CricketMatch>) : MatchRepository {
        override suspend fun fetchLiveMatches(url: String, status: String): List<CricketMatch> {
            scrapedStatuses += status
            // Upcoming and Recent are still scraped; only Live has a server list here.
            return if (status == MatchCacheService.LIVE) list() else emptyList()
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

    // A finished match, so the list carries no live or upcoming row and the win-probability file
    // is not fetched.
    private fun match(id: String) = CricketMatch(
        id = id,
        seriesId = "",
        matchTitle = "match $id",
        matchType = "",
        status = "Team A won by 10 runs",
        teams = emptyList(),
        venue = "",
        date = "",
        matchTime = "",
        score = null,
        currentStatus = "Team A won by 10 runs",
        info = "Complete",
    )

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
