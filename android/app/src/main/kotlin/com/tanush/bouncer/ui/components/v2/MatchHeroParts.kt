package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.rememberTeamInk
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.displayOvers

@Composable
internal fun HeroScore(
    match: CricketMatch,
    isTest: Boolean,
    size: HeroSize,
    team: CricketMatch.Team,
    result: RowResult,
    alignEnd: Boolean,
) {
    val innings = splitInningsScore(team.score)
    if (innings.isEmpty()) {
        if (match.isLive || match.isCompleted) {
            Text(
                text = stringResource(R.string.match_yet_to_bat),
                style = BouncerThemeV2.typography.bodyMedium,
                color = BouncerThemeV2.colors.textSecondary,
            )
        }
        return
    }
    val ink = heroScoreInk(team, result, match.isLive)
    // One live region per screen: only the side batting in a live match announces its score.
    HeroInningsScore(innings, team, isTest, heroScoreStyle(size), ink, alignEnd, live = match.isLive && team.isBatting)
}

@Composable
private fun HeroInningsScore(
    innings: List<InningsScore>,
    team: CricketMatch.Team,
    isTest: Boolean,
    style: TextStyle,
    ink: Color,
    alignEnd: Boolean,
    live: Boolean,
) {
    val current = innings.last()
    val overs = heroOvers(team)
    val sentence = scoreSentence(team.name.ifBlank { team.acronym }, current.runs, spokenWickets(current, isTest), overs)
    Column(
        modifier = Modifier.scoreSemantics(sentence, live = live),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        if (isTest && innings.size > 1) {
            SmallScoreLine(innings.dropLast(1).joinToString(" & ") { inningsText(it) })
        }
        AnimatedScoreText(
            text = if (isTest) inningsText(current) else team.score,
            style = style,
            fontWeight = FontWeight.Bold,
            color = ink,
            describedByParent = true,
        )
        if (overs != null) SmallScoreLine("($overs)")
    }
}

/**
 * The sentence the hero speaks for [team]'s current innings ("India 187 for 4, 32.1 overs"), or
 * null before the side has a score. The collapsed bar reuses it so the screen's single live region
 * says the same thing whichever header is showing.
 */
@Composable
internal fun teamScoreSentence(team: CricketMatch.Team, isTest: Boolean): String? {
    val current = splitInningsScore(team.score).lastOrNull() ?: return null
    return scoreSentence(team.name.ifBlank { team.acronym }, current.runs, spokenWickets(current, isTest), heroOvers(team))
}

private fun heroOvers(team: CricketMatch.Team): String? =
    team.overs.takeIf { it.isNotBlank() && it != NOT_STARTED_OVERS }?.let { displayOvers(it) }

@Composable
private fun SmallScoreLine(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.numericSmall,
        color = BouncerThemeV2.colors.textSecondary,
        maxLines = 1,
        modifier = Modifier.clearAndSetSemantics { },
    )
}

@Composable
private fun heroScoreInk(team: CricketMatch.Team, result: RowResult, live: Boolean): Color = when {
    result == RowResult.Lost -> BouncerThemeV2.colors.textSecondary
    team.isBatting && live -> rememberTeamInk(team.name)
    else -> BouncerThemeV2.colors.onSurface
}

@Composable
private fun heroScoreStyle(size: HeroSize): TextStyle = when (size) {
    HeroSize.Large -> BouncerThemeV2.typography.scoreHero
    HeroSize.Compact -> BouncerThemeV2.typography.scoreLarge
}

private fun inningsText(innings: InningsScore): String =
    buildString {
        append(innings.runs)
        innings.wickets?.let { append('/').append(it) }
        if (innings.declared) append('d')
    }

private const val NOT_STARTED_OVERS = "0.0"
