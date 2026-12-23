package com.tanush.bouncer.models

import org.junit.Assert.assertEquals
import org.junit.Test

class BatsmanNotOutTest {
    private fun notOut(dismissal: String) = BatsmanStats("x", dismissal, "19", "12", "2", "1", "158.33").isNotOut

    @Test
    fun `every way a card says a batter is still in`() {
        assertEquals(listOf(true, true, true, true), listOf("batting", "Batting ", "not out", "").map(::notOut))
    }

    @Test
    fun `a dismissal is out, whatever the names in it`() {
        assertEquals(listOf(false, false), listOf("c Batting b Starc", "run out (Carey)").map(::notOut))
    }
}
