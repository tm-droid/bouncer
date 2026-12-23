package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.MatchListUnavailableException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Home's Live list comes from the file `bouncer-match-sync` publishes every minute. The on-device
 * Cricbuzz scrape, which used to run every six seconds from every phone, is only the fallback when
 * that file is missing or stale, and then at most once a minute.
 */
class LiveListSourceTest {

    // ── Source selection ────────────────────────────────────────────────────

    @Test
    fun `a fresh server list is used and nothing is scraped`() {
        assertEquals(LiveListSource.PUBLISHED, chooseLiveListSource(publishedAgeMs = 30_000, msSinceLastScrape = null))
        assertEquals(LiveListSource.PUBLISHED, chooseLiveListSource(publishedAgeMs = PUBLISHED_LIST_MAX_AGE_MS, msSinceLastScrape = null))
    }

    @Test
    fun `a device clock behind the server's reads as fresh, not as a missing list`() {
        assertEquals(LiveListSource.PUBLISHED, chooseLiveListSource(publishedAgeMs = -90_000, msSinceLastScrape = null))
    }

    @Test
    fun `a stale or missing server list falls back to a scrape`() {
        assertEquals(LiveListSource.SCRAPE, chooseLiveListSource(publishedAgeMs = PUBLISHED_LIST_MAX_AGE_MS + 1, msSinceLastScrape = null))
        assertEquals(LiveListSource.SCRAPE, chooseLiveListSource(publishedAgeMs = null, msSinceLastScrape = null))
        assertEquals(
            LiveListSource.SCRAPE,
            chooseLiveListSource(publishedAgeMs = null, msSinceLastScrape = FALLBACK_SCRAPE_MIN_INTERVAL_MS),
        )
    }

    @Test
    fun `the fallback scrape runs at most once a minute`() {
        val recent = FALLBACK_SCRAPE_MIN_INTERVAL_MS - 1
        assertEquals(LiveListSource.STALE_PUBLISHED, chooseLiveListSource(publishedAgeMs = 600_000, msSinceLastScrape = recent))
        assertEquals(LiveListSource.KEEP_CURRENT, chooseLiveListSource(publishedAgeMs = null, msSinceLastScrape = recent))
    }

    // ── The loader ──────────────────────────────────────────────────────────

    private var now = 1_000_000_000L
    private var published: PublishedLiveList? = null
    private var scrapes = 0
    private var scrapeResult: () -> List<CricketMatch> = { listOf(match("scraped")) }

    private val loader = LiveListLoader(
        readPublished = { published },
        scrape = {
            scrapes++
            scrapeResult()
        },
        nowMs = { now },
    )

    private fun load(holdsList: Boolean = true, known: Map<String, CricketMatch> = emptyMap()) =
        runBlocking { loader.load(known, holdsList) }

    @Test
    fun `fresh server lists are served on every poll without a scrape`() {
        published = PublishedLiveList(listOf(match("server")), fetchedAtMs = now - 40_000)
        repeat(3) {
            assertEquals(listOf("server"), load()?.map { it.id })
            now += 60_000
            published = PublishedLiveList(listOf(match("server")), fetchedAtMs = now - 40_000)
        }
        assertEquals(0, scrapes)
    }

    @Test
    fun `a missing server list is scraped, then not again within a minute`() {
        assertEquals(listOf("scraped"), load()?.map { it.id })
        now += 6_000
        assertNull("nothing new: the scrape ran six seconds ago", load())
        now += FALLBACK_SCRAPE_MIN_INTERVAL_MS
        assertEquals(listOf("scraped"), load()?.map { it.id })
        assertEquals(2, scrapes)
    }

    @Test
    fun `a failed scrape still counts against the minute`() {
        scrapeResult = { throw MatchListUnavailableException("offline", null) }
        assertThrows(MatchListUnavailableException::class.java) { load() }
        now += 10_000
        assertNull(load())
        assertEquals(1, scrapes)
    }

