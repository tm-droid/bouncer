package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.lazy.LazyListScope
import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.analysis.MatchProjections
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.ui.components.OverRunRate
import com.tanush.bouncer.ui.components.RunRateComparisonCard
import com.tanush.bouncer.ui.components.premium.LiveScoringData
import com.tanush.bouncer.ui.components.premium.LiveScoringGraphCard
import com.tanush.bouncer.ui.components.v2.HeroLine
import com.tanush.bouncer.ui.components.v2.chaseLineFor
import kotlin.math.roundToInt

/**
 * Both innings of a limited-overs match, as the worm and the manhattan draw them.
 *
 * Built from `Scorecard.overs`. The two charts used to plot one line — `team2Scores` was hardcoded
 * empty — because their only source, Cricinfo's "50 runs in 6.3 overs" milestones, carried no
 * innings, so the second innings overwrote the first.
 *
 * [team1Scores]/[team2Scores] are cumulative scores for overs 1..n with no gaps: a missing over
 * ends the series there, because the chart has no way to draw a hole and a carried-forward flat
 * line would state a maiden that was not bowled. [perOver] keeps every over it has a figure for,
 * gaps included — each bar is its own fact.
 */
internal data class OverWorm(
    val team1Name: String,
    val team2Name: String,
    val team1Scores: List<Int>,
    val team2Scores: List<Int>,
    val perOver: List<OverRunRate>,
    val maxOver: Int,
    /** The second innings has begun, even where its first over is missing and has no line to draw. */
    val chasing: Boolean,
    /** See [oversASide]. */
    val oversASide: Int? = null,
)

/** Null when the first innings has no plottable over 1. Innings 3+ (a Test) are not a worm. */
internal fun overWormOf(overs: List<OverPoint>): OverWorm? {
    val first = overs.filter { it.innings == 1 }.associateBy { it.over }
    val second = overs.filter { it.innings == 2 }.associateBy { it.over }
    val team1Scores = contiguousScores(first)
    if (team1Scores.isEmpty()) return null
    val team2Scores = contiguousScores(second)
    val allOvers = (first.keys + second.keys).sorted()
    val perOver = allOvers.mapNotNull { over ->
        val a = first[over]
        val b = second[over]
        // Either side alone is enough: a side bowled out in 15 used to cut the chase off there.
        if (a?.runs == null && b?.runs == null) return@mapNotNull null
        OverRunRate(over, a?.runs, b?.runs, team1Total = a?.score, team2Total = b?.score)
    }
    return OverWorm(
        team1Name = first.values.firstNotNullOfOrNull { it.team }.orEmpty(),
        team2Name = second.values.firstNotNullOfOrNull { it.team }.orEmpty(),
        team1Scores = team1Scores,
        team2Scores = team2Scores,
        perOver = perOver,
        maxOver = maxOf(team1Scores.size, team2Scores.size),
        chasing = second.isNotEmpty(),
        oversASide = oversASide(overs),
    )
}

/**
 * The overs each side was given, read from a first innings that closed with wickets in hand; null
 * while it is being played or when the side was bowled out, neither of which says.
 */
internal fun oversASide(overs: List<OverPoint>): Int? {
    val second = overs.filter { it.innings == 2 }.maxOfOrNull { it.over } ?: return null
    val last = overs.filter { it.innings == 1 }.maxByOrNull { it.over } ?: return null
    val wickets = last.wickets ?: return null
    return maxOf(last.over, second).takeIf { wickets < ALL_OUT }
}

/** [length] when it is a shortened innings. One over short of [full] is a gap in the history, not rain. */
internal fun shortened(length: Int?, full: Int?): Int? =
    length?.takeIf { full != null && it <= full - SHORTENED_BY }

private fun contiguousScores(byOver: Map<Int, OverPoint>): List<Int> = buildList {
    var over = 1
    while (true) {
        val score = byOver[over]?.score ?: break
        add(score)
        over++
    }
}

/**
 * Worm and manhattan for both innings, labelled by the side the data names. The over-by-over
 * comparison card that sat between them plotted the worm's own cumulative series a second time.
 *
 * [requiredRunRate] is the server's, which knows a reduced chase; without it no rate is stated.
 */
