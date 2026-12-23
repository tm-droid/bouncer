package com.tanush.bouncer.utils

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.tanush.bouncer.managers.FollowFixture
import io.sentry.Breadcrumb
import io.sentry.Sentry

/** What setting a match reminder did. */
enum class MatchReminderResult {
    /** An alarm is set and the reminder is listed under Notifications › Reminders. */
    SCHEDULED,

    /** The match has no start time yet; the reminder is set once a match list gives it one. */
    PENDING,

    /** The chosen time is already behind us. */
    TOO_LATE,
    FAILED,
}

/** What to do with a reminder kept for a match that had no start time when it was asked for. */
sealed interface PendingReminderStep {
    data object Wait : PendingReminderStep
    data object Drop : PendingReminderStep
    data class Schedule(val minutesBefore: Int) : PendingReminderStep
}

private const val MS_PER_MINUTE = 60_000L

/**
 * [fixture] is the match as a list shows it now, or null when no loaded list has it. A start time
 * that arrives too late for the chosen offset still gets a reminder, at the start, rather than none.
 */
internal fun pendingReminderStep(minutesBefore: Int, fixture: FollowFixture?, nowMs: Long): PendingReminderStep {
    val startMs = fixture?.startMs
    return when {
        fixture == null -> PendingReminderStep.Wait
        fixture.started || fixture.finished -> PendingReminderStep.Drop
        startMs == null || startMs <= nowMs -> PendingReminderStep.Wait
        startMs - minutesBefore * MS_PER_MINUTE > nowMs -> PendingReminderStep.Schedule(minutesBefore)
        else -> PendingReminderStep.Schedule(0)
    }
}

/** The alarm id of a match reminder; one per match and offset, so setting it again replaces it. */
internal fun matchReminderId(matchId: String, minutesBefore: Int): Int = matchId.hashCode() + minutesBefore

/**
 * Match reminders, scheduled now or kept until the match has a start time.
 *
 * The sheet used to answer a match with no start time with "Reminder saved" and a preference that
 * nothing ever read, so the reminder never fired. It is kept here instead and scheduled by
 * [resolvePending] from the match lists (on screen, and the daily background run).
 */
object MatchReminders {
    private const val TAG = "MatchReminders"

    fun set(context: Context, matchId: String, title: String, startMs: Long, minutesBefore: Int): MatchReminderResult {
        Sentry.addBreadcrumb(Breadcrumb().apply {
            category = "reminder"
            message = "Setting reminder for $title: $minutesBefore min before"
        })
        if (startMs <= 0L) {
            return try {
                prefs(context).edit { putInt(PrefsRegistry.Reminders.PENDING_PREFIX + matchId, minutesBefore) }
                MatchReminderResult.PENDING
            } catch (e: Exception) {
                Sentry.captureException(e)
                MatchReminderResult.FAILED
            }
        }
        return schedule(context, matchId, title, startMs, minutesBefore)
    }

    /** Whether any reminder still waits for a start time, so the background run has work. */
    fun hasPending(context: Context): Boolean =
        prefs(context).all.keys.any { it.startsWith(PrefsRegistry.Reminders.PENDING_PREFIX) }

    /** Schedules each kept reminder whose match now has a start time; forgets ones that can no longer fire. */
    fun resolvePending(context: Context, fixtures: List<FollowFixture>, nowMs: Long) {
        try {
            val store = prefs(context)
            val byId = fixtures.associateBy { it.matchId }
            val pending = store.all.filterKeys { it.startsWith(PrefsRegistry.Reminders.PENDING_PREFIX) }
            val done = mutableListOf<String>()
            pending.forEach { (key, value) ->
                val matchId = key.removePrefix(PrefsRegistry.Reminders.PENDING_PREFIX)
                if (resolveOne(context, matchId, value as? Int ?: 0, byId[matchId], nowMs)) done += key
            }
            // The keys the old sheet wrote: nothing could ever schedule from them, and they would
            // otherwise sit in the file for good.
            val legacy = store.all.keys.filter { it.startsWith(PrefsRegistry.Reminders.REMINDER_PREFIX) }
            if (done.isNotEmpty() || legacy.isNotEmpty()) store.edit { (done + legacy).forEach { remove(it) } }
        } catch (e: Exception) {
            Sentry.captureException(e)
        }
    }

    /** True when the kept reminder is finished with: scheduled, or past any use. */
    private fun resolveOne(context: Context, matchId: String, minutes: Int, fixture: FollowFixture?, nowMs: Long): Boolean =
        when (val step = pendingReminderStep(minutes, fixture, nowMs)) {
            PendingReminderStep.Wait -> false
            PendingReminderStep.Drop -> true
            is PendingReminderStep.Schedule -> {
                val startMs = fixture?.startMs ?: 0L
                val title = fixture?.title.orEmpty()
                schedule(context, matchId, title, startMs, step.minutesBefore) == MatchReminderResult.SCHEDULED
            }
        }

    private fun schedule(context: Context, matchId: String, title: String, startMs: Long, minutesBefore: Int): MatchReminderResult {
        val nowMs = System.currentTimeMillis()
        val triggerAt = startMs - minutesBefore * MS_PER_MINUTE
        if (triggerAt <= nowMs) return MatchReminderResult.TOO_LATE
        return try {
            val id = matchReminderId(matchId, minutesBefore)
            val body = if (minutesBefore == 0) "Starting now" else "Starts in $minutesBefore minutes"
            ReminderScheduler.scheduleReminder(context, id, title, body, triggerAt - nowMs, matchId)
            // Listed so Notifications › Reminders can show and cancel it.
            RemindersManager.updateReminder(context, Reminder(id, title, body, triggerAt, matchId))
            MatchReminderResult.SCHEDULED
        } catch (e: Exception) {
            // ReminderScheduler and RemindersManager have reported it.
            Log.w(TAG, "Could not schedule reminder for $matchId", e)
            MatchReminderResult.FAILED
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PrefsRegistry.PREFS_REMINDERS, Context.MODE_PRIVATE)
}
