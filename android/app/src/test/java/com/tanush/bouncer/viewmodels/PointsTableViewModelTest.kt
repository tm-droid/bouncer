package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.ui.components.v2.FailureKind
import java.net.UnknownHostException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A refresh keeps the table on screen, whatever it comes back with. */
@OptIn(ExperimentalCoroutinesApi::class)
class PointsTableViewModelTest {

    private val table = listOf(
        PointsTableEntry(
            position = 1, teamName = "India", teamAcronym = "IND", matches = 1, won = 1, lost = 0, netRunRate = 1.0, points = 2,
        ),
    )
    private var answer: suspend () -> List<PointsTableEntry> = { table }
    private val vm by lazy { PointsTableViewModel(fetchTable = { answer() }) }

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a first load that fails has a reason and no rows`() {
        answer = { throw UnknownHostException() }
        vm.load("1")
        assertEquals(FailureKind.Offline, vm.failure.value)
        assertTrue(vm.entries.value.isEmpty())
        assertFalse(vm.isLoading.value)
    }

    @Test
    fun `the table stays while a refresh runs and after it fails`() {
        vm.load("1")
        val pending = CompletableDeferred<List<PointsTableEntry>>()
        answer = { pending.await() }
        vm.retry()
        assertTrue(vm.isLoading.value)
        assertEquals(table, vm.entries.value)

        pending.completeExceptionally(UnknownHostException())
        assertEquals(table, vm.entries.value)
        assertEquals(FailureKind.Offline, vm.failure.value)
    }

    @Test
    fun `a page that comes back without its table is a failed refresh`() {
        vm.load("1")
        answer = { emptyList() }
        vm.retry()
        assertEquals(table, vm.entries.value)
        assertEquals(FailureKind.Server, vm.failure.value)

        answer = { table }
        vm.retry()
        assertNull(vm.failure.value)
    }

    @Test
    fun `a series with no table is not a failure`() {
        answer = { emptyList() }
        vm.load("1")
        assertNull(vm.failure.value)
        assertTrue(vm.entries.value.isEmpty())
    }
}