internal fun LazyListScope.wormCharts(
    match: CricketMatch,
    worm: OverWorm,
    situation: LiveSituation?,
    requiredRunRate: String?,
) {
    val figures = chaseFigures(match, worm, situation, requiredRunRate)
    val (firstName, secondName) = phaseSideLabels(match, worm, scorecard = null)
    item(key = "scoring_graph") {
        val (team1Color, team2Color) = rememberChartColorsFor(match, worm.team1Name)
        LiveScoringGraphCard(
            scoringData = LiveScoringData(
                team1Color = team1Color,
                team2Color = team2Color,
                team1Name = firstName,
                team2Name = secondName,
                team1Scores = worm.team1Scores,
                team2Scores = worm.team2Scores,
                chasing = figures.chasing,
                currentOver = figures.currentOver,
                currentScore = figures.currentScore,
                projectedScore = figures.projected,
                totalOvers = figures.oversInInnings ?: worm.maxOver,
                isLive = figures.isLive,
                requiredRunRate = figures.requiredRate,
                runsNeeded = figures.chase?.runs,
                ballsLeft = figures.chase?.balls,
            ),
        )
    }
    if (worm.perOver.isNotEmpty()) {
        item(key = "run_rate_card") {
            val (team1Color, team2Color) = rememberChartColorsFor(match, worm.team1Name)
            RunRateComparisonCard(
                overData = worm.perOver,
                team1Color = team1Color,
                team2Color = team2Color,
                team1Name = firstName,
                team2Name = secondName,
                requiredRunRate = figures.requiredRate,
            )
        }
    }
}

/** What the charts say about the innings being played, beside the overs they draw. */
internal class ChaseFigures(
    val isLive: Boolean,
    val chasing: Boolean,
    private val scores: List<Int>,
    private val situation: LiveSituation?,
    /** A chase ends at its target, so only a live first innings has a total to project. */
    val projected: Int?,
    val requiredRate: Double?,
    val chase: HeroLine.Chase?,
    /** The length of the innings being played, which rain or a short-form league can cut below the format's. */
    val oversInInnings: Int?,
) {
    /** The live situation runs ahead of the last completed over, so it is preferred where it is known. */
    val currentOver: Int get() = situation?.ballsBowled?.div(CricketConstants.BALLS_PER_OVER) ?: scores.size
    val currentScore: Int get() = situation?.runsScored ?: scores.lastOrNull() ?: 0
}

internal fun chaseFigures(match: CricketMatch, worm: OverWorm, situation: LiveSituation?, requiredRunRate: String?): ChaseFigures {
    val isLive = matchPhaseOf(match) == MatchPhase.IN_PLAY
    // The situation knows a chase from its first ball; the history only from its first whole over.
    val chasing = worm.chasing || situation?.inningsId == 2
    val scores = if (chasing) worm.team2Scores else worm.team1Scores
    val innings = if (chasing) 2 else 1
    val liveChase = isLive && chasing
    val chase = if (liveChase) chaseLineFor(match, situation) as? HeroLine.Chase else null
    return ChaseFigures(
        isLive = isLive,
        chasing = chasing,
        scores = scores,
        situation = situation?.takeIf { it.inningsId == innings },
        projected = if (isLive && !chasing) projectionAbove(match, scores) else null,
        requiredRate = requiredRunRate?.toDoubleOrNull()?.takeIf { liveChase },
        chase = chase,
        oversInInnings = lengthOf(match, chaseLength(chase, situation) ?: worm.oversASide),
    )
}

/** [played] when it is a shortened innings, else the full length of the match's format. */
private fun lengthOf(match: CricketMatch, played: Int?): Int? {
    val full = inningsOvers(CricketConstants.formatFromMatchType(match.matchType, match.matchTitle))
    return shortened(played, full) ?: full
}

/** Balls bowled and balls left make the innings; rounded, as the two can be read a ball apart. */
private fun chaseLength(chase: HeroLine.Chase?, situation: LiveSituation?): Int? {
    val bowled = situation?.takeIf { it.inningsId == 2 }?.ballsBowled ?: return null
    val left = chase?.balls ?: return null
    return ((bowled + left).toFloat() / CricketConstants.BALLS_PER_OVER).roundToInt()
}

/** The projected total, or null when there is nothing to project beyond the score already made. */
internal fun projectionAbove(match: CricketMatch, scores: List<Int>): Int? =
    MatchProjections.projectedTotalFor(match, scores).takeIf { it > (scores.lastOrNull() ?: 0) }

/** Overs in a full innings. The Hundred's hundred balls are twenty fives, not sixteen sixes. */
internal fun inningsOvers(format: MatchFormat): Int? = when (format) {
    MatchFormat.HUNDRED -> HUNDRED_SETS
    else -> CricketConstants.inningsBalls(format)?.div(CricketConstants.BALLS_PER_OVER)
}

private const val HUNDRED_SETS = 20
private const val ALL_OUT = 10
private const val SHORTENED_BY = 2
