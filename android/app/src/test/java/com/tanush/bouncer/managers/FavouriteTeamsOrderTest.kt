package com.tanush.bouncer.managers

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The order of the favourites picks Home's top match, so nothing may lose it. */
class FavouriteTeamsOrderTest {

    private var before = emptyList<String>()

    private val saved get() = FavouriteTeamsManager.favourites.value

    @Before
    fun setUp() {
        before = saved
        before.forEach(FavouriteTeamsManager::remove)
        listOf("India", "England", "Kent").forEach { FavouriteTeamsManager.add(it) }
    }

    @After
    fun tearDown() {
        saved.forEach(FavouriteTeamsManager::remove)
        before.forEach { FavouriteTeamsManager.add(it) }
    }

    @Test
    fun `an undone removal goes back where it was`() {
        FavouriteTeamsManager.remove("India")
        assertTrue(FavouriteTeamsManager.add("India", at = 0))
        assertEquals(listOf("India", "England", "Kent"), saved)
    }

    @Test
    fun `a place past the end is the end`() {
        FavouriteTeamsManager.remove("Kent")
        FavouriteTeamsManager.remove("England")
        FavouriteTeamsManager.add("Kent", at = 2)
        assertEquals(listOf("India", "Kent"), saved)
    }

    @Test
    fun `a new order of the same teams is saved`() {
        FavouriteTeamsManager.reorder(listOf("Kent", "India", "England"))
        assertEquals(listOf("Kent", "India", "England"), saved)
    }

    @Test
    fun `an order from before a removal does not bring the team back`() {
        val stale = saved
        FavouriteTeamsManager.remove("England")
        FavouriteTeamsManager.reorder(stale)
        assertEquals(listOf("India", "Kent"), saved)
    }

    @Test
    fun `past the cap nothing is added, wherever it was meant to go`() {
        repeat(FavouriteTeamsManager.MAX_FAVOURITES) { FavouriteTeamsManager.add("Team $it") }
        assertFalse(FavouriteTeamsManager.add("Essex", at = 0))
        assertEquals("India", saved.first())
    }
}
