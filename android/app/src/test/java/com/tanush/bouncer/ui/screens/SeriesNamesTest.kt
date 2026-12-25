package com.tanush.bouncer.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the Series list calls a series, from names Cricbuzz has used. */
class SeriesNamesTest {

    @Test
    fun `a competition with no logo has its initials`() {
        assertEquals("BBL", seriesInitials("Big Bash League 2026-27"))
        assertEquals("IPL", seriesInitials("Indian Premier League 2027"))
        assertEquals("BBL", seriesInitials("Womens Big Bash League 2026"))
        assertEquals("VH", seriesInitials("Vijay Hazare Trophy Elite 2026-27"))
        assertEquals("RT", seriesInitials("Ranji Trophy Plate 2026-27"))
        assertEquals("A", seriesInitials("The Ashes 2027"))
    }

    @Test
    fun `a name with no plain word still has letters`() {
        assertEquals("SA", seriesInitials("SA20, 2027"))
    }

    @Test
    fun `a tour is its two sides`() {
        assertEquals(TourSides("England", "South Africa", true), tourSidesOf("England tour of South Africa, 2026-27"))
        assertEquals(TourSides("Afghanistan", "India", true), tourSidesOf("Afghanistan vs India in India 2026"))
    }

    @Test
    fun `a women's tour is between two women's sides`() {
        assertEquals(
            TourSides("India Women", "South Africa Women", true),
            tourSidesOf("India Women tour of South Africa, 2026"),
        )
    }

    @Test
    fun `an A or under-19 tour keeps its own name`() {
        assertEquals(false, tourSidesOf("India A tour of New Zealand, 2026")?.namesBoth)
        assertEquals(false, tourSidesOf("Australia U19 tour of India 2026")?.namesBoth)
    }

    @Test
    fun `a competition is not a tour`() {
        assertNull(tourSidesOf("Big Bash League 2026-27"))
        assertNull(tourSidesOf("ODI Tri-Nation Series in UAE, 2026"))
        assertNull(tourSidesOf("India tour of Ireland and England, 2026"))
    }
}
