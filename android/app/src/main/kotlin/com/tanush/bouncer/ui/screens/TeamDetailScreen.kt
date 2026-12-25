package com.tanush.bouncer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.FormatRecord
import com.tanush.bouncer.data.history.HistoryRecords
import com.tanush.bouncer.data.remote.archiveSideName
import com.tanush.bouncer.data.remote.isWomensPair
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.managers.TeamLogoManager
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.network.MatchSquadsSource
import com.tanush.bouncer.network.SquadPlayer
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.BlackHeaderPage
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.FormStrip
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.SavedListLine
import com.tanush.bouncer.ui.components.v2.ScreenState
import com.tanush.bouncer.ui.components.v2.ShimmerRowsCard
import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.noticeItem
import com.tanush.bouncer.ui.components.v2.pageBottomPadding
import com.tanush.bouncer.ui.components.v2.screenStateOf
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.HapticsPreference
import com.tanush.bouncer.utils.rememberHapticFeedback
import com.tanush.bouncer.utils.shareText
import com.tanush.bouncer.viewmodels.LiveActivityViewModel
import com.tanush.bouncer.viewmodels.PointsTableViewModel
import com.tanush.bouncer.viewmodels.STATUS_ALL
import com.tanush.bouncer.viewmodels.statusesToFetch

private const val FORM_LENGTH = 5

@Composable
fun TeamDetailScreen(
    teamName: String,
    liveActivityViewModel: LiveActivityViewModel = viewModel(),
    onMatchClick: (CricketMatch) -> Unit,
    onPlayerClick: (name: String, cricbuzzId: String?) -> Unit,
    onBackClick: () -> Unit,
) {
    // Every cached status, not Home's filtered list: a team page left on the Live filter showed
    // no results at all.
    val allMatches by liveActivityViewModel.allMatches.collectAsStateWithLifecycle()
    val savedLists by liveActivityViewModel.savedLists.collectAsStateWithLifecycle()
    val load by liveActivityViewModel.allStatuses.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { liveActivityViewModel.warmAllStatuses() }
    val matches = remember(allMatches, teamName) { teamMatchesOf(allMatches, teamName) }

    // The three lists' own state, not Home's: Home loads one status at a time, and offline with
    // nothing saved its "loaded" read here as a team with no matches.
    val savedAtMs = remember(load) { MatchCacheService.savedAtMs(statusesToFetch(STATUS_ALL)) }
    val state = screenStateOf(
        hasContent = !matches.isEmpty,
        isLoading = load.isLoading || load.isRefreshing,
        failure = load.failure,
        savedAtMs = savedAtMs,
    )
    val lastXi by lastElevenFor(matches.results.firstOrNull(), teamName)
    val records by recordsFor(teamName)
    val standing = standingFor(matches, teamName)

    BlackHeaderPage(
        title = teamName,
        onBack = onBackClick,
        // Following a side is done here, on its page, rather than from a match's menu.
        actions = {
            val context = LocalContext.current
            FavouriteAction(teamName)
            IconButton(onClick = { context.shareText(teamName, subject = teamName) }) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.common_share))
            }
        },
        name = { TeamHeaderBlock(teamName, matches.results.mapNotNull { formResult(it, teamName) }.take(FORM_LENGTH)) },
    ) { listModifier ->
        PullRefreshWrapperV2(isRefreshing = load.isRefreshing, onRefresh = liveActivityViewModel::refreshAllStatuses) {
            TeamPageList(
                state = state,
                updatingSinceMs = savedLists.values.minOrNull(),
                page = TeamPage(teamName, matches, standing, records, lastXi),
                actions = TeamPageActions(onMatchClick, onPlayerClick, liveActivityViewModel::refreshAllStatuses),
                modifier = listModifier,
            )
        }
    }
}

/** The eleven from the side's latest result: one Cricbuzz page, cached for the process. */
@Composable
private fun lastElevenFor(match: CricketMatch?, teamName: String) =
    produceState(initialValue = emptyList<SquadPlayer>(), match?.id) {
        value = match?.let { lastElevenOf(it, teamName, MatchSquadsSource.get(it.id)) }.orEmpty()
    }

