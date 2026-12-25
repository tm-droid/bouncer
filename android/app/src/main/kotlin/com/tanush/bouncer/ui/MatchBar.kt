package com.tanush.bouncer.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.isCricsheetOnly
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.ShareCardData
import com.tanush.bouncer.ui.components.ShareCardGenerator
import com.tanush.bouncer.ui.components.v2.TAB_EDGE
import com.tanush.bouncer.ui.components.v2.TabLabel
import com.tanush.bouncer.ui.components.v2.TabUnderline
import com.tanush.bouncer.ui.components.v2.matchShareText
import com.tanush.bouncer.ui.screens.matchdetail.v2.MatchTab
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.utils.rememberHapticFeedback
import kotlinx.coroutines.launch

// The match screen's bar: following the match, the two things done once in a while, and the tabs.

/** The bell, gold while the match is followed, and a menu with sharing and reminders. */
@Composable
internal fun MatchBarActions(match: CricketMatch, isFollowing: Boolean, onFollow: () -> Unit, onRemind: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHapticFeedback()
    val hapticEnabled = remember { PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true) }
    val pressed: (() -> Unit) -> Unit = { action ->
        if (hapticEnabled) haptics.click()
        action()
    }
    // A Cricsheet-only match is long over and has no id any alert could name.
    val alertable = !match.isCricsheetOnly
    if (alertable) {
        IconButton(onClick = { pressed(onFollow) }) { FollowBell(isFollowing) }
    }
    MoreMenu(match, onRemind = onRemind.takeIf { alertable && match.isUpcoming }, pressed = pressed)
}

@Composable
private fun FollowBell(isFollowing: Boolean) {
    val colors = BouncerThemeV2.colors
    if (isFollowing) {
        Icon(Icons.Filled.Notifications, stringResource(R.string.match_stop_live_updates), tint = colors.gold)
    } else {
        Icon(Icons.Outlined.Notifications, stringResource(R.string.match_follow_live_updates), tint = colors.onSurface)
    }
}

@Composable
private fun MoreMenu(match: CricketMatch, onRemind: (() -> Unit)?, pressed: (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { pressed { open = true } }, enabled = !sharing) {
            if (sharing) {
                val preparing = stringResource(R.string.share_card_preparing)
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).semantics { contentDescription = preparing },
                    strokeWidth = 2.dp,
                    color = BouncerThemeV2.colors.onSurface,
                )
            } else {
                Icon(Icons.Filled.MoreVert, stringResource(R.string.match_more_actions), tint = BouncerThemeV2.colors.onSurface)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_share)) },
                onClick = {
                    open = false
                    sharing = true
                    scope.launch {
                        // Cleared on every exit: a failure used to leave the spinner on.
                        try {
                            shareMatchCard(context, match)
                        } finally {
                            sharing = false
                        }
                    }
                },
            )
            if (onRemind != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_set_reminder)) },
                    onClick = {
                        open = false
                        onRemind()
                    },
                )
            }
        }
    }
}

/**
 * The tabs at the foot of the black header. Its own composable so that the page is read here: read in
 * the screen, each swipe recomposed the header and every tab's inputs with the row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MatchTabRow(
    tabs: List<MatchTab>,
    pagerState: PagerState,
    title: (MatchTab) -> Int,
    onTabClick: (Int) -> Unit,
) {
    val colors = BouncerThemeV2.colors
    PrimaryScrollableTabRow(
        selectedTabIndex = pagerState.currentPage,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        edgePadding = TAB_EDGE,
        minTabWidth = 0.dp,
        indicator = { TabUnderline(Modifier.tabIndicatorOffset(pagerState.currentPage, matchContentSize = true)) },
        divider = {},
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = pagerState.currentPage == index
            Tab(
                selected = selected,
                onClick = { onTabClick(index) },
                text = { TabLabel(stringResource(title(tab)), selected) },
            )
        }
    }
}

/** Renders the share card for [match] and opens the share sheet with the score text beside it. */
private suspend fun shareMatchCard(context: Context, match: CricketMatch) {
    val t1 = match.teams.getOrNull(0)
    val t2 = match.teams.getOrNull(1)
    val data = ShareCardData(
        team1Name = t1?.acronym?.ifEmpty { t1.name.take(3) } ?: "T1",
        team2Name = t2?.acronym?.ifEmpty { t2.name.take(3) } ?: "T2",
        team1Score = t1?.score ?: "-",
        team2Score = t2?.score,
        matchStatus = match.currentStatus.ifBlank { match.status },
        matchType = match.matchType,
        venue = match.venue,
        winProbability = match.winProbabilityFraction,
        drawProbability = match.winProbabilityDraw?.let { (it / PERCENT).toFloat() } ?: 0f,
        isLive = match.isLive,
        team1FullName = t1?.name,
        team2FullName = t2?.name,
    )
    val bitmap = ShareCardGenerator.generateShareBitmap(data, typeface = ResourcesCompat.getFont(context, R.font.nunito_bold))
    ShareCardGenerator.shareBitmap(context, bitmap, matchShareText(match))
}

private const val PERCENT = 100.0
