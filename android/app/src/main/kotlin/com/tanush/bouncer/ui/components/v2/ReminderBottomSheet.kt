package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.utils.MatchReminderResult
import com.tanush.bouncer.utils.MatchReminders
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderBottomSheet(
    matchId: String,
    matchTitle: String,
    matchStartTime: Long, // epoch millis, 0 if unknown
    onDismiss: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    val context = androidx.compose.ui.platform.LocalContext.current

    val sheetState = rememberModalBottomSheetState()

    data class ReminderOption(val label: String, val minutesBefore: Int)
    val options = listOf(
        ReminderOption(stringResource(R.string.reminder_option_15), 15),
        ReminderOption(stringResource(R.string.reminder_option_30), 30),
        ReminderOption(stringResource(R.string.reminder_option_60), 60),
        ReminderOption(stringResource(R.string.reminder_option_120), 120),
        ReminderOption(stringResource(R.string.reminder_option_start), 0),
    )
    val notifications = rememberNotificationAccess()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xl, vertical = spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.common_set_reminder), style = typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, stringResource(R.string.common_close), tint = colors.textSecondary)
                }
            }

            Text(
                matchTitle,
                style = typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = spacing.lg),
            )
            NotificationsOffNotice(notifications, Modifier.padding(bottom = spacing.md))

            options.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scheduleReminder(context, matchId, matchTitle, matchStartTime, option.minutesBefore)
                            // The reminder is kept either way; it fires once notifications are on.
                            if (!notifications.enabled) notifications.turnOn()
                            onDismiss()
                        }
                        .padding(vertical = spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Alarm,
                        contentDescription = null,
                        tint = colors.primaryText,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(spacing.lg))
                    Text(option.label, style = typography.bodyLarge, color = colors.onSurface)
                }
                if (option != options.last()) {
                    HorizontalDivider(color = colors.divider)
                }
            }

            Spacer(Modifier.height(spacing.xxl))
        }
    }
}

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
