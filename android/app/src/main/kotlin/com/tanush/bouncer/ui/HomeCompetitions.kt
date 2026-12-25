package com.tanush.bouncer.ui

import com.tanush.bouncer.models.CricketMatch

/** A competition's matches, listed under its name once instead of on every row. */
internal data class CompetitionGroup(
    /** Stable across refreshes: a list key and what the group is matched on. */
    val key: String,
    /** Blank for matches from a list cached before the series was kept; their rows say what they are. */
    val name: String,
    val seriesId: String,
    val matches: List<CricketMatch>,
)

/**
 * [matches] under their competitions, each in the order it first appears, so the list keeps the
 * importance the server sorted it by. Competitions with a [followed] match come first: that is what the
 * reader opened the app for. Order inside a competition is untouched.
 */
internal fun groupByCompetition(
    matches: List<CricketMatch>,
    followed: (CricketMatch) -> Boolean = { false },
): List<CompetitionGroup> {
    val groups = matches.groupBy { it.seriesId.ifBlank { it.seriesName.trim().lowercase() } }
        .map { (key, inGroup) ->
            CompetitionGroup(
                key = key,
                name = inGroup.firstOrNull { it.seriesName.isNotBlank() }?.seriesName.orEmpty(),
                seriesId = inGroup.first().seriesId,
                matches = inGroup,
            )
        }
    val (first, rest) = groups.partition { it.matches.any(followed) }
    return first + rest
}

/** [matches] with the internationals first, then the known leagues; each part keeps its own order. */
internal fun biggestFirst(matches: List<CricketMatch>): List<CricketMatch> =
    matches.sortedBy { RANKING.indexOf(it.competitionType).let { rank -> if (rank < 0) RANKING.size else rank } }

private val RANKING = listOf("International", "League")

/**
 * "Vijay Hazare Trophy Elite" from "Vijay Hazare Trophy Elite 2026-27", for a heading over this season's own
 * matches. A name that is little but its year ("Test 2026") keeps it.
 */
internal fun withoutSeason(seriesName: String): String =
    seriesName.replace(SEASON, "").trim().takeIf { it.length >= MIN_SERIES_NAME } ?: seriesName

private val SEASON = Regex(""",?\s+\d{4}(?:[-/]\d{2,4})?$""")
private const val MIN_SERIES_NAME = 6
