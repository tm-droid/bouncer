package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Label + value row of a card, with an optional hairline. Used in match info, stats, settings.
 *
 * Beside words the label is a fixed column and the value takes the rest, end-aligned and free to wrap: with
 * the label weighted, a long venue or a pair of umpires squeezed it to nothing. Beside a short value the label
 * has the room, so "Hundreds / fifties" stays on one line. Figures use tabular digits so a column lines up.
 */
@Composable
fun StatRowV2(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val shortValue = value.length <= SHORT_VALUE

    Column {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = CARD_INSET, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = typography.bodyMedium,
                color = colors.textSecondary,
                modifier = if (shortValue) Modifier.weight(1f) else Modifier.width(LABEL_WIDTH),
            )
            Spacer(Modifier.width(BouncerThemeV2.spacing.md))
            Text(
                text = value,
                style = if (isFigure(value)) typography.numeric else typography.bodyMedium,
                color = colors.onSurface,
                textAlign = TextAlign.End,
                modifier = if (shortValue) Modifier else Modifier.weight(1f),
            )
        }
        if (showDivider) CardHairline()
    }
}

/** "142", "34.50", "-0.21", "61%", "28°C" — a number with at most a short unit. */
internal fun isFigure(value: String): Boolean = FIGURE.matches(value.trim())

private val FIGURE = Regex("""[-+]?\d[\d,]*(\.\d+)?\s?(%|°C|km/h|\*)?""")
private val LABEL_WIDTH = 112.dp

/** Characters in the longest pair of figures: "1,204 / 215". */
private const val SHORT_VALUE = 12
