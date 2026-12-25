package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.ui.components.v2.HeroLine
import com.tanush.bouncer.ui.components.v2.chaseLineFor
import kotlin.math.roundToInt

/**
 * Both innings of a limited-overs match, as the pace chart draws them.
 *
 * Built from `Scorecard.overs`. The chart used to plot one line, because its only source, Cricinfo's
 * "50 runs in 6.3 overs" milestones, carried no innings, so the second innings overwrote the first.
 *
 * [team1Scores]/[team2Scores] are cumulative scores for overs 1..n with no gaps: a missing over
 * ends the series there, because the chart has no way to draw a hole and a carried-forward flat
 * line would state a maiden that was not bowled.
 */
internal data class OverWorm(
    val team1Name: String,
    val team2Name: String,
    val team1Scores: List<Int>,
    val team2Scores: List<Int>,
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
    return OverWorm(
        team1Name = first.values.firstNotNullOfOrNull { it.team }.orEmpty(),
        team2Name = second.values.firstNotNullOfOrNull { it.team }.orEmpty(),
        team1Scores = team1Scores,
        team2Scores = team2Scores,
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

/** What the pace chart knows about the innings being played, beside the overs it draws. */
internal class ChaseFigures(
    val isLive: Boolean,
    val chasing: Boolean,
    /** The server's, which knows a reduced chase; null outside a live chase. */
    val requiredRate: Double?,
    /** The length of the innings being played, which rain or a short-form league can cut below the format's. */
    val oversInInnings: Int?,
)

internal fun chaseFigures(match: CricketMatch, worm: OverWorm, situation: LiveSituation?, requiredRunRate: String?): ChaseFigures {
    val isLive = matchPhaseOf(match) == MatchPhase.IN_PLAY
    // The status line and the situation know a chase from its first ball; the history from its first whole over.
    val chase = if (isLive) chaseLineFor(match, situation) as? HeroLine.Chase else null
    val chasing = worm.chasing || situation?.inningsId == 2 || chase != null
    return ChaseFigures(
        isLive = isLive,
        chasing = chasing,
        requiredRate = requiredRunRate?.toDoubleOrNull()?.takeIf { isLive && chasing },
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

/** Overs in a full innings. The Hundred's hundred balls are twenty fives, not sixteen sixes. */
internal fun inningsOvers(format: MatchFormat): Int? = when (format) {
    MatchFormat.HUNDRED -> HUNDRED_SETS
    else -> CricketConstants.inningsBalls(format)?.div(CricketConstants.BALLS_PER_OVER)
}

private const val HUNDRED_SETS = 20
private const val ALL_OUT = 10
private const val SHORTENED_BY = 2
