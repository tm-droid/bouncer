package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Back on the onboarding pager, and the category values it stores. */
class OnboardingChoicesTest {

    @Test
    fun `back from the first page leaves onboarding to the system`() {
        assertNull(previousOnboardingPage(0))
    }

    @Test
    fun `back from a later page goes to the page before it`() {
        assertEquals(0, previousOnboardingPage(1))
        assertEquals(2, previousOnboardingPage(3))
    }

    @Test
    fun `the ball is in the middle on the first and last pages and in its corner between them`() {
        val travel = listOf(0f, 0.5f, 1f, 1.5f, 2f, 2.5f, 3f).map { eclipseTravel(it, lastPage = 3) }
        assertEquals(listOf(0f, 0.5f, 1f, 1f, 1f, 0.5f, 0f), travel)
        assertEquals(0f, eclipseTravel(-0.1f, lastPage = 3))
    }

    @Test
    fun `the ball stays where it is while the words are clear of it`() {
        assertEquals(MarkPlace(205f, 218f), markAbove(foot = 338f, top = 40f, size = 205f, middle = 218f, least = 48f))
        assertEquals(MarkPlace(205f, 218f), markAbove(Float.POSITIVE_INFINITY, top = 40f, size = 205f, middle = 218f, least = 48f))
    }

    @Test
    fun `the ball moves up for the picked teams on a small phone, then shrinks, then goes`() {
        // 360 by 640 dp with three-button navigation: the crests begin 266 dp down.
        assertEquals(MarkPlace(205f, 147.5f), markAbove(foot = 250f, top = 40f, size = 205f, middle = 218f, least = 48f))
        assertEquals(MarkPlace(120f, 100f), markAbove(foot = 160f, top = 40f, size = 205f, middle = 218f, least = 48f))
        assertEquals(0f, markAbove(foot = 80f, top = 40f, size = 205f, middle = 218f, least = 48f).size)
    }

    @Test
    fun `the ball never touches the words or the status bar`() {
        for (foot in 0..700) {
            val place = markAbove(foot.toFloat(), top = 40f, size = 205f, middle = 218f, least = 48f)
            if (place.size == 0f) continue
            assertTrue("foot $foot", place.middle + place.size / 2 <= foot + 0.01f)
            assertTrue("foot $foot", place.middle - place.size / 2 >= 40f - 0.01f)
        }
    }

    @Test
    fun `stored category values are the keys Home filters on, not translated labels`() {
        // Home compares the stored value with CricketMatch.competitionType, so these must stay
        // the same in every language; only the label shown on the chip is translated.
        assertEquals(
            listOf("All", "International", "League", "Domestic"),
            CATEGORY_OPTIONS.map { it.key },
        )
        assertEquals("All", CATEGORY_ALL)
    }

    @Test
    fun `each category shows its Home filter label`() {
        assertEquals(R.string.home_filter_all, categoryLabelRes("All"))
        assertEquals(R.string.home_filter_international, categoryLabelRes("International"))
        assertEquals(R.string.home_filter_league, categoryLabelRes("League"))
        assertEquals(R.string.home_filter_domestic, categoryLabelRes("Domestic"))
    }

    @Test
    fun `an unknown stored value is labelled as all matches`() {
        assertEquals(R.string.home_filter_all, categoryLabelRes("Women"))
    }
}
