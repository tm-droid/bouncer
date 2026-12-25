package com.tanush.bouncer.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.SavedListLine
import com.tanush.bouncer.ui.components.v2.ScreenState
import com.tanush.bouncer.ui.components.v2.ShimmerTableRows
import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.components.v2.screenStateOf
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.PointsTableViewModel

/**
 * A series' standings, as the Table tab of its series page. It used to be a screen of its
 * own that the tab only linked to — the tab looked like content and was a link — titled
 * "Tournament Standings" for every series, because the series name was never passed to it.
 *
 * A row opens its team.
 */
@Composable
fun PointsTableTab(
    seriesId: String,
    onTeamClick: (String) -> Unit,
    viewModel: PointsTableViewModel = viewModel(),
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    val savedAtMs by viewModel.savedAtMs.collectAsStateWithLifecycle()
    LaunchedEffect(seriesId) { viewModel.load(seriesId) }

    val screenState = screenStateOf(entries.isNotEmpty(), isLoading, failure, savedAtMs)
    PullRefreshWrapperV2(isRefreshing = isLoading, onRefresh = viewModel::retry) {
        Column(Modifier.fillMaxSize()) {
            if (screenState is ScreenState.ContentWithBanner) {
                StaleDataBanner(screenState.kind, screenState.savedAtMs, onRetry = viewModel::retry)
            } else {
                savedAtMs?.let { SavedListLine(it) }
            }
            // Fade between skeleton/error/content instead of hard-swapping. The banner is outside
            // it, and not a state of its own, so a failed refresh leaves the table where it was.
            Crossfade(
                targetState = if (screenState is ScreenState.ContentWithBanner) ScreenState.Content else screenState,
                animationSpec = if (BouncerMotion.reducedMotionEnabled) {
                    BouncerMotion.Specs.ReducedFadeIn
                } else {
                    BouncerMotion.Specs.FadeIn
                },
                label = "pointsTableState",
            ) { state ->
                PointsTableBody(state, entries, viewModel::retry, onTeamClick)
            }
        }
    }
}

@Composable
private fun PointsTableBody(
    state: ScreenState,
    entries: List<PointsTableEntry>,
    onRetry: () -> Unit,
    onTeamClick: (String) -> Unit,
) {
    when (state) {
        ScreenState.Loading -> DelayedSkeleton(isLoading = true) {
            Column(Modifier.fillMaxSize().padding(CARD_GAP)) {
                BouncerCard { ShimmerTableRows() }
            }
        }
        is ScreenState.Failed -> FailedState(state.kind, onRetry, Modifier.fillMaxSize())
        // Fetched fine, but the series has no table (knockouts, bilateral tours): not a failure.
        ScreenState.Empty -> EmptyStateV2(
            icon = Icons.Outlined.TableChart,
            title = stringResource(R.string.points_no_standings_available),
            subtitle = stringResource(R.string.points_no_table_for_series),
            modifier = Modifier.fillMaxSize(),
        )
        ScreenState.Content, is ScreenState.ContentWithBanner -> StandingsList(entries = entries, onTeamClick = onTeamClick)
    }
}

/** Every table of the series, a card each. Each group of several has its own heading, ranks and qualification line. */
@Composable
private fun StandingsList(entries: List<PointsTableEntry>, onTeamClick: (String) -> Unit) {
    val groups = remember(entries) { standingsGroups(entries) }
    val hasForm = remember(entries) { entries.any { lastResultsOf(it).isNotEmpty() } }
    val noResults = remember(entries) { entries.any { it.drawOrNR > 0 } }
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    var explainNrr by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = remember(maxWidth, fontScale, hasForm, noResults) {
            standingsLayout(maxWidth - CARD_GAP * 2, fontScale, hasForm, noResults)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = CARD_GAP, bottom = 80.dp),
        ) {
            groups.forEachIndexed { groupIndex, group ->
                val titled = groups.size > 1 && group.name.isNotBlank()
                if (titled) {
                    item(key = "group_$groupIndex") {
                        CardTitle(group.name, Modifier.cardPart(first = true, last = false))
                    }
                }
                item(key = "header_$groupIndex") {
                    StandingsHeader(layout, scroll, { explainNrr = true }, Modifier.cardPart(first = !titled, last = false))
                }
                standingsRows(groupIndex, group, favourites, layout, scroll, onTeamClick)
            }
            if (groups.any { it.cutoff >= 0 }) item(key = "note") { QualificationNote() }
        }
    }
    if (explainNrr) NetRunRateDialog(onDismiss = { explainNrr = false })
}

private fun LazyListScope.standingsRows(
    groupIndex: Int,
    group: StandingsGroup,
    favourites: List<String>,
    layout: StandingsLayout,
    scroll: ScrollState,
    onTeamClick: (String) -> Unit,
) {
    fun followed(index: Int): Boolean {
        val team = group.entries.getOrNull(index)?.teamName ?: return false
        return favourites.any { sameTeamName(it, team) }
    }
    itemsIndexed(group.entries, key = { index, e -> "row_${groupIndex}_${index}_${e.teamName}" }) { index, entry ->
        val last = index == group.entries.lastIndex
        StandingsRow(
            entry = entry,
            rank = entry.position.takeIf { it > 0 } ?: (index + 1),
            followed = followed(index),
            cutoffBelow = index == group.cutoff,
            hairline = !last && !followed(index) && !followed(index + 1),
            last = last,
            layout = layout,
            scroll = scroll,
            onClick = { onTeamClick(entry.teamName) },
        )
    }
}

@Composable
private fun NetRunRateDialog(onDismiss: () -> Unit) {
    val colors = BouncerThemeV2.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.points_nrr_title), style = BouncerThemeV2.typography.titleLarge) },
        text = { Text(stringResource(R.string.points_nrr_explained), style = BouncerThemeV2.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close), style = BouncerThemeV2.typography.labelLarge, color = colors.primaryText)
            }
        },
    )
}

@Composable
private fun QualificationNote() {
    Text(
        text = stringResource(R.string.points_qualification_note),
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(start = CARD_GAP + CARD_INSET, end = CARD_GAP + CARD_INSET, bottom = 12.dp),
    )
}

/** One of a series' tables. [name] is Cricbuzz's heading for it, blank on a table saved without one. */
@Immutable
internal data class StandingsGroup(val name: String, val entries: List<PointsTableEntry>) {
    val cutoff: Int = qualificationCutoff(entries)
}

/** [entries] split into the series' tables, in the order Cricbuzz lists them. */
internal fun standingsGroups(entries: List<PointsTableEntry>): List<StandingsGroup> =
    entries.groupBy { it.group }.map { (name, rows) -> StandingsGroup(name, rows) }

/** The row under which the qualification line falls: the last qualified side, if any qualified. */
internal fun qualificationCutoff(entries: List<PointsTableEntry>): Int =
    if (entries.all { it.qualified } || entries.none { it.qualified }) -1 else entries.indexOfLast { it.qualified }
