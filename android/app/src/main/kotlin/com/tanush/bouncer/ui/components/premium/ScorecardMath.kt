package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.MatchProjections
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.ui.components.v2.scoreText
import com.tanush.bouncer.utils.parseRuns
import java.util.Locale

// The scorecard's derived figures: the run rate, the total and the extras.

internal fun calculateCurrentRunRate(innings: Innings?): String {
    if (innings == null) return "-"
    return MatchProjections.currentRunRate(parseRuns(innings.score), ballsBowled(innings.overs))
        ?.let { String.format(Locale.US, "%.2f", it) } ?: "-"
}

/** "14.3 Ov" to 87. Unparseable parts count as zero. */
private fun ballsBowled(overs: String): Int {
    val parts = plainOvers(overs).split(".")
    val completed = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val balls = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return completed * CricketConstants.BALLS_PER_OVER + balls
}

/** "14.3" from Cricbuzz's "14.3 Ov". */
internal fun plainOvers(overs: String): String = overs.replace("Ov", "").trim()

/** "211/4" from Cricbuzz's "211-4", or from a total line that also carries its overs. */
internal fun totalScore(innings: Innings): String =
    scoreText(innings.score.ifBlank { innings.total.substringBefore("(").trim() }.replace(RUNS_DASH_WICKETS, "$1/$2"))

/** "14 (b 1, lb 4)" as the figure and what made it up. A line with no figure is all make-up. */
internal fun extrasParts(extras: String): Pair<String, String> {
    val found = EXTRAS.matchEntire(extras.trim()) ?: return "" to extras.trim()
    return found.groupValues[1] to found.groupValues[2].trim()
}

/** "4", "lb": the parts of an extras line that were not nought, in the order it gives them. */
internal fun extrasScored(detail: String): List<Pair<String, Int>> = EXTRA_PART.findAll(detail)
    .map { it.groupValues[1].lowercase() to it.groupValues[2].toInt() }
    .filter { it.second > 0 }
    .toList()

private val EXTRA_PART = Regex("""([a-z]+)\s+(\d+)""", RegexOption.IGNORE_CASE)
private val RUNS_DASH_WICKETS = Regex("""(\d+)-(\d+)""")
private val EXTRAS = Regex("""^(\d+)\s*(?:\((.*)\))?$""")
