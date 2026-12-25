package com.tanush.bouncer.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.SearchRepository
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.SearchTab

// The search page's cards: one per kind of result, each with its title and "See all" inside it.

/** A result section, paired with the relevance of its strongest member. */
internal class SearchSection(val score: Double, val emit: LazyListScope.() -> Unit)

/**
 * A section for [this], or null when there is nothing to show.
 *
 * The score is the best member's, because that is what the section competes on: a list containing
 * one exact hit and nine weak ones is a strong section, not an average one. [keyPrefix] is separate
 * from [titleRes] because the heading is translated and a key built from it would change identity
 * with the locale; row keys carry the index because [key] can be scraped text, which is not unique.
 *
 * With no [titleRes] the card has no heading, for rows that say what they are, and "See all" is its last row.
 */
internal fun <T : SearchRepository.SearchResult> List<T>.sectionOrNull(
    @StringRes titleRes: Int?,
    keyPrefix: String,
    tab: SearchTab,
    limit: Int,
    compact: Boolean,
    actions: SearchActions,
    key: (T) -> Any,
    footer: (@Composable () -> Unit)? = null,
    row: @Composable (T) -> Unit,
): SearchSection? {
    if (isEmpty()) return null
    val shown = take(limit)
    val total = size
    val more = compact && total > shown.size
    val title: (@Composable () -> String)? = if (titleRes == null) null else { { stringResource(titleRes) } }
    val seeAllRow: @Composable () -> Unit = { SeeAllRow(total) { actions.onSeeAll(tab) } }
    return SearchSection(maxOf { it.relevanceScore }) {
        searchCard(
            items = shown,
            keyPrefix = keyPrefix,
            rowKey = { index, item -> "${keyPrefix}_${index}_${key(item)}" },
            title = title,
            trailing = {
                if (more) CardAction(stringResource(R.string.search_see_all, total)) { actions.onSeeAll(tab) }
            },
            footer = if (more && titleRes == null) seeAllRow else footer,
            row = row,
        )
    }
}

/**
 * [title], then [items], then [footer], as one card. `cardItems` takes its title as text and has no last
 * row of its own; here the titles are resources, and a card can end with "See all" or the online lookup's state.
 */
internal fun <T> LazyListScope.searchCard(
    items: List<T>,
    keyPrefix: String,
    rowKey: (index: Int, item: T) -> Any,
    title: (@Composable () -> String)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
    row: @Composable (T) -> Unit,
) {
    if (title != null) {
        item(key = "card_$keyPrefix", contentType = "card_title") {
            CardTitle(title(), Modifier.cardPart(first = true, last = false), trailing)
        }
    }
    itemsIndexed(items, key = rowKey, contentType = { _, _ -> "card_row_$keyPrefix" }) { index, item ->
        CardRow(first = title == null && index == 0, last = footer == null && index == items.lastIndex) { row(item) }
    }
    if (footer != null) {
        item(key = "card_footer_$keyPrefix") {
            CardRow(first = title == null && items.isEmpty(), last = true, content = footer)
        }
    }
}

/** "See all" as the last row of a card with no heading to put it beside. */
@Composable
internal fun SeeAllRow(count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = CARD_INSET),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.search_see_all, count),
            style = BouncerThemeV2.typography.labelLarge,
            color = BouncerThemeV2.colors.primaryText,
        )
    }
}

/** "See all" or "Clear" at the end of a card's title. The text is about 20dp tall; the box makes it a 48dp target. */
@Composable
internal fun CardAction(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BouncerThemeV2.typography.labelLarge, color = BouncerThemeV2.colors.primaryText)
    }
}
