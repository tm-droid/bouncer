package com.tanush.bouncer.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where a dragged favourite lands. Rows are 60 tall with a gap of 8, after two header items. */
class FavouritesReorderTest {

    private val order = listOf("India", "England", "Kent")
    private val rows = slotsOf(order)

    private fun slotsOf(teams: List<String>) =
        teams.mapIndexed { i, team -> TeamRowSlot(team, index = 2 + i, top = 200 + i * 68, height = 60) }

    @Test
    fun `over its own slot it stays`() {
        assertNull(dragTarget("England", centre = 300f, rows, order))
    }

    @Test
    fun `past a neighbour it takes that place`() {
        assertEquals(2, dragTarget("England", centre = 340f, rows, order))
        assertEquals(0, dragTarget("England", centre = 250f, rows, order))
    }

    @Test
    fun `beyond either end it takes the end`() {
        assertEquals(0, dragTarget("Kent", centre = -50f, rows, order))
        assertEquals(2, dragTarget("India", centre = 5000f, rows, order))
    }

    @Test
    fun `a list not laid out since the last swap is not acted on`() {
        val swapped = order.withMoved(1, 2)
        assertNull(dragTarget("England", centre = 340f, rows, swapped))
        assertNull("settled in the new slot", dragTarget("England", centre = 340f, slotsOf(swapped), swapped))
    }

    @Test
    fun `a row scrolled out of sight has nowhere to go`() {
        assertNull(dragTarget("Kent", centre = 0f, rows.dropLast(1), order))
    }

    @Test
    fun `moving takes the item out and puts it in`() {
        assertEquals(listOf("England", "Kent", "India"), order.withMoved(0, 2))
        assertEquals(listOf("Kent", "India", "England"), order.withMoved(2, 0))
    }
}
