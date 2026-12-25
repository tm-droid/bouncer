package com.tanush.bouncer.ui.components.v2

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.get
import com.tanush.bouncer.managers.baseSide
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a crest was drawn on: the picture's own background, when it has a solid one. */
internal sealed interface CrestGround {
    data object White : CrestGround
    data class Coloured(val color: Color) : CrestGround

    /** No background: the picture runs to its own edges, as a flag or a full-page logo does. */
    data object Edgeless : CrestGround
}

/**
 * Which crests come on a solid background, learned from round the picture's edge the first time each one is
 * drawn. Cricbuzz has no transparent crests: the Renegades' is white on a red rectangle, which on a round
 * plate was a red box in a white circle. Filling the disc with that red makes it the badge it was meant to be.
 *
 * Read and written on the main thread only.
 */
internal object CrestGrounds {
    private val known = HashMap<String, CrestGround?>()

    fun of(url: String?): CrestGround? = known[url]

    fun learn(url: String, drawable: Drawable): CrestGround? = known.getOrPut(url) {
        (drawable as? BitmapDrawable)?.bitmap
            ?.takeIf { it.config != Bitmap.Config.HARDWARE && it.width >= SMALLEST && it.height >= SMALLEST }
            ?.let { groundOf(edgeOf(it)) }
    }

    /** Pixels a little in from the edge, clear of what the scaling blurred: along the sides, top and bottom. */
    private fun edgeOf(bitmap: Bitmap): List<Int> {
        val xs = STEPS.map { (it * (bitmap.width - 1)).roundToInt() }
        val ys = STEPS.map { (it * (bitmap.height - 1)).roundToInt() }
        return ys.flatMap { y -> listOf(bitmap[xs.first(), y], bitmap[xs.last(), y]) } +
            xs.flatMap { x -> listOf(bitmap[x, ys.first()], bitmap[x, ys.last()]) }
    }

    private const val SMALLEST = 16
    private val STEPS = listOf(0.05f, 0.35f, 0.65f, 0.95f)
}

/** What pixels from round the [edge] (ARGB) say of the picture, or null when any of it is see-through. */
internal fun groundOf(edge: List<Int>): CrestGround? {
    val first = edge.firstOrNull() ?: return null
    return when {
        edge.any { it ushr ALPHA_SHIFT != OPAQUE } -> null
        !edge.all { alike(it, first) } -> CrestGround.Edgeless
        channels(first).all { it >= NEAR_WHITE } -> CrestGround.White
        else -> CrestGround.Coloured(Color(first))
    }
}

/**
 * Whether [teamName]'s picture, when it runs to its edges, is a flag: cut round it is still that flag, where
 * a franchise's logo would lose its lettering.
 */
internal fun isCountrySide(teamName: String): Boolean = baseSide(teamName) in COUNTRIES

/** Every country as a team name is written, with the names Cricbuzz uses that the locale data does not. */
private val COUNTRIES: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
    val listed = Locale.getISOCountries().map { Locale.Builder().setRegion(it).build().getDisplayCountry(Locale.ENGLISH) }
    (listed + OTHER_NAMES).mapTo(HashSet(), ::baseSide)
}

private val OTHER_NAMES = listOf(
    "Czech Republic", "Turkey", "Ivory Coast", "Swaziland", "USA", "United States of America", "UAE",
    "St Helena", "Saint Helena", "Myanmar", "Turks and Caicos Island",
)

private fun alike(a: Int, b: Int): Boolean = channels(a).zip(channels(b)).all { (x, y) -> abs(x - y) <= JPEG_NOISE }

private fun channels(argb: Int): List<Int> = listOf(argb shr RED_SHIFT and OPAQUE, argb shr GREEN_SHIFT and OPAQUE, argb and OPAQUE)

private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val OPAQUE = 0xFF
private const val NEAR_WHITE = 0xF0
private const val JPEG_NOISE = 24
