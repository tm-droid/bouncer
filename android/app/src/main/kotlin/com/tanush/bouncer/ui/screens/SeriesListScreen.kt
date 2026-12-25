package com.tanush.bouncer.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Series
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.LARGE_FONT_SCALE
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.ScreenState
import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.components.v2.TextMenuV2
import com.tanush.bouncer.ui.components.v2.TextTabBarV2
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.components.v2.screenStateOf
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.SeriesListViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Series tab: what is on now, what is under way, and what is coming.
 *
 * [matches] is every match the app has fetched lately. A series' own page is not read for the list, so this
 * is where "Renegades need 73 from 68" comes from; without it each row shows the series' dates.
 */
@Composable
fun SeriesListScreen(
    onSeriesClick: (String) -> Unit,
    viewModel: SeriesListViewModel = viewModel(),
    // Null on the Series tab, which has no back destination.
    onBackClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    matches: StateFlow<List<CricketMatch>> = NO_MATCHES,
) {
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    var selectedFilter by rememberSaveable { mutableStateOf(FILTER_ALL) }

    Scaffold(
        topBar = { SeriesTopBar(onBackClick, onSearchClick) },
        containerColor = BouncerThemeV2.colors.background,
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            SeriesModeBar(
                mode = mode,
                onModeSelected = viewModel::selectMode,
                years = viewModel.archiveYears,
                selectedYear = selectedYear,
                onYearSelected = viewModel::selectYear,
                selectedFilter = selectedFilter,
                onFilterSelected = { selectedFilter = it },
            )
            PullRefreshWrapperV2(isRefreshing = isLoading, onRefresh = viewModel::retry) {
                SeriesListBody(
                    viewModel = viewModel,
                    matches = matches,
                    selectedFilter = selectedFilter,
                    onFilterSelected = { selectedFilter = it },
                    onSeriesClick = onSeriesClick,
                )
            }
        }
    }
}

@Composable
private fun SeriesTopBar(onBackClick: (() -> Unit)?, onSearchClick: (() -> Unit)?) {
    BouncerTopBarV2(
        title = stringResource(R.string.series_series),
        showBack = onBackClick != null,
        onBack = onBackClick,
        actions = {
            if (onSearchClick != null) {
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search))
                }
            }
        },
    )
}

/** Current / Past, with the kind of series, and on Past the year, as menus at the end of the row. */
@Composable
private fun SeriesModeBar(
    mode: SeriesListViewModel.Mode,
    onModeSelected: (SeriesListViewModel.Mode) -> Unit,
    years: List<Int>,
    selectedYear: Int,
    onYearSelected: (Int) -> Unit,
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
) {
    val modes = SeriesListViewModel.Mode.entries
    // Two menus at a large font leave the tabs no room, so they take a line of their own.
    val menusBelow = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val menus: @Composable () -> Unit = {
        if (mode == SeriesListViewModel.Mode.PAST) {
            TextMenuV2(
                label = selectedYear.toString(),
                options = years,
                selected = selectedYear,
                optionLabel = { it.toString() },
                onSelect = onYearSelected,
            )
        }
        TextMenuV2(
            label = selectedFilter,
            options = SERIES_FILTER_OPTIONS,
            selected = selectedFilter,
            optionLabel = { it },
            onSelect = onFilterSelected,
        )
    }
    TextTabBarV2(
        tabs = listOf(stringResource(R.string.series_current), stringResource(R.string.series_past)),
        selectedIndex = modes.indexOf(mode),
        onSelect = { onModeSelected(modes[it]) },
        trailing = { if (!menusBelow) menus() },
    )
    if (menusBelow) {
        Row(
            modifier = Modifier.fillMaxWidth().background(BouncerThemeV2.colors.topBar),
            horizontalArrangement = Arrangement.End,
        ) { menus() }
    }
}

@Composable
private fun SeriesListBody(
    viewModel: SeriesListViewModel,
    matches: StateFlow<List<CricketMatch>>,
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    onSeriesClick: (String) -> Unit,
) {
    val allSeries by viewModel.series.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    // Fade between skeleton/error/empty/content instead of hard-swapping.
    // Opacity-only, so it stays on under reduced motion (shorter spec).
    Crossfade(
        targetState = screenStateOf(allSeries.isNotEmpty(), isLoading, failure),
        animationSpec = stateFadeSpec(),
        label = "seriesListState",
    ) { state ->
        when (state) {
            ScreenState.Loading -> DelayedSkeleton(isLoading) {
                Column(Modifier.fillMaxSize()) { SeriesListSkeleton() }
            }
            is ScreenState.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                FailedState(state.kind, viewModel::retry)
            }
            ScreenState.Empty -> NoSeries(viewModel)
            is ScreenState.Content, is ScreenState.ContentWithBanner -> Column(Modifier.fillMaxSize()) {
                if (state is ScreenState.ContentWithBanner) StaleDataBanner(state.kind, state.savedAtMs, viewModel::retry)
                SeriesCards(allSeries, mode, matches, selectedFilter, onFilterSelected, onSeriesClick)
            }
        }
    }
}

