package com.tanush.bouncer.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.MatchSubscriptionManager
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.SavedListLine
import com.tanush.bouncer.ui.components.v2.ScreenState
import com.tanush.bouncer.ui.components.v2.ShimmerMatchCard
import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.components.v2.noticeItem
import com.tanush.bouncer.ui.components.v2.screenStateOf
import com.tanush.bouncer.ui.screens.dayLabel
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.bouncerScreenBackground
import com.tanush.bouncer.viewmodels.LiveActivityViewModel
import com.tanush.bouncer.viewmodels.LoadingState
import com.tanush.bouncer.viewmodels.STATUS_ALL
import com.tanush.bouncer.viewmodels.statusesToFetch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * Home: the followed teams first, then every match there is.
 *
 * "For you" leads with one match on black, then what the followed sides did and do next, then the rest by
 * competition ([forYouItems]). The other tabs are whole lists of one kind, a card per competition.
 */
@Composable
fun HomeScreenV2(
    viewModel: LiveActivityViewModel,
    onMatchClick: (CricketMatch) -> Unit,
    onSearchClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
) {
    val (filters, onFiltersChanged) = rememberHomeFilters(viewModel)
    val selectedStatus by viewModel.selectedStatus.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(HomeTab.ForYou) }
    val selectTab = { next: HomeTab ->
        tab = next
        viewModel.setAndFetchMatches(next.status)
    }
    // The ViewModel starts on its own list, and outlives this screen: bring it to the tab on show.
    LaunchedEffect(tab) {
        if (viewModel.selectedStatus.value != tab.status) viewModel.setAndFetchMatches(tab.status)
    }
    val currentOnMatchClick by rememberUpdatedState(onMatchClick)
    val openMatch = remember { { match: CricketMatch -> currentOnMatchClick(match) } }
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { HomeHeader(tab, selectTab, filters, onFiltersChanged, onNotificationsClick, onSearchClick) },
        containerColor = BouncerThemeV2.colors.background,
    ) { innerPadding ->
        PullRefreshWrapperV2(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshMatches() },
            modifier = Modifier.padding(innerPadding),
        ) {
            HomeMatchList(
                tab = tab,
                feed = rememberHomeFeed(viewModel, filters, ready = selectedStatus == tab.status, status = tab.status),
                filtered = if (filters.active) FilteredList(filters.displayLabel()) { onFiltersChanged(HomeFilters()) } else null,
                scrollKey = tab to filters,
                onMatchClick = openMatch,
                onRetry = { viewModel.refreshMatches() },
                onSeeUpcoming = { selectTab(HomeTab.Upcoming) }.takeIf { tab == HomeTab.Live },
            )
        }
    }
}

/** One tab's list and how it stands. */
private class HomeFeed(
    val matches: List<CricketMatch>,
    val state: ScreenState,
    val isLoading: Boolean,
    /** Set while a list from hours ago is standing in for one still being fetched. */
    val updatingSinceMs: Long?,
    val nextUp: CricketMatch?,
)

/** Not [ready] is the moment before the ViewModel has moved to this tab, when its list is still another's. */
@Composable
private fun rememberHomeFeed(viewModel: LiveActivityViewModel, filters: HomeFilters, ready: Boolean, status: String): HomeFeed {
    val currentMatches by viewModel.currentMatches.collectAsStateWithLifecycle()
    val loadingState by viewModel.loadingState.collectAsStateWithLifecycle()
    val loading by viewModel.isLoading.collectAsStateWithLifecycle()
    val allMatches by viewModel.allMatches.collectAsStateWithLifecycle()
    val savedLists by viewModel.savedLists.collectAsStateWithLifecycle()
    val favouriteNames = rememberFavouriteNames().toSet()
    val matches = remember(currentMatches, filters, favouriteNames, ready) {
        if (ready) currentMatches.narrowedBy(filters, favouriteNames) else emptyList()
    }
    // The disk cache stamps every successful fetch, so its newest stamp is when the list on screen was saved.
    val savedAtMs = remember(loadingState, status) { MatchCacheService.savedAtMs(statusesToFetch(status)) }
    // "For you" draws on all three lists: one that came back empty is not the end of it.
    val allStatuses by viewModel.allStatuses.collectAsStateWithLifecycle()
    val isLoading = loading || !ready || status == STATUS_ALL && allStatuses.isLoading
    val failure = (loadingState as? LoadingState.Error)?.kind ?: allStatuses.failure.takeIf { status == STATUS_ALL }
    return HomeFeed(
        matches = matches,
        state = screenStateOf(matches.isNotEmpty(), isLoading, failure, savedAtMs),
        isLoading = isLoading,
        updatingSinceMs = statusesToFetch(status).mapNotNull(savedLists::get).minOrNull(),
        nextUp = remember(allMatches) { nextUpcomingMatch(allMatches, System.currentTimeMillis()) },
    )
}

/** The followed teams, most-wanted first, as names are compared: trimmed and lower-cased. */
@Composable
private fun rememberFavouriteNames(): List<String> {
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    return remember(favourites) { favourites.map { it.trim().lowercase() } }
}

