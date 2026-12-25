package com.tanush.bouncer.ui.screens.matchdetail.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which changes to the over strip are a ball just bowled, and which are the same balls told again. */
class BallWatchTest {

    private fun over(number: Int?, vararg balls: String, innings: Int? = 1) =
        OverStrip(overNumber = number, balls = balls.toList(), innings = innings)

    /** A watch on a screen that has loaded, with [first] on it. */
    private fun watching(first: OverStrip) = BallWatch().apply { isNewBall(first, loaded = true) }

    private fun BallWatch.sees(strip: OverStrip) = isNewBall(strip, loaded = true)

    @Test
    fun `opening a match never replays its last ball`() {
        val watch = BallWatch()
        assertFalse(watch.isNewBall(null, loaded = false))
        assertFalse(watch.isNewBall(OverStrip(null, emptyList()), loaded = false))
        assertFalse(watch.isNewBall(over(20, "1", "6"), loaded = true))
    }

    @Test
    fun `a source that lands second adds nothing new`() {
        val watch = BallWatch()
        assertFalse(watch.isNewBall(over(12, "0", "1"), loaded = false))
        assertFalse(watch.isNewBall(over(12, ".", "1", "2", "6"), loaded = false))
        assertFalse(watch.isNewBall(over(12, ".", "1", "2", "6"), loaded = true))
        assertTrue(watch.sees(over(12, ".", "1", "2", "6", "4")))
    }

    @Test
    fun `the last source landing as loading ends is not a ball either`() {
        val watch = BallWatch()
        watch.isNewBall(over(12, "0", "1"), loaded = false)
        assertFalse(watch.isNewBall(over(12, ".", "1", "6"), loaded = true))
    }

    @Test
    fun `the same over respelled is not a new ball`() {
        val watch = watching(over(5, "."))
        assertTrue(watch.sees(over(5, ".", "4")))
        assertFalse(watch.sees(over(5, "0", "4")))
        assertFalse(watch.sees(over(5, ".", "4")))
    }

    @Test
    fun `a source that falls back a ball replays nothing, then or when it catches up`() {
        val watch = watching(over(5, "1", "W"))
        assertTrue(watch.sees(over(5, "1", "W", "0")))
        assertFalse(watch.sees(over(5, "1", "W")))
        assertFalse(watch.sees(over(5, "1", "W", "0")))
        assertTrue(watch.sees(over(5, "1", "W", "0", "6")))
    }

    @Test
    fun `a source that falls back into the over before replays nothing`() {
        val watch = watching(over(5, "1", "1", "1", "1", "1", "4"))
        assertTrue(watch.sees(over(6, "1")))
        assertFalse(watch.sees(over(5, "1", "1", "1", "1", "1", "4")))
        assertFalse(watch.sees(over(6, "1")))
    }

    @Test
    fun `two sixes running are two balls`() {
        val watch = watching(over(5, "1"))
        assertTrue(watch.sees(over(5, "1", "6")))
        assertTrue(watch.sees(over(5, "1", "6", "6")))
    }

    @Test
    fun `the first ball of a new over is new, though the over is shorter`() {
        val watch = watching(over(5, "1", "1", "1", "1", "1", "4"))
        assertTrue(watch.sees(over(6, "4")))
    }

    @Test
    fun `a new innings starts its overs again`() {
        val watch = watching(over(20, "1", "1", "W"))
        assertTrue(watch.sees(over(1, "4", innings = 2)))
        assertTrue(watch.sees(over(1, "4", "0", innings = 2)))
        assertFalse("the feed still on the innings before", watch.sees(over(20, "1", "1", "W")))
    }

    @Test
    fun `an innings number that comes before its first ball changes nothing`() {
        val watch = watching(over(20, "1", "1", "W"))
        assertFalse(watch.sees(over(20, "1", "1", "W", innings = 2)))
        assertTrue(watch.sees(over(1, "4", innings = 2)))
    }

    @Test
    fun `a match opened on the last innings' over with the new innings' number still sees the first ball`() {
        val watch = watching(over(20, "1", "1", "W", innings = 2))
        assertTrue(watch.sees(over(1, "4", innings = 2)))
    }

    @Test
    fun `an innings that ended in its first over is told apart from the next`() {
        assertTrue(isFurther(over(1, "4", innings = 2), over(1, "W", "W", "1")))
        assertFalse(isFurther(over(1, "W", "W", "1", innings = 2), over(1, "W", "W", "1")))
    }

    @Test
    fun `The Hundred numbers no overs, so a list that starts differently is the next set`() {
        val watch = watching(over(null, "0", "1", "4"))
        assertTrue(watch.sees(over(null, "0", "1", "4", "6")))
        assertFalse(watch.sees(over(null, "0", "1", "4")))
        assertTrue(watch.sees(over(null, "6")))
    }

    @Test
    fun `an over that gains its number is taken as it is`() {
        val watch = watching(over(null, "0", "1"))
        assertFalse(watch.sees(over(9, "0", "1", "4")))
        assertTrue(watch.sees(over(9, "0", "1", "4", "4")))
    }

    @Test
    fun `an empty strip is no ball and forgets nothing`() {
        val watch = watching(over(5, "1", "4"))
        assertFalse(watch.sees(over(5)))
        assertFalse(watch.sees(over(5, "1", "4")))
        assertEquals(true, watch.sees(over(5, "1", "4", "4")))
    }
}
