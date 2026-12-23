package com.tanush.bouncer.services

import android.content.Context
import android.util.Log
import androidx.work.*
import com.tanush.bouncer.data.AppJson
import com.tanush.bouncer.data.local.BouncerDatabase
import com.tanush.bouncer.data.local.dao.PlayerCacheDao
import com.tanush.bouncer.data.local.entities.PlayerCacheEntity
import com.tanush.bouncer.data.remote.AppwritePlayerProfilesClient
import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.network.PlayerProfileScraper
import com.tanush.bouncer.utils.WorkerLogger
import io.sentry.Sentry
import io.sentry.SentryLevel
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import com.tanush.bouncer.utils.sentryBreadcrumb

/**
 * WorkManager-based one-time worker that fetches and caches a single player's profile on-demand.
 * Skips if the player was cached within the last 7 days.
 */
class PlayerCacheWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val playerName = inputData.getString(KEY_PLAYER_NAME)
            ?: return Result.failure()

        sentryBreadcrumb("player_cache", "PlayerCacheWorker started for '$playerName' (attempt $runAttemptCount)")

        return try {
            cachePlayer(playerName)
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "Network timeout in PlayerCacheWorker for '$playerName'", e)
            sentryBreadcrumb(
                "player_cache",
                "Cache failed (timeout) for '$playerName': ${e.message}",
                SentryLevel.WARNING
            )
            retryOrFail()
        } catch (e: UnknownHostException) {
            Log.w(TAG, "No network in PlayerCacheWorker for '$playerName'", e)
            sentryBreadcrumb(
                "player_cache",
                "Cache failed (no network) for '$playerName': ${e.message}",
                SentryLevel.WARNING
            )
            retryOrFail()
        } catch (e: CancellationException) {
            // WorkManager stopping the run is not an unexpected error.
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in PlayerCacheWorker for '$playerName'", e)
            Sentry.captureException(e)
            Result.failure()
        }
    }

    private suspend fun cachePlayer(playerName: String): Result {
        val playerId = playerName.lowercase().replace(" ", "_")
        val db = BouncerDatabase.getInstance(context)

        val lastUpdated = db.playerCacheDao().getLastUpdated(playerId)
        val now = System.currentTimeMillis()
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000

        if (lastUpdated != null && (now - lastUpdated) < sevenDaysMs) {
            Log.d(TAG, "Skipping '$playerName' — cached ${(now - lastUpdated) / 1000 / 60 / 60} hours ago")
            sentryBreadcrumb("player_cache", "Skipped '$playerName' — cached recently")
            return Result.success()
        }

        // Check global Appwrite cache before hitting the scraper.
        val remoteProfile = AppwritePlayerProfilesClient.pullProfile(playerId)
        if (remoteProfile != null) {
            keepShared(db.playerCacheDao(), remoteProfile)
            Log.d(TAG, "Appwrite hit for '$playerName' — skipped scrape, warmed Room")
            sentryBreadcrumb("player_cache", "Appwrite cache hit for '$playerName' — skipped scrape")
            return Result.success()
        }

        val results = PlayerProfileScraper.searchPlayers(playerName)
        val firstResult = results.firstOrNull() ?: run {
            Log.d(TAG, "Player '$playerName' not found in search — skipping")
            sentryBreadcrumb("player_cache", "Player '$playerName' not found")
            return Result.success()
        }

        val profile = PlayerProfileScraper.scrapeProfile(firstResult.name) ?: run {
            Log.d(TAG, "Could not scrape profile for '$playerName'")
            sentryBreadcrumb("player_cache", "Profile scrape returned null for '$playerName'", SentryLevel.WARNING)
            return Result.success()
        }

        storeProfile(context, playerId, profile, teamName = firstResult.country)

        Log.d(TAG, "Cached player profile for '${profile.name}'")
        sentryBreadcrumb("player_cache", "Cached player '${profile.name}' successfully")

        return Result.success()
    }

    private fun retryOrFail(): Result =
        if (runAttemptCount < WORKER_MAX_RETRIES) Result.retry() else Result.failure()

    companion object {
        const val TAG = "PlayerCacheWorker"
        const val KEY_PLAYER_NAME = "player_name"

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun enqueueFor(context: Context, playerName: String) {
            val inputData = workDataOf(KEY_PLAYER_NAME to playerName)

            val request = OneTimeWorkRequestBuilder<PlayerCacheWorker>()
                .setConstraints(networkConstraints)
                .setInputData(inputData)
                .addTag(TAG)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            val playerId = playerName.lowercase().replace(" ", "_")
            WorkManager.getInstance(context).enqueueUniqueWork(
                "player_cache_$playerId",
                ExistingWorkPolicy.KEEP,
                request
            )

            WorkerLogger.enqueued("player_cache", "One-time work enqueued for '$playerName'")
        }

        /**
         * Writes a scraped profile to Room and mirrors it to the global Appwrite cache.
         *
         * The detail screen scrapes the full profile to render it, and used to enqueue this worker
         * on open as well — which, on an Appwrite miss, searched and scraped the same player a
         * second time. The screen now hands its own result here instead. Skips the write when Room
         * already holds a complete copy younger than [FRESH_MS]. A young copy with stats only is
         * filled in, in Room alone: the shared table holds stats only and has them already.
         */
        suspend fun storeProfile(
            context: Context,
            playerId: String,
            profile: PlayerProfile,
            teamName: String,
        ) {
            val dao = BouncerDatabase.getInstance(context).playerCacheDao()
            val write = profileWriteFor(dao.getById(playerId), System.currentTimeMillis())
            if (write == ProfileWrite.SKIP) return
            val entity = entityFor(playerId, profile, teamName)
            dao.upsert(entity)
            if (write == ProfileWrite.ROOM_AND_SHARED) AppwritePlayerProfilesClient.pushProfile(entity)
        }

        internal fun entityFor(playerId: String, profile: PlayerProfile, teamName: String) = PlayerCacheEntity(
            playerId = playerId,
            name = profile.name,
            country = profile.country,
            role = profile.role,
            teamName = teamName,
            statsJson = serializeStats(profile.stats),
            profileJson = AppJson.encodeToString(PlayerProfile.serializer(), profile),
        )

        fun playerIdFor(playerName: String): String = playerName.lowercase().replace(" ", "_")

        /**
         * The cache row for a player: their Cricbuzz id when the caller has one, else the name key.
         *
         * Name keys collide for two players who share a name, so a profile opened by id must not
         * read or overwrite the name-keyed row — that is how the wrong player's stats would reach
         * the right player's screen. Id-keyed rows are new rows; existing name-keyed ones stay.
         */
        fun cacheKeyFor(playerName: String, cricbuzzId: String?): String =
            cricbuzzId?.takeIf { it.isNotBlank() }?.let { CRICBUZZ_KEY_PREFIX + it } ?: playerIdFor(playerName)

        /**
         * Loads [playerName] from Room, then the shared Appwrite table, then Cricbuzz; see [loadTiered].
         *
         * The screens used to scrape Cricbuzz on every open and read neither cache, which meant a page
         * load per visit and a different answer from the one search gives. Returns the profile when
         * it was scraped, for the caller to [storeProfile]; null when a cache answered or nothing did.
         * [onSaved] is handed a Room copy past its week at once, before anything newer is looked for.
         */
        suspend fun loadProfile(
            context: Context,
            playerName: String,
            cricbuzzId: String? = null,
            fillDetails: Boolean = true,
            onSaved: ((PlayerProfile) -> Unit)? = null,
            onLoaded: (PlayerProfile) -> Unit,
        ): PlayerProfile? {
            val playerId = cacheKeyFor(playerName, cricbuzzId)
            val dao = BouncerDatabase.getInstance(context).playerCacheDao()
            val tiers = ProfileTiers(
                local = { dao.getById(playerId) },
                remote = { AppwritePlayerProfilesClient.pullProfile(playerId)?.also { keepShared(dao, it) } },
                scrape = { PlayerProfileScraper.scrapeProfile(playerName, cricbuzzId) },
            )
            return loadTiered(tiers, System.currentTimeMillis(), fillDetails, onSaved, onLoaded)
        }

        /**
         * The inverse of [serializeStats].
         *
         * Hand-written to match it field for field rather than routed through kotlinx: the stored
         * JSON is this function's own shape, rows written by older builds may be missing fields,
         * and a strict decoder would throw the whole profile away over one absent key. Every field
         * falls back to the model's own default.
         */
        internal fun deserializeStats(json: String): Map<String, FormatStats> = runCatching {
            val root = JSONObject(json)
            root.keys().asSequence().associateWith { format ->
                val o = root.getJSONObject(format)
                FormatStats(
                    matches = o.optInt("matches"),
                    innings = o.optInt("innings"),
                    runs = o.optInt("runs"),
                    highScore = o.optString("highScore", "-"),
                    average = o.optDouble("average", 0.0),
                    strikeRate = o.optDouble("strikeRate", 0.0),
                    hundreds = o.optInt("hundreds"),
                    fifties = o.optInt("fifties"),
                    fours = o.optInt("fours"),
                    sixes = o.optInt("sixes"),
                    wickets = o.optInt("wickets"),
                    bowlingAverage = o.optDouble("bowlingAverage", 0.0),
                    economy = o.optDouble("economy", 0.0),
                    bestBowling = o.optString("bestBowling", "-"),
                    fiveWickets = o.optInt("fiveWickets"),
                    catches = o.optInt("catches"),
                )
            }
        }.getOrDefault(emptyMap())

        internal const val FRESH_MS = 7L * 24 * 60 * 60 * 1000

        private fun serializeStats(stats: Map<String, com.tanush.bouncer.models.FormatStats>): String {
            val root = JSONObject()
            for ((format, fs) in stats) {
                val obj = JSONObject()
                obj.put("matches", fs.matches)
                obj.put("innings", fs.innings)
                obj.put("runs", fs.runs)
                obj.put("highScore", fs.highScore)
                obj.put("average", fs.average)
                obj.put("strikeRate", fs.strikeRate)
                obj.put("hundreds", fs.hundreds)
                obj.put("fifties", fs.fifties)
                obj.put("fours", fs.fours)
                obj.put("sixes", fs.sixes)
                obj.put("wickets", fs.wickets)
                obj.put("bowlingAverage", fs.bowlingAverage)
                obj.put("economy", fs.economy)
                obj.put("bestBowling", fs.bestBowling)
                obj.put("fiveWickets", fs.fiveWickets)
                obj.put("catches", fs.catches)
                root.put(format, obj)
            }
            return root.toString()
        }
    }
}

