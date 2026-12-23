package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.clickable

import androidx.compose.ui.graphics.vector.ImageVector
import com.tanush.bouncer.ui.theme.v2.BouncerColorsV2
import com.tanush.bouncer.ui.components.v2.ballChipInk
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.ui.platform.LocalContext
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.NotificationInboxManager
import com.tanush.bouncer.managers.NotificationItem
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Alerts that have arrived, newest first, on the Alerts screen's Inbox tab. Opening it marks them
 * read, which clears the badge; the rows that were new keep their unread styling until the reader
 * leaves, or marking them would hide which ones they came to see. A row about a match opens it; the
 * rows used to be dead ends although each carried its id.
 */
@Composable
internal fun NotificationInbox(onOpenMatch: (String) -> Unit, onRemoved: (NotificationItem) -> Unit) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val items by NotificationInboxManager.items.collectAsStateWithLifecycle()

    // Saved, so a rotation does not turn the new rows into read ones.
    var newHere by rememberSaveable { mutableStateOf(emptySet<String>()) }
    // Keyed on the list: an alert that arrives while the inbox is open is seen, and new, too.
    LaunchedEffect(items) {
        val unread = unreadIds(items)
        if (unread.isEmpty()) return@LaunchedEffect
        newHere = newHere + unread
        NotificationInboxManager.markAllRead()
    }

    if (items.isEmpty()) {
        EmptyStateV2(
            title = stringResource(R.string.notifications_no_notifications_yet),
            icon = Icons.Outlined.NotificationsNone,
            subtitle = stringResource(R.string.notifications_subscribe_to_matches_with_the_bell),
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = spacing.sm)) {
        items(items, key = { it.id }) { item ->
            val matchId = item.matchId
            SwipeAwayRow(onDismissed = { onRemoved(item) }) {
                Box(if (matchId.isNullOrBlank()) Modifier else Modifier.clickable { onOpenMatch(matchId) }) {
                    NotificationRow(item = item.copy(isRead = item.isRead && item.id !in newHere))
                }
            }
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = spacing.lg + CHIP + spacing.md))
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

internal fun unreadIds(items: List<NotificationItem>): Set<String> =
    items.filterNot { it.isRead }.mapTo(linkedSetOf()) { it.id }

/** A row that leaves the list when swiped either way; the caller removes it and offers Undo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeAwayRow(onDismissed: () -> Unit, content: @Composable () -> Unit) {
    val colors = BouncerThemeV2.colors
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            val dismissed = target != SwipeToDismissBoxValue.Settled
            if (dismissed) onDismissed()
            dismissed
        },
    )
    SwipeToDismissBox(
        state = state,
        backgroundContent = { Box(Modifier.fillMaxSize().background(colors.surfaceVariant)) },
    ) {
        Box(Modifier.background(colors.background)) { content() }
    }
}

/**
 * One alert: an event chip (the over strip's treatment — solid event fill, legible glyph), the
 * title and time, then the body. Unread is weight and a trailing dot. The event colour used to be a
 * small dot plus the type word written in that colour, and unread rows were tinted pills.
 */
@Composable
private fun NotificationRow(item: NotificationItem) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        EventChip(item.type)
        Spacer(Modifier.width(spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = typography.titleSmall,
                    fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(spacing.sm))
                Text(
                    text = formatTimestamp(LocalContext.current, item.timestamp),
                    style = typography.numericSmall,
                    color = colors.textSecondary,
                )
                if (!item.isRead) {
                    Spacer(Modifier.width(spacing.sm))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(colors.onSurface))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.body,
                style = typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 2,
            )
        }
    }
}

/** The alert's kind as a chip: the ball's glyph for wickets and boundaries, an icon otherwise. */
@Composable
private fun EventChip(type: String) {
    val colors = BouncerThemeV2.colors
    val (fill, glyph, icon) = eventChipSpec(type, colors)
    val ink = if (fill == colors.surfaceVariant) colors.textSecondary else ballChipInk(fill)
    Box(
        modifier = Modifier.size(CHIP).clip(BouncerThemeV2.shapes.small).background(fill),
        contentAlignment = Alignment.Center,
    ) {
        if (glyph != null) {
            Text(glyph, style = BouncerThemeV2.typography.titleSmall, fontWeight = FontWeight.Bold, color = ink)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        }
    }
}

private fun eventChipSpec(type: String, colors: BouncerColorsV2): Triple<Color, String?, ImageVector?> {
    val cricket = colors.cricket
    return when (type) {
        "wicket" -> Triple(cricket.wicket, "W", null)
        "six" -> Triple(cricket.six, "6", null)
        "four" -> Triple(cricket.four, "4", null)
        "milestone" -> Triple(cricket.milestone, null, Icons.Outlined.Star)
        "match_start" -> Triple(cricket.matchStart, null, Icons.Outlined.PlayArrow)
        "match_end" -> Triple(cricket.matchEnd, null, Icons.Outlined.Flag)
        else -> Triple(colors.surfaceVariant, null, Icons.Outlined.Notifications)
    }
}

private val CHIP = 32.dp

/**
 * Today's alerts show the time; older ones add the day. Every alert used to read as a bare
 * "7:30 PM", whatever day it came, in a 12-hour clock and the locale the file first loaded with.
 * DateUtils follows the device's 24-hour setting and current locale.
 */
private fun formatTimestamp(context: android.content.Context, ts: Long): String {
    val flags = if (DateUtils.isToday(ts)) {
        DateUtils.FORMAT_SHOW_TIME
    } else {
        DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or
            DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY
    }
    return DateUtils.formatDateTime(context, ts, flags)
}
