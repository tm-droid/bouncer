package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.data.SearchRepository.SearchResult.SeriesResult
import com.tanush.bouncer.data.SearchRepository.SearchResults
import com.tanush.bouncer.viewmodels.SearchTab
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTabsTest {

    private val found = SearchResults(series = listOf(SeriesResult("1", "The Ashes", "International", "", "", 1.0)))

    @Test
    fun `a tab with nothing in it gives way to All once the answers are in`() {
        assertEquals(SearchTab.ALL, shownTab(SearchTab.TEAMS, found, searching = false))
        assertEquals("the answer may still come", SearchTab.TEAMS, shownTab(SearchTab.TEAMS, found, searching = true))
        assertEquals(SearchTab.TOURNAMENTS, shownTab(SearchTab.TOURNAMENTS, found, searching = false))
        assertEquals("nothing anywhere is no reason to move", SearchTab.TEAMS, shownTab(SearchTab.TEAMS, SearchResults(), false))
    }
}
