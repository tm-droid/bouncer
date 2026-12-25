package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.FormatRecord
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.network.SquadPlayer
import com.tanush.bouncer.ui.components.premium.ordinal
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.HistoryCoverageNotice
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.MatchCardV2
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** Everything the page under the header is drawn from. */
internal class TeamPage(
    val name: String,
    val matches: TeamMatches,
    val standing: PointsTableEntry?,
    val records: List<FormatRecord>,
    val lastXi: List<SquadPlayer>,
)

internal class TeamPageActions(
    val onMatch: (CricketMatch) -> Unit,
    val onPlayer: (name: String, cricbuzzId: String?) -> Unit,
    val onRetry: () -> Unit,
)

/** The cards' headings, read ahead because a lazy list's own scope cannot reach resources. */
internal class TeamPageTitles(val upcoming: String, val results: String, val records: String)

@Composable
internal fun rememberTeamPageTitles(page: TeamPage) = TeamPageTitles(
    upcoming = pluralStringResource(R.plurals.people_team_next, page.matches.upcoming.size),
    results = stringResource(R.string.teams_results),
    records = stringResource(R.string.people_team_records),
)

/** The match that is on, then what comes next, then how it has gone. */
internal fun LazyListScope.teamMatchItems(page: TeamPage, titles: TeamPageTitles, onMatchClick: (CricketMatch) -> Unit) {
    matchCard(page, page.matches.live, title = "", keyPrefix = "live", onMatchClick)
    matchCard(page, page.matches.upcoming, titles.upcoming, "m", onMatchClick)
    matchCard(page, page.matches.results, titles.results, "r", onMatchClick)
}

private fun LazyListScope.matchCard(
    page: TeamPage,
    matches: List<CricketMatch>,
    title: String,
    keyPrefix: String,
    onMatchClick: (CricketMatch) -> Unit,
) {
    cardItems(
        items = matches,
        key = { _, match -> "${keyPrefix}_${match.id}" },
        title = title,
        titleKey = keyPrefix,
    ) { _, match ->
        MatchCardV2(
            match = match,
            onClick = { onMatchClick(match) },
            about = sideIndexOf(match, page.name),
            showDivider = false,
        )
    }
}

/** "5th in the table" over "won 1 of 2, 2 points". */
internal fun LazyListScope.teamStandingItem(standing: PointsTableEntry?) {
    if (standing == null) return
    item(key = "standing") {
        val typography = BouncerThemeV2.typography
        val colors = BouncerThemeV2.colors
        Row(
            modifier = Modifier
                .cardPart(first = true, last = true)
                .heightIn(min = 52.dp)
                .padding(horizontal = CARD_INSET, vertical = 14.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(ordinal(standing.position), style = typography.scoreLarge, color = colors.onSurface)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(stringResource(R.string.people_team_in_table), style = typography.titleSmall, color = colors.onSurface)
                Text(
                    text = stringResource(
                        R.string.people_team_table_line,
                        standing.won,
                        standing.matches,
                        pluralStringResource(R.plurals.people_points, standing.points, standing.points),
                    ),
                    style = typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/** The side's whole history, a row for each format. */
internal fun LazyListScope.teamRecordItems(records: List<FormatRecord>, title: String) {
    cardItems(records, key = { index, _ -> "record_$index" }, title = title, titleKey = "records") { _, record ->
        LineRow(title = record.format, detail = recordSentence(record))
    }
    if (records.any { it.fromArchive }) {
        item(key = "records_source") {
            HistoryCoverageNotice(
                stringResource(R.string.history_records_from_archive),
                Modifier.fillMaxWidth().padding(horizontal = NOTICE_INDENT),
            )
        }
    }
}

/** "Won 60 of 120, lost 50, drawn 8": a tie or a draw is said only when there was one. */
@Composable
private fun recordSentence(record: FormatRecord): String = listOfNotNull(
    stringResource(R.string.people_team_record, record.won, record.played, record.lost),
    if (record.tied > 0) stringResource(R.string.people_team_record_tied, record.tied) else null,
    if (record.drawn > 0) stringResource(R.string.people_team_record_drawn, record.drawn) else null,
).joinToString(", ")
