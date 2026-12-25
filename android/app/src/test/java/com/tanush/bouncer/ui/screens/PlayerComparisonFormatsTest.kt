package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.R
import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.viewmodels.ComparisonSlot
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

    private fun leaders(s1: FormatStats, s2: FormatStats) = buildComparisonRows(s1, s2).associate { it.label to it.leader }

    @Test
    fun `the higher figure leads, and a level one leads for neither`() {
        val leaders = leaders(FormatStats(runs = 900, average = 40.0), FormatStats(runs = 700, average = 40.0))
        assertEquals(1, leaders[R.string.people_compare_runs])
        assertNull(leaders[R.string.people_average])
    }

    @Test
    fun `cheaper bowling leads, and nought is no figure rather than the best one`() {
        val a = FormatStats(wickets = 10, bowlingAverage = 30.0, economy = 5.0)
        val b = FormatStats(wickets = 10, bowlingAverage = 20.0)
        assertEquals(2, leaders(a, b)[R.string.people_bowling_average])
        assertEquals(1, leaders(a, b)[R.string.people_economy])
        assertEquals(1, leaders(b, a)[R.string.people_bowling_average])
        assertEquals(2, leaders(b, a)[R.string.people_economy])
    }

    @Test
    fun `playing more matches is not being better`() {
        val leaders = leaders(FormatStats(matches = 200, innings = 190), FormatStats(matches = 20, innings = 10))
        assertNull(leaders[R.string.people_compare_matches])
        assertNull(leaders[R.string.people_compare_innings])
    }

    @Test
    fun `two batters are not compared on bowling`() {
        val labels = buildComparisonRows(FormatStats(runs = 10), FormatStats(runs = 20)).map { it.label }
        assertEquals(false, R.string.people_economy in labels || R.string.people_wickets in labels)
    }

    @Test
    fun `a figure there is none of is a dash and large ones have a comma`() {
        val rows = buildComparisonRows(FormatStats(runs = 13906), FormatStats(average = 58.67)).associateBy { it.label }
        assertEquals("13,906", rows.getValue(R.string.people_compare_runs).value1)
        assertEquals("–", rows.getValue(R.string.people_average).value1)
        assertEquals("58.7", rows.getValue(R.string.people_average).value2)
    }

    @Test
    fun `the search opens for the first player missing`() {
        val filled = ComparisonSlot.Loaded(PlayerProfile(id = "1", name = "x", country = "", role = ""))
        assertEquals(1, slotToFill(null, ComparisonSlot.Empty, ComparisonSlot.Empty))
        assertEquals("already coming from their page", 2, slotToFill("Kohli", ComparisonSlot.Empty, ComparisonSlot.Empty))
        assertEquals(2, slotToFill(null, filled, ComparisonSlot.Empty))
        assertEquals(0, slotToFill(null, filled, filled))
    }
}
