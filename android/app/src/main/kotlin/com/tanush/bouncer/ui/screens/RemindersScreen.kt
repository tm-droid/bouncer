package com.tanush.bouncer.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.Reminder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * The reminders a user has set from match pages, soonest first, each cancellable, on the Alerts
 * screen's Reminders tab. A reminder for a match opens it.
 *
 * Replaces `RemindersActivity`, which nothing ever launched and whose list nothing ever wrote to:
 * the match page scheduled an alarm and kept no record of it, so a reminder could be set but never
 * seen or undone.
 */
@Composable
internal fun ReminderList(reminders: List<Reminder>, onCancel: (Reminder) -> Unit, onOpenMatch: (String) -> Unit) {
    if (reminders.isEmpty()) {
        EmptyStateV2(
            title = stringResource(R.string.reminders_no_reminders_set),
            subtitle = stringResource(R.string.reminders_empty_subtitle),
            icon = Icons.Outlined.NotificationsNone,
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = CARD_GAP, bottom = BouncerThemeV2.spacing.xxl),
    ) {
        cardItems(reminders, key = { index, reminder -> "${reminder.id}-$index" }) { _, reminder ->
            val matchId = reminder.matchId
            ReminderRow(
                reminder = reminder,
                onOpen = if (matchId.isNullOrBlank()) null else { { onOpenMatch(matchId) } },
                onCancel = { onCancel(reminder) },
            )
        }
    }
}

/** The match, over when it will ring and what it will say. */
@Composable
private fun ReminderRow(reminder: Reminder, onOpen: (() -> Unit)?, onCancel: () -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val day = remember(reminder.triggerAt, zone) { Instant.ofEpochMilli(reminder.triggerAt).atZone(zone).toLocalDate() }
    LineRow(
        title = reminder.title,
        detail = stringResource(
            R.string.people_reminder_line,
            dayLabel(day, LocalDate.now(zone)),
            DateFormat.getTimeFormat(context).format(Date(reminder.triggerAt)),
            reminder.body,
        ),
        onClick = onOpen,
        trailing = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.reminders_delete), color = BouncerThemeV2.colors.primaryText)
            }
        },
    )
}
