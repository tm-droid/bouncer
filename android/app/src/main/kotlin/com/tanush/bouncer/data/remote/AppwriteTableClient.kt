package com.tanush.bouncer.data.remote

import android.os.SystemClock
import android.util.Log
import com.tanush.bouncer.data.CacheConfig
import com.tanush.bouncer.network.HttpClientProvider
import com.tanush.bouncer.services.backoffDelayMs
import com.tanush.bouncer.utils.sentryCaptureThrottled
import io.appwrite.Client
import io.appwrite.services.Realtime
import io.appwrite.services.TablesDB
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Whether a subscription has been silent long enough to be presumed dead.
 *
 * Top-level and pure so it can be tested without an Appwrite client.
 *
 * @param lastEventAt an [android.os.SystemClock.elapsedRealtime] stamp, seeded at subscribe time so
 *   a subscription that never delivers a single event is still covered. Zero or negative means the
 *   clock was never armed, which is not staleness.
 */
internal fun isSubscriptionStale(lastEventAt: Long, now: Long, timeoutMs: Long): Boolean =
    lastEventAt > 0L && now - lastEventAt >= timeoutMs

/**
 * Rough byte size of a Realtime payload, for the bandwidth counter only.
 *
 * The SDK hands the callback an already-parsed object, so the wire size is gone by the time we see
 * it. Summing the string values captures the part that actually matters — a `match-live-detail`
 * event is one 15-80 KB JSON string plus a handful of short fields — and costs one pass over a
 * small map, which is affordable on the callback thread. Never treat it as ground truth.
 */
private fun approxSizeOf(payload: Any?): Int = when (payload) {
    is Map<*, *> -> payload.values.sumOf { (it as? String)?.length ?: APPROX_NON_STRING_FIELD_BYTES }
    is String -> payload.length
    else -> 0
}

private const val APPROX_NON_STRING_FIELD_BYTES = 8

abstract class AppwriteTableClient(private val tag: String) {

    protected var dbId = ""
        private set
    protected var tableId = ""
        private set

    open val isReady: Boolean
        get() = AppwriteClient.isReady && dbId.isNotBlank() && tableId.isNotBlank()

    protected val tablesDB: TablesDB?
        get() = AppwriteClient.client?.let { TablesDB(it) }

    protected val subscriptionStarted = AtomicBoolean(false)
    private val reconnectScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Live subscriptions by channel. Guarded by [channelLock]. */
    private val channels = mutableMapOf<String, ChannelSubscription>()
    private val channelLock = Any()

    protected fun initTable(dbIdValue: String, tableIdValue: String) {
        dbId = dbIdValue
        tableId = tableIdValue
        if (!isReady) {
            Log.w(tag, "$tag not configured — remote tier disabled")
        }
    }

    /**
     * Every row in the table. TablesDB tables are backed by Appwrite collections internally, so the
     * standard `databases.{db}.collections.{table}.documents` format is correct.
     */
    protected fun tableChannel(): String = "databases.$dbId.collections.$tableId.documents"

    /**
     * A single row. Appwrite has no query-filtered channels, so this is the only way to receive one
     * match's updates instead of every match anyone is watching.
     */
    protected fun rowChannel(rowId: String): String = "databases.$dbId.tables.$tableId.rows.$rowId"

