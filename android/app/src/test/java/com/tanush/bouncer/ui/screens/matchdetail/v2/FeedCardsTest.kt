package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.data.remote.CommentaryEntry
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.TimelineEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which lines of the feed share a card, and what an over's heading may say. */
class FeedCardsTest {

    private var sort = 100_000.0

    private fun ball(label: String, runs: Int? = 0, innings: Int = 1, wicket: Boolean = false, text: String = "Zampa to Dixon, no run") =
        CommentaryEntry(
            text = text,
            event = if (wicket) TimelineEventType.WICKET else TimelineEventType.OTHER,
            ball = label,
            sortKey = sort--,
            runs = runs,
            innings = innings,
        )

    private fun note(text: String) =
        CommentaryEntry(text = text, event = TimelineEventType.OTHER, ball = null, sortKey = sort--, innings = 1)

    /** What the newest over's heading says of [entries]. */
    private fun newest(entries: List<CommentaryEntry>, nowBowling: String? = null, finished: Boolean = false) =
        overFactsOf(cards(entries).first(), isNewest = true, scorecard = null, nowBowling = nowBowling, finished = finished)

    private fun over(number: Int, runs: List<Int> = List(6) { 0 }, innings: Int = 1) =
        (6 downTo 1).map { ball("$number.$it", runs[it - 1], innings) }

    private fun cards(entries: List<CommentaryEntry>, filter: CommentaryFilter = CommentaryFilter.ALL) =
        buildCommentaryFeed(entries, filter).cards

    @Test
    fun `an over is a card, and a note joins the over it followed`() {
        val cards = cards(over(5) + note("Drinks are taken") + over(4))
        assertEquals(listOf(5, 4), cards.map { it.over })
        assertEquals(7, cards[1].lines.size)
        assertNull(cards[1].lines.first().ball.ballLabel)
    }

    @Test
    fun `a note in the middle of an over does not split it`() {
        val over = over(5)
        val cards = cards(over.take(2) + note("Smith comes to the crease") + over.drop(2) + over(4))
        assertEquals(listOf(5, 4), cards.map { it.over })
        assertEquals(listOf("5.6", "5.5", null, "5.4"), cards[0].lines.take(4).map { it.ball.ballLabel })
    }

    @Test
    fun `a wicket is told once`() {
        val echo = note("Zampa to Dixon, <b>THATS OUT!!</b> Bowled!!")
        val cards = cards(listOf(ball("5.2", wicket = true, text = "Zampa to Dixon, out Bowled!!"), echo, ball("5.1")))
        assertEquals(listOf("5.2", "5.1"), cards.single().lines.map { it.ball.ballLabel })
    }

    @Test
    fun `a new innings never shares a card with the last one`() {
        val cards = cards(over(0, innings = 2) + over(19, innings = 1))
        assertEquals(listOf(false, true), cards.map { it.startsInnings })
        assertEquals(listOf(2, 1), cards.map { it.innings })
    }

    @Test
    fun `every line is in exactly one card, under a key of its own`() {
        val entries = over(5) + note("Drinks are taken") + over(4) + note("Pitch report")
        val lines = cards(entries).flatMap { it.lines }
        assertEquals(entries.size, lines.size)
        assertEquals(lines.size, lines.map { it.key }.toSet().size)
    }

    @Test
    fun `a filtered feed is one card an innings, not one a ball`() {
        val entries = listOf(ball("3.2", innings = 2, wicket = true), ball("15.1", wicket = true), ball("7.4", wicket = true))
        assertEquals(listOf(1, 2), cards(entries, CommentaryFilter.WICKETS).map { it.lines.size })
    }

    @Test
    fun `the over in progress counts so far, and a finished one its total`() {
        val facts = newest(listOf(ball("4.2", 4), ball("4.1", 4)), nowBowling = "Adam Zampa")
        assertEquals("the card above names the bowler", OverFacts(null, 8, 0, maiden = false, soFar = true, total = null), facts)
        val done = overFactsOf(cards(over(3, listOf(1, 0, 4, 0, 0, 0))).first(), isNewest = false, scorecard = null, nowBowling = null)
        assertEquals(5, done.runs)
        assertNull("nobody on the card vouches for the name", done.bowler)
    }

    @Test
    fun `a match that ended in an over says its runs, and that nothing is still to come`() {
        val facts = newest(listOf(ball("14.2", 4), ball("14.1", 2)), finished = true)
        assertEquals(6, facts.runs)
        assertEquals(false, facts.soFar)
    }

    @Test
    fun `what was said after the last ball is no part of the last over`() {
        val cards = withClosingNotes(cards(listOf(note("Smith: we move on"), ball("14.2"), ball("14.1")) + over(13)))
        assertEquals(listOf(null, 14, 13), cards.map { it.over })
        assertEquals(listOf(1, 2, 6), cards.map { it.lines.size })
        assertEquals(cards.size, cards.map { it.key }.toSet().size)
        val plain = cards(over(13))
        assertEquals(plain, withClosingNotes(plain))
    }

    @Test
    fun `an over joined partway, or with an unknown ball, has no total`() {
        assertNull(newest(listOf(ball("4.4", 4), ball("4.3", 4))).runs)
        assertNull(newest(listOf(ball("4.2", null, text = "He works it away"), ball("4.1", 4))).runs)
    }

    @Test
    fun `a bowler is named only when the card lists them`() {
        fun balls(text: String) = listOf(ball("4.1", text = text).parseBall())
        assertEquals("Adam Zampa", bowlerIn(balls("Zampa to Dixon, no run"), listOf("Adam Zampa")))
        assertNull(bowlerIn(balls("Goes to Dixon, who misses"), listOf("Adam Zampa")))
    }

    @Test
    fun `a player has their whole name, from the card where the feed shortens it`() {
        assertEquals("MS Dhoni", fullNameOf("MS Dhoni (c & wk)"))
        val card = listOf("Abhishek Sharma", "Arshdeep Singh", "Rohit Sharma (c)")
        assertEquals("Arshdeep Singh", fullNameIn(card, "Singh"))
        assertEquals("Rohit Sharma", fullNameIn(card, "R Sharma"))
        assertEquals("two Sharmas are not guessed between", "Sharma", fullNameIn(card, "Sharma"))
        assertEquals("Naman Dhir", fullNameIn(card, "Naman Dhir"))
    }

    @Test
    fun `an innings' wickets are latest first, with the total each fell at`() {
        val innings = Innings(
            teamName = "Hurricanes", score = "50/2", overs = "4.4",
            batsmen = listOf("Matthew Wade", "Ben McDermott").map { BatsmanStats(it, "c and b Webster", "10", "8", "1", "0", "125") },
            bowlers = emptyList(),
            fallOfWickets = listOf(FallOfWicket("12", "1.2", "Matthew Wade", 1), FallOfWicket("48-2", "3.4", "McDermott", 2)),
            extras = "", total = "50/2",
        )
        val wickets = dismissalsIn(innings)
        assertEquals(listOf("48/2", "12/1"), wickets.map { it.total })
        assertEquals(listOf("3.4", "1.2"), wickets.map { it.overs })
        assertTrue(wickets.first().batter.name == "Ben McDermott")
    }

    @Test
    fun `how a batter was out is spelled in words`() {
        assertEquals("c and b Webster", howOutText("c & b  Webster"))
    }
}