@Composable
private fun SeriesCards(
    allSeries: List<Series>,
    mode: SeriesListViewModel.Mode,
    matches: StateFlow<List<CricketMatch>>,
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    onSeriesClick: (String) -> Unit,
) {
    val filtered = remember(allSeries, mode, selectedFilter) {
        val placed = if (mode == SeriesListViewModel.Mode.PAST) allSeries else allSeries.map(::withKindFromName)
        filterSeries(placed, selectedFilter)
    }
    when {
        filtered.isEmpty() -> NoSeriesOfKind(selectedFilter, onShowAll = { onFilterSelected(FILTER_ALL) })
        mode == SeriesListViewModel.Mode.PAST -> PastSeries(filtered, onSeriesClick)
        else -> CurrentSeries(filtered, matches, onSeriesClick)
    }
}

@Composable
private fun PastSeries(series: List<Series>, onSeriesClick: (String) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = LIST_PADDING) {
        cardItems(series, key = { _, item -> item.id }) { _, item ->
            SeriesRow(item, status = null, onClick = { onSeriesClick(item.id) })
        }
    }
}

@Composable
private fun CurrentSeries(series: List<Series>, matches: StateFlow<List<CricketMatch>>, onSeriesClick: (String) -> Unit) {
    val latest by matches.collectAsStateWithLifecycle()
    val statuses = remember(latest) {
        val now = System.currentTimeMillis()
        latest.filter { it.seriesId.isNotBlank() }.groupBy { it.seriesId }.mapValues { (_, own) -> seriesStatusOf(own, now) }
    }
    val sections = remember(series, statuses) {
        val live = statuses.filterValues { it is SeriesStatus.Live || it is SeriesStatus.LiveLine }.keys
        seriesSections(series, live, LocalDate.now())
    }
    val comingUp = stringResource(R.string.series_coming_up)
    val row: @Composable (Series) -> Unit = { SeriesRow(it, statuses[it.id], onClick = { onSeriesClick(it.id) }) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = LIST_PADDING) {
        cardItems(sections.live, key = { _, item -> item.id }, titleKey = "live") { _, item -> row(item) }
        cardItems(sections.now, key = { _, item -> item.id }, titleKey = "now") { _, item -> row(item) }
        cardItems(sections.next, key = { _, item -> item.id }, title = comingUp, titleKey = "next") { _, item -> row(item) }
    }
}

/** The list has series, none of them of this kind. In a list so that a pull still refreshes. */
@Composable
private fun NoSeriesOfKind(filter: String, onShowAll: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "filter_empty") {
            EmptyStateV2(
                title = stringResource(R.string.series_no_series_found),
                subtitle = stringResource(R.string.series_none_for_filter, filter),
                icon = Icons.Outlined.EmojiEvents,
                onRetry = onShowAll,
                actionLabel = stringResource(R.string.home_show_all),
            )
        }
    }
}

@Composable
private fun NoSeries(viewModel: SeriesListViewModel) {
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val year by viewModel.selectedYear.collectAsStateWithLifecycle()
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyStateV2(
            title = stringResource(R.string.series_no_series_found),
            icon = Icons.Outlined.EmojiEvents,
            subtitle = if (mode == SeriesListViewModel.Mode.PAST) {
                stringResource(R.string.series_no_archived_series_for_year, year)
            } else {
                stringResource(R.string.series_active_cricket_series_will_appear_here)
            },
        )
    }
}

private fun stateFadeSpec(): FiniteAnimationSpec<Float> =
    if (BouncerMotion.reducedMotionEnabled) BouncerMotion.Specs.ReducedFadeIn else BouncerMotion.Specs.FadeIn

private val NO_MATCHES: StateFlow<List<CricketMatch>> = MutableStateFlow(emptyList())
private val LIST_PADDING = PaddingValues(top = CARD_GAP, bottom = 80.dp)
