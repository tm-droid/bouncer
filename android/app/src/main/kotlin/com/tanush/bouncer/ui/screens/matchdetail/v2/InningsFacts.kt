package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.v2.ballsFaced
import com.tanush.bouncer.ui.components.v2.battingIndexOf
import com.tanush.bouncer.ui.components.v2.resultWordsOf
import com.tanush.bouncer.ui.components.v2.splitInningsScore
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.screens.sameTeamName
import com.tanush.bouncer.utils.displayOvers

/**
 * One innings as the record has it: the server's over history, and the scorecard's fall of wickets for who
 * was out. Nothing is filled in; an over neither of them has is null or empty here.
 */
internal class InningsFacts(points: List<OverPoint>, card: Innings?) {
    private class Fall(val ball: Int, val name: String)

    private val byOver = points.associateBy { it.over }
    private val falls = card?.fallOfWickets.orEmpty().mapNotNull { fall ->
        CricketConstants.ballsFromOvers(displayOvers(fall.overs))?.let { Fall(it, fullNameOf(fall.batsman)) }
    }

    val overs: List<Int> = byOver.keys.sorted()

    /** The score after [over], or null where the history has a gap. Every innings starts at nothing. */
    fun scoreAfter(over: Int): Int? = if (over == 0) 0 else byOver[over]?.score

    fun wicketsAfter(over: Int): Int? = if (over == 0) 0 else byOver[over]?.wickets

    fun runsIn(over: Int): Int? = byOver[over]?.let { point ->
        point.runs ?: point.score?.let { score -> scoreAfter(over - 1)?.let { score - it } }
    }

    /** The larger of the two records' counts, as either can be an over behind the other. */
    fun wicketsIn(over: Int): Int {
        val counted = wicketsAfter(over)?.let { now -> wicketsAfter(over - 1)?.let { now - it } } ?: 0
        return maxOf(counted, outBetween((over - 1).toFloat(), over.toFloat()).size)
    }

    /** Who was out after [from] overs and by [to] overs, in order. */
    fun outBetween(from: Float, to: Float): List<String> {
        val balls = from * CricketConstants.BALLS_PER_OVER to to * CricketConstants.BALLS_PER_OVER
        return falls.filter { it.ball > balls.first && it.ball <= balls.second }.map { it.name }
    }
}

internal fun inningsFacts(scorecard: Scorecard?, innings: Int): InningsFacts =
    InningsFacts(scorecard?.overs.orEmpty().filter { it.innings == innings }, scorecard?.innings?.getOrNull(innings - 1))

/** The innings being played as the header's score has it, so that a chart never disagrees with the header. */
internal data class InningsNow(val innings: Int, val team: Int, val runs: Int, val wickets: Int?, val balls: Int)

/** Null when nobody is batting. The Hundred is left out: its history counts fives and its overs sixes. */
internal fun inningsNowOf(match: CricketMatch, situation: LiveSituation?): InningsNow? {
    val format = CricketConstants.formatFromMatchType(match.matchType, match.matchTitle)
    if (format == CricketConstants.MatchFormat.HUNDRED) return null
    val team = battingIndexOf(match, situation) ?: return null
    val score = splitInningsScore(match.teams[team].score).lastOrNull() ?: return null
    val balls = ballsFaced(match.teams[team]) ?: return null
    val innings = match.teams.take(2).sumOf { splitInningsScore(it.score).size }
    return InningsNow(innings, team, score.runs, score.wickets, balls)
}

/**
 * Which of the match's teams batted in [innings], or null. The history's code and the scorecard's name are
 * tried first. Then the first two innings by the id the server stamps, and by each other: they are never
 * the same side's.
 */
internal fun teamOfInnings(match: CricketMatch, scorecard: Scorecard?, innings: Int): Int? {
    if (match.teams.size < 2) return null
    named(match, scorecard, innings)?.let { return it }
    if (innings !in 1..2) return null
    named(match, scorecard, OTHER_OF_TWO - innings)?.let { return 1 - it }
    val id = scorecard?.probabilityTeamId?.takeIf { it.isNotBlank() } ?: return null
    val first = match.teams.take(2).indexOfFirst { it.teamId == id }.takeIf { it >= 0 } ?: return null
    return if (innings == 1) first else 1 - first
}

private fun named(match: CricketMatch, scorecard: Scorecard?, innings: Int): Int? {
    val code = scorecard?.overs?.firstOrNull { it.innings == innings && !it.team.isNullOrBlank() }?.team
    val listed = scorecard?.innings?.getOrNull(innings - 1)?.teamName
    return listOfNotNull(code, listed).firstNotNullOfOrNull { name ->
        match.teams.take(2).indexOfFirst { sameTeamName(it.name, name) || sameTeamName(it.acronym, name) }.takeIf { it >= 0 }
    }
}

internal fun sideName(match: CricketMatch, team: Int): String =
    match.teams[team].let { side -> teamShortName(side.name).ifBlank { side.acronym } }

/** The side the charts draw in gold: batting now, else the winner, else the one that batted last. */
internal fun leadTeamOf(match: CricketMatch, scorecard: Scorecard?, situation: LiveSituation?): Int? =
    battingIndexOf(match, situation)
        ?: resultWordsOf(match)?.winner
        ?: scorecard?.overs?.maxOfOrNull { it.innings }?.let { teamOfInnings(match, scorecard, it) }

private const val OTHER_OF_TWO = 3
