package com.tanush.bouncer.ui.screens.matchdetail.v2

import org.junit.Assert.assertEquals
import org.junit.Test

/** A whole name once a card, a surname after it, and a first name where the surname is shared or very common. */
class FeedNamesTest {

    private val names = FeedNames(
        listOf("Naman Dhir", "Tharindu Ratnayake", "Rohit Sharma (c)", "Abhishek Sharma", "AB de Villiers", "Noor", "Shai Hope (wk)"),
    )

    @Test
    fun `a player has their whole name once and then a surname`() {
        assertEquals(
            listOf("Naman Dhir to Tharindu Ratnayake, no run", "Dhir to Ratnayake, and Ratnayake's drive beats Dhir"),
            names.shortened(
                listOf(
                    "Naman Dhir to Tharindu Ratnayake, no run",
                    "Naman Dhir to Tharindu Ratnayake, and Tharindu Ratnayake's drive beats Naman Dhir",
                ),
            ),
        )
    }

    @Test
    fun `two players with one surname go by their first names`() {
        assertEquals(
            listOf("Rohit Sharma and Abhishek Sharma run two", "Rohit back to Abhishek"),
            names.shortened(listOf("Rohit Sharma and Abhishek Sharma run two", "Rohit Sharma back to Abhishek Sharma")),
        )
    }

    @Test
    fun `a very common surname gives way to the first name even alone`() {
        assertEquals(
            listOf("Arshdeep Singh to Kusal Mendis", "Arshdeep to Mendis"),
            FeedNames(listOf("Arshdeep Singh", "Kusal Mendis")).shortened(List(2) { "Arshdeep Singh to Kusal Mendis" }),
        )
    }

    @Test
    fun `players no single word tells apart keep their whole names`() {
        val line = "Mohammad Khan to Mohammad Farhan Khan, Mohammad Khan again"
        assertEquals(listOf(line), FeedNames(listOf("Mohammad Khan", "Mohammad Farhan Khan")).shortened(listOf(line)))
    }

    @Test
    fun `a longer name is not read as the shorter one inside it`() {
        val line = "Mohammad Farhan to Mohammad Farhan Khan, Mohammad Farhan Khan again"
        assertEquals(listOf(line), FeedNames(listOf("Mohammad Farhan", "Mohammad Farhan Khan", "Usman Khan")).shortened(listOf(line)))
    }

    @Test
    fun `a surname keeps its particle, and a single name is left alone`() {
        assertEquals(
            listOf("AB de Villiers off Noor", "de Villiers again off Noor"),
            names.shortened(listOf("AB de Villiers off Noor", "AB de Villiers again off Noor")),
        )
    }

    @Test
    fun `with nobody known the words stay as written`() {
        assertEquals(listOf("Naman Dhir, Naman Dhir"), FeedNames(emptyList()).shortened(listOf("Naman Dhir, Naman Dhir")))
    }

    @Test
    fun `only a whole name counts`() {
        assertEquals(listOf("Shai Hope, Shai Hopewell"), names.shortened(listOf("Shai Hope, Shai Hopewell")))
    }
}