/** The places a profile can come from, in the order [loadTiered] asks them. */
internal class ProfileTiers(
    val local: suspend () -> PlayerCacheEntity?,
    val remote: suspend () -> PlayerCacheEntity?,
    val scrape: suspend () -> PlayerProfile?,
)

/** What [PlayerCacheWorker.storeProfile] writes over an existing row. */
internal enum class ProfileWrite { SKIP, ROOM_ONLY, ROOM_AND_SHARED }

/** A cached profile; [complete] when it carries everything a scrape does, not the stats alone. */
internal class CachedProfile(val profile: PlayerProfile, val complete: Boolean)

/**
 * Hands [onLoaded] the best profile the tiers have, and returns it when it was scraped.
 *
 * - A fresh Room row, else the shared row, is shown at once.
 * - With [fillDetails], one that holds stats only is then filled in by one scrape, so [onLoaded] runs a
 *   second time. A scrape that fails or comes back without figures leaves the shown profile alone.
 * - With neither, the scrape is shown; if it fails too, the Room row is, however old it is.
 * - With [onSaved], an old Room row goes there first instead, and [onLoaded] runs only for something
 *   newer. A profile opened before then shows at once, and the caller knows when it was not renewed.
 */
internal suspend fun loadTiered(
    tiers: ProfileTiers,
    nowMs: Long,
    fillDetails: Boolean,
    onSaved: ((PlayerProfile) -> Unit)? = null,
    onLoaded: (PlayerProfile) -> Unit,
): PlayerProfile? {
    val local = tiers.local()
    val saved = local?.let(::cachedProfileOf)
    val cached = if (isFresh(local, nowMs)) {
        saved
    } else {
        saved?.let { onSaved?.invoke(it.profile) }
        sharedProfile(tiers, saved)
    }
    if (cached != null) {
        onLoaded(cached.profile)
        if (cached.complete || !fillDetails) return null
    }
    val scraped = scrapeOver(tiers, cached ?: saved)
    // The old row is the last resort, unless the caller has it already.
    val unshown = saved?.profile?.takeIf { cached == null && onSaved == null }
    (scraped ?: unshown)?.let(onLoaded)
    return scraped
}

