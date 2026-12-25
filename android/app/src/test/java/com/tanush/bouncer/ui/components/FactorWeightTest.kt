package com.tanush.bouncer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FactorWeightTest {

    @Test
    fun `a factor helps a little, a lot, or neither side, whichever side it is for`() {
        assertEquals(FactorWeight.NEITHER, factorWeightOf(0f))
        assertEquals(FactorWeight.NEITHER, factorWeightOf(-0.03f))
        assertEquals(FactorWeight.LITTLE, factorWeightOf(0.2f))
        assertEquals(FactorWeight.LITTLE, factorWeightOf(-0.2f))
        assertEquals(FactorWeight.LOT, factorWeightOf(-1f))
    }
}
