package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.network.PlayerSearchResult
import com.tanush.bouncer.ui.components.v2.BlackHeaderPage
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.InCardTabs
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.components.v2.pageBottomPadding
import com.tanush.bouncer.viewmodels.ComparisonSlot
import com.tanush.bouncer.viewmodels.PlayerComparisonViewModel

/** Two players on the black, and under them one format's figures side by side. */
@Composable
fun PlayerComparisonScreen(
    onBackClick: () -> Unit,
    firstPlayer: String? = null,
    firstPlayerId: String? = null,
    viewModel: PlayerComparisonViewModel = viewModel(),
) {
    // Null until the reader picks a tab; until then the first format both players have opens.
    var selectedFormat by rememberSaveable { mutableStateOf<String?>(null) }
    val slot1 by viewModel.slot1.collectAsStateWithLifecycle()
    val slot2 by viewModel.slot2.collectAsStateWithLifecycle()
    SeedFirstPlayer(viewModel, firstPlayer, firstPlayerId)

    // Which player is being searched for: 0 for neither. The page opens on the first one missing.
    var searchFor by rememberSaveable { mutableIntStateOf(slotToFill(firstPlayer, slot1, slot2)) }

    BlackHeaderPage(
        title = stringResource(R.string.player_compare),
        onBack = onBackClick,
        actions = {},
        titleAlways = true,
        name = {
            ComparisonSlots(
                slots = listOf(slot1, slot2),
                active = searchFor,
                onTap = { number -> searchFor = if (searchFor == number) 0 else number },
                onClear = { number ->
                    viewModel.clearPlayer(number)
                    searchFor = number
                },
                onRetry = viewModel::retry,
            )
        },
    ) { listModifier ->
        LazyColumn(
            modifier = listModifier.fillMaxSize(),
            contentPadding = PaddingValues(top = CARD_GAP, bottom = pageBottomPadding()),
        ) {
            if (searchFor != 0) {
                item(key = "search") {
                    PlayerSearchBox { result ->
                        viewModel.setPlayer(searchFor, stubOf(result))
                        searchFor = nextToFill(searchFor, slot2)
                    }
                }
            }
            comparisonItems(slot1, slot2, selectedFormat) { selectedFormat = it }
        }
    }
}

private fun nextToFill(filled: Int, slot2: ComparisonSlot): Int = if (filled == 1 && slot2 == ComparisonSlot.Empty) 2 else 0

/**
 * Opened from a player's page: that player is the first of the two, not a blank slot to search. Seeded once:
 * a rotation after the reader cleared slot 1 must not put the player back.
 */
@Composable
private fun SeedFirstPlayer(viewModel: PlayerComparisonViewModel, name: String?, id: String?) {
    var seeded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(name) {
        if (seeded) return@LaunchedEffect
        seeded = true
        if (!name.isNullOrBlank() && viewModel.slot1.value == ComparisonSlot.Empty) {
            viewModel.setPlayer(1, PlayerProfile(id = id.orEmpty(), name = name, country = "", role = ""))
        }
    }
}

/** The slot the page opens its search for: the first empty one, counting [firstPlayer] as already in. */
internal fun slotToFill(firstPlayer: String?, slot1: ComparisonSlot, slot2: ComparisonSlot): Int = when {
    slot1 == ComparisonSlot.Empty && firstPlayer.isNullOrBlank() -> 1
    slot2 == ComparisonSlot.Empty -> 2
    else -> 0
}

private fun stubOf(result: PlayerSearchResult) = PlayerProfile(
    id = result.id,
    name = result.name,
    country = result.country,
    role = "",
    imageUrl = result.imageUrl,
)

private fun LazyListScope.comparisonItems(
    slot1: ComparisonSlot,
    slot2: ComparisonSlot,
    selectedFormat: String?,
    onFormatSelected: (String) -> Unit,
) {
    val player1 = (slot1 as? ComparisonSlot.Loaded)?.profile ?: return
    val player2 = (slot2 as? ComparisonSlot.Loaded)?.profile ?: return
    val formats = comparableFormats(player1.stats, player2.stats)
    val format = selectedFormat?.takeIf { it in formats } ?: defaultFormat(player1.stats, player2.stats)
    if (format == null) {
        item(key = "no_stats") {
            EmptyStateV2(
                title = stringResource(R.string.compare_no_stats_title),
                subtitle = stringResource(R.string.compare_no_stats_cause),
                icon = Icons.Outlined.BarChart,
            )
        }
        return
    }
    item(key = "comparison") {
        Column(Modifier.cardPart(first = true, last = true)) {
            InCardTabs(formats, format, onFormatSelected)
            ComparisonTable(player1, player2, format)
        }
    }
}

@Composable
private fun ComparisonTable(player1: PlayerProfile, player2: PlayerProfile, format: String) {
    val stats1 = player1.stats[format]
    val stats2 = player2.stats[format]
    if (stats1 == null || stats2 == null) {
        // The tab exists because one of them has the format, so this names the one who does not.
        val missing = if (stats1 == null) player1.name else player2.name
        EmptyStateV2(
            title = stringResource(R.string.compare_no_record_title, missing, format),
            subtitle = stringResource(R.string.compare_no_record_cause),
            icon = Icons.Outlined.BarChart,
        )
        return
    }
    val rows = remember(stats1, stats2) { buildComparisonRows(stats1, stats2) }
    rows.forEachIndexed { index, row ->
        ComparisonRow(row, player1.name, player2.name)
        if (index < rows.lastIndex) CardHairline()
    }
}
