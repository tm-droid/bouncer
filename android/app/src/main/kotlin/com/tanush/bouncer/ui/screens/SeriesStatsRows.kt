package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

// The series stats table's rows. The name column is fixed and the figures scroll together beneath
// one shared ScrollState, so a column stays a column.

/**
 * The column headings: rank, the name heading, then each figure's heading. A figure heading sorts
 * the table by that column ([onSort] gets its index among [cells]); the sorted one carries an arrow.
 */
@Composable
internal fun StatsHeaderRow(
    name: String,
    cells: List<String>,
    scroll: ScrollState,
    sortColumn: Int,
    descending: Boolean,
    onSort: (Int) -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val style = BouncerThemeV2.typography.numericSmall
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "#",
            style = style,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = CARD_INSET).width(RANK_COLUMN * columnScale()),
        )
        Text(
            statHeading(name),
            style = style,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(NAME_COLUMN),
        )
        StatsFigures(cells, scroll, Modifier.weight(1f)) { index, cell ->
            SortableHeader(statHeading(cell), if (index == sortColumn) descending else null) { onSort(index) }
        }
    }
}

/** A figure heading that sorts on tap; [descending] is null when this column is not the sorted one. */
@Composable
private fun SortableHeader(text: String, descending: Boolean?, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val style = BouncerThemeV2.typography.numericSmall
    val arrow = when (descending) {
        null -> ""
        true -> "↓"
        false -> "↑"
    }
    Row(
        modifier = Modifier
            .width(CELL_COLUMN * columnScale())
            .heightIn(min = ROW_HEIGHT)
            .clickable(onClickLabel = stringResource(R.string.series_stats_sort_by, text), onClick = onClick),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = style,
            fontWeight = if (descending == null) null else FontWeight.SemiBold,
            color = if (descending == null) colors.textSecondary else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (descending != null) Text(arrow, style = style, color = colors.onSurface)
    }
}

/** A player: rank, name, then the figures, with the one the table is ordered by ([boldColumn]) in bold. */
@Composable
internal fun StatsRow(
    rank: Int,
    name: String,
    cells: List<String>,
    scroll: ScrollState,
    boldColumn: Int,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank.toString(),
            style = typography.numeric,
            fontWeight = FontWeight.Normal,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = CARD_INSET).width(RANK_COLUMN * columnScale()),
        )
        Text(
            name,
            style = typography.titleSmall,
            color = colors.onSurface,
            modifier = Modifier.width(NAME_COLUMN).padding(end = 4.dp),
        )
        StatsFigures(cells, scroll, Modifier.weight(1f)) { index, cell ->
            if (index == boldColumn) {
                FigureText(cell, typography.numeric, colors.onSurface, FontWeight.ExtraBold)
            } else {
                FigureText(cell, typography.numeric, colors.textSecondary, FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun StatsFigures(
    cells: List<String>,
    scroll: ScrollState,
    modifier: Modifier,
    cell: @Composable (Int, String) -> Unit,
) {
    Row(modifier = modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.End) {
        cells.forEachIndexed { index, text -> cell(index, text) }
        Spacer(Modifier.width(CARD_INSET))
    }
}

@Composable
private fun FigureText(text: String, style: TextStyle, color: Color, weight: FontWeight) {
    Text(
        text,
        style = style,
        color = color,
        fontWeight = weight,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(CELL_COLUMN * columnScale()),
    )
}

/** Figures are never cut short, so their columns widen with the reader's font. */
@Composable
private fun columnScale(): Float = LocalDensity.current.fontScale.coerceAtLeast(1f)

private val ROW_HEIGHT = 52.dp
private val NAME_COLUMN = 148.dp
private val CELL_COLUMN = 60.dp
private val RANK_COLUMN = 28.dp
