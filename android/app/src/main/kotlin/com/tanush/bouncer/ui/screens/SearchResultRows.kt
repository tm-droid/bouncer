package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.components.v2.RowArrow
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.formatEpochDateRange
import com.tanush.bouncer.utils.matchRanges
import java.util.Locale

/**
 * [text] with the parts that match [query] set in a heavier weight.
 *
 * Weight, not colour: gold is reserved for interactive affordances, and every name and number is
 * neutral ink. The rest of the title is Normal so the matched part reads against it.
 */
@Composable
internal fun rememberHighlighted(text: String, query: String): AnnotatedString =
    remember(text, query) {
        val ranges = matchRanges(text, query)
        buildAnnotatedString {
            append(text)
            ranges.forEach { addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), it.first, it.last + 1) }
        }
    }

@Composable
internal fun NoResultsMessage(
    query: String,
    suggestion: String?,
    onSuggestion: (String) -> Unit,
    onClear: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The same empty state the rest of the app uses, rather than two bare lines of text.
        EmptyStateV2(
            title = stringResource(R.string.state_search_empty_title, query.trim()),
            subtitle = stringResource(R.string.state_search_empty_cause),
            icon = Icons.Outlined.SearchOff,
            modifier = Modifier.padding(0.dp),
            onRetry = onClear,
            actionLabel = stringResource(R.string.state_clear_search),
        )
        if (suggestion != null) {
            Spacer(Modifier.height(spacing.md))
            Row(modifier = Modifier.clickable { onSuggestion(suggestion) }.padding(spacing.sm)) {
                Text(
                    stringResource(R.string.search_did_you_mean),
                    style = typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Text(
                    suggestion,
                    style = typography.bodyMedium,
                    color = colors.primaryText,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** The online player lookup's state, inline in the Players section so other results never hide it. */
@Composable
internal fun PlayerLookupRow(text: String) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    Text(
        text,
        style = typography.bodySmall,
        color = colors.textSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CARD_INSET, vertical = spacing.md),
    )
}

/** A recent or live suggestion. [onRemove] adds a trailing remove button (recents only). */
@Composable
internal fun SearchSuggestionRow(
    text: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .clickable(onClickLabel = stringResource(R.string.search_suggestion_click_label, text), onClick = onClick)
            .padding(start = CARD_INSET, end = if (onRemove == null) CARD_INSET else 0.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(spacing.md))
        Text(
            text,
            style = typography.bodyMedium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Default.Clear,
                    contentDescription = stringResource(R.string.cd_remove_recent, text),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** A team found: its league when the matches found with it say which, and a star when the reader follows it. */
@Composable
internal fun TeamSearchRow(teamName: String, acronym: String, logoUrl: String?, league: String?, onClick: () -> Unit) {
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    val followed = teamName in favourites
    LineRow(
        title = teamName,
        detail = league.orEmpty(),
        onClick = onClick,
        leading = {
            TeamCrest(
                teamName = teamName,
                logoUrl = logoUrl,
                size = CREST,
                acronym = acronym.ifBlank { null },
                bare = true,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        trailing = {
            if (followed) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = stringResource(R.string.match_following),
                    tint = BouncerThemeV2.colors.batting,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                RowArrow()
            }
        },
    )
}

@Composable
internal fun PlayerSearchRow(
    playerName: String,
    teamName: String,
    role: String,
    imageUrl: String?,
    query: String,
    onClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CARD_INSET, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(name = playerName, imageUrl = imageUrl, size = AVATAR)
        Spacer(Modifier.width(spacing.md))
        Column {
            Text(
                rememberHighlighted(playerName, query),
                style = typography.bodyLarge,
                color = colors.onSurface,
            )
            val subtitle = listOf(teamName, role).filter { it.isNotEmpty() }.joinToString(", ")
            if (subtitle.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (teamName.isNotEmpty()) {
                        TeamCrest(teamName = teamName, size = 14.dp, bare = true)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(subtitle, style = typography.bodySmall, color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
internal fun NewsSearchRow(
    title: String,
    source: String,
    query: String,
    onClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CARD_INSET, vertical = spacing.md),
    ) {
        Text(
            rememberHighlighted(title, query),
            style = typography.bodyMedium,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(source, style = typography.bodySmall, color = colors.textSecondary)
    }
}

@Composable
internal fun SeriesSearchRow(
    name: String,
    category: String,
    startDate: String,
    endDate: String,
    query: String,
    onClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = CARD_INSET, vertical = spacing.md),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            rememberHighlighted(name, query),
            style = typography.bodyMedium,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = remember(category, startDate, endDate) {
            // The category is stored as the enum's name ("INTERNATIONAL"), and Cricbuzz's dates as
            // epoch-millisecond strings.
            val kind = category.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            listOf(kind, formatEpochDateRange(startDate, endDate)).filter { it.isNotEmpty() }.joinToString(", ")
        }
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = typography.bodySmall, color = colors.textSecondary)
        }
    }
}

private val AVATAR = 40.dp
private val CREST = 36.dp
