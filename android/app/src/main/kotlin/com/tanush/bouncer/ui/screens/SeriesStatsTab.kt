package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.models.SeriesStats
import com.tanush.bouncer.models.SeriesStatsTable
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.ShimmerTableRows
import com.tanush.bouncer.ui.components.v2.TextMenuV2
import com.tanush.bouncer.viewmodels.SeriesDetailViewModel
import com.tanush.bouncer.viewmodels.SeriesTabState

/** A series' player stats: which one, in which format, and the table. */
@Composable
internal fun SeriesStatsTab(viewModel: SeriesDetailViewModel, onPlayerClick: (name: String, cricbuzzId: String?) -> Unit) {
    val state by viewModel.stats.collectAsStateWithLifecycle()
    val selectedType by viewModel.selectedStatType.collectAsStateWithLifecycle()
    val selectedFormat by viewModel.selectedFormat.collectAsStateWithLifecycle()

    when (val s = state) {
        SeriesTabState.Loading -> SeriesLoading {
            BouncerCard { ShimmerTableRows() }
        }
        is SeriesTabState.Error -> FailedState(s.kind, viewModel::retryStats, Modifier.fillMaxSize())
        SeriesTabState.Empty -> EmptyStateV2(
            icon = Icons.Outlined.BarChart,
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.series_no_stats_yet),
            subtitle = stringResource(R.string.series_stats_appear_once_played),
        )
        is SeriesTabState.Loaded -> StatsContent(
            stats = s.data,
            selectedType = selectedType ?: s.data.selectedType,
            selectedFormat = selectedFormat,
            onTypeSelected = viewModel::selectStatType,
            onFormatSelected = viewModel::selectFormat,
            onPlayerClick = onPlayerClick,
        )
    }
}

@Composable
private fun StatsContent(
    stats: SeriesStats,
    selectedType: String,
    selectedFormat: String?,
    onTypeSelected: (String) -> Unit,
    onFormatSelected: (String) -> Unit,
    onPlayerClick: (name: String, cricbuzzId: String?) -> Unit,
) {
    val table = stats.tables.firstOrNull { it.format == selectedFormat } ?: stats.tables.firstOrNull()
    val currentType = stats.types.firstOrNull { it.value == selectedType }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MENU_EDGE),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (stats.types.isNotEmpty()) {
                TextMenuV2(
                    label = currentType?.header ?: selectedType,
                    options = stats.types,
                    selected = currentType,
                    optionLabel = { it.header },
                    onSelect = { onTypeSelected(it.value) },
                    sectionOf = { it.category.ifBlank { null } },
                )
            }
            Spacer(Modifier.weight(1f))
            // Only a multi-format series has a choice to offer.
            if (stats.tables.size > 1) {
                TextMenuV2(
                    label = table?.format.orEmpty(),
                    options = stats.tables.map { it.format },
                    selected = table?.format,
                    optionLabel = { it },
                    onSelect = onFormatSelected,
                )
            }
        }
        if (table == null || table.rows.isEmpty()) {
            EmptyStateV2(
                modifier = Modifier.fillMaxSize(),
                icon = Icons.Outlined.BarChart,
                title = currentType?.header ?: stringResource(R.string.series_no_stats_yet),
                subtitle = stringResource(R.string.series_no_players_for_stat),
            )
        } else {
            StatsTable(table, selectedType, onPlayerClick)
        }
    }
}

/**
 * Name column fixed, figures scrolling sideways together: a Most Wickets table is nine figures wide,
 * which does not fit a phone. Every row shares one [ScrollState], so the columns stay aligned. The figure
 * the table is ranked by comes first and bold: Cricbuzz has it anywhere, "Most Wickets" in the fifth.
 */
@Composable
private fun StatsTable(
    source: SeriesStatsTable,
    statType: String,
    onPlayerClick: (name: String, cricbuzzId: String?) -> Unit,
) {
    val ranked = remember(source, statType) { rankedColumn(statType, source.headers.drop(1)) }
    val table = remember(source, ranked) { rankedFirst(source, ranked) }
    val scroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val listState = rememberSaveable(statType, table.format, saver = LazyListState.Saver) { LazyListState() }
    val figureHeaders = table.headers.drop(1)
    // Descending on the first tap of a column, ascending on the second; a new stat starts unsorted.
    var sortColumn by rememberSaveable(statType, table.format) { mutableIntStateOf(NO_SORT) }
    var descending by rememberSaveable(statType, table.format) { mutableStateOf(true) }
    val rows = remember(table.rows, sortColumn, descending) { sortedStatRows(table.rows, sortColumn, descending) }
    val keys = remember(rows) { statRowKeys(rows) }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 80.dp)) {
        item(key = "header") {
            CardRow(first = true, last = false) {
                StatsHeaderRow(
                    name = table.headers.firstOrNull().orEmpty(),
                    cells = figureHeaders,
                    scroll = scroll,
                    sortColumn = sortColumn,
                    descending = descending,
                    onSort = { column ->
                        if (column == sortColumn) {
                            descending = !descending
                        } else {
                            sortColumn = column
                            descending = true
                        }
                    },
                )
            }
        }
        itemsIndexed(rows, key = { i, _ -> keys[i] }) { i, row ->
            CardRow(first = false, last = i == rows.lastIndex) {
                StatsRow(
                    rank = i + 1,
                    name = row.playerName,
                    cells = row.cells,
                    scroll = scroll,
                    boldColumn = when {
                        sortColumn != NO_SORT -> sortColumn
                        ranked >= 0 -> 0
                        else -> NO_SORT
                    },
                    // The row's Cricbuzz id goes with the name, so two players sharing a name open the right one.
                    modifier = Modifier.clickable { onPlayerClick(row.playerName, row.playerId.ifBlank { null }) },
                )
            }
        }
    }
}

/** With the menu button's own padding, lines its label up with the text of the card below. */
private val MENU_EDGE = 12.dp
