package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.MatchAlertPrefs
import com.tanush.bouncer.managers.MatchSubscriptionManager
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * What following one match means, set in one place: the Live Update card (one ongoing notification
 * that updates in place) and the alerts (a new notification per wicket, boundary, milestone, and
 * for the start and result). They were one bell doing one thing before — the card — while the
 * alert switches lived in a detail-screen sheet whose preferences nothing ever read.
 *
 * Every switch applies immediately; there is nothing to save on dismiss.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchFollowSheet(
    matchId: String,
    matchTitle: String,
    onDismiss: () -> Unit,
    /** False for a match with nothing left to show live — the card row is then omitted. */
    canShowLiveCard: Boolean = true,
) {
    val colors = BouncerThemeV2.colors
    val cards by MatchSubscriptionManager.subscriptions.collectAsStateWithLifecycle()
    val allAlerts by MatchSubscriptionManager.alertPrefs.collectAsStateWithLifecycle()
    val alerts = allAlerts[matchId] ?: MatchAlertPrefs.NONE
    val notifications = rememberNotificationAccess()
    // Every switch here ends in a notification, so switching one on with notifications off asks
    // for them; the choice is kept either way and takes effect once they are on.
    val setAlerts = { next: MatchAlertPrefs ->
        MatchSubscriptionManager.setAlerts(matchId, next)
        askIfOff(next.anyOn, notifications)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = BouncerThemeV2.spacing.xl),
        ) {
            SheetTitle(stringResource(R.string.match_follow_title, matchTitle))
            NotificationsOffNotice(notifications, Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP))
            if (canShowLiveCard) {
                FollowToggle(
                    title = stringResource(R.string.match_follow_live_card),
                    subtitle = stringResource(R.string.match_follow_live_card_subtitle),
                    checked = matchId in cards,
                ) { on -> setLiveCard(matchId, on, notifications) }
                CardHairline()
            }
            AlertToggles(alerts, setAlerts)
        }
    }
}

private fun setLiveCard(matchId: String, on: Boolean, notifications: NotificationAccess) {
    if (on) MatchSubscriptionManager.subscribe(matchId) else MatchSubscriptionManager.unsubscribe(matchId)
    askIfOff(on, notifications)
}

private fun askIfOff(switchedOn: Boolean, notifications: NotificationAccess) {
    if (switchedOn && !notifications.enabled) notifications.turnOn()
}

/** The four per-event alert switches. */
@Composable
private fun AlertToggles(alerts: MatchAlertPrefs, setAlerts: (MatchAlertPrefs) -> Unit) {
    CardTitle(stringResource(R.string.match_follow_alerts))
    FollowToggle(stringResource(R.string.match_follow_wickets), null, alerts.wickets) {
        setAlerts(alerts.copy(wickets = it))
    }
    CardHairline()
    FollowToggle(stringResource(R.string.match_follow_boundaries), null, alerts.boundaries) {
        setAlerts(alerts.copy(boundaries = it))
    }
    CardHairline()
    FollowToggle(
        stringResource(R.string.match_follow_milestones),
        stringResource(R.string.match_follow_milestones_subtitle),
        alerts.milestones,
    ) { setAlerts(alerts.copy(milestones = it)) }
    CardHairline()
    FollowToggle(stringResource(R.string.match_follow_start_result), null, alerts.startAndResult) {
        setAlerts(alerts.copy(startAndResult = it))
    }
}

/** What a sheet is about, at its top. */
@Composable
internal fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.titleMedium,
        color = BouncerThemeV2.colors.onSurface,
        modifier = modifier
            .padding(start = CARD_INSET, end = CARD_INSET, bottom = BouncerThemeV2.spacing.md)
            .semantics { heading() },
    )
}

/** One switch: the whole row turns it, so the switch at its end is drawing only. */
@Composable
private fun FollowToggle(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // toggleable, not clickable: a click with Role.Switch has no on/off state to announce.
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = if (subtitle == null) typography.bodyMedium else typography.titleSmall, color = colors.onSurface)
            if (subtitle != null) Text(subtitle, style = typography.bodySmall, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = null, colors = bouncerSwitchColors())
    }
}
