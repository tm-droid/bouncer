package com.tanush.bouncer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.BoardLines
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.FreshnessLabel
import com.tanush.bouncer.ui.components.v2.MatchRowFrame
import com.tanush.bouncer.ui.components.v2.VersusBoard
import com.tanush.bouncer.ui.components.v2.matchCardDescription
import com.tanush.bouncer.ui.components.v2.rememberFreshness
import com.tanush.bouncer.ui.components.v2.rememberMatchStartParts
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.OnBlack
import kotlinx.coroutines.delay

/** The match Home leads with, on black: its score and what it needs, or when it starts. */
@Composable
internal fun HomeHero(match: CricketMatch, isFollowing: Boolean, onClick: () -> Unit) {
    // The frame stays outside the black: its menus are ordinary sheets.
    MatchRowFrame(
        match = match,
        onClick = onClick,
        modifier = Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP).clip(HERO_SHAPE),
        isFollowing = isFollowing,
        followable = true,
        description = heroDescription(match),
    ) {
        OnBlack { HeroBoard(match) }
    }
}

@Composable
private fun HeroBoard(match: CricketMatch) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BouncerThemeV2.colors.surface)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Said once, as a sentence, by the card itself; a score that changes here is not announced.
        Column(Modifier.clearAndSetSemantics { }) {
            VersusBoard(
                match = match,
                situation = null,
                crestModifier = { index -> Modifier.homeCrestShared(match.id, index, enabled = true) },
            )
            BoardLines(match, situation = null, modifier = Modifier.padding(top = 12.dp))
        }
        val freshness by rememberFreshness(rememberLiveListSavedAt(match.isLive), match.isLive)
        FreshnessLabel(freshness, Modifier.padding(top = 8.dp))
    }
}

/** When the live list was last fetched. Read again as it ages: a poll that changes no score moves no state. */
@Composable
private fun rememberLiveListSavedAt(isLive: Boolean): Long? {
    val savedAtMs by produceState(initialValue = liveListSavedAt(), isLive) {
        while (isLive) {
            value = liveListSavedAt()
            delay(SAVED_AT_CHECK_MS)
        }
    }
    return savedAtMs
}

private fun liveListSavedAt(): Long? = MatchCacheService.savedAtMs(listOf(MatchCacheService.LIVE))

/** Cricbuzz gives a start time in GMT, so a coming match is read out in the reader's own time. */
@Composable
private fun heroDescription(match: CricketMatch): String {
    val start = rememberMatchStartParts(match) ?: return matchCardDescription(match)
    val sides = stringResource(R.string.match_line_versus, match.teams.first().name, match.teams.last().name)
    return "$sides, ${start.day}, ${start.time}"
}

private val HERO_SHAPE = RoundedCornerShape(22.dp)
private const val SAVED_AT_CHECK_MS = 10_000L
