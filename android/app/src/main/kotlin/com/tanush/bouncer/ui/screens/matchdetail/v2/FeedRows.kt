package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.network.CricBuzzUrls
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.BallChip
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** One delivery: what it was worth over which ball it was, and the [words]. The ones that matter are bold. */
@Composable
internal fun BallLine(ball: ParsedBall, words: String, dismissal: Dismissal?, streaming: (() -> String)?) {
    var showMenu by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.commentary_line_actions)
    val typography = BouncerThemeV2.typography
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Long press only: with a click as well, TalkBack called every delivery a button that did nothing.
                .pointerInput(Unit) { detectTapGestures(onLongPress = { showMenu = true }) }
                .semantics {
                    onLongClick(label = menuLabel) {
                        showMenu = true
                        true
                    }
                }
                .padding(horizontal = CARD_INSET, vertical = 11.dp),
        ) {
            Column(Modifier.widthIn(min = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BallChip(ball.toBallString() ?: UNKNOWN_BALL_GLYPH)
                Text(
                    text = ball.ballLabel.orEmpty(),
                    style = typography.numericSmall.copy(fontSize = typography.labelSmall.fontSize, fontWeight = FontWeight.Normal),
                    color = BouncerThemeV2.colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(top = 5.dp)) {
                Text(
                    text = lineText(ball, words, streaming),
                    style = typography.bodyLarge,
                    fontWeight = if (ball.isWicket || ball.isSix || ball.isFour) FontWeight.ExtraBold else null,
                    color = BouncerThemeV2.colors.onSurface,
                )
                dismissal?.let { OutCard(it) }
            }
        }
        CommentaryLineMenu(expanded = showMenu, shareText = buildShareText(ball), onDismiss = { showMenu = false })
    }
}

/** The line, or as much of it as has been typed while it is the one arriving. */
@Composable
private fun lineText(ball: ParsedBall, words: String, streaming: (() -> String)?): AnnotatedString {
    val whole = remember(words) { parseBoldTags(words) }
    val typed = streaming?.invoke()?.takeIf { it.isNotBlank() } ?: return whole
    val line = remember(typed) { feedLineOf(typed) }
    // How far the typing has got, in the words as they will stay.
    return if (line.ball == ball.ballLabel) whole.subSequence(0, minOf(line.text.length, whole.length)) else whole
}

/** The batter a wicket sent back, under the line that says how. */
@Composable
private fun OutCard(out: Dismissal) {
    val batter = out.batter
    Row(
        modifier = Modifier
            .padding(top = 9.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BouncerThemeV2.colors.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PersonAvatar(batter.name, size = 40.dp, id = CricBuzzUrls.profileIdOf(batter.profileUrl))
        Column(Modifier.weight(1f)) {
            Text(
                text = fullNameOf(batter.name),
                style = BouncerThemeV2.typography.titleSmall,
                color = BouncerThemeV2.colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val boundaries = boundariesText(batter.fours, batter.sixes)
            if (boundaries.isNotEmpty()) QuietLine(boundaries)
        }
        RunsAndBalls(batter.runs, batter.balls)
    }
}

/** "2 fours, 4 sixes", leaving out whichever there were none of. */
@Composable
internal fun boundariesText(fours: String, sixes: String): String = listOfNotNull(
    fours.toIntOrNull()?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.feed_fours, it, it) },
    sixes.toIntOrNull()?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.feed_sixes, it, it) },
).joinToString(", ")

@Composable
private fun QuietLine(text: String) {
    Text(text, style = BouncerThemeV2.typography.bodySmall, color = BouncerThemeV2.colors.textSecondary)
}

/** A line about no delivery: a break in play, the weather, a review. */
@Composable
internal fun NoteLine(text: String) {
    Text(
        text = remember(text) { parseBoldTags(text) },
        style = BouncerThemeV2.typography.bodyLarge,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 11.dp),
    )
}

/**
 * A filter that matched nothing. It keeps its menu, which is the way back, and says "in this match" only
 * once the table has answered for the whole of it.
 */
@Composable
internal fun EmptyFeedCard(menu: @Composable () -> Unit, loading: Boolean, whole: Boolean) {
    BouncerCard(Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP).fillMaxWidth()) {
        FeedHeading(null, null, menu)
        CardHairline()
        NoteLine(
            stringResource(
                when {
                    loading -> R.string.commentary_loading_older
                    whole -> R.string.commentary_filter_none_subtitle
                    else -> R.string.feed_none_loaded
                },
            ),
        )
    }
}

/**
 * Fetches the next page back, on a tap rather than by scrolling: Appwrite bills per row returned, and a
 * page behind the first is 150 of them.
 */
@Composable
internal fun LoadOlderRow(isLoading: Boolean, onClick: () -> Unit) {
    Text(
        text = stringResource(if (isLoading) R.string.commentary_loading_older else R.string.commentary_load_older),
        style = BouncerThemeV2.typography.labelLarge,
        color = if (isLoading) BouncerThemeV2.colors.textSecondary else BouncerThemeV2.colors.primaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLoading, onClick = onClick).padding(vertical = 14.dp),
    )
}

@Composable
internal fun SourceCaption(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.labelMedium,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(horizontal = CARD_GAP + CARD_INSET, vertical = 8.dp),
    )
}
