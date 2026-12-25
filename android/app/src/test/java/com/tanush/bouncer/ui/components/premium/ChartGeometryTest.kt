package com.tanush.bouncer.ui.components.premium

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartGeometryTest {

    @Test
    fun `an axis names round overs and leaves its two ends out`() {
        assertEquals(listOf(1, 2, 3, 4), overTicks(5f))
        assertEquals(listOf(5, 10, 15), overTicks(16f))
        assertEquals(listOf(5, 10, 15), overTicks(20f))
        assertEquals(listOf(10, 20, 30, 40), overTicks(50f))
        assertTrue(overTicks(1f).isEmpty())
    }

    @Test
    fun `a label that would touch another gives way, the last one never`() {
        // Four overs in, "4" and "Now" are in one place.
        val lefts = axisLefts(listOf(0f, 50f, 95f, 100f), listOf(20f, 10f, 10f, 30f), room = 110f, gap = 4f)
        assertEquals(listOf(0f, 45f, null, 80f), lefts)
    }

    @Test
    fun `no labels, no trouble`() {
        assertTrue(axisLefts(emptyList(), emptyList(), 100f, 4f).isEmpty())
    }

    private val bounds = Rect(0f, 0f, 200f, 100f)

    @Test
    fun `a label goes where it covers none of the line`() {
        val above = boxAbove(100f, 50f, 40f, 20f, 10f)
        val below = boxBelow(100f, 50f, 40f, 20f, 10f)
        val line = listOf(Offset(100f, 30f))
        assertEquals(below, placeLabel(listOf(above, below), line, emptyList(), bounds))
        assertEquals("the first wins a tie", above, placeLabel(listOf(above, below), emptyList(), emptyList(), bounds))
    }

    @Test
    fun `a label moves in from the edge, and is left out where there is no room`() {
        val edge = boxAbove(195f, 60f, 40f, 20f, 10f)
        assertEquals(Rect(160f, 30f, 200f, 50f), placeLabel(listOf(edge), emptyList(), emptyList(), bounds))
        assertNull(placeLabel(listOf(boxAbove(100f, 10f, 40f, 20f, 10f)), emptyList(), emptyList(), bounds))
        assertNull(placeLabel(listOf(edge), emptyList(), listOf(Rect(150f, 20f, 200f, 60f)), bounds))
    }

    @Test
    fun `a line is sampled between its points`() {
        assertEquals(11, samplesAlong(listOf(Offset(0f, 0f), Offset(100f, 0f)), 10f).size)
        assertEquals(1, samplesAlong(listOf(Offset(3f, 3f)), 10f).size)
    }

    @Test
    fun `the chart plots a 0 to 1 probability across the whole height`() {
        assertEquals(40f, chanceY(0.6f, 0f, 100f), 0.001f)
        assertEquals(108f, chanceY(0f, 8f, 100f), 0.001f)
        assertEquals(0f, chanceY(1.4f, 0f, 100f), 0.001f)
    }
}
