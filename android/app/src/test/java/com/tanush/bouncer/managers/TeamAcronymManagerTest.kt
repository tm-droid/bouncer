package com.tanush.bouncer.managers

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The acronym table is parsed on first use, not in `BouncerApp.onCreate` on the main thread, which
 * every FCM, WorkManager and widget wake paid for a table most of them never read.
 */
class TeamAcronymManagerTest {

    @After
    fun tearDown() {
        TeamAcronymManager.resetForTest()
    }

    @Test
    fun `initialize reads nothing - the asset is parsed on the first lookup`() {
        var reads = 0
        TeamAcronymManager.initialize { reads++; TABLE }
        assertEquals(0, reads)

        assertEquals("RCB", TeamAcronymManager.getAcronym("Royal Challengers Bengaluru"))
        assertEquals(1, reads)
    }

    @Test
    fun `the table is parsed once however many lookups follow`() {
        var reads = 0
        TeamAcronymManager.initialize { reads++; TABLE }

        TeamAcronymManager.preload()
        TeamAcronymManager.getAcronym("Mumbai Indians")
        TeamAcronymManager.getAcronym("royal challengers bengaluru")
        TeamAcronymManager.allTeams()

        assertEquals(1, reads)
    }

    @Test
    fun `lookups stay case-insensitive`() {
        TeamAcronymManager.initialize { TABLE }
        assertEquals("RCB", TeamAcronymManager.getAcronym("royal challengers bengaluru"))
    }

    @Test
    fun `before initialize a lookup falls back without caching the empty table`() {
        assertEquals("MI", TeamAcronymManager.getAcronym("Mumbai Indians"))
        assertTrue(TeamAcronymManager.allTeams().isEmpty())

        TeamAcronymManager.initialize { TABLE }
        assertEquals(2, TeamAcronymManager.allTeams().size)
    }

    @Test
    fun `an unparseable asset falls back to initials instead of throwing at every lookup`() {
        var reads = 0
        TeamAcronymManager.initialize { reads++; "not json" }

        assertEquals("RCB", TeamAcronymManager.getAcronym("Royal Challengers Bengaluru"))
        assertEquals("CSK", TeamAcronymManager.getAcronym("Chennai Super Kings"))
        assertEquals("the failure is kept, not retried per lookup", 1, reads)
    }

    private companion object {
        const val TABLE = """{"Royal Challengers Bengaluru": "RCB", "Mumbai Indians": "MI"}"""
    }
}
