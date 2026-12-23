package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.managers.NotificationItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Opening the inbox marks everything read; these ids are what keeps the new rows looking new. */
class InboxUnreadTest {

    private fun item(id: String, isRead: Boolean) =
        NotificationItem(id = id, matchId = "1", title = "t", body = "b", type = "wicket", timestamp = 0L, isRead = isRead)

    @Test
    fun `only the unread alerts count as new`() {
        assertEquals(setOf("a", "c"), unreadIds(listOf(item("a", false), item("b", true), item("c", false))))
        assertEquals(emptySet<String>(), unreadIds(listOf(item("b", true))))
    }
}
