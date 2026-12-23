package com.tanush.bouncer.ui.widgets

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.models.SanwebMatchSummary
import com.tanush.bouncer.services.MatchCacheService

// Where a widget pinned to one match finds it: the app's caches, or the server's lists when those have expired.

private val CACHED_LISTS = listOf(MatchCacheService.LIVE, MatchCacheService.UPCOMING, MatchCacheService.RECENT)

internal suspend fun cachedMatches(): List<CricketMatch> =
    CACHED_LISTS.flatMap { status ->
        MatchCacheService.getMatches(status) ?: MatchCacheService.getOfflineMatches(status).orEmpty()
    }

/** Matches in a cache that has not expired. */
internal suspend fun freshIds(): Set<String> =
    CACHED_LISTS.flatMap { MatchCacheService.getMatches(it).orEmpty() }.mapTo(mutableSetOf()) { it.id }

/** The pinned [ids] to read from the server: not in an unexpired cache, and not already known to be over. */
internal fun idsToLookUp(
    ids: Set<String>,
    automaticId: String?,
    freshIds: Set<String>,
    previous: Map<String, WidgetSnapshot>,
): Set<String> = ids.filterTo(mutableSetOf()) { id ->
    id != automaticId && id !in freshIds && previous[id]?.isComplete != true
}

/** [snapshot] with the short team names [known] has for the same sides; the server's lists carry full names only. */
internal fun withShortNames(snapshot: WidgetSnapshot, known: WidgetSnapshot?): WidgetSnapshot {
    if (known == null) return snapshot
    val short = mapOf(known.team1Name to known.team1Abbr, known.team2Name to known.team2Abbr).filterValues { it.isNotBlank() }
    return snapshot.copy(
        team1Abbr = short[snapshot.team1Name] ?: snapshot.team1Abbr,
        team2Abbr = short[snapshot.team2Name] ?: snapshot.team2Abbr,
    )
}

internal fun SanwebMatchSummary.cricketTeams(): List<CricketMatch.Team> = teams.map { team ->
    CricketMatch.Team(
        name = team.name,
        score = team.score,
        status = "",
        isBatting = team.isBatting,
        logoUrl = null,
        teamId = team.teamId,
    )
}
