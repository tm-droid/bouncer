package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.premium.PaceChart
import com.tanush.bouncer.ui.components.premium.PaceFact
import com.tanush.bouncer.ui.components.premium.PaceLine
import com.tanush.bouncer.ui.components.premium.PaceTitle
import com.tanush.bouncer.ui.components.premium.RunPoint
import com.tanush.bouncer.ui.components.v2.ballsFaced
import com.tanush.bouncer.ui.components.v2.boardTargetOf
import com.tanush.bouncer.ui.components.v2.reducedOversOf
import com.tanush.bouncer.ui.components.v2.resultWordsOf
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Both sides' runs over by over, and what comparing them says. The chase is measured to its real length,
 * so an innings cut to 16 overs ends at 16 and the other side's line is cut there too.
 */
internal fun paceChartOf(
    match: CricketMatch,
    scorecard: Scorecard?,
    worm: OverWorm,
    situation: LiveSituation?,
    requiredRunRate: String?,
): PaceChart {
    val figures = chaseFigures(match, worm, situation, requiredRunRate)
    val now = inningsNowOf(match, situation).takeIf { figures.isLive }
    val chasing = figures.chasing || now?.innings == 2
    val names = sideNames(match, scorecard, worm)
    val first = PaceLine(names.first, runPoints(worm.team1Scores, now?.takeIf { it.innings == 1 }))
    if (!chasing) return firstInningsPace(first, worm.team1Scores)
    val second = PaceLine(names.second, runPoints(worm.team2Scores, now?.takeIf { it.innings == 2 }))
    val firstLeads = !figures.isLive && leadInningsOf(match, scorecard, situation) == 1
    val sides = Sides(second, first, worm.team2Scores, worm.team1Scores).let { if (firstLeads) it.swapped() else it }
    return if (figures.isLive) {
        val length = reducedOversOf(match, situation) ?: figures.oversInInnings
        livePace(sides, length, boardTargetOf(match, situation)?.runs, now, figures.requiredRate)
    } else {
        finishedPace(sides, worm.maxOver, whole = shorterIsWhole(match, scorecard, worm), won = resultWordsOf(match)?.winner != null)
    }
}

/** The side in gold and the one it is compared with, each with its score after every whole over. */
private class Sides(val lead: PaceLine, val other: PaceLine, val leadScores: List<Int>, val otherScores: List<Int>) {
    fun swapped() = Sides(other, lead, otherScores, leadScores)
}

private fun livePace(sides: Sides, length: Int?, target: Int?, now: InningsNow?, requiredRate: Double?): PaceChart {
    val bowled = ceil(sides.lead.points.last().overs).toInt()
    val room = maxOf(length ?: sides.otherScores.size, bowled, 1)
    val after = minOf(sides.leadScores.size, sides.otherScores.size)
    val title = if (after == 0) {
        PaceTitle.Compared(sides.lead.name, sides.other.name)
    } else {
        PaceTitle.Gap(sides.leadScores[after - 1] - sides.otherScores[after - 1], sides.other.name, after)
    }
    val spare = if (target == null || length == null || now == null) null else runsToSpare(target, length, now)
    return PaceChart(
        title = title,
        fact = spare?.let(PaceFact::AgainstTarget) ?: requiredRate?.let(PaceFact::RateNeeded) ?: PaceFact.SameStage,
        lead = sides.lead,
        other = sides.other.cutAt(room),
        target = target,
        maxOvers = room,
    )
}

/**
 * Runs ahead (or behind, below nothing) of scoring evenly all the way to [target] over [length] overs. Null
 * in the first over, when a single boundary is the whole difference.
 */
internal fun runsToSpare(target: Int, length: Int, now: InningsNow): Int? {
    if (now.balls < CricketConstants.BALLS_PER_OVER || length <= 0) return null
    val even = target.toFloat() * now.balls / (length * CricketConstants.BALLS_PER_OVER)
    return now.runs - even.roundToInt()
}

/**
 * Whether the shorter of the two lines runs to the end of its innings. The history can miss an over, and the
 * line stops there: who was in front at that point is not who was in front at the end.
 */
