package com.tanush.bouncer.utils

import io.sentry.Sentry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler

val bouncerExceptionHandler = CoroutineExceptionHandler { _, e ->
    Sentry.captureException(e)
}

/**
 * [runCatching] for code that runs in a coroutine: a [CancellationException] is rethrown instead of
 * being returned as a failure.
 *
 * Stdlib `runCatching` catches every [Throwable], cancellation included, so a cancelled job carried
 * on — looping, retrying, calling the next suspend function — and its "failure" was reported to
 * Sentry as if something had broken. Cancellation is how structured concurrency stops work; it has
 * to keep travelling up.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

/**
 * Rethrows this if it is a [CancellationException]. For the first line of a
 * `catch (e: Exception)` in suspend code, where the house style catches broadly: without it the
 * catch swallowed the cancellation, reported it, and returned as though the work had failed.
 */
fun Throwable.rethrowIfCancellation() {
    if (this is CancellationException) throw this
}
