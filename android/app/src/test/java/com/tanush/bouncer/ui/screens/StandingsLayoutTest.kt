package com.tanush.bouncer.ui.screens

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The points table on a 360dp phone. The figure columns were fixed, so larger text was cut off. */
class StandingsLayoutTest {

    private val phone = 360.dp

    @Test
    fun `at normal text the full name is shown`() {
        val layout = standingsLayout(phone, fontScale = 1f, showDrawn = false)
        assertFalse(layout.useCode)
        assertFalse(layout.scrolls)
    }

    @Test
    fun `the no-result column leaves room for the code only`() {
        val layout = standingsLayout(phone, fontScale = 1f, showDrawn = true)
        assertTrue(layout.useCode)
        assertFalse(layout.scrolls)
    }

    @Test
    fun `at large text the columns widen with it and scroll`() {
        for (scale in listOf(1.5f, 2f)) {
            for (showDrawn in listOf(false, true)) {
                val layout = standingsLayout(phone, scale, showDrawn)
                assertTrue("$scale, T/NR $showDrawn", layout.scrolls && layout.useCode)
                assertEquals(56f * scale, layout.nrr.value, 0.01f)
                // Some of the figures are always in view beside the fixed columns.
                assertTrue(phone - 32.dp - layout.rank - layout.fixedTeam > layout.nrr)
            }
        }
    }

    @Test
    fun `a wide window needs neither`() {
        val layout = standingsLayout(840.dp, fontScale = 2f, showDrawn = true)
        assertFalse(layout.useCode)
        assertFalse(layout.scrolls)
    }

    @Test
    fun `small text does not narrow the columns`() {
        assertEquals(1f, standingsLayout(phone, fontScale = 0.85f, showDrawn = false).scale, 0f)
    }
}
