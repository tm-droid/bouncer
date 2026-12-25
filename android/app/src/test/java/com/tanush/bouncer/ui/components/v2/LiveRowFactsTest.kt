package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** What a live match says as one line of a list, and how far along its bar is. */
class LiveRowFactsTest {

    private fun side(name: String, score: String = "", overs: String = "") =
        CricketMatch.Team(name = name, score = score, status = "", isBatting = false, logoUrl = null, overs = overs)

    private fun match(status: String, type: String, vararg teams: CricketMatch.Team) = CricketMatch(
        id = "1", seriesId = "", matchTitle = "", matchType = type, status = "Live", teams = teams.toList(),
        venue = "", date = "", matchTime = "", score = null, currentStatus = status, info = "",
    )

    private fun facts(status: String, type: String, vararg teams: CricketMatch.Team): LiveRowFacts =
        liveRowFactsOf(match(status, type, *teams))!!

    @Test
    fun `a chase is about the side chasing, with its runs along the target`() {
        val row = facts("Mumbai need 33 runs in 90 balls", "ODI", side("Hyderabad", "281/7", "50"), side("Mumbai", "249/4", "35"))
        assertEquals(1, row.side)
        assertEquals(BoardLine.NeedFrom(33, 90), row.line)
        assertEquals("249/4", row.score)
        assertEquals("a chase says its overs too", "35", row.overs)
        assertEquals(249 / 282f, row.progress!!, 0.001f)
        assertNull("a target of one more than the first innings goes without saying", row.target)
        assertNull(row.note)
    }

    @Test
    fun `a target rain has changed is stated`() {
        val row = facts("Renegades need 73 runs in 68 balls", "T20", side("Hurricanes", "153/8", "20"), side("Renegades", "58/2", "4.4"))
        assertEquals(131, row.target)
        assertEquals(58 / 131f, row.progress!!, 0.001f)
    }

    @Test
    fun `a first innings says its overs and fills by them`() {
        val row = facts("Hyderabad opt to bowl", "T20", side("Mumbai", "90/2", "10"), side("Hyderabad"))
        assertEquals(0, row.side)
        assertNull(row.line)
        assertNotNull(row.overs)
        assertEquals(0.5f, row.progress!!, 0.001f)
        assertNull("the toss is old news once there are overs", row.note)
    }

    @Test
    fun `no bar where the whole is not known`() {
        assertNull(facts("Day 1: 2nd Session", "Test", side("India", "250/3", "70"), side("Australia")).progress)
        assertNull(facts("A opt to bat", "", side("A", "40/1", "6"), side("B")).progress)
    }

    @Test
    fun `before a ball is bowled the row says what Cricbuzz says`() {
        val row = facts("Australia opt to bowl", "ODI", side("India"), side("Australia"))
        assertEquals("", row.score)
        assertNull(row.overs)
        assertNull(row.progress)
        assertEquals(LiveNote("Australia opt to bowl"), row.note)
    }

    @Test
    fun `a stoppage is said beside the overs it stopped at`() {
        val row = facts("Rain stops play", "T20", side("A", "90/2", "10"), side("B"))
        assertNotNull(row.overs)
        assertEquals(LiveNote("Rain stops play", stopped = true), row.note)
    }

    @Test
    fun `a Test takes the lead from the status when the list does not say who is in`() {
        val row = facts("Day 2: Stumps - India lead by 207 runs", "Test", side("Australia", "150"), side("India", "300 & 57/1"))
        assertEquals(1, row.side)
        assertEquals(BoardLine.Lead(207), row.line)
        assertEquals("only the innings being played", "57/1", row.score)
        assertEquals(LiveNote("Day 2, stumps"), row.note)
    }

    @Test
    fun `a Test with no word on who leads shows a score and the day, and claims nothing`() {
        val row = facts("Day 3: 1st Session", "Test", side("Australia", "150"), side("India", "300 & 57/1"))
        assertEquals(1, row.side)
        assertNull(row.line)
        assertNull(row.overs)
        assertEquals(LiveNote("Day 3, 1st session"), row.note)
    }

    @Test
    fun `a match with one side has no row of this kind`() {
        assertNull(liveRowFactsOf(match("In progress", "T20", side("A", "10/0", "1"))))
    }
}
