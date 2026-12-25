package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.ui.components.v2.BatIcon
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.screens.matchdetail.v2.boundariesText
import com.tanush.bouncer.ui.screens.matchdetail.v2.howOutText
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.util.Locale

// Scorecard rows. Every one is the same shape, whoever it is about: a name over a quieter line, then one
// figure with what it took in brackets, so the figures line up down the card.

private val ROW_MIN = 52.dp
private val ROW_PADDING_V = 11.dp
private val RUNS_SIZE = 22.sp
private val RUNS_LINE = 28.sp

/** [title] over [detail] at the start, [figure] at the end. [mark] follows the title on its line. */
@Composable
internal fun FigureRow(
    title: AnnotatedString,
    detail: String,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    mark: (@Composable () -> Unit)? = null,
    figure: @Composable () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { }
            .heightIn(min = ROW_MIN)
            .padding(horizontal = CARD_INSET, vertical = ROW_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = if (strong) typography.titleSmall else typography.bodyMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (mark != null) {
                    Spacer(Modifier.width(6.dp))
                    mark()
                }
            }
            if (detail.isNotBlank()) {
                Text(text = detail, style = typography.bodySmall, color = colors.textSecondary)
            }
        }
        Spacer(Modifier.width(12.dp))
        figure()
    }
}

/** How they got out, and the boundaries, under the name. Whoever is still in is the bold row. */
@Composable
internal fun BattingRow(batsman: BatsmanStats, onStrike: Boolean) {
    val notOut = batsman.isNotOut
    val bat: @Composable () -> Unit = { BatIcon(16.dp) }
    FigureRow(
        title = AnnotatedString(batsman.name),
        detail = battingDetail(batsman),
        modifier = Modifier.playerLink(batsman.name, batsman.profileUrl),
        strong = notOut,
        mark = bat.takeIf { onStrike },
    ) {
        SpokenFigures(stringResource(R.string.a11y_batter_runs_balls, batsman.runs, batsman.balls)) {
            RunsAndBalls(
                runs = batsman.runs,
                balls = batsman.balls,
                style = BouncerThemeV2.typography.scoreMedium.copy(fontSize = RUNS_SIZE, lineHeight = RUNS_LINE),
                weight = if (notOut) FontWeight.ExtraBold else FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun battingDetail(batsman: BatsmanStats): String = listOf(
    if (batsman.isNotOut) stringResource(R.string.scorecard_not_out) else howOutText(batsman.dismissal),
    boundariesText(batsman.fours, batsman.sixes),
).filter { it.isNotEmpty() }.joinToString(", ")

/** "3-23 (4)", with what else the over figures say on the line under the name. */
@Composable
internal fun BowlingRow(bowler: BowlerStats, isOn: Boolean) {
    val quiet = BouncerThemeV2.colors.textSecondary
    val bowling = stringResource(R.string.board_bowling)
    FigureRow(
        title = buildAnnotatedString {
            append(bowler.name)
            if (isOn) withStyle(SpanStyle(color = quiet)) { append(" $bowling") }
        },
        detail = bowlingDetail(bowler),
        modifier = Modifier.playerLink(bowler.name, bowler.profileUrl),
    ) {
        SpokenFigures(stringResource(R.string.a11y_bowling_figures, bowler.wickets, bowler.runs, bowler.overs, bowler.maidens)) {
            RunsAndBalls(runs = "${bowler.wickets}-${bowler.runs}", balls = bowler.overs)
        }
    }
}

@Composable
private fun bowlingDetail(bowler: BowlerStats): String {
    val maidens = bowler.maidens.toIntOrNull()?.takeIf { it > 0 }
    val wides = bowler.wides.toIntOrNull()?.takeIf { it > 0 }
    val noBalls = bowler.noBalls.toIntOrNull()?.takeIf { it > 0 }
    return listOfNotNull(
        bowler.economy.toDoubleOrNull()?.let { stringResource(R.string.scorecard_rate, String.format(Locale.US, "%.1f", it)) },
        maidens?.let { pluralStringResource(R.plurals.scorecard_maidens, it, it) },
        wides?.let { pluralStringResource(R.plurals.scorecard_wides_count, it, it) },
        noBalls?.let { pluralStringResource(R.plurals.scorecard_no_balls_count, it, it) },
    ).joinToString(", ")
}

/** Figures that mean nothing read out as written: TalkBack says [spoken] instead. */
@Composable
internal fun SpokenFigures(spoken: String, content: @Composable () -> Unit) {
    Box(Modifier.clearAndSetSemantics { contentDescription = spoken }) { content() }
}
