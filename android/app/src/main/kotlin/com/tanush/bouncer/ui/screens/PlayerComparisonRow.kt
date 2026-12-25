package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * One figure for both players with what it is between them. The better one is bold and in full ink, the
 * other quiet, so a glance down the card shows who is ahead where; level, or where more is not better,
 * neither stands out.
 */
@Composable
internal fun ComparisonRow(row: ComparisonData, name1: String, name2: String) {
    val label = stringResource(row.label)
    val spoken = stringResource(R.string.people_compare_spoken, label, name1, row.value1, name2, row.value2)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ComparisonValue(row.value1, leads = row.leader == 1, TextAlign.Start, Modifier.weight(1f))
        Text(
            text = label,
            style = BouncerThemeV2.typography.bodySmall,
            color = BouncerThemeV2.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(LABEL_SHARE).padding(horizontal = 6.dp),
        )
        ComparisonValue(row.value2, leads = row.leader == 2, TextAlign.End, Modifier.weight(1f))
    }
}

@Composable
private fun ComparisonValue(value: String, leads: Boolean, align: TextAlign, modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    Text(
        text = value,
        style = BouncerThemeV2.typography.scoreRow,
        fontWeight = if (leads) FontWeight.ExtraBold else FontWeight.Normal,
        color = if (leads) colors.onSurface else colors.textSecondary,
        textAlign = align,
        maxLines = 1,
        modifier = modifier,
    )
}

private const val LABEL_SHARE = 1.3f