    @Test
    fun `the server list returning ends the fallback at once`() {
        load()
        now += 10_000
        published = PublishedLiveList(listOf(match("server")), fetchedAtMs = now)
        assertEquals(listOf("server"), load()?.map { it.id })
        assertEquals(1, scrapes)
    }

    @Test
    fun `with nothing on screen a stale server list beats an error`() {
        published = PublishedLiveList(listOf(match("old")), fetchedAtMs = now - 900_000)
        scrapeResult = { throw MatchListUnavailableException("offline", null) }
        assertEquals(listOf("old"), load(holdsList = false)?.map { it.id })
        now += 10_000
        assertEquals(listOf("old"), load(holdsList = false)?.map { it.id })
        assertEquals(1, scrapes)
    }

    @Test
    fun `over a list on screen a stale server list is not stored as fresh`() {
        published = PublishedLiveList(listOf(match("old")), fetchedAtMs = now - 900_000)
        scrapeResult = { throw MatchListUnavailableException("offline", null) }
        assertThrows("the failure stands, so the stale banner can show", MatchListUnavailableException::class.java) {
            load(holdsList = true)
        }
        now += 10_000
        assertNull(load(holdsList = true))
    }

    @Test
    fun `a successful scrape wins over a stale server list`() {
        published = PublishedLiveList(listOf(match("old")), fetchedAtMs = now - 900_000)
        assertEquals(listOf("scraped"), load()?.map { it.id })
    }

    // ── Details the server list does not carry ─────────────────────────────

    @Test
    fun `a server row keeps the ground, toss, umpires and crest of the scraped copy`() {
        val scraped = match("m").copy(
            venue = "Eden Gardens, Kolkata",
            tossWinner = "India",
            tossDecision = "bat",
            umpire1 = "A",
            umpire2 = "B",
            teams = listOf(team("2", "https://static.cricbuzz.com/i/2.jpg"), team("9", "https://static.cricbuzz.com/i/9.jpg")),
        )
        val server = match("m").copy(status = "IND 120/2", teams = listOf(team("2", null), team("9", "bundled.png")))

        val merged = withCarriedOverDetails(server, scraped)

        assertEquals("IND 120/2", merged.status)
        assertEquals("Eden Gardens, Kolkata", merged.venue)
        assertEquals("India", merged.tossWinner)
        assertEquals("bat", merged.tossDecision)
        assertEquals("A", merged.umpire1)
        assertEquals("B", merged.umpire2)
        assertEquals(
            listOf("https://static.cricbuzz.com/i/2.jpg", "https://static.cricbuzz.com/i/9.jpg"),
            merged.teams.map { it.logoUrl },
        )
    }

    @Test
    fun `a crest is carried over only for the same team id`() {
        val scraped = match("m").copy(teams = listOf(team("", "a.png"), team("7", "b.png")))
        val server = match("m").copy(teams = listOf(team("", "fresh-a.png"), team("8", "fresh-b.png")))
        assertEquals(listOf("fresh-a.png", "fresh-b.png"), withCarriedOverDetails(server, scraped).teams.map { it.logoUrl })
    }

    @Test
    fun `the loader carries details over by match id`() {
        published = PublishedLiveList(listOf(match("m")), fetchedAtMs = now)
        val known = mapOf("m" to match("m").copy(venue = "Lord's, London"))
        assertEquals("Lord's, London", load(known = known)?.single()?.venue)
    }

    private fun team(id: String, logo: String?) = CricketMatch.Team(
        name = "Team $id",
        score = "",
        status = "",
        isBatting = false,
        logoUrl = logo,
        teamId = id,
    )

    private fun match(id: String) = CricketMatch(
        id = id,
        seriesId = "",
        matchTitle = "match $id",
        matchType = "",
        status = "",
        teams = emptyList(),
        venue = "",
        date = "",
        matchTime = "",
        score = null,
        currentStatus = "",
        info = "",
    )
}
