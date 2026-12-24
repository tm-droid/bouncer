package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.remote.CommentaryEntry
import com.tanush.bouncer.network.ScrapeHttpException
import com.tanush.bouncer.ui.components.v2.FailureKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** "Nothing arrived" is a failure for a match in play, and the normal state for a fixture. */
class MatchDetailNoLiveDataTest {

    private val empty = MatchDetailViewModel.UiState()

    @Test
    fun `an upcoming match with no data is not a failure`() {
        assertNull(noLiveDataError(empty, upcoming = true, over = false))
    }

    @Test
    fun `a match in play with no data is a failure`() {
        assertNotNull(noLiveDataError(empty, upcoming = false, over = false))
    }

    @Test
    fun `a card that could not be fetched is a failure even with the commentary there`() {
        val withFeed = empty.copy(commentary = listOf(CommentaryEntry("Ball 1", event = null)))
        assertNull("no card for this match", noLiveDataError(withFeed, upcoming = false, over = true))
        val offline = withFeed.copy(scorecardFailure = FailureKind.Offline)
        assertNotNull(noLiveDataError(offline, upcoming = false, over = true))
        assertNull("a live match has its feed", noLiveDataError(offline, upcoming = false, over = false))
        assertEquals(FailureKind.Offline, loadErrorKindOf(offline))
    }

    @Test
    fun `a page Cricbuzz does not have is a match with no card, not a failure`() {
        assertNull(cardFailureOf(ScrapeHttpException(404, "https://example.test/card")))
        assertNotNull(cardFailureOf(ScrapeHttpException(504, "https://example.test/card")))
    }
}
