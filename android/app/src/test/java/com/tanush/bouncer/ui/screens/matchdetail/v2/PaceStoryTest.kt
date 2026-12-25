package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.premium.PaceChart
import com.tanush.bouncer.ui.components.premium.PaceFact
import com.tanush.bouncer.ui.components.premium.PaceStage
import com.tanush.bouncer.ui.components.premium.PaceTitle
import com.tanush.bouncer.ui.components.premium.RunPoint
import com.tanush.bouncer.ui.components.premium.paceMarks
import com.tanush.bouncer.ui.components.premium.paceStagesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaceStoryTest {

    private val hurricanes = oversOf(1, "HBH", List(16) { 8 })

    private fun paceOf(match: CricketMatch, overs: List<OverPoint>, requiredRate: String? = null): PaceChart =
        paceChartOf(match, Scorecard(overs = overs), checkNotNull(overWormOf(overs)), null, requiredRate)

    @Test
    fun `a rain-cut chase is sixteen overs long and says both comparisons`() {
        val match = chartMatch("Renegades need 71 runs in 72 balls", second = "58/1", secondOvers = "4")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", listOf(5, 20, 21, 12)))
        assertEquals(PaceTitle.Gap(26, "Hurricanes", 4), chart.title)
        assertEquals("129 over 16 overs is 32 after four", PaceFact.AgainstTarget(26), chart.fact)
        assertEquals(129, chart.target)
        assertEquals(16, chart.maxOvers)
        assertEquals("Renegades", chart.lead.name)
        assertEquals(RunPoint(16f, 128), chart.other?.points?.last())
    }

    @Test
    fun `the over being bowled is on the line, and the sides are compared at whole overs`() {
        val match = chartMatch("Renegades need 69 runs in 69 balls", second = "60/1", secondOvers = "4.3")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", listOf(5, 20, 21, 12)))
        assertEquals(RunPoint(4.5f, 60), chart.lead.points.last())
        assertEquals(PaceTitle.Gap(26, "Hurricanes", 4), chart.title)
    }

    @Test
    fun `the first over of a chase claims no lead`() {
        val match = chartMatch("Renegades need 124 runs in 91 balls", second = "5/0", secondOvers = "0.5")
        val chart = paceOf(match, hurricanes, requiredRate = "8.18")
        assertEquals(PaceTitle.Compared("Renegades", "Hurricanes"), chart.title)
        assertEquals(PaceFact.RateNeeded(8.18), chart.fact)
    }

    @Test
    fun `a finished chase says who was in front and since when`() {
        val match = chartMatch("Renegades won by 8 wickets", second = "129/2", secondOvers = "12")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", listOf(5) + List(11) { 11 }))
        assertEquals(PaceTitle.InFront("Renegades", "Hurricanes", 3, forGood = true), chart.title)
        assertNull(chart.target)
        assertEquals(16, chart.maxOvers)
    }

    @Test
    fun `a chase that got in front with its last over says so`() {
        val match = chartMatch("Renegades won by 4 wickets", second = "129/6", secondOvers = "16")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", List(15) { 7 } + 24))
        assertEquals(PaceTitle.InFront("Renegades", "Hurricanes", 16, onlyThen = true, forGood = true), chart.title)
    }

    @Test
    fun `a chase that had led before does not say only in its last over`() {
        val match = chartMatch("Renegades won by 4 wickets", second = "129/6", secondOvers = "16")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", listOf(12) + List(14) { 7 } + 19))
        assertEquals(PaceTitle.InFront("Renegades", "Hurricanes", 16, onlyThen = false, forGood = true), chart.title)
    }

    @Test
    fun `a side bowled out while ahead was not in front for good`() {
        val match = chartMatch("Hurricanes won by 19 runs", second = "104/10", secondOvers = "10")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", listOf(5) + List(9) { 11 }))
        assertEquals(PaceTitle.InFront("Renegades", "Hurricanes", 3, forGood = false), chart.title)
    }

    @Test
    fun `a line the history cuts short says nobody was in front`() {
        val match = chartMatch("Hurricanes won by 9 runs", second = "119/9", secondOvers = "15.6")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", List(7) { 9 }))
        assertEquals(PaceTitle.Compared("Hurricanes", "Renegades"), chart.title)
    }

    @Test
    fun `in front from the first over is all the way`() {
        assertEquals(1, inFrontFrom(listOf(9, 18), listOf(8, 16, 24)))
        assertNull(inFrontFrom(listOf(9, 16), listOf(8, 16)))
        assertNull(inFrontFrom(emptyList(), listOf(8)))
    }

    @Test
    fun `a first innings is compared with its own last overs once there are ten`() {
        val match = { overs: Int ->
            chartMatch("Hurricanes opt to bat", first = "${overs * 8}/1", firstOvers = "$overs", firstBatting = true)
        }
        val early = paceOf(match(9), hurricanes.take(9))
        assertEquals(PaceTitle.Alone, early.title)
        assertNull(early.fact)
        val later = paceOf(match(10), hurricanes.take(10))
        assertEquals(PaceTitle.Lately(40, 5), later.title)
        assertEquals(PaceFact.Before(40, 5), later.fact)
        assertNull(later.other)
    }

    @Test
    fun `milestones make a line and nothing between them`() {
        val chart = milestonePaceOf(chartMatch("Live"), null, listOf(12 to 100, 6 to 50))
        assertEquals(listOf(RunPoint(0f, 0), RunPoint(6f, 50), RunPoint(12f, 100)), chart?.lead?.points)
        assertNull(milestonePaceOf(chartMatch("Live"), null, emptyList()))
    }

    @Test
    fun `the axis runs to the overs of the innings`() {
        assertEquals(listOf("Start", "5", "10", "15", "16 overs"), paceMarks(16, "Start", "16 overs").map { it.text })
    }

    @Test
    fun `a listener hears both scores at each named over`() {
        val match = chartMatch("Renegades won by 8 wickets", second = "129/2", secondOvers = "12")
        val chart = paceOf(match, hurricanes + oversOf(2, "MLR", listOf(5) + List(11) { 11 }))
        assertEquals(listOf(PaceStage(5, 49, 40), PaceStage(10, 104, 80)), paceStagesOf(chart))
    }
}
