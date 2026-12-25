package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.SeriesMatchDay
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.SavedListLine
import com.tanush.bouncer.ui.components.v2.ShimmerMatchCard
import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.SeriesDetailViewModel
import com.tanush.bouncer.viewmodels.SeriesTabState
import java.time.LocalDate

/** A series' matches: what is on, then the fixtures a day to a card, then the results. */
@Composable
internal fun SeriesMatchesTab(
    state: SeriesTabState<List<SeriesMatchDay>>,
    viewModel: SeriesDetailViewModel,
    onMatchClick: (CricketMatch) -> Unit,
) {
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val refreshFailure by viewModel.refreshFailure.collectAsStateWithLifecycle()
    when (state) {
        SeriesTabState.Loading -> SeriesLoading {
            repeat(SKELETON_MATCHES) { ShimmerMatchCard() }
        }
        is SeriesTabState.Error -> FailedState(state.kind, viewModel::refreshSchedule, Modifier.fillMaxSize())
        SeriesTabState.Empty -> EmptyStateV2(
            title = stringResource(R.string.state_series_empty_title),
            subtitle = stringResource(R.string.state_series_empty_cause),
            icon = Icons.Outlined.CalendarMonth,
            modifier = Modifier.fillMaxSize(),
        )
        is SeriesTabState.Loaded -> PullRefreshWrapperV2(isRefreshing, viewModel::refreshSchedule) {
            Column(Modifier.fillMaxSize()) {
                val failure = refreshFailure
                if (failure != null) {
                    StaleDataBanner(failure, state.savedAtMs, onRetry = viewModel::refreshSchedule)
                } else {
                    state.savedAtMs?.let { SavedListLine(it) }
                }
                MatchesList(state.data, onMatchClick)
            }
        }
    }
}

@Composable
private fun MatchesList(days: List<SeriesMatchDay>, onMatchClick: (CricketMatch) -> Unit) {
    val schedule = remember(days) { seriesScheduleOf(days, System.currentTimeMillis()) }
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    val results = stringResource(R.string.home_status_recent)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(top = CARD_GAP, bottom = 80.dp),
    ) {
        cardItems(schedule.live, key = { _, match -> match.id }, titleKey = "live") { _, match ->
            SeriesMatch(match, onClick = { onMatchClick(match) }) { LiveMatchBlock(match, it) }
        }
        schedule.fixtures.forEach { day -> fixtureDay(day, favourites, onMatchClick) }
        cardItems(schedule.results, key = { _, match -> match.id }, title = results, titleKey = "results") { _, match ->
            SeriesMatch(match, onClick = { onMatchClick(match) }) { ResultRow(match, it) }
        }
    }
}

/** One day's card. A day with one match has its name ("2nd T20I") beside the date; a busier one, under each row. */
private fun LazyListScope.fixtureDay(day: FixtureDay, favourites: List<String>, onMatchClick: (CricketMatch) -> Unit) {
    val only = day.matches.singleOrNull()?.let(::tellingMatchName)
    item(key = "day_${day.date ?: day.label}", contentType = "day") {
        DayTitle(day, only, Modifier.cardPart(first = true, last = false))
    }
    day.matches.forEachIndexed { index, match ->
        item(key = match.id, contentType = "fixture") {
            CardRow(first = false, last = index == day.matches.lastIndex) {
                SeriesMatch(match, onClick = { onMatchClick(match) }) {
                    FixtureRow(match, favourites, name = if (only == null) tellingMatchName(match) else null, modifier = it)
                }
            }
        }
    }
}

@Composable
private fun DayTitle(day: FixtureDay, matchName: String?, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val date = day.date?.let { fixtureDayTitle(it, LocalDate.now(), locale) } ?: day.label
    Text(
        text = listOfNotNull(date, matchName).filter { it.isNotBlank() }.joinToString(", "),
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = CARD_INSET, end = CARD_INSET, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** A tab of the series page before its data. */
@Composable
internal fun SeriesLoading(cards: @Composable () -> Unit) {
    DelayedSkeleton(isLoading = true) {
        Column(
            modifier = Modifier.fillMaxSize().padding(CARD_GAP),
            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) { cards() }
    }
}

private const val SKELETON_MATCHES = 5
