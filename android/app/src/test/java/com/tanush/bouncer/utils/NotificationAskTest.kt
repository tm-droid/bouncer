package com.tanush.bouncer.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The permission used to be requested on every cold start, with no explanation, and after a
 * permanent refusal the first "Turn on" on each screen launched a dialog the system no longer shows.
 */
class NotificationAskTest {

    private fun ask(runtime: Boolean = true, granted: Boolean = false, requested: Boolean = false, rationale: Boolean = false) =
        nextNotificationAsk(runtime, granted, requested, rationale)

    @Test
    fun `never asked shows the system dialog`() {
        assertEquals(NotificationAsk.REQUEST, ask())
    }

    @Test
    fun `one refusal explains before asking again`() {
        assertEquals(NotificationAsk.RATIONALE, ask(requested = true, rationale = true))
        // Refused in onboarding, whose own dialog this app did not record: the platform still knows.
        assertEquals(NotificationAsk.RATIONALE, ask(requested = false, rationale = true))
    }

    @Test
    fun `a second refusal goes to the app's notification settings`() {
        assertEquals(NotificationAsk.OPEN_SETTINGS, ask(requested = true, rationale = false))
    }

    @Test
    fun `below Android 13, or with the app switch off, only settings can help`() {
        assertEquals(NotificationAsk.OPEN_SETTINGS, ask(runtime = false))
        assertEquals(NotificationAsk.OPEN_SETTINGS, ask(granted = true))
    }
}
