package com.tanush.bouncer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.MatchCardV2
import com.tanush.bouncer.ui.components.v2.MatchRowFrame
import com.tanush.bouncer.ui.components.v2.PageHeading
import com.tanush.bouncer.ui.components.v2.SentenceRow
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.screens.dayLabel
import com.tanush.bouncer.ui.screens.groupByDay
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.LocalDate
import java.time.ZoneId

// Home's match rows: one list, or one list per day under a heading.

/** What every row needs to know beyond its match: the favourite sides and the followed matches. */
internal class RowContext(
    val favouriteNames: Set<String>,
    val following: Set<String>,
    val onMatchClick: (CricketMatch) -> Unit,
)

/** The big match, the followed sides' own card, then everything else by competition. */
internal fun LazyListScope.forYouItems(forYou: ForYou, ctx: RowContext) {
    forYou.hero?.let { match ->
        item(key = "hero", contentType = "hero") {
            HomeHero(match, isFollowing = match.id in ctx.following, onClick = { ctx.onMatchClick(match) })
        }
    }
    itemsIndexed(
        forYou.yours,
        key = { _, yours -> "yours_${yours.match.id}" },
        contentType = { _, _ -> "yours" },
    ) { index, yours ->
        CardRow(first = index == 0, last = index == forYou.yours.lastIndex) {
            MatchRowFrame(
                match = yours.match,
                onClick = { ctx.onMatchClick(yours.match) },
                isFollowing = yours.match.id in ctx.following,
                followable = true,
            ) {
                SentenceRow(yours.match, yours.about, context = "", shareCrests = true, trailing = null)
            }
        }
    }
    matchRows(forYou.rest, "rest", ctx)
}

/**
 * [rows] as one card per competition: its name, then its matches. Each row is its own list item, so a
 * long competition still scrolls and updates row by row; only the corners are shared.
 */
internal fun LazyListScope.matchRows(
    rows: List<CricketMatch>,
    group: String,
    ctx: RowContext,
    underDay: Boolean = false,
) {
    groupByCompetition(rows) { it.hasFavouriteTeam(ctx.favouriteNames) }.forEach { competition ->
        val named = competition.name.isNotBlank()
        if (named) {
            item(key = "series_${group}_${competition.key}", contentType = "series") {
                CompetitionHeader(competition, Modifier.animateItem())
            }
        }
        itemsIndexed(
            competition.matches,
            key = { _, match -> "match_${group}_${match.id}" },
            contentType = { _, _ -> "match" },
        ) { index, match ->
            val last = index == competition.matches.lastIndex
            val part = Modifier.animateItem().cardPart(first = index == 0 && !named, last = last)
            MatchCardV2(
                match = match,
                onClick = { ctx.onMatchClick(match) },
                // Rows without a hairline need the card to close below them.
                modifier = if (last && !match.isCompleted) part.padding(bottom = CARD_FOOT) else part,
                isFollowing = match.id in ctx.following,
                followable = true,
                showBell = false,
                shareCrests = true,
                showSeries = !named,
                markLive = false,
                showDivider = !last && match.isCompleted,
                topPadding = if (index == 0 && named) 0.dp else ROW_TOP,
                underDay = underDay,
            )
        }
    }
}

/** The competition's name, opening its page. */
@Composable
private fun CompetitionHeader(competition: CompetitionGroup, modifier: Modifier = Modifier) {
    val openRoute = LocalOpenRoute.current
    val open = openRoute?.takeIf { competition.seriesId.isNotBlank() }?.let { { it(seriesRoute(competition.seriesId)) } }
    Row(
        modifier = modifier
            .cardPart(first = true, last = false)
            .then(if (open != null) Modifier.clickable(role = Role.Button, onClick = open) else Modifier)
            .heightIn(min = SERIES_HEADER_HEIGHT)
            .padding(horizontal = CARD_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = withoutSeason(competition.name),
            style = BouncerThemeV2.typography.titleMedium,
            color = BouncerThemeV2.colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
    }
}

/**
 * One heading per local day over that day's matches. A match with no start time cannot be placed
 * on a day, so it follows the dated ones under no heading rather than being dropped.
 */
internal fun LazyListScope.dayGroupedRows(rows: List<CricketMatch>, newestFirst: Boolean, ctx: RowContext) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val days = groupByDay(rows, zone).let { if (newestFirst) it.reversed() else it }
    days.forEach { (day, dayMatches) ->
        item(key = "day_$day", contentType = "day") { PageHeading(dayLabel(day, today)) }
        val ordered = if (newestFirst) dayMatches.reversed() else dayMatches
        matchRows(biggestFirst(ordered), day.toString(), ctx, underDay = true)
    }
    matchRows(rows.filter { it.startDateMs == null }, "undated", ctx)
}

/** With the row's own foot, the 12dp between one live match and the next. */
private val ROW_TOP = 4.dp
private val CARD_FOOT = 8.dp
private val SERIES_HEADER_HEIGHT = 52.dp
