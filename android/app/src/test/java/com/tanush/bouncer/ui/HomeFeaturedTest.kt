package com.tanush.bouncer.ui

import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class HomeFeaturedTest {
    private val now = 1_000_000_000L

    private fun hours(h: Long) = TimeUnit.HOURS.toMillis(h)

    private fun match(id: String, a: String, b: String, live: Boolean = false, startsInH: Long? = null) = CricketMatch(
        id = id, seriesId = "s", matchTitle = "$a v $b", matchType = "T20",
        status = if (live) "Live" else "Upcoming",
        teams = listOf(a, b).map { CricketMatch.Team(name = it, score = "", status = "", isBatting = false, logoUrl = null) },
        venue = "", date = "", matchTime = "", score = null,
        currentStatus = if (live) "Live" else "Match starts soon", info = "",
        startDateMs = startsInH?.let { now + hours(it) },
    )

    private fun hero(matches: List<CricketMatch>, favs: List<String>) = heroMatchFor(matches, favs, now)?.id

    @Test
    fun `no followed teams leads with the live match`() {
        assertEquals("2", hero(listOf(match("1", "A", "B", startsInH = 1), match("2", "C", "D", live = true)), emptyList()))
    }

    @Test
    fun `the biggest live match leads for a reader who follows nobody`() {
        val ms = listOf(
            match("1", "A", "B", live = true).copy(competitionType = "Domestic"),
            match("2", "India", "England", live = true).copy(competitionType = "International"),
        )
        assertEquals("2", hero(ms, emptyList()))
    }

    @Test
    fun `one followed team beats an earlier live match`() {
        val ms = listOf(match("1", "A", "B", live = true), match("2", "India", "D", live = true))
        assertEquals("2", hero(ms, listOf("india")))
    }

    @Test
    fun `favourites order decides among three followed live matches`() {
        val ms = listOf(
            match("1", "Aus", "X", live = true),
            match("2", "Eng", "Y", live = true),
            match("3", "India", "Z", live = true),
        )
        assertEquals("3", hero(ms, listOf("india", "eng", "aus")))
        assertEquals("1", hero(ms, listOf("aus", "india", "eng")))
    }

    @Test
    fun `both sides followed uses the higher ranked team`() {
        val ms = listOf(match("1", "Eng", "Aus", live = true), match("2", "India", "Z", live = true))
        assertEquals("1", hero(ms, listOf("aus", "india", "eng")))
    }

    @Test
    fun `followed upcoming within 24h is picked when nothing followed is live`() {
        val ms = listOf(match("1", "A", "B", live = true), match("2", "India", "D", startsInH = 5), match("3", "India", "E", startsInH = 9))
        assertEquals("2", hero(ms, listOf("india")))
    }

    @Test
    fun `a followed match held up past its start still leads, one from yesterday does not`() {
        val other = match("1", "A", "B", live = true)
        assertEquals("2", hero(listOf(other, match("2", "India", "D", startsInH = -1)), listOf("india")))
        assertEquals("1", hero(listOf(other, match("2", "India", "D", startsInH = -20)), listOf("india")))
    }

    @Test
    fun `followed upcoming at 30h is not picked while any match is live`() {
        val ms = listOf(match("1", "India", "D", startsInH = 30), match("2", "A", "B", live = true))
        assertEquals("2", hero(ms, listOf("india")))
    }

    @Test
    fun `with nothing live the followed team's next match leads, days away or not`() {
        val ms = listOf(match("1", "A", "B", startsInH = 2), match("2", "India", "D", startsInH = 72))
        assertEquals("2", hero(ms, listOf("india")))
    }

    @Test
    fun `with nothing live or followed the next match of note leads`() {
        val club = match("1", "A", "B", startsInH = 2).copy(competitionType = "Domestic")
        val international = match("2", "India", "England", startsInH = 20)
        assertEquals("2", hero(listOf(club, international), emptyList()))
        assertEquals("too far off to be news", "1", hero(listOf(club, international.copy(startDateMs = now + hours(90))), emptyList()))
    }

    @Test
    fun `nothing to come gives no hero`() {
        assertNull(hero(listOf(match("1", "A", "B")), emptyList()))
    }
}
