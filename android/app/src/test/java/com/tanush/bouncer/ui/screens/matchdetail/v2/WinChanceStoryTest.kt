package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.models.WinProbabilityPoint
import com.tanush.bouncer.ui.components.premium.MomentWords
import com.tanush.bouncer.ui.components.premium.WinFact
import com.tanush.bouncer.ui.components.premium.WinReading
import com.tanush.bouncer.ui.components.premium.WinTitle
import com.tanush.bouncer.ui.components.premium.winMarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WinChanceStoryTest {

    private val runs = listOf(5, 20, 21, 6, 9)
    private val facts = InningsFacts(oversOf(2, "MLR", runs), inningsCard("Renegades", "0.4" to "Josh Brown"))
    private fun line(vararg percents: Int) = percents.mapIndexed { over, percent -> WinReading(over.toFloat(), percent / 100f) }

    /** [renegades] is the second side's chance, as the match lists them. */
    private fun point(over: Float, renegades: Float, innings: Int?, inningsOver: Float?) = WinProbabilityPoint(
        over = over, team1Probability = 1f - renegades, team2Probability = renegades, innings = innings, inningsOver = inningsOver,
    )

    private val card = Scorecard(
        innings = listOf(inningsCard("Hurricanes"), inningsCard("Renegades", "0.4" to "Josh Brown")),
        overs = oversOf(1, "HBH", List(16) { 8 }) + oversOf(2, "MLR", runs),
    )
    private val history = listOf(
        point(15f, 0.60f, 1, 15f), point(16f, 0.63f, 1, 16f),
        point(17f, 0.42f, 2, 1f), point(18f, 0.70f, 2, 2f), point(19f, 0.85f, 2, 3f), point(20f, 0.75f, 2, 4f), point(21f, 0.80f, 2, 5f),
    )

    @Test
    fun `the largest moves are named by what happened in them`() {
        val moments = momentsOf(line(63, 42, 70, 85, 75, 80), lineBats = true, facts = facts)
        assertEquals(listOf(1, 3), moments.map { it.at })
        assertEquals(MomentWords.Out(listOf("Josh Brown"), 1), moments[0].words)
        assertEquals("two good overs in a row are one move", MomentWords.Runs(41, 2), moments[1].words)
        assertEquals(listOf(false, true), moments.map { it.up })
    }

    @Test
    fun `a wicket is good news for the side bowling`() {
        val moments = momentsOf(line(37, 58), lineBats = false, facts = facts)
        assertEquals(MomentWords.Out(listOf("Josh Brown"), 1), moments.single().words)
        assertTrue(moments.single().up)
    }

    @Test
    fun `a move nothing explains is marked by its over alone`() {
        // Over 4 went for six runs, and the chance went up.
        val moments = momentsOf(listOf(WinReading(3f, 0.5f), WinReading(4f, 0.7f)), lineBats = true, facts = facts)
        assertEquals(MomentWords.Over(4), moments.single().words)
    }

    @Test
    fun `small moves are not named`() {
        assertTrue(momentsOf(line(50, 55, 51, 57), lineBats = true, facts = facts).isEmpty())
    }

    @Test
    fun `a chase starts from the last reading of the first innings`() {
        val window = winWindowOf(history, card)
        assertEquals(listOf(0f, 1f, 2f, 3f, 4f, 5f), window.overs)
        assertTrue(window.chase)
        val early = winWindowOf(history.filterNot { it.inningsOver == 16f }, card)
        assertEquals("the last reading was an over short of the end", 1f, early.overs.first(), 0f)
    }

    @Test
    fun `a Test's second innings is not a chase`() {
        val window = winWindowOf(history, card, limitedOvers = false)
        assertFalse(window.chase)
        assertEquals(1f, window.overs.first(), 0f)
    }

    @Test
    fun `readings that do not say their innings are drawn whole`() {
        val window = winWindowOf(listOf(point(1f, 0.5f, null, null), point(2f, 0.6f, null, null)), null)
        assertNull(window.innings)
        assertEquals(2, window.points.size)
    }

    @Test
    fun `a live chart says whose chance it is, in the header's own figure`() {
        val match = chartMatch("Renegades need 68 runs in 66 balls", second = "61/1", secondOvers = "5", winProbability = 19.0)
        val chart = checkNotNull(winChartOf(match, card, winWindowOf(history, card), null))
        assertEquals(WinTitle.Now("Renegades", 81), chart.title)
        assertEquals(WinFact.ChaseBegan(63), chart.fact)
        assertEquals(0.80f, chart.readings.last().chance, 0.001f)
        assertEquals(listOf("Start", "1", "2", "3", "4", "Now"), winMarks(chart, "Start", "Now").map { it.text })
    }

    @Test
    fun `a finished chart follows the winners and says how close they came`() {
        val match = chartMatch("Renegades won by 8 wickets", second = "129/2")
        val chart = checkNotNull(winChartOf(match, card, winWindowOf(history, card), null))
        assertEquals(WinTitle.Won("Renegades"), chart.title)
        assertEquals(WinFact.LowestAfter(42, 1), chart.fact)
        assertFalse(chart.live)
    }

    @Test
    fun `a chance that only rose is not said to have been down`() {
        val match = chartMatch("Renegades won by 8 wickets", second = "129/2")
        val chart = checkNotNull(winChartOf(match, card, winWindowOf(history.drop(2), null), null))
        assertEquals(WinFact.AfterOver(42, 1), chart.fact)
    }

    @Test
    fun `one reading is not a line`() {
        assertNull(winChartOf(chartMatch("Live"), card, winWindowOf(history.take(1), card), null))
    }

    @Test
    fun `overs and balls are placed by balls`() {
        assertEquals(4.5f, oversInFull(4.3f), 0.001f)
        assertEquals(12f, oversInFull(12f), 0f)
    }
}
