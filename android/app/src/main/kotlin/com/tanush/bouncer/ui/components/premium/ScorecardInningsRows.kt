package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.ui.components.isLargeFont
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

// The rows of a scorecard that are not a player's figures: extras, the total, the fall of wickets.

private val COL_FALL = 64.dp
private val FOW_AVATAR_SIZE = 22.dp

@Composable
internal fun ExtrasRow(extras: String) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ROW_PADDING_H, vertical = ROW_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.scorecard_extras),
            style = typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(extras, style = typography.numericSmall, color = colors.textSecondary)
    }
    HorizontalDivider(color = colors.divider)
}

/** The innings total, which the card never printed: `Innings.total` was parsed and dropped. */
@Composable
internal fun TotalRow(innings: Innings) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val total = innings.total.ifBlank {
        listOf(innings.score, innings.overs.takeIf { it.isNotBlank() }?.let { "(${it.replace("Ov", "").trim()})" })
            .filterNotNull().joinToString(" ")
    }
    if (total.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ROW_PADDING_H, vertical = ROW_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.scorecard_total),
            style = typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(total, style = typography.numeric, fontWeight = FontWeight.Bold, color = colors.onSurface)
    }
    HorizontalDivider(color = colors.divider)
}

/** "3-87  Kohli  14.2" — the score at the fall, the batter out, the over. */
@Composable
internal fun FallOfWicketRow(fow: FallOfWicket, number: Int) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val runs = fow.score.substringBefore("-").substringBefore("/").trim()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .playerLink(fow.batsman, "")
            .padding(horizontal = ROW_PADDING_H, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (runs.isNotEmpty()) "$number-$runs" else fow.score,
            style = typography.numeric,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            modifier = Modifier.width(COL_FALL * LocalDensity.current.fontScale.coerceAtLeast(1f)),
        )
        RowAvatar(fow.batsman, "", FOW_AVATAR_SIZE)
        // At a large font the over goes under the name, which needs the rest of the row.
        val large = isLargeFont()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fow.batsman,
                style = typography.bodyMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (large) FallOver(fow.overs)
        }
        if (!large) FallOver(fow.overs)
    }
    HorizontalDivider(color = colors.divider)
}

@Composable
private fun FallOver(overs: String) {
    if (overs.isBlank()) return
    Text(text = overs, style = BouncerThemeV2.typography.numericSmall, color = BouncerThemeV2.colors.textSecondary)
}
