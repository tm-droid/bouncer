package com.tanush.bouncer.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.NotificationInboxManager
import com.tanush.bouncer.managers.NotificationItem
import com.tanush.bouncer.ui.components.v2.BallChip
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.LINE_CREST
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.SwipeAwayRow
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * Alerts that have arrived, newest first, on the Alerts screen's Inbox tab: a card for each day. Opening it
 * marks them read, which clears the badge; the rows that were new keep their mark until the reader leaves,
 * or marking them would hide which ones they came to see. A row about a match opens it; the rows used to be
 * dead ends although each carried its id.
 */
@Composable
internal fun NotificationInbox(onOpenMatch: (String) -> Unit, onRemoved: (NotificationItem) -> Unit) {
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
            title = stringResource(R.string.people_alerts_none),
            icon = Icons.Outlined.NotificationsNone,
            subtitle = stringResource(R.string.people_alerts_none_cause),
        )
        return
    }
    val zone = ZoneId.systemDefault()
    val days = remember(items, zone) { alertsByDay(items, zone) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = CARD_GAP, bottom = BouncerThemeV2.spacing.xxl),
    ) {
        days.forEach { (day, alerts) ->
            cardItems(
                items = alerts,
                key = { _, item -> item.id },
                title = dayLabel(day, LocalDate.now(zone)),
                titleKey = day.toString(),
            ) { _, item ->
                SwipeAwayRow(onDismissed = { onRemoved(item) }) {
                    NotificationRow(
                        item = item,
                        isNew = !item.isRead || item.id in newHere,
                        onClick = if (item.matchId.isBlank()) null else { { onOpenMatch(item.matchId) } },
                    )
                }
            }
        }
    }
}

internal fun unreadIds(items: List<NotificationItem>): Set<String> =
    items.filterNot { it.isRead }.mapTo(linkedSetOf()) { it.id }

/** [items] under the day each arrived on, in the order the days first appear. */
internal fun alertsByDay(items: List<NotificationItem>, zone: ZoneId): List<Pair<LocalDate, List<NotificationItem>>> =
    items.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }.toList()

/** What happened, then the score or the detail under it, and when; a new one also has a gold dot. */
@Composable
private fun NotificationRow(item: NotificationItem, isNew: Boolean, onClick: (() -> Unit)?) {
    val colors = BouncerThemeV2.colors
    val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(item.timestamp))
    LineRow(
        title = item.title,
        detail = item.body,
        onClick = onClick,
        leading = { EventMark(item.type) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(time, style = BouncerThemeV2.typography.bodySmall, color = colors.textSecondary)
                if (isNew) NewDot()
            }
        },
    )
}

@Composable
private fun NewDot() {
    val label = stringResource(R.string.people_alert_new)
    Box(Modifier.size(8.dp).background(BouncerThemeV2.colors.batting, CircleShape).semantics { contentDescription = label })
}

/** The alert's kind: the over strip's ball for a wicket or a boundary, a plain icon for the rest. */
@Composable
private fun EventMark(type: String) {
    val ball = EVENT_BALLS[type]
    Box(Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (ball != null) {
            BallChip(ball, size = LINE_CREST)
        } else {
            Box(Modifier.size(LINE_CREST), contentAlignment = Alignment.Center) {
                Icon(eventIcon(type), contentDescription = null, Modifier.size(24.dp), tint = BouncerThemeV2.colors.textSecondary)
            }
        }
    }
}

private fun eventIcon(type: String): ImageVector = when (type) {
    "milestone" -> Icons.Outlined.Star
    "match_start" -> Icons.Outlined.PlayArrow
    "match_end" -> Icons.Outlined.Flag
    else -> Icons.Outlined.Notifications
}

/** The alerts that are about one ball, and how that ball is written. */
private val EVENT_BALLS = mapOf("wicket" to "W", "six" to "6", "four" to "4")
