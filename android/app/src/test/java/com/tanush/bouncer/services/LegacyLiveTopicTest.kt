package com.tanush.bouncer.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Every install used to join `cricket-live-updates`, whose broadcast cold-started the app on every
 * phone whenever the worldwide live-match count changed. Nothing joins it now, and an install that
 * did leaves it once.
 */
class LegacyLiveTopicTest {

    @get:Rule
    val dir = TemporaryFolder()

    private val left = mutableListOf<String>()

    private fun leaver(succeeds: Boolean) = TopicLeaver { topic, onComplete ->
        left += topic
        onComplete(succeeds)
    }

    @Test
    fun `the global topic is left, and only once`() {
        assertTrue(LegacyLiveTopic.leaveOnce(dir.root, leaver(succeeds = true)))
        assertFalse(LegacyLiveTopic.leaveOnce(dir.root, leaver(succeeds = true)))
        assertEquals(listOf(LEGACY_LIVE_UPDATES_TOPIC), left)
    }

    @Test
    fun `a failed unsubscribe is retried on the next start`() {
        LegacyLiveTopic.leaveOnce(dir.root, leaver(succeeds = false))
        LegacyLiveTopic.leaveOnce(dir.root, leaver(succeeds = true))
        LegacyLiveTopic.leaveOnce(dir.root, leaver(succeeds = true))
        assertEquals(2, left.size)
    }

    @Test
    fun `the topic left is the one the server used to broadcast to`() {
        assertEquals("cricket-live-updates", LEGACY_LIVE_UPDATES_TOPIC)
    }
}
