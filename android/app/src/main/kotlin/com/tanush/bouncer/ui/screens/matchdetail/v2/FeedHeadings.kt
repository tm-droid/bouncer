package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.PageHeading
import com.tanush.bouncer.ui.components.v2.TextMenuV2
import com.tanush.bouncer.ui.components.v2.battingIndexOf
import com.tanush.bouncer.ui.components.v2.isTestMatch
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** "All ⌄": what the feed is narrowed to. */
@Composable
internal fun FeedMenu(filter: CommentaryFilter, onSelect: (CommentaryFilter) -> Unit) {
    val labels = CommentaryFilter.entries.associateWith { stringResource(it.labelRes) }
    TextMenuV2(
        label = labels.getValue(filter),
        options = CommentaryFilter.entries,
        selected = filter,
        optionLabel = labels::getValue,
        onSelect = onSelect,
        // The caret, not the button's own padding, meets the card's margin.
        modifier = Modifier.offset(x = 12.dp),
    )
}

/** A card's heading: what it holds in bold, the rest beside it, and [trailing] at the end. */
@Composable
internal fun FeedHeading(title: String?, detail: String?, trailing: @Composable () -> Unit) {
    val typography = BouncerThemeV2.typography
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = CARD_INSET),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title ?: stringResource(R.string.live_commentary),
            style = typography.titleSmall.copy(fontSize = typography.titleMedium.fontSize),
            color = BouncerThemeV2.colors.onSurface,
            maxLines = 1,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = detail.orEmpty(),
            style = typography.bodyMedium,
            color = BouncerThemeV2.colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        )
        trailing()
    }
}

/** "Over 4  Beau Webster, 5 runs, 1 wicket", and the score it ended on, or the [menu] in the newest. */
@Composable
internal fun OverHeading(card: FeedCard, isNewest: Boolean, source: FeedSource, menu: (@Composable () -> Unit)?) {
    val over = remember(source.match, source.situation) {
        source.match.isCompleted || !isTestMatch(source.match) && battingIndexOf(source.match, source.situation) == null
    }
    val facts = remember(card, isNewest, source.scorecard, source.nowBowling, over) {
        overFactsOf(card, isNewest, source.scorecard, source.nowBowling, finished = over)
    }
    FeedHeading(stringResource(R.string.over_number, (card.over ?: 0) + 1), overText(facts)) {
        if (menu != null) {
            menu()
        } else {
            facts.total?.let {
                Text(it, style = BouncerThemeV2.typography.numeric, color = BouncerThemeV2.colors.onSurface, maxLines = 1)
            }
        }
    }
}

@Composable
private fun overText(facts: OverFacts): String = listOfNotNull(
    facts.bowler,
    when {
        facts.maiden -> stringResource(R.string.feed_maiden)
        facts.runs == null -> null
        facts.soFar -> stringResource(R.string.feed_so_far, facts.runs)
        else -> pluralStringResource(R.plurals.hero_runs, facts.runs, facts.runs)
    },
    facts.wickets.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.feed_wickets, it, it) },
).joinToString(", ")

@Composable
internal fun InningsHeading(innings: Int?, source: FeedSource) {
    val side = inningsSide(innings, source)
    val numbered = innings?.let { stringResource(R.string.commentary_innings, it) }
    PageHeading(side ?: numbered ?: stringResource(R.string.commentary_innings_change))
}

@Composable
internal fun FeedInningsHeading(innings: Int?, source: FeedSource, menu: (@Composable () -> Unit)?) {
    val title = inningsSide(innings, source) ?: innings?.let { stringResource(R.string.commentary_innings, it) }
    FeedHeading(title, null, menu ?: {})
}

private fun inningsSide(innings: Int?, source: FeedSource): String? =
    innings?.let { source.scorecard?.innings?.getOrNull(it - 1) }
        ?.let { teamShortName(inningsNameOf(it.teamName, source.match).team) }
