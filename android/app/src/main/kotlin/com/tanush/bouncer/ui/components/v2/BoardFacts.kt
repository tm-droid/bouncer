package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.analysis.MatchProjections
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import kotlin.math.abs
import kotlin.math.roundToInt

// What the scoreboard says under the score, worked out from the match alone. No Compose, so it is tested.

/** The one sentence under a live score. */
internal sealed interface BoardLine {
    data class NeedFrom(val runs: Int, val balls: Int) : BoardLine
    data class NeedToWin(val runs: Int) : BoardLine
    data class Lead(val runs: Int) : BoardLine
    data class Trail(val runs: Int) : BoardLine
    data class HeadingFor(val runs: Int) : BoardLine

    /** Cricbuzz's own words. [stopped] when they say play is held up. */
    data class Status(val text: String, val stopped: Boolean) : BoardLine
}

/** The target, and whether it is no longer the first innings' total plus one. */
internal data class BoardTarget(val runs: Int, val revised: Boolean)

/** Whose chance [percent] is: an index into the match's teams, and the draw's share in a Test. */
internal data class BoardChance(val side: Int, val percent: Int, val drawPercent: Int?)

/**
 * The side whose score is the big one: the one batting, or between innings the only one with a score.
 * Null before a ball is bowled, once it is over, and when two scores give no clue who is in.
 */
internal fun featuredSideOf(match: CricketMatch, situation: LiveSituation?): Int? = when {
    match.isCompleted || match.teams.size < 2 -> null
    else -> battingIndexOf(match, situation)
        ?: listOf(0, 1).singleOrNull { match.teams[it].score.isNotBlank() }
}

/**
 * The sentence for a live [match]. A stoppage comes first, because it is why nothing is moving; then what
 * the side batting needs, or leads or trails by; then, once a first innings has run a while, where it is
 * heading; else whatever Cricbuzz says.
 */
internal fun boardLineOf(match: CricketMatch, situation: LiveSituation?): BoardLine? {
    val status = match.currentStatus.trim()
    val spoken = status.takeIf { it.isNotEmpty() }?.let { BoardLine.Status(it, isStoppage(it)) }
    if (spoken?.stopped == true) return spoken
    val batting = battingIndexOf(match, situation) ?: return spoken
    val worked = if (isTestMatch(match, situation)) testLine(match, situation, batting) else shortLine(match, situation, batting)
    return worked ?: spoken
}

private fun shortLine(match: CricketMatch, situation: LiveSituation?, batting: Int): BoardLine? =
    when (val chase = chaseLineFor(match, situation)) {
        is HeroLine.Chase -> chase.balls?.let { BoardLine.NeedFrom(chase.runs, it) } ?: BoardLine.NeedToWin(chase.runs)
        else -> headingFor(match, situation, batting)
    }

private fun testLine(match: CricketMatch, situation: LiveSituation?, batting: Int): BoardLine? {
    val need = chaseLineFor(match, situation) as? HeroLine.TestNeed
    if (need != null) return BoardLine.NeedToWin(need.runs)
    val bothBatted = match.teams.take(2).all { splitInningsScore(it.score).isNotEmpty() }
    if (!bothBatted) return null
    val totals = match.teams.take(2).map { side -> splitInningsScore(side.score).sumOf { it.runs } }
    val ahead = totals[batting] - totals[1 - batting]
    return when {
        ahead > 0 -> BoardLine.Lead(ahead)
        ahead < 0 -> BoardLine.Trail(-ahead)
        else -> null
    }
}

/** Only in a first innings, and only after a sixth of it: a forecast off two overs is noise. */
private fun headingFor(match: CricketMatch, situation: LiveSituation?, batting: Int): BoardLine.HeadingFor? {
    if (match.teams[1 - batting].score.isNotBlank()) return null
    val total = ballsInInnings(match, situation) ?: return null
    val now = splitInningsScore(match.teams[batting].score).lastOrNull() ?: return null
    val bowled = ballsFaced(match.teams[batting]) ?: return null
    if (bowled * SETTLED_PART < total || bowled >= total) return null
    return MatchProjections.projectedScore(now.runs, bowled, total, ALL_OUT - (now.wickets ?: 0))
        ?.takeIf { it > now.runs }
        ?.let(BoardLine::HeadingFor)
}

private fun ballsInInnings(match: CricketMatch, situation: LiveSituation?): Int? =
    reducedOversOf(match, situation)?.times(CricketConstants.BALLS_PER_OVER)
        ?: CricketConstants.inningsBalls(CricketConstants.formatFromMatchType(match.matchType, match.matchTitle))

/**
 * The overs in an innings that rain has cut short, or null when it is full length: 16 for "4.4 of 16
 * overs". Balls bowled and balls left are read a moment apart, so one over short is not a cut.
 */
internal fun reducedOversOf(match: CricketMatch, situation: LiveSituation?): Int? {
    val format = CricketConstants.formatFromMatchType(match.matchType, match.matchTitle)
    if (format == MatchFormat.HUNDRED) return null
    val full = CricketConstants.inningsBalls(format)?.div(CricketConstants.BALLS_PER_OVER) ?: return null
    val batting = battingIndexOf(match, situation) ?: return null
    val bowled = ballsFaced(match.teams[batting]) ?: return null
    val left = (chaseLineFor(match, situation) as? HeroLine.Chase)?.balls
        ?: currentSituation(match, situation)?.oversRemaining?.takeIf { it > 0 }?.let(::ballsFromOvers)
        ?: return null
    val overs = ((bowled + left).toFloat() / CricketConstants.BALLS_PER_OVER).roundToInt()
    return overs.takeIf { it in 1..full - CUT_BY }
}

/**
 * What is being chased: the server's figure, else what the side has plus what it still needs. The score and
 * the status are read a moment apart, so a sum a ball's runs out is not a revised target unless overs were lost.
 */
internal fun boardTargetOf(match: CricketMatch, situation: LiveSituation?): BoardTarget? {
    if (isTestMatch(match, situation)) return null
    val batting = battingIndexOf(match, situation) ?: return null
    val chase = chaseLineFor(match, situation) as? HeroLine.Chase ?: return null
    val scored = splitInningsScore(match.teams[batting].score).lastOrNull()?.runs ?: 0
    val first = splitInningsScore(match.teams[1 - batting].score).lastOrNull()?.runs ?: return null
    val usual = first + 1
    val summed = scored + chase.runs
    val target = currentSituation(match, situation)?.target
        ?: summed.takeIf { abs(it - usual) > ONE_BALL_RUNS || reducedOversOf(match, situation) != null }
        ?: usual
    return BoardTarget(target, revised = target != usual)
}

/** The side batting's chance, or the likelier side's when nobody is in. Null when the server sent none. */
internal fun boardChanceOf(match: CricketMatch, situation: LiveSituation?): BoardChance? {
    val first = match.winProbability ?: return null
    if (match.isCompleted || match.teams.size < 2) return null
    val draw = match.winProbabilityDraw?.takeIf { it >= 1.0 }
    val second = (WHOLE - first - (draw ?: 0.0)).coerceAtLeast(0.0)
    val side = battingIndexOf(match, situation) ?: if (first >= second) 0 else 1
    return BoardChance(side, (if (side == 0) first else second).roundToInt(), draw?.roundToInt())
}

private const val ALL_OUT = 10
private const val SETTLED_PART = 6
private const val CUT_BY = 2
private const val ONE_BALL_RUNS = 7
private const val WHOLE = 100.0
