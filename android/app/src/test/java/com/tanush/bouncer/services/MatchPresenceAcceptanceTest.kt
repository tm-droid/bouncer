package com.tanush.bouncer.services

import com.tanush.bouncer.data.remote.AppwriteClient
import com.tanush.bouncer.data.remote.FunctionOutcome
import io.mockk.coEvery
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Only a real success counts as accepted. The server answers a failed write with a 503 and a match
 * on neither its live nor its upcoming list with `{ok: false}` in a 200; an older server answered a
 * failed write with that 200 too, and the reporter used to count any 2xx as delivered.
 */
class MatchPresenceAcceptanceTest {

    private var now = 1_800_000_000_000L

    @Before
    fun setUp() {
        mockkObject(AppwriteClient)
        MatchPresenceReporter.forgetPings()
        MatchPresenceReporter.clock = { now }
    }

    @After
    fun tearDown() {
        MatchPresenceReporter.clock = System::currentTimeMillis
        MatchPresenceReporter.forgetPings()
        unmockkAll()
    }

    private fun answer(outcome: FunctionOutcome) {
        coEvery { AppwriteClient.executeFunctionDetailed(any(), any()) } returns outcome
    }

    @Test
    fun `a 200 that says ok false is not accepted and opens no dedupe window`() = runTest {
        answer(FunctionOutcome.Success("""{"ok":false,"matchId":"1"}"""))
        assertFalse(MatchPresenceReporter.ping("1"))
        assertFalse(MatchPresenceReporter.pingedRecently("1", now))
    }

    @Test
    fun `a failed write's 503 is not accepted`() = runTest {
        answer(FunctionOutcome.HttpError(503, """{"ok":false,"error":"presence_write_failed"}"""))
        assertFalse(MatchPresenceReporter.ping("1"))
    }

    @Test
    fun `a body that is not JSON, or has no ok, is not accepted`() = runTest {
        answer(FunctionOutcome.Success("not json"))
        assertFalse(MatchPresenceReporter.ping("1"))
        answer(FunctionOutcome.Success("{}"))
        assertFalse(MatchPresenceReporter.ping("1"))
    }

    @Test
    fun `ok true with an accepted list counts only the ids it names`() = runTest {
        answer(FunctionOutcome.Success("""{"ok":true,"accepted":["1"],"rejected":["2"]}"""))
        assertFalse(MatchPresenceReporter.pingAll(listOf("1", "2")))
        assertTrue(MatchPresenceReporter.pingedRecently("1", now))
        assertFalse(MatchPresenceReporter.pingedRecently("2", now))
    }

    @Test
    fun `a single ping the server declined as not live is false`() = runTest {
        answer(FunctionOutcome.Success("""{"ok":false,"reason":"not_live","accepted":[],"rejected":["9"]}"""))
        assertFalse(MatchPresenceReporter.ping("9"))
    }

    @Test
    fun `ids are matched in the server's sanitised form`() {
        assertEquals(
            setOf("152/507"),
            MatchPresenceReporter.acceptedIds("""{"ok":true,"accepted":["152507"]}""", listOf("152/507", "3"))
        )
    }

    @Test
    fun `ok true without an accepted list accepts everything sent`() {
        assertEquals(setOf("1", "2"), MatchPresenceReporter.acceptedIds("""{"ok":true}""", listOf("1", "2")))
    }

    @Test
    fun `every id accepted makes pingAll true`() = runTest {
        answer(FunctionOutcome.Success("""{"ok":true,"accepted":["1","2"]}"""))
        assertTrue(MatchPresenceReporter.pingAll(listOf("1", "2")))
    }
}
