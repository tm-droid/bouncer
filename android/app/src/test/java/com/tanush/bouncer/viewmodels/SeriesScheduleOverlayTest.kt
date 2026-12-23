package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.SeriesMatchDay
import com.tanush.bouncer.network.SeriesDetailScraper
import com.tanush.bouncer.network.SeriesSlugs
import com.tanush.bouncer.network.parseSeriesSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A series page is fetched once per open, so a match in progress kept the score it had then. The
 * fixture is five played days (Feb 2024) then three fixtures (Oct 2026), one match a day.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SeriesScheduleOverlayTest {

    private val html by lazy {
        checkNotNull(javaClass.classLoader?.getResourceAsStream("cricbuzz_series_matches.html"))
            .bufferedReader().use { it.readText() }
    }
    private val days by lazy { parseSeriesSchedule(html) }
    private val fixture by lazy { days.last().matches.single() }

    /** [match] as the server's Live list has it: a score, and no ground, date label or series dates. */
    private fun live(match: CricketMatch, score: String, status: String = "Live") = match.copy(
        matchTitle = "",
        venue = "",
        status = status,
        currentStatus = status,
        startDateMs = null,
        teams = match.teams.map { it.copy(score = score, logoUrl = null) },
    )

    private fun List<SeriesMatchDay>.row(id: String) = flatMap { it.matches }.single { it.id == id }

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        SeriesSlugs[SERIES] = "a-series"
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a live row takes the score and keeps what only the schedule knows`() {
        val row = overlayLive(days, listOf(live(fixture, "120/3"))).row(fixture.id)
        assertTrue(row.isLive)
        assertEquals("120/3", row.teams.first().score)
        assertEquals(fixture.venue, row.venue)
        assertEquals(fixture.matchTitle, row.matchTitle)
        assertEquals(fixture.startDateMs, row.startDateMs)
        assertEquals(fixture.teams.map { it.logoUrl }, row.teams.map { it.logoUrl })
    }

    @Test
    fun `a finished match is not reopened by a saved live row`() {
        val played = days.first().matches.first()
        assertTrue(played.isCompleted)
        assertEquals(played, overlayLive(days, listOf(live(played, "1/0"))).row(played.id))
    }

    @Test
    fun `nothing in common leaves the schedule as it is`() {
        assertSame(days, overlayLive(days, listOf(live(fixture.copy(id = "other"), "1/0"))))
    }

    @Test
    fun `the last score seen stays when the match leaves the live list, and a failed refresh keeps it`() = runBlocking {
        var failing = false
        val matches = MutableStateFlow(emptyList<CricketMatch>())
        val vm = SeriesDetailViewModel(SeriesDetailScraper { if (failing) error("down") else html })
        vm.load(SERIES, matches)
        withTimeout(TIMEOUT_MS) { vm.schedule.first { it is SeriesTabState.Loaded } }

        matches.value = listOf(live(fixture, "120/3"))
        matches.value = emptyList()
        assertEquals("120/3", loaded(vm).row(fixture.id).teams.first().score)

        failing = true
        vm.refreshSchedule()
        withTimeout(TIMEOUT_MS) { vm.refreshFailure.first { it != null } }
        assertNotNull(vm.refreshFailure.value)
        assertEquals("120/3", loaded(vm).row(fixture.id).teams.first().score)
    }

    private fun loaded(vm: SeriesDetailViewModel) = (vm.schedule.value as SeriesTabState.Loaded).data

    private companion object {
        const val SERIES = "overlay-test"
        const val TIMEOUT_MS = 5_000L
    }
}
