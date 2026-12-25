package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.data.SearchRepository.SearchResult.TeamResult
import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When a search is about one team, and what its page then leads with. */
class SearchSubjectTest {
    private val now = 1_800_000_000_000L

    private fun team(name: String, letters: String = "") = TeamResult(name, letters, null, 1.0)

    private fun match(
        id: String,
        a: String,
        b: String,
        state: String = "Upcoming",
        inHours: Int = 0,
        series: String = "Big Bash League 2026-27",
        kind: String = "League",
    ) = CricketMatch(
        id = id, seriesId = "s", matchTitle = "$a v $b", matchType = "T20", status = state,
        teams = listOf(a, b).map { CricketMatch.Team(name = it, score = "", status = "", isBatting = false, logoUrl = null) },
        venue = "", date = "", matchTime = "", score = null, currentStatus = state, info = "",
        competitionType = kind, seriesName = series, startDateMs = now + inHours * 3_600_000L,
    )

    @Test
    fun `a team is named by its full name, its nickname or its letters`() {
        val teams = listOf(team("Melbourne Renegades", "MLR"), team("Melbourne Renegades Women", "MLRW"), team("Melbourne Stars", "MLS"))
        assertEquals("Melbourne Renegades", searchSubjectOf("Renegades", teams))
        assertEquals("Melbourne Renegades", searchSubjectOf(" melbourne renegades ", teams))
        assertEquals("Melbourne Stars", searchSubjectOf("mls", teams))
        assertNull("part of a name could be any of them", searchSubjectOf("Melbourne", teams))
        assertNull(searchSubjectOf("", teams))
    }

    @Test
    fun `letters two teams share name neither`() {
        assertNull(searchSubjectOf("SA", listOf(team("South Africa", "SA"), team("South Australia", "SA"))))
    }

    @Test
    fun `the subject's live match, next match and latest result lead`() {
        val found = listOf(
            match("later", "Sixers", "Heat", inHours = 90),
            match("old", "Sixers", "Stars", "Sixers won by 5 runs", -90),
            match("next", "Thunder", "Sixers", inHours = 20),
            match("other", "Heat", "Stars", inHours = 1),
            match("new", "Heat", "Sixers", "Heat won by 5 runs", -20),
            match("live", "Sixers", "Hurricanes", "Live"),
        )
        assertEquals(
            listOf("live", "next", "new", "later", "old", "other"),
            subjectFirst(found, "Sixers", now).map { it.id },
        )
    }

    @Test
    fun `a team's league is the one it is found in most, and never a tour`() {
        val league = listOf(
            match("1", "Sixers", "Heat"),
            match("2", "Sixers", "Stars"),
            match("3", "Sixers", "X", series = "Champions Cup"),
        )
        assertEquals("Big Bash League", leagueOf("Sixers", league))
        assertNull(leagueOf("Thunder", league))
        val tour = match("4", "India", "England", series = "England tour of India, 2026", kind = "International")
        assertNull(leagueOf("India", listOf(tour)))
    }
}
