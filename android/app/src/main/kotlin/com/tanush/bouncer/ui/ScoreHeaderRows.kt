package com.tanush.bouncer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.navigation.BouncerScreen
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The match screen's title, which opens the series' page. The board under it already names the sides. */
@Composable
internal fun MatchBarTitle(match: CricketMatch, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val openRoute = LocalOpenRoute.current
    val open = openRoute?.takeIf { match.seriesId.isNotBlank() }?.let { { it(seriesRoute(match.seriesId)) } }
    Text(
        text = matchBarTitle(match),
        style = BouncerThemeV2.typography.titleMedium,
        color = BouncerThemeV2.colors.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .then(if (open != null) Modifier.clickable(enabled, role = Role.Button, onClick = open) else Modifier)
            .heightIn(min = 48.dp)
            .wrapContentHeight(Alignment.CenterVertically)
            .semantics { heading() },
    )
}

/**
 * "1st Test" on a tour, where the badges already say which one; the league's name otherwise, because
 * "12th Match" says nothing.
 */
internal fun matchBarTitle(match: CricketMatch): String = when {
    TOUR_MATCH.containsMatchIn(match.matchDesc.trim()) -> match.matchDesc.trim()
    match.seriesName.isNotBlank() -> withoutSeason(match.seriesName)
    else -> match.matchDesc.ifBlank { match.matchType }
}

private val TOUR_MATCH = Regex("""^(?:\d+(?:st|nd|rd|th)|only)\s+(?:unofficial\s+)?(?:Test|ODI|T20I?)\b""", RegexOption.IGNORE_CASE)

internal fun seriesRoute(seriesId: String): String = BouncerScreen.SeriesDetail.createRoute(seriesId)

/** The team page route, or null for a side with no name. */
internal fun teamRoute(teamName: String): String? =
    teamName.takeIf { it.isNotBlank() }?.let { BouncerScreen.TeamDetail.createRoute(it) }
