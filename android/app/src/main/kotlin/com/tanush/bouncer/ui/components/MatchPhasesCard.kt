package com.tanush.bouncer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.MatchStatusType
import com.tanush.bouncer.ui.components.v2.StatusBadgeV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Match phase data
 */
data class MatchPhaseData(
    val phaseName: String,
    val overs: String,
    val team1Runs: Int?,
    val team1Wickets: Int?,
    val team2Runs: Int? = null,
    val team2Wickets: Int? = null,
    /** The second side has batted, if not in this phase: a missing figure is a gap, not "yet to bat". */
    val team2Batted: Boolean = false,
    val keyEvent: String? = null,
    val momentumShift: MomentumShift? = null,
    val isActive: Boolean = false
)

enum class MomentumShift {
    TEAM1_STRONG,
    TEAM2_STRONG,
    BALANCED
}

/**
 * The innings in phases (powerplay, middle, death) with which side had the better of each.
 *
 * Drawn on the V2 tokens. It was a legacy glass card whose inactive phases were white at 8% and
 * whose dots were white, both of which vanish on a light page, under an all-caps "MATCH PHASES".
 */
@Composable
fun MatchPhasesCard(
    phases: List<MatchPhaseData>,
    team1Name: String,
    team2Name: String,
    team1Color: Color,
    team2Color: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = BouncerThemeV2.spacing
    val sides = PhaseSides(team1Name, team2Name, team1Color, team2Color)
    BouncerCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(spacing.lg)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.match_phases_title),
                    style = BouncerThemeV2.typography.titleMedium,
                    color = BouncerThemeV2.colors.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    TeamIndicator(name = team1Name, color = team1Color)
                    TeamIndicator(name = team2Name, color = team2Color)
                }
            }
            Spacer(modifier = Modifier.height(spacing.lg))
            phases.forEachIndexed { index, phase ->
                PhaseRow(phase = phase, sides = sides, isLast = index == phases.lastIndex)
            }
            val tally = phaseTally(phases)
            if (tally.total > 0) {
                Spacer(modifier = Modifier.height(spacing.lg))
                MomentumSummary(tally = tally, sides = sides)
            }
        }
    }
}

/** The two sides as the card names and colours them. */
internal class PhaseSides(val team1Name: String, val team2Name: String, val team1Color: Color, val team2Color: Color)

@Composable
private fun TeamIndicator(name: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BouncerThemeV2.spacing.xs),
    ) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(
            text = name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = BouncerThemeV2.typography.labelMedium,
            color = BouncerThemeV2.colors.textSecondary,
        )
    }
}

@Composable
private fun phaseColor(phase: MatchPhaseData, sides: PhaseSides): Color = when (phase.momentumShift) {
    MomentumShift.TEAM1_STRONG -> sides.team1Color
    MomentumShift.TEAM2_STRONG -> sides.team2Color
    else -> BouncerThemeV2.colors.textSecondary
}

@Composable
private fun PhaseRow(phase: MatchPhaseData, sides: PhaseSides, isLast: Boolean) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val phaseColor = phaseColor(phase, sides)
    Row(modifier = Modifier.fillMaxWidth()) {
        PhaseMarker(isActive = phase.isActive, color = phaseColor, isLast = isLast)
        Surface(
            shape = BouncerThemeV2.shapes.medium,
            color = if (phase.isActive) phaseColor.copy(alpha = ACTIVE_FILL_ALPHA) else colors.surfaceVariant,
            border = BorderStroke(1.dp, if (phase.isActive) phaseColor.copy(alpha = ACTIVE_BORDER_ALPHA) else colors.divider),
            modifier = Modifier
                .weight(1f)
                .padding(start = spacing.sm, bottom = if (isLast) 0.dp else spacing.md),
        ) {
            Column(modifier = Modifier.padding(spacing.md)) {
                PhaseHeader(phase, sides)
                Spacer(modifier = Modifier.height(spacing.sm))
                PhaseScores(phase, sides)
                phase.keyEvent?.let { event ->
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Text(
                        text = event,
                        style = BouncerThemeV2.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                    )
                }
            }
        }
    }
}

/** The timeline's dot and the line to the next phase. No glow: motion and light report state only. */
@Composable
private fun PhaseMarker(isActive: Boolean, color: Color, isLast: Boolean) {
    val colors = BouncerThemeV2.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(MARKER_COLUMN)) {
        Surface(
            shape = CircleShape,
            color = if (isActive) color else colors.surfaceVariant,
            border = BorderStroke(2.dp, color),
            modifier = Modifier.size(if (isActive) 16.dp else 12.dp),
        ) {
            if (isActive) {
                Box(contentAlignment = Alignment.Center) {
                    Box(modifier = Modifier.size(6.dp).background(colors.surface, CircleShape))
                }
            }
        }
        if (!isLast) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(CONNECTOR_HEIGHT)
                    .background(color.copy(alpha = CONNECTOR_ALPHA)),
            )
        }
    }
}

@Composable
private fun PhaseHeader(phase: MatchPhaseData, sides: PhaseSides) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BouncerThemeV2.spacing.sm),
            ) {
                Text(text = phase.phaseName, style = typography.titleSmall, color = colors.onSurface)
                // Red is for live, and an active phase is the live one.
                if (phase.isActive) StatusBadgeV2(MatchStatusType.Live, label = stringResource(R.string.tab_live))
            }
            Text(
                text = stringResource(R.string.match_phase_overs, phase.overs),
                style = typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        phase.momentumShift?.let { MomentumIndicator(shift = it, sides = sides) }
    }
}

@Composable
private fun PhaseScores(phase: MatchPhaseData, sides: PhaseSides) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScoreBox(teamName = sides.team1Name, runs = phase.team1Runs, wickets = phase.team1Wickets, color = sides.team1Color)
        Text(text = stringResource(R.string.hero_vs), style = typography.bodySmall, color = colors.textSecondary)
        if (phase.team2Runs != null || phase.team2Batted) {
            ScoreBox(teamName = sides.team2Name, runs = phase.team2Runs, wickets = phase.team2Wickets, color = sides.team2Color)
        } else {
            Text(
                text = stringResource(R.string.match_yet_to_bat),
                style = typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ScoreBox(teamName: String, runs: Int?, wickets: Int?, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = teamName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = BouncerThemeV2.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = color,
        )
        Text(
            text = if (runs == null) "–" else "$runs/${wickets ?: 0}",
            style = BouncerThemeV2.typography.numeric,
            fontWeight = FontWeight.Bold,
            color = BouncerThemeV2.colors.onSurface,
        )
    }
}

@Composable
private fun MomentumIndicator(shift: MomentumShift, sides: PhaseSides) {
    val (icon, color) = when (shift) {
        MomentumShift.TEAM1_STRONG -> Icons.AutoMirrored.Filled.TrendingUp to sides.team1Color
        MomentumShift.TEAM2_STRONG -> Icons.AutoMirrored.Filled.TrendingUp to sides.team2Color
        MomentumShift.BALANCED -> Icons.Default.Balance to BouncerThemeV2.colors.textSecondary
    }
    Surface(shape = BouncerThemeV2.shapes.small, color = color.copy(alpha = INDICATOR_FILL_ALPHA)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.padding(4.dp).size(14.dp))
    }
}

private const val ACTIVE_FILL_ALPHA = 0.1f
private const val ACTIVE_BORDER_ALPHA = 0.5f
private const val CONNECTOR_ALPHA = 0.5f
private const val INDICATOR_FILL_ALPHA = 0.15f
private val MARKER_COLUMN = 40.dp
private val CONNECTOR_HEIGHT = 60.dp
