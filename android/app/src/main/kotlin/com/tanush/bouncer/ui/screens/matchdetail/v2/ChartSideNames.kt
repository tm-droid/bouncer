package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard

/**
 * What the charts call the two sides, the first leading. With an over history the first is the side that
 * batted first; without one it is the side whose innings the milestone feed follows, the latest. Where
 * nothing says which team that is, the server's own codes are used as they came.
 */
internal fun sideNames(match: CricketMatch, scorecard: Scorecard?, worm: OverWorm?): Pair<String, String> {
    val innings = if (worm != null) 1 else scorecard?.innings?.size?.coerceAtLeast(1) ?: 1
    val first = teamOfInnings(match, scorecard, innings)
    if (first != null) return sideName(match, first) to sideName(match, 1 - first)
    return if (match.teams.size < 2) worm?.team1Name.orEmpty() to worm?.team2Name.orEmpty() else phaseSideLabels(match, worm, scorecard)
}

/** 1 or 2: the innings of the side in gold. The later one when nothing says. */
internal fun leadInningsOf(match: CricketMatch, scorecard: Scorecard?, situation: LiveSituation?): Int {
    val lead = leadTeamOf(match, scorecard, situation) ?: return 2
    return if (teamOfInnings(match, scorecard, 1) == lead) 1 else 2
}
