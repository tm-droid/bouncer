package com.tanush.bouncer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * The moment a batter reaches a milestone, as a two-line banner over the bottom of match detail.
 *
 * ## What this replaced
 *
 * A 488-line full-bleed celebration: a `Canvas` drawing twelve rotating sunburst rays behind the
 * score, three concurrent `infiniteRepeatable` loops (sparkle rotation, pulse, gold glow), the
 * milestone name announced by emoji (🎯 💯 🏆 👑 🔥) at 32sp, gold star glyphs flanking a giant
 * score, a "RUN COMPOSITION" stacked bar, and a per-milestone colour scheme that repainted the
 * whole panel. With no height constraint it grew to fill nearly the entire screen and covered the
 * match the instant it was opened — the celebration hid the thing being celebrated.
 *
 * A milestone is worth marking. It is not worth a screen. Cricbuzz and Cricinfo both mark a fifty
 * with a single line of text, and that is the right size for something that appears unbidden and
 * dismisses itself after [MILESTONE_BANNER_MS].
 */

data class BatsmanMilestoneInfo(
    val playerName: String,
    val teamName: String,
    val playerImageUrl: String? = null,
    val currentRuns: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val strikeRate: Float,
    val milestone: MilestoneType,
    val isNewMilestone: Boolean = false,
    val careerHighScore: Int? = null,
    val matchesWithMilestone: Int = 0
)

/**
 * Milestones are named in words, not emoji. An emoji is not a label — it renders differently on
 * every platform, reads as nothing to a screen reader, and is the single most common tell of
 * generated UI.
 */
enum class MilestoneType(val displayName: String, val runs: Int) {
    FIFTY("Half century", 50),
    HUNDRED("Century", 100),
    DOUBLE_HUNDRED("Double century", 200),
    TRIPLE_HUNDRED("Triple century", 300),
    QUADRUPLE_HUNDRED("Quadruple century", 400),
}

@Composable
fun BatsmanMilestoneCard(
    milestoneInfo: BatsmanMilestoneInfo,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    val quiet = colors.surface.copy(alpha = QUIET_ALPHA)

    val spoken = stringResource(
        R.string.milestone_spoken,
        milestoneInfo.milestone.displayName,
        milestoneInfo.playerName,
        milestoneInfo.currentRuns,
        milestoneInfo.balls,
    )

    // Inverted, like any passing message: a card the colour of the cards under it read as one more of them.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.onSurface, BouncerThemeV2.shapes.large)
            .padding(horizontal = CARD_INSET, vertical = spacing.md)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(milestoneInfo.milestone.displayName, style = typography.bodySmall, color = quiet)
            Text(
                text = milestoneInfo.playerName,
                style = typography.titleMedium,
                color = colors.surface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${milestoneInfo.currentRuns} (${milestoneInfo.balls})",
                style = typography.scoreMedium,
                color = colors.surface,
            )
            Text(
                text = pluralStringResource(R.plurals.people_fours, milestoneInfo.fours, milestoneInfo.fours.toString()) + ", " +
                    pluralStringResource(R.plurals.people_sixes, milestoneInfo.sixes, milestoneInfo.sixes.toString()),
                style = typography.bodySmall,
                color = quiet,
            )
        }
    }
}

private const val QUIET_ALPHA = 0.75f
