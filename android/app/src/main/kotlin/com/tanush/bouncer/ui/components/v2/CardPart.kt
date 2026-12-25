package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

// A card whose rows are separate items of a lazy list, so that a long one still scrolls row by row. Each
// item draws its own slice of the surface, and only the first and last are rounded.

/** This item's slice of the card: inset from the page, rounded only at the card's own ends. */
@Composable
internal fun Modifier.cardPart(first: Boolean, last: Boolean): Modifier {
    val shape = when {
        first && last -> ONLY
        first -> TOP
        last -> BOTTOM
        else -> RectangleShape
    }
    return fillMaxWidth()
        .padding(start = CARD_GAP, end = CARD_GAP, bottom = if (last) CARD_GAP else 0.dp)
        .clip(shape)
        .background(BouncerThemeV2.colors.surface)
}

/** [title] and [items] as one card, hairlines between the rows. A blank [title] leaves the heading out. */
internal fun <T> LazyListScope.cardItems(
    items: List<T>,
    key: (index: Int, item: T) -> Any,
    title: String = "",
    titleKey: Any = title,
    trailing: @Composable RowScope.() -> Unit = {},
    row: @Composable LazyItemScope.(index: Int, item: T) -> Unit,
) {
    if (items.isEmpty()) return
    if (title.isNotEmpty()) {
        item(key = "card_$titleKey", contentType = "card_title") {
            CardTitle(title, Modifier.cardPart(first = true, last = false), trailing)
        }
    }
    itemsIndexed(items, key = key, contentType = { _, _ -> "card_row_$titleKey" }) { index, item ->
        val last = index == items.lastIndex
        CardRow(first = index == 0 && title.isEmpty(), last = last) { row(index, item) }
    }
}

/** One row of a card, with the hairline that parts it from the next. */
@Composable
internal fun CardRow(first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.cardPart(first, last)) {
        content()
        if (!last) CardHairline()
    }
}

@Composable
internal fun CardHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(color = BouncerThemeV2.colors.hairline, modifier = modifier.padding(horizontal = CARD_INSET))
}

/** A card's own heading, in the size a competition's name has on Home. */
@Composable
internal fun CardTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = TITLE_HEIGHT).padding(horizontal = CARD_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = BouncerThemeV2.typography.titleMedium,
            color = BouncerThemeV2.colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing()
    }
}

/** A short card of its own with [title] at the top, for a list whose items already sit [CARD_GAP] in. */
@Composable
internal fun TitledCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    BouncerCard(modifier.fillMaxWidth()) {
        CardTitle(title)
        content()
    }
}

/** A paragraph inside a [TitledCard]. */
@Composable
internal fun CardText(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.onSurface,
        modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, bottom = CARD_INSET),
    )
}

/**
 * A heading on the page itself, above the cards it names and lined up with their text. [start] is less in a
 * list whose items already sit [CARD_GAP] in.
 */
@Composable
internal fun PageHeading(text: String, modifier: Modifier = Modifier, start: Dp = CARD_GAP + CARD_INSET) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.titleMedium,
        color = BouncerThemeV2.colors.onSurface,
        modifier = modifier
            .padding(start = start, end = CARD_INSET, top = 14.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

/** Between a card and the page's edges, and between one card and the next. */
internal val CARD_GAP = 12.dp
private val TITLE_HEIGHT = 52.dp
private val CARD_RADIUS = 22.dp
private val TOP = RoundedCornerShape(topStart = CARD_RADIUS, topEnd = CARD_RADIUS)
private val BOTTOM = RoundedCornerShape(bottomStart = CARD_RADIUS, bottomEnd = CARD_RADIUS)
private val ONLY = RoundedCornerShape(CARD_RADIUS)
