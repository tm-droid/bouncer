package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.models.PlayerProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerFormatTabTest {

    private fun profile(vararg formats: String) = PlayerProfile(
        id = "1413", name = "Virat Kohli", country = "India", role = "", stats = formats.associateWith { FormatStats() },
    )

    @Test
    fun `a reload keeps the chosen format`() {
        assertEquals("IPL", formatToOpen("IPL", profile("Test", "ODI", "IPL")))
    }

    @Test
    fun `a format the player lacks gives way to their first`() {
        assertEquals("ODI", formatToOpen("Test", profile("IPL", "ODI")))
        assertEquals("Test", formatToOpen("Test", profile()))
    }
}
