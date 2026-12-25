package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.SeriesStatsRow
import com.tanush.bouncer.models.SeriesStatsTable
import org.junit.Assert.assertEquals
import org.junit.Test

/** The figure a stats table is ranked by leads it. It used to be the match count that was bold. */
class SeriesStatsOrderTest {

    private val batting = listOf("MATCHES", "INNS", "RUNS", "AVG", "SR", "4s", "6s")
    private val bowling = listOf("MATCHES", "OVERS", "BALLS", "WKTS", "Avg", "RUNS", "4-FERS", "5-FERS")

    @Test
    fun `each stat finds its own column`() {
        assertEquals(2, rankedColumn("mostRuns", batting))
        assertEquals(4, rankedColumn("highestSr", batting))
        assertEquals(6, rankedColumn("mostSixes", batting))
        assertEquals(3, rankedColumn("mostWickets", bowling))
        assertEquals(4, rankedColumn("lowestAvg", bowling))
        assertEquals(7, rankedColumn("mostFiveWickets", bowling))
    }

    @Test
    fun `an unknown stat or heading bolds nothing`() {
        assertEquals(NO_SORT, rankedColumn("mostCatches", batting))
        assertEquals(NO_SORT, rankedColumn("mostWickets", batting))
    }

    @Test
    fun `the ranked figure moves to the front with its heading`() {
        val row = SeriesStatsRow("1", "Daryl Mitchell", listOf("3", "3", "178", "178.00", "81.65", "17", "5"))
        val table = SeriesStatsTable("ODI", listOf("PLAYER") + batting, listOf(row))
        val led = rankedFirst(table, 2)
        assertEquals(listOf("PLAYER", "RUNS", "MATCHES", "INNS", "AVG", "SR", "4s", "6s"), led.headers)
        assertEquals(listOf("178", "3", "3", "178.00", "81.65", "17", "5"), led.rows.single().cells)
    }

    @Test
    fun `with no ranked column the table is left as it came`() {
        val table = SeriesStatsTable("ODI", listOf("PLAYER") + batting, emptyList())
        assertEquals(table, rankedFirst(table, NO_SORT))
    }

    @Test
    fun `a heading is a word, and initials stay as they are`() {
        assertEquals(listOf("Runs", "Matches", "Avg"), listOf("RUNS", "MATCHES", "AVG").map(::statHeading))
        assertEquals(listOf("SR", "BBI", "100s", "5-FERS"), listOf("SR", "BBI", "100s", "5-FERS").map(::statHeading))
    }
}
