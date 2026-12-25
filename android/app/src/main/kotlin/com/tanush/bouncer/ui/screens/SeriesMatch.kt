package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.MatchContextMenuSheet
import com.tanush.bouncer.ui.components.v2.ReminderBottomSheet
import com.tanush.bouncer.utils.HapticsPreference

/**
 * One match of a series, whatever [row] draws it as: a tap opens it, and holding it offers to share it or,
 * before it starts, to set a reminder. [row] must put the modifier it is given on its root.
 */
@Composable
internal fun SeriesMatch(match: CricketMatch, onClick: () -> Unit, row: @Composable (Modifier) -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    row(
        Modifier.combinedClickable(
            role = Role.Button,
            onLongClickLabel = stringResource(R.string.match_card_more_actions),
            onLongClick = {
                if (HapticsPreference.enabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showMenu = true
            },
            onClick = {
                if (HapticsPreference.enabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        ),
    )
    if (showMenu) {
        MatchContextMenuSheet(
            match = match,
            onDismiss = { showMenu = false },
            onSetReminder = { showReminder = true }.takeIf { match.isUpcoming },
        )
    }
    if (showReminder) {
        ReminderBottomSheet(
            matchId = match.id,
            matchTitle = match.matchTitle,
            matchStartTime = match.startDateMs ?: 0L,
            onDismiss = { showReminder = false },
        )
    }
}
