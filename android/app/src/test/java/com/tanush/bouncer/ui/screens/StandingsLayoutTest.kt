package com.tanush.bouncer.ui.screens

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The points table's width: its phone is 360dp, less the page's margins. Fixed columns cut larger text off. */
class StandingsLayoutTest {

    private val phone = 336.dp

    @Test
    fun `at normal text a small phone shows the full name with the form under it`() {
        val layout = standingsLayout(phone, fontScale = 1f, hasForm = true)
        assertFalse(layout.useCode)
        assertFalse(layout.scrolls)
        assertEquals(FormPlace.UnderName, layout.form)
    }

    @Test
    fun `a wider phone gives the form a column`() {
        assertEquals(FormPlace.Column, standingsLayout(420.dp, fontScale = 1f, hasForm = true).form)
    }

    @Test
    fun `ties and no results take their room from the name`() {
        assertTrue(standingsLayout(phone, fontScale = 1f, hasForm = true, noResults = true).useCode)
        assertFalse(standingsLayout(388.dp, fontScale = 1f, hasForm = true, noResults = true).useCode)
    }

    @Test
    fun `a table with no form has no place for it`() {
        assertEquals(FormPlace.None, standingsLayout(840.dp, fontScale = 1f, hasForm = false).form)
    }

    @Test
    fun `at large text the columns widen with it and scroll`() {
        for (scale in listOf(1.5f, 2f)) {
            val layout = standingsLayout(phone, scale, hasForm = true)
            assertTrue("$scale", layout.scrolls && layout.useCode)
            assertEquals(50f * scale, layout.nrr.value, 0.01f)
            // The points, which come first then, are always in view beside the fixed columns.
            assertTrue(phone - 36.dp - layout.rank - layout.fixedTeam > layout.points)
        }
    }

    @Test
    fun `a wide window needs neither`() {
        val layout = standingsLayout(840.dp, fontScale = 2f, hasForm = true)
        assertFalse(layout.useCode)
        assertFalse(layout.scrolls)
    }

    @Test
    fun `small text does not narrow the columns`() {
        assertEquals(1f, standingsLayout(phone, fontScale = 0.85f, hasForm = false).scale, 0f)
    }

    @Test
    fun `net run rate is signed and to two places`() {
        assertEquals("+2.04", signedNrr(2.041))
        assertEquals("\u22120.52", signedNrr(-0.518))
        assertEquals("0.00", signedNrr(0.0))
        assertEquals("0.00", signedNrr(-0.001))
    }
}
