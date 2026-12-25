package com.tanush.bouncer.ui.components.v2

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrestGroundTest {

    private fun corners(vararg argb: Long) = argb.map { it.toInt() }

    @Test
    fun `a badge on a coloured rectangle has that colour, a little JPEG noise allowed`() {
        val red = corners(0xFFE4002B, 0xFFE2022D, 0xFFE4002B, 0xFFE5012A)
        assertEquals(CrestGround.Coloured(Color(0xFFE4002B)), groundOf(red))
    }

    @Test
    fun `a white box is white, a flag runs to its edges, and a see-through crest has no ground`() {
        assertEquals(CrestGround.White, groundOf(corners(0xFFFFFFFF, 0xFFFDFDFD, 0xFFFFFFFF, 0xFFFFFFFF)))
        assertNull(groundOf(corners(0x00000000, 0x00000000, 0x00000000, 0x00000000)))
        assertEquals("a flag", CrestGround.Edgeless, groundOf(corners(0xFF000000, 0xFF000000, 0xFFFFCC00, 0xFFFFCC00)))
    }

    @Test
    fun `only a country's picture is a flag to cut round`() {
        listOf(
            "Thailand", "Philippines Women", "Germany U19", "Czech Republic",
            "Isle of Man", "USA", "United States of America", "Myanmar",
        ).forEach { assertTrue(it, isCountrySide(it)) }
        listOf("Maharashtra Super Strikers", "MP Malwa Royals", "Melbourne Renegades", "TBC").forEach { assertFalse(it, isCountrySide(it)) }
    }
}
