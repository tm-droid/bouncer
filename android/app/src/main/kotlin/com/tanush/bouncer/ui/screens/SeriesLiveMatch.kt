package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.BoardLine
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.LARGE_FONT_SCALE
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.RowArrow
import com.tanush.bouncer.ui.components.v2.boardLineOf
import com.tanush.bouncer.ui.components.v2.featuredSideOf
import com.tanush.bouncer.ui.components.v2.heroOvers
import com.tanush.bouncer.ui.components.v2.inningsText
import com.tanush.bouncer.ui.components.v2.matchCardDescription
import com.tanush.bouncer.ui.components.v2.matchStatusText
import com.tanush.bouncer.ui.components.v2.splitInningsScore
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** A match being played: the side batting large with its score in gold, the other side under it. */
@Composable
internal fun LiveMatchBlock(match: CricketMatch, modifier: Modifier) {
    if (match.teams.size < 2) {
        LineRow(match.matchTitle, match.currentStatus, modifier, trailing = { RowArrow() })
        return
    }
    val lead = remember(match) { featuredSideOf(match, null) }
    val line = remember(match) { boardLineOf(match, null) }
    val spoken = remember(match) { matchCardDescription(match) }
    val first = lead ?: 0
    Column(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = spoken }
            .padding(horizontal = CARD_INSET, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tellingMatchName(match)?.let { LiveCaption(it) }
        LiveSide(match.teams[first], detail = lead?.let { leadDetail(match.teams[it], line) }.orEmpty(), leads = lead != null)
        LiveSide(match.teams[1 - first], detail = "", leads = false)
        val status = (line as? BoardLine.Status)?.text ?: match.currentStatus.takeIf { lead == null }
        if (!status.isNullOrBlank()) LiveCaption(matchStatusText(status))
    }
}

/** What the side batting needs and how long it has batted; in a Test, its first innings with it. */
@Composable
private fun leadDetail(team: CricketMatch.Team, line: BoardLine?): String {
    val needed = when (line) {
        is BoardLine.NeedFrom -> stringResource(R.string.series_need_from, line.runs, line.balls)
        is BoardLine.NeedToWin -> stringResource(R.string.series_need, line.runs)
        is BoardLine.Lead -> stringResource(R.string.series_lead, line.runs)
        is BoardLine.Trail -> stringResource(R.string.series_trail, line.runs)
        is BoardLine.HeadingFor, is BoardLine.Status, null -> null
    }
    val overs = heroOvers(team)?.let { stringResource(R.string.series_overs, it) }
    val said = listOfNotNull(needed, overs).joinToString(", ")
    val before = splitInningsScore(team.score).dropLast(1).lastOrNull()
    return if (before == null || said.isEmpty()) said else stringResource(R.string.series_first_time, said, inningsText(before))
}

@Composable
private fun LiveSide(team: CricketMatch.Team, detail: String, leads: Boolean) {
    // At a large font the score would leave the name no room, so it goes under it.
    val stacked = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesCrest(team, LIVE_CREST)
        Column(Modifier.weight(1f)) {
            SideName(teamShortName(team.name), leads)
            if (detail.isNotBlank()) LiveCaption(detail)
            if (stacked) SideScore(team.score, leads)
        }
        if (!stacked) SideScore(team.score, leads)
    }
}

@Composable
private fun SideName(name: String, leads: Boolean) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    Text(
        text = name,
        style = if (leads) typography.headlineMedium else typography.titleMedium,
        color = if (leads) colors.onSurface else colors.textSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The innings in progress in gold; for the other side, every innings it has had. */
@Composable
private fun SideScore(score: String, leads: Boolean) {
    val innings = remember(score) { splitInningsScore(score) }
    if (innings.isEmpty()) return
    val typography = BouncerThemeV2.typography
    Text(
        text = if (leads) inningsText(innings.last()) else innings.joinToString(" & ") { inningsText(it) },
        style = if (leads) typography.displayLarge else typography.scoreMedium,
        color = if (leads) BouncerThemeV2.colors.batting else BouncerThemeV2.colors.textSecondary,
        maxLines = 1,
    )
}

@Composable
private fun LiveCaption(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.clearAndSetSemantics {},
    )
}

private val LIVE_CREST = 36.dp
