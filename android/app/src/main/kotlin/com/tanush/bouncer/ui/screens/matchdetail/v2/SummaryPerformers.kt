package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.runtime.Immutable
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.ui.components.premium.InningsSide
import com.tanush.bouncer.ui.components.premium.indexOfPlayer
import com.tanush.bouncer.ui.components.premium.inningsSidesOf
import com.tanush.bouncer.ui.components.v2.isTestMatch
import com.tanush.bouncer.ui.components.v2.teamShortName

/** What a performance is remembered as. [InInnings] and [Chasing] are for the ones that were not the best. */
internal sealed interface PerformanceNote {
    data object HighestScore : PerformanceNote
    data object BestBowling : PerformanceNote
    data object Chasing : PerformanceNote
    data class InInnings(val number: Int) : PerformanceNote
    data object None : PerformanceNote
}

/** One player's innings or spell. [figure] is "148*" or "6-96", [took] the balls or overs it took. */
@Immutable
internal data class Performance(
    val player: String,
    val profileUrl: String,
    /** The player's own side, never the one they did it to. */
    val team: String,
    val note: PerformanceNote,
    val figure: String,
    val took: String,
    val isBowling: Boolean,
)

/** The player of the match and the best thing they did, blank when the card does not have them. */
@Immutable
internal data class FeaturedPlayer(val name: String, val profileUrl: String, val figure: String)

/** Figures for each of the [names] the match was awarded to. */
internal fun featuredPlayersOf(names: List<String>, innings: List<Innings>): List<FeaturedPlayer> =
    names.filter { it.isNotBlank() }.map { name ->
        val batted = innings.mapNotNull { inn -> inn.batsmen.getOrNull(indexOfPlayer(inn.batsmen.map { it.name }, name)) }
            .maxByOrNull { count(it.runs) }
        val bowled = innings.mapNotNull { inn -> inn.bowlers.getOrNull(indexOfPlayer(inn.bowlers.map { it.name }, name)) }
            .maxByOrNull { count(it.wickets) }
        // The card's spelling, which is what the list under it is matched on: the award can say Mohammad for Mohammed.
        FeaturedPlayer(
            name = fullNameOf(batted?.name ?: bowled?.name ?: name),
            profileUrl = batted?.profileUrl ?: bowled?.profileUrl.orEmpty(),
            figure = betterFigure(batted, bowled),
        )
    }

private fun betterFigure(batted: BatsmanStats?, bowled: BowlerStats?): String = when {
    bowled != null && count(bowled.wickets) * RUNS_TO_A_WICKET > count(batted?.runs) -> "${bowled.wickets}-${bowled.runs}"
    batted != null -> runsText(batted)
    else -> ""
}

private fun runsText(batter: BatsmanStats): String = batter.runs + if (batter.isNotOut) NOT_OUT else ""

private fun count(figure: String?): Int = figure?.toIntOrNull() ?: 0

/**
 * The two highest scores and the two best spells of the match, batting first. The one in the [featured] card
 * above is left out, so nothing is said twice.
 */
internal fun bestPerformancesOf(
    innings: List<Innings>,
    match: CricketMatch,
    featured: List<FeaturedPlayer> = emptyList(),
): List<Performance> {
    val sides = inningsSidesOf(innings, match.teams)
    val hasChase = innings.size == 2 && !isTestMatch(match)
    val batting = innings.flatMapIndexed { i, inn -> battingOf(inn, sides[i], chasing = hasChase && i == 1) }
        .sortedWith(compareByDescending<Ranked> { it.main }.thenBy { it.cost })
    val bowling = innings.flatMapIndexed { i, inn -> bowlingOf(inn, sides[i], match) }
        .sortedWith(compareByDescending<Ranked> { it.main }.thenBy { it.cost })
    return listOf(batting to PerformanceNote.HighestScore, bowling to PerformanceNote.BestBowling).flatMap { (ranked, bestNote) ->
        ranked.map { it.performance }
            .mapIndexed { i, one -> if (i == 0) one.copy(note = bestNote) else one }
            .filterNot { one -> featured.any { it.name == one.player && it.figure == one.figure } }
            .take(EACH)
    }
}

/** [main] is what ranks it, runs or wickets; [cost] parts two level on that, balls faced or runs given. */
private class Ranked(val performance: Performance, val main: Int, val cost: Int)

private fun battingOf(innings: Innings, side: InningsSide, chasing: Boolean): List<Ranked> =
    topPerformers(innings).first.map { batter ->
        val note = when {
            side.number != null -> PerformanceNote.InInnings(side.number)
            chasing -> PerformanceNote.Chasing
            else -> PerformanceNote.None
        }
        Ranked(
            Performance(
                player = fullNameOf(batter.name),
                profileUrl = batter.profileUrl,
                team = side.name,
                note = note,
                figure = runsText(batter),
                took = batter.balls,
                isBowling = false,
            ),
            main = count(batter.runs),
            cost = batter.balls.toIntOrNull() ?: Int.MAX_VALUE,
        )
    }

private fun bowlingOf(innings: Innings, side: InningsSide, match: CricketMatch): List<Ranked> {
    val fielding = match.teams.firstOrNull { side.team != null && it.name != side.team.name }
    val team = fielding?.let { teamShortName(it.name) }.orEmpty()
    return topPerformers(innings).second.map { bowler ->
        Ranked(
            Performance(
                player = fullNameOf(bowler.name),
                profileUrl = bowler.profileUrl,
                team = team,
                note = PerformanceNote.None,
                figure = "${bowler.wickets}-${bowler.runs}",
                took = bowler.overs,
                isBowling = true,
            ),
            main = count(bowler.wickets),
            cost = bowler.runs.toIntOrNull() ?: Int.MAX_VALUE,
        )
    }
}

/** After a score, for a batter who was never out: "82*". */
internal const val NOT_OUT = "*"
private const val EACH = 2

/** Roughly what a wicket is worth beside runs, for choosing which of an all-rounder's figures to show. */
private const val RUNS_TO_A_WICKET = 20
