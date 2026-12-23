package com.tanush.bouncer.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Favourites "Add team" sheet searched twenty hardcoded sides; it searches the catalogue now. */
class FavouriteTeamSearchTest {

    private fun search(query: String, exclude: List<String> = emptyList()) =
        favouriteTeamResults(query, catalogue, exclude, popular = emptyList())

    private val catalogue = mapOf(
        "India" to "IND",
        "India Women" to "INDW",
        "Ireland" to "IRE",
        "Zimbabwe" to "ZIM",
        "Brisbane Heat" to "BH",
        "Northern Superchargers" to "NOS",
        "West Indies" to "WI",
    )

    @Test
    fun `sides outside the old list are found`() {
        assertEquals(listOf("Ireland"), search("irel"))
        assertEquals(listOf("Zimbabwe"), search("Zimbabwe"))
        assertEquals(listOf("Brisbane Heat"), search("heat"))
    }

    @Test
    fun `a name that starts with the query ranks first, then a word, then anywhere`() {
        assertEquals(listOf("India", "India Women", "West Indies"), search("ind"))
    }

    @Test
    fun `a team's code finds it`() {
        assertEquals("Northern Superchargers", search("nos").first())
    }

    @Test
    fun `teams already followed are not offered`() {
        assertFalse("India" in search("ind", listOf("India")))
    }

    @Test
    fun `the empty query suggests popular sides, minus favourites`() {
        val suggested = favouriteTeamResults("", catalogue, listOf("India"), popular = listOf("India", "Ireland"))
        assertEquals(listOf("Ireland"), suggested)
        assertTrue(favouriteTeamResults("  ", catalogue, emptyList()).contains("Zimbabwe"))
    }
}
