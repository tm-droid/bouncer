package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

// Placeholder shapes for loading states, each in the geometry of the card it stands in for. A flat fill and
// not a travelling highlight: these lists come from a disk cache that usually answers in a frame, so the
// sweep mostly played over data that was already there.

/** A line of text, or anything else that is not round, that is still to come. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, height: Dp = 16.dp) {
    Box(modifier.height(height).background(BouncerThemeV2.colors.shimmer, BouncerThemeV2.shapes.extraSmall))
}

/** A crest, a photo or a ball. */
@Composable
private fun ShimmerCircle(size: Dp) {
    Box(Modifier.size(size).background(BouncerThemeV2.colors.shimmer, CircleShape))
}

/** [LineRow]: something round, a title and a quieter line under it. */
@Composable
private fun ShimmerLineRow(circle: Dp) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerCircle(circle)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).height(LINE_ROW_TEXT)) {
            Spacer(Modifier.height(4.dp))
            ShimmerBox(Modifier.fillMaxWidth(TITLE_SHARE), height = 14.dp)
            Spacer(Modifier.height(10.dp))
            ShimmerBox(Modifier.fillMaxWidth(DETAIL_SHARE), height = 12.dp)
        }
    }
}

/** [StatRowV2]: a label and its value. */
@Composable
private fun ShimmerStatRow() {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = CARD_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBox(Modifier.width(96.dp), height = 14.dp)
        Spacer(Modifier.weight(1f))
        ShimmerBox(Modifier.width(56.dp), height = 14.dp)
    }
}

/** The commentary feed: a card of deliveries, a ball chip and its line. */
@Composable
fun ShimmerCommentaryList(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(CARD_GAP)) {
        BouncerCard(Modifier.fillMaxWidth()) {
            repeat(FEED_ROWS) { index ->
                ShimmerLineRow(circle = BALL_CHIP)
                if (index < FEED_ROWS - 1) CardHairline()
            }
        }
    }
}

/** A player's name block, for a black header: the photo, the name, and the side and role under it. */
@Composable
fun ShimmerPlayerHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = CARD_GAP + CARD_INSET, end = CARD_GAP + CARD_INSET, top = 4.dp, bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerCircle(HEADER_PHOTO)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            ShimmerBox(Modifier.fillMaxWidth(TITLE_SHARE), height = 24.dp)
            Spacer(Modifier.height(10.dp))
            ShimmerBox(Modifier.fillMaxWidth(DETAIL_SHARE), height = 14.dp)
        }
    }
}

/** A card of [rows] figures under a heading. */
@Composable
fun ShimmerStatGrid(modifier: Modifier = Modifier, rows: Int = 4) {
    BouncerCard(modifier.fillMaxWidth()) {
        Box(Modifier.heightIn(min = 52.dp).padding(horizontal = CARD_INSET), contentAlignment = Alignment.CenterStart) {
            ShimmerBox(Modifier.width(140.dp), height = 18.dp)
        }
        repeat(rows) { index ->
            ShimmerStatRow()
            if (index < rows - 1) CardHairline()
        }
    }
}

/** The rows of a points table or a scorecard, for the caller's own card. */
@Composable
fun ShimmerTableRows(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        repeat(FEED_ROWS) { index ->
            Row(
                modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = CARD_INSET),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerCircle(28.dp)
                Spacer(Modifier.width(12.dp))
                ShimmerBox(Modifier.weight(1f), height = 14.dp)
                Spacer(Modifier.width(40.dp))
                ShimmerBox(Modifier.width(72.dp), height = 14.dp)
            }
            if (index < FEED_ROWS - 1) CardHairline()
        }
    }
}

/** A card of [rows] two-line rows: results, reminders, alerts. */
@Composable
internal fun ShimmerRowsCard(modifier: Modifier = Modifier, rows: Int = 3) {
    BouncerCard(modifier.fillMaxWidth()) {
        repeat(rows) { index ->
            ShimmerLineRow(circle = LINE_CREST)
            if (index < rows - 1) CardHairline()
        }
    }
}

/** [MatchCardV2]: two crests and names with a score at the far end, and a line. */
@Composable
fun ShimmerMatchCard(modifier: Modifier = Modifier) {
    BouncerCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(CARD_INSET)) {
            repeat(2) {
                Row(modifier = Modifier.height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                    ShimmerCircle(24.dp)
                    Spacer(Modifier.width(10.dp))
                    ShimmerBox(modifier = Modifier.width(120.dp), height = 14.dp)
                    Spacer(Modifier.weight(1f))
                    ShimmerBox(modifier = Modifier.width(52.dp), height = 16.dp)
                }
            }
            Spacer(Modifier.height(BouncerThemeV2.spacing.sm))
            ShimmerBox(modifier = Modifier.fillMaxWidth(DETAIL_SHARE), height = 12.dp)
        }
    }
}

private const val FEED_ROWS = 6
private const val TITLE_SHARE = 0.7f
private const val DETAIL_SHARE = 0.45f
private val HEADER_PHOTO = 84.dp
private val LINE_ROW_TEXT = 43.dp
