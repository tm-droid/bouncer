package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.models.WinProbabilityPoint
import com.tanush.bouncer.ui.components.premium.WinChart
import com.tanush.bouncer.ui.components.premium.WinFact
import com.tanush.bouncer.ui.components.premium.WinMoment
import com.tanush.bouncer.ui.components.premium.WinReading
import com.tanush.bouncer.ui.components.premium.WinTitle
import com.tanush.bouncer.ui.components.v2.boardChanceOf
import com.tanush.bouncer.ui.components.v2.resultWordsOf
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The win-chance chart: the innings being played (the whole chase of a finished match), as one side's
 * chance. The heading takes the header's own percentage, so the two never differ. Null without two sides
 * and two readings.
 */
internal fun winChartOf(
    match: CricketMatch,
    scorecard: Scorecard?,
    window: WinWindow,
    situation: LiveSituation?,
): WinChart? {
    if (window.points.size < 2 || match.teams.size < 2) return null
    val board = boardChanceOf(match, situation)
    val side = board?.side ?: leadTeamOf(match, scorecard, situation) ?: 0
    val readings = window.points.mapIndexed { i, point ->
        WinReading(window.overs[i], if (side == 0) point.team1Probability else point.team2Probability)
    }
    val won = resultWordsOf(match)?.winner == side
    return WinChart(
        title = titleOf(match, side, won, board?.percent ?: percentOf(readings.last())),
        fact = if (won) lowestOf(readings, window) else openingOf(readings, window),
        readings = readings,
        moments = window.innings?.let { namedMoments(match, scorecard, it, side, readings) }.orEmpty(),
        live = matchPhaseOf(match) == MatchPhase.IN_PLAY,
        placed = window.innings != null,
    )
}

private fun titleOf(match: CricketMatch, side: Int, won: Boolean, percent: Int): WinTitle {
    val name = sideName(match, side)
    return when {
        matchPhaseOf(match) == MatchPhase.IN_PLAY -> WinTitle.Now(name, percent)
        won -> WinTitle.Won(name)
        else -> WinTitle.NobodyWon(name)
    }
}

/** None when the record does not say which side was batting: a wicket is good news for only one of them. */
private fun namedMoments(match: CricketMatch, scorecard: Scorecard?, innings: Int, side: Int, readings: List<WinReading>): List<WinMoment> {
    val batting = teamOfInnings(match, scorecard, innings) ?: return emptyList()
    return momentsOf(readings, lineBats = batting == side, facts = inningsFacts(scorecard, innings))
}

/**
 * The readings to draw and how far into [innings] each was; [innings] is null when they do not say. [chase] is
 * whether that innings is after a target, which a Test's second is not.
 */
internal class WinWindow(
    val points: List<WinProbabilityPoint> = emptyList(),
    val overs: List<Float> = emptyList(),
    val innings: Int? = null,
    val chase: Boolean = false,
)

/**
 * The latest innings' readings. A chase also gets the last reading of the first innings as its start, but
 * only when that was the over the innings closed on. With too few of its own, the whole match is drawn.
 */
internal fun winWindowOf(history: List<WinProbabilityPoint>, scorecard: Scorecard?, limitedOvers: Boolean = true): WinWindow {
    val whole = WinWindow(history, history.map { it.over })
    val innings = history.mapNotNull { it.innings }.maxOrNull() ?: return whole
    val chase = limitedOvers && innings == 2
    val opening = listOfNotNull(if (chase) chaseOpening(history, scorecard) else null)
    // A reading that does not name its innings is the live one, taken just after the last over.
    val own = history.filter { (it.innings ?: innings) == innings && (it.innings != null || it === history.last()) }
    if (opening.size + own.size < 2) return whole
    val overs = own.runningFold(0f) { before, point ->
        maxOf(before, point.inningsOver?.let(::oversInFull) ?: (before + HALF_OVER))
    }
    return WinWindow(opening + own, overs.drop(1 - opening.size), innings, chase)
}

private fun chaseOpening(history: List<WinProbabilityPoint>, scorecard: Scorecard?): WinProbabilityPoint? {
    val closed = scorecard?.overs.orEmpty().filter { it.innings == 1 }.maxOfOrNull { it.over } ?: return null
    return history.lastOrNull { it.innings == 1 }?.takeIf { it.inningsOver?.roundToInt() == closed }
}

/** "4.3" is four overs and three balls: four and a half overs along the chart. */
internal fun oversInFull(notation: Float): Float {
    val whole = floor(notation)
    return whole + ((notation - whole) * TENTHS).roundToInt() / BALLS
}

private fun openingOf(readings: List<WinReading>, window: WinWindow): WinFact {
    val first = readings.first()
    return when {
        first.overs == 0f && window.chase -> WinFact.ChaseBegan(percentOf(first))
        first.overs == 0f || window.innings == null -> WinFact.LineStart(percentOf(first))
        else -> WinFact.AfterOver(percentOf(first), ceil(first.overs).toInt())
    }
}

private fun lowestOf(readings: List<WinReading>, window: WinWindow): WinFact {
    val lowest = readings.minBy { it.chance }
    return when {
        lowest.overs == 0f && window.chase -> WinFact.LowestAtStart(percentOf(lowest))
        lowest.overs == 0f || window.innings == null -> WinFact.LineStart(percentOf(readings.first()))
        // A chance that only ever rose was never "down to" anything.
        lowest === readings.first() -> openingOf(readings, window)
        else -> WinFact.LowestAfter(percentOf(lowest), ceil(lowest.overs).toInt())
    }
}

private fun percentOf(reading: WinReading): Int = (reading.chance * PERCENT).roundToInt()

private const val PERCENT = 100
private const val HALF_OVER = 0.5f
private const val TENTHS = 10
private const val BALLS = 6f