    /** One channel's socket, reconnect state and listeners. */
    private inner class ChannelSubscription(val channel: String) {
        @Volatile var handle: Any? = null // RealtimeSubscription
        /** Written from the Realtime callback thread, read from the heartbeat coroutine. */
        @Volatile var lastEventAt = 0L
        @Volatile var failureCount = 0
        var job: Job? = null
        var lingerJob: Job? = null

        /**
         * All callers currently subscribed to this channel. A list rather than a single callback
         * because several screens can share one channel — with a single callback, only the caller
         * that happened to open the socket would ever receive an event.
         *
         * Copy-on-write: mutated under [channelLock] but iterated on the Realtime callback thread.
         */
        val listeners = java.util.concurrent.CopyOnWriteArrayList<
            (io.appwrite.models.RealtimeResponseEvent<Map<String, Any>>) -> Unit
            >()

        fun start(onEvent: (io.appwrite.models.RealtimeResponseEvent<Map<String, Any>>) -> Unit) {
            job = reconnectScope.launch {
                while (isActive) {
                    try {
                        val client = AppwriteClient.client ?: break
                        val realtime = Realtime(client)
                        installRealtimeErrorHook(client, realtime)
                        (handle as? java.io.Closeable)?.close()
                        handle = null
                        val serverError = CompletableDeferred<Throwable>()
                        val errorSink: (Throwable) -> Unit = { serverError.complete(it) }
                        realtimeErrorSinks.add(errorSink)
                        try {
                            // Armed before subscribing so a subscription that never delivers
                            // anything is still measured from a real instant.
                            lastEventAt = SystemClock.elapsedRealtime()
                            handle = realtime.subscribe(channel) { response ->
                                lastEventAt = SystemClock.elapsedRealtime()
                                // Reset on a delivered event, not on subscribe: subscribe returns
                                // before the server answers, so an error frame right after it
                                // would otherwise never grow the backoff.
                                failureCount = 0
                                @Suppress("UNCHECKED_CAST")
                                val typed = response as io.appwrite.models.RealtimeResponseEvent<Map<String, Any>>
                                AppwriteUsageTracker.recordRealtimeMessage(approxSizeOf(typed.payload))
                                // One listener throwing must not starve the others.
                                listeners.forEach { listener ->
                                    runCatching { listener(typed) }.onFailure {
                                        Log.w(tag, "Realtime listener failed on $channel: ${it.message}")
                                    }
                                }
                            }
                            awaitEventsOrStaleness(serverError)
                        } finally {
                            realtimeErrorSinks.remove(errorSink)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handle = null
                        failureCount++
                        val backoffMs = backoffDelayMs(
                            failureCount,
                            CacheConfig.REALTIME_RECONNECT_MIN_MS,
                            CacheConfig.REALTIME_RECONNECT_MAX_MS,
                        )
                        Log.w(tag, "Realtime $channel lost (#$failureCount), reconnecting in ${backoffMs}ms: ${e.message}")
                        // Once per client per window, not per failure: a paused or over-limit
                        // project fails every channel on every device for days.
                        if (failureCount >= REPORT_AFTER_FAILURES) {
                            sentryCaptureThrottled(
                                key = "appwrite.realtime.$tag",
                                message = "$tag: Realtime keeps failing — ${e.javaClass.simpleName}: ${e.message}",
                                windowMs = REALTIME_REPORT_WINDOW_MS,
                                data = mapOf("realtime" to mapOf("channel" to channel, "failures" to failureCount)),
                            )
                        }
                        delay(backoffMs)
                    }
                }
            }
        }

        fun close() {
            job?.cancel()
            job = null
            (handle as? java.io.Closeable)?.close()
            handle = null
            listeners.clear()
        }

        /**
         * Hold the subscription open, waking periodically to check it is still alive.
         *
         * This replaces `delay(Long.MAX_VALUE)`. That parked forever on the assumption — asserted in
         * a comment and validated by nothing — that the Appwrite SDK always reconnects internally.
         * If the socket died *inside* the SDK without throwing out of `subscribe()`, the catch above
         * never fired and this client believed it was subscribed for the rest of the process's life,
         * silently receiving nothing. Returning normally here drops back into the loop, which
         * resubscribes.
         *
         * Silence is genuinely ambiguous — a channel with no live match is quiet for good reasons —
         * so the timeout is deliberately generous and a false positive costs only a handshake.
         *
         * A server error frame (e.g. `project_paused`, ANDROID-5Y) completes [serverError] and is
         * rethrown here, so it takes the caller's backoff-and-resubscribe path at once.
         */
        private suspend fun awaitEventsOrStaleness(serverError: CompletableDeferred<Throwable>) {
            while (currentCoroutineContext().isActive) {
                val error = withTimeoutOrNull(CacheConfig.REALTIME_HEARTBEAT_MS) { serverError.await() }
                if (error != null) {
                    (handle as? java.io.Closeable)?.close()
                    handle = null
                    throw error as? Exception ?: IOException("Realtime error on $channel", error)
                }
                val stale = isSubscriptionStale(
                    lastEventAt,
                    SystemClock.elapsedRealtime(),
                    CacheConfig.REALTIME_STALE_TIMEOUT_MS,
                )
                if (stale) {
                    Log.w(tag, "Realtime $channel silent for ${CacheConfig.REALTIME_STALE_TIMEOUT_MS}ms — resubscribing")
                    (handle as? java.io.Closeable)?.close()
                    handle = null
                    return
                }
            }
        }
    }

    /**
     * Subscribe to [channel], sharing one socket between all callers, and return a handle that
     * releases this caller's claim. The always-on clients ignore the handle and release via [stop].
     *
     * Release is deferred by [CacheConfig.REALTIME_LINGER_MS] rather than closing immediately:
     * without it a screen rotation or tab switch tears the websocket down and re-handshakes it on
     * every ViewModel recreation.
     *
     * NOTE: Realtime is intentionally NOT paused by AppwriteReadGuard — websocket events are not
     * billed DB reads; any follow-up fetches they trigger go through [guardedRead].
     */
    protected fun acquireChannel(
        channel: String,
        onEvent: (io.appwrite.models.RealtimeResponseEvent<Map<String, Any>>) -> Unit,
    ): Closeable {
        synchronized(channelLock) {
            val existing = channels[channel]
            if (existing != null) {
                existing.listeners.add(onEvent)
                existing.lingerJob?.cancel()
                existing.lingerJob = null
            } else {
                val created = ChannelSubscription(channel)
                created.listeners.add(onEvent)
                channels[channel] = created
                created.start(onEvent)
            }
        }
        val released = AtomicBoolean(false)
        return Closeable {
            // Guard against a caller closing twice, which would drop someone else's claim.
            if (released.compareAndSet(false, true)) release(channel, onEvent)
        }
    }

    private fun release(
        channel: String,
        onEvent: (io.appwrite.models.RealtimeResponseEvent<Map<String, Any>>) -> Unit,
    ): Unit = synchronized(channelLock) {
        val sub = channels[channel] ?: return
        sub.listeners.remove(onEvent)
        if (sub.listeners.isNotEmpty()) return
        sub.lingerJob = reconnectScope.launch {
            delay(CacheConfig.REALTIME_LINGER_MS)
            synchronized(channelLock) {
                // Re-check: someone may have re-acquired during the linger.
                if (sub.listeners.isEmpty()) {
                    sub.close()
                    channels.remove(channel)
                }
            }
        }
    }

    /**
     * Funnel for all billed TablesDB reads. Returns null when the table is not configured
     * or [AppwriteReadGuard] is blocking (breaker open / rate capped) — callers already
     * treat null like the not-ready path. Failures are recorded (402 latches the guard)
     * and then RETHROWN so each caller's existing runCatching + logSilentFailure handling
     * is unchanged — the guard never suppresses errors.
     */
    protected suspend fun <T> guardedRead(name: String, block: suspend (TablesDB) -> T): T? {
        val db = tablesDB ?: return null
        if (AppwriteReadGuard.checkAndCount(name) != null) {
            Log.w(tag, "Appwrite read '$name' blocked by AppwriteReadGuard")
            return null
        }
        val result = runCatching { block(db) }
        result.fold(
            // Appwrite bills one read per document returned; pass the row count so the rate
            // windows reflect true billed volume, not just the single call.
            onSuccess = { value ->
                val rows = rowCountOf(value)
                AppwriteReadGuard.recordSuccess(rows)
                AppwriteUsageTracker.recordRead(rows)
            },
            // Cancellations included: recording one is what frees a cancelled probe's slot.
            onFailure = { e -> AppwriteReadGuard.recordFailure(name, e) }
        )
        return result.getOrThrow()
    }

    /**
     * Funnel for billed TablesDB writes, mirroring [guardedRead] but on the DB_WRITE quota.
     *
     * Writes were entirely ungated: only reads had a breaker, so a write loop or an exhausted write
     * budget had nothing standing in front of it. Returns null when the table is not configured or
     * the guard is blocking; failures are recorded (a 402 latches the write breaker) and rethrown so
     * each caller's existing handling is unchanged.
     *
     * A success is recorded on the guard as well as the usage tracker. It used to reach only the
     * tracker, so a write probe that succeeded never closed the DB_WRITE breaker: one write 402
     * latched it, persisted the latch, and switched writes off on that device for good.
     */
    protected suspend fun <T> guardedWrite(name: String, block: suspend (TablesDB) -> T): T? {
        val db = tablesDB ?: return null
        if (AppwriteReadGuard.checkAndCount(name, AppwriteReadGuard.Quota.DB_WRITE) != null) {
            Log.w(tag, "Appwrite write '$name' blocked by AppwriteReadGuard")
            return null
        }
        val result = runCatching { block(db) }
        result.fold(
            onSuccess = {
                AppwriteReadGuard.recordSuccess(quota = AppwriteReadGuard.Quota.DB_WRITE)
                AppwriteUsageTracker.recordWrite()
            },
            onFailure = { e -> AppwriteReadGuard.recordFailure(name, e, AppwriteReadGuard.Quota.DB_WRITE) }
        )
        return result.getOrThrow()
    }

    private fun rowCountOf(value: Any?): Int = when (value) {
        null -> 0
        is io.appwrite.models.RowList<*> -> value.rows.size
        else -> 1 // single-row read (getRow) or non-list result
    }

    /**
     * Standard degraded-operation log used by all remote-tier operations.
     *
     * "Silent" used to be literal: `Log.d` and nothing else, on every table client in the app. A
     * commentary feed that failed every fetch looked exactly like a match with no commentary, which
     * is how the detail screen could serve raw Cricbuzz text for weeks with an empty Sentry.
     *
     * The capture is throttled per client+operation rather than per call: these sit on Realtime
     * reconnect and per-poll paths, so one event every five minutes says "this is broken" just as
     * well as three hundred, without evicting the breadcrumb ring that crash triage needs. Every
     * suppressed call still leaves its breadcrumb.
     */
    protected fun logSilentFailure(prefix: String, e: Throwable) {
        val code = (e as? io.appwrite.exceptions.AppwriteException)?.code
        if (code != null) {
            Log.d(tag, "$prefix (silent): ${e.message} [$code]")
        } else {
            Log.d(tag, "$prefix (silent): ${e.message}")
        }
        if (e is CancellationException) return
        // A device with no route to Appwrite is not a failure of this client. These are
        // `captureMessage` events, so the exception filter in SentryOptionsConfig never saw the
        // UnknownHostException inside them, and every offline page load raised up to three
        // (ANDROID-3Y, ANDROID-3Z) — one per rung of the commentary fallback ladder.
        if (HttpClientProvider.isConnectivityException(e)) return
        sentryCaptureThrottled(
            key = "appwrite.table.$tag.$prefix",
            message = "$tag: $prefix — ${e.message}",
            data = buildMap {
                put("client", tag)
                put("operation", prefix)
                code?.let { put("appwriteCode", it) }
            }
        )
    }

    /**
     * Close every channel and reset the start latch so the client can be restarted.
     *
     * Cancels the scope's CHILDREN, not the scope. `reconnectScope.cancel()` put the scope into a
     * permanently cancelled state, so nothing could ever be relaunched on it — the first
     * background/foreground cycle would have killed realtime for the rest of the process.
     */
    fun stop() = synchronized(channelLock) {
        reconnectScope.coroutineContext.cancelChildren()
        channels.values.forEach { it.close() }
        channels.clear()
        subscriptionStarted.set(false)
    }

    private companion object {
        /** Channels currently waiting on a subscription; each gets every server error frame. */
        val realtimeErrorSinks = java.util.concurrent.CopyOnWriteArrayList<(Throwable) -> Unit>()
        /** The [Client] whose Realtime connection carries the hook; see [installRealtimeErrorHook]. */
        private val realtimeErrorHookClient = AtomicReference<Client?>(null)
        const val REPORT_AFTER_FAILURES = 3
        const val REALTIME_REPORT_WINDOW_MS = 6 * 60 * 60_000L

        /**
         * Route the SDK's Realtime error frames to [realtimeErrorSinks].
         *
         * SDK 25.1.0 threw an error frame from an unhandled coroutine and killed the process on
         * launch while the project was paused (ANDROID-5Y). Since 27.1.0 it goes to `onError`
         * instead, and callbacks can only be removed by tearing the whole connection down. From
         * 31.0.1 they live on the [Client]'s shared Realtime connection rather than in one
         * process-wide list, so every `Realtime(client)` wrapper on the same client reaches the
         * same list. Registering once per client, not once per wrapper, keeps it from growing by
         * one callback per reconnect; keying on the client means a replaced client still gets one.
         */
        fun installRealtimeErrorHook(client: Client, realtime: Realtime) {
            val hooked = realtimeErrorHookClient.get()
            if (hooked !== client && realtimeErrorHookClient.compareAndSet(hooked, client)) {
                realtime.onError { error, code ->
                    val cause = error ?: IOException("Realtime error frame, code $code")
                    realtimeErrorSinks.forEach { it(cause) }
                }
            }
        }
    }
}
