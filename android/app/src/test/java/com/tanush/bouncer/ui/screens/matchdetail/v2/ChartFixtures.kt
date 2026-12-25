package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.OverPoint

/** Hurricanes batted first. The Graphs tab's tests share the match, and each brings its own overs. */
internal fun chartMatch(
    currentStatus: String,
    second: String = "",
    secondOvers: String = "",
    first: String = "128/6",
    firstOvers: String = "16",
    type: String = "T20",
    firstBatting: Boolean = false,
    winProbability: Double? = null,
) = CricketMatch(
    id = "1", seriesId = "1", matchTitle = "Hurricanes vs Renegades", matchType = type, status = "Live",
    teams = listOf(
        CricketMatch.Team("Hurricanes", first, "", firstBatting, null, "HBH", overs = firstOvers),
        CricketMatch.Team("Renegades", second, "", !firstBatting, null, "MLR", overs = secondOvers),
    ),
    venue = "", date = "", matchTime = "", score = null, currentStatus = currentStatus, info = "",
    winProbability = winProbability,
)

/** One innings from the runs of each of its overs. */
internal fun oversOf(innings: Int, team: String, runs: List<Int>, wickets: (Int) -> Int = { 0 }): List<OverPoint> {
    val scores = runs.runningFold(0, Int::plus).drop(1)
    return runs.mapIndexed { i, made ->
        OverPoint(innings = innings, over = i + 1, runs = made, score = scores[i], wickets = wickets(i + 1), team = team)
    }
}

internal fun inningsCard(team: String, vararg falls: Pair<String, String>) = Innings(
    teamName = team, score = "", overs = "", batsmen = emptyList(), bowlers = emptyList(),
    fallOfWickets = falls.map { (over, batter) -> FallOfWicket(score = "", overs = over, batsman = batter) },
    extras = "", total = "",
)
