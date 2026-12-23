package com.tanush.bouncer.utils

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Stdlib `runCatching` and a bare `catch (e: Exception)` both swallow [CancellationException], so a
 * cancelled coroutine carried on and its "failure" went to Sentry. These helpers let it through.
 */
class CoroutineHelpersTest {

    @Test
    fun `runCatchingCancellable wraps an ordinary failure`() {
        val result = runCatchingCancellable<Int> { throw IOException("offline") }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun `runCatchingCancellable returns the value`() {
        assertEquals(42, runCatchingCancellable { 42 }.getOrNull())
    }

    @Test
    fun `runCatchingCancellable rethrows a cancellation`() {
        try {
            runCatchingCancellable<Unit> { throw CancellationException("stopped") }
            fail("a cancellation must not come back as a Result")
        } catch (e: CancellationException) {
            assertEquals("stopped", e.message)
        }
    }

    @Test
    fun `a cancelled job stops instead of carrying on to the next item`() = runTest {
        val reached = mutableListOf<Int>()
        val started = CompletableDeferred<Unit>()
        val job: Job = launch {
            (1..3).forEach { item ->
                runCatchingCancellable {
                    reached += item
                    started.complete(Unit)
                    awaitCancellation()
                }
            }
        }
        started.await()
        job.cancelAndJoin()
        // Stdlib runCatching here would have caught the cancellation and gone on to items 2 and 3.
        assertEquals(listOf(1), reached)
    }

    @Test
    fun `rethrowIfCancellation lets other exceptions through to the catch`() {
        IOException("offline").rethrowIfCancellation()
        IllegalStateException("bug").rethrowIfCancellation()
    }

    @Test
    fun `rethrowIfCancellation rethrows a cancellation`() {
        try {
            CancellationException("stopped").rethrowIfCancellation()
            fail("a cancellation must be rethrown")
        } catch (e: CancellationException) {
            assertEquals("stopped", e.message)
        }
    }
}
