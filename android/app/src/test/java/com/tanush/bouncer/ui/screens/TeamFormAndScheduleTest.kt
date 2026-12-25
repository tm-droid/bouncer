package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.utils.Reminder
import com.tanush.bouncer.utils.upcomingOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TeamFormAndScheduleTest {

    private fun match(
        id: String,
        status: String,
        currentStatus: String,
        startDateMs: Long? = null,
        teams: List<String> = listOf("India", "West Indies"),
    ) = CricketMatch(
        id = id,
        seriesId = "0",
        matchTitle = "${teams[0]} vs ${teams[1]}",
        matchType = "ODI",
        status = status,
        teams = teams.map { CricketMatch.Team(name = it, score = "", status = "", isBatting = false, logoUrl = null) },
        venue = "",
        date = "",
        matchTime = "",
        score = null,
        currentStatus = currentStatus,
        info = "",
        startDateMs = startDateMs,
    )

    @Test
    fun `form reads the winner from the status line`() {
        val won = match("1", "Complete", "India won by 5 wkts")
        val lost = match("2", "Complete", "West Indies won by 20 runs")
        assertEquals(FormResult.WON, formResult(won, "India"))
        assertEquals(FormResult.LOST, formResult(lost, "India"))
        assertEquals(FormResult.WON, formResult(lost, "west indies"))
    }

    @Test
    fun `draws, ties and washouts have their own letter`() {
        assertEquals(FormResult.DRAWN, formResult(match("1", "Complete", "Match drawn"), "India"))
        assertEquals(FormResult.TIED, formResult(match("2", "Complete", "Match tied"), "India"))
        assertEquals(FormResult.NO_RESULT, formResult(match("3", "Complete", "No result"), "India"))
    }

    @Test
    fun `a tie settled by a tie-break is a win and a loss`() {
        val teams = listOf("Durban's Super Giants", "Joburg Super Kings")
        // Cricbuzz's own line (SA20, 2026), and the one resultText writes for a Cricsheet match.
        listOf("Match tied (Joburg Super Kings won the Super Over)", "Match tied (Joburg Super Kings won the bowl-out)").forEach {
            val match = match("1", "Complete", it, teams = teams)
            assertEquals(FormResult.WON, formResult(match, "Joburg Super Kings"))
            assertEquals(FormResult.LOST, formResult(match, "Durban's Super Giants"))
        }
        val southAfrica = match("2", "Complete", "Match tied (South Africa won the Super Over)", teams = listOf("India", "South Africa"))
        assertEquals(FormResult.WON, formResult(southAfrica, "South Africa"))
        assertEquals(FormResult.LOST, formResult(southAfrica, "India"))
        assertNull(formResult(match("3", "Complete", "Match tied (JSK won the Super Over)", teams = teams), "Joburg Super Kings"))
    }

    @Test
    fun `a winner that is neither side as spelled here is no letter, not a loss`() {
        assertNull(formResult(match("1", "Complete", "IND won by 5 wkts"), "India"))
    }

    @Test
    fun `an unfinished match has no result`() {
        assertNull(formResult(match("1", "Live", "India need 20 runs in 12 balls"), "India"))
    }

    @Test
    fun `results are newest first and only the team's finished matches`() {
        val older = match("1", "Complete", "India won by 5 wkts", startDateMs = 1_000)
        val newer = match("2", "Complete", "India won by 1 run", startDateMs = 2_000)
        val live = match("3", "Live", "India need 20", startDateMs = 3_000)
        val other = match("4", "Complete", "England won", startDateMs = 4_000, teams = listOf("England", "Australia"))
        assertEquals(listOf("2", "1"), resultsFor(listOf(older, live, newer, other), "India").map { it.id })
    }

    @Test
    fun `matches group by local day, ascending, and undated ones are left out`() {
        val day = 86_400_000L
        val a = match("a", "Complete", "x", startDateMs = 10 * day + 3_600_000)
        val b = match("b", "Upcoming", "", startDateMs = 11 * day + 7_200_000)
        val c = match("c", "Upcoming", "", startDateMs = 10 * day + 60_000)
        val undated = match("d", "Upcoming", "", startDateMs = null)
        val grouped = groupByDay(listOf(b, a, undated, c), ZoneOffset.UTC)
        assertEquals(listOf(LocalDate.ofEpochDay(10), LocalDate.ofEpochDay(11)), grouped.map { it.first })
        assertEquals(listOf("c", "a"), grouped[0].second.map { it.id })
    }

    @Test
    fun `by date opens on today - past days and their matches are skipped`() {
        val day = 86_400_000L
        val past1 = match("a", "Complete", "x", startDateMs = 10 * day)
        val past2 = match("b", "Complete", "x", startDateMs = 10 * day + 1)
        val todays = match("c", "Upcoming", "", startDateMs = 11 * day)
        val all = listOf(past1, past2, todays)
        assertEquals(3, todayOffset(all, ZoneOffset.UTC, LocalDate.ofEpochDay(11)))
        assertEquals("all past: land on the last day", 3, todayOffset(all, ZoneOffset.UTC, LocalDate.ofEpochDay(20)))
        assertEquals(0, todayOffset(all, ZoneOffset.UTC, LocalDate.ofEpochDay(1)))
    }

    @Test
    fun `day labels`() {
        val today = LocalDate.of(2026, 9, 30)
        assertEquals("Today", dayLabel(today, today))
        assertEquals("Tomorrow", dayLabel(today.plusDays(1), today))
        assertEquals("Yesterday", dayLabel(today.minusDays(1), today))
        assertEquals("Friday", dayLabel(today.plusDays(2), today, java.util.Locale.UK))
        assertEquals("Tuesday", dayLabel(today.plusDays(6), today, java.util.Locale.UK))
        assertEquals("a week on would name today's own weekday", "Wed 7 Oct", dayLabel(today.plusDays(7), today, java.util.Locale.UK))
    }

    @Test
    fun `a day in another year says which, unless it is tomorrow`() {
        val newYearsEve = LocalDate.of(2026, 12, 31)
        assertEquals("Thu 15 Feb 2024", dayLabel(LocalDate.of(2024, 2, 15), newYearsEve, java.util.Locale.UK))
        assertEquals("Fri 15 Jan 2027", dayLabel(LocalDate.of(2027, 1, 15), newYearsEve, java.util.Locale.UK))
        assertEquals("Tomorrow", dayLabel(LocalDate.of(2027, 1, 1), newYearsEve))
    }

    @Test
    fun `reminders already past are dropped and the rest sorted soonest first`() {
        val r = listOf(Reminder(1, "a", "", 300), Reminder(2, "b", "", 100), Reminder(3, "c", "", 200))
        assertEquals(listOf(3, 1), upcomingOf(r, nowMs = 150).map { it.id })
    }

    @Test
    fun `a team's matches are split by where they stand, each in reading order`() {
        val day = 86_400_000L
        val all = listOf(
            match("next2", "Upcoming", "", startDateMs = 9 * day),
            match("old", "Complete", "India won by 5 wkts", startDateMs = 1 * day),
            match("on", "In Progress", "India opt to bat", startDateMs = 5 * day),
            match("next1", "Upcoming", "", startDateMs = 7 * day),
            match("new", "Complete", "India won by 5 wkts", startDateMs = 3 * day),
            match("other", "Upcoming", "", startDateMs = 6 * day, teams = listOf("Kent", "Essex")),
        )
        val matches = teamMatchesOf(all + all.first(), "india")
        assertEquals(listOf("on"), matches.live.map { it.id })
        assertEquals(listOf("next1", "next2"), matches.upcoming.map { it.id })
        assertEquals(listOf("new", "old"), matches.results.map { it.id })
        assertEquals("on", matches.current?.id)
        assertEquals("next1", matches.copy(live = emptyList()).current?.id)
        assertEquals(true, teamMatchesOf(all, "Fiji").isEmpty)
    }

    @Test
    fun `a match is told from the team's own side`() {
        val match = match("1", "Upcoming", "")
        assertEquals(1, sideIndexOf(match, "west indies"))
        assertEquals(0, sideIndexOf(match, "India"))
        assertEquals("not in it: the first side", 0, sideIndexOf(match, "Kent"))
    }

    @Test
    fun `the table row is the team's own, once it has played`() {
        fun row(position: Int, team: String, played: Int) = PointsTableEntry(
            position = position, teamName = team, teamAcronym = "", matches = played, won = 1, lost = 0,
            netRunRate = 0.0, points = 2,
        )
        val table = listOf(row(1, "Australia", 2), row(2, "India", 2), row(3, "Kenya", 0))
        assertEquals(2, standingOf(table, "India")?.position)
        assertNull(standingOf(table, "Kenya"))
        assertNull(standingOf(table, "Pakistan"))
        assertNull(standingOf(emptyList(), "India"))
    }
}
