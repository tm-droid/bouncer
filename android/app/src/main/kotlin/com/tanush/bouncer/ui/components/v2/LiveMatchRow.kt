package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** A live match in a list: "Mumbai need 33 from 90 v Hyderabad", the score, and how far along they are. */
@Composable
internal fun LiveMatchRow(
    match: CricketMatch,
    facts: LiveRowFacts,
    modifier: Modifier = Modifier,
    /** What a flat list adds under the sentence: the league, or which match of a tour. */
    context: String = "",
    markLive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = liveSentence(match, facts),
                style = BouncerThemeV2.typography.bodyMedium,
                color = BouncerThemeV2.colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            if (facts.score.isNotBlank()) {
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    AnimatedScoreText(
                        text = facts.score,
                        style = BouncerThemeV2.typography.scoreRow,
                        color = BouncerThemeV2.colors.onSurface,
                        describedByParent = true,
                    )
                    facts.overs?.let { QuietText(stringResource(R.string.overs_short, it)) }
                }
            }
            trailing?.invoke()
        }
        if (markLive || facts.note != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (markLive) StatusBadgeV2(statusType = MatchStatusType.Live)
                facts.note?.let { LiveNoteText(it) }
            }
        }
        if (context.isNotBlank()) QuietText(context)
        facts.progress?.let { ProgressTrack(it, Modifier.padding(top = 6.dp)) }
    }
}

@Composable
internal fun LiveNoteText(note: LiveNote, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    Text(
        text = matchStatusText(note.text),
        style = BouncerThemeV2.typography.bodySmall,
        color = if (note.stopped) colors.delayed else colors.textSecondary,
        modifier = modifier,
    )
}

@Composable
private fun liveSentence(match: CricketMatch, facts: LiveRowFacts): AnnotatedString {
    val says = liveSaysText(facts)
    val against = stringResource(R.string.live_row_against, teamShortName(match.teams[1 - facts.side].name))
    val name = teamShortName(match.teams[facts.side].name)
    val ink = BouncerThemeV2.colors.onSurface
    val quiet = BouncerThemeV2.typography.bodySmall.fontSize
    return buildAnnotatedString {
        withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append(name) }
        withStyle(SpanStyle(fontSize = quiet)) {
            append(' ')
            if (says != null) append("$says ")
            append(against)
        }
    }
}

/** "need 73 from 68, target 131" or "lead by 45"; null when nothing is needed yet. */
@Composable
internal fun liveSaysText(facts: LiveRowFacts): String? {
    val says = facts.line?.let { requirementText(it) } ?: return null
    return facts.target?.let { stringResource(R.string.live_row_target, says, it) } ?: says
}

@Composable
private fun requirementText(line: BoardLine): String? = when (line) {
    is BoardLine.NeedFrom -> stringResource(R.string.live_row_need_from, line.runs, line.balls)
    is BoardLine.NeedToWin -> stringResource(R.string.live_row_need_to_win, line.runs)
    is BoardLine.Lead -> stringResource(R.string.live_row_lead, line.runs)
    is BoardLine.Trail -> stringResource(R.string.live_row_trail, line.runs)
    is BoardLine.HeadingFor, is BoardLine.Status -> null
}

@Composable
private fun ProgressTrack(part: Float, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    Box(modifier.fillMaxWidth().height(TRACK_HEIGHT).clip(TRACK_SHAPE).background(colors.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(part).fillMaxHeight().clip(TRACK_SHAPE).background(colors.gold))
    }
}

/** With the padding around it, a full touch target. */
private val ROW_HEIGHT = 36.dp
private val TRACK_HEIGHT = 6.dp
private val TRACK_SHAPE = RoundedCornerShape(3.dp)
