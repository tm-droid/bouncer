package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.ui.components.v2.FormStrip
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.TeamColorRegistry
import com.tanush.bouncer.ui.theme.rememberTeamColors
import com.tanush.bouncer.ui.theme.rememberTeamInk
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.util.Locale

// The points table as rows: a team-colour strip, rank, crest and name, then fixed, end-aligned
// figure columns, so P/W/L/NRR/Pts line up down the table the way a printed one does. It was a
// card of rounded gradient pills with tracked caps headers, green/red ink for wins and losses,
// gold points, and 8sp form letters.

private val COL_RANK = 24.dp
private val COL_SMALL = 28.dp
private val COL_NRR = 56.dp
private val COL_PTS = 40.dp
private val COL_NR = 40.dp
private val STRIP = 3.dp
private val EDGE = 16.dp
private val CREST = 24.dp
private val CREST_GAP = 8.dp

/** The narrowest a name is still a name ("South Af…"); under this the side's code says more. */
private val NAME_MIN = 80.dp

/** Room for a code: four or five letters. */
private val CODE_MIN = 44.dp

/**
 * How the table fits the width it has. Every row and the header take the same one, which is what
 * keeps the columns lined up.
 *
 * @param scale the font scale the figure columns are widened by; fixed at 1.0 they clipped "+0.412"
 *   and "T/NR" as soon as the text was enlarged.
 * @param useCode the team column shows codes, for the whole table rather than row by row.
 * @param scrolls rank and team stay put and the figures scroll sideways together, as the series
 *   stats table does, because not even the codes fit beside them. Points then come first, so the
 *   figure a table is read for is in view without a swipe.
 */
@Immutable
internal data class StandingsLayout(val scale: Float, val showDrawn: Boolean, val useCode: Boolean, val scrolls: Boolean) {
    val rank: Dp get() = COL_RANK * scale
    val small: Dp get() = COL_SMALL * scale
    val drawn: Dp get() = COL_NR * scale
    val nrr: Dp get() = COL_NRR * scale
    val points: Dp get() = COL_PTS * scale

    /** Crest and code, the fixed team column when the figures scroll. */
    val fixedTeam: Dp get() = CREST + CREST_GAP + CODE_MIN * scale
}

/** The [StandingsLayout] for a table [tableWidth] wide, edge padding included. */
internal fun standingsLayout(tableWidth: Dp, fontScale: Float, showDrawn: Boolean): StandingsLayout {
    val scale = fontScale.coerceAtLeast(1f)
    val figures = COL_SMALL * PLAIN_COLUMNS + COL_NRR + COL_PTS + if (showDrawn) COL_NR else 0.dp
    val name = tableWidth - EDGE * 2 - CREST - CREST_GAP - (COL_RANK + figures) * scale
    return StandingsLayout(
        scale = scale,
        showDrawn = showDrawn,
        useCode = name < NAME_MIN * scale,
        scrolls = name < CODE_MIN * scale,
    )
}

@Composable
private fun Figure(text: String, width: Dp, style: TextStyle, color: Color, weight: FontWeight? = null) {
    Text(
        text = text,
        style = style,
        color = color,
        fontWeight = weight,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(width),
    )
}

/** The figure columns: beside the name when they fit, else in what is left, scrolling on [scroll]. */
@Composable
private fun RowScope.Figures(layout: StandingsLayout, scroll: ScrollState, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = if (layout.scrolls) Modifier.weight(1f).horizontalScroll(scroll) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun StandingsHeader(layout: StandingsLayout, scroll: ScrollState) {
    val colors = BouncerThemeV2.colors
    val style = BouncerThemeV2.typography.labelMedium
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = EDGE, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("#", style = style, color = colors.textSecondary, modifier = Modifier.width(layout.rank))
        Text(
            stringResource(R.string.points_team),
            style = style,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (layout.scrolls) Modifier.width(layout.fixedTeam) else Modifier.weight(1f),
        )
        Figures(layout, scroll) {
            if (layout.scrolls) Figure("Pts", layout.points, style, colors.textSecondary)
            Figure("P", layout.small, style, colors.textSecondary)
            Figure("W", layout.small, style, colors.textSecondary)
            Figure("L", layout.small, style, colors.textSecondary)
            if (layout.showDrawn) Figure("T/NR", layout.drawn, style, colors.textSecondary)
            Figure("NRR", layout.nrr, style, colors.textSecondary)
            if (!layout.scrolls) Figure("Pts", layout.points, style, colors.textSecondary)
        }
    }
    HorizontalDivider(color = colors.divider)
}

