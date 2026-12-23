package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.AppException
import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.repository.Saved
import com.tanush.bouncer.data.repository.SeriesStore
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.models.SeriesMatchDay
import com.tanush.bouncer.network.SeriesDetailScraper
import com.tanush.bouncer.ui.components.v2.FailureKind
import io.mockk.coEvery
import io.mockk.mockk
import java.net.UnknownHostException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A series opened before shows its last schedule and table at once, then the fetched ones. */
@OptIn(ExperimentalCoroutinesApi::class)
class SeriesSavedCopyTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val savedDays = listOf(SeriesMatchDay("Sat, 1 Nov 2026", emptyList()))
    private val freshDays = listOf(SeriesMatchDay("Sun, 2 Nov 2026", emptyList()))
    private val savedTable = listOf(row("Saved"))
    private val freshTable = listOf(row("Fresh"))

    private fun row(team: String) = PointsTableEntry(
        position = 1, teamName = team, teamAcronym = "", matches = 0, won = 0, lost = 0, netRunRate = 0.0, points = 0,
    )

    private inner class Store : SeriesStore {
        var wroteDays: List<SeriesMatchDay>? = null
        var wroteTable: List<PointsTableEntry>? = null
        override suspend fun readSchedule(seriesId: String) = Saved(savedDays, SAVED_AT)
        override suspend fun writeSchedule(seriesId: String, days: List<SeriesMatchDay>) { wroteDays = days }
        override suspend fun readTable(seriesId: String) = Saved(savedTable, SAVED_AT)
        override suspend fun writeTable(seriesId: String, entries: List<PointsTableEntry>) { wroteTable = entries }
    }

    @Test
    fun `the saved schedule shows first and the fetched one replaces it`() = runTest {
        val answer = CompletableDeferred<AppResult<List<SeriesMatchDay>>>()
        val scraper = mockk<SeriesDetailScraper> { coEvery { fetchSchedule(any()) } coAnswers { answer.await() } }
        val store = Store()
        val vm = SeriesDetailViewModel(scraper, store)
        vm.load("1", MutableStateFlow(emptyList()))
        assertEquals(SeriesTabState.Loaded(savedDays, SAVED_AT), vm.schedule.value)

        answer.complete(AppResult.Success(freshDays))
        assertEquals(SeriesTabState.Loaded(freshDays), vm.schedule.value)
        assertEquals(freshDays, store.wroteDays)
    }

    @Test
    fun `a failed refresh keeps the saved schedule, still marked as saved`() = runTest {
        val scraper = mockk<SeriesDetailScraper> {
            coEvery { fetchSchedule(any()) } returns AppResult.Error(AppException.NetworkException("down", UnknownHostException()))
        }
        val vm = SeriesDetailViewModel(scraper, Store())
        vm.load("1", MutableStateFlow(emptyList()))
        assertEquals(SeriesTabState.Loaded(savedDays, SAVED_AT), vm.schedule.value)
        assertEquals(FailureKind.Offline, vm.refreshFailure.value)
        assertFalse(vm.isRefreshing.value)
    }

    @Test
    fun `a failed refresh keeps the saved table and says why`() = runTest {
        val vm = PointsTableViewModel({ throw UnknownHostException() }, Store())
        vm.load("1")
        assertEquals(savedTable, vm.entries.value)
        assertEquals(SAVED_AT, vm.savedAtMs.value)
        assertEquals(FailureKind.Offline, vm.failure.value)
        assertFalse(vm.isLoading.value)
    }

    @Test
    fun `a fetched table replaces the saved one`() = runTest {
        val store = Store()
        val vm = PointsTableViewModel({ freshTable }, store)
        vm.load("1")
        assertEquals(freshTable, vm.entries.value)
        assertNull(vm.savedAtMs.value)
        assertEquals(freshTable, store.wroteTable)
    }

    @Test
    fun `coming back to the tab mid-load neither asks again nor ends the loading state`() = runTest {
        var asked = 0
        val answer = CompletableDeferred<List<PointsTableEntry>>()
        val empty = mockk<SeriesStore>(relaxed = true) { coEvery { readTable(any()) } returns null }
        val vm = PointsTableViewModel({ asked++; answer.await() }, empty)
        vm.load("1")
        vm.load("1")
        assertEquals(1, asked)
        assertTrue(vm.isLoading.value)

        answer.complete(freshTable)
        assertEquals(freshTable, vm.entries.value)
        assertFalse(vm.isLoading.value)
    }

    @Test
    fun `leaving one series for another keeps the new one loading`() = runTest {
        val empty = mockk<SeriesStore>(relaxed = true) { coEvery { readTable(any()) } returns null }
        val answers = mapOf("1" to CompletableDeferred<List<PointsTableEntry>>(), "2" to CompletableDeferred())
        val vm = PointsTableViewModel({ id -> withContext(NonCancellable) { answers.getValue(id).await() } }, empty)
        vm.load("1")
        vm.load("2")
        answers.getValue("1").complete(savedTable)
        assertTrue("the first load's end is not the second's", vm.isLoading.value)
        assertTrue(vm.entries.value.isEmpty())

        answers.getValue("2").complete(freshTable)
        assertEquals(freshTable, vm.entries.value)
    }

    private companion object {
        const val SAVED_AT = 1_000L
    }
}
