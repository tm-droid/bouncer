package com.tanush.bouncer.ui

import com.tanush.bouncer.models.CricketMatch

// What Home's "For you" tab holds and in what order. No Compose, so it is tested.

/** The followed side a sentence in the reader's own card is about: an index into the match's teams. */
internal data class YourMatch(val match: CricketMatch, val about: Int)

/** "For you", top to bottom. No match is in more than one part. */
internal data class ForYou(
    val hero: CricketMatch?,
    /** The followed sides' latest results, then their next fixtures. */
    val yours: List<YourMatch>,
    /** What is on elsewhere, and what is next when little is. */
    val rest: List<CricketMatch>,
)

/**
 * [favouritesOrdered] must already be trimmed and lower-cased, most-wanted team first. [matches] may hold
 * a match twice, once from each list it was fetched in.
 */
internal fun forYouOf(matches: List<CricketMatch>, favouritesOrdered: List<String>, nowMs: Long): ForYou {
    val distinct = matches.distinctBy { it.id }
    val hero = heroMatchFor(distinct, favouritesOrdered, nowMs)
    val others = distinct.filterNot { it.id == hero?.id }
    val yours = yoursOf(others, favouritesOrdered, nowMs)
    val shown = yours.map { it.match.id }.toSet()
    return ForYou(hero, yours, restOf(others.filterNot { it.id in shown }, nowMs))
}

private fun yoursOf(matches: List<CricketMatch>, favouritesOrdered: List<String>, nowMs: Long): List<YourMatch> {
    val results = favouritesOrdered.mapNotNull { team ->
        matches.filter { it.isCompleted && it.sideOf(team) >= 0 }
            .maxByOrNull { it.startDateMs ?: Long.MIN_VALUE }?.let { YourMatch(it, it.sideOf(team)) }
    }
    val fixtures = favouritesOrdered.mapNotNull { team ->
        nextUpcomingMatch(matches.filter { it.sideOf(team) >= 0 }, nowMs)?.let { YourMatch(it, it.sideOf(team)) }
    }
    return results.distinctBy { it.match.id }.sortedByDescending { it.match.startDateMs ?: Long.MIN_VALUE }.take(MAX_RESULTS) +
        fixtures.distinctBy { it.match.id }.sortedBy { it.match.startDateMs ?: Long.MAX_VALUE }.take(MAX_FIXTURES)
}

/** Everything live; the next two days' biggest too when that leaves the page short; else the newest there is. */
private fun restOf(matches: List<CricketMatch>, nowMs: Long): List<CricketMatch> {
    val live = matches.filter { it.isLive }
    if (live.size >= ENOUGH_LIVE) return live
    val fixtures = fixturesFrom(matches, nowMs)
    val near = biggestFirst(fixtures.filter { it.startsIn(nowMs) <= NEAR_MS })
    val rest = live + near.ifEmpty { fixtures }.take(FILL)
    return rest.ifEmpty { matches.sortedByDescending { it.startDateMs ?: Long.MIN_VALUE }.take(FILL) }
}

/** Which side [team] (trimmed, lower-cased) is, or -1. */
private fun CricketMatch.sideOf(team: String): Int = teams.take(2).indexOfFirst { it.name.trim().lowercase() == team }

private const val ENOUGH_LIVE = 4
private const val FILL = 8
private const val MAX_RESULTS = 4
private const val MAX_FIXTURES = 3
