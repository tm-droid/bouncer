package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.homeCrestShared
import com.tanush.bouncer.ui.screens.FormResult
import com.tanush.bouncer.ui.screens.formResult
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.utils.rememberHapticFeedback
import androidx.compose.foundation.layout.heightIn

/**
 * One match in a list: series header, two team rows, status line, and a trailing divider.
 *
 * Deliberately **not** a card. A list of same-kind things is rows on one surface separated by
 * hairlines — that is what Cricbuzz and Cricinfo do, and it is what lets four or five matches
 * share a screen.
 *
 * Only a live match carries a status mark. Every row used to wear a tinted LIVE / UPCOMING / COMPLETED
 * pill, a bell and a win-probability bar, so a list of fourteen matches was fourteen of each; the
 * status line already says a match is upcoming or decided. The bell stays on matches that can still
 * be followed, because it is the only place a Live Update subscription starts. The probability bar is
 * the hero's alone — on a row it was a stripe of unrelated hash colours for every side the colour
 * registry did not know.
 */
@Composable
fun MatchCardV2(
    match: CricketMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Either half of following is on — the card or any alert. Drives the bell's fill. */
    isFollowing: Boolean = false,
    /** Shows the bell. Its tap opens [MatchFollowSheet]. */
    followable: Boolean = false,
    isFavouriteTeam: Boolean = false,
    /** Home rows only: the crests morph into the match header's when this match opens. */
    shareCrests: Boolean = false,
) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val hapticEnabled = remember { PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true) }

    var showContextMenu by remember { mutableStateOf(false) }
    var showFollowSheet by remember { mutableStateOf(false) }

    val statusType = remember(match) { determineMatchStatus(match) }
    // A decided match has nothing left to follow.
    val openFollow = { showFollowSheet = true }.takeIf { followable && statusType != MatchStatusType.Completed }
    val cardDescription = remember(match) { matchCardDescription(match) }
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = cardDescription }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClickLabel = stringResource(R.string.match_card_more_actions),
                onLongClick = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showContextMenu = true
                },
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.rowVertical),
        ) {
            MatchCardHeaderRow(
                match = match,
                isLive = statusType == MatchStatusType.Live,
                isFavouriteTeam = isFavouriteTeam,
                isSubscribed = isFollowing,
                onSubscribeToggle = openFollow,
            )
            Spacer(Modifier.height(spacing.sm))
            MatchTeamRows(match, statusType == MatchStatusType.Live, shareCrests = shareCrests)
            MatchCardStatusLine(match = match)
        }
        // Full-bleed: the hairline runs edge to edge so the list reads as one surface rather
        // than as a stack of inset blocks.
        HorizontalDivider(color = colors.divider)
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
private fun MatchCardHeaderRow(
    match: CricketMatch,
    isLive: Boolean,
    isFavouriteTeam: Boolean,
    isSubscribed: Boolean,
    onSubscribeToggle: (() -> Unit)?,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    // Rows without a bell still get its height, so a decided match's header does not sit tighter
    // against its team rows than the live match above it.
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = HEADER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isFavouriteTeam) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = stringResource(R.string.match_following),
                tint = colors.primaryText,
                modifier = Modifier.size(14.dp).padding(end = 2.dp),
            )
        }
        Text(
            text = matchHeaderText(match),
            style = typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLive) {
            Spacer(Modifier.width(8.dp))
            StatusBadgeV2(statusType = MatchStatusType.Live)
        }
        if (onSubscribeToggle != null) {
            SubscribeBellButton(isSubscribed = isSubscribed, onToggle = onSubscribeToggle)
        }
    }
}

