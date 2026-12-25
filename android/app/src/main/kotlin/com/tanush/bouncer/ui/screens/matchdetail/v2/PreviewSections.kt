package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.ComparisonRow
import com.tanush.bouncer.ui.components.premium.ordinal
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.CardText
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.MatchLine
import com.tanush.bouncer.ui.components.v2.MatchLineRow
import com.tanush.bouncer.ui.components.v2.TitledCard
import com.tanush.bouncer.ui.components.v2.resultWordsOf
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.screens.FormResult

// A fixture's own parts of the Info tab: how the sides stand, how they last did, and the team news.

private data class Comparison(val first: String, val label: String, val second: String)

/** Each side's figure under its badge in the header: the chance, the place in the table, the wins. */
internal fun LazyListScope.standingItems(match: CricketMatch, table: Pair<TableSide, TableSide>?) {
    val chance = previewChanceOf(match)
    if (match.teams.size != 2 || (chance == null && table == null)) return
    item(key = "standing_card") {
        val rows = listOfNotNull(chance?.let { chanceRow(it) }) + table?.let { tableRows(it) }.orEmpty()
        val names = teamShortName(match.teams[0].name) to teamShortName(match.teams[1].name)
        BouncerCard(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, row ->
                if (index > 0) CardHairline()
                ComparisonRow(row.first, row.label, row.second, names)
            }
        }
    }
}

@Composable
private fun chanceRow(chance: PreviewChance): Comparison = Comparison(
    first = "${chance.first}%",
    label = if (chance.draw > 0) {
        stringResource(R.string.preview_chance_draw, chance.draw)
    } else {
        stringResource(R.string.preview_chance)
    },
    second = "${chance.second}%",
)

@Composable
private fun tableRows(sides: Pair<TableSide, TableSide>): List<Comparison> {
    val (first, second) = sides.first.entry to sides.second.entry
    val place = if (first.group == second.group) R.string.preview_table_place else R.string.preview_group_place
    return listOf(
        Comparison(ordinal(first.position), stringResource(place), ordinal(second.position)),
        Comparison(
            first = stringResource(R.string.preview_count_of, first.won, first.matches),
            label = stringResource(R.string.preview_matches_won),
            second = stringResource(R.string.preview_count_of, second.won, second.matches),
        ),
    )
}

/** Read once per fixture; empty until then, and when neither side has a finished match to show. */
@Composable
internal fun rememberLastResults(match: CricketMatch): List<LastResult> {
    val results by produceState(emptyList<LastResult>(), match.id) { value = lastResultsBefore(match) }
    return results
}

/** One sentence for each side about its last match, or one between them when they met in it. */
internal fun LazyListScope.lastTimeOutItems(results: List<LastResult>) {
    if (results.isEmpty()) return
    item(key = "last_time_out") {
        TitledCard(stringResource(R.string.preview_last_time_out)) {
            results.forEachIndexed { index, last ->
                if (index > 0) CardHairline()
                MatchLineRow(lastResultLine(last))
            }
        }
    }
}

@Composable
private fun lastResultLine(last: LastResult): MatchLine {
    val side = last.match.teams[last.side]
    val phrase = when (last.result) {
        FormResult.WON -> R.string.match_line_beat
        FormResult.LOST -> R.string.preview_lost_to
        FormResult.DRAWN, FormResult.TIED, FormResult.NO_RESULT -> R.string.match_line_versus
    }
    val margin = remember(last.match) { resultWordsOf(last.match)?.takeIf { it.winner != null }?.margin }
    return MatchLine(
        title = stringResource(phrase, teamShortName(side.name), teamShortName(last.match.teams[1 - last.side].name)),
        detail = margin?.let { stringResource(R.string.match_line_by, it) } ?: last.match.currentStatus,
        team = side,
    )
}

/** The news as Cricinfo wrote it, then the way to the squads it is about. */
internal fun LazyListScope.teamNewsItems(news: String?, onOpenSquads: (() -> Unit)?) {
    if (!news.isNullOrBlank()) {
        item(key = "preview_team_news") {
            TitledCard(stringResource(R.string.squads_team_news)) { CardText(news) }
        }
    }
    if (onOpenSquads != null) {
        item(key = "preview_squads") {
            BouncerCard(Modifier.fillMaxWidth()) {
                LineRow(title = stringResource(R.string.squads_squads), detail = "", onClick = onOpenSquads)
            }
        }
    }
}
