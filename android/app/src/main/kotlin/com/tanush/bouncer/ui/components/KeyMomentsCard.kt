package com.tanush.bouncer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.TitledCard
import com.tanush.bouncer.ui.theme.v2.BouncerColorsV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.displayOvers
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One over in which the win probability moved for a reason the history can name.
 *
 * Every field is read off the probability series. The card used to carry an "impact" score out of
 * ten that was twice the probability change, dressed as analysis; the change itself, in percentage
 * points, is the real figure and is labelled as what it is.
 */
data class HighlightMoment(
    val overNumber: Float,
    val title: String,
    val type: KeyMomentType,
    /** The first side's win probability after this over, 0 to 1. */
    val team1Probability: Float,
    /** How far that probability moved since the reading before, in percentage points; null for the first reading. */
    val swingPoints: Int?,
    /** Which innings, and the over within it, for the label; [overNumber] runs on across the match. */
    val innings: Int? = null,
    val inningsOver: Float? = null,
)

/** What kind of moment, for the marker's colour. Colour comes from the theme, never from here. */
enum class KeyMomentType { WICKET, BIG_OVER, SIX, FOUR, MILESTONE, OTHER }

/** The moments in reading order: the largest swing first, a moment with no earlier reading last. */
internal fun orderedKeyMoments(moments: List<HighlightMoment>): List<HighlightMoment> =
    moments.sortedWith(compareByDescending<HighlightMoment> { it.swingPoints?.let(::abs) ?: -1 }.thenBy { it.overNumber })

/** Percentage points between two readings of the first side's probability (each 0 to 1). */
internal fun swingPointsBetween(previous: Float, current: Float): Int = ((current - previous) * PERCENT).roundToInt()

/** "13" for a whole over, "12.3" for a reading taken mid-over, as a scoreboard writes them. */
internal fun overLabel(over: Float): String {
    val whole = over.roundToInt()
    return if (abs(over - whole) < OVER_EPSILON) whole.toString() else displayOvers(over.toString())
}

/** "Innings 2, over 12" where the reading knows its innings; it read "Over 32" there. */
@Composable
internal fun matchOverText(over: Float, innings: Int?, inningsOver: Float?): String =
    if (innings != null && inningsOver != null) {
        stringResource(R.string.winprob_innings_over_label, innings, overLabel(inningsOver))
    } else {
        stringResource(R.string.winprob_over_label, overLabel(over.toInt().toFloat()))
    }

/**
 * The moments that moved the win probability, on a timeline of the match and as a list.
 *
 * It was a near-black slab in both themes with the legacy text ink on it (dark on near-black in
 * light mode), a "View all" button that did nothing, rows announced to TalkBack as buttons with no
 * action, and the invented impact score. Rows are plain text now; "Show all" really expands.
 */
@Composable
fun HighlightMomentsCard(
    moments: List<HighlightMoment>,
    team1Name: String,
    modifier: Modifier = Modifier,
) {
    val spacing = BouncerThemeV2.spacing
    val ordered = remember(moments) { orderedKeyMoments(moments) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) ordered else ordered.take(COLLAPSED_ROWS)

    TitledCard(stringResource(R.string.overview_key_moments), modifier) {
        MomentsTimeline(moments, Modifier.padding(start = CARD_INSET, end = CARD_INSET, bottom = spacing.md))
        shown.forEach { moment ->
            CardHairline()
            MomentRow(moment, team1Name)
        }
        if (ordered.size > COLLAPSED_ROWS) {
            CardHairline()
            ShowAllRow(expanded = expanded, total = ordered.size, onToggle = { expanded = !expanded })
        }
    }
}

/** Decorative: the rows under it say the same thing in words. */
@Composable
private fun MomentsTimeline(moments: List<HighlightMoment>, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val last = moments.maxByOrNull { it.overNumber }
    val maxOver = last?.overNumber?.takeIf { it > 0f } ?: 1f
    val axis = colors.divider
    val markers = moments.map { it.overNumber / maxOver to momentColor(colors, it.type) }
    Column(modifier = modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Canvas(modifier = Modifier.fillMaxWidth().height(TIMELINE_HEIGHT)) {
            val y = size.height / 2
            drawLine(axis, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            val radius = MARKER_RADIUS.toPx()
            markers.forEach { (fraction, color) ->
                val x = (fraction * size.width).coerceIn(radius, size.width - radius)
                drawCircle(color = color, radius = radius, center = Offset(x, y))
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(text = "0", style = typography.numericSmall, color = colors.textSecondary)
            Spacer(Modifier.weight(1f))
            Text(text = stringResource(R.string.moments_overs), style = typography.labelSmall, color = colors.textSecondary)
            Spacer(Modifier.weight(1f))
            Text(
                text = matchOverText(maxOver, last?.innings, last?.inningsOver),
                style = typography.numericSmall,
                color = colors.textSecondary,
            )
        }
    }
}

/** A fact, not a control: merged so TalkBack reads it once, and not announced as a button. */
@Composable
private fun MomentRow(moment: HighlightMoment, team1Name: String) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    val percent = (moment.team1Probability.coerceIn(0f, 1f) * PERCENT).roundToInt()
    val swing = moment.swingPoints
    val large = isLargeFont()
    val detail = if (swing != null) {
        pluralStringResource(R.plurals.key_moment_probability_swing, abs(swing), team1Name, percent, swing)
    } else {
        stringResource(R.string.key_moment_probability, team1Name, percent)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(MARKER_RADIUS * 2).clip(CircleShape).background(momentColor(colors, moment.type)))
        Spacer(Modifier.width(spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = moment.title,
                style = typography.titleSmall,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = detail, style = typography.bodySmall, color = colors.textSecondary)
            if (large) MomentOver(moment)
        }
        if (!large) {
            Spacer(Modifier.width(spacing.sm))
            MomentOver(moment)
        }
    }
}

/** Beside the moment, or under it when a large font needs the whole row for the words. */
@Composable
private fun MomentOver(moment: HighlightMoment) = Text(
    text = matchOverText(moment.overNumber, moment.innings, moment.inningsOver),
    style = BouncerThemeV2.typography.numericSmall,
    color = BouncerThemeV2.colors.textSecondary,
)

@Composable
private fun ShowAllRow(expanded: Boolean, total: Int, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (expanded) {
                stringResource(R.string.key_moments_show_fewer)
            } else {
                stringResource(R.string.key_moments_show_all, total)
            },
            style = BouncerThemeV2.typography.labelLarge,
            color = BouncerThemeV2.colors.primaryText,
        )
    }
}

private fun momentColor(colors: BouncerColorsV2, type: KeyMomentType): Color = when (type) {
    KeyMomentType.WICKET -> colors.cricket.wicket
    KeyMomentType.BIG_OVER, KeyMomentType.SIX -> colors.cricket.six
    KeyMomentType.MILESTONE -> colors.cricket.milestone
    // Green on this screen is a win, and nothing else.
    KeyMomentType.FOUR, KeyMomentType.OTHER -> colors.textSecondary
}

private const val PERCENT = 100f
private const val OVER_EPSILON = 0.001f
private const val COLLAPSED_ROWS = 5
private val TIMELINE_HEIGHT = 24.dp
private val MARKER_RADIUS = 5.dp
