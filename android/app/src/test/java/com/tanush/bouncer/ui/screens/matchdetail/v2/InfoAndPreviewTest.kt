package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.ui.screens.FormResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The facts Info states, and what the preview of a fixture is made of. */
class InfoAndPreviewTest {

    private fun side(name: String, score: String = "", overs: String = "0.0", id: String = "") = CricketMatch.Team(
        name = name, score = score, status = "", isBatting = false, logoUrl = null, overs = overs, teamId = id,
    )

    private fun match(
        id: String = "1",
        teams: List<CricketMatch.Team> = listOf(side("Sydney Thunder", id = "7"), side("Melbourne Renegades", id = "8")),
        status: String = "Preview",
        line: String = "",
    ) = CricketMatch(
        id = id, seriesId = "900", matchTitle = "", matchType = "T20", status = status, teams = teams,
        venue = "Bellerive Oval, Hobart", date = "Sun 28 Dec 2025", matchTime = "4:15 PM", score = null,
        currentStatus = line, info = "", competitionType = "League", seriesName = "Big Bash League", matchDesc = "11th Match",
    )

    private fun entry(position: Int, id: String, name: String, matches: Int, won: Int) = PointsTableEntry(
        position = position, teamName = name, teamAcronym = "", teamId = id, matches = matches, won = won,
        lost = matches - won, netRunRate = 0.0, points = won * 2,
    )

    @Test
    fun `a league match is one of its season, and any other keeps its own name`() {
        val league = infoDetailRows(match()).first { it.label == R.string.info_match }
        assertEquals(InfoRow(R.string.info_match, "11th", R.string.info_of_the_season), league)
        val test = match().copy(matchType = "TEST", matchDesc = "2nd Test", competitionType = "International")
        val rows = infoDetailRows(test)
        assertEquals(InfoRow(R.string.info_match, "2nd Test"), rows.first { it.label == R.string.info_match })
        assertTrue("its name has said the format", rows.none { it.label == R.string.match_info_format })
    }

    @Test
    fun `the toss is one row, and a fact nobody has given is no row`() {
        val tossed = match().copy(tossWinner = "Melbourne Renegades", tossDecision = "field")
        assertEquals(
            InfoRow(R.string.match_info_toss, "Renegades", R.string.info_chose_to_bowl),
            infoDetailRows(tossed).first { it.label == R.string.match_info_toss },
        )
        assertTrue(infoDetailRows(match()).none { it.label == R.string.match_info_toss })
        val told = "Sides batting first here usually make about 159. Sri Lanka won the toss and chose to bowl first."
        assertEquals(
            InfoRow(R.string.match_info_toss, "Sri Lanka chose to bowl"),
            infoDetailRows(match(), told).first { it.label == R.string.match_info_toss },
        )
        assertTrue(infoDetailRows(match().copy(venue = "")).none { it.label == R.string.info_where })
    }

    @Test
    fun `the listed umpires share a row`() {
        assertEquals(
            R.string.match_info_umpires to "A Smith, B Jones",
            listedUmpiresRow(match().copy(umpire1 = "A Smith", umpire2 = "B Jones")),
        )
        assertNull(listedUmpiresRow(match()))
    }

    @Test
    fun `a shortened chase gives what the overs and the target were and are`() {
        val inPlay = LiveSituation(battingTeamIsTeam1 = false)
        fun chase(runs: Int, balls: Int, made: String) = match(
            teams = listOf(side("A", made, "20"), side("B", "50/2", "4.4")),
            status = "Live",
            line = "B need $runs runs in $balls balls",
        )
        assertEquals(ShortenedMatch(Changed(20, 16), Changed(154, 131)), shortenedMatchOf(chase(81, 68, "153/8"), inPlay))
        assertEquals(ShortenedMatch(Changed(20, 16), null), shortenedMatchOf(chase(81, 68, "130/8"), inPlay))
        assertNull(shortenedMatchOf(chase(104, 92, "153/8"), inPlay))
    }

    @Test
    fun `both sides are found in the table by id or by name, or there is no table`() {
        val table = listOf(entry(5, "8", "Renegades", 2, 1), entry(7, "", "Sydney Thunder", 3, 1))
        val (first, second) = tableSidesOf(table, match().teams)!!
        assertEquals(7 to 5, first.entry.position to second.entry.position)
        assertNull(tableSidesOf(table.take(1), match().teams))
        assertNull("nobody has played", tableSidesOf(table.map { it.copy(matches = 0) }, match().teams))
    }

    @Test
    fun `a tour is not asked for a table`() {
        assertTrue(mayHaveTable(match()))
        assertFalse(mayHaveTable(match().copy(matchDesc = "2nd T20I")))
        assertFalse(mayHaveTable(match().copy(matchDesc = "Only Test")))
        assertFalse(mayHaveTable(match().copy(seriesId = "")))
    }

    @Test
    fun `the last time out is each side's latest result, from its own point of view`() {
        fun played(id: String, a: String, b: String, line: String, at: Long) =
            match(id, listOf(side(a), side(b)), "Complete", line).copy(startDateMs = at)
        val results = lastResultsOf(
            match(),
            listOf(
                played("2", "Sydney Thunder", "Hobart Hurricanes", "Sydney Thunder won by 3 runs", 10),
                played("3", "Adelaide Strikers", "Sydney Thunder", "Adelaide Strikers won by 4 wkts", 20),
                played("4", "Melbourne Renegades", "Sydney Sixers", "Melbourne Renegades won by 25 runs", 15),
            ),
        )
        assertEquals(listOf("3" to FormResult.LOST, "4" to FormResult.WON), results.map { it.match.id to it.result })
        assertEquals(listOf(1, 0), results.map { it.side })
        val met = played("5", "Sydney Thunder", "Melbourne Renegades", "Sydney Thunder won by 3 runs", 30)
        assertEquals("told once when they last met each other", 1, lastResultsOf(match(), listOf(met)).size)
    }

    @Test
    fun `the chances add up to a hundred, and are absent when the server sent none`() {
        assertEquals(PreviewChance(43, 57, 0), previewChanceOf(match().copy(winProbability = 43.4)))
        assertEquals(PreviewChance(40, 35, 25), previewChanceOf(match().copy(winProbability = 40.0, winProbabilityDraw = 25.0)))
        assertNull(previewChanceOf(match()))
    }

    @Test
    fun `the usual reminder is fifteen minutes before, or the start when that has gone`() {
        val minute = 60_000L
        assertEquals(15, usualOffset(startMs = 60 * minute, nowMs = 0))
        assertEquals(0, usualOffset(startMs = 10 * minute, nowMs = 0))
        assertEquals("a start nobody has given yet", 15, usualOffset(startMs = null, nowMs = 0))
        assertFalse(canRemind(match().copy(startDateMs = 5), nowMs = 10))
        assertTrue(canRemind(match(), nowMs = 10))
    }
}
