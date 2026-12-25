package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.homeCrestShared
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.withoutSeason

/**
 * One match in a list, said the way it matters now: a live one as what the side batting needs and its
 * score ([LiveMatchRow]), a finished one as who beat whom, a coming one as who plays when.
 *
 * A row, not a card: the caller owns the container. Home puts a competition's matches in one card and
 * names the series once above them ([showSeries] false); a flat list keeps the series on the row.
 */
@Composable
fun MatchCardV2(
    match: CricketMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Either half of following is on: the card or any alert. Drives the bell's fill. */
    isFollowing: Boolean = false,
    /** Whether alerts can be set from here, by holding the row. */
    followable: Boolean = false,
    /** Alerts also get a bell on the row, for a list that is about them. */
    showBell: Boolean = followable,
    /** The side a fixture is told from: 0 or 1. */
    about: Int = 0,
    /** Home rows only: the crest morphs into the match header's when this match opens. */
    shareCrests: Boolean = false,
    showSeries: Boolean = true,
    /** Off in a list that is all live, where saying so on each row would say nothing. */
    markLive: Boolean = true,
    /** The hairline under the row; off for the last row of a card. */
    showDivider: Boolean = true,
    /** Less under a card's heading, which brings its own space. */
    topPadding: Dp = 12.dp,
    /** The list already heads this match with its day, so the start time stands alone. */
    underDay: Boolean = false,
) {
    val live = remember(match) { liveFactsIfOn(match) }
    val context = remember(match, showSeries) { if (showSeries) competitionLine(match) else "" }
    MatchRowFrame(
        match = match,
        onClick = onClick,
        modifier = modifier,
        isFollowing = isFollowing,
        followable = followable,
        description = if (live != null) remember(match) { matchCardDescription(match) } else null,
    ) { openFollow ->
        val bell: (@Composable () -> Unit)? =
            if (showBell && openFollow != null) { { SubscribeBellButton(isFollowing, openFollow) } } else null
        if (live != null) {
            LiveMatchRow(
                match = match,
                facts = live,
                context = context,
                markLive = markLive,
                trailing = bell,
                modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = topPadding, bottom = ROW_BOTTOM),
            )
        } else {
            QuietRow(match, about, context, shareCrests, underDay, topPadding, bell)
        }
        if (showDivider) CardHairline()
    }
}

/** A match that is not on. One still to come under its competition's name is a line of a fixture list. */
@Composable
private fun QuietRow(
    match: CricketMatch,
    about: Int,
    context: String,
    shareCrests: Boolean,
    underDay: Boolean,
    topPadding: Dp,
    trailing: (@Composable () -> Unit)?,
) {
    if (context.isEmpty() && match.isUpcoming && match.teams.size >= 2) {
        FixtureRow(match, underDay, topPadding, trailing)
    } else {
        val extra = (topPadding - LINE_PADDING).coerceAtLeast(0.dp)
        SentenceRow(match, about, context, shareCrests, trailing, Modifier.padding(top = extra))
    }
}

private fun liveFactsIfOn(match: CricketMatch): LiveRowFacts? =
    if (determineMatchStatus(match) == MatchStatusType.Live) liveRowFactsOf(match) else null

/** "India beat Sri Lanka" over "by 5 wickets, 2nd T20", led by the crest it is about. */
@Composable
internal fun SentenceRow(
    match: CricketMatch,
    about: Int,
    context: String,
    shareCrests: Boolean,
    trailing: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    /** The sentence, from a list that says it its own way. */
    line: MatchLine = sentenceOf(match, about),
) {
    val side = match.teams.indexOfFirst { it === line.team }
    LineRow(
        title = line.title,
        // A result already names its match of the series; the competition is what a flat list still lacks.
        detail = listOf(line.detail, context.takeUnless { it.isBlank() || line.detail.endsWith(it) }.orEmpty())
            .filter { it.isNotBlank() }.joinToString(", "),
        modifier = modifier,
        leading = {
            TeamCrest(
                teamName = line.team?.name.orEmpty(),
                logoUrl = line.team?.logoUrl,
                acronym = line.team?.acronym?.ifBlank { null },
                size = LINE_CREST,
                bare = true,
                // The sentence beside it already says the name.
                modifier = Modifier
                    .homeCrestShared(match.id, side.coerceAtLeast(0), shareCrests && side >= 0)
                    .clearAndSetSemantics { },
            )
        },
        trailing = { if (trailing != null) trailing() else RowArrow() },
    )
}

@Composable
private fun sentenceOf(match: CricketMatch, about: Int): MatchLine =
    (if (match.isCompleted || match.isUpcoming) matchLineOf(match, about) else null)
        // Neither over nor still to come: a line nobody could read, so it is shown as it stands.
        ?: MatchLine(match.matchTitle, matchStatusText(match.currentStatus), match.teams.firstOrNull())

/** "Sixers v Heat" and when: a coming match under the name of its competition. */
@Composable
private fun FixtureRow(match: CricketMatch, underDay: Boolean, topPadding: Dp, trailing: (@Composable () -> Unit)?) {
    val (first, second) = match.teams
    val start = rememberMatchStartParts(match)
    val time = start?.let { if (underDay) it.time else "${it.day}, ${it.time}" }
    // In large text the two no longer share a line without breaking the names, so the time goes under them.
    val beside = LocalDensity.current.fontScale <= SIDE_BY_SIDE_SCALE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FIXTURE_HEIGHT)
            .padding(start = CARD_INSET, end = CARD_INSET, top = topPadding.coerceAtMost(ROW_BOTTOM), bottom = ROW_BOTTOM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = versusText(first, second),
                style = BouncerThemeV2.typography.bodyMedium,
                color = BouncerThemeV2.colors.onSurface,
            )
            // With no time to give, whatever Cricbuzz says: "Toss delayed due to rain".
            if (time == null || !beside) QuietText(time ?: matchStatusText(match.currentStatus))
        }
        if (time != null && beside) {
            Spacer(Modifier.width(12.dp))
            QuietText(time)
        }
        trailing?.invoke()
    }
}

@Composable
internal fun QuietText(text: String) {
    if (text.isBlank()) return
    Text(text = text, style = BouncerThemeV2.typography.bodySmall, color = BouncerThemeV2.colors.textSecondary)
}

/** What a flat list has to add: the league, or which match of a tour this is. */
private fun competitionLine(match: CricketMatch): String {
    val series = withoutSeason(match.seriesName.trim())
    val international = match.competitionType.equals("International", ignoreCase = true)
    return if (international) match.matchDesc.trim().ifBlank { series } else series
}

private val ROW_BOTTOM = 8.dp
private val FIXTURE_HEIGHT = 48.dp

/** What [LineRow] already leaves above its text. */
private val LINE_PADDING = 11.dp
private const val SIDE_BY_SIDE_SCALE = 1.3f

/** From a card's edge to its text, for the rows and for Home's competition headings. */
internal val CARD_INSET = 18.dp
