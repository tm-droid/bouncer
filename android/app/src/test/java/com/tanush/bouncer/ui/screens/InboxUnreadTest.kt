package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.managers.NotificationItem
import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

/** Opening the inbox marks everything read; these ids are what keeps the new rows looking new. */
class InboxUnreadTest {

    private fun item(id: String, isRead: Boolean) =
        NotificationItem(id = id, matchId = "1", title = "t", body = "b", type = "wicket", timestamp = 0L, isRead = isRead)

    @Test
    fun `only the unread alerts count as new`() {
        assertEquals(setOf("a", "c"), unreadIds(listOf(item("a", false), item("b", true), item("c", false))))
        assertEquals(emptySet<String>(), unreadIds(listOf(item("b", true))))
    }

    @Test
    fun `alerts are grouped by the day they came, newest day first`() {
        val day = 86_400_000L
        val items = listOf(3 * day + 5, 3 * day, 1 * day).mapIndexed { i, at -> item("$i", true).copy(timestamp = at) }
        val days = alertsByDay(items, ZoneOffset.UTC)
        assertEquals(listOf(3L, 1L), days.map { it.first.toEpochDay() })
        assertEquals(listOf("0", "1"), days.first().second.map { it.id })
    }

    @Test
    fun `followed matches read live, next, over, then the ones no list holds`() {
        fun match(id: String, status: String, start: Long) = CricketMatch(
            id = id, seriesId = "0", matchTitle = "", matchType = "ODI", status = status, teams = emptyList(),
            venue = "", date = "", matchTime = "", score = null, currentStatus = "", info = "", startDateMs = start,
        )
        val matches = listOf(
            match("over", "Complete", 1),
            match("later", "Upcoming", 9),
            match("sooner", "Upcoming", 5),
            match("live", "In Progress", 4),
        ).associateBy { it.id }
        assertEquals(
            listOf("live", "sooner", "later", "over", "gone"),
            followedOrder(setOf("gone", "over", "later", "sooner", "live"), matches),
        )
    }
}