@Composable
private fun HomeMatchList(
    tab: HomeTab,
    feed: HomeFeed,
    filtered: FilteredList?,
    scrollKey: Any,
    onMatchClick: (CricketMatch) -> Unit,
    onRetry: () -> Unit,
    onSeeUpcoming: (() -> Unit)?,
) {
    val listState = rememberLazyListState()
    // A new tab or filter is a different list: start it at the top. Not on first composition.
    var firstKey by remember { mutableStateOf(true) }
    LaunchedEffect(scrollKey) {
        if (firstKey) firstKey = false else listState.scrollToItem(0)
    }
    val rowContext = rememberRowContext(onMatchClick)
    val favourites = rememberFavouriteNames()
    val forYou = remember(feed.matches, favourites, tab) {
        if (tab == HomeTab.ForYou) forYouOf(feed.matches, favourites, System.currentTimeMillis()) else null
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().bouncerScreenBackground(),
        contentPadding = PaddingValues(bottom = 80.dp),
    ) {
        when (val state = feed.state) {
            ScreenState.Loading -> item(key = "shimmer") { HomeSkeleton(feed.isLoading) }
            is ScreenState.Failed -> item(key = "load_error") { FailedState(state.kind, onRetry) }
            ScreenState.Empty -> homeEmptyItems(filtered, feed.nextUp, onSeeUpcoming)
            else -> {
                noticeItem { ListNotice(state, feed.updatingSinceMs, onRetry) }
                homeContentItems(tab, feed.matches, forYou, filtered, rowContext)
            }
        }
    }
}

private fun LazyListScope.homeContentItems(
    tab: HomeTab,
    matches: List<CricketMatch>,
    forYou: ForYou?,
    filtered: FilteredList?,
    rowContext: RowContext,
) {
    // The first card needs the page showing above it; a day heading brings its own space.
    item(key = "top") {
        if (filtered != null) FilteredLine(filtered) else if (!tab.byDay) Spacer(Modifier.height(CARD_GAP))
    }
    when {
        forYou != null -> forYouItems(forYou, rowContext)
        tab.byDay -> dayGroupedRows(matches, newestFirst = tab == HomeTab.Results, rowContext)
        else -> matchRows(matches, "all", rowContext)
    }
}

private val HomeTab.byDay: Boolean get() = this == HomeTab.Upcoming || this == HomeTab.Results

/** Remembered: the rows compare it by identity, and a new one each time redrew every row on every score. */
@Composable
private fun rememberRowContext(onMatchClick: (CricketMatch) -> Unit): RowContext {
    val favourites = rememberFavouriteNames()
    val subscriptions by MatchSubscriptionManager.subscriptions.collectAsStateWithLifecycle()
    val alertPrefs by MatchSubscriptionManager.alertPrefs.collectAsStateWithLifecycle()
    return remember(favourites, subscriptions, alertPrefs, onMatchClick) {
        RowContext(
            favouriteNames = favourites.toSet(),
            following = subscriptions + alertPrefs.filterValues { it.anyOn }.keys,
            onMatchClick = onMatchClick,
        )
    }
}

/** Why the list may be old: a refresh that failed, or a saved one still being replaced. */
@Composable
private fun ListNotice(state: ScreenState, updatingSinceMs: Long?, onRetry: () -> Unit) {
    if (state is ScreenState.ContentWithBanner) {
        StaleDataBanner(state.kind, state.savedAtMs, onRetry)
    } else if (updatingSinceMs != null) {
        SavedListLine(updatingSinceMs)
    }
}

@Composable
private fun HomeSkeleton(isLoading: Boolean) {
    DelayedSkeleton(isLoading) {
        Column {
            repeat(SHIMMER_ROWS) {
                ShimmerMatchCard(Modifier.padding(start = CARD_GAP, end = CARD_GAP, top = CARD_GAP))
            }
        }
    }
}

/** Home with nothing to list and no failure: a filter that emptied it, or no cricket on. */
private fun LazyListScope.homeEmptyItems(
    filtered: FilteredList?,
    nextUp: CricketMatch?,
    onSeeUpcoming: (() -> Unit)?,
) {
    when {
        // A filter that empties the list says which filter, and offers the way out. It used to
        // read "No matches found" with no action.
        filtered != null -> item(key = "empty_filtered") {
            EmptyStateV2(
                title = stringResource(R.string.home_empty_filtered_title, filtered.label),
                subtitle = stringResource(R.string.home_empty_filtered_subtitle),
                icon = Icons.Outlined.SportsCricket,
                onRetry = filtered.onShowAll,
                actionLabel = stringResource(R.string.home_show_all),
            )
        }
        // Nothing live is the usual state between matches, not a filter problem; the old copy said
        // "Try changing your filters" on an unfiltered Live tab.
        onSeeUpcoming != null -> item(key = "empty_live") {
            EmptyStateV2(
                title = stringResource(R.string.state_no_live_title),
                subtitle = nextUp?.let { nextUpCause(it) } ?: stringResource(R.string.home_empty_live_subtitle),
                icon = Icons.Outlined.SportsCricket,
                onRetry = onSeeUpcoming,
                actionLabel = stringResource(R.string.home_see_upcoming),
            )
        }
        else -> item(key = "empty") {
            EmptyStateV2(
                title = stringResource(R.string.home_empty_title),
                subtitle = stringResource(R.string.home_empty_quiet),
                icon = Icons.Outlined.SportsCricket,
            )
        }
    }
}

/** "Next: India v Australia, Tomorrow 7:30 pm." for the dated [match]. */
@Composable
private fun nextUpCause(match: CricketMatch): String {
    val zone = ZoneId.systemDefault()
    val startMs = match.startDateMs ?: return stringResource(R.string.home_empty_live_subtitle)
    val day = dayLabel(Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate(), LocalDate.now(zone))
    val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(startMs))
    val teams = match.teams.joinToString(" v ") { it.name }
    return stringResource(R.string.state_no_live_cause, teams, "$day $time")
}

private const val SHIMMER_ROWS = 5
