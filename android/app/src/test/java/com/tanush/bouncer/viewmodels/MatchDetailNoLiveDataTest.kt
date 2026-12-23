package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.remote.CommentaryEntry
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
        assertNull(noLiveDataError(empty, upcoming = true))
    }

    @Test
    fun `a match in play with no data is a failure`() {
        assertNotNull(noLiveDataError(empty, upcoming = false))
    }

    @Test
    fun `a card that could not be fetched is a failure even with the commentary there`() {
        val withFeed = empty.copy(commentary = listOf(CommentaryEntry("Ball 1", event = null)))
        assertNull("no card for this match", noLiveDataError(withFeed, upcoming = false))
        val offline = withFeed.copy(scorecardFailure = FailureKind.Offline)
        assertNotNull(noLiveDataError(offline, upcoming = false))
        assertEquals(FailureKind.Offline, loadErrorKindOf(offline))
    }
}
