package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch

/**
 * Which of the two sides is at the crease in a live match: 0, 1, or null when it cannot be told.
 *
 * Cricbuzz's match list stopped naming the batting side, so [CricketMatch.Team.isBatting] is false for
 * both on nearly every live match. What is left says it just as surely: the side the status says needs
 * the runs, the server's situation, or the one side with a score. The status comes first because the
 * situation can lag an innings behind it. At an innings break nobody is batting, unless the chasing
 * side already has a score: then it is the server's "Innings Break" that is out of date.
 */
fun battingIndexOf(match: CricketMatch, situation: LiveSituation? = null): Int? {
    val teams = match.teams.take(2)
    val live = determineMatchStatus(match) == MatchStatusType.Live
    // The list can call a match live for a while after its status says who won.
    if (!live || match.isCompleted || teams.size < 2) return null
    val chasing = chasingIndex(match)
    // Set a target but not yet in: the innings just made is still the score to show.
    if (chasing != null) return chasing.takeIf { teams[it].score.isNotBlank() }
    if (match.currentStatus.contains("innings break", ignoreCase = true)) return null
    val said = situation?.battingTeamIsTeam1 ?: return battingFromScores(match, teams)
    return if (said) 0 else 1
}

/** With nothing said about who is in: the side marked as batting, the only one with a score, or the one still to finish. */
private fun battingFromScores(match: CricketMatch, teams: List<CricketMatch.Team>): Int? {
    val flagged = teams.indexOfFirst { it.isBatting }
    if (flagged >= 0) return flagged
    val only = teams.indices.singleOrNull { teams[it].score.isNotBlank() }
    if (only != null) return only.takeUnless { side -> isInningsOver(match, teams[side]) }
    return stillToFinish(match) ?: statedLeadOf(match)?.first
}

/**
 * The side whose innings is unfinished when the other's is done: out, or out of overs. It is what is left
 * when the status line is about something else ("Rain stops play"). Null in a Test, which has no last over.
 */
private fun stillToFinish(match: CricketMatch): Int? {
    if (inningsLimit(match) == null) return null
    val done = match.teams.take(2).map { isInningsOver(match, it) }
    return if (done.count { it } == 1) done.indexOf(false) else null
}

/** All out, or bowled its overs. */
private fun isInningsOver(match: CricketMatch, team: CricketMatch.Team): Boolean {
    val allOut = splitInningsScore(team.score).lastOrNull()?.wickets?.let { it >= ALL_OUT } == true
    val limit = inningsLimit(match) ?: return allOut
    return allOut || (ballsFaced(team) ?: 0) >= limit
}

private fun inningsLimit(match: CricketMatch): Int? =
    CricketConstants.inningsBalls(CricketConstants.formatFromMatchType(match.matchType))

private const val ALL_OUT = 10

/** [situation] unless it is still describing the innings before the one being played. */
fun currentSituation(match: CricketMatch, situation: LiveSituation?): LiveSituation? {
    val said = situation?.battingTeamIsTeam1 ?: return situation
    val batting = battingIndexOf(match, situation) ?: return situation
    return situation.takeIf { said == (batting == 0) }
}

private fun chasingIndex(match: CricketMatch): Int? {
    val name = when (val line = chaseLineFor(match)) {
        is HeroLine.Chase -> line.team
        is HeroLine.TestNeed -> line.team
        else -> return null
    }
    return match.teams.take(2)
        .indexOfFirst { it.name.equals(name, ignoreCase = true) || it.acronym.equals(name, ignoreCase = true) }
        .takeIf { it >= 0 }
}
