package com.tanush.bouncer.ui.screens.matchdetail.v2

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.core.content.edit
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.isCricsheetOnly
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.bouncerSwitchColors
import com.tanush.bouncer.ui.components.v2.rememberNotificationAccess
import com.tanush.bouncer.utils.MatchReminderResult
import com.tanush.bouncer.utils.MatchReminders
import com.tanush.bouncer.utils.PrefsRegistry
import com.tanush.bouncer.utils.ReminderScheduler
import com.tanush.bouncer.utils.RemindersManager
import com.tanush.bouncer.utils.chosenOffset

/** False once the start has come, and for a match no list will ever move or start. */
internal fun canRemind(match: CricketMatch, nowMs: Long = System.currentTimeMillis()): Boolean =
    !match.isCricsheetOnly && (match.startDateMs ?: Long.MAX_VALUE) > nowMs

/** Fifteen minutes before, or the start itself when that is nearer than fifteen minutes away. */
internal fun usualOffset(startMs: Long?, nowMs: Long): Int =
    if (startMs != null && startMs - USUAL_MINUTES * MS_PER_MINUTE <= nowMs) 0 else USUAL_MINUTES

/**
 * One switch for the usual reminder. Any other time is chosen from the header's bell, and shows here too:
 * the row says when it will fire, and switching it off cancels whichever was set.
 */
@Composable
internal fun RemindMeCard(match: CricketMatch) {
    val context = LocalContext.current
    val notifications = rememberNotificationAccess()
    var chosen by remember(match.id) { mutableStateOf(reminderFor(context, match.id)) }
    // The bell's sheet is a window of its own, so this is read again when it closes.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused, match.id) { if (focused) chosen = reminderFor(context, match.id) }
    val offset = chosen ?: usualOffset(match.startDateMs, System.currentTimeMillis())
    BouncerCard(Modifier.fillMaxWidth()) {
        LineRow(
            title = stringResource(R.string.preview_remind_me),
            detail = stringResource(offsetText(offset)),
            modifier = Modifier.toggleable(value = chosen != null, role = Role.Switch) { on ->
                if (on) {
                    remind(context, match, offset)
                    // The reminder is kept either way; it fires once notifications are on.
                    if (!notifications.enabled) notifications.turnOn()
                } else {
                    cancelReminders(context, match.id)
                }
                chosen = reminderFor(context, match.id)
            },
            trailing = { Switch(checked = chosen != null, onCheckedChange = null, colors = bouncerSwitchColors()) },
        )
    }
}

/** How long before the start the match's reminder is set for, or null when there is none. */
private fun reminderFor(context: Context, matchId: String): Int? {
    val set = RemindersManager.upcoming(context, System.currentTimeMillis()).firstOrNull { it.matchId == matchId }
    if (set != null) return set.chosenOffset() ?: USUAL_MINUTES
    val waiting = reminderPrefs(context)
    val key = PrefsRegistry.Reminders.PENDING_PREFIX + matchId
    return if (waiting.contains(key)) waiting.getInt(key, USUAL_MINUTES) else null
}

private fun remind(context: Context, match: CricketMatch, minutesBefore: Int) {
    val message = when (MatchReminders.set(context, match.id, match.matchTitle, match.startDateMs ?: 0L, minutesBefore)) {
        // The switch and the line under it say so.
        MatchReminderResult.SCHEDULED -> return
        MatchReminderResult.PENDING -> R.string.reminder_saved_unconfirmed
        MatchReminderResult.TOO_LATE -> R.string.reminder_time_passed
        MatchReminderResult.FAILED -> R.string.reminder_failed
    }
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

private fun cancelReminders(context: Context, matchId: String) {
    RemindersManager.getReminders(context).filter { it.matchId == matchId }.forEach { reminder ->
        ReminderScheduler.cancelReminder(context, reminder.id)
        RemindersManager.deleteReminder(context, reminder.id)
    }
    reminderPrefs(context).edit { remove(PrefsRegistry.Reminders.PENDING_PREFIX + matchId) }
}

private fun reminderPrefs(context: Context) =
    context.getSharedPreferences(PrefsRegistry.PREFS_REMINDERS, Context.MODE_PRIVATE)

/** The words the reminder sheet has for the same choice. */
@StringRes
private fun offsetText(minutes: Int): Int = when (minutes) {
    0 -> R.string.reminder_option_start
    HALF_HOUR -> R.string.reminder_option_30
    HOUR -> R.string.reminder_option_60
    TWO_HOURS -> R.string.reminder_option_120
    else -> R.string.reminder_option_15
}

private const val USUAL_MINUTES = 15
private const val HALF_HOUR = 30
private const val HOUR = 60
private const val TWO_HOURS = 120
private const val MS_PER_MINUTE = 60_000L
