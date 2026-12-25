package com.tanush.bouncer.ui.components.v2

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The balls that earn a moment. Everything else is a score tick only. */
enum class BallEvent { Four, Six, Wicket }

/** One occurrence of an event; [id] changes for back-to-back sixes so the moment replays. */
data class EventMoment(val event: BallEvent, val id: Long)

/** "W" and "W+1" are wickets; "WD" is a wide. A boundary off a no-ball ("N4", "N6") is still one. */
fun ballEventOf(ball: String): BallEvent? {
    val b = ball.trim().uppercase()
    return when {
        b.contains("W") && !b.startsWith("WD") -> BallEvent.Wicket
        b == "6" || b == "N6" -> BallEvent.Six
        b == "4" || b == "N4" -> BallEvent.Four
        else -> null
    }
}

/** How long a moment has the board before the score comes back. */
internal const val MOMENT_MILLIS = 1600L

/**
 * A live ball's peak, on the board while the score stands aside: the umpire gives the signal and the word
 * stands beside him. Under reduced motion he is already holding it.
 */
@Composable
internal fun EventMomentV2(moment: EventMoment, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val still = signalMillis(moment.event)
    val millis = remember(moment.id) { Animatable(if (BouncerMotion.reducedMotionEnabled) still else 0f) }
    val arm = remember { Path() }
    LaunchedEffect(moment.id) {
        millis.animateTo(still, tween(still.toInt(), easing = LinearEasing))
    }
    // The header's live region already announces the new score; this is not read as well.
    Box(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.BottomCenter) {
        // As tall as the umpire, at the foot of the board: large text makes the board taller, not the two of them.
        Row(
            modifier = Modifier.heightIn(max = umpireSize(moment.event).height.dp).fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(WORD_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.width(umpireSize(moment.event).width.dp).fillMaxHeight()) {
                drawUmpire(moment.event, millis.value, arm, white = colors.onSurface, ground = colors.surface)
            }
            Text(
                text = stringResource(labelFor(moment.event)),
                style = BouncerThemeV2.typography.scoreHero,
                // The same at every text size: it is a picture here, and must fit beside the umpire.
                fontSize = with(LocalDensity.current) { WORD_SIZE.toSp() },
                color = if (moment.event == BallEvent.Wicket) colors.onSurface else colors.gold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = WORD_RISE),
            )
        }
    }
}

@StringRes
private fun labelFor(event: BallEvent): Int = when (event) {
    BallEvent.Four -> R.string.event_moment_four
    BallEvent.Six -> R.string.event_moment_six
    BallEvent.Wicket -> R.string.event_moment_wicket
}

private val WORD_SIZE = 50.dp
internal val WORD_GAP = 20.dp

/** Lifts the word from the umpire's middle to his face, which is the middle of the board. */
internal val WORD_RISE = 56.dp
