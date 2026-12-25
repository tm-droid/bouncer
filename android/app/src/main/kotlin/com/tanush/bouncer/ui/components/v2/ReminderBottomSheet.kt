package com.tanush.bouncer.ui.components.v2

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.MatchReminderResult
import com.tanush.bouncer.utils.MatchReminders

/** When to be told about a match, soonest before it first. Swiping the sheet down is the way out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderBottomSheet(
    matchId: String,
    matchTitle: String,
    matchStartTime: Long, // epoch millis, 0 if unknown
    onDismiss: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val context = LocalContext.current
    val notifications = rememberNotificationAccess()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = BouncerThemeV2.spacing.xl),
        ) {
            SheetTitle(stringResource(R.string.reminder_sheet_title, matchTitle))
            NotificationsOffNotice(notifications, Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP))
            REMINDER_OPTIONS.forEachIndexed { index, (label, minutesBefore) ->
                if (index > 0) CardHairline()
                ReminderOptionRow(stringResource(label)) {
                    scheduleReminder(context, matchId, matchTitle, matchStartTime, minutesBefore)
                    // The reminder is kept either way; it fires once notifications are on.
                    if (!notifications.enabled) notifications.turnOn()
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun ReminderOptionRow(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(label, style = BouncerThemeV2.typography.bodyMedium, color = BouncerThemeV2.colors.onSurface)
    }
}

/** The label and the minutes before the start it stands for. */
private val REMINDER_OPTIONS = listOf(
    R.string.reminder_option_15 to 15,
    R.string.reminder_option_30 to 30,
    R.string.reminder_option_60 to 60,
    R.string.reminder_option_120 to 120,
    R.string.reminder_option_start to 0,
)

/**
 * Sets the reminder and says what happened, never more. A match with no start time keeps the
 * reminder until a match list gives it one ([MatchReminders]); the sheet used to save a preference
 * nothing read and report it as saved.
 */
private fun scheduleReminder(
    context: Context,
    matchId: String,
    matchTitle: String,
    matchStartTime: Long,
    minutesBefore: Int,
) {
    val message = when (MatchReminders.set(context, matchId, matchTitle, matchStartTime, minutesBefore)) {
        MatchReminderResult.SCHEDULED -> if (minutesBefore == 0) {
            context.getString(R.string.reminder_set_at_start)
        } else {
            context.getString(R.string.reminder_set_before, minutesBefore)
        }
        MatchReminderResult.PENDING -> context.getString(R.string.reminder_saved_unconfirmed)
        MatchReminderResult.TOO_LATE -> context.getString(R.string.reminder_time_passed)
        // Deliberately not "Reminder saved": a user told that cannot learn it will not fire.
        MatchReminderResult.FAILED -> context.getString(R.string.reminder_failed)
    }
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
