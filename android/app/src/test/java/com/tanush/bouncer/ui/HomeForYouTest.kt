package com.tanush.bouncer.ui

import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/** What "For you" holds: one hero, the followed sides' own card, then the rest, with nothing said twice. */
class HomeForYouTest {
    private val now = 1_800_000_000_000L

    private fun match(id: String, a: String, b: String, state: String, inHours: Long? = null) = CricketMatch(
        id = id, seriesId = "s", matchTitle = "$a v $b", matchType = "T20", status = state,
        teams = listOf(a, b).map { CricketMatch.Team(name = it, score = "", status = "", isBatting = false, logoUrl = null) },
        venue = "", date = "", matchTime = "", score = null, currentStatus = state, info = "",
        startDateMs = inHours?.let { now + TimeUnit.HOURS.toMillis(it) },
    )

    private fun live(id: String, a: String = "A$id", b: String = "B$id") = match(id, a, b, "Live", 0)
    private fun next(id: String, inHours: Long, a: String = "A$id", b: String = "B$id") = match(id, a, b, "Upcoming", inHours)
    private fun over(id: String, hoursAgo: Long, a: String = "A$id", b: String = "B$id") = match(id, a, b, "$a won by 5 wkts", -hoursAgo)

    private fun ids(matches: List<CricketMatch>) = matches.map { it.id }
    private fun yours(page: ForYou) = page.yours.map { it.match.id }

    @Test
    fun `each followed side gives its latest result and its next match`() {
        val page = forYouOf(
            listOf(
                live("hero", "India", "Oman"),
                over("old", 90, "India", "Kenya"), over("new", 20, "Nepal", "India"),
                next("later", 200, "India", "Fiji"), next("soon", 50, "India", "Peru"),
            ),
            listOf("india"), now,
        )
        assertEquals("hero", page.hero?.id)
        assertEquals(listOf("new", "soon"), yours(page))
        assertEquals("told from India's side", listOf(1, 0), page.yours.map { it.about })
    }

    @Test
    fun `results come before fixtures, newest first and then soonest first`() {
        val page = forYouOf(
            listOf(
                over("r1", 40, "India"), over("r2", 10, "England"),
                next("hero", 5, "India"), next("f1", 60, "England"), next("f2", 30, "India"),
            ),
            listOf("india", "england"), now,
        )
        assertEquals("hero", page.hero?.id)
        assertEquals(listOf("r2", "r1", "f2", "f1"), yours(page))
    }

    @Test
    fun `two followed sides in one match are one line`() {
        val page = forYouOf(listOf(live("x"), over("r", 5, "India", "England")), listOf("india", "england"), now)
        assertEquals(listOf("r"), yours(page))
    }

    @Test
    fun `no match is shown twice, whichever lists it came in`() {
        val matches = listOf(live("1", "India"), live("1", "India"), live("2"), next("3", 5, "India"), over("4", 5, "India"), next("5", 6))
        val page = forYouOf(matches, listOf("india"), now)
        val shown = listOfNotNull(page.hero?.id) + yours(page) + ids(page.rest)
        assertEquals(shown.distinct(), shown)
        assertEquals(setOf("1", "2", "3", "4", "5"), shown.toSet())
    }

    @Test
    fun `a reader who follows nobody still gets a hero and the rest`() {
        val page = forYouOf(listOf(live("1"), live("2"), next("3", 5)), emptyList(), now)
        assertEquals("1", page.hero?.id)
        assertTrue(page.yours.isEmpty())
        assertEquals(listOf("2", "3"), ids(page.rest))
    }

    @Test
    fun `plenty of live cricket keeps fixtures off the page`() {
        val page = forYouOf((1..6).map { live("$it") } + next("f", 3), emptyList(), now)
        assertEquals(listOf("2", "3", "4", "5", "6"), ids(page.rest))
    }

    @Test
    fun `with nothing on or near, the next fixtures there are fill the page`() {
        val page = forYouOf(listOf(next("a", 100), next("b", 90), over("c", 5)), emptyList(), now)
        assertEquals("b", page.hero?.id)
        assertEquals(listOf("a"), ids(page.rest))
    }

    @Test
    fun `only results leaves no hero, and the newest of them`() {
        val page = forYouOf(listOf(over("old", 50), over("new", 5)), emptyList(), now)
        assertNull(page.hero)
        assertEquals(listOf("new", "old"), ids(page.rest))
    }
}
