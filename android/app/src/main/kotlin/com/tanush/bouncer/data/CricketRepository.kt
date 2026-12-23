package com.tanush.bouncer.data

import com.tanush.bouncer.data.AppJson
import android.content.Context
import android.util.Log
import com.tanush.bouncer.data.local.BouncerDatabase
import com.tanush.bouncer.data.local.entities.MatchEntity
import com.tanush.bouncer.data.remote.AppwriteClient
import com.tanush.bouncer.data.remote.AppwriteReadGuard
import com.tanush.bouncer.network.models.SanwebMatchesListResponse
import io.sentry.Sentry
import io.sentry.SentryLogLevel
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import com.tanush.bouncer.utils.sentryBreadcrumb

object CricketRepository {
    private const val TAG = "CricketRepository"

    /** Storage read failed before any specific cause could be established. */
    private const val REASON_UNKNOWN = "unknown"
    private const val MILLIS_PER_SECOND = 1000L

    private val matchesCache = MatchesResponseCache.shared
    private val matchesSingleFlight = SingleFlight<String, AppResult<SanwebMatchesListResponse>>()

    /**
     * Cache-first, then single-flight, then network.
     *
     * The memory check has to come before the download: the Appwrite Storage path used to fetch the
     * whole payload and only then test its embedded `fetchedAt` stamp, so a stale file still cost
     * full bandwidth. The widgets, fixture follow-ups and ScorePollingWorker funnel through here;
     * Home's Live list reads [getPublishedMatches], which needs the file's write time.
     */
    suspend fun getMatches(type: String): AppResult<SanwebMatchesListResponse> {
        matchesCache.get(type)?.let { return AppResult.Success(it) }
        return matchesSingleFlight.run(type) { fetchMatches(type) }
    }

    private suspend fun fetchMatches(type: String): AppResult<SanwebMatchesListResponse> {
        // Re-check under the single-flight: a concurrent caller may have populated the cache while
        // this call was queued behind the lock.
        matchesCache.get(type)?.let { return AppResult.Success(it) }
        sentryBreadcrumb("network.api", "Fetching matches", data = mapOf("type" to type))

        val read = readMatchesFromStorage(type, CacheConfig.matchStorageMaxAgeMs(type))
        val stored = (read as? StorageRead.Ok)?.value
            ?: return AppResult.Error(reportStorageFailure(type, read))

        recordStorageSuccess(type, stored)
        return AppResult.Success(stored.value)
    }

    /**
     * A `{type}-matches` file together with the time the server wrote it.
     *
     * [fetchedAtMs] is the server's own clock (`fetchedAt` in the file), so a caller can tell a
     * list the server stopped refreshing from a fresh one; [getMatches] hides that by design.
     */
    class PublishedMatches(val response: SanwebMatchesListResponse, val fetchedAtMs: Long)

    /**
     * The published list for Home: bypasses the memory cache, whose entries carry no write time,
     * and bounds the HTTP cache by [httpMaxAgeSeconds] so a once-a-minute poll sees each new file.
     *
     * Null when the file could not be read. The reasons that nothing else reports are reported here
     * exactly as [getMatches] reports them; the caller decides what to fall back to.
     */
    suspend fun getPublishedMatches(type: String, httpMaxAgeSeconds: Int): PublishedMatches? {
        val read = readMatchesFromStorage(type, httpMaxAgeSeconds * MILLIS_PER_SECOND)
        val stored = (read as? StorageRead.Ok)?.value
        if (stored == null) {
            reportStorageFailure(type, read)
            return null
        }
        recordStorageSuccess(type, stored)
        return PublishedMatches(stored.value, stored.fetchedAtMs)
    }

    private fun reportStorageFailure(type: String, read: StorageRead): AppException {
        // UnknownException rather than NetworkException: `downloadFile` also returns null when
        // the read guard is latched on a 402, and telling the user to check their connection
        // would be a confident wrong answer.
        val error = AppException.UnknownException(
            "No match list available from Appwrite Storage for $type"
        )
        val reason = (read as? StorageRead.Failed)?.reason ?: REASON_UNKNOWN
        Log.e(TAG, "Error fetching matches for type: $type ($reason)", error)
        sentryBreadcrumb(
            "network.api",
            "Error fetching matches",
            SentryLevel.ERROR,
            mapOf("type" to type, "error" to error.message, "reason" to reason)
        )
        // The five ways this can fail — uninitialised SDK, unconfigured endpoint, a latched
        // BANDWIDTH guard, a missing file, unparseable JSON — reach the user as the same empty
        // screen, and used to reach Sentry as the same single message. Only the tag separates
        // "we are rate-limiting ourselves" from "the server never wrote the file".
        //
        // Only the reasons nothing else reports. `download_failed` was already captured by
        // `AppwriteClient.downloadFile` (or was the device being offline), and a breaker or
        // rate cap is reported by `AppwriteReadGuard` when it trips — so capturing those here
        // turned one condition into an event per poll (ANDROID-4H).
        if (reason == "client_not_ready" || reason.startsWith("parse_")) {
            Sentry.withScope { scope ->
                scope.setTag("storage_read_reason", reason)
                scope.setTag("matches_type", type)
                Sentry.captureException(error)
            }
        }
        Sentry.metrics().count("repository.getMatches.error", 1.0)
        return error
    }