/** Cricsheet's results by format; empty when it has none for the side or cannot be reached. */
@Composable
private fun recordsFor(teamName: String) = produceState(initialValue = emptyList<FormatRecord>(), teamName) {
    value = HistoryRecords.team(archiveSideName(teamName), isWomensPair(teamName, "")).orEmpty()
}

/** The side's row in the table of the series it is playing, or null for a tour, which has no table. */
@Composable
private fun standingFor(matches: TeamMatches, teamName: String): PointsTableEntry? {
    val seriesId = matches.current?.seriesId?.takeIf { it.isNotBlank() && it != "0" } ?: return null
    val table: PointsTableViewModel = viewModel(key = "team_table_$seriesId")
    val entries by table.entries.collectAsStateWithLifecycle()
    LaunchedEffect(seriesId) { table.load(seriesId) }
    return remember(entries, teamName) { standingOf(entries, teamName) }
}

@Composable
private fun TeamPageList(
    state: ScreenState,
    /** When the oldest list drawn on was saved, while it is a copy from hours ago. */
    updatingSinceMs: Long?,
    page: TeamPage,
    actions: TeamPageActions,
    modifier: Modifier,
) {
    val titles = rememberTeamPageTitles(page)
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = pageBottomPadding())) {
        noticeItem {
            Column {
                Spacer(Modifier.height(CARD_GAP))
                if (state is ScreenState.ContentWithBanner) {
                    StaleDataBanner(state.kind, state.savedAtMs, actions.onRetry)
                } else if (state is ScreenState.Content && updatingSinceMs != null) {
                    SavedListLine(updatingSinceMs)
                }
            }
        }
        when (state) {
            ScreenState.Loading -> item(key = "shimmer") {
                DelayedSkeleton(isLoading = true) {
                    ShimmerRowsCard(Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP))
                }
            }
            is ScreenState.Failed -> item(key = "failed") { FailedState(state.kind, actions.onRetry) }
            ScreenState.Empty -> item(key = "no_matches") {
                EmptyStateV2(
                    icon = Icons.Outlined.SportsCricket,
                    title = stringResource(R.string.teams_no_current_matches),
                    subtitle = stringResource(R.string.people_team_no_matches, page.name),
                )
            }
            ScreenState.Content, is ScreenState.ContentWithBanner -> teamMatchItems(page, titles, actions.onMatch)
        }
        teamStandingItem(page.standing)
        teamLastXiItems(page.matches.results.firstOrNull(), page.name, page.lastXi, actions.onPlayer)
        teamRecordItems(page.records, titles.records)
    }
}

/** The badge on its white disc, the name, and how the last five went. */
@Composable
private fun TeamHeaderBlock(teamName: String, form: List<FormResult>) {
    val logoUrl = remember(teamName) { TeamLogoManager.getLogoUrl(teamName) }
    // The curated code ("IND"), not the name's initials, which made "India" "I".
    val acronym = remember(teamName) { TeamAcronymManager.getAcronym(teamName) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = CARD_GAP + CARD_INSET, end = CARD_GAP + CARD_INSET, top = 4.dp, bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamCrest(
            teamName = teamName,
            logoUrl = logoUrl,
            size = 84.dp,
            acronym = acronym,
            plated = true,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = teamName,
                style = BouncerThemeV2.typography.displayMedium,
                color = BouncerThemeV2.colors.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (form.isNotEmpty()) FormStrip(results = form, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun FavouriteAction(teamName: String) {
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isFavourite = teamName in favourites
    val hapticEnabled = HapticsPreference.enabled
    val haptics = rememberHapticFeedback()
    IconButton(
        onClick = {
            if (hapticEnabled) haptics.toggle(turningOn = !isFavourite)
            if (FavouriteTeamsManager.toggle(teamName) == null) {
                Toast.makeText(context, R.string.teams_favourites_full, Toast.LENGTH_SHORT).show()
            }
        },
    ) {
        Icon(
            imageVector = if (isFavourite) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = stringResource(if (isFavourite) R.string.teams_favourite_remove else R.string.teams_favourite_add),
            tint = if (isFavourite) BouncerThemeV2.colors.gold else BouncerThemeV2.colors.onSurface,
        )
    }
}
