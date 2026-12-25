package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.data.SearchRepository.SearchResult.TeamResult
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.nextUpcomingMatch
import com.tanush.bouncer.ui.withoutSeason

// A search for one team reads from its side: "Next v Thunder", "Beat Sixers". No Compose, so it is tested.

/**
 * The team [query] names outright, by its full name, the name everyone uses or its letters. Null when it
 * names none, or more than one: a page told from the wrong side is worse than one told from neither.
 */
internal fun searchSubjectOf(query: String, teams: List<TeamResult>): String? {
    val asked = query.trim()
    if (asked.isEmpty()) return null
    return teams.map { it.teamName to it.teamAcronym }
        .filter { (name, letters) -> listOf(name, teamShortName(name), letters).any { it.trim().equals(asked, ignoreCase = true) } }
        .map { it.first }
        .distinct()
        .singleOrNull()
}

/** Which side of [match] is [subject], or null when it is not playing. */
internal fun subjectSideOf(match: CricketMatch, subject: String): Int? =
    match.teams.take(2).indexOfFirst { sameTeamName(it.name, subject) }.takeIf { it >= 0 && match.teams.size >= 2 }

/** The subject's match that is on, its next, its latest result, then the rest as they were found. */
internal fun subjectFirst(matches: List<CricketMatch>, subject: String, nowMs: Long): List<CricketMatch> {
    val own = matches.filter { subjectSideOf(it, subject) != null }
    val lead = own.filter { it.isLive } + listOfNotNull(
        nextUpcomingMatch(own, nowMs),
        own.filter { it.isCompleted }.maxByOrNull { it.startDateMs ?: Long.MIN_VALUE },
    )
    return (lead + matches).distinctBy { it.id }
}

/** The league [team] plays in, going by the matches found with it. A tour is not somewhere a side belongs. */
internal fun leagueOf(team: String, matches: List<CricketMatch>): String? =
    matches.filter { it.seriesName.isNotBlank() && !it.competitionType.equals("International", ignoreCase = true) }
        .filter { subjectSideOf(it, team) != null }
        .groupingBy { withoutSeason(it.seriesName.trim()) }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
