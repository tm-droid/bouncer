package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * A finished match on black: the winner's badge, "England won", by how much, and what each side made. A
 * draw, a tie or no result has no winner to show, so both badges stand over Cricbuzz's own line.
 */
@Composable
internal fun ResultBoard(
    match: CricketMatch,
    modifier: Modifier = Modifier,
    crestModifier: @Composable (Int) -> Modifier = { Modifier },
    onTeamClick: ((CricketMatch.Team) -> Unit)? = null,
) {
    if (match.teams.size < 2) return
    val words = remember(match) { resultWordsOf(match) }
    val winner = words?.winner
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            (if (winner != null) listOf(winner) else listOf(0, 1)).forEach { index ->
                val team = match.teams[index]
                TeamCrest(
                    teamName = team.name,
                    logoUrl = team.logoUrl,
                    size = if (winner != null) 64.dp else 54.dp,
                    acronym = team.acronym.ifBlank { null },
                    plated = true,
                    modifier = crestModifier(index),
                )
            }
        }
        ResultWordsText(match, words)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.spacedBy(12.dp)) {
            repeat(2) { SideTotal(match, it, won = winner == null || winner == it, onTeamClick) }
        }
    }
}

@Composable
private fun ResultWordsText(match: CricketMatch, words: ResultWords?) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    val headline = words?.winner?.let { stringResource(R.string.board_won, teamShortName(match.teams[it].name)) }
    Text(
        text = headline ?: match.currentStatus,
        style = if (headline != null) typography.displayMedium else typography.titleMedium,
        color = colors.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 10.dp),
    )
    if (headline == null) return
    Text(
        text = words.margin?.let { marginText(it, words.rain) } ?: match.currentStatus,
        style = typography.bodyMedium,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
    )
}

/** "by 6 wickets", and "revised target 131" when rain is why 134 beat 153. */
@Composable
private fun marginText(margin: String, rain: Rain?): String {
    val by = stringResource(R.string.match_line_by, margin)
    return when {
        rain == null -> by
        rain.target == null -> "$by, ${stringResource(R.string.board_after_rain)}"
        else -> "$by, ${stringResource(R.string.board_target_revised, rain.target)}"
    }
}

@Composable
private fun RowScope.SideTotal(match: CricketMatch, index: Int, won: Boolean, onTeamClick: ((CricketMatch.Team) -> Unit)?) {
    val team = match.teams[index]
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    Column(
        modifier = Modifier.weight(1f).then(if (onTeamClick != null) Modifier.clickable { onTeamClick(team) } else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = teamShortName(team.name).ifBlank { team.acronym },
            style = typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (team.score.isBlank()) return@Column
        Text(
            text = scoreText(team.score).replace("&", "and"),
            style = typography.numeric,
            fontWeight = if (won) FontWeight.ExtraBold else FontWeight.Normal,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.scoreSemantics(teamScoreSentence(team, isTestMatch(match)).orEmpty(), live = false),
        )
        if (!isTestMatch(match)) OversNote(team)
    }
}
