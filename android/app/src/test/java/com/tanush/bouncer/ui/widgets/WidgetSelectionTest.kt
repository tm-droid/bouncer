package com.tanush.bouncer.ui.widgets

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.models.SanwebMatchSummary
import com.tanush.bouncer.network.models.SanwebMatchTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-widget match choice made in [WidgetConfigurationActivity].
 *
 * It used to be saved under `selected_match_id_<id>` and never read, and the picker listed matches
 * from a `match_count` key nothing wrote, so the configuration screen changed nothing.
 */
class WidgetSelectionTest {

    private fun team(name: String, score: String = "", acronym: String = name.take(3).uppercase()) =
        CricketMatch.Team(
            name = name,
            score = score,
            status = "",
            isBatting = false,
            logoUrl = null,
            acronym = acronym,
        )

    private fun match(id: String, status: String, teams: List<CricketMatch.Team>? = null) = CricketMatch(
        id = id,
        seriesId = "s1",
        matchTitle = "Match $id",
        matchType = "T20",
        status = status,
        teams = teams ?: listOf(team("India", "180/4"), team("Australia")),
        venue = "",
        date = "",
        matchTime = "",
        score = null,
        currentStatus = "",
        info = "",
    )

    @Test
    fun `a widget's choice is stored under its own key`() {
        assertEquals("selected_match_id_42", widgetSelectionKey(42))
        assertTrue(isWidgetSelectionKey(widgetSelectionKey(42)))
        assertTrue(isWidgetSelectionKey(KEY_SELECTED_SNAPSHOTS))
    }

    @Test
    fun `clearing the automatic snapshot leaves the choices alone`() {
        listOf("team1_name", "match_id", "is_live", "win_prob").forEach { key ->
            assertFalse(key, isWidgetSelectionKey(key))
        }
    }

    @Test
    fun `pinned match ids come from every widget's key and nothing else`() {
        val stored = mapOf(
            "selected_match_id_1" to "100",
            "selected_match_id_2" to "200",
            "selected_match_id_3" to "100",
            "selected_match_id_4" to "",
            "match_id" to "999",
            "is_live" to true,
        )

        assertEquals(setOf("100", "200"), selectedIdsIn(stored))
    }

    @Test
    fun `a pinned match keeps its last snapshot when it drops out of the caches`() {
        val old = WidgetSnapshotSource.snapshotOf(match("100", "Live"))
        val fresh = WidgetSnapshotSource.snapshotOf(match("200", "Live"))
        val unpinned = WidgetSnapshotSource.snapshotOf(match("300", "Live"))

        val kept = resolveSelectedSnapshots(
            ids = setOf("100", "200"),
            rebuilt = mapOf("200" to fresh),
            previous = mapOf("100" to old, "300" to unpinned),
        )

        assertEquals(mapOf("100" to old, "200" to fresh), kept)
    }

    @Test
    fun `the picker lists matches in play first, then the rest of the live list, then upcoming`() {
        val finished = match("1", "Complete")
        val inPlay = match("2", "Live")
        val upcoming = match("3", "Upcoming")

        val listed = widgetPickerMatches(live = listOf(finished, inPlay), upcoming = listOf(upcoming))

        assertEquals(listOf("2", "1", "3"), listed.map { it.id })
    }

    @Test
    fun `the picker lists each match once and only with both sides named`() {
        val live = match("1", "Live")
        val unnamed = match("2", "Upcoming", teams = listOf(team("India"), team("")))
        val oneSided = match("3", "Upcoming", teams = listOf(team("India")))

        val listed = widgetPickerMatches(live = listOf(live), upcoming = listOf(live, unnamed, oneSided))

        assertEquals(listOf("1"), listed.map { it.id })
    }

    @Test
    fun `the picker copes with caches that were never filled`() {
        assertTrue(widgetPickerMatches(live = null, upcoming = null).isEmpty())
    }

    @Test
    fun `a pinned snapshot renders like the automatic one`() {
        val snapshot = WidgetSnapshotSource.snapshotOf(match("100", "Live"))

        val view = glanceViewOf(snapshot)

        assertEquals("100", view.matchId)
        assertEquals("IND", view.team1Name)
        assertEquals("AUS", view.team2Name)
        assertEquals("180/4", view.team1Score)
        assertTrue(view.isLive)
        // No number from the server is drawn as the renderers' "no bar" value, as the store does.
        assertEquals(0.5f, view.winProbability)
    }

    @Test
    fun `a snapshot with no sides renders as no match`() {
        val snapshot = WidgetSnapshotSource.snapshotOf(match("", "Upcoming", teams = emptyList()))

        val view = glanceViewOf(snapshot)

        assertNull(view.matchId)
        assertNull(view.team1Name)
        assertNull(view.team2Name)
    }

    @Test
    fun `the picker row names both sides with their scores`() {
        assertEquals("IND 180/4 v AUS", pickerTitle(match("1", "Live")))
        assertEquals(
            "Sharks v Hawks",
            pickerTitle(match("2", "Upcoming", teams = listOf(team("Sharks", acronym = ""), team("Hawks", acronym = "")))),
        )
    }

    @Test
    fun `only pinned matches that may have moved on are read from the server`() {
        val over = WidgetSnapshotSource.snapshotOf(match("3", "India won by 5 wkts")).copy(isComplete = true)
        val stillLive = WidgetSnapshotSource.snapshotOf(match("4", "Live")).copy(isComplete = false)
        assertEquals(
            setOf("4", "5"),
            idsToLookUp(
                ids = setOf("1", "2", "3", "4", "5"),
                automaticId = "1",
                freshIds = setOf("2"),
                previous = mapOf("3" to over, "4" to stillLive),
            ),
        )
    }

    @Test
    fun `a match read from the server's list is scored and keeps its short names`() {
        val summary = SanwebMatchSummary(
            id = "9", title = "Australia vs India, 2nd T20I", status = "India won by 5 wkts", state = "Complete",
            teams = listOf(SanwebMatchTeam("2", "Australia", "160/8", "20"), SanwebMatchTeam("5", "India", "161/5", "19.1")),
        )
        val known = WidgetSnapshotSource.snapshotOf(match("9", "Preview"))
        val snapshot = withShortNames(WidgetSnapshotSource.snapshotOf(summary), known)
        assertTrue(snapshot.isComplete)
        assertFalse(snapshot.isLive)
        assertEquals("160/8", snapshot.team1Score)
        assertEquals("AUS", snapshot.team1Abbr)
        assertEquals("IND", snapshot.team2Abbr)
    }
}
