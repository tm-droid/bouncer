package com.tanush.bouncer.ui.screens.player

import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.InCardTabs
import com.tanush.bouncer.ui.components.v2.shrinkToFit
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The formats a player has figures for, as the tabs at the top of the figures card. */
internal class FormatTabs(val formats: List<String>, val selected: String, val onSelect: (String) -> Unit)

/**
 * One format's figures: the three that say most, large, then the rest as a sentence. A bowler's wickets come
 * before their runs, a specialist who has never done one of the two gets only the other, and a source without
 * boundary counts or five-wicket hauls (an older Cricsheet record) passes `hasBoundaries = false`, which
 * leaves them out instead of showing zeros.
 *
 * One card with the format tabs in it, so what they change is plain. A single format gets no tabs: they
 * would lead nowhere.
 */
internal fun LazyListScope.formatStatItems(
    stats: FormatStats?,
    tabs: FormatTabs,
    role: String = "",
    hasBoundaries: Boolean = true,
) {
    sectionCard(key = "format_stats") {
        if (tabs.formats.size > 1) {
            InCardTabs(tabs.formats, tabs.selected, tabs.onSelect)
        } else {
            CardTitle(tabs.selected)
        }
        if (stats == null) {
            NoFigures(tabs.selected)
        } else {
            FormatFigures(stats, bowlingFirst(role), hasBoundaries)
        }
    }
}

@Composable
private fun NoFigures(format: String) {
    Text(
        text = stringResource(R.string.player_no_format_stats, format),
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 8.dp, bottom = CARD_INSET),
    )
}

@Composable
private fun FormatFigures(stats: FormatStats, bowlingFirst: Boolean, hasBoundaries: Boolean) {
    val blocks = figureBlocks(stats, bowlingFirst)
    if (blocks.isEmpty()) FiguresSentence(matchesOnly(stats))
    blocks.forEachIndexed { index, block ->
        if (index > 0) CardHairline()
        when (block) {
            FigureBlock.BATTING -> BattingFigures(stats, hasBoundaries, titled = blocks.size > 1)
            FigureBlock.BOWLING -> BowlingFigures(stats, hasBoundaries, titled = blocks.size > 1)
        }
    }
}

@Composable
private fun BattingFigures(stats: FormatStats, hasBoundaries: Boolean, titled: Boolean) {
    if (titled) CardTitle(stringResource(R.string.player_batting))
    HeadlineFigures(
        figureOf(stats.average) to stringResource(R.string.people_average),
        figureOf(stats.strikeRate) to stringResource(R.string.people_strike_rate),
        stats.highScore.ifBlank { NO_FIGURE } to stringResource(R.string.people_highest),
    )
    FiguresSentence(battingSentence(stats, hasBoundaries))
}

@Composable
private fun BowlingFigures(stats: FormatStats, hasBoundaries: Boolean, titled: Boolean) {
    if (titled) CardTitle(stringResource(R.string.player_bowling))
    HeadlineFigures(
        stats.wickets.toString() to stringResource(R.string.people_wickets),
        figureOf(stats.bowlingAverage) to stringResource(R.string.people_average),
        figureOf(stats.economy) to stringResource(R.string.people_economy),
    )
    val fives = if (hasBoundaries) countOf(R.plurals.people_five_wickets, stats.fiveWickets) else null
    val best = stats.bestBowling.takeIf { it.any(Char::isDigit) }?.let { stringResource(R.string.people_best_bowling, it) }
    // Beside the batting figures these two are already said there.
    val matches = if (titled) null else matchesOnly(stats)
    val catches = if (titled) null else countOf(R.plurals.people_catches, stats.catches)
    FiguresSentence(listOfNotNull(best, fives, matches, catches).joinToString(", "))
}

/** "1,671 runs in 80 matches, 10 fifties, 146 fours, 62 sixes, 41 catches": only what there is any of. */
@Composable
private fun battingSentence(stats: FormatStats, hasBoundaries: Boolean): String {
    val runs = pluralStringResource(R.plurals.people_runs, stats.runs, thousands(stats.runs))
    val made = if (stats.matches > 0) stringResource(R.string.people_in_matches, runs, matchesOnly(stats)) else runs
    return listOfNotNull(
        made,
        countOf(R.plurals.people_hundreds, stats.hundreds),
        countOf(R.plurals.people_fifties, stats.fifties),
        if (hasBoundaries) countOf(R.plurals.people_fours, stats.fours) else null,
        if (hasBoundaries) countOf(R.plurals.people_sixes, stats.sixes) else null,
        countOf(R.plurals.people_catches, stats.catches),
    ).joinToString(", ")
}

@Composable
private fun matchesOnly(stats: FormatStats): String =
    pluralStringResource(R.plurals.people_matches, stats.matches, thousands(stats.matches))

@Composable
private fun countOf(@PluralsRes plural: Int, count: Int): String? =
    if (count > 0) pluralStringResource(plural, count, thousands(count)) else null

/** Three figures in the score face with a plain caption under each. */
@Composable
private fun HeadlineFigures(vararg figures: Pair<String, String>) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(Modifier.fillMaxWidth().padding(start = CARD_INSET, end = CARD_INSET, top = 6.dp, bottom = 14.dp)) {
        figures.forEachIndexed { index, (value, caption) ->
            Column(
                modifier = Modifier.weight(COLUMN_SHARES[index]).padding(end = 6.dp).semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = value,
                    style = typography.scoreLarge,
                    color = colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.shrinkToFit(),
                )
                Text(caption, style = typography.bodySmall, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun FiguresSentence(text: String) {
    if (text.isEmpty()) return
    CardHairline()
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 12.dp, bottom = 16.dp),
    )
}

/** The middle caption, "strike rate", is the longest and the last figure the shortest. */
private val COLUMN_SHARES = listOf(1f, 1.2f, 0.8f)
