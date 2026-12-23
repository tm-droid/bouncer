package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.MatchPhaseData
import com.tanush.bouncer.ui.components.MomentumShift
import kotlin.math.abs

/** A side's figures inside one phase; [overs] is how many of its overs it batted. */
private class PhaseFigures(val runs: Int, val wickets: Int, val overs: Int) {
    val rate: Float get() = runs.toFloat() / overs
}

private class PhaseWindow(val name: String, val from: Int, val to: Int) {
    operator fun contains(over: Int): Boolean = over in from..to
}

/**
 * The phases of a limited-overs match with both innings in them, from the server's over history.
 *
 * Side 1 is the side that batted first. The card used to carry one innings whatever the match had
 * played, so the chasing side read "Yet to bat" on a finished match.
 *
 * None for a shortened match: its powerplay is cut too, and a nine-over innings has no "Overs 7-15".
 */
internal fun inningsPhases(overs: List<OverPoint>, format: MatchFormat, isLive: Boolean): List<MatchPhaseData> {
    if (shortened(oversASide(overs), inningsOvers(format)) != null) return emptyList()
    val first = overs.filter { it.innings == 1 }.associateBy { it.over }
    val second = overs.filter { it.innings == 2 }.associateBy { it.over }
    val lastOver = (first.keys + second.keys).maxOrNull() ?: return emptyList()
    val batting = second.ifEmpty { first }
    val currentOver = (batting.keys.maxOrNull() ?: 0) + 1
    return windowsFor(format, lastOver).mapNotNull { window ->
        val a = figuresIn(first, window)
        val b = figuresIn(second, window)
        if (a == null && b == null) return@mapNotNull null
        MatchPhaseData(
            phaseName = window.name,
            overs = "${window.from}-${window.to}",
            team1Runs = a?.runs,
            team1Wickets = a?.wickets,
            team2Runs = b?.runs,
            team2Wickets = b?.wickets,
            team2Batted = second.isNotEmpty(),
            momentumShift = betterSide(a, b),
            isActive = isLive && currentOver in window,
        )
    }
}

private fun windowsFor(format: MatchFormat, lastOver: Int): List<PhaseWindow> {
    // The shared constants give a T10 the T20 windows, whose powerplay is most of its innings.
    val powerplayEnd = if (format == MatchFormat.T10) T10_POWERPLAY_END else CricketConstants.powerplayEndOver(format)
    val deathStart = if (format == MatchFormat.T10) T10_DEATH_START else CricketConstants.deathStartOver(format)
    // The whole innings, not the overs bowled so far: the over in progress is past the last completed one.
    val fullInnings = CricketConstants.inningsBalls(format)?.div(CricketConstants.BALLS_PER_OVER) ?: 0
    return listOf(
        PhaseWindow("Powerplay", 1, powerplayEnd),
        PhaseWindow("Middle Overs", powerplayEnd + 1, deathStart - 1),
        PhaseWindow("Death Overs", deathStart, maxOf(lastOver, deathStart, fullInnings)),
    )
}

private const val T10_POWERPLAY_END = 3
private const val T10_DEATH_START = 8

/** Null when the side has no over in the window, or the history cannot say what it scored there. */
private fun figuresIn(innings: Map<Int, OverPoint>, window: PhaseWindow): PhaseFigures? {
    val last = innings.keys.filter { it in window.from..window.to }.maxOrNull() ?: return null
    val end = innings.getValue(last)
    val before = if (window.from == 1) OverPoint(innings = end.innings, over = 0, score = 0, wickets = 0) else innings[window.from - 1]
    val runs = (end.score ?: return null) - (before?.score ?: return null)
    val wickets = (end.wickets ?: return null) - (before.wickets ?: return null)
    return PhaseFigures(runs, wickets, last - window.from + 1)
}

/** The faster scorer in the phase. Nobody, until both have batted in it. */
private fun betterSide(a: PhaseFigures?, b: PhaseFigures?): MomentumShift? = when {
    a == null || b == null -> null
    abs(a.rate - b.rate) < LEVEL_RATE -> MomentumShift.BALANCED
    a.rate > b.rate -> MomentumShift.TEAM1_STRONG
    else -> MomentumShift.TEAM2_STRONG
}

/** Rates closer than this many runs an over are level. */
private const val LEVEL_RATE = 0.25f

/**
 * The two side labels, the one that batted first leading. The server's own codes where it sent them:
 * they can match neither team's name nor its acronym, and a lookup that failed would then put each
 * side's figures under the other. Without them, the side of the innings the milestone feed follows.
 */
internal fun phaseSideLabels(match: CricketMatch, worm: OverWorm?, scorecard: Scorecard?): Pair<String, String> {
    val codes = match.teams.take(2).map { it.acronym.ifBlank { it.name } }
    val named = worm?.team1Name.orEmpty().ifBlank { scorecard?.innings?.lastOrNull()?.teamName.orEmpty() }
    val second = match.teams[1]
    val secondLeads = named.isNotBlank() &&
        (named.equals(second.name, ignoreCase = true) || named.equals(second.acronym, ignoreCase = true))
    val (lead, other) = if (secondLeads) codes[1] to codes[0] else codes[0] to codes[1]
    return worm?.team1Name.orEmpty().ifBlank { lead } to worm?.team2Name.orEmpty().ifBlank { other }
}
