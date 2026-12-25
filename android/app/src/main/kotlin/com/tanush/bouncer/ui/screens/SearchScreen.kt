package com.tanush.bouncer.ui.screens

import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.data.SearchRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.NewsArticleData
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.HistoryCoverageNotice
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.PlayerLookupState
import com.tanush.bouncer.viewmodels.SearchTab
import com.tanush.bouncer.viewmodels.SearchViewModel

/** Rows per section on the All tab; the rest are one tap away on the section's own tab. */
private const val ALL_TAB_MATCHES = 3
private const val ALL_TAB_TEAMS = 3
private const val ALL_TAB_PLAYERS = 4
private const val ALL_TAB_SERIES = 3
private const val ALL_TAB_NEWS = 3
private const val ALL_TAB_PAST = 3

/** Shorter queries show suggestions, not results. */
private const val MIN_QUERY_LENGTH = 2

/** Lines a notice on the page up with the text inside the cards. */
internal val NOTICE_INDENT = 8.dp

/** Everything a result row can do, bundled so the list builders stay readable. */
internal class SearchActions(
    val onMatch: (CricketMatch) -> Unit,
    val onTeam: (String) -> Unit,
    val onPlayer: (String, String?) -> Unit,
    val onHistoryPlayer: (id: String, name: String) -> Unit,
    val onNews: (NewsArticleData) -> Unit,
    val onSeries: (String) -> Unit,
    val onSeeAll: (SearchTab) -> Unit,
)

/** Everything the result list renders from, as one value. */
private class SearchListState(
    val query: String,
    val results: SearchRepository.SearchResults,
    val selectedTab: SearchTab,
    val isLoading: Boolean,
    val playerLookup: PlayerLookupState,
    val error: String?,
    val recentQueries: List<String>,
    val suggestions: List<String>,
    val suggestionsAreLive: Boolean,
) {
    /** The online lookup's row shows on the tabs that list players, while it runs or has failed. */
    val showPlayerLookup: Boolean
        get() = playerLookup != PlayerLookupState.IDLE && selectedTab in PLAYER_TABS
}

private val PLAYER_TABS = setOf(SearchTab.ALL, SearchTab.PLAYERS)

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    matches: List<CricketMatch>,
    news: List<NewsArticleData>,
    onMatchClick: (CricketMatch) -> Unit,
    onPlayerClick: (name: String, cricbuzzId: String?) -> Unit,
    onHistoryPlayerClick: (id: String, name: String) -> Unit,
    onTeamClick: (String) -> Unit,
    onSeriesClick: (String) -> Unit,
    onNewsClick: (NewsArticleData) -> Unit,
    onBackClick: () -> Unit,
    initialTab: SearchTab? = null,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val state = collectSearchListState(viewModel)
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    // Focus the field on first entry only. Requesting it on every composition reopened the
    // keyboard over the results each time the user came back from a match or a player.
    var focusRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focusRequested) {
            focusRequested = true
            focusRequester.requestFocus()
        }
        viewModel.loadRecentQueries()
    }
    LaunchedEffect(initialTab) { initialTab?.let(viewModel::applyInitialTab) }
    LaunchedEffect(matches, news) { viewModel.onSourcesChanged(matches, news) }
    StartAtTop(listState, state.query, state.selectedTab, onScroll = { keyboardController?.hide() })

    // Leaving for a result records the query and puts the keyboard away first.
    val leave: (() -> Unit) -> Unit = { action ->
        viewModel.onSearchSubmitted(state.query)
        keyboardController?.hide()
        focusManager.clearFocus()
        action()
    }
    val actions = SearchActions(
        onMatch = { leave { onMatchClick(it) } }, onTeam = { leave { onTeamClick(it) } },
        onPlayer = { name, id -> leave { onPlayerClick(name, id) } },
        onHistoryPlayer = { id, name -> leave { onHistoryPlayerClick(id, name) } },
        onNews = { leave { onNewsClick(it) } }, onSeries = { leave { onSeriesClick(it) } },
        onSeeAll = viewModel::onTabSelected,
    )

    Scaffold(
        containerColor = BouncerThemeV2.colors.background,
        topBar = {
            SearchTopBar(
                query = state.query,
                busy = state.isLoading || state.playerLookup == PlayerLookupState.SEARCHING,
                focusRequester = focusRequester,
                viewModel = viewModel,
                onBack = onBackClick,
                onSubmit = { keyboardController?.hide() },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            // The first page of results is every kind at once; the tabs come with asking for all of one.
            if (state.query.length >= MIN_QUERY_LENGTH && state.selectedTab != SearchTab.ALL) {
                SearchResultsTabRow(state.selectedTab, state.results, viewModel::onTabSelected)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = CARD_GAP),
            ) {
                searchBody(state, viewModel, actions)
            }
        }
    }
}

