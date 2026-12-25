package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Innings
import org.junit.Assert.assertEquals
import org.junit.Test

/** Who Summary says did best, for whom, and what for. */
class SummaryPerformersTest {

    private fun bat(name: String, runs: String, balls: String = "50", out: String = "b X") =
        BatsmanStats(name, out, runs, balls, "0", "0", "0")

    private fun bowl(name: String, wickets: String, runs: String) = BowlerStats(name, "20", "2", runs, wickets, "0", "0", "3")

    private fun innings(team: String, batters: List<BatsmanStats>, bowlers: List<BowlerStats>) =
        Innings(team, "300", "90", batters, bowlers, emptyList(), extras = "", total = "")

    private val match = CricketMatch(
        id = "1", seriesId = "", matchTitle = "", matchType = "TEST", status = "",
        teams = listOf("England" to "ENG", "South Africa" to "RSA").map { (name, code) ->
            CricketMatch.Team(name = name, score = "", status = "", isBatting = false, logoUrl = null, acronym = code)
        },
        venue = "", date = "", matchTime = "", score = null, currentStatus = "", info = "",
    )

    private val card = listOf(
        innings(
            "ENG 1st Innings",
            listOf(bat("Joe Root", "148", out = "not out"), bat("Ben Duckett", "40")),
            listOf(bowl("Marco Jansen", "6", "96")),
        ),
        innings("RSA 1st Innings", listOf(bat("Temba Bavuma", "70")), listOf(bowl("Mark Wood", "4", "60"))),
        innings("RSA 2nd Innings", listOf(bat("Aiden Markram", "124")), listOf(bowl("Joe Root", "2", "30"))),
    )

    @Test
    fun `a bowler is credited to their own side, and a batter's innings is numbered`() {
        val best = bestPerformancesOf(card, match)
        assertEquals(listOf("Joe Root", "Aiden Markram", "Marco Jansen", "Mark Wood"), best.map { it.player })
        assertEquals(listOf("England", "South Africa", "South Africa", "England"), best.map { it.team })
        assertEquals(PerformanceNote.HighestScore, best[0].note)
        assertEquals(PerformanceNote.InInnings(2), best[1].note)
        assertEquals(PerformanceNote.BestBowling, best[2].note)
        assertEquals("6-96", best[2].figure)
    }

    @Test
    fun `the player of the match is not listed again for the same innings`() {
        val featured = featuredPlayersOf(listOf("Joe Root"), card)
        assertEquals("148*", featured.single().figure)
        val best = bestPerformancesOf(card, match, featured)
        assertEquals(listOf("Aiden Markram", "Temba Bavuma"), best.filterNot { it.isBowling }.map { it.player })
        assertEquals("the best score was the one above", PerformanceNote.InInnings(2), best[0].note)
    }

    @Test
    fun `an award spelt another way is still one player`() {
        val spelt = listOf(innings("ENG", emptyList(), listOf(bowl("Mohammed Shami (c)", "5", "35"))))
        val featured = featuredPlayersOf(listOf("Mohammad Shami"), spelt)
        assertEquals("Mohammed Shami", featured.single().name)
        assertEquals(emptyList<Performance>(), bestPerformancesOf(spelt, match, featured))
    }

    @Test
    fun `an all-rounder is shown by the better half, and an unknown name by the name alone`() {
        val allRound = listOf(
            innings("ENG", listOf(bat("Sam Curran", "20")), emptyList()),
            innings("RSA", emptyList(), listOf(bowl("Sam Curran", "4", "31"))),
        )
        assertEquals("4-31", featuredPlayersOf(listOf("Sam Curran"), allRound).single().figure)
        assertEquals("", featuredPlayersOf(listOf("Nobody Here"), allRound).single().figure)
    }
}
