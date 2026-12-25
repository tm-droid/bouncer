package com.tanush.bouncer.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.BouncerMotion

/**
 * How far the ball has gone from the middle of the page to its corner, 0 to 1, with the pager at
 * [position]: in the middle on the first and last pages, in the corner on every page between.
 */
internal fun eclipseTravel(position: Float, lastPage: Int): Float =
    minOf(position, lastPage - position, 1f).coerceAtLeast(0f)

/** Where the top of the words is on the two pages that show the mark large, in pixels from the top of the stage. */
@Stable
internal class MarkRoom {
    var welcome by mutableFloatStateOf(Float.POSITIVE_INFINITY)
    var ready by mutableFloatStateOf(Float.POSITIVE_INFINITY)
}

/** How large the mark is on an open page, and how far down its middle. */
internal data class MarkPlace(val size: Float, val middle: Float)

/**
 * The mark at [size] with its middle at [middle], unless that would touch [foot], where the words begin:
 * then it moves up, no higher than [top], and once that is not enough it is drawn smaller. With less room
 * than [least] there is none.
 */
internal fun markAbove(foot: Float, top: Float, size: Float, middle: Float, least: Float): MarkPlace {
    val fits = minOf(size, foot - top)
    return if (fits < least) MarkPlace(0f, middle) else MarkPlace(fits, minOf(middle, foot - fits * HALF))
}

/**
 * The app's mark on the black every page shares. It carries on from the splash: large in the middle
 * to begin with, moving up to the corner under the reader's own swipe to make room, and back for the
 * last page. Drawn at its large size and scaled down, so no page draws it again.
 */
@Composable
internal fun OnboardingEclipse(pager: PagerState, room: MarkRoom, visible: Boolean, modifier: Modifier = Modifier) {
    val light = rememberSunrise()
    val density = LocalDensity.current
    val topInset = WindowInsets.safeDrawing.getTop(density).toFloat()
    val towardEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val mark = markSize(maxWidth, maxHeight)
        val stage = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
        val path = MarkPath(stage, topInset, mark, if (maxHeight < SHORT_SCREEN) SHORT_SPOTS else TALL_SPOTS, density)
        Box(
            Modifier.requiredSize(mark / MARK_SHARE).graphicsLayer {
                val position = pager.currentPage + pager.currentPageOffsetFraction
                val travel = eclipseTravel(position, pager.pageCount - 1)
                val place = path.openAbove(if (position < 1f) room.welcome else room.ready)
                val at = lerp(path.open(place), path.corner, travel)
                translationX = at.x * towardEnd
                translationY = at.y
                scaleX = lerp(place.size / path.size, path.cornerScale, travel)
                scaleY = scaleX
                alpha = if (visible) 1f else 0f
            },
        ) {
            Mark(light)
        }
    }
}

/** Where the mark goes on this [stage], in pixels from its middle, toward the end of the line and down. */
private class MarkPath(private val stage: Size, topInset: Float, mark: Dp, private val spots: MarkSpots, density: Density) {
    val size = with(density) { mark.toPx() }
    val cornerScale = spots.cornerMark / mark
    val corner = with(density) {
        Offset(stage.width * HALF - CORNER_IN.toPx(), topInset + spots.cornerDown.toPx() - stage.height * HALF)
    }
    private val gap = with(density) { MARK_GAP.toPx() }
    private val least = with(density) { LEAST_MARK.toPx() }
    private val top = topInset + gap

    /** Clear of words that begin at [words], or beside them where the mark stands aside. */
    fun openAbove(words: Float): MarkPlace {
        val foot = if (spots.aside > 0f) Float.POSITIVE_INFINITY else words - gap
        return markAbove(foot, top, size, stage.height * spots.middle, least)
    }

    fun open(place: MarkPlace) = Offset(stage.width * spots.aside, place.middle - stage.height * HALF)
}

/** The icon's two layers, with the sun as bright as [light]. */
@Composable
private fun BoxScope.Mark(light: Animatable<Float, *>) {
    Image(
        painterResource(R.drawable.ic_launcher_background),
        contentDescription = null,
        modifier = Modifier.matchParentSize().graphicsLayer { alpha = light.value },
    )
    Image(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.matchParentSize(),
    )
}

private fun markSize(width: Dp, height: Dp): Dp =
    if (height < SHORT_SCREEN) height * SHORT_MARK else min(width * MARK_OF_WIDTH, height * MARK_OF_HEIGHT)

/** The sun coming up behind the ball, once: 0 to 1. Up already when the page comes back, or with less motion. */
@Composable
private fun rememberSunrise(): Animatable<Float, *> {
    var risen by rememberSaveable { mutableStateOf(BouncerMotion.reducedMotionEnabled) }
    val light = remember { Animatable(if (risen) 1f else 0f) }
    LaunchedEffect(Unit) {
        light.animateTo(1f, tween(SUNRISE_MILLIS, easing = FastOutSlowInEasing))
        risen = true
    }
    return light
}

/** A phone on its side, where the ball stands beside the words and not over them. */
internal val SHORT_SCREEN = 480.dp

private const val SUNRISE_MILLIS = 900
private const val HALF = 0.5f

/** The ball and its rim across the 108 unit icon canvas. */
private const val MARK_SHARE = 0.488f
private const val MARK_OF_WIDTH = 0.62f
private const val MARK_OF_HEIGHT = 0.32f
private const val SHORT_MARK = 0.5f
private val CORNER_IN = 58.dp

/** Kept clear between the mark and the words, and between it and the status bar. */
private val MARK_GAP = 16.dp
private val LEAST_MARK = 48.dp

/** Where the mark opens, aside from the stage's middle and down from its top as shares of it, and its corner. */
private class MarkSpots(val aside: Float, val middle: Float, val cornerMark: Dp, val cornerDown: Dp)

private val TALL_SPOTS = MarkSpots(aside = 0f, middle = 0.34f, cornerMark = 76.dp, cornerDown = 56.dp)
private val SHORT_SPOTS = MarkSpots(aside = 0.24f, middle = 0.5f, cornerMark = 42.dp, cornerDown = 31.dp)
