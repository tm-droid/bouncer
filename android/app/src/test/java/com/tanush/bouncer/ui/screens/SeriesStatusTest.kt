package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Series
import com.tanush.bouncer.ui.components.v2.BoardLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The one line under a series' name, and the card it is in. */
class SeriesStatusTest {

    private val now = 1_766_000_000_000L
    private val hour = 60 * 60 * 1000L

    private fun side(name: String, score: String = "", overs: String = "0.0") =
        CricketMatch.Team(name = name, score = score, status = "", isBatting = false, logoUrl = null, overs = overs)

    private fun match(
        id: String,
        state: String,
        says: String,
        teams: List<CricketMatch.Team> = listOf(side("Sydney Sixers"), side("Brisbane Heat")),
        startMs: Long? = null,
        desc: String = "",
    ) = CricketMatch(
        id = id, seriesId = "s", matchTitle = "", matchType = "T20", status = state, teams = teams,
        venue = "", date = "", matchTime = "", score = null, currentStatus = says, info = if (state == "Live") "In Progress" else "",
        startDateMs = startMs, matchDesc = desc,
    )

    private val chase = match(
        "1", "Live", "Melbourne Renegades need 73 runs in 68 balls",
        listOf(side("Sydney Thunder", "128/7", "20"), side("Melbourne Renegades", "56/2", "8.4")),
    )

    @Test
    fun `one live match says what the side batting needs, by its short name`() {
        val status = seriesStatusOf(listOf(chase), now) as SeriesStatus.LiveLine
        assertEquals("Renegades", status.team)
        assertEquals(BoardLine.NeedFrom(73, 68), status.line)
        assertEquals("8.4", status.overs)
    }

    @Test
    fun `several live matches are counted`() {
        assertEquals(SeriesStatus.Live(2), seriesStatusOf(listOf(chase, chase.copy(id = "2")), now))
    }

    @Test
    fun `with nothing on, the next match is the soonest still to start`() {
        val later = match("1", "Upcoming", "", startMs = now + 50 * hour)
        val sooner = match("2", "Upcoming", "", startMs = now + 2 * hour)
        val washedOut = match("3", "Upcoming", "", startMs = now - 72 * hour)
        assertEquals(SeriesStatus.Next(sooner), seriesStatusOf(listOf(later, washedOut, sooner), now))
    }

    @Test
    fun `a series with only results has no status`() {
        assertNull(seriesStatusOf(listOf(match("1", "Complete", "Sydney Sixers won by 4 wkts", startMs = now - hour)), now))
    }

    @Test
    fun `a match's name is used only when it tells something`() {
        assertEquals("2nd T20I", tellingMatchName(match("1", "Upcoming", "", desc = "2nd T20I")))
        assertEquals("1st Semi-Final", tellingMatchName(match("1", "Upcoming", "", desc = "1st Semi-Final")))
        assertEquals("Quarterfinal 2", tellingMatchName(match("1", "Upcoming", "", desc = "Quarterfinal 2")))
        assertNull(tellingMatchName(match("1", "Upcoming", "", desc = "14th Match")))
    }

    @Test
    fun `a country's first team leads, then its reserves, then domestic cricket, and what is over comes last`() {
        val today = LocalDate.of(2026, 12, 25)
        fun ms(day: LocalDate) = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli().toString()
        fun current(name: String, end: LocalDate = today.plusDays(9)) =
            withKindFromName(Series(id = name, name = name, startDate = ms(today.minusDays(9)), endDate = ms(end)))
        val order = listOf(
            current("CSA Four-Day Series Division One"),
            current("The Ford Trophy"),
            current("Australia tour of India 2026", end = today.minusDays(3)),
            current("England Lions tour of South Africa"),
            current("Sri Lanka tour of India 2026"),
            current("ICC Cricket World Cup Qualifier Play-off"),
        )
        assertEquals(
            listOf(
                "Sri Lanka tour of India 2026", "ICC Cricket World Cup Qualifier Play-off", "England Lions tour of South Africa",
                "CSA Four-Day Series Division One", "The Ford Trophy", "Australia tour of India 2026",
            ),
            seriesSections(order, emptySet(), today, ZoneOffset.UTC).now.map { it.name },
        )
    }

    @Test
    fun `live series lead, then those under way by kind, then those to come by date`() {
        val today = LocalDate.of(2026, 12, 24)
        fun series(id: String, start: LocalDate?, category: Series.SeriesCategory) = Series(
            id = id, name = id, season = "", endDate = "", format = "", category = category,
            startDate = start?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli()?.toString() ?: "TBC",
        )
        val sections = seriesSections(
            listOf(
                series("domestic", today.minusDays(9), Series.SeriesCategory.DOMESTIC),
                series("league", today.minusDays(9), Series.SeriesCategory.LEAGUE),
                series("later", today.plusDays(20), Series.SeriesCategory.INTERNATIONAL),
                series("soon", today.plusDays(2), Series.SeriesCategory.DOMESTIC),
                series("undated", null, Series.SeriesCategory.INTERNATIONAL),
            ),
            liveIds = setOf("league"),
            today = today,
            zone = ZoneOffset.UTC,
        )
        assertEquals(listOf("league"), sections.live.map { it.id })
        assertEquals(listOf("undated", "domestic"), sections.now.map { it.id })
        assertEquals(listOf("soon", "later"), sections.next.map { it.id })
    }
}
