package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.ui.components.v2.glyphText

/**
 * Tells a ball that has just been bowled from one the reader has had already.
 *
 * The strip has two sources that write the same ball differently ("." and "0") and take turns being
 * behind, so a changed list is not a new ball: a four used to be marked again when the other source
 * respelled the over. What counts is getting further than the most of the match seen so far.
 */
internal class BallWatch {
    private var seen: OverStrip? = null
    private var settled = false

    /**
     * Whether [strip]'s last ball is new. Never while the screen is [loaded] only in part, or on the first
     * look after that: the sources arrive one by one, and what the second adds was bowled before the
     * match was opened.
     */
    fun isNewBall(strip: OverStrip?, loaded: Boolean): Boolean {
        val watching = settled && loaded
        settled = loaded
        if (strip == null || strip.balls.isEmpty()) return false
        val before = seen
        if (before == null || (before.overNumber == null) != (strip.overNumber == null)) {
            seen = strip
            return false
        }
        if (!isFurther(strip, before)) return false
        seen = strip
        return watching
    }
}

/** Whether [now] is a later point of the match than [seen]: a later innings or over, or more of the same one. */
internal fun isFurther(now: OverStrip, seen: OverStrip): Boolean {
    val inningsAhead = inningsBetween(seen, now)
    if (inningsAhead < 0) return false
    val over = now.overNumber
    val seenOver = seen.overNumber
    // The Hundred numbers no overs. A list that does not begin the way this one did is the next set.
    if (over == null || seenOver == null) return now.isLongerOrOther(seen)
    if (over == seenOver) return if (inningsAhead > 0) now.isLongerOrOther(seen) else now.balls.size > seen.balls.size
    // A source that lags is an over behind at the most, so a bigger drop is a new innings even when its
    // number came early, with the last over of the innings before.
    return over > seenOver || inningsAhead > 0 || seenOver - over > 1
}

/** None when either source does not say which innings it is. */
private fun inningsBetween(seen: OverStrip, now: OverStrip): Int =
    if (seen.innings == null || now.innings == null) 0 else now.innings - seen.innings

private fun OverStrip.isLongerOrOther(than: OverStrip): Boolean =
    balls.size > than.balls.size || balls.zip(than.balls).any { (a, b) -> !glyphText(a).equals(glyphText(b), ignoreCase = true) }
