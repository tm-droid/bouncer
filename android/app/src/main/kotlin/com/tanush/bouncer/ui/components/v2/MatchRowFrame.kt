package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.HapticsPreference
import com.tanush.bouncer.utils.rememberHapticFeedback

// What any match does wherever it is drawn, a row or the big card on Home: tap to open, hold for more.

/**
 * [content] as one match to tap or hold. [description] is what TalkBack reads instead of the text inside,
 * for a match whose score is drawn as loose digits. [content] is handed what opens the alerts sheet, or
 * null when there is nothing left to follow.
 */
@Composable
internal fun MatchRowFrame(
    match: CricketMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Either half of following is on: the card or any alert. */
    isFollowing: Boolean = false,
    followable: Boolean = false,
    description: String? = null,
    content: @Composable (openFollow: (() -> Unit)?) -> Unit,
) {
    var showContextMenu by remember { mutableStateOf(false) }
    var showFollowSheet by remember { mutableStateOf(false) }
    val decided = remember(match) { determineMatchStatus(match) == MatchStatusType.Completed }
    val openFollow = { showFollowSheet = true }.takeIf { followable && !decided }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .matchRowClicks(onClick = onClick, onLongClick = { showContextMenu = true }),
    ) {
        content(openFollow)
    }

    MatchCardSheets(
        match = match,
        showContextMenu = showContextMenu,
        showFollowSheet = showFollowSheet,
        onDismissContextMenu = { showContextMenu = false },
        onDismissFollowSheet = { showFollowSheet = false },
        isFollowing = isFollowing,
        openFollow = openFollow,
    )
}

/** Tap to open, hold for more, each with its tick of haptics. */
@Composable
private fun Modifier.matchRowClicks(onClick: () -> Unit, onLongClick: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val hapticEnabled = HapticsPreference.enabled
    val interactionSource = remember { MutableInteractionSource() }
    return combinedClickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        onClick = {
            if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        onLongClickLabel = stringResource(R.string.match_card_more_actions),
        onLongClick = {
            if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
        },
    )
}

/**
 * The row's sheets. "Set reminder" used to call an `onSetReminder` parameter that no caller passed,
 * so on every list in the app it closed the menu and did nothing. The row owns the reminder sheet
 * now, the same one the match screen opens, and offers it only before the match starts.
 */
@Composable
private fun MatchCardSheets(
    match: CricketMatch,
    showContextMenu: Boolean,
    showFollowSheet: Boolean,
    onDismissContextMenu: () -> Unit,
    onDismissFollowSheet: () -> Unit,
    isFollowing: Boolean,
    openFollow: (() -> Unit)?,
) {
    var showReminderSheet by remember { mutableStateOf(false) }
    if (showContextMenu) {
        MatchContextMenuSheet(
            match = match,
            onDismiss = onDismissContextMenu,
            // Only before the start; one with no confirmed time yet keeps the reminder until it has one.
            onSetReminder = { showReminderSheet = true }.takeIf { match.isUpcoming },
            isSubscribed = isFollowing,
            onSubscribeToggle = openFollow,
        )
    }
    if (showFollowSheet) {
        MatchFollowSheet(matchId = match.id, matchTitle = match.matchTitle, onDismiss = onDismissFollowSheet)
    }
    if (showReminderSheet) {
        ReminderBottomSheet(
            matchId = match.id,
            matchTitle = match.matchTitle,
            matchStartTime = match.startDateMs ?: 0L,
            onDismiss = { showReminderSheet = false },
        )
    }
}

@Composable
internal fun SubscribeBellButton(isSubscribed: Boolean, onToggle: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val hapticEnabled = HapticsPreference.enabled
    val haptics = rememberHapticFeedback()
    IconButton(
        onClick = {
            if (hapticEnabled) haptics.toggle(turningOn = !isSubscribed)
            onToggle()
        },
        // 48dp touch target overflowing the layout slot, so a row with a bell is no taller than one without.
        modifier = Modifier
            .padding(start = 4.dp)
            .size(BELL_SLOT)
            .requiredSize(48.dp),
    ) {
        Icon(
            imageVector = if (isSubscribed) Icons.Filled.Notifications else Icons.Outlined.Notifications,
            contentDescription = stringResource(
                if (isSubscribed) R.string.match_stop_live_updates else R.string.match_follow_live_updates
            ),
            tint = if (isSubscribed) colors.primaryText else colors.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val BELL_SLOT = 30.dp
