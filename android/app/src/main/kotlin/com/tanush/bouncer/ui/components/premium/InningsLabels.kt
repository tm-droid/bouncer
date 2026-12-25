package com.tanush.bouncer.ui.components.premium

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.screens.matchdetail.v2.inningsNameOf

/** Whose innings a card is. [number] is null unless the side batted twice. */
@Immutable
internal data class InningsSide(val name: String, val team: CricketMatch.Team?, val number: Int?)

/**
 * The side of each innings. The number is the heading's own ("NZ 1st Innings"), or counted when a side
 * comes up twice in headings that give none, as Cricsheet's do.
 */
internal fun inningsSidesOf(innings: List<Innings>, teams: List<CricketMatch.Team>): List<InningsSide> {
    val named = innings.map { inningsNameOf(it.teamName, teams) }
    val batted = named.groupingBy { it.team }.eachCount()
    val seen = mutableMapOf<String, Int>()
    return named.map { name ->
        val nth = seen.merge(name.team, 1, Int::plus)
        InningsSide(
            name = teamShortName(name.team),
            team = teams.firstOrNull { it.name == name.team },
            number = name.number ?: nth.takeIf { (batted[name.team] ?: 0) > 1 },
        )
    }
}

/** "first innings", for a match in which that needs saying. */
@Composable
internal fun inningsNumberText(number: Int?): String? = when (number) {
    null -> null
    1 -> stringResource(R.string.scorecard_first_innings)
    2 -> stringResource(R.string.scorecard_second_innings)
    else -> null
}
