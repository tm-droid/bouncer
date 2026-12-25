package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import org.junit.Assert.assertEquals
import org.junit.Test

/** The top performers on Summary, and how an innings is titled. */
class LiveAndSummaryDerivationTest {

    private fun innings(
        score: String = "141/3",
        overs: String = "16.3",
        fow: List<FallOfWicket> = emptyList(),
        batsmen: List<BatsmanStats> = emptyList(),
        bowlers: List<BowlerStats> = emptyList(),
    ) = Innings(
        teamName = "India",
        score = score,
        overs = overs,
        batsmen = batsmen,
        bowlers = bowlers,
        fallOfWickets = fow,
        extras = "",
        total = score,
    )

    private fun bat(name: String, runs: String, balls: String) = BatsmanStats(name, "c X b Y", runs, balls, "0", "0", "0")
    private fun bowl(name: String, wickets: String, runs: String) = BowlerStats(name, "4", "0", runs, wickets, "0", "0", "0")

    @Test
    fun `top performers are the two highest scores and the two best figures`() {
        val inn = innings(
            batsmen = listOf(bat("A", "12", "10"), bat("B", "64", "40"), bat("C", "64", "38"), bat("D", "0", "3")),
            bowlers = listOf(bowl("P", "1", "20"), bowl("Q", "3", "31"), bowl("R", "3", "24"), bowl("S", "0", "10")),
        )
        val (batters, bowlers) = topPerformers(inn)
        // Level on runs, the quicker innings ranks first; level on wickets, the cheaper figures.
        assertEquals(listOf("C", "B"), batters.map { it.name })
        assertEquals(listOf("R", "Q"), bowlers.map { it.name })
    }

    @Test
    fun `nobody who did not score or take a wicket is a top performer`() {
        val (batters, bowlers) = topPerformers(innings(batsmen = listOf(bat("D", "0", "3")), bowlers = listOf(bowl("S", "0", "10"))))
        assertEquals(emptyList<BatsmanStats>(), batters)
        assertEquals(emptyList<BowlerStats>(), bowlers)
    }

    @Test
    fun `an innings is titled by its side in full, and by its number only when there are two`() {
        val match = CricketMatch(
            id = "1", seriesId = "", matchTitle = "", matchType = "TEST", status = "",
            teams = listOf("New Zealand" to "NZ", "Australia" to "AUS").map { (name, code) ->
                CricketMatch.Team(name = name, score = "", status = "", isBatting = false, logoUrl = null, acronym = code)
            },
            venue = "", date = "", matchTime = "", score = null, currentStatus = "", info = "",
        )
        assertEquals(InningsName("New Zealand", 1), inningsNameOf("NZ 1st Innings", match))
        assertEquals(InningsName("Australia", 2), inningsNameOf("AUS 2nd Innings (f/o)", match))
        assertEquals(InningsName("New Zealand", null), inningsNameOf("NZ", match))
        assertEquals("a heading for neither side is kept", InningsName("Barbados", null), inningsNameOf("Barbados", match))
    }
}
