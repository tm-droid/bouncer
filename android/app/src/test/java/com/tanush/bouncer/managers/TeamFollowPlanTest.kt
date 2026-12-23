package com.tanush.bouncer.managers

import com.tanush.bouncer.network.models.SanwebMatchSummary
import com.tanush.bouncer.network.models.SanwebMatchTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Onboarding promises alerts "for your followed teams". These pin what following a team does to
 * per-match alerts, and above all what it must never do: override a choice the user made.
 */
class TeamFollowPlanTest {

    private fun fixture(id: String, a: String, b: String, finished: Boolean = false) =
        FollowFixture(id, "$a v $b", listOf(a, b), startMs = null, started = false, finished = finished)

    private fun plan(
        fixtures: List<FollowFixture>,
        favourites: List<String>,
        alerts: Map<String, MatchAlertPrefs> = emptyMap(),
        follows: Map<String, TeamFollow> = emptyMap(),
        owned: Set<String> = emptySet(),
    ) = teamFollowPlan(fixtures, favourites, alerts, follows, owned)

    private val wicketsOnly = MatchAlertPrefs(wickets = true)

    @Test
    fun `a favourite's match is followed, matched by name whatever the case`() {
        val p = plan(listOf(fixture("1", "India", "England"), fixture("2", "Kent", "Essex")), listOf(" india "))
        assertEquals(mapOf("1" to listOf("india")), p.follow)
        assertTrue(p.unfollow.isEmpty())
    }

    @Test
    fun `a finished match is not followed`() {
        assertTrue(plan(listOf(fixture("1", "India", "England", finished = true)), listOf("India")).follow.isEmpty())
    }

    @Test
    fun `a match whose alerts the user already set is left alone`() {
        val p = plan(listOf(fixture("1", "India", "England")), listOf("India"), alerts = mapOf("1" to wicketsOnly))
        assertTrue(p.follow.isEmpty())
        assertTrue(p.unfollow.isEmpty())
    }

    @Test
    fun `a match the user switched off after a team followed it is never followed again`() {
        val p = plan(listOf(fixture("1", "India", "England")), listOf("India"), owned = setOf("1"))
        assertTrue(p.follow.isEmpty())
    }

    @Test
    fun `removing the team undoes its follows`() {
        val follows = mapOf("1" to TeamFollow(listOf("india"), MatchAlertPrefs.DEFAULT))
        val p = plan(emptyList(), favourites = emptyList(), alerts = mapOf("1" to MatchAlertPrefs.DEFAULT), follows = follows)
        assertEquals(setOf("1"), p.unfollow)
    }

    @Test
    fun `a match stays followed while either of its teams is still a favourite`() {
        val follows = mapOf("1" to TeamFollow(listOf("india", "england"), MatchAlertPrefs.DEFAULT))
        val p = plan(emptyList(), listOf("England"), alerts = mapOf("1" to MatchAlertPrefs.DEFAULT), follows = follows)
        assertTrue(p.isEmpty)
    }

    @Test
    fun `a team follow the user changed is handed over, not undone`() {
        val follows = mapOf(
            "changed" to TeamFollow(listOf("india"), MatchAlertPrefs.DEFAULT),
            "switched-off" to TeamFollow(listOf("india"), MatchAlertPrefs.DEFAULT),
        )
        val alerts = mapOf("changed" to MatchAlertPrefs.DEFAULT.copy(boundaries = true))
        val p = plan(emptyList(), favourites = emptyList(), alerts = alerts, follows = follows)
        assertEquals(setOf("changed", "switched-off"), p.handedOver)
        assertTrue("the user's choice outlives the team", p.unfollow.isEmpty())
    }

    @Test
    fun `a team follow is undone once its match is over`() {
        val follows = mapOf("1" to TeamFollow(listOf("india"), MatchAlertPrefs.DEFAULT))
        val p = plan(
            listOf(fixture("1", "India", "England", finished = true)), listOf("India"),
            alerts = mapOf("1" to MatchAlertPrefs.DEFAULT), follows = follows,
        )
        assertEquals(setOf("1"), p.unfollow)
    }

    @Test
    fun `a team follow is not repeated`() {
        val follows = mapOf("1" to TeamFollow(listOf("india"), MatchAlertPrefs.DEFAULT))
        val p = plan(listOf(fixture("1", "India", "England")), listOf("India"), mapOf("1" to MatchAlertPrefs.DEFAULT), follows)
        assertTrue(p.isEmpty)
    }

    @Test
    fun `a Storage summary reads as a fixture`() {
        val summary = SanwebMatchSummary(
            id = "9", title = "India v England", status = "Match starts at 14:00", state = "Preview",
            startDate = "1800000000000", teams = listOf(SanwebMatchTeam(name = "India"), SanwebMatchTeam(name = "England")),
        )
        val f = summary.toFollowFixture()
        assertEquals(listOf("India", "England"), f.teams)
        assertEquals(1_800_000_000_000L, f.startMs)
        assertFalse(f.started)
        assertFalse(f.finished)
        assertNull(summary.copy(startDate = "").toFollowFixture().startMs)
        assertTrue(summary.copy(status = "India won by 5 wkts", state = "Complete").toFollowFixture().finished)
    }
}
