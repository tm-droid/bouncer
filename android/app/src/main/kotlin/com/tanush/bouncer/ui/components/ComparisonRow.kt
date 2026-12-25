package com.tanush.bouncer.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * One fact about two sides, "7th  in the table  5th": each side's under its own badge, and between them what
 * it is. [teams] is who each end is about, for TalkBack, which cannot see the badges.
 */
@Composable
internal fun ComparisonRow(first: String, label: String, second: String, teams: Pair<String, String>, modifier: Modifier = Modifier) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    val figure = typography.headlineMedium.copy(fontFeatureSettings = "tnum")
    val spoken = "$label, ${teams.first} $first, ${teams.second} $second"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken }
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(first, style = figure, color = colors.onSurface, modifier = Modifier.weight(END))
        Text(
            text = label,
            style = typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(MIDDLE).padding(horizontal = 6.dp),
        )
        Text(second, style = figure, color = colors.onSurface, textAlign = TextAlign.End, modifier = Modifier.weight(END))
    }
}

private const val END = 1f
private const val MIDDLE = 1.3f
