package com.tanush.bouncer.services

import com.tanush.bouncer.data.local.entities.PlayerCacheEntity
import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.models.RecentInnings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.tanush.bouncer.data.local.dao.PlayerCacheDao
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Test

class PlayerCacheTiersTest {

    private val now = 100 * PlayerCacheWorker.FRESH_MS
    private val stale = now - 2 * PlayerCacheWorker.FRESH_MS

    private val scraped = PlayerProfile(
        id = "1413", name = "Virat Kohli", country = "India", role = "Batsman",
        dateOfBirth = "November 05, 1988", battingStyle = "Right Handed Bat", bio = "A batter.",
        teams = listOf("India", "RCB"),
        stats = mapOf("Test" to FormatStats(matches = 123, runs = 9230, average = 46.85)),
        recentForm = listOf(RecentInnings(runs = 82, opponent = "AUS")),
    )
    private val noFigures = scraped.copy(stats = emptyMap())

    private fun fullRow(at: Long = now) = PlayerCacheWorker.entityFor("cb_1413", scraped, "India").copy(lastUpdated = at)
    private fun statsRow(at: Long = now) = fullRow(at).copy(profileJson = null)

    /** What the screen was shown, in order, and what came back to be stored. */
    private class Outcome(val shown: List<PlayerProfile>, val toStore: PlayerProfile?, val scrapes: Int, val remoteReads: Int)

    private suspend fun load(
        local: PlayerCacheEntity? = null,
        remote: PlayerCacheEntity? = null,
        scrape: PlayerProfile? = null,
        fillDetails: Boolean = true,
    ): Outcome {
        val shown = mutableListOf<PlayerProfile>()
        var scrapes = 0
        var remoteReads = 0
        val tiers = ProfileTiers({ local }, { remoteReads++; remote }, { scrapes++; scrape })
        val toStore = loadTiered(tiers, now, fillDetails) { shown += it }
        return Outcome(shown, toStore, scrapes, remoteReads)
    }

    @Test
    fun `a stored profile comes back whole`() {
        val cached = cachedProfileOf(fullRow())!!
        assertTrue(cached.complete)
        assertEquals(scraped, cached.profile)
    }

    @Test
    fun `a stats-only row gives the plain Cricbuzz id, and a name key stays as it is`() {
        val cached = cachedProfileOf(statsRow())!!
        assertFalse(cached.complete)
        assertEquals("1413", cached.profile.id)
        assertEquals(scraped.stats, cached.profile.stats)
        assertEquals("virat_kohli", cachedProfileOf(statsRow().copy(playerId = "virat_kohli"))!!.profile.id)
        assertEquals("cb_fry", cachedProfileOf(statsRow().copy(playerId = "cb_fry"))!!.profile.id)
    }

    @Test
    fun `an unreadable profileJson falls back to the stats, and no figures is no profile`() {
        val broken = cachedProfileOf(fullRow().copy(profileJson = "{\"id\":"))!!
        assertFalse(broken.complete)
        assertEquals(scraped.stats, broken.profile.stats)
        assertNull(cachedProfileOf(statsRow().copy(statsJson = "{}")))
    }

    @Test
    fun `a fresh whole row is the only thing read`() = runTest {
        val outcome = load(local = fullRow(), scrape = scraped)
        assertEquals(listOf(scraped), outcome.shown)
        assertEquals(0, outcome.scrapes + outcome.remoteReads)
        assertNull(outcome.toStore)
    }

    @Test
    fun `a stats-only row is shown at once and filled in by one scrape`() = runTest {
        for (outcome in listOf(load(local = statsRow(), scrape = scraped), load(remote = statsRow(), scrape = scraped))) {
            assertEquals(listOf(emptyList(), scraped.recentForm), outcome.shown.map { it.recentForm })
            assertEquals(1, outcome.scrapes)
            assertEquals(scraped, outcome.toStore)
        }
    }

    @Test
    fun `a failed or empty fill-in keeps the shown profile`() = runTest {
        for (scrape in listOf(null, noFigures)) {
            val outcome = load(local = statsRow(), scrape = scrape)
            assertEquals(1, outcome.shown.size)
            assertNull(outcome.toStore)
        }
    }

    @Test
    fun `the comparison does not scrape for details it does not draw`() = runTest {
        assertEquals(0, load(local = statsRow(), scrape = scraped, fillDetails = false).scrapes)
    }

    @Test
    fun `a stale row is shown only when the shared table and the scrape both fail`() = runTest {
        for (fill in listOf(true, false)) {
            val offline = load(local = fullRow(stale), fillDetails = fill)
            assertEquals(listOf(scraped), offline.shown)
            assertNull(offline.toStore)
        }
        val renewed = scraped.copy(bio = "New.")
        assertEquals(listOf(renewed), load(local = fullRow(stale), scrape = renewed).shown)
    }

    @Test
    fun `a screen that asks for the saved row gets it first, and hears of nothing newer when all else fails`() = runTest {
        val renewed = scraped.copy(bio = "New.")
        for ((scrape, newer) in listOf(renewed to listOf(renewed), null to emptyList())) {
            val saved = mutableListOf<PlayerProfile>()
            val loaded = mutableListOf<PlayerProfile>()
            val tiers = ProfileTiers({ fullRow(stale) }, { null }, { scrape.also { assertEquals(listOf(scraped), saved) } })
            loadTiered(tiers, now, fillDetails = true, onSaved = { saved += it }) { loaded += it }
            assertEquals(listOf(scraped), saved)
            assertEquals(newer, loaded)
        }
    }

    @Test
    fun `nothing anywhere shows nothing, and a player with no figures is still shown`() = runTest {
        assertTrue(load().shown.isEmpty())
        assertEquals(listOf(noFigures), load(scrape = noFigures).shown)
    }

    @Test
    fun `a young stats-only row is filled in without a second shared write`() {
        assertEquals(ProfileWrite.SKIP, profileWriteFor(fullRow(), now))
        assertEquals(ProfileWrite.ROOM_ONLY, profileWriteFor(statsRow(), now))
        assertEquals(ProfileWrite.ROOM_AND_SHARED, profileWriteFor(fullRow(stale), now))
        assertEquals(ProfileWrite.ROOM_AND_SHARED, profileWriteFor(null, now))
    }

    @Test
    fun `a shared row brings new figures without losing the saved bio and form`() = runTest {
        val newer = scraped.copy(stats = mapOf("Test" to FormatStats(matches = 124, runs = 9300, average = 46.9)))
        val shared = PlayerCacheWorker.entityFor("cb_1413", newer, "India").copy(profileJson = null)
        val outcome = load(local = fullRow(stale), remote = shared)
        assertEquals(scraped.recentForm, outcome.shown.single().recentForm)
        assertEquals(124, outcome.shown.single().stats.getValue("Test").matches)
        assertEquals("still asked for, since the saved half is old", 1, outcome.scrapes)
    }

    @Test
    fun `a shared row is not saved over a whole profile`() = runTest {
        val dao = mockk<PlayerCacheDao>(relaxed = true)
        coEvery { dao.getById(any()) } returns fullRow(stale)
        keepShared(dao, statsRow())
        coVerify(exactly = 0) { dao.upsert(any()) }
        coEvery { dao.getById(any()) } returns statsRow(stale)
        keepShared(dao, statsRow())
        coVerify(exactly = 1) { dao.upsert(any()) }
    }
}