/**
 * Players come from the network, after the rest, and go in at the top. A list follows the row it was showing,
 * which left them out of sight above it until the reader happened to scroll up.
 */
@Composable
private fun StartAtTop(listState: LazyListState, query: String, tab: SearchTab, onScroll: () -> Unit) {
    var scrolled by rememberSaveable(query, tab) { mutableStateOf(false) }
    LaunchedEffect(listState, query, tab) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) {
                scrolled = true
                onScroll()
            }
        }
    }
    SideEffect { if (!scrolled) listState.requestScrollToItem(0) }
}

@Composable
private fun collectSearchListState(viewModel: SearchViewModel): SearchListState {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val playerLookup by viewModel.playerLookup.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val recentQueries by viewModel.recentQueries.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val suggestionsAreLive by viewModel.suggestionsAreLive.collectAsStateWithLifecycle()
    val looking = isLoading || selectedTab == SearchTab.PLAYERS && playerLookup != PlayerLookupState.IDLE
    return SearchListState(
        query, results, shownTab(selectedTab, results, looking), isLoading, playerLookup, error,
        recentQueries, suggestions, suggestionsAreLive,
    )
}

@Composable
private fun SearchTopBar(
    query: String,
    busy: Boolean,
    focusRequester: FocusRequester,
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    Column {
        SearchBarHeader(
            query = query,
            onQueryChange = viewModel::onQueryChange,
            onClear = { viewModel.onQueryChange("") },
            onBack = onBack,
            onSearch = {
                if (query.isNotBlank()) {
                    viewModel.onSearchSubmitted(query)
                    onSubmit()
                }
            },
            focusRequester = focusRequester,
        )
        // Visible for the online player leg too, which used to run with no indicator and then
        // drop players into the list with no warning.
        AnimatedVisibility(visible = busy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colors.primaryText,
                trackColor = colors.surfaceVariant,
            )
        }
    }
}

/** Suggestions before typing; then an error, an empty state, or the results. */
private fun LazyListScope.searchBody(state: SearchListState, viewModel: SearchViewModel, actions: SearchActions) {
    val displayResults = displayResultsFor(state.selectedTab, state.results)
    when {
        state.query.length < MIN_QUERY_LENGTH -> searchSuggestions(state, viewModel)
        state.error != null && displayResults.isEmpty -> item(key = "search_error") {
            EmptyStateV2(
                title = stringResource(R.string.search_error_title),
                icon = Icons.Outlined.CloudOff,
                subtitle = state.error,
                onRetry = { viewModel.onQueryChange(state.query) },
            )
        }
        displayResults.isEmpty && !state.showPlayerLookup && !state.isLoading -> item(key = "no_results") {
            NoResultsMessage(
                query = state.query,
                suggestion = state.results.suggestion,
                onSuggestion = viewModel::onQueryChange,
                onClear = { viewModel.onQueryChange("") },
            )
        }
        else -> {
            displayResults.suggestion?.let { suggestion ->
                suggestionBanner(suggestion) { viewModel.onQueryChange(suggestion) }
            }
            searchResults(
                results = displayResults,
                compact = state.selectedTab == SearchTab.ALL,
                query = state.query,
                playerLookup = state.playerLookup.takeIf { state.showPlayerLookup },
                actions = actions,
            )
            item(key = "bottom") { Spacer(Modifier.height(80.dp)) }
        }
    }
}