/** A scrape worth showing over [known]: one without figures only when there is nothing better. */
private suspend fun scrapeOver(tiers: ProfileTiers, known: CachedProfile?): PlayerProfile? =
    tiers.scrape()?.takeIf { it.stats.isNotEmpty() || known == null }

/** The shared row's figures. It has nothing else, so an old full copy on the device supplies the rest. */
private suspend fun sharedProfile(tiers: ProfileTiers, saved: CachedProfile?): CachedProfile? {
    val shared = tiers.remote()?.let(::cachedProfileOf) ?: return null
    val full = saved?.takeIf { it.complete }?.profile ?: return shared
    return CachedProfile(full.copy(stats = shared.profile.stats), complete = false)
}

/** A complete young row is kept, a young stats-only one is filled in, anything else is written everywhere. */
internal fun profileWriteFor(existing: PlayerCacheEntity?, nowMs: Long): ProfileWrite = when {
    existing == null || !isFresh(existing, nowMs) -> ProfileWrite.ROOM_AND_SHARED
    cachedProfileOf(existing)?.complete == true -> ProfileWrite.SKIP
    else -> ProfileWrite.ROOM_ONLY
}

/** Saves a shared row, but never over a full local copy: it holds stats only, and would erase the bio. */
internal suspend fun keepShared(dao: PlayerCacheDao, shared: PlayerCacheEntity) {
    if (dao.getById(shared.playerId)?.profileJson == null) dao.upsert(shared)
}