private fun shorterIsWhole(match: CricketMatch, scorecard: Scorecard?, worm: OverWorm): Boolean {
    val innings = if (worm.team2Scores.size <= worm.team1Scores.size) 2 else 1
    val scores = if (innings == 2) worm.team2Scores else worm.team1Scores
    val balls = teamOfInnings(match, scorecard, innings)?.let { ballsFaced(match.teams[it]) } ?: return true
    return scores.size >= balls / CricketConstants.BALLS_PER_OVER
}

/**
 * Nobody is said to have been in front unless the lines are [whole]. Only the side that [won] was in front for good:
 * the other can lead at the last over both batted, and still lose.
 */
private fun finishedPace(sides: Sides, overs: Int, whole: Boolean, won: Boolean): PaceChart {
    val leader = if (!whole) {
        null
    } else {
        inFrontFrom(sides.leadScores, sides.otherScores)?.let { sides to it }
            ?: inFrontFrom(sides.otherScores, sides.leadScores)?.let { sides.swapped() to it }
    }
    val title = leader?.let { (side, from) ->
        val oversAhead = side.leadScores.zip(side.otherScores).count { (lead, other) -> lead > other }
        PaceTitle.InFront(side.lead.name, side.other.name, from, onlyThen = oversAhead == 1, forGood = won && side === sides)
    }
        ?: PaceTitle.Compared(sides.lead.name, sides.other.name)
    return PaceChart(title, PaceFact.SameStage, sides.lead, sides.other, target = null, maxOvers = overs.coerceAtLeast(1))
}

/** The over from which [side] stayed in front for as long as both were batting, or null if it was not at the end. */
internal fun inFrontFrom(side: List<Int>, other: List<Int>): Int? {
    val ahead = side.zip(other) { a, b -> a > b }
    if (ahead.lastOrNull() != true) return null
    return ahead.lastIndexOf(false) + 2
}

/** One side has nothing to be compared with but its own last few overs. */
private fun firstInningsPace(line: PaceLine, scores: List<Int>): PaceChart {
    val overs = ceil(line.points.last().overs).toInt().coerceAtLeast(1)
    val enough = scores.size >= RECENT * 2
    val lately = if (enough) scores.last() - scores[scores.size - 1 - RECENT] else 0
    val before = if (enough) scores.last() - lately - (scores.getOrNull(scores.size - 1 - RECENT * 2) ?: 0) else 0
    val title = if (enough) PaceTitle.Lately(lately, RECENT) else PaceTitle.Alone
    return PaceChart(title, PaceFact.Before(before, RECENT).takeIf { enough }, line, other = null, target = null, maxOvers = overs)
}

/** The latest innings from Cricinfo's "50 runs in 6.3 overs" notes, for a match with no over history. */
internal fun milestonePaceOf(match: CricketMatch, scorecard: Scorecard?, milestones: List<Pair<Int, Int>>): PaceChart? {
    if (milestones.isEmpty() || match.teams.size < 2) return null
    val name = sideNames(match, scorecard, worm = null).first
    val points = milestones.sortedBy { it.first }.map { (over, runs) -> RunPoint(over.toFloat(), runs) }
    val line = PaceLine(name, listOf(RunPoint(0f, 0)) + points)
    return PaceChart(PaceTitle.Alone, null, line, null, null, points.last().overs.toInt().coerceAtLeast(1))
}

/** From nothing, through every whole over, to the ball just bowled when that is known to be later. */
private fun runPoints(scores: List<Int>, now: InningsNow?): List<RunPoint> {
    val whole = listOf(RunPoint(0f, 0)) + scores.mapIndexed { i, score -> RunPoint(i + 1f, score) }
    val latest = now?.let { RunPoint(it.balls.toFloat() / CricketConstants.BALLS_PER_OVER, it.runs) }
        ?.takeIf { it.overs > whole.last().overs && it.runs >= whole.last().runs }
    return whole + listOfNotNull(latest)
}

private fun PaceLine.cutAt(overs: Int): PaceLine = copy(points = points.filter { it.overs <= overs })

private const val RECENT = 5
