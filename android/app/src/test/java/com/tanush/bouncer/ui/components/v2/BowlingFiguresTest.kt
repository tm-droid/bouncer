package com.tanush.bouncer.ui.components.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A bowler's "O-M-R-W" figures are spoken as a phrase when focused (audit UI 5): the row is no
 * longer a live region, so it must at least make sense on its own.
 */
class BowlingFiguresTest {

    @Test
    fun `splits overs maidens runs and wickets`() {
        assertEquals(BowlingFigures(overs = "4", maidens = "0", runs = "30", wickets = "2"), parseBowlingFigures("4-0-30-2"))
    }

    @Test
    fun `keeps a part-over as written`() {
        assertEquals(BowlingFigures(overs = "3.2", maidens = "1", runs = "18", wickets = "0"), parseBowlingFigures("3.2-1-18-0"))
    }

    @Test
    fun `trims stray spaces`() {
        assertEquals(BowlingFigures(overs = "10", maidens = "2", runs = "41", wickets = "3"), parseBowlingFigures(" 10 - 2 - 41 - 3 "))
    }

    @Test
    fun `anything but four figures is not split`() {
        assertNull(parseBowlingFigures("4-0-30"))
        assertNull(parseBowlingFigures("4-0-30-2-1"))
        assertNull(parseBowlingFigures("4--30-2"))
        assertNull(parseBowlingFigures(""))
    }
}
