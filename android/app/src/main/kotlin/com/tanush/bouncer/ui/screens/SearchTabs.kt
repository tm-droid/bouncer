package com.tanush.bouncer.ui.screens

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.SearchRepository
import com.tanush.bouncer.ui.components.v2.TextTabBarV2
import com.tanush.bouncer.viewmodels.SearchTab

/** The search screen's result tabs: what each shows, what it is called, and how many it holds. */

internal fun displayResultsFor(
    tab: SearchTab,
    results: SearchRepository.SearchResults,
): SearchRepository.SearchResults = when (tab) {
    SearchTab.ALL -> results
    SearchTab.MATCHES -> results.copy(
        teams = emptyList(), players = emptyList(), news = emptyList(), series = emptyList(),
        pastPlayers = emptyList()
    )
    SearchTab.PLAYERS -> results.copy(
        matches = emptyList(), teams = emptyList(), news = emptyList(), series = emptyList(),
        pastMatches = emptyList(), coverageNotice = null, headToHead = null
    )
    SearchTab.TEAMS -> results.copy(
        matches = emptyList(), players = emptyList(), news = emptyList(), series = emptyList(),
        pastMatches = emptyList(), coverageNotice = null, headToHead = null, pastPlayers = emptyList()
    )
    SearchTab.TOURNAMENTS -> results.copy(
        matches = emptyList(), teams = emptyList(), players = emptyList(), news = emptyList(),
        pastMatches = emptyList(), coverageNotice = null, headToHead = null, pastPlayers = emptyList()
    )
    SearchTab.NEWS -> results.copy(
        matches = emptyList(), teams = emptyList(), players = emptyList(), series = emptyList(),
        pastMatches = emptyList(), coverageNotice = null, headToHead = null, pastPlayers = emptyList()
    )
}

@StringRes
private fun tabLabel(tab: SearchTab): Int = when (tab) {
    SearchTab.ALL -> R.string.search_tab_all
    SearchTab.MATCHES -> R.string.section_matches
    SearchTab.PLAYERS -> R.string.search_section_players
    SearchTab.TEAMS -> R.string.search_section_teams
    SearchTab.TOURNAMENTS -> R.string.search_section_tournaments
    SearchTab.NEWS -> R.string.search_section_news
}

@Composable
internal fun SearchResultsTabRow(
    selectedTab: SearchTab,
    results: SearchRepository.SearchResults,
    onTabSelected: (SearchTab) -> Unit,
) {
    // A tab with nothing in it is a dead end; only All and the current tab show when empty.
    val tabs = SearchTab.entries.filter { it == SearchTab.ALL || it == selectedTab || tabCount(it, results) > 0 }
    // The tabs grow as results land. The older ScrollableTabRow drew its indicator against the previous
    // layout's tabs and crashed (ANDROID-52, ANDROID-5D); the row inside TextTabBarV2 places the tabs first.
    TextTabBarV2(
        tabs = tabs.map { tab ->
            val count = tabCount(tab, results)
            val label = stringResource(tabLabel(tab))
            if (count > 0) stringResource(R.string.search_section_with_count, label, count) else label
        },
        selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
        onSelect = { index -> tabs.getOrNull(index)?.let(onTabSelected) },
    )
}

/**
 * The tab to show for [selected]. Search opened from Series starts on Tournaments, and a player's name typed
 * there said nothing matched while the other tabs held seven: once the answers are in, that is All.
 */
internal fun shownTab(selected: SearchTab, results: SearchRepository.SearchResults, searching: Boolean): SearchTab =
    if (!searching && tabCount(selected, results) == 0 && results.totalCount > 0) SearchTab.ALL else selected

private fun tabCount(tab: SearchTab, results: SearchRepository.SearchResults): Int = when (tab) {
    SearchTab.ALL -> results.totalCount
    SearchTab.MATCHES -> results.matches.size + results.pastMatches.size
    SearchTab.PLAYERS -> results.players.size + results.pastPlayers.size
    SearchTab.TEAMS -> results.teams.size
    SearchTab.TOURNAMENTS -> results.series.size
    SearchTab.NEWS -> results.news.size
}
