package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** Text tabs at the top of a card, lined up with its text, the chosen one bold over a gold line. */
@Composable
internal fun InCardTabs(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val line = BouncerThemeV2.colors.batting
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(start = CARD_INSET, end = CARD_INSET, top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        options.forEach { option ->
            val chosen = option == selected
            Box(
                modifier = Modifier
                    .selectable(selected = chosen, role = Role.Tab) { onSelect(option) }
                    .heightIn(min = 48.dp)
                    .then(if (chosen) Modifier.underline(line) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                TabLabel(option, selected = chosen)
            }
        }
    }
}

private fun Modifier.underline(color: Color): Modifier = drawBehind {
    val thick = 3.dp.toPx()
    val up = 6.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(0f, size.height - thick - up),
        size = Size(size.width, thick),
        cornerRadius = CornerRadius(thick / 2),
    )
}
