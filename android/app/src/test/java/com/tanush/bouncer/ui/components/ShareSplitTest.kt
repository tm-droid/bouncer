package com.tanush.bouncer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareSplitTest {

    @Test
    fun `a draw is not the second side's chance`() {
        // India 40, draw 35: the card printed Australia at 60.
        assertEquals(ShareSplit(40, 35, 25), shareSplit(0.40f, 0.35f))
    }

    @Test
    fun `the three figures always add up`() {
        assertEquals(ShareSplit(67, 0, 33), shareSplit(0.666f, 0f))
        val rounded = checkNotNull(shareSplit(0.335f, 0.335f))
        assertEquals(100, rounded.team1 + rounded.draw + rounded.team2)
        assertEquals(ShareSplit(10, 90, 0), shareSplit(0.4f, 0.9f))
    }

    @Test
    fun `no number, no bar`() = assertNull(shareSplit(null, 0f))
}