@Composable
private fun SubscribeBellButton(isSubscribed: Boolean, onToggle: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val context = LocalContext.current
    val hapticEnabled = remember { PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true) }
    val haptics = rememberHapticFeedback()
    IconButton(
        onClick = {
            if (hapticEnabled) haptics.toggle(turningOn = !isSubscribed)
            onToggle()
        },
        // 48dp touch target overflowing the layout slot so the header row height stays unchanged.
        modifier = Modifier
            .padding(start = 4.dp)
            .size(HEADER_HEIGHT)
            .requiredSize(48.dp),
    ) {
        Icon(
            imageVector = if (isSubscribed) Icons.Filled.Notifications else Icons.Outlined.Notifications,
            contentDescription = stringResource(
                if (isSubscribed) R.string.match_stop_live_updates else R.string.match_follow_live_updates
            ),
            tint = if (isSubscribed) colors.primaryText else colors.textSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Both team rows. "Yet to bat" is only said once a match is under way and the other side has a score;
 * before the first ball both scores are simply empty, and the start time takes the score column
 * instead, so an upcoming row is not two names and dead space.
 *
 * In a finished match the winner is read from the status line ([rowResultFor]); a line that names
 * neither side marks neither.
 */
@Composable
internal fun MatchTeamRows(
    match: CricketMatch,
    isLive: Boolean,
    crestSize: Dp = 28.dp,
    inkScores: Boolean = false,
    shareCrests: Boolean = false,
) {
    if (match.teams.size < 2) return
    val spacing = BouncerThemeV2.spacing
    val yetToBat = isLive && match.teams.any { it.score.isNotBlank() }
    val anyBatting = isLive && match.teams.any { it.isBatting }
    val start = if (!isLive && match.teams.all { it.score.isBlank() }) rememberMatchStartParts(match) else null
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            match.teams.take(2).forEachIndexed { index, team ->
                if (index > 0) Spacer(Modifier.height(spacing.sm))
                TeamRowV2(
                    teamName = team.name,
                    teamAcronym = team.acronym,
                    score = team.score,
                    overs = team.overs,
                    isBatting = team.isBatting,
                    logoUrl = team.logoUrl,
                    yetToBat = yetToBat,
                    result = rowResultFor(match, team.name),
                    crestSize = crestSize,
                    inkScore = inkScores,
                    steppedBack = anyBatting && !team.isBatting,
                    crestModifier = Modifier.homeCrestShared(match.id, index, shareCrests),
                )
            }
        }
        if (start != null) {
            Spacer(Modifier.width(spacing.md))
            MatchStartBlock(start, match.startDateMs)
        }
    }
}

@Composable
private fun MatchStartBlock(start: MatchStartParts, startMs: Long?) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    // Inside 12 h a countdown beats a clock time; the clock time drops to the small line beneath it.
    val countdown = startMs != null && startLabelOf(startMs, System.currentTimeMillis()) != StartLabel.Absolute
    Column(horizontalAlignment = Alignment.End) {
        if (countdown && startMs != null) {
            MatchStartLabel(startMs = startMs, style = typography.scoreMedium, color = colors.onSurface)
            Text(text = start.time, style = typography.numericSmall, color = colors.textSecondary, maxLines = 1)
        } else {
            Text(text = start.time, style = typography.scoreMedium, color = colors.onSurface, maxLines = 1)
            Text(text = start.day, style = typography.numericSmall, color = colors.textSecondary, maxLines = 1)
        }
    }
}

/** Won or Lost for [team] in a finished [match]; Undecided otherwise, or when the line names neither side. */
internal fun rowResultFor(match: CricketMatch, team: String): RowResult = when (formResult(match, team)) {
    FormResult.WON -> RowResult.Won
    FormResult.LOST -> RowResult.Lost
    else -> RowResult.Undecided
}

@Composable
private fun MatchCardStatusLine(match: CricketMatch) {
    if (match.currentStatus.isBlank()) return
    // An upcoming row already shows its start time in the score column; the line would repeat it.
    if (match.teams.all { it.score.isBlank() } && rememberMatchStartParts(match) != null) return
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val decided = match.isCompleted
    Spacer(Modifier.height(spacing.sm))
    Text(
        text = matchStatusText(match.currentStatus),
        // A result is the row's headline once the match is over; a live line is detail under scores.
        style = if (decided) BouncerThemeV2.typography.bodyMedium else BouncerThemeV2.typography.bodySmall,
        // onSurface for every state: a chase line is the news of a live row, not muted detail. A result
        // used to be win green, which on the Recent tab made every row the same green; the words carry it.
        color = colors.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * "2nd Test · England tour of Pakistan". The header used to be "Pakistan vs England • Test", which the
 * two team rows directly beneath it already say, while the series — the one thing they do not — was
 * dropped at parse time. Lists cached before the series was kept fall back to the old form.
 */
internal fun matchHeaderText(match: CricketMatch): String {
    if (match.seriesName.isBlank()) return "${match.matchTitle} · ${match.matchType}"
    val desc = when {
        match.matchDesc.isBlank() -> match.matchType
        match.matchType.isBlank() || match.matchDesc.contains(match.matchType, ignoreCase = true) -> match.matchDesc
        else -> "${match.matchDesc}, ${match.matchType}"
    }
    return listOf(desc, match.seriesName).filter { it.isNotBlank() }.joinToString(" · ")
}

/** One-utterance TalkBack description so the row reads as a unit, not fragments. */
private fun matchCardDescription(match: CricketMatch): String = buildString {
    append(match.matchTitle)
    val team1 = match.teams.getOrNull(0)
    val team2 = match.teams.getOrNull(1)
    if (team1 != null && team2 != null) {
        append(". ")
        append(team1.name)
        if (team1.score.isNotBlank()) append(" ${team1.score}")
        append(" versus ")
        append(team2.name)
        if (team2.score.isNotBlank()) append(" ${team2.score}")
    }
    if (match.currentStatus.isNotBlank()) {
        append(". ")
        append(match.currentStatus)
    }
}

private val HEADER_HEIGHT = 28.dp
