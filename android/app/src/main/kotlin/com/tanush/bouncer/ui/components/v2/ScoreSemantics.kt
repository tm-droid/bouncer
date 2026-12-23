package com.tanush.bouncer.ui.components.v2

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.tanush.bouncer.R

private const val ALL_OUT_WICKETS = 10

/** A string resource and its arguments, built without a Context so it can be unit-tested. */
class ScoreSentenceSpec(@param:StringRes val res: Int, val args: List<String>) {
    override fun equals(other: Any?) = other is ScoreSentenceSpec && res == other.res && args == other.args
    override fun hashCode() = 31 * res + args.hashCode()
}

/**
 * Which sentence to speak for one innings: "India 187 for 4, 32.1 overs", "India 240 all out, 49.2
 * overs" or "India yet to bat". [runs] null means the side has not batted. Overs are optional
 * because a just-started or abandoned innings may not have a figure.
 */
fun scoreSentenceSpec(team: String, runs: Int?, wickets: Int?, overs: String?): ScoreSentenceSpec {
    if (runs == null) return ScoreSentenceSpec(R.string.a11y_yet_to_bat, listOf(team))
    val hasOvers = !overs.isNullOrBlank()
    val w = wickets ?: 0
    val args = listOfNotNull(team, runs.toString(), if (w >= ALL_OUT_WICKETS) null else w.toString(), overs?.takeIf { hasOvers })
    val res = when {
        w >= ALL_OUT_WICKETS -> if (hasOvers) R.string.a11y_score_all_out else R.string.a11y_score_all_out_no_overs
        hasOvers -> R.string.a11y_score_for
        else -> R.string.a11y_score_for_no_overs
    }
    return ScoreSentenceSpec(res, args)
}

/**
 * The wickets to speak for [innings]. A Test innings that omits its count is a completed one
 * ("333 & 240": Cricbuzz's and Cricsheet's way of writing ten down), so it is all out, not "240 for 0".
 */
fun spokenWickets(innings: InningsScore, isTest: Boolean): Int? =
    innings.wickets ?: if (isTest) ALL_OUT_WICKETS else null

@Composable
fun scoreSentence(team: String, runs: Int?, wickets: Int?, overs: String?): String {
    val spec = scoreSentenceSpec(team, runs, wickets, overs)
    return stringResource(spec.res, *spec.args.toTypedArray())
}

/** The four parts of bowling figures written "overs-maidens-runs-wickets", e.g. "4-0-30-2". */
data class BowlingFigures(val overs: String, val maidens: String, val runs: String, val wickets: String)

/** Splits "4-0-30-2"; null when the text is not four dash-separated figures. */
fun parseBowlingFigures(figures: String): BowlingFigures? {
    val parts = figures.split('-').map { it.trim() }
    if (parts.size != FIGURE_PARTS || parts.any { it.isEmpty() }) return null
    return BowlingFigures(overs = parts[0], maidens = parts[1], runs = parts[2], wickets = parts[3])
}

/** "2 for 30 off 4 overs, 0 maidens" for "4-0-30-2"; the raw text when it cannot be split. */
@Composable
fun spokenBowlingFigures(figures: String): String {
    val parsed = parseBowlingFigures(figures) ?: return figures
    return stringResource(R.string.a11y_bowling_figures, parsed.wickets, parsed.runs, parsed.overs, parsed.maidens)
}

/**
 * Wrap a score in this once so TalkBack reads [sentence] as one phrase instead of loose digits.
 * The digits inside should be `AnimatedScoreText(describedByParent = true)` so they add nothing.
 *
 * Only one element on a screen may be a live region (the design rule: one polite region with a
 * sentence that names the team, score and overs). Pass [live] true for that one, normally the
 * batting side of a live match; every other score is read when focused but never announced.
 */
fun Modifier.scoreSemantics(sentence: String, live: Boolean = false): Modifier = semantics {
    if (live) liveRegion = LiveRegionMode.Polite
    contentDescription = sentence
}

private const val FIGURE_PARTS = 4
