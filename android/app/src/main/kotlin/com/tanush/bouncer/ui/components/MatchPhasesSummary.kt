package com.tanush.bouncer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** How many phases each side won, and who won more; null leader when level. */
internal data class PhaseTally(val team1: Int, val team2: Int, val balanced: Int) {
    val total: Int = team1 + team2 + balanced
    val leader: MomentumShift? = when {
        team1 > team2 -> MomentumShift.TEAM1_STRONG
        team2 > team1 -> MomentumShift.TEAM2_STRONG
        else -> null
    }
}

/** Finished phases only: nobody has won the one still being played. */
internal fun phaseTally(phases: List<MatchPhaseData>): PhaseTally {
    val shifts = phases.filterNot { it.isActive }.map { it.momentumShift }
    return PhaseTally(
        team1 = shifts.count { it == MomentumShift.TEAM1_STRONG },
        team2 = shifts.count { it == MomentumShift.TEAM2_STRONG },
        balanced = shifts.count { it == MomentumShift.BALANCED },
    )
}

@Composable
internal fun MomentumSummary(tally: PhaseTally, sides: PhaseSides) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    Surface(shape = BouncerThemeV2.shapes.medium, color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(spacing.md)) {
            Text(
                text = stringResource(R.string.match_momentum_summary),
                style = BouncerThemeV2.typography.labelLarge,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = spacing.sm),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(BouncerThemeV2.shapes.extraSmall),
            ) {
                TallySegment(tally.team1, sides.team1Color)
                TallySegment(tally.balanced, colors.border)
                TallySegment(tally.team2, sides.team2Color)
            }
            Spacer(modifier = Modifier.height(spacing.sm))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TallyCount(tally.team1, sides.team1Name, sides.team1Color)
                TallyCount(tally.balanced, stringResource(R.string.match_balanced), colors.textSecondary)
                TallyCount(tally.team2, sides.team2Name, sides.team2Color)
            }
            val leader = when (tally.leader) {
                MomentumShift.TEAM1_STRONG -> sides.team1Name
                MomentumShift.TEAM2_STRONG -> sides.team2Name
                else -> null
            }
            if (leader != null) {
                Spacer(modifier = Modifier.height(spacing.sm))
                Text(
                    text = stringResource(R.string.match_phases_leader, leader),
                    style = BouncerThemeV2.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

/** Compose rejects a zero weight, so a side with no phases draws no segment. */
@Composable
private fun RowScope.TallySegment(count: Int, color: Color) {
    if (count > 0) Box(modifier = Modifier.fillMaxHeight().weight(count.toFloat()).background(color))
}

@Composable
private fun TallyCount(count: Int, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = BouncerThemeV2.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(text = label, style = BouncerThemeV2.typography.bodySmall, color = BouncerThemeV2.colors.textSecondary)
    }
}
