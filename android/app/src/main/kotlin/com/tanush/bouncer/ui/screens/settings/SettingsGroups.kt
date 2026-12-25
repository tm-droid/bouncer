package com.tanush.bouncer.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamFollows
import com.tanush.bouncer.managers.FixtureFollowUps
import com.tanush.bouncer.services.GlobalAlertSwitches
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.NotificationAccess
import com.tanush.bouncer.ui.components.v2.SettingsItemV2
import com.tanush.bouncer.ui.components.v2.SettingsTrailing
import com.tanush.bouncer.ui.components.v2.openAppNotificationSettings
import com.tanush.bouncer.ui.components.v2.rememberNotificationAccess
import com.tanush.bouncer.utils.PreferencesHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// The settings the More tab shows, one group per composable, each switch holding its own state.
// Only switches something reads are here: "Auto-refresh", "Win probability" and "AI insights" were
// saved and never read anywhere, so flipping them changed nothing.

/** The match alerts the push service reads (`BouncerFirebaseMessagingService`), then the system's own screens. */
@Composable
internal fun NotificationSettingsGroup() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    NotificationsOffItem(rememberNotificationAccess())
    // Each switch vetoes; a match's own bell picks. The defaults come from the gate that reads them
    // (GlobalAlertSwitches), so the two cannot drift.
    val defaults = GlobalAlertSwitches()
    val alerts = rememberPref(PreferencesHelper.KEY_LIVE_NOTIFICATIONS, defaults.matchAlerts)
    PrefToggle(R.string.more_alerts, alerts, strong = true)
    val wickets = rememberPref(PreferencesHelper.KEY_WICKET_ALERTS, defaults.wickets)
    val boundaries = rememberPref(PreferencesHelper.KEY_BOUNDARY_ALERTS, defaults.boundaries)
    PrefToggle(R.string.more_alert_wickets, wickets, enabled = alerts.on)
    PrefToggle(R.string.more_alert_boundaries, boundaries, enabled = alerts.on)
    PrefToggle(
        R.string.settings_team_match_alerts,
        rememberPref(FavouriteTeamFollows.KEY_TEAM_ALERTS, FavouriteTeamFollows.TEAM_ALERTS_DEFAULT),
        subtitle = R.string.settings_team_match_alerts_subtitle,
        enabled = alerts.on,
        // Applied now rather than at the next list load: off stops the alerts, on follows from the server's lists.
        onChange = { on ->
            scope.launch(Dispatchers.IO) {
                if (on) FixtureFollowUps.refreshFromStorage(context) else FixtureFollowUps.onFixtures(context, emptyList())
            }
        },
    )
    QuietHoursItem()
    SettingsItemV2(
        title = stringResource(R.string.live_update_settings_title),
        subtitle = stringResource(liveUpdateSubtitleRes()),
        trailing = SettingsTrailing.Navigation,
        onClick = { context.openPromotedNotificationSettings() },
    )
    SettingsItemV2(
        title = stringResource(R.string.more_alert_sounds),
        subtitle = stringResource(R.string.settings_sounds_vibration_subtitle),
        trailing = SettingsTrailing.Navigation,
        showDivider = false,
        onClick = { context.openAppNotificationSettings() },
    )
}

/** The group's first row while Android would drop every alert the switches below ask for. */
@Composable
private fun NotificationsOffItem(access: NotificationAccess) {
    if (access.enabled) return
    SettingsItemV2(
        title = stringResource(R.string.settings_notifications_off),
        subtitle = stringResource(R.string.settings_notifications_off_detail),
        trailing = SettingsTrailing.Action(stringResource(R.string.notifications_turn_on)),
        onClick = access.turnOn,
    )
}

/** How the app feels in the hand and moves. */
@Composable
internal fun FeelSettings() {
    PrefToggle(R.string.more_vibration, rememberPref(PreferencesHelper.KEY_HAPTIC_FEEDBACK, default = true))
    PrefToggle(R.string.settings_reduced_motion, rememberPref(PreferencesHelper.KEY_REDUCED_MOTION, default = false))
}

/** One saved switch. Shared by the rows that depend on it, so they grey the moment it goes off. */
private class PrefState(val key: String, saved: Boolean) {
    var on by mutableStateOf(saved)
}

@Composable
private fun rememberPref(key: String, default: Boolean): PrefState {
    val context = LocalContext.current
    return remember(key) { PrefState(key, PreferencesHelper.getBoolean(context, key, default)) }
}

@Composable
private fun PrefToggle(
    title: Int,
    state: PrefState,
    subtitle: Int? = null,
    strong: Boolean = false,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    SettingsItemV2(
        title = stringResource(title),
        subtitle = subtitle?.let { stringResource(it) },
        trailing = SettingsTrailing.Toggle(state.on),
        strong = strong,
        enabled = enabled,
        onClick = {
            state.on = !state.on
            PreferencesHelper.setBoolean(context, state.key, state.on)
            onChange(state.on)
        },
    )
}

/** Android 16 (API 36) is where promoted ongoing notifications — Live Updates — exist. */
private const val PROMOTED_NOTIFICATION_SDK = 36

/**
 * Subtitle for the Live Updates row, which doubles as the only place the user is told that the
 * system has switched promotion off for this app.
 *
 * Re-read on every resume because the only way to change it is in system settings, which means
 * leaving this screen and coming back.
 */
@Composable
private fun liveUpdateSubtitleRes(): Int {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        blocked = Build.VERSION.SDK_INT >= PROMOTED_NOTIFICATION_SDK &&
            !NotificationManagerCompat.from(context).canPostPromotedNotifications()
        onPauseOrDispose { }
    }
    return if (blocked) R.string.live_update_settings_blocked else R.string.live_update_settings_subtitle
}

/**
 * Open the system screen governing whether this app may promote notifications, falling back to the
 * app's ordinary notification settings.
 *
 * The fallback is not only for older releases. `ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS` is
 * declared in the API 36 SDK but the screen behind it does not exist on every API 36 build — the
 * stock Android 16 emulator resolves nothing for it, where an unguarded `startActivity` is an
 * `ActivityNotFoundException`. Catch it and try the next screen; "no such screen" is ordinary.
 */
private fun Context.openPromotedNotificationSettings() {
    // Each action addresses the app differently — the two notification screens by EXTRA_APP_PACKAGE,
    // app details by a package: URI — so they cannot share one Intent.
    val candidates = buildList {
        if (Build.VERSION.SDK_INT >= PROMOTED_NOTIFICATION_SDK) {
            add(Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
        add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }
    for (intent in candidates) {
        if (runCatching { startActivity(intent) }.isSuccess) return
    }
}

/** The card a group's rows share. */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    BouncerCard(Modifier.fillMaxWidth().padding(horizontal = CARD_GAP), content = content)
}
