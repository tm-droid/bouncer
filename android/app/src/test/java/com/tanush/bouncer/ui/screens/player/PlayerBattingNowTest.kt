package com.tanush.bouncer.ui.screens.player

import com.tanush.bouncer.data.remote.LiveDetailSnapshot
import com.tanush.bouncer.data.remote.MatchLiveDetailPayload
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.models.ScrapedBatsman
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "Batting now" strip: it must be this player, in this match, and still true. */
class PlayerBattingNowTest {

    private val player = PlayerProfile(id = "1", name = "Josh Philippe", country = "Australia", role = "", teams = listOf("Sydney Sixers"))

    private fun match(id: String, status: String, vararg teams: String) = CricketMatch(
        id = id, seriesId = "0", matchTitle = "", matchType = "ODI", status = status,
        teams = teams.map { CricketMatch.Team(name = it, score = "", status = "", isBatting = false, logoUrl = null) },
        venue = "", date = "", matchTime = "", score = null, currentStatus = "", info = "",
    )

    private fun batter(name: String, howOut: String? = null) =
        ScrapedBatsman(name = name, runs = "41", balls = "30", fours = "4", sixes = "1", strikeRate = "136.7", howOut = howOut)

    private fun snapshot(vararg batters: ScrapedBatsman, updatedAtMs: Long? = null) =
        LiveDetailSnapshot(MatchLiveDetailPayload(batsmen = batters.toList()), updatedAtMs)

    @Test
    fun `an initial or a full first name is the same player, a shared surname is not`() {
        assertTrue(sameBatter("J Philippe", "Josh Philippe"))
        assertTrue(sameBatter("Josh Philippe (wk)", "Josh Philippe"))
        assertFalse(sameBatter("Josh Inglis", "Josh Philippe"))
        assertFalse(sameBatter("Mitchell Marsh", "Shaun Marsh"))
        assertFalse(sameBatter("", "Josh Philippe"))
    }

    @Test
    fun `only live matches with one of the player's sides are asked about`() {
        val live = listOf(
            match("a", "In Progress", "Australia", "India"),
            match("b", "In Progress", "Kent", "Essex"),
            match("c", "Upcoming", "Sydney Sixers", "Perth Scorchers"),
        )
        assertEquals(listOf("a"), matchesOfPlayer(player, live).map { it.id })
    }

    @Test
    fun `the innings is told from the player's own side`() {
        val now = battingNowOf(player, match("a", "In Progress", "India", "Australia"), snapshot(batter("J Philippe")))
        assertEquals(BattingNow(runs = "41", balls = "30", side = "Australia", opponent = "India", sideKnown = true), now)
    }

    @Test
    fun `a batter who is out, or a row the server left behind, is not batting now`() {
        val match = match("a", "In Progress", "Australia", "India")
        assertNull(battingNowOf(player, match, snapshot(batter("J Philippe", howOut = "c Pant b Bumrah"))))
        assertNull(battingNowOf(player, match, snapshot(batter("J Philippe"), updatedAtMs = 1L), nowMs = 86_400_000L))
        assertNull(battingNowOf(player, match, snapshot(batter("T Head"))))
    }
}
