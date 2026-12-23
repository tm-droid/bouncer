package com.tanush.bouncer.ui.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/**
 * The Glance building blocks the live widget draws: the refresh glyph, the recent-balls strip, the
 * batting pair and the current bowler.
 *
 * This file held fourteen more composables (tappable score areas, quick-action buttons, countdowns,
 * partnership, powerplay and DLS widgets...) and three action callbacks that no widget ever used.
 * They were deleted; build a new one from these and [WidgetTheme] when a widget needs it.
 */

// ===========================================
// ACTION CALLBACKS
// ===========================================

/**
 * Callback for refreshing widget data
 */
class RefreshWidgetCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        // The same refresh the periodic worker and a score push run: it rebuilds the snapshot and
        // redraws every widget (Glance, lock screen and RemoteViews). The RemoteViews-only
        // broadcast this sent before left both Glance widgets showing what they had.
        WidgetUpdateWorker.triggerImmediateUpdate(context)
    }
}

// ===========================================
// WIDGET REFRESH BUTTON
// ===========================================

/** A bare refresh glyph for a widget header row: no plate, so it fits a one-line header. */
@Composable
fun WidgetRefreshGlyph(modifier: GlanceModifier = GlanceModifier) {
    Text(
        text = "↻",
        modifier = modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clickable(actionRunCallback<RefreshWidgetCallback>()),
        style = TextStyle(fontSize = 16.sp, color = WidgetColorScheme.textSecondary),
    )
}

// ===========================================
// RECENT BALLS DISPLAY
// ===========================================

/**
 * Recent balls strip showing last 6 deliveries
 */
@Composable
fun RecentBallsStrip(
    modifier: GlanceModifier = GlanceModifier,
    balls: List<String>,
    maxBalls: Int = 6
) {
    Row(
        modifier = modifier
            .background(WidgetColorScheme.surfaceElevated)
            .cornerRadius(WidgetTheme.radiusSmall)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
    ) {
        val displayBalls = balls.takeLast(maxBalls)
        
        displayBalls.forEachIndexed { index, ball ->
            BallIndicator(ball = ball)
            if (index < displayBalls.size - 1) {
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
        }
        repeat(maxBalls - displayBalls.size) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            EmptyBallSlot()
        }
    }
}

/**
 * Individual ball indicator
 */
@Composable
fun BallIndicator(
    ball: String,
    size: androidx.compose.ui.unit.Dp = WidgetTheme.ballIndicatorSize
) {
    val (bgColor, textColor) = getBallColors(ball)
    
    Box(
        modifier = GlanceModifier
            .size(size)
            .background(bgColor)
            .cornerRadius(size / 2),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = formatBallText(ball),
            style = TextStyle(
                fontSize = (size.value * 0.5f).sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        )
    }
}

/**
 * Empty ball slot placeholder
 */
@Composable
private fun EmptyBallSlot(
    size: androidx.compose.ui.unit.Dp = WidgetTheme.ballIndicatorSize
) {
    Box(
        modifier = GlanceModifier
            .size(size)
            .background(WidgetColorScheme.surfaceHighest)
            .cornerRadius(size / 2)
    ) {}
}

/**
 * Get colors for ball type
 */
private fun getBallColors(ball: String): Pair<ColorProvider, ColorProvider> =
    when (ball.uppercase().trim()) {
        "W" -> WidgetColorScheme.wicket to ColorProvider(Color.White)
        "6" -> WidgetColorScheme.six to ColorProvider(Color.White)
        "4" -> WidgetColorScheme.four to ColorProvider(Color.White)
        "0", "•" -> WidgetColorScheme.dotBall to WidgetColorScheme.textTertiary
        "NB", "WD", "LB", "B" -> WidgetColorScheme.warning to ColorProvider(Color.Black)
        else -> WidgetColorScheme.surfaceHighest to WidgetColorScheme.textPrimary
    }

/**
 * Format ball text for display
 */
private fun formatBallText(ball: String): String =
    when (ball.uppercase().trim()) {
        "0" -> "•"
        "NB" -> "nb"
        "WD" -> "wd"
        "LB" -> "lb"
        else -> ball
    }

// ===========================================
// BATTING PAIR DISPLAY
// ===========================================

/**
 * Displays current batting pair with their scores
 */
@Composable
fun BattingPairWidget(
    modifier: GlanceModifier = GlanceModifier,
    striker: BatsmanInfo,
    nonStriker: BatsmanInfo
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WidgetColorScheme.surfaceElevated)
            .cornerRadius(WidgetTheme.radiusSmall)
            .padding(WidgetTheme.paddingSmall)
    ) {
        BatsmanRow(
            batsman = striker,
            isStriker = true
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        BatsmanRow(
            batsman = nonStriker,
            isStriker = false
        )
    }
}

@Composable
private fun BatsmanRow(
    batsman: BatsmanInfo,
    isStriker: Boolean
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        if (isStriker) {
            Text(
                text = "●",
                style = TextStyle(
                    fontSize = 8.sp,
                    color = WidgetColorScheme.success
                ),
                modifier = GlanceModifier.width(12.dp)
            )
        } else {
            Spacer(modifier = GlanceModifier.width(12.dp))
        }
        Text(
            text = batsman.name,
            style = WidgetTypography.bodySmall,
            modifier = GlanceModifier.defaultWeight()
        )
        Text(
            text = "${batsman.runs}",
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = WidgetColorScheme.textPrimary
            )
        )
        Text(
            text = "(${batsman.balls})",
            style = WidgetTypography.labelSmall,
            modifier = GlanceModifier.padding(start = 2.dp)
        )
    }
}

data class BatsmanInfo(
    val name: String,
    val runs: Int,
    val balls: Int,
    val fours: Int = 0,
    val sixes: Int = 0
)

// ===========================================
// CURRENT BOWLER DISPLAY
// ===========================================

/**
 * Displays current bowler with their figures
 */
@Composable
fun CurrentBowlerWidget(
    modifier: GlanceModifier = GlanceModifier,
    bowler: BowlerInfo
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(WidgetColorScheme.surfaceElevated)
            .cornerRadius(WidgetTheme.radiusSmall)
            .padding(horizontal = WidgetTheme.paddingSmall, vertical = 6.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = "⚾",
            style = TextStyle(fontSize = 12.sp),
            modifier = GlanceModifier.padding(end = 6.dp)
        )
        Text(
            text = bowler.name,
            style = WidgetTypography.bodySmall,
            modifier = GlanceModifier.defaultWeight()
        )
        Text(
            text = "${bowler.wickets}/${bowler.runs}",
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = WidgetColorScheme.textPrimary
            )
        )
        Text(
            text = " (${bowler.overs})",
            style = WidgetTypography.labelSmall
        )
    }
}

data class BowlerInfo(
    val name: String,
    val overs: String,
    val runs: Int,
    val wickets: Int,
    val maidens: Int = 0
)