private fun isFresh(entity: PlayerCacheEntity?, nowMs: Long): Boolean =
    entity != null && nowMs - entity.lastUpdated < PlayerCacheWorker.FRESH_MS

/**
 * The profile in [entity]: all of it when `profileJson` is there and readable, else the stats columns.
 * Null when it has no figures: a name with none is worse than a scrape, so it is not offered as one.
 */
internal fun cachedProfileOf(entity: PlayerCacheEntity): CachedProfile? {
    val full = entity.profileJson?.let(::decodeProfile)
    if (full != null) return CachedProfile(full, complete = true).takeIf { full.stats.isNotEmpty() }
    val stats = PlayerCacheWorker.deserializeStats(entity.statsJson)
    if (stats.isEmpty()) return null
    val profile = PlayerProfile(
        id = plainIdOf(entity.playerId),
        name = entity.name,
        country = entity.country,
        role = entity.role,
        teams = listOf(entity.teamName).filter { it.isNotBlank() },
        stats = stats,
    )
    return CachedProfile(profile, complete = false)
}

/** The Cricbuzz id in a `cb_1413` key; a name key ("virat_kohli") holds none and stays as it is. */
private fun plainIdOf(playerId: String): String = cricbuzzIdIn(playerId) ?: playerId

/** The Cricbuzz id a cache key holds, or null for a name key. */
internal fun cricbuzzIdIn(playerId: String): String? =
    playerId.removePrefix(CRICBUZZ_KEY_PREFIX).takeIf { id -> id.isNotEmpty() && id.all(Char::isDigit) }

private fun decodeProfile(json: String): PlayerProfile? = try {
    AppJson.decodeFromString(PlayerProfile.serializer(), json)
} catch (e: IllegalArgumentException) {
    // An unreadable row still has its stats columns, and counts as incomplete, so a scrape replaces it.
    Sentry.captureException(e)
    null
}

private const val CRICBUZZ_KEY_PREFIX = "cb_"
