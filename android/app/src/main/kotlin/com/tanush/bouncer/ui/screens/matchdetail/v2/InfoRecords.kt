package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.VenueRecord
import com.tanush.bouncer.data.remote.H2HPair
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchContext
import com.tanush.bouncer.models.recordedMeetings
import com.tanush.bouncer.models.scoringPercent
import com.tanush.bouncer.ui.components.HeadToHeadCard
import com.tanush.bouncer.ui.components.v2.HistoryCoverageNotice
import com.tanush.bouncer.ui.components.v2.StatRowV2
import com.tanush.bouncer.ui.components.v2.TitledCard

/**
 * The two sides against each other, in one section. Cricsheet's pair file gives the record in the
 * match's format; where it has none, the record comes from the match context.
 */
internal fun LazyListScope.infoHeadToHeadItems(match: CricketMatch, headToHead: H2HPair?, context: MatchContext?) {
    if (headToHead != null) {
        item(key = "h2h_card") { HeadToHeadCard(headToHead) }
        if (headToHead.fromArchive) {
            item(key = "h2h_coverage") { HistoryCoverageNotice(stringResource(R.string.history_records_from_archive)) }
        }
        return
    }
    val meetings = context?.recordedMeetings() ?: return
    item(key = "meetings_card") {
        TitledCard(stringResource(R.string.match_info_meetings, match.matchType)) {
            StatRowV2(label = stringResource(R.string.match_info_meetings_played), value = meetings.first.toString())
            StatRowV2(
                label = stringResource(R.string.match_info_meetings_won, meetings.second.first),
                value = meetings.second.second.toString(),
            )
            StatRowV2(
                label = stringResource(R.string.match_info_meetings_won, meetings.third.first),
                value = meetings.third.second.toString(),
                showDivider = false,
            )
        }
    }
}

/** Cricsheet's record of the ground, or the match context's when it has none: one card, never both. */
internal fun LazyListScope.infoGroundItems(record: VenueRecord?, ground: MatchContext.Venue?) {
    when {
        record != null -> item(key = "ground_card") { CricsheetGroundCard(record) }
        ground != null -> item(key = "ground_card") { GroundCard(ground) }
    }
}

/** Below this the archive has too little of a ground to say anything about it. */
internal const val GROUND_MIN_MATCHES = 3

/** Cricsheet's record of this ground in the format being played. */
@Composable
private fun CricsheetGroundCard(record: VenueRecord) {
    val rows = buildList {
        record.averageFirstInnings?.let { add(R.string.match_info_ground_average to it.toString()) }
        // Tests carry no batting-first or chasing wins.
        if (record.wonBattingFirst + record.wonChasing > 0) {
            add(R.string.match_info_ground_bat_first to record.wonBattingFirst.toString())
            add(R.string.match_info_ground_chasing to record.wonChasing.toString())
        }
        add(R.string.match_info_ground_matches to record.matches.toString())
    }
    TitledCard(stringResource(R.string.match_info_ground_record)) {
        rows.forEachIndexed { i, (label, value) ->
            StatRowV2(label = stringResource(label), value = value, showDivider = i < rows.lastIndex)
        }
    }
}

/** What the archive holds on this ground, in the format being played. */
@Composable
private fun GroundCard(ground: MatchContext.Venue) {
    val percent = ground.scoringPercent()
    TitledCard(stringResource(R.string.match_info_ground_record)) {
        StatRowV2(
            label = stringResource(R.string.match_info_ground_scoring),
            value = when {
                percent > 0 -> stringResource(R.string.match_info_ground_scoring_above, percent)
                percent < 0 -> stringResource(R.string.match_info_ground_scoring_below, -percent)
                else -> stringResource(R.string.match_info_ground_scoring_level)
            },
        )
        StatRowV2(
            label = stringResource(R.string.match_info_ground_matches),
            value = ground.matches.toString(),
            showDivider = false,
        )
    }
}
