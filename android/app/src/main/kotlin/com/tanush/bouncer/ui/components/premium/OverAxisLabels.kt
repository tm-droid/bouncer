package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

private const val SHORT_INNINGS = 25
private const val SHORT_STEP = 5
private const val LONG_STEP = 10

/** The overs worth labelling on an axis [maxOvers] long: every five of a T20, every ten of an ODI. */
internal fun overTicks(maxOvers: Int): List<Int> {
    val step = if (maxOvers <= SHORT_INNINGS) SHORT_STEP else LONG_STEP
    return (0..maxOvers step step).toList()
}

/** [overTicks] under a chart whose plot spans over 0 to [maxOvers], each centred on its own over. */
@Composable
internal fun OverAxisLabels(maxOvers: Int, modifier: Modifier = Modifier) {
    val ticks = overTicks(maxOvers)
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            ticks.forEach { over ->
                Text(
                    text = over.toString(),
                    style = BouncerThemeV2.typography.numericSmall,
                    color = BouncerThemeV2.colors.textSecondary,
                )
            }
        },
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        layout(constraints.maxWidth, labels.maxOfOrNull { it.height } ?: 0) {
            labels.forEachIndexed { i, label ->
                val centre = constraints.maxWidth * ticks[i] / maxOvers.coerceAtLeast(1)
                label.place((centre - label.width / 2).coerceIn(0, (constraints.maxWidth - label.width).coerceAtLeast(0)), 0)
            }
        }
    }
}
