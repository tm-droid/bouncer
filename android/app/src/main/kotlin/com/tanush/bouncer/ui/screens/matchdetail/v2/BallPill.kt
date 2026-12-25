package com.tanush.bouncer.ui.screens.matchdetail.v2

/**
 * The over strip's glyph, in Cricbuzz's own notation, or null when the runs are unknown and nothing
 * else names the ball.
 *
 * `Wd` / `Wd3` / `N1` / `B1` / `L1` are exactly what Cricbuzz's `overSummary` writes, so an extra
 * that cost more than one reads as what it was worth. Flattening every wide to `WD` threw that
 * away, and a `5 wides` is a very different ball from a `wide`.
 *
 * The no-ball glyph counts the runs off the BAT, because the penalty is already implied by the `N`
 * — `N1` is a no-ball worth two. See [parseBallOutcome].
 */
internal fun ParsedBall.toBallString(): String? = when {
    isWicket -> "W"
    isSix -> "6"
    isFour -> "4"
    extra != null && runs != null -> extraGlyph(extra, runs)
    else -> plainGlyph()
}

/** A delivery with no server verdict: the prose's wide/no-ball guess, then the runs, then null. */
private fun ParsedBall.plainGlyph(): String? = when {
    isWide -> "Wd"
    isNoBall -> "Nb"
    runs == null -> null
    runs == 0 -> "."
    else -> runs.toString()
}

private fun extraGlyph(extra: BallExtra, runs: Int): String = when (extra) {
    BallExtra.WIDE -> if (runs <= 1) "Wd" else "Wd$runs"
    BallExtra.NOBALL -> if (runs <= 1) "Nb" else "N${runs - 1}"
    BallExtra.BYE -> "B$runs"
    BallExtra.LEGBYE -> "L$runs"
}
