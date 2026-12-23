package com.tanush.bouncer.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

/** What onboarding shows as team chips, and what finishing it changes. */
class OnboardingTeamPickerTest {

    @Test
    fun `finishing removes what was dropped and adds what is new, and nothing else`() {
        val changes = favouriteChanges(before = linkedSetOf("India", "Surrey", "Ireland"), chosen = linkedSetOf("Ireland", "India", "Kent"))
        assertEquals(listOf("Surrey"), changes.removed)
        assertEquals(listOf("Kent"), changes.added)
        assertEquals(FavouriteChanges(emptyList(), emptyList()), favouriteChanges(setOf("India"), setOf("India")))
    }

    @Test
    fun `a full list takes no more teams but still gives one up`() {
        val full = setOf("a", "b")
        assertEquals(full, toggleTeam(full, "c", max = 2))
        assertEquals(setOf("b"), toggleTeam(full, "a", max = 2))
        assertEquals(setOf("b", "c"), toggleTeam(setOf("b"), "c", max = 2))
    }

    @Test
    fun `teams outside the popular ones keep a chip, ahead of them and once`() {
        assertEquals(
            listOf("Surrey", "Kent", "India", "Ireland"),
            pickerTeams(listOf("India", "Ireland"), picked = listOf("Surrey", "India", "Kent")),
        )
    }
}
