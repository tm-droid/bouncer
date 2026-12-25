package com.tanush.bouncer.ui.screens.news

import org.junit.Assert.assertEquals
import org.junit.Test

class NewsAgeTest {

    private val minute = 60_000L
    private val hour = 60 * minute
    private val day = 24 * hour

    @Test
    fun `an age is given in the largest unit that fits`() {
        assertEquals(NewsAge(NewsAgeUnit.Now, 0), newsAgeOf(minute - 1))
        assertEquals(NewsAge(NewsAgeUnit.Minutes, 1), newsAgeOf(minute))
        assertEquals(NewsAge(NewsAgeUnit.Minutes, 59), newsAgeOf(hour - 1))
        assertEquals(NewsAge(NewsAgeUnit.Hours, 1), newsAgeOf(hour))
        assertEquals(NewsAge(NewsAgeUnit.Hours, 23), newsAgeOf(day - 1))
        assertEquals(NewsAge(NewsAgeUnit.Days, 5), newsAgeOf(5 * day + hour))
    }

    @Test
    fun `a story from a clock ahead of the phone's is new, not negative`() {
        assertEquals(NewsAgeUnit.Now, newsAgeOf(-10 * minute).unit)
    }
}
