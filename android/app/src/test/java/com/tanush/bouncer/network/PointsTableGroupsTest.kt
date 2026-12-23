package com.tanush.bouncer.network

import com.tanush.bouncer.ui.screens.standingsGroups
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A series with several tables, against a capture of the 2026 T20 World Cup page. The tables were
 * read as one: thirteen sides ranked 1 to 13, India and Pakistan twice, and one qualification line
 * under the last qualifier of the last group.
 */
class PointsTableGroupsTest {

    private val entries by lazy {
        val html = checkNotNull(javaClass.classLoader?.getResourceAsStream("cricbuzz_points_table_groups.html"))
            .bufferedReader().use { it.readText() }
        parsePointsTableFlight(html)
    }

    @Test
    fun `each row keeps its table's heading, in page order`() {
        assertEquals(
            listOf("Super 8 Group 1" to 4, "Super 8 Group 2" to 4, "Group A" to 5),
            standingsGroups(entries).map { it.name to it.entries.size },
        )
    }

    @Test
    fun `positions start again in each group`() {
        assertEquals(listOf(1, 2, 3, 4), standingsGroups(entries)[1].entries.map { it.position })
        assertEquals("England", standingsGroups(entries)[1].entries.first().teamName)
    }

    @Test
    fun `the qualification line falls inside each group`() {
        assertEquals(listOf(1, 1, 1), standingsGroups(entries).map { it.cutoff })
    }

    @Test
    fun `a side in two groups has a row in each`() {
        assertEquals(listOf("Super 8 Group 1", "Group A"), entries.filter { it.teamName == "India" }.map { it.group })
    }
}
