package com.tanush.bouncer.ui.components.v2

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.NotificationAsk
import com.tanush.bouncer.utils.NotificationPermission
import com.tanush.bouncer.utils.nextNotificationAsk

/**
 * Whether this app's notifications reach the user, and the one way to turn them on.
 *
 * Following a match, its alerts and a reminder all end in a notification. With notifications off,
 * each of them used to look set (a gold bell, "Reminder set") and then never arrive, because
 * `NotificationPermission.notify` declines quietly, as it should.
 */
@Stable
class NotificationAccess internal constructor(
    val enabled: Boolean,
    /**
     * Asks for the permission the first time; after one refusal says why before asking again;
     * after a second (or below API 33, or with the app's switch off) opens the app's notification
     * settings, the only place left that can change it.
     */
    val turnOn: () -> Unit,
)

@Composable
fun rememberNotificationAccess(): NotificationAccess {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(notificationsEnabled(context)) }
    var explaining by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = notificationsEnabled(context)
        // Refused with no rationale to show: Android will not show its dialog, and may not have shown this one (builds
        // before the "asked" flag never recorded a refusal). Settings is the only place left.
        if (!granted && nextAsk(context) == NotificationAsk.OPEN_SETTINGS) context.openAppNotificationSettings()
    }
    // Settings is the only place to change it after a refusal, so it is re-read on every return.
    LifecycleResumeEffect(Unit) {
        enabled = notificationsEnabled(context)
        onPauseOrDispose { }
    }
    // The "asked" flag used to be per-screen saveable state, so after a permanent refusal the first
    // tap on every new screen launched a dialog the system no longer shows, and nothing happened.
    val request = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            NotificationPermission.markRequested(context)
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    if (explaining) {
        NotificationRationaleDialog(
            onAllow = {
                explaining = false
                request()
            },
            onDismiss = { explaining = false },
        )
    }
    return NotificationAccess(enabled) {
        when (nextAsk(context)) {
            NotificationAsk.REQUEST -> request()
            NotificationAsk.RATIONALE -> explaining = true
            NotificationAsk.OPEN_SETTINGS -> context.openAppNotificationSettings()
        }
    }
}

private fun nextAsk(context: Context): NotificationAsk {
    val activity = context.findActivity()
    val showRationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
    return nextNotificationAsk(
        runtimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        granted = NotificationPermission.isGranted(context),
        requestedBefore = NotificationPermission.wasRequested(context),
        showRationale = showRationale,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Shown before a second system dialog, which is the last one Android will show. */
@Composable
private fun NotificationRationaleDialog(onAllow: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notifications_rationale_title)) },
        text = { Text(stringResource(R.string.notifications_rationale_body)) },
        confirmButton = { TextButton(onClick = onAllow) { Text(stringResource(R.string.notifications_turn_on)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.notifications_rationale_not_now)) } },
    )
}

/** Covers both the API 33 runtime grant and the app-level switch every release has. */
internal fun notificationsEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

internal fun Context.openAppNotificationSettings() {
    val candidates = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
    )
    for (intent in candidates) {
        if (runCatching { startActivity(intent) }.isSuccess) return
    }
}

/** Says notifications are off and offers to turn them on. Draws nothing when they are on. */
@Composable
fun NotificationsOffNotice(access: NotificationAccess, modifier: Modifier = Modifier) {
    if (access.enabled) return
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, BouncerThemeV2.shapes.medium)
            .padding(start = spacing.md, end = spacing.xs, top = spacing.xs, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.NotificationsOff,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(spacing.sm))
        Text(
            text = stringResource(R.string.notifications_off_notice),
            style = BouncerThemeV2.typography.bodySmall,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = access.turnOn) {
            Text(stringResource(R.string.notifications_turn_on), color = colors.primaryText)
        }
    }
}
