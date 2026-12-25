package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.R
import com.tanush.bouncer.data.SearchRepository
import com.tanush.bouncer.data.SearchRepository.SearchResult.NewsResult
import com.tanush.bouncer.data.SearchRepository.SearchResult.PastMatchResult
import com.tanush.bouncer.data.SearchRepository.SearchResult.SeriesResult
import com.tanush.bouncer.ui.components.v2.PastMatchRow
import com.tanush.bouncer.viewmodels.SearchTab

// The cards that are a plain list of one kind of result; matches and players have files of their own.

internal fun pastMatchesSection(
    matches: List<PastMatchResult>,
    limit: Int,
    compact: Boolean,
    actions: SearchActions,
): SearchSection? = matches.sectionOrNull(
    R.string.search_section_past_matches, "pm", SearchTab.MATCHES, limit, compact, actions,
    key = { it.row.id },
) { result ->
    PastMatchRow(result.row, onClick = { actions.onMatch(result.row.toCricketMatch()) }, showDivider = false)
}

/** No heading: a crest and a team's name need none. */
internal fun teamsSection(
    results: SearchRepository.SearchResults,
    limit: Int,
    compact: Boolean,
    actions: SearchActions,
): SearchSection? {
    val matches = results.matches.map { it.match }
    return results.teams.sectionOrNull(
        null, "t", SearchTab.TEAMS, limit, compact, actions,
        key = { it.teamName },
    ) { result ->
        TeamSearchRow(
            teamName = result.teamName,
            acronym = result.teamAcronym,
            logoUrl = result.logoUrl,
            league = leagueOf(result.teamName, matches),
            onClick = { actions.onTeam(result.teamName) },
        )
    }
}

internal fun newsSection(
    news: List<NewsResult>,
    limit: Int,
    compact: Boolean,
    query: String,
    actions: SearchActions,
): SearchSection? = news.sectionOrNull(
    R.string.search_section_news, "n", SearchTab.NEWS, limit, compact, actions,
    key = { it.article.id },
) { result ->
    NewsSearchRow(
        title = result.article.headline,
        source = result.article.source,
        query = query,
        onClick = { actions.onNews(result.article) },
    )
}

internal fun seriesSection(
    series: List<SeriesResult>,
    limit: Int,
    compact: Boolean,
    query: String,
    actions: SearchActions,
): SearchSection? = series.sectionOrNull(
    R.string.search_section_tournaments, "s", SearchTab.TOURNAMENTS, limit, compact, actions,
    key = { it.seriesId },
) { result ->
    SeriesSearchRow(
        name = result.name,
        category = result.category,
        startDate = result.startDate,
        endDate = result.endDate,
        query = query,
        onClick = { actions.onSeries(result.seriesId) },
    )
}
