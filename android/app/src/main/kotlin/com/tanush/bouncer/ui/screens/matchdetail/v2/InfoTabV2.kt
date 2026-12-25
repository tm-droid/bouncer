package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.tanush.bouncer.data.history.ArchivedInfo
import com.tanush.bouncer.data.history.HistoryRecords
import com.tanush.bouncer.data.history.PastWeather
import com.tanush.bouncer.data.history.VenueRecord
import com.tanush.bouncer.data.history.pastWeatherOf
import com.tanush.bouncer.data.remote.H2HPair
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.data.remote.MatchContextStore
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.DrsReviewEvent
import com.tanush.bouncer.models.MatchContext
import com.tanush.bouncer.models.PreMatchData
import com.tanush.bouncer.models.summary
import com.tanush.bouncer.ui.components.premium.DRSReviewCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** Everything the tab can say about a match beside its score, whichever source each part came from. */
@Immutable
private data class InfoSources(
    val match: CricketMatch,
    val context: MatchContext?,
    val preMatch: PreMatchData?,
    val headToHead: H2HPair?,
    /** Officials and squads of a backfilled match, which has no match context. */
    val archived: ArchivedInfo?,
    val pastWeather: PastWeather?,
    val ground: VenueRecord?,
    val table: Pair<TableSide, TableSide>?,
)

/**
 * The facts around the match, in the order a reader looks for them. Before it starts that is a preview: the
 * reminder, how the two sides stand and how they last did. After that it is what rain has changed, where and
 * when it is, and the table, with the records and the officials below.
 */
@Composable
fun InfoTabV2(
    match: CricketMatch,
    preMatchData: PreMatchData? = null,
    headToHead: H2HPair? = null,
    archivedInfo: ArchivedInfo? = null,
    situation: LiveSituation? = null,
    onOpenSquads: (() -> Unit)? = null,
    latestReview: DrsReviewEvent? = null,
) {
    // The ground, the forecast and the preview, from the context file match-sync keeps for this
    // match. Fetched only when this tab is opened.
    val context by produceState<MatchContext?>(initialValue = null, match.id) {
        value = MatchContextStore.get(match.id, finished = match.isCompleted)
    }
    // A past Cricsheet match's weather on the day, from the history site; absent for most matches.
    val pastWeather by produceState<PastWeather?>(initialValue = null, match.id) { value = pastWeatherOf(match.id) }
    val ground by produceState<VenueRecord?>(initialValue = null, match.venue, match.matchType) {
        value = HistoryRecords.venue(
            match.venue,
            match.matchType,
            international = match.competitionType.equals("International", ignoreCase = true),
        )?.takeIf { it.matches >= GROUND_MIN_MATCHES }
    }
    val table = rememberTableSides(match, wanted = archivedInfo == null)
    val sources = InfoSources(match, context, preMatchData, headToHead, archivedInfo, pastWeather, ground, table)
    val upcoming = matchPhaseOf(match) == MatchPhase.UPCOMING
    val lastResults = if (upcoming) rememberLastResults(match) else emptyList()
    val shortened = remember(match, situation) { shortenedMatchOf(match, situation) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(CARD_GAP),
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        if (upcoming) {
            previewItems(sources, lastResults, onOpenSquads)
        } else {
            duringOrAfterItems(sources, shortened.takeUnless { match.isCompleted }, latestReview)
        }
        item(key = "bottom") { Spacer(Modifier.height(BouncerThemeV2.spacing.xxl)) }
    }
}

private fun LazyListScope.previewItems(sources: InfoSources, lastResults: List<LastResult>, onOpenSquads: (() -> Unit)?) {
    val match = sources.match
    if (canRemind(match)) item(key = "remind_me") { RemindMeCard(match) }
    standingItems(match, sources.table)
    lastTimeOutItems(lastResults)
    overviewMatchSurface(matchSurfaceFor(sources.context, isCompleted = false))
    teamNewsItems(sources.preMatch?.teamNews, onOpenSquads)
    infoDetailsItems(match)
    recordItems(sources)
}

private fun LazyListScope.duringOrAfterItems(sources: InfoSources, shortened: ShortenedMatch?, latestReview: DrsReviewEvent?) {
    val match = sources.match
    if (shortened != null) item(key = "shortened_card") { ShortenedMatchCard(shortened) }
    if (latestReview != null) item(key = "review_card") { DRSReviewCard(latestReview) }
    infoDetailsItems(match, sources.context?.preview?.text.orEmpty())
    sources.table?.let { sides ->
        item(key = "table_card") { InTheTableCard(sides, match.seriesId) }
    }
    // The preview is over once play starts: the cards below say the same things, and Summary says how it went.
    recordItems(sources)
}

/** What stays the same whenever it is read: conditions, records and who is officiating. */
private fun LazyListScope.recordItems(sources: InfoSources) {
    val match = sources.match
    val known = sources.context?.venue?.takeIf { it.known && it.matches >= GROUND_MIN_MATCHES }
    infoConditionsItems(
        // Once it is over, the hours ahead are nobody's concern.
        forecast = sources.context?.forecast?.takeUnless { match.isCompleted }?.summary(System.currentTimeMillis()),
        past = sources.pastWeather,
        pitch = sources.preMatch?.pitchDescription,
    )
    infoHeadToHeadItems(match, sources.headToHead, sources.context)
    infoGroundItems(sources.ground, known)
    infoOfficialsItems(match, sources.context?.cricinfo, sources.archived)
    infoSquadsItems(sources.archived)
}
