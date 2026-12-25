package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.isCricsheetOnly
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.ui.components.isLargeFont
import com.tanush.bouncer.ui.components.premium.ordinal
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.RowArrow
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.navigation.BouncerScreen
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.screens.sameTeamName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.PointsTableViewModel

/** A side of the match and its row in the competition's table. */
@Immutable
internal data class TableSide(val team: CricketMatch.Team, val entry: PointsTableEntry)

/**
 * Both sides' rows, in the match's order. Null unless the table has the two of them and one has played: a
 * table nobody has started is in alphabetical order, and "1st" from it means nothing.
 */
internal fun tableSidesOf(entries: List<PointsTableEntry>, teams: List<CricketMatch.Team>): Pair<TableSide, TableSide>? {
    val sides = teams.mapNotNull { team -> entryOf(team, entries)?.let { TableSide(team, it) } }
    if (teams.size != 2 || sides.size != 2 || sides.all { it.entry.matches == 0 }) return null
    return sides[0] to sides[1]
}

private fun entryOf(team: CricketMatch.Team, entries: List<PointsTableEntry>): PointsTableEntry? =
    entries.firstOrNull { team.teamId.isNotBlank() && it.teamId == team.teamId }
        ?: entries.firstOrNull { sameTeamName(it.teamName, team.name) }

/** False for a tour, whose page has no table to ask for, and for a match Cricbuzz does not have. */
internal fun mayHaveTable(match: CricketMatch): Boolean =
    match.seriesId.isNotBlank() && !match.isCricsheetOnly && !TOUR_MATCH.containsMatchIn(match.matchDesc.trim())

/** The two sides' places, from the copy on disk while the page is fetched. A failure shows no table. */
@Composable
internal fun rememberTableSides(match: CricketMatch, wanted: Boolean): Pair<TableSide, TableSide>? {
    if (!wanted || !mayHaveTable(match)) return null
    val table: PointsTableViewModel = viewModel(key = "match_table_${match.seriesId}")
    LaunchedEffect(match.seriesId) { table.load(match.seriesId) }
    val entries by table.entries.collectAsStateWithLifecycle()
    return remember(entries, match.teams) { tableSidesOf(entries, match.teams) }
}

/** The better placed side first, as a table has them. The whole card opens the series. */
@Composable
internal fun InTheTableCard(sides: Pair<TableSide, TableSide>, seriesId: String) {
    val open = LocalOpenRoute.current
    val link = if (open != null) {
        Modifier.clickable(onClickLabel = stringResource(R.string.info_open_table), role = Role.Button) {
            open(BouncerScreen.SeriesDetail.createRoute(seriesId))
        }
    } else {
        Modifier
    }
    BouncerCard(Modifier.fillMaxWidth()) {
        Column(link.padding(bottom = 8.dp)) {
            CardTitle(stringResource(R.string.info_in_the_table)) { if (open != null) RowArrow() }
            sides.toList().sortedBy { it.entry.position }.forEach { TablePlaceRow(it) }
        }
    }
}

@Composable
private fun TablePlaceRow(side: TableSide) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val large = isLargeFont()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { }
            .heightIn(min = 44.dp)
            .padding(horizontal = CARD_INSET, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamCrest(
            teamName = side.team.name,
            logoUrl = side.team.logoUrl,
            acronym = side.team.acronym.ifBlank { null },
            size = 30.dp,
            bare = true,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = teamShortName(side.team.name),
                style = typography.bodyMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (large) WonOf(side.entry)
        }
        if (!large) WonOf(side.entry, Modifier.padding(start = 8.dp))
        Text(
            text = ordinal(side.entry.position),
            style = typography.numeric,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 8.dp).widthIn(min = PLACE_COLUMN),
        )
    }
}

/** Beside the name, or under it when a large font needs the whole row for that. */
@Composable
private fun WonOf(entry: PointsTableEntry, modifier: Modifier = Modifier) = Text(
    text = stringResource(R.string.info_won_of, entry.won, entry.matches),
    style = BouncerThemeV2.typography.bodyMedium,
    color = BouncerThemeV2.colors.textSecondary,
    modifier = modifier,
)

private val PLACE_COLUMN = 40.dp
private val TOUR_MATCH = Regex("""^(?:\d+(?:st|nd|rd|th)|only)\s+(?:unofficial\s+)?(?:Test|ODI|T20I?)\b""", RegexOption.IGNORE_CASE)
