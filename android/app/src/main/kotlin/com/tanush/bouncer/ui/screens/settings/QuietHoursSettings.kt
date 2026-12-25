package com.tanush.bouncer.ui.screens.settings

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.SettingsItemV2
import com.tanush.bouncer.ui.components.v2.SettingsTrailing
import com.tanush.bouncer.ui.screens.NotificationPrefsManager
import com.tanush.bouncer.ui.screens.NotificationSettings
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MINUTES_PER_HOUR = 60

/**
 * Quiet hours, enforced by `MatchAlertGate` (every match alert is muted) and `LiveUpdateNotifier`
 * (the card loses its lock-screen promotion unless the pinned-card switch is on). The row says when they
 * are; the sheet behind it changes them.
 */
@Composable
internal fun QuietHoursItem() {
    val context = LocalContext.current
    val manager = remember { NotificationPrefsManager.getInstance(context) }
    val settings by manager.settings.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    val range = stringResource(
        R.string.more_quiet_range,
        formatMinuteOfDay(context, settings.quietHours.startMinuteOfDay),
        formatMinuteOfDay(context, settings.quietHours.endMinuteOfDay),
    )
    SettingsItemV2(
        title = stringResource(R.string.settings_quiet_hours),
        trailing = SettingsTrailing.Value(if (settings.quietHoursEnabled) range else stringResource(R.string.more_off)),
        onClick = { open = true },
    )
    if (open) QuietHoursSheet(manager, settings, onDismiss = { open = false })
}

@Composable
private fun QuietHoursSheet(manager: NotificationPrefsManager, settings: NotificationSettings, onDismiss: () -> Unit) {
    val on = settings.quietHoursEnabled
    SettingsSheet(stringResource(R.string.settings_quiet_hours), onDismiss) {
        SettingsItemV2(
            title = stringResource(R.string.settings_quiet_hours),
            subtitle = stringResource(R.string.settings_quiet_hours_subtitle),
            trailing = SettingsTrailing.Toggle(on),
            strong = true,
            onClick = { manager.update { copy(quietHoursEnabled = !quietHoursEnabled) } },
        )
        QuietTimeItem(R.string.settings_quiet_from, settings.quietHours.startMinuteOfDay, on) { minute ->
            manager.update { copy(quietHours = quietHours.copy(startMinuteOfDay = minute)) }
        }
        QuietTimeItem(R.string.settings_quiet_until, settings.quietHours.endMinuteOfDay, on) { minute ->
            manager.update { copy(quietHours = quietHours.copy(endMinuteOfDay = minute)) }
        }
        SettingsItemV2(
            title = stringResource(R.string.settings_quiet_live_card),
            subtitle = stringResource(R.string.settings_quiet_live_card_subtitle),
            trailing = SettingsTrailing.Toggle(settings.allowLiveMatchAlertsDuringQuietHours),
            enabled = on,
            showDivider = false,
            onClick = {
                manager.update { copy(allowLiveMatchAlertsDuringQuietHours = !allowLiveMatchAlertsDuringQuietHours) }
            },
        )
    }
}

@Composable
private fun QuietTimeItem(title: Int, minuteOfDay: Int, enabled: Boolean, onPicked: (Int) -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    SettingsItemV2(
        title = stringResource(title),
        trailing = SettingsTrailing.Value(formatMinuteOfDay(context, minuteOfDay)),
        enabled = enabled,
        onClick = { picking = true },
    )
    if (picking) {
        TimePickerDialog(
            title = stringResource(title),
            initialMinute = minuteOfDay,
            onDismiss = { picking = false },
            onConfirm = { picking = false; onPicked(it) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(title: String, initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initialMinute / MINUTES_PER_HOUR,
        initialMinute = initialMinute % MINUTES_PER_HOUR,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * MINUTES_PER_HOUR + state.minute) }) {
                Text(stringResource(R.string.settings_time_set))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** "11 PM", "10:30 PM" or "23:00": the device's own clock, and no minutes on a 12-hour one when there are none. */
private fun formatMinuteOfDay(context: Context, minuteOfDay: Int): String {
    val pattern = when {
        DateFormat.is24HourFormat(context) -> "HH:mm"
        minuteOfDay % MINUTES_PER_HOUR == 0 -> "h a"
        else -> "h:mm a"
    }
    return LocalTime.of(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR)
        .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}
