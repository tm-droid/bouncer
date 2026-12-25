package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.util.Locale
import kotlin.math.abs

// The points table as rows of one card: rank, crest and name, then fixed, end-aligned figure
// columns, so they line up down the table the way a printed one does.

@Composable
internal fun StandingsFigure(text: String, width: Dp, style: TextStyle, color: Color) {
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(width),
    )
}

/** The figure columns: beside the name when they fit, else in what is left, scrolling on [scroll]. */
@Composable
internal fun RowScope.Figures(layout: StandingsLayout, scroll: ScrollState, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = if (layout.scrolls) Modifier.weight(1f).horizontalScroll(scroll) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * One side's row. [cutoffBelow] draws the qualification line under it, from the table's own `qualified`
 * flags. [last] closes the card. A side the reader follows is bold on a grey band, with no hairline to
 * cut it: [hairline] is off for it and for the row above.
 */
@Composable
internal fun StandingsRow(
    entry: PointsTableEntry,
    rank: Int,
    followed: Boolean,
    cutoffBelow: Boolean,
    hairline: Boolean,
    last: Boolean,
    layout: StandingsLayout,
    scroll: ScrollState,
    onClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val openLabel = stringResource(R.string.cd_open_team, entry.teamName)
    Column(Modifier.cardPart(first = false, last = last)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (followed) colors.surfaceVariant else Color.Transparent)
                .clickable(onClickLabel = openLabel, onClick = onClick)
                .heightIn(min = ROW_HEIGHT)
                .padding(horizontal = CARD_INSET, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                rank.toString(),
                style = BouncerThemeV2.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                modifier = Modifier.width(layout.rank),
            )
            TeamCell(entry, followed, layout, if (layout.scrolls) Modifier.width(layout.fixedTeam) else Modifier.weight(1f))
            Figures(layout, scroll) { StandingsFigures(entry, layout) }
        }
        if (cutoffBelow) {
            HorizontalDivider(
                color = colors.textSecondary,
                thickness = CUTOFF_LINE,
                modifier = Modifier.padding(horizontal = CARD_INSET),
            )
        } else if (hairline) {
            CardHairline()
        }
    }
}

/** Crest and name, or crest and code when the table uses them; a screen reader hears the full name either way. */
@Composable
private fun TeamCell(entry: PointsTableEntry, followed: Boolean, layout: StandingsLayout, modifier: Modifier) {
    val code = entry.teamAcronym.takeIf { layout.useCode && it.isNotBlank() }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        TeamCrest(
            teamName = entry.teamName,
            logoUrl = entry.logoUrl,
            size = STANDINGS_CREST,
            acronym = entry.teamAcronym.ifBlank { null },
            bare = true,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Spacer(Modifier.width(STANDINGS_CREST_GAP))
        Column(Modifier.weight(1f)) {
            Text(
                text = code ?: teamShortName(entry.teamName),
                // "Northampton-shire", when one word is wider than the column.
                style = BouncerThemeV2.typography.bodyMedium.copy(hyphens = Hyphens.Auto),
                fontWeight = if (followed) FontWeight.ExtraBold else FontWeight.Medium,
                color = BouncerThemeV2.colors.onSurface,
                maxLines = if (code == null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { contentDescription = entry.teamName },
            )
            if (layout.form == FormPlace.UnderName) FormLetters(entry, cell = null)
        }
    }
}

@Composable
private fun StandingsFigures(entry: PointsTableEntry, layout: StandingsLayout) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val points = @Composable {
        // A county's 212 would run out of the column at the size a league's 14 is set in.
        val style = if (entry.points >= THREE_DIGITS) typography.scoreRow else typography.scoreMedium
        StandingsFigure(entry.points.toString(), layout.points, style, colors.onSurface)
    }
    if (layout.scrolls) points()
    StandingsFigure(entry.matches.toString(), layout.played, typography.numeric, colors.textSecondary)
    StandingsFigure(entry.won.toString(), layout.result, typography.numeric, colors.textSecondary)
    StandingsFigure(entry.lost.toString(), layout.result, typography.numeric, colors.textSecondary)
    if (layout.noResults) StandingsFigure(entry.drawOrNR.toString(), layout.noResult, typography.numeric, colors.textSecondary)
    if (!layout.scrolls) points()
    StandingsFigure(signedNrr(entry.netRunRate), layout.nrr, typography.numeric, colors.textSecondary)
    if (layout.form == FormPlace.Column) {
        Box(Modifier.width(layout.formCell * STANDINGS_FORM), contentAlignment = Alignment.CenterEnd) {
            FormLetters(entry, cell = layout.formCell)
        }
    }
}

/** The last few results as letters, the latest at the end; a win is the one in green. [cell] lines them up down a column. */
@Composable
private fun FormLetters(entry: PointsTableEntry, cell: Dp?) {
    val colors = BouncerThemeV2.colors
    Row(horizontalArrangement = if (cell == null) Arrangement.spacedBy(6.dp) else Arrangement.End) {
        lastResultsOf(entry).forEach { result ->
            Text(
                text = result.letter,
                style = BouncerThemeV2.typography.numericSmall,
                fontWeight = FontWeight.Bold,
                color = if (result == FormResult.WON) colors.win else colors.textSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = if (cell == null) Modifier else Modifier.width(cell),
            )
        }
    }
}

internal fun lastResultsOf(entry: PointsTableEntry): List<FormResult> =
    entry.recentForm.mapNotNull(::formResultOf).takeLast(STANDINGS_FORM)

/** "+2.04", "−0.52", "0.00": always signed, always two places, so the column aligns. */
internal fun signedNrr(nrr: Double): String {
    val text = String.format(Locale.US, "%.2f", abs(nrr))
    return when {
        text == "0.00" -> text
        nrr > 0 -> "+$text"
        else -> "\u2212$text"
    }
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

private const val THREE_DIGITS = 100
private val ROW_HEIGHT = 56.dp
private val CUTOFF_LINE = 1.5.dp
