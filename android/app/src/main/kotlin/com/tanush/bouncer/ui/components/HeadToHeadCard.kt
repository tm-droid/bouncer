package com.tanush.bouncer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.H2HPair
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.LINE_CREST
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Two sides' record against each other in one format, in the caller's team order. */
data class HeadToHeadStats(
    val totalMatches: Int,
    val team1Wins: Int,
    val team2Wins: Int,
    val draws: Int,
    /** "W1", "W2" or "D" for a meeting nobody won, newest first. */
    val lastFiveResults: List<String>,
    val lastWinner: String?,
    val noResults: Int = 0,
    val ties: Int = 0,
    val format: String = "",
)

/** What stands behind the record: the last meetings, and the same record in every format they have played. */
data class HeadToHeadHistory(
    val team1Name: String,
    val team2Name: String,
    val recentMatches: List<HistoricalMatch> = emptyList(),
    val formatStats: Map<String, FormatStats> = emptyMap(),
)

data class HistoricalMatch(
    val date: String,
    /** Null when nobody won. */
    val winner: String?,
    val format: String,
    val margin: String? = null,
)

data class FormatStats(
    val format: String,
    val totalMatches: Int,
    val team1Wins: Int,
    val team2Wins: Int,
)

/**
 * Two sides against each other: who has won more, first in the format being played and then in the others,
 * and how the last few went.
 */
@Composable
fun HeadToHeadCard(pair: H2HPair, modifier: Modifier = Modifier) {
    val history = pair.history
    val stats = pair.stats
    val teams = teamShortName(history.team1Name) to teamShortName(history.team2Name)
    BouncerCard(modifier.fillMaxWidth()) {
        CardTitle(stringResource(R.string.common_head_to_head))
        SideNames(history.team1Name, history.team2Name)
        ComparisonRow(
            first = pluralStringResource(R.plurals.h2h_team_wins, stats.team1Wins, stats.team1Wins),
            label = meetingsText(stats.format, stats.totalMatches),
            second = pluralStringResource(R.plurals.h2h_team_wins, stats.team2Wins, stats.team2Wins),
            teams = teams,
        )
        unwonText(stats)?.let { Unwon(it) }
        history.formatStats.values.filter { it.format != stats.format }.forEach { other ->
            CardHairline()
            ComparisonRow("${other.team1Wins}", meetingsText(other.format, other.totalMatches), "${other.team2Wins}", teams)
        }
        if (history.recentMatches.isNotEmpty()) {
            CardHairline()
            CardTitle(stringResource(R.string.historical_recent_meetings))
            history.recentMatches.forEach { MeetingRow(it) }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** "T20, 30 matches". */
@Composable
private fun meetingsText(format: String, matches: Int): String =
    listOf(format, pluralStringResource(R.plurals.h2h_match_count, matches, matches)).filter { it.isNotBlank() }.joinToString(", ")

/** Whose each end of the rows below is. */
@Composable
internal fun SideNames(first: String, second: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SideName(first, Modifier.weight(1f), Alignment.Start)
        SideName(second, Modifier.weight(1f), Alignment.End)
    }
}

@Composable
private fun SideName(name: String, modifier: Modifier, end: Alignment.Horizontal) {
    Column(modifier, horizontalAlignment = end, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TeamCrest(teamName = name, size = 34.dp, bare = true)
        Text(
            text = teamShortName(name),
            style = BouncerThemeV2.typography.bodySmall,
            color = BouncerThemeV2.colors.textSecondary,
            textAlign = if (end == Alignment.End) TextAlign.End else TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Unwon(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(start = CARD_INSET, end = CARD_INSET, bottom = 12.dp),
    )
}

/** "13 drawn, 1 no result", or null when every meeting had a winner. */
@Composable
private fun unwonText(stats: HeadToHeadStats): String? = listOf(
    R.string.h2h_drawn to stats.draws,
    R.string.h2h_tied to stats.ties,
    R.string.h2h_without_result to stats.noResults,
).filter { it.second > 0 }.map { (label, count) -> stringResource(label, count) }.takeIf { it.isNotEmpty() }?.joinToString(", ")

/** "India won" with their crest, over "by 5 wickets, 8 Nov 2025". */
@Composable
private fun MeetingRow(match: HistoricalMatch) {
    val winner = match.winner
    val margin = match.margin
    val date = remember(match.date) { meetingDate(match.date) }
    val how = if (winner != null) margin?.let { stringResource(R.string.match_line_by, it) } else null
    LineRow(
        title = when {
            winner != null -> stringResource(R.string.h2h_won, teamShortName(winner))
            else -> margin?.replaceFirstChar { it.uppercase() } ?: stringResource(R.string.h2h_no_winner)
        },
        detail = listOfNotNull(how, date.takeIf { it.isNotBlank() }).joinToString(", "),
        leading = {
            if (winner != null) TeamCrest(teamName = winner, size = LINE_CREST, bare = true) else Spacer(Modifier.size(LINE_CREST))
        },
    )
}

/** "8 Nov 2025" from the pair file's "2025-11-08"; anything else as it came. */
internal fun meetingDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy")) }.getOrDefault(iso)
