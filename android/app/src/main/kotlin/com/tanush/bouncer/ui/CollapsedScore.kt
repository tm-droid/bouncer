package com.tanush.bouncer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.BoardLine
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.boardLineOf
import com.tanush.bouncer.ui.components.v2.boardLineText
import com.tanush.bouncer.ui.components.v2.featuredSideOf
import com.tanush.bouncer.ui.components.v2.heroOvers
import com.tanush.bouncer.ui.components.v2.inningsText
import com.tanush.bouncer.ui.components.v2.isTestMatch
import com.tanush.bouncer.ui.components.v2.resultWordsOf
import com.tanush.bouncer.ui.components.v2.scoreText
import com.tanush.bouncer.ui.components.v2.splitInningsScore
import com.tanush.bouncer.ui.components.v2.teamScoreSentence
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** What the closed header says: whose badge, the gold figure, the overs it took, and the few words beside it. */
private class BarScore(
    val side: Int?,
    val figure: String?,
    val words: String,
    val overs: String? = null,
    val mayBeCut: Boolean = false,
)

/**
 * The score in the bar once the board has scrolled away: "58/2  4.4 ov  73 from 68". Tapping brings the board
 * back. While live it is the screen's one live region, because the open board is silent whenever this is
 * read, so it speaks the batting side's full sentence.
 */
@Composable
internal fun CollapsedScore(
    match: CricketMatch,
    situation: LiveSituation?,
    touchable: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (match.teams.size < 2) return
    val bar = barScoreOf(match, situation)
    val expandLabel = stringResource(R.string.hero_expand_score)
    val sentence = bar.side?.takeIf { !match.isCompleted }?.let { teamScoreSentence(match.teams[it], isTestMatch(match)) }
    val spoken = listOfNotNull(sentence ?: bar.figure, bar.words.ifEmpty { null }).joinToString(", ")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = touchable, onClickLabel = expandLabel, role = Role.Button, onClick = onExpand)
            .clearAndSetSemantics {
                if (sentence != null) liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
                role = Role.Button
                onClick(label = expandLabel) {
                    onExpand()
                    true
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        bar.side?.let(match.teams::get)?.let { team ->
            TeamCrest(team.name, logoUrl = team.logoUrl, size = 26.dp, acronym = team.acronym.ifBlank { null }, plated = true)
        }
        BarWords(bar, finished = match.isCompleted)
    }
}

@Composable
private fun BarWords(bar: BarScore, finished: Boolean) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    bar.figure?.let {
        val style = if (finished) typography.titleMedium else typography.scoreMedium
        Text(it, style = style, color = colors.gold, maxLines = 1, softWrap = false)
    }
    bar.overs?.let {
        Text(
            text = stringResource(R.string.overs_short, it),
            style = typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
    Text(
        text = bar.words,
        style = typography.bodyMedium,
        color = if (bar.figure == null) colors.onSurface else colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        // The figure stands on its own; "by 7..." or "39 fro..." after it does not.
        modifier = if (bar.figure != null && !bar.mayBeCut) Modifier.wholeOrNothing() else Modifier,
    )
}

/** Leaves the text out when its row has no room for all of it. */
private fun Modifier.wholeOrNothing(): Modifier = layout { measurable, constraints ->
    if (measurable.maxIntrinsicWidth(constraints.maxHeight) > constraints.maxWidth) return@layout layout(0, 0) {}
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

@Composable
private fun barScoreOf(match: CricketMatch, situation: LiveSituation?): BarScore {
    if (match.isCompleted) return finishedBar(match)
    val side = remember(match, situation) { featuredSideOf(match, situation) }
    val team = side?.let(match.teams::get)
    if (team == null || team.score.isBlank()) return BarScore(null, null, bothSides(match))
    val test = isTestMatch(match, situation)
    val figure = if (test) splitInningsScore(team.score).lastOrNull()?.let(::inningsText).orEmpty() else team.score
    val line = remember(match, situation) { boardLineOf(match, situation) }
    return BarScore(side, scoreText(figure), barLineText(line), heroOvers(team), mayBeCut = line is BoardLine.Status)
}

@Composable
private fun barLineText(line: BoardLine?): String = when (line) {
    is BoardLine.NeedFrom -> stringResource(R.string.board_short_need, line.runs, line.balls)
    is BoardLine.NeedToWin -> stringResource(R.string.board_short_to_win, line.runs)
    is BoardLine.Lead, is BoardLine.Trail -> boardLineText(line)
    is BoardLine.Status -> if (line.stopped) line.text else ""
    is BoardLine.HeadingFor, null -> ""
}

@Composable
private fun finishedBar(match: CricketMatch): BarScore {
    val words = remember(match) { resultWordsOf(match) }
    val winner = words?.winner ?: return BarScore(null, null, match.currentStatus)
    val margin = words.margin?.let { stringResource(R.string.match_line_by, it) }.orEmpty()
    return BarScore(winner, stringResource(R.string.board_won, teamShortName(match.teams[winner].name)), margin)
}

/** "Thunder v Renegades" before a ball, "IND 286, AUS 39/2" when two scores give no clue who is in. */
@Composable
private fun bothSides(match: CricketMatch): String {
    val (first, second) = match.teams
    if (first.score.isBlank() && second.score.isBlank()) {
        return stringResource(R.string.match_line_versus, teamShortName(first.name), teamShortName(second.name))
    }
    return listOf(first, second).joinToString(", ") { "${it.acronym.ifBlank { it.name }} ${scoreText(it.score)}".trim() }
}
