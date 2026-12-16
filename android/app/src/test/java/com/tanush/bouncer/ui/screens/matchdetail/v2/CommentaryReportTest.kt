package com.tanush.bouncer.ui.screens.matchdetail.v2

import io.sentry.Sentry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Report this line" (audit Play 3): what the feedback carries, and no false "sent". */
class CommentaryReportTest {

    @Test
    fun `message carries the match id and the line`() {
        val message = CommentaryLineReporter.message("151554", "  15.5: Bumrah to Smith, FOUR, driven through cover  ")
        assertEquals("Reported commentary line, match 151554: 15.5: Bumrah to Smith, FOUR, driven through cover", message)
    }

    @Test
    fun `a very long line is cut, the match id kept`() {
        val message = CommentaryLineReporter.message("m1", "x".repeat(5000))
        assertTrue(message.startsWith("Reported commentary line, match m1: "))
        assertEquals(2000, message.substringAfter(": ").length)
    }

    @Test
    fun `nothing is claimed sent while Sentry is not running`() {
        // Diagnostics off means Sentry was never started; the reader must not be told it went.
        assertFalse(Sentry.isEnabled())
        assertFalse(CommentaryLineReporter.report("m1", "0.1: a line"))
    }
}
