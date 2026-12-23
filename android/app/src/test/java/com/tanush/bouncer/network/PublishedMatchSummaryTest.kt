package com.tanush.bouncer.network

import com.tanush.bouncer.network.models.SanwebMatchSummary
import com.tanush.bouncer.network.models.SanwebMatchTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A row of the server's `live-matches` file becomes the same [com.tanush.bouncer.models.CricketMatch]
 * a scrape of the same match would, so Home's filters, the batting side and the format read alike
 * whichever source answered.
 */
class PublishedMatchSummaryTest {

    private val scraper = CricBuzzScraper()

    private val summary = SanwebMatchSummary(
        id = "118920",
        title = "India vs Australia",
        status = "Australia need 120 runs",
        state = "In Progress",
        matchFormat = "TEST",
        seriesId = "9001",
        seriesName = "Australia tour of India, 2026",
        matchDesc = "2nd Test",
        startDate = "1781000000000",
        teams = listOf(
            SanwebMatchTeam(teamId = "2", name = "India", score = "266 & 300/9", overs = "98.2", isBatting = false),
            SanwebMatchTeam(teamId = "4", name = "Australia", score = "447 & 0/0", overs = "1.0", isBatting = true),
        ),
    )

    @Test
    fun `a published summary maps to the match a scrape would build`() {
        val match = checkNotNull(scraper.matchOfPublished(summary))

        assertEquals("118920", match.id)
        assertEquals("9001", match.seriesId)
        assertEquals("India vs Australia", match.matchTitle)
        assertEquals("Test", match.matchType)
        assertEquals("Australia need 120 runs", match.status)
        assertEquals("Australia need 120 runs", match.currentStatus)
        assertEquals("In Progress", match.info)
        assertEquals("International", match.competitionType)
        assertEquals("Men", match.gender)
        assertEquals("Australia tour of India, 2026", match.seriesName)
        assertEquals("2nd Test", match.matchDesc)
        assertEquals(1_781_000_000_000L, match.startDateMs)
        assertTrue(match.isLive)
    }

    @Test
    fun `both sides keep their id, score, overs and which one is batting`() {
        val (india, australia) = checkNotNull(scraper.matchOfPublished(summary)).teams

        assertEquals("2", india.teamId)
        assertEquals("266 & 300/9", india.score)
        assertEquals("98.2", india.overs)
        assertFalse(india.isBatting)
        assertEquals("4", australia.teamId)
        assertTrue(australia.isBatting)

        val score = checkNotNull(scraper.matchOfPublished(summary)?.score)
        assertEquals("2", score.currentInnings)
        assertEquals("1.0", score.overs)
    }

    @Test
    fun `an unnamed format falls back to the title, and a league to its competition`() {
        val match = checkNotNull(
            scraper.matchOfPublished(
                summary.copy(matchFormat = "", seriesName = "IPL 2026", matchDesc = "12th Match, T20"),
            ),
        )
        assertEquals("T20", match.matchType)
        assertEquals("League", match.competitionType)
    }

    @Test
    fun `a summary from before files named both sides is not a match`() {
        assertNull(scraper.matchOfPublished(summary.copy(teams = emptyList())))
        assertNull(scraper.matchOfPublished(summary.copy(teams = summary.teams.take(1))))
    }

    @Test
    fun `no start date reads as today, as a scrape without one does`() {
        assertEquals("Today", scraper.matchOfPublished(summary.copy(startDate = ""))?.date)
        assertNull(scraper.matchOfPublished(summary.copy(startDate = ""))?.startDateMs)
    }
}
