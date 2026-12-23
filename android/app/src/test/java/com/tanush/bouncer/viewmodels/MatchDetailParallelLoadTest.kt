package com.tanush.bouncer.viewmodels

import androidx.lifecycle.viewModelScope
import com.tanush.bouncer.data.MatchRepository
import com.tanush.bouncer.data.history.PastMatchSource
import com.tanush.bouncer.data.remote.CommentaryEntry
import com.tanush.bouncer.data.remote.CommentaryEvent
import com.tanush.bouncer.data.remote.LiveDetailSnapshot
import com.tanush.bouncer.data.remote.LiveMatchDetailSource
import com.tanush.bouncer.data.remote.ScorecardSnapshot
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.MatchSquadsSource
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The parts of a match load side by side: none waits for another, and "nothing loaded" waits for all. */
@OptIn(ExperimentalCoroutinesApi::class)
class MatchDetailParallelLoadTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkObject(MatchSquadsSource)
        coEvery { MatchSquadsSource.get(any(), any()) } returns null
    }

    @After
    fun tearDown() {
        unmockkObject(MatchSquadsSource)
        Dispatchers.resetMain()
    }

    private class Source(private val lines: suspend () -> List<CommentaryEntry>) : LiveMatchDetailSource {
        val asked = mutableListOf<String>()
        override suspend fun getForMatch(matchId: String): LiveDetailSnapshot? = null.also { asked += "detail" }
        override suspend fun getCommentaryForMatch(matchId: String): List<CommentaryEntry> {
            asked += "commentary"
            return lines()
        }
        override suspend fun getOlderCommentary(matchId: String, olderThan: Double) = emptyList<CommentaryEntry>()
        override suspend fun getScorecardForMatch(matchId: String): ScorecardSnapshot? = null.also { asked += "scorecard" }
        override fun observeDetail(matchId: String): Flow<LiveDetailSnapshot> = emptyFlow()
        override fun observeCommentary(matchId: String): Flow<CommentaryEvent> = emptyFlow()
        override fun observeScorecard(matchId: String): Flow<ScorecardSnapshot> = emptyFlow()
    }

    private fun match(status: String, startsInMs: Long? = null) = CricketMatch(
        id = "1", seriesId = "", matchTitle = "A vs B", matchType = "T20", status = status, teams = emptyList(),
        venue = "", date = "", matchTime = "", score = null, currentStatus = status, info = "",
        startDateMs = startsInMs?.let { System.currentTimeMillis() + it },
    )

    private fun repository(card: suspend () -> Scorecard, commentary: List<String> = emptyList()): MatchRepository =
        mockk(relaxed = true) {
            coEvery { fetchScorecard(any()) } coAnswers { card() }
            coEvery { fetchLiveCommentary(any()) } returns commentary
            coEvery { findCricinfoMatchUrlAndId(any()) } returns null
        }

    @Test
    fun `commentary shows while the scorecard is still on its way`() = runTest(dispatcher) {
        val source = Source { listOf(CommentaryEntry("Ball 1", event = null)) }
        val vm = MatchDetailViewModel(match("Team A won by 1 run"), repository({ awaitCancellation() }), source, PastMatchSource.None)
        runCurrent()

        val ui = vm.uiState.value
        assertEquals(listOf("Ball 1"), ui.commentary.map { it.text })
        assertFalse(ui.commentaryLoading)
        assertTrue("the card has not answered", ui.scorecardLoading)
    }

    @Test
    fun `nothing loaded is said only once every source has answered`() = runTest(dispatcher) {
        val card = CompletableDeferred<Scorecard>()
        val vm = MatchDetailViewModel(
            match("Team A won by 1 run"), repository({ card.await() }), Source { emptyList() }, PastMatchSource.None,
        )
        runCurrent()
        assertFalse(vm.uiState.value.commentaryLoading)
        assertNull("the scorecard may still arrive", vm.uiState.value.loadError)

        card.complete(Scorecard(emptyList()))
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.loadError)
        assertFalse(vm.uiState.value.scorecardLoading)
    }

    @Test
    fun `a fixture days away reads nothing live`() = runTest(dispatcher) {
        val source = Source { emptyList() }
        val fixture = match("Upcoming", startsInMs = 3 * 24 * 3_600_000L)
        assertTrue("the fixture must read as upcoming", fixture.isUpcoming)
        val vm = MatchDetailViewModel(fixture, repository({ Scorecard(emptyList()) }), source, PastMatchSource.None)
        try {
            runCurrent()

            assertEquals(emptyList<String>(), source.asked)
            val ui = vm.uiState.value
            assertFalse(ui.commentaryLoading)
            assertFalse(ui.scorecardLoading)
            assertNull(ui.loadError)
        } finally {
            // The heartbeat of a match that is not over never ends, and runTest drains virtual time
            // before it returns: left running, the test spins until the heap is full.
            vm.viewModelScope.cancel()
        }
    }
}
