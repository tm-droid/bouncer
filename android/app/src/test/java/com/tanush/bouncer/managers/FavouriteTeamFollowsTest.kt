package com.tanush.bouncer.managers

import android.content.Context
import com.tanush.bouncer.FakePreferences
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Following a team ends in the same per-match alerts, and the same FCM topic, as the bell. The
 * team side must not leak into the user's own choices in either direction.
 */
class FavouriteTeamFollowsTest {

    private val prefs = FakePreferences()
    private val topics = RecordingTopics()
    private lateinit var noBackupDir: File
    private lateinit var realTopics: MatchTopicSubscriber

    private val indiaEngland = FollowFixture("161777", "India v England", listOf("India", "England"), null, false, false)
    private val kentEssex = FollowFixture("200", "Kent v Essex", listOf("Kent", "Essex"), null, false, false)

    @Before
    fun setUp() {
        noBackupDir = Files.createTempDirectory("no-backup").toFile()
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        every { context.getSharedPreferences(any(), any()) } returns prefs
        every { context.noBackupFilesDir } returns noBackupDir
        realTopics = MatchSubscriptionManager.topics
        MatchSubscriptionManager.topics = topics
        reset()
        MatchSubscriptionManager.initialize(context)
        FavouriteTeamFollows.initialize(context)
    }

    @After
    fun tearDown() {
        MatchSubscriptionManager.topics = realTopics
        reset()
        noBackupDir.deleteRecursively()
    }

    private fun reset() {
        MatchSubscriptionManager::class.java.getDeclaredField("initialized").apply {
            isAccessible = true
            setBoolean(MatchSubscriptionManager, false)
        }
        FavouriteTeamFollows::class.java.getDeclaredField("prefs").apply {
            isAccessible = true
            set(FavouriteTeamFollows, null)
        }
    }

    @Test
    fun `a favourite team's match gets the default alerts and its topic`() {
        FavouriteTeamFollows.reconcile(listOf(indiaEngland, kentEssex), listOf("India"))
        assertEquals(MatchAlertPrefs.DEFAULT, MatchSubscriptionManager.alertsFor("161777"))
        assertEquals(MatchAlertPrefs.NONE, MatchSubscriptionManager.alertsFor("200"))
        assertEquals(listOf("+match_161777"), topics.calls)
    }

    @Test
    fun `removing the team stops the alerts it started`() {
        FavouriteTeamFollows.reconcile(listOf(indiaEngland), listOf("India"))
        FavouriteTeamFollows.reconcile(emptyList(), emptyList())
        assertEquals(MatchAlertPrefs.NONE, MatchSubscriptionManager.alertsFor("161777"))
        assertEquals(listOf("+match_161777", "-match_161777"), topics.calls)
    }

    @Test
    fun `alerts the user set for the match themselves survive removing the team`() {
        val mine = MatchAlertPrefs(wickets = true, boundaries = true)
        MatchSubscriptionManager.setAlerts("161777", mine)
        FavouriteTeamFollows.reconcile(listOf(indiaEngland), listOf("India"))
        assertEquals("not overwritten by the team default", mine, MatchSubscriptionManager.alertsFor("161777"))
        FavouriteTeamFollows.reconcile(emptyList(), emptyList())
        assertEquals(mine, MatchSubscriptionManager.alertsFor("161777"))
    }

    @Test
    fun `a team follow the user switched off stays off`() {
        FavouriteTeamFollows.reconcile(listOf(indiaEngland), listOf("India"))
        // The bell sheet, or the notification's Stop action.
        MatchSubscriptionManager.setAlerts("161777", MatchAlertPrefs.NONE)
        FavouriteTeamFollows.reconcile(listOf(indiaEngland), listOf("India"))
        assertEquals(MatchAlertPrefs.NONE, MatchSubscriptionManager.alertsFor("161777"))
        assertTrue(topics.calls.count { it == "+match_161777" } == 1)
    }

    private class RecordingTopics : MatchTopicSubscriber {
        val calls = mutableListOf<String>()
        override fun subscribe(topic: String) { calls += "+$topic" }
        override fun unsubscribe(topic: String) { calls += "-$topic" }
    }
}
