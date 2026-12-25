package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.managers.TeamLogoManager
import com.tanush.bouncer.models.Series
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.RowArrow
import com.tanush.bouncer.ui.components.v2.ShimmerBox
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** One series as a row of the list's card: its badge, its name, and one line on where it stands. */
@Composable
internal fun SeriesRow(series: Series, status: SeriesStatus?, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesBadge(series.name)
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text(
                text = seriesTitle(series.name),
                style = BouncerThemeV2.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val counting = status is SeriesStatus.Live
            Text(
                text = status?.let { seriesStatusText(it) } ?: seriesDatesOf(series).ifBlank { seriesLabelOf(series) },
                style = BouncerThemeV2.typography.bodySmall,
                fontWeight = if (counting) FontWeight.ExtraBold else null,
                color = if (counting) colors.live else colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RowArrow()
    }
}

/**
 * Both crests for a tour, which is those two sides. A competition has its initials on grey: the app has no
 * competition logos, and one team's crest would say the series is theirs.
 */
@Composable
private fun SeriesBadge(seriesName: String) {
    val sides = remember(seriesName) {
        tourSidesOf(seriesName)?.takeIf { TeamLogoManager.getLogoUrl(it.first) != null && TeamLogoManager.getLogoUrl(it.second) != null }
    }
    Row(
        modifier = Modifier.width(BADGE_SLOT).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sides != null) {
            TeamCrest(teamName = sides.first, size = PAIR_CREST, bare = true)
            TeamCrest(teamName = sides.second, size = PAIR_CREST, bare = true)
        } else {
            SeriesInitials(remember(seriesName) { seriesInitials(seriesName) })
        }
    }
}

@Composable
private fun SeriesInitials(letters: String) {
    val colors = BouncerThemeV2.colors
    // Sized with the disc, not with the reader's font: at 2x three letters would run out of it.
    val size = with(LocalDensity.current) { 14.dp.toSp() }
    Box(
        modifier = Modifier.size(DISC).clip(CircleShape).background(colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letters,
            style = BouncerThemeV2.typography.labelMedium.copy(fontSize = size, lineHeight = size),
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

/** The list's card before its series arrive. */
@Composable
internal fun SeriesListSkeleton() {
    BouncerCard(modifier = Modifier.fillMaxWidth().padding(CARD_GAP)) {
        repeat(SKELETON_ROWS) { index ->
            Row(
                modifier = Modifier.padding(horizontal = CARD_INSET, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(BADGE_SLOT), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(DISC).clip(CircleShape).background(BouncerThemeV2.colors.shimmer))
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.8f), height = 16.dp)
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f), height = 13.dp)
                }
            }
            if (index < SKELETON_ROWS - 1) CardHairline()
        }
    }
}

private val ROW_HEIGHT = 52.dp
private val BADGE_SLOT = 58.dp
private val PAIR_CREST = 27.dp
private val DISC = 40.dp
private const val SKELETON_ROWS = 7
