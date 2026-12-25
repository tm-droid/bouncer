package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.components.v2.textSizedWidth
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.displayOvers

// The rows of a scorecard that are not a player's figures: extras, the total, who is left, the wickets.

@Composable
internal fun ExtrasRow(extras: String) {
    val (figure, detail) = extrasParts(extras)
    FigureRow(title = AnnotatedString(stringResource(R.string.scorecard_extras)), detail = extrasText(detail)) {
        if (figure.isNotEmpty()) RunsAndBalls(runs = figure, balls = null)
    }
}

/** "1 leg bye, 3 wides". */
@Composable
private fun extrasText(detail: String): String = extrasScored(detail).map { (kind, count) ->
    EXTRA_WORDS[kind]?.let { pluralStringResource(it, count, count) } ?: "$kind $count"
}.joinToString(", ")

private val EXTRA_WORDS = mapOf(
    "b" to R.plurals.scorecard_byes_count,
    "lb" to R.plurals.scorecard_leg_byes_count,
    "w" to R.plurals.scorecard_wides_count,
    "nb" to R.plurals.scorecard_no_balls_count,
    "p" to R.plurals.scorecard_penalty_count,
)

/** "Total 58/2 (4.4)" over the rate. Only the innings being played has it: any other is headed by its total. */
@Composable
internal fun TotalRow(innings: Innings) {
    FigureRow(
        title = AnnotatedString(stringResource(R.string.scorecard_total)),
        detail = runRateText(innings).orEmpty(),
        strong = true,
    ) {
        RunsAndBalls(runs = totalScore(innings), balls = displayOvers(plainOvers(innings.overs)))
    }
}

/** "7.65 an over", or null for an innings with no overs to divide by. */
@Composable
internal fun runRateText(innings: Innings): String? =
    calculateCurrentRunRate(innings).takeIf { it != "-" }?.let { stringResource(R.string.scorecard_rate, it) }

/** The rest of the eleven: "Still to bat: Bracewell, Sutherland" until the innings is over. */
@Composable
internal fun StillToBatRow(names: List<String>, battingNow: Boolean) {
    Text(
        text = stringResource(
            if (battingNow) R.string.scorecard_still_to_bat else R.string.scorecard_never_batted,
            names.joinToString(", "),
        ),
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 12.dp),
    )
}

/** Who fell, the side's total as they went in bold, and the over beside it. */
@Composable
internal fun WicketRow(wicket: InningsWicket) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    FigureRow(
        title = AnnotatedString(wicket.batter),
        detail = "",
        modifier = Modifier.playerLink(wicket.batter, wicket.profileUrl),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(wicket.total, style = typography.scoreRow, color = colors.onSurface, maxLines = 1)
            Text(
                text = wicket.overs,
                style = typography.numericSmall,
                color = colors.textSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 8.dp).widthIn(min = textSizedWidth(OVER_COLUMN, typography.numericSmall.fontSize)),
            )
        }
    }
}

private val OVER_COLUMN = 40.dp
