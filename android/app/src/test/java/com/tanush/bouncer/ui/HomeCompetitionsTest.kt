package com.tanush.bouncer.ui

import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCompetitionsTest {

    private fun match(id: String, seriesId: String, series: String, home: String = "A") = CricketMatch(
        id = id, seriesId = seriesId, matchTitle = "$home vs B", matchType = "T20", status = "Live",
        teams = listOf(home, "B").map { CricketMatch.Team(name = it, score = "", status = "", isBatting = false, logoUrl = null) },
        venue = "", date = "", matchTime = "", score = null, currentStatus = "", info = "", seriesName = series,
    )

    @Test
    fun `matches split across the list join under one heading, in first-seen order`() {
        val groups = groupByCompetition(
            listOf(match("1", "10", "Ranji Trophy"), match("2", "20", "BBL"), match("3", "10", "Ranji Trophy")),
        )
        assertEquals(listOf("Ranji Trophy", "BBL"), groups.map { it.name })
        assertEquals(listOf("1", "3"), groups.first().matches.map { it.id })
        assertEquals("10", groups.first().seriesId)
    }

    @Test
    fun `a competition with a followed side comes first`() {
        val groups = groupByCompetition(
            listOf(match("1", "10", "Ranji Trophy"), match("2", "20", "BBL", home = "Sydney Sixers")),
        ) { m -> m.teams.any { it.name == "Sydney Sixers" } }
        assertEquals(listOf("BBL", "Ranji Trophy"), groups.map { it.name })
    }

    @Test
    fun `with no series id the name groups them, whatever its case`() {
        val groups = groupByCompetition(listOf(match("1", "", "CPL 2026"), match("2", "", "cpl 2026 ")))
        assertEquals(1, groups.size)
        assertEquals("CPL 2026", groups.single().name)
    }

    @Test
    fun `an old cached match with no series is kept, under no heading`() {
        val groups = groupByCompetition(listOf(match("1", "", ""), match("2", "20", "BBL")))
        assertEquals(listOf("", "BBL"), groups.map { it.name })
        assertEquals(2, groups.sumOf { it.matches.size })
    }

    @Test
    fun `every group has its own key, so list keys never repeat`() {
        val groups = groupByCompetition(listOf(match("1", "10", "X"), match("2", "11", "X"), match("3", "", "X")))
        assertEquals(groups.size, groups.map { it.key }.toSet().size)
        assertTrue(groupByCompetition(emptyList()).isEmpty())
    }

    @Test
    fun `a heading leaves the season out, but not a name that is only its year`() {
        assertEquals("Vijay Hazare Trophy Elite", withoutSeason("Vijay Hazare Trophy Elite 2026-27"))
        assertEquals("England tour of South Africa", withoutSeason("England tour of South Africa, 2026"))
        assertEquals("CPL 2026", withoutSeason("CPL 2026"))
        assertEquals("The Hundred Mens Competition", withoutSeason("The Hundred Mens Competition"))
    }

    @Test
    fun `internationals come before leagues, and those before everything else`() {
        val listed = listOf("Domestic", "League", "International", "League").mapIndexed { i, type ->
            match("$i", "$i", "Series $i").copy(competitionType = type)
        }
        assertEquals(listOf("2", "1", "3", "0"), biggestFirst(listed).map { it.id })
    }
}
