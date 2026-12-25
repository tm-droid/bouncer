package com.tanush.bouncer.ui.screens.player

import com.tanush.bouncer.R
import com.tanush.bouncer.models.FormatStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the career card shows, and the words round it. */
class PlayerFiguresTest {

    private val batting = FormatStats(innings = 10, runs = 400)
    private val both = batting.copy(wickets = 20, bowlingAverage = 25.0)

    @Test
    fun `a card has only the figures the player has`() {
        assertEquals(listOf(FigureBlock.BATTING), figureBlocks(batting, bowlingFirst = true))
        assertEquals(listOf(FigureBlock.BOWLING), figureBlocks(FormatStats(wickets = 3), bowlingFirst = false))
        assertEquals(emptyList<FigureBlock>(), figureBlocks(FormatStats(), bowlingFirst = false))
    }

    @Test
    fun `a bowler's wickets come before the runs`() {
        assertEquals(listOf(FigureBlock.BOWLING, FigureBlock.BATTING), figureBlocks(both, bowlingFirst("Bowler")))
        assertEquals(listOf(FigureBlock.BOWLING, FigureBlock.BATTING), figureBlocks(both, bowlingFirst("Bowling Allrounder")))
        assertEquals(listOf(FigureBlock.BATTING, FigureBlock.BOWLING), figureBlocks(both, bowlingFirst("Batting Allrounder")))
    }

    @Test
    fun `figures are one decimal, and nought is a dash`() {
        assertEquals("58.7", figureOf(58.67))
        assertEquals(NO_FIGURE, figureOf(0.0))
        assertEquals("1,671", thousands(1671))
    }

    @Test
    fun `an innings is drawn against the best of them, and a duck can still be seen`() {
        assertEquals(1f, inningsShare(80, 80), 0f)
        assertEquals(0.5f, inningsShare(40, 80), 0f)
        assertEquals(true, inningsShare(0, 80) > 0f)
        assertEquals(true, inningsShare(0, 0) > 0f)
    }

    @Test
    fun `cricbuzz's roles have plain words, and an unknown one has none`() {
        assertEquals(R.string.people_role_batter, playerRoleRes("Batsman"))
        assertEquals(R.string.people_role_keeper, playerRoleRes("WK-Batsman"))
        assertEquals(R.string.people_role_bowling_all_rounder, playerRoleRes("Bowling Allrounder"))
        assertNull(playerRoleRes("Mystery"))
    }

    @Test
    fun `a code is spelt out only when one side has it`() {
        val names = namesByCode(mapOf("England" to "ENG", "Delhi Capitals" to "DC", "Durham City" to "DC"))
        assertEquals("England", opponentName("eng", names))
        assertEquals("DC", opponentName("DC", names))
        assertEquals("Mumbai Indians", opponentName("Mumbai Indians", names))
    }
}
