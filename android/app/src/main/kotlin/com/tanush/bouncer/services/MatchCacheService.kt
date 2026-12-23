package com.tanush.bouncer.services

import com.tanush.bouncer.data.AppJson
import android.content.Context
import android.util.Log
import com.tanush.bouncer.data.cache.MemoryFifoCache
import com.tanush.bouncer.models.CricketMatch
import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Date

/**
 * Thread-safe cache service for cricket matches
 * Mirrors the iOS MatchCacheService implementation
 * 
 * Provides two layers of caching:
 * 1. In-memory TTL-based cache for fast access during active sessions
 * 2. Persistent disk cache for offline support between app launches
 */
object MatchCacheService {
    /**
     * The status keys every tier of this cache is addressed by.
     *
     * They are exported because they are not free-form: `getMatches`, `getOfflineMatches` and
     * `getCacheExpirationInterval` all key on the exact string, so a caller that writes its own
     * literal gets a permanent, silent miss. `LiveUpdateSources` used `"live"` against this
     * service's `"Live"` and therefore never resolved a cached match on any device — which cost the
     * Live Update its series name, its team crest and its format at once.
     */
    const val LIVE = "Live"
    const val UPCOMING = "Upcoming"
    const val RECENT = "Recent"

    private const val TAG = "MatchCacheService"
    private const val DISK_PREF_NAME = "match_cache_disk"
    const val DISK_CACHE_MAX_AGE_MS = 3_600_000L // 1 hour for offline data

    /**
     * How old a saved list may be and still open the app. Past an hour it is shown under a line saying
     * when it was saved (`LiveActivityViewModel.savedLists`): a first launch of the day used to
     * throw it away and show a skeleton until Cricbuzz's page had been downloaded and parsed.
     */
    const val LAUNCH_SEED_MAX_AGE_MS = 24 * 3_600_000L
    // Deliberately outside DISK_CACHE_MAX_AGE_MS: fixtures stay valid until they start, and each
    // entry's own start time is what expires it. See [lastKnownUpcoming].
    private const val LAST_KNOWN_UPCOMING_KEY = "matches_upcoming_last_known"
    
    private val mutex = Mutex()
    // Shared in-memory tier scaffolding (lock + eviction). The per-status TTL lives in the
    // cache itself; this service never computes entry age, so there is no second clock to
    // get wrong.
    private val cache = MemoryFifoCache<String, List<CricketMatch>>(
        maxSize = 16,
        ttlResolver = { status -> getCacheExpirationInterval(status) },
    )
    private var diskPrefs: android.content.SharedPreferences? = null
    // Last list written per status. Read and written only under [mutex].
    private val lastPersisted = mutableMapOf<String, List<CricketMatch>>()

