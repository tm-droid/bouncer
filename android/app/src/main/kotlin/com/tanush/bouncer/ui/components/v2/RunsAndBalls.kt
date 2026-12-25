package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * "35 (11)": what was made and what it took, a batter's runs and balls or a bowler's wickets-runs and
 * overs. The bracket has a column of its own, so the figures line up down a list whatever is in it.
 */
@Composable
internal fun RunsAndBalls(
    runs: String,
    balls: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = BouncerThemeV2.typography.scoreRow,
    weight: FontWeight = FontWeight.ExtraBold,
    ink: Color = BouncerThemeV2.colors.onSurface,
) {
    val small = BouncerThemeV2.typography.bodySmall
    Row(modifier) {
        Text(runs, style = style, fontWeight = weight, color = ink, maxLines = 1, modifier = Modifier.alignByBaseline())
        Text(
            text = balls?.takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty(),
            style = small.copy(fontFeatureSettings = "tnum"),
            color = BouncerThemeV2.colors.textSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alignByBaseline().padding(start = 8.dp).widthIn(min = textSizedWidth(BALLS_COLUMN, small.fontSize)),
        )
    }
}

private val BALLS_COLUMN = 40.dp
