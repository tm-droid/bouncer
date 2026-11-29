package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.FormatStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerComparisonFormatsTest {

    private fun stats(vararg formats: String) = formats.associateWith { FormatStats(matches = 1) }

    @Test
    fun `offers only formats at least one player has, in tab order`() {
        val batter = stats("IPL", "Test", "ODI")
        val other = stats("ODI", "Test")
        assertEquals(listOf("Test", "ODI", "IPL"), comparableFormats(batter, other))
    }

    @Test
    fun `opens on the first format both players have`() {
        assertEquals("ODI", defaultFormat(stats("Test", "ODI"), stats("ODI", "T20I")))
    }

    @Test
    fun `with no shared format opens on the first either has`() {
        val p1 = stats("IPL")
        val p2 = stats("T20I")
        assertEquals(listOf("T20I", "IPL"), comparableFormats(p1, p2))
        assertEquals("T20I", defaultFormat(p1, p2))
    }

    @Test
    fun `one player without stats still gets the other's formats`() {
        val p1 = stats("Test", "ODI")
        assertEquals(listOf("Test", "ODI"), comparableFormats(p1, emptyMap()))
        assertEquals("Test", defaultFormat(p1, emptyMap()))
    }

    @Test
    fun `no stats on either side offers nothing`() {
        assertEquals(emptyList<String>(), comparableFormats(emptyMap(), emptyMap()))
        assertNull(defaultFormat(emptyMap(), emptyMap()))
    }
}