    /**
     * Initialize disk persistence for offline support.
     * Call this once during Application.onCreate or BouncerActivity.onCreate.
     */
    fun initDiskCache(context: Context) {
        try {
            diskPrefs = context.getSharedPreferences(DISK_PREF_NAME, Context.MODE_PRIVATE)
            Log.d(TAG, "Disk cache initialized")
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * Get cached matches for a specific status if cache is still valid.
     * Falls back to disk cache if memory cache is expired.
     */
    suspend fun getMatches(status: String): List<CricketMatch>? = mutex.withLock {
        try {
            Sentry.addBreadcrumb(Breadcrumb().apply {
                category = "service.cache"
                message = "Getting cached matches"
                level = SentryLevel.INFO
                setData("status", status)
            })
            
            // Try memory cache first
            val cached = cache.get(status)
            if (cached != null) {
                Log.d(TAG, "Using memory-cached data for $status")
                return@withLock cached
            }

            Log.d(TAG, "Memory cache expired or missing for $status")
            return@withLock null
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * Get offline cached data when network is unavailable.
     * Returns stale data from disk if available, up to [maxAgeMs] old (1 hour unless the caller labels
     * it with its age). A list older than that hour leaves out fixtures that have started since.
     *
     * The copy in memory is as old as the last write, and outlives the screen when the process does: a
     * caller asking past the hour has it judged by the same rules as the one on disk.
     */
    suspend fun getOfflineMatches(
        status: String,
        maxAgeMs: Long = DISK_CACHE_MAX_AGE_MS,
    ): List<CricketMatch>? = mutex.withLock {
        try {
            Sentry.addBreadcrumb(Breadcrumb().apply {
                category = "service.cache"
                message = "Getting offline cached matches"
                level = SentryLevel.INFO
                setData("status", status)
            })
            
            // First try memory cache regardless of TTL
            val memoryCached = cache.peek(status)
            if (memoryCached != null) {
                Log.d(TAG, "Using stale memory cache for offline: $status")
                val savedAt = savedAtMs(listOf(status))
                if (maxAgeMs <= DISK_CACHE_MAX_AGE_MS || savedAt == null) return@withLock memoryCached
                return@withLock usableAt(memoryCached, status, Date().time - savedAt, maxAgeMs)
            }
        
            // Fall back to disk cache
            // Off the caller's thread: a cold start asks for three lists from Main, and the first
            // read also parses the whole preference file.
            return@withLock withContext(Dispatchers.Default) { loadFromDisk(status, maxAgeMs) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * Update cache with new matches for a specific status
     */
    suspend fun updateCache(matches: List<CricketMatch>, status: String) = mutex.withLock {
        try {
            Sentry.addBreadcrumb(Breadcrumb().apply {
                category = "service.cache"
                message = "Updating match cache"
                level = SentryLevel.INFO
                setData("status", status)
                setData("matchCount", matches.size)
            })
            
            Log.d(TAG, "Updating cache for $status with ${matches.size} matches")
            cache.put(status, matches)
        
            // Persist to disk for offline access. Off the caller's thread: the Live tab calls this
            // from viewModelScope (Main) on every list poll, and encoding the list is the cost.
            withContext(Dispatchers.Default) { saveToDisk(status, matches) }
        } catch (e: CancellationException) {
            // The poll that called this was cancelled (the Live tab left, the app backgrounded):
            // not a cache failure, and it reached Sentry on every such poll.
            throw e
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * Clear all cached data
     */
    suspend fun clearCache() = mutex.withLock {
        try {
            Sentry.addBreadcrumb(Breadcrumb().apply {
                category = "service.cache"
                message = "Clearing all match cache"
                level = SentryLevel.INFO
                setData("cacheSize", cache.size())
            })

            Log.d(TAG, "Clearing all cached data")
            cache.clear()
            diskPrefs?.edit()?.clear()?.apply()
            lastPersisted.clear()
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * Check if cache is still valid for a specific status (suspend version)
     */
    suspend fun isCacheValid(status: String): Boolean = mutex.withLock {
        try {
            return@withLock cache.isValid(status)
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * The last non-empty Upcoming list this device saw, minus every fixture that has started.
     *
     * Cricbuzz's Upcoming page is sometimes genuinely empty — it shows "Nothing to show" while
     * fixtures exist — and the `upcoming-matches` Storage file cannot stand in: it is overwritten with
     * the same empty list and its entries carry no start time. Empty on a fresh install.
     */
    suspend fun lastKnownUpcoming(nowMs: Long = System.currentTimeMillis()): List<CricketMatch> = mutex.withLock {
        val json = diskPrefs?.getString(LAST_KNOWN_UPCOMING_KEY, null) ?: return@withLock emptyList()
        upcomingStillAhead(json, nowMs) ?: run {
            Log.w(TAG, "Unreadable last-known Upcoming list")
            Sentry.captureMessage("match_cache: unreadable last-known Upcoming list", SentryLevel.WARNING)
            emptyList()
        }
    }

    /** When the newest of [statuses] was last written to disk, i.e. the last successful fetch. */
    fun savedAtMs(statuses: List<String>): Long? =
        statuses.maxOfOrNull { diskPrefs?.getLong("timestamp_$it", 0L) ?: 0L }?.takeIf { it > 0L }

    // ── Disk persistence helpers ──
    
    private fun saveToDisk(status: String, matches: List<CricketMatch>) {
        try {
            val prefs = diskPrefs ?: return
            val editor = prefs.edit().putLong("timestamp_$status", Date().time)
            // Most polls return the list unchanged. The timestamp must still move (loadFromDisk
            // judges freshness by it), but re-encoding and rewriting an identical blob is waste.
            if (lastPersisted[status] != matches) {
                val json = AppJson.encodeToString(matches)
                editor.putString("matches_$status", json)
                if (status == UPCOMING && matches.isNotEmpty()) editor.putString(LAST_KNOWN_UPCOMING_KEY, json)
                lastPersisted[status] = matches
            }
            editor.apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist matches to disk for $status", e)
            Sentry.captureException(e)
        }
    }
    
    private fun loadFromDisk(status: String, maxAgeMs: Long): List<CricketMatch>? {
        try {
            val prefs = diskPrefs ?: return null
            val timestamp = prefs.getLong("timestamp_$status", 0L)
            val age = Date().time - timestamp
            
            if (age > maxAgeMs) {
                Log.d(TAG, "Disk cache too old for $status (age: ${age}ms)")
                return null
            }
            
            val json = prefs.getString("matches_$status", null) ?: return null
            val saved: List<CricketMatch> = AppJson.decodeFromString(json)
            val matches = usableAt(saved, status, age, maxAgeMs)
            Log.d(TAG, "Loaded ${matches?.size} matches from disk cache for $status")
            return matches
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load disk cache for $status", e)
            Sentry.captureException(e)
            return null
        }
    }
}

/** What may be shown of a list saved [ageMs] ago: none past [maxAgeMs], and past an hour no fixture that has started. */
private fun usableAt(matches: List<CricketMatch>, status: String, ageMs: Long, maxAgeMs: Long): List<CricketMatch>? =
    when {
        ageMs > maxAgeMs -> null
        ageMs > MatchCacheService.DISK_CACHE_MAX_AGE_MS && status == MatchCacheService.UPCOMING ->
            matches.filterNot { hasStarted(it, Date().time) }
        else -> matches
    }

/** Whether a saved fixture's start has passed. One with no start time is kept: nothing says it has begun. */
private fun hasStarted(match: CricketMatch, nowMs: Long): Boolean = match.startDateMs?.let { it <= nowMs } == true

/**
 * Fixtures from a stored Upcoming list that start after [nowMs], or null when [json] cannot be read.
 * A fixture with no start time is dropped: nothing could ever expire it.
 */
internal fun upcomingStillAhead(json: String, nowMs: Long): List<CricketMatch>? =
    runCatching { AppJson.decodeFromString<List<CricketMatch>>(json) }
        .getOrNull()
        ?.filter { match -> match.startDateMs?.let { it > nowMs } == true }

/**
 * Per-status TTL for the in-memory tier.
 *
 * The Live value is deliberately equal to `LiveActivityViewModel.LIVE_POLL_INTERVAL_MS`, which
 * means `get("Live")` essentially never hits for the poll loop itself: by the time it asks again,
 * the entry has just expired. That is the intended behaviour and not a dead tier — a score one
 * poll old is not worth serving. Readers outside the loop (the Live Update card's
 * sources, the widget) get the list the loop last stored while it is current. What this tier is
 * mostly for is the offline/stale path, which reads through `peek()` and ignores TTL entirely.
 *
 * If the poll interval changes, this changes with it: the two are one decision.
 */
private fun getCacheExpirationInterval(status: String): Long {
    try {
        return when (status) {
            MatchCacheService.LIVE -> 30_000L // matches the Live poll interval; see the KDoc above
            // Upcoming and Recent matches cache expires after 60 seconds
            MatchCacheService.UPCOMING, MatchCacheService.RECENT -> 60_000L
            else -> 30_000L // Default fallback
        }
    } catch (e: Exception) {
        Sentry.captureException(e)
        throw e
    }
}
