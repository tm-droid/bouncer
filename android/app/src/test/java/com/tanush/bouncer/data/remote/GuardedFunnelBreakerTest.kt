package com.tanush.bouncer.data.remote

import com.tanush.bouncer.data.CacheConfig
import io.appwrite.Client
import io.appwrite.exceptions.AppwriteException
import io.appwrite.services.TablesDB
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The table funnels must report every outcome of a breaker probe back to [AppwriteReadGuard].
 *
 * Appwrite audit H3: `guardedWrite` reported a success only to the usage tracker, so a DB_WRITE
 * probe that went through never closed the breaker, and both funnels skipped the guard on a
 * cancellation, so a probe cancelled mid-flight kept its quota blocked until the process died.
 * These drive the real funnels; the SDK is never called, because the block stands in for it.
 */
class GuardedFunnelBreakerTest {

    private class TestTable : AppwriteTableClient("TestTable") {
        suspend fun write(block: suspend (TablesDB) -> String): String? = guardedWrite("test.write", block)

        suspend fun read(block: suspend (TablesDB) -> String): String? = guardedRead("test.read", block)
    }

    private var now = 0L
    private val table = TestTable()

    @Before
    fun setUp() {
        AppwriteReadGuard.reset()
        AppwriteReadGuard.nowMs = { now }
        AppwriteReadGuard.reporter = { _, _ -> }
        // The funnels only need a client to build a TablesDB from; the blocks never touch it.
        mockkObject(AppwriteClient)
        every { AppwriteClient.client } returns mockk<Client>(relaxed = true)
    }

    @After
    fun tearDown() {
        unmockkAll()
        AppwriteReadGuard.reset()
    }

    private fun latch(quota: AppwriteReadGuard.Quota, type: String) {
        AppwriteReadGuard.recordFailure("latch", AppwriteException("budget gone", 402, type), quota)
        now += CacheConfig.READ_GUARD_PROBE_INTERVAL_MS
    }

    @Test
    fun `a successful write probe closes the DB_WRITE breaker`() = runTest {
        latch(AppwriteReadGuard.Quota.DB_WRITE, "limit_databases_writes_exceeded")

        assertEquals("ok", table.write { "ok" })

        // Closed, not merely between probes: two calls in a row both go through.
        assertEquals("again", table.write { "again" })
        assertNull(AppwriteReadGuard.peek(AppwriteReadGuard.Quota.DB_WRITE))
    }

    @Test
    fun `a cancelled write probe re-arms the probe`() = runTest {
        latch(AppwriteReadGuard.Quota.DB_WRITE, "limit_databases_writes_exceeded")

        val cancelled = runCatching { table.write { throw CancellationException("screen closed") } }
        assertTrue(cancelled.exceptionOrNull() is CancellationException)

        // The breaker is still open (a cancellation proves nothing), but the next call may probe.
        assertEquals("probe", table.write { "probe" })
        assertNull(AppwriteReadGuard.peek(AppwriteReadGuard.Quota.DB_WRITE))
    }

    @Test
    fun `a cancelled read probe re-arms the probe`() = runTest {
        latch(AppwriteReadGuard.Quota.DB_READ, "limit_databases_reads_exceeded")

        val cancelled = runCatching { table.read { throw CancellationException("screen closed") } }
        assertTrue(cancelled.exceptionOrNull() is CancellationException)
        assertEquals(AppwriteReadGuard.BlockReason.BREAKER_OPEN, AppwriteReadGuard.peek())

        assertEquals("probe", table.read { "probe" })
        assertNull(AppwriteReadGuard.peek())
    }

    @Test
    fun `a write that is not a probe leaves a closed breaker closed`() = runTest {
        assertEquals("ok", table.write { "ok" })
        assertNull(AppwriteReadGuard.peek(AppwriteReadGuard.Quota.DB_WRITE))
    }
}
