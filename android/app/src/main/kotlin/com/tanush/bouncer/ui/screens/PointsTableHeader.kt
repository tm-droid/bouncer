package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The points table's column headings, over [StandingsRow]'s figures in the same order. */
@Composable
internal fun StandingsHeader(layout: StandingsLayout, scroll: ScrollState, onExplainNrr: () -> Unit, modifier: Modifier = Modifier) {
    val style = BouncerThemeV2.typography.numericSmall
    val ink = BouncerThemeV2.colors.textSecondary
    val points = R.string.points_points to layout.points
    val counts = listOfNotNull(
        R.string.points_played to layout.played,
        R.string.points_won to layout.result,
        R.string.points_lost to layout.result,
        (R.string.points_no_result to layout.noResult).takeIf { layout.noResults },
    )
    Row(modifier.padding(horizontal = CARD_INSET), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(layout.rank))
        Spacer(if (layout.scrolls) Modifier.width(layout.fixedTeam) else Modifier.weight(1f))
        Figures(layout, scroll) {
            val columns = if (layout.scrolls) listOf(points) + counts else counts + points
            columns.forEach { (label, width) -> StandingsFigure(stringResource(label), width, style, ink) }
            NrrHeading(layout.nrr, style, onExplainNrr)
            if (layout.form == FormPlace.Column) {
                StandingsFigure(stringResource(R.string.points_last, STANDINGS_FORM), layout.formCell * STANDINGS_FORM, style, ink)
            }
        }
    }
}

/** Net run rate is the one not everybody knows, so tapping it explains it. */
@Composable
private fun NrrHeading(width: Dp, style: TextStyle, onExplain: () -> Unit) {
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = HEADER_HEIGHT)
            .clickable(onClickLabel = stringResource(R.string.points_nrr_open), role = Role.Button, onClick = onExplain),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(stringResource(R.string.points_nrr), style = style, color = BouncerThemeV2.colors.primaryText, maxLines = 1)
    }
}

private val HEADER_HEIGHT = 44.dp
