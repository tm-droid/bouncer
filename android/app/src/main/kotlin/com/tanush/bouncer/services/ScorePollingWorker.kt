package com.tanush.bouncer.services

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import androidx.work.*
import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.CricketRepository
import com.tanush.bouncer.managers.MatchSubscriptionManager
import com.tanush.bouncer.network.models.SanwebMatchSummary
import com.tanush.bouncer.ui.widgets.WidgetUpdateWorker
import com.tanush.bouncer.utils.PrefsRegistry
import com.tanush.bouncer.utils.WorkerLogger
import com.tanush.bouncer.utils.sentryBreadcrumb
import io.sentry.Sentry
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Keeps a placed widget current while a match the user follows is live.
 *
 * It polls only while something is followed (the 30-minute run is scheduled only then, see
 * [syncPeriodicWork]) and a widget is placed: the poll's only effect is a widget refresh, so with no
 * widget it is skipped before any network. While a followed match is live it chains a 5-minute
 * follow-up, capped at [MAX_LIVE_FOLLOWUPS] per stretch of that match being live.
 *
 * It no longer posts notifications: match alerts are pushed by the server to each match's topic
 * (see BouncerFirebaseMessagingService), and the Live Update card has its own Realtime feed.
 */
class ScorePollingWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        sentryBreadcrumb("score_polling", "ScorePollingWorker started (attempt ${runAttemptCount})")

        // Initialised here because a worker can cold-start the process, and BouncerApp initialises
        // the manager on a background dispatcher — reading before that finishes sees an empty set.
        MatchSubscriptionManager.initialize(context)
        val followed = MatchSubscriptionManager.subscriptions.value
        if (followed.isEmpty()) {
            Log.d(TAG, "No subscriptions — skipping poll")
            WorkerLogger.enqueued("score_polling", "Skipped — no active subscriptions")
            endFollowUps()
            return Result.success()
        }
        // The poll exists to refresh a widget; with none placed it would download the live list
        // and throw it away.
        if (!WidgetUpdateWorker.hasAnyWidget(context)) {
            Log.d(TAG, "No widget placed — skipping poll")
            WorkerLogger.enqueued("score_polling", "Skipped — no widget placed")
            endFollowUps()
            return Result.success()
        }

        return try {
            when (val response = CricketRepository.getMatches("live")) {
                is AppResult.Success -> onPollSuccess(followed, response.data.matches)
                is AppResult.Error -> {
                    Log.e(TAG, "Poll failed", response.exception)
                    // Breadcrumb only. CricketRepository captured this exception already, tagged
                    // with the reason the storage read failed; capturing it again here is an
                    // untagged copy in the same Sentry issue (ANDROID-4H).
                    sentryBreadcrumb("score_polling", "Poll failed: ${response.exception.message}", SentryLevel.ERROR)
                    retryOrFail()
                }
                is AppResult.Loading -> retryOrFail()
            }
        } catch (e: CancellationException) {
            // Normal WorkManager lifecycle cancellation — not an error, re-throw immediately.
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in ScorePollingWorker", e)
            Sentry.captureException(e)
            retryOrFail()
        }
    }

    private fun onPollSuccess(followed: Set<String>, live: List<SanwebMatchSummary>): Result {
        val followedLive = followedLiveIds(followed, live)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Synchronized so an expedited run and a periodic one overlapping cannot both read the same
        // count and both chain.
        val (before, decision) = synchronized(ScorePollingWorker::class.java) {
            val state = readFollowUpState(prefs)
            val decision = followUpDecision(followedLive, state, MAX_LIVE_FOLLOWUPS)
            writeFollowUpState(prefs, decision.next)
            state to decision
        }

        // While a followed match is live, and once more when it has just ended so the widget
        // shows the result rather than the last score.
        if (followedLive.isNotEmpty() || before.count > 0) WidgetUpdateWorker.triggerImmediateUpdate(context)
        if (decision.chain) {
            enqueueLiveFollowUp(context)
        } else if (followedLive.isNotEmpty()) {
            Log.w(TAG, "Live follow-up cap reached ($MAX_LIVE_FOLLOWUPS); back to the 30-minute poll")
        }

        sentryBreadcrumb("score_polling", "Poll succeeded – ${followedLive.size} followed match(es) live")
        return Result.success(workDataOf("followed_live_count" to followedLive.size))
    }

    /** A followed match no longer live, or nothing followed: the next live stretch starts afresh. */
    private fun endFollowUps() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(ScorePollingWorker::class.java) { writeFollowUpState(prefs, FollowUpState.NONE) }
    }

    private fun retryOrFail(): Result =
        if (runAttemptCount < WORKER_MAX_RETRIES) Result.retry() else Result.failure()

    companion object {
        const val TAG = "ScorePollingWorker"

        private const val UNIQUE_WORK_NAME = "score_polling_periodic"
        private const val ONE_TIME_WORK_TAG = "score_polling_once"
        private val PREFS_NAME = PrefsRegistry.PREFS_SCORE_POLLING
        private const val MAX_LIVE_FOLLOWUPS = 12 // 12 × 5 min = 1 hour cap
        private val KEY_FOLLOWUP_COUNT = PrefsRegistry.ScorePolling.FOLLOWUP_COUNT
        private val KEY_FOLLOWUP_MATCH_IDS = PrefsRegistry.ScorePolling.FOLLOWUP_MATCH_IDS

        // Written by every poll until this worker stopped recording what nothing read.
        private val RETIRED_KEYS = listOf("live_match_count", "last_poll_epoch")

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /**
         * Schedule a periodic poll every 30 minutes while a match is followed.
         * Uses [ExistingPeriodicWorkPolicy.KEEP] so duplicate enqueues are no-ops.
         */
        fun enqueuePeriodicWork(context: Context) {
            val request = PeriodicWorkRequestBuilder<ScorePollingWorker>(
                30, TimeUnit.MINUTES
            ).setConstraints(networkConstraints)
                .addTag(TAG)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )

            WorkerLogger.enqueued("score_polling", "Periodic work enqueued (30 min fallback)")
        }

        /**
         * Keeps the 30-minute poll scheduled only while a match is followed. With nothing
         * followed, [doWork] returns at once, but WorkManager has already cold-started the whole
         * process (BouncerApp.onCreate, Sentry, Appwrite) to run it: every 30 minutes, on every
         * install, for nothing.
         */
        fun syncPeriodicWork(context: Context, anyFollowed: Boolean) {
            if (anyFollowed) {
                enqueuePeriodicWork(context)
            } else {
                WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }

        /**
         * Schedule a 5-minute one-time follow-up poll while a live match is active.
         * Uses REPLACE so multiple rapid successes don't stack requests.
         */
        fun enqueueLiveFollowUp(context: Context) {
            val request = OneTimeWorkRequestBuilder<ScorePollingWorker>()
                .setConstraints(networkConstraints)
                .addTag(TAG)
                .setInitialDelay(5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "score_polling_live_followup",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        private fun readFollowUpState(prefs: SharedPreferences): FollowUpState = FollowUpState(
            count = prefs.getInt(KEY_FOLLOWUP_COUNT, 0),
            matchIds = prefs.getStringSet(KEY_FOLLOWUP_MATCH_IDS, null)?.toSet().orEmpty(),
        )

        private fun writeFollowUpState(prefs: SharedPreferences, state: FollowUpState) {
            prefs.edit {
                RETIRED_KEYS.forEach { remove(it) }
                if (state == FollowUpState.NONE) {
                    remove(KEY_FOLLOWUP_COUNT)
                    remove(KEY_FOLLOWUP_MATCH_IDS)
                } else {
                    putInt(KEY_FOLLOWUP_COUNT, state.count)
                    putStringSet(KEY_FOLLOWUP_MATCH_IDS, state.matchIds)
                }
            }
        }

        /**
         * Cancel all score-polling work.
         */
        fun cancelAll(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
            WorkManager.getInstance(context).cancelUniqueWork("score_polling_live_followup")
            WorkManager.getInstance(context).cancelAllWorkByTag(ONE_TIME_WORK_TAG)
            Log.d(TAG, "All score polling work cancelled")
        }
    }
}

/** The 5-minute follow-up chain's progress: polls run so far, for which followed live matches. */
internal data class FollowUpState(val count: Int, val matchIds: Set<String>) {
    companion object {
        val NONE = FollowUpState(0, emptySet())
    }
}

internal data class FollowUpDecision(val chain: Boolean, val next: FollowUpState)

/** The followed matches that are in the server's live list. */
internal fun followedLiveIds(followed: Set<String>, live: List<SanwebMatchSummary>): Set<String> =
    live.mapTo(mutableSetOf()) { it.id }.apply { retainAll(followed) }

/**
 * Whether to chain another 5-minute poll, and the state to keep.
 *
 * It used to count while ANY match in the world was live, and at the cap it deleted the counter,
 * which reset it: the next 30-minute poll started another hour, so following one match meant a
 * poll every five minutes for most of every day in season. Now the count belongs to the followed
 * matches that are live. It holds at the cap for as long as they stay live, starts over only when
 * a followed match that was not live at the last poll comes in, and clears when none is live.
 */
internal fun followUpDecision(followedLive: Set<String>, state: FollowUpState, cap: Int): FollowUpDecision {
    if (followedLive.isEmpty()) return FollowUpDecision(chain = false, next = FollowUpState.NONE)
    val count = if (state.matchIds.containsAll(followedLive)) state.count else 0
    return if (count < cap) {
        FollowUpDecision(chain = true, next = FollowUpState(count + 1, followedLive))
    } else {
        FollowUpDecision(chain = false, next = FollowUpState(count, followedLive))
    }
}
