package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
