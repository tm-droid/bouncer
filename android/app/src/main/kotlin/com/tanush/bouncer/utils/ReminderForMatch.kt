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

/** What to do with a reminder already set, now that a list shows its match. */
sealed interface ReminderMove {
    data object Keep : ReminderMove
    data object Cancel : ReminderMove

    /** [leadMinutes] is how long before the start it now fires; [minutesBefore] stays what the user chose. */
    data class Reschedule(val triggerAt: Long, val minutesBefore: Int, val leadMinutes: Int) : ReminderMove
}

/**
 * Whether an upcoming [reminder] still fires at the right moment for [fixture], its match as a list
 * shows it now (null when no loaded list has it, which says nothing about the match).
 *
 * A start brought so far forward that the chosen offset has passed reminds at the start instead, as
 * [pendingReminderStep] does; the chosen offset is kept, so a later move restores it. A match can be
 * listed as started from the toss, so [FollowFixture.started] only cancels once the start has come.
 */
internal fun reminderMove(reminder: Reminder, fixture: FollowFixture?, nowMs: Long): ReminderMove {
    if (fixture == null) return ReminderMove.Keep
    if (fixture.finished) return ReminderMove.Cancel
    val startMs = fixture.startMs ?: return ReminderMove.Keep
    if (startMs <= nowMs) return if (fixture.started) ReminderMove.Cancel else ReminderMove.Keep
    val minutesBefore = reminder.chosenOffset() ?: return ReminderMove.Keep
    val leadMinutes = if (startMs - minutesBefore * MS_PER_MINUTE > nowMs) minutesBefore else 0
    val triggerAt = startMs - leadMinutes * MS_PER_MINUTE
    return if (triggerAt == reminder.triggerAt) {
        ReminderMove.Keep
    } else {
        ReminderMove.Reschedule(triggerAt, minutesBefore, leadMinutes)
    }
}

/** The longest offset an old record's id is trusted to carry; the sheet offers up to two hours. */
private const val MAX_OFFSET_MINUTES = 24 * 60

/** The offset the user chose. Records from before it was stored still have it in their id. */
internal fun Reminder.chosenOffset(): Int? =
    minutesBefore ?: matchId?.let { id - matchReminderId(it, 0) }?.takeIf { it in 0..MAX_OFFSET_MINUTES }

private fun reminderBody(leadMinutes: Int): String =
    if (leadMinutes == 0) "Starting now" else "Starts in $leadMinutes minutes"

/** The alarm id of a match reminder; one per match and offset, so setting it again replaces it. */
internal fun matchReminderId(matchId: String, minutesBefore: Int): Int = matchId.hashCode() + minutesBefore

/**
 * Match reminders, scheduled now or kept until the match has a start time.
 *
 * The sheet used to answer a match with no start time with "Reminder saved" and a preference that
 * nothing ever read, so the reminder never fired. It is kept here instead and scheduled by
 * [resolvePending] from the match lists (on screen, and the daily background run), which also moves
 * the reminders already set when their match's start time changes.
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

    /**
     * Whether the match lists can still change a reminder, so the background run has work: one waits
     * for a start time, or one is set and its match may move.
     */
    fun hasPending(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        prefs(context).all.keys.any { it.startsWith(PrefsRegistry.Reminders.PENDING_PREFIX) } ||
            upcomingOf(RemindersManager.getReminders(context), nowMs).any { it.matchId != null }

    /**
     * Schedules each kept reminder whose match now has a start time, forgets ones that can no longer
     * fire, and moves the ones already set whose match has a new start time.
     */
    fun resolvePending(context: Context, fixtures: List<FollowFixture>, nowMs: Long) {
        moveScheduled(context, fixtures.associateBy { it.matchId }, nowMs)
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

    private fun moveScheduled(context: Context, byId: Map<String, FollowFixture>, nowMs: Long) {
        if (byId.isEmpty()) return
        upcomingOf(RemindersManager.getReminders(context), nowMs).forEach { reminder ->
            try {
                applyMove(context, reminder, reminderMove(reminder, byId[reminder.matchId], nowMs), nowMs)
            } catch (e: Exception) {
                // ReminderScheduler and RemindersManager have reported it; the other reminders still move.
                Log.w(TAG, "Could not move reminder ${reminder.id}", e)
            }
        }
    }

    private fun applyMove(context: Context, reminder: Reminder, move: ReminderMove, nowMs: Long) {
        when (move) {
            ReminderMove.Keep -> Unit
            ReminderMove.Cancel -> {
                ReminderScheduler.cancelReminder(context, reminder.id)
                RemindersManager.deleteReminder(context, reminder.id)
            }
            is ReminderMove.Reschedule -> {
                // Cancelled by the user since this pass read the list: moving it would bring it back.
                if (RemindersManager.getReminders(context).none { it.id == reminder.id }) return
                // The same id, so this replaces the alarm and the record instead of adding a second.
                val body = reminderBody(move.leadMinutes)
                ReminderScheduler.scheduleReminder(
                    context, reminder.id, reminder.title, body, move.triggerAt - nowMs, reminder.matchId,
                )
                RemindersManager.updateReminder(
                    context,
                    reminder.copy(body = body, triggerAt = move.triggerAt, minutesBefore = move.minutesBefore),
                )
            }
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
            val body = reminderBody(minutesBefore)
            ReminderScheduler.scheduleReminder(context, id, title, body, triggerAt - nowMs, matchId)
            // Listed so Notifications › Reminders can show and cancel it.
            RemindersManager.updateReminder(context, Reminder(id, title, body, triggerAt, matchId, minutesBefore))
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