/**
 * One side's row. [cutoffBelow] draws the qualification line under it — from the table's own
 * `qualified` flags, where it used to be a hardcoded "top four".
 */
@Composable
internal fun StandingsRow(
    entry: PointsTableEntry,
    rank: Int,
    cutoffBelow: Boolean,
    layout: StandingsLayout,
    scroll: ScrollState,
    onClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val strip = if (TeamColorRegistry.isKnown(entry.teamName)) rememberTeamColors(entry.teamName).primary else Color.Transparent
    val openLabel = stringResource(R.string.cd_open_team, entry.teamName)
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable(onClickLabel = openLabel, onClick = onClick)) {
        Box(Modifier.width(STRIP).fillMaxHeight().background(strip))
        Column(modifier = Modifier.weight(1f).padding(start = EDGE - STRIP, end = EDGE, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rank.toString(),
                    style = BouncerThemeV2.typography.numeric,
                    color = colors.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.width(layout.rank),
                )
                TeamCell(entry, layout.useCode, if (layout.scrolls) Modifier.width(layout.fixedTeam) else Modifier.weight(1f))
                Figures(layout, scroll) { StandingsFigures(entry, layout) }
            }
            val form = entry.recentForm.mapNotNull(::formResultOf).takeLast(FORM_LENGTH)
            if (form.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FormStrip(results = form, cell = 18.dp, modifier = Modifier.padding(start = layout.rank + CREST + CREST_GAP))
            }
        }
    }
    HorizontalDivider(
        color = if (cutoffBelow) colors.onSurface else colors.divider,
        thickness = if (cutoffBelow) 2.dp else 1.dp,
    )
}

/** Crest and name, or crest and code when [useCode]; a screen reader hears the full name either way. */
@Composable
private fun TeamCell(entry: PointsTableEntry, useCode: Boolean, modifier: Modifier) {
    val code = entry.teamAcronym.takeIf { useCode && it.isNotBlank() }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        TeamCrest(teamName = entry.teamName, logoUrl = entry.logoUrl, size = CREST, acronym = entry.teamAcronym.ifBlank { null })
        Spacer(Modifier.width(CREST_GAP))
        Text(
            text = code ?: entry.teamName,
            style = BouncerThemeV2.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = rememberTeamInk(entry.teamName),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (code == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = entry.teamName },
        )
    }
}

@Composable
private fun StandingsFigures(entry: PointsTableEntry, layout: StandingsLayout) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val points = @Composable {
        Figure(entry.points.toString(), layout.points, typography.scoreMedium, colors.onSurface, FontWeight.Bold)
    }
    if (layout.scrolls) points()
    Figure(entry.matches.toString(), layout.small, typography.numeric, colors.textSecondary)
    Figure(entry.won.toString(), layout.small, typography.numeric, colors.onSurface)
    Figure(entry.lost.toString(), layout.small, typography.numeric, colors.textSecondary)
    if (layout.showDrawn) Figure(entry.drawOrNR.toString(), layout.drawn, typography.numeric, colors.textSecondary)
    Figure(signedNrr(entry.netRunRate), layout.nrr, typography.numeric, colors.textSecondary)
    if (!layout.scrolls) points()
}

/** "+0.412", "-1.050", "0.000": always signed, always three places, so the column aligns. */
internal fun signedNrr(nrr: Double): String {
    val text = String.format(Locale.US, "%.3f", nrr)
    return if (nrr > 0) "+$text" else text
}

/** Cricbuzz's form letters to [FormResult]. Anything it adds later is dropped rather than guessed. */
internal fun formResultOf(letter: String): FormResult? = when (letter.trim().uppercase()) {
    "W" -> FormResult.WON
    "L" -> FormResult.LOST
    "D" -> FormResult.DRAWN
    "T" -> FormResult.TIED
    "NR", "N" -> FormResult.NO_RESULT
    else -> null
}

private const val FORM_LENGTH = 5

/** Played, won and lost, which share one column width. */
private const val PLAIN_COLUMNS = 3