private fun LazyListScope.suggestionBanner(suggestion: String, onClick: () -> Unit) {
    item(key = "suggestion") {
        CardRow(first = true, last = true) {
            SearchSuggestionRow(
                text = suggestion,
                onClick = onClick,
                icon = {
                    Text(
                        stringResource(R.string.search_did_you_mean),
                        style = BouncerThemeV2.typography.bodyMedium,
                        color = BouncerThemeV2.colors.textSecondary,
                    )
                },
            )
        }
    }
}

private fun LazyListScope.searchSuggestions(state: SearchListState, viewModel: SearchViewModel) {
    val recentQueries = state.recentQueries
    val suggestionsAreLive = state.suggestionsAreLive
    val onQuery: (String) -> Unit = viewModel::onQueryChange
    if (recentQueries.isNotEmpty()) {
        searchCard(
            items = recentQueries.distinct(),
            keyPrefix = "recent",
            rowKey = { _, q -> "recent_$q" },
            title = { stringResource(R.string.search_recent_title) },
            trailing = { CardAction(stringResource(R.string.action_clear_short), viewModel::clearRecentQueries) },
        ) { q ->
            SearchSuggestionRow(
                text = q,
                onClick = { onQuery(q) },
                onRemove = { viewModel.removeRecentQuery(q) },
                icon = { SuggestionIcon(Icons.Default.History) },
            )
        }
    }

    if (state.suggestions.isEmpty()) return
    searchCard(
        items = state.suggestions.distinct(),
        keyPrefix = "suggest",
        rowKey = { _, s -> "suggest_$s" },
        title = {
            stringResource(if (suggestionsAreLive) R.string.search_live_now_title else R.string.search_trending_title)
        },
    ) { suggestion ->
        SearchSuggestionRow(
            text = suggestion,
            onClick = { onQuery(suggestion) },
            icon = {
                // Red is reserved for live; a trending term is not live.
                if (suggestionsAreLive) {
                    Icon(
                        Icons.Filled.Circle,
                        contentDescription = null,
                        modifier = Modifier.size(8.dp),
                        tint = BouncerThemeV2.colors.live,
                    )
                } else {
                    SuggestionIcon(Icons.Default.Star)
                }
            },
        )
    }
}

@Composable
private fun SuggestionIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = BouncerThemeV2.colors.textSecondary)
}

/**
 * Emits the result sections ordered by their best member's relevance.
 *
 * `sortedByDescending` is stable, so ties keep the declaration order below — the old fixed
 * Matches → Teams → Players → News → Tournaments precedence survives exactly where relevance has
 * nothing to say. When [compact] (the All tab) each section shows its first few rows and a "See all"
 * that opens its own tab: ten full match cards pushed every other kind of result off the screen.
 */
private fun LazyListScope.searchResults(
    results: SearchRepository.SearchResults,
    compact: Boolean,
    query: String,
    playerLookup: PlayerLookupState?,
    actions: SearchActions,
) {
    fun limit(all: Int) = if (compact) all else Int.MAX_VALUE
    val subject = searchSubjectOf(query, results.teams)
    results.headToHead?.let { headToHeadItems(it) }
    listOfNotNull(
        matchesSection(results.matches, limit(ALL_TAB_MATCHES), compact, subject, actions),
        pastMatchesSection(results.pastMatches, limit(ALL_TAB_PAST), compact, actions),
        teamsSection(results, limit(ALL_TAB_TEAMS), compact, actions),
        playersSection(results.players, limit(ALL_TAB_PLAYERS), compact, query, playerLookup, actions),
        pastPlayersSection(results.pastPlayers, limit(ALL_TAB_PAST), compact, query, actions),
        newsSection(results.news, limit(ALL_TAB_NEWS), compact, query, actions),
        seriesSection(results.series, limit(ALL_TAB_SERIES), compact, query, actions),
    ).sortedByDescending { it.score }.forEach { it.emit(this) }
    results.coverageNotice?.let { notice ->
        item(key = "coverage_notice") { HistoryCoverageNotice(notice, Modifier.padding(horizontal = NOTICE_INDENT)) }
    }
}