    private fun recordStorageSuccess(type: String, stored: StoredMatches) {
        Sentry.metrics().gauge("repository.matches.count", stored.value.matches.size.toDouble())
        Sentry.metrics().count("repository.getMatches.success", 1.0)
        Sentry.logger().log(SentryLogLevel.INFO, "Repository getMatches success for %s", type)

        // A file past its freshness window is served rather than discarded, but deliberately not
        // cached: the next call retries the download instead of being answered from memory with the
        // same stale payload. This replaced a fallback to a separately-hosted scraper API — which
        // was reached on every late cron run, not only during an outage, and which duplicated data
        // Appwrite already had.
        if (stored.isFresh) {
            matchesCache.put(type, stored.value)
        } else {
            sentryBreadcrumb(
                "network.api",
                "Serving stale match list",
                SentryLevel.WARNING,
                mapOf("type" to type, "ageMs" to stored.ageMs),
            )
        }
    }

    private class StoredMatches(
        val value: SanwebMatchesListResponse,
        val fetchedAtMs: Long,
        val ageMs: Long,
        val isFresh: Boolean,
    )

    /** A read that failed carries why: a bare null cannot distinguish five unrelated causes. */
    private sealed interface StorageRead {
        data class Ok(val value: StoredMatches) : StorageRead
        data class Failed(val reason: String) : StorageRead
    }

    /**
     * [httpMaxAgeMs] bounds the HTTP cache. [getMatches] passes the same age this method then
     * reports freshness on, so a body that would only be judged stale is not re-downloaded.
     */
    private suspend fun readMatchesFromStorage(type: String, httpMaxAgeMs: Long): StorageRead {
        return try {
            val fileId = "$type-matches"
            val maxAgeMs = CacheConfig.matchStorageMaxAgeMs(type)
            val maxAgeSeconds = (httpMaxAgeMs / MILLIS_PER_SECOND).toInt()
            val bytes = AppwriteClient.downloadFile("cricket-stats", fileId, maxAgeSeconds)
                ?: return StorageRead.Failed(downloadFailureReason())
            val json = org.json.JSONObject(String(bytes))
            val fetchedAt = json.getLong("fetchedAt")
            val ageMs = System.currentTimeMillis() - fetchedAt
            val dataJson = json.getJSONObject("data").toString()
            StorageRead.Ok(
                StoredMatches(
                    value = AppJson.decodeFromString<SanwebMatchesListResponse>(dataJson),
                    fetchedAtMs = fetchedAt,
                    ageMs = ageMs,
                    isFresh = ageMs <= maxAgeMs,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "readMatchesFromStorage failed for $type", e)
            StorageRead.Failed("parse_${e.javaClass.simpleName}")
        }
    }

    /**
     * Why [AppwriteClient.downloadFile] answered null. Read after the fact and with
     * [AppwriteReadGuard.peek], which counts nothing — asking must not itself consume budget.
     */
    private fun downloadFailureReason(): String {
        if (!AppwriteClient.isReady) return "client_not_ready"
        return when (AppwriteReadGuard.peek(AppwriteReadGuard.Quota.BANDWIDTH)) {
            AppwriteReadGuard.BlockReason.BREAKER_OPEN -> "bandwidth_breaker_open"
            AppwriteReadGuard.BlockReason.RATE_CAPPED -> "bandwidth_rate_capped"
            null -> "download_failed"
        }
    }

    fun observeCachedMatches(context: Context): Flow<List<MatchEntity>> {
        val db = BouncerDatabase.getInstance(context)
        return db.matchDao().getAllMatches()
    }

    suspend fun cacheMatch(context: Context, entity: MatchEntity) {
        try {
            val db = BouncerDatabase.getInstance(context)
            db.matchDao().upsertMatch(entity)
        } catch (e: Exception) {
            Sentry.captureException(e)
        }
    }

    suspend fun purgeStaleCache(context: Context) {
        try {
            val db = BouncerDatabase.getInstance(context)
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            db.matchDao().deleteOlderThan(cutoff)
        } catch (e: Exception) {
            Sentry.captureException(e)
        }
    }
}
