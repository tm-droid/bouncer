package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.runtime.Immutable
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.utils.PlayerNameMatch

// The feed as the cards the Live and Commentary pages draw: which lines share a card, and what each
// card's heading can truthfully say. No Compose, so it is tested.

/** One line and its lazy-list key. */
@Immutable
internal data class FeedLineItem(val ball: ParsedBall, val key: String)

/** [over] counts completed overs, as ball labels do, and is null for a card of notes or of a ball-count format. */
@Immutable
internal data class FeedCard(
    val innings: Int?,
    val over: Int?,
    val lines: List<FeedLineItem>,
    val key: String,
    val startsInnings: Boolean,
)

/**
 * An over is a card. A note between overs ("Drinks break") joins the over it followed, above its balls, one
 * in the middle of an over ("Smith comes to the crease") stays between the balls it came between, and lines
 * with no over to belong to share one card. A filtered feed holds one ball of each over, so there a card is
 * an innings: a heading over one ball would read as a claim about the other five.
 */
internal fun feedCardsOf(feed: CommentaryFeed, byOver: Boolean): List<FeedCard> {
    val builder = FeedCardBuilder(byOver)
    feed.blocks.forEachIndexed { index, block -> builder.add(block, feed.keys[index]) }
    return builder.finish()
}

private class FeedCardBuilder(private val byOver: Boolean) {
    private val cards = mutableListOf<FeedCard>()
    private var lines = mutableListOf<FeedLineItem>()
    private var head: Pair<CommentaryBlock, CommentaryBlockKeys>? = null
    private var over: Int? = null
    private var starts = false

    fun add(block: CommentaryBlock, keys: CommentaryBlockKeys) {
        if (block.startsInnings || over != null) flush()
        if (byOver) reopenFor(block)
        if (head == null) starts = block.startsInnings
        if (head == null || byOver && block.overNumber != null) head = block to keys
        if (byOver) over = block.overNumber
        block.balls.forEachIndexed { i, ball -> lines += FeedLineItem(ball, keys.balls[i]) }
    }

    /** Only notes since the last card, and [block] is the rest of that card's over: they are one card. */
    private fun reopenFor(block: CommentaryBlock) {
        val last = cards.lastOrNull()?.takeIf { over == null && it.over != null } ?: return
        if (head == null || starts || last.over != block.overNumber || last.innings != block.innings) return
        cards.removeAt(cards.lastIndex)
        lines = (last.lines + lines).toMutableList()
        starts = last.startsInnings
    }

    fun finish(): List<FeedCard> {
        flush()
        return cards
    }

    private fun flush() {
        val (block, keys) = head ?: return
        cards += FeedCard(block.innings, over, lines, if (over != null) keys.over else "card_${lines.first().key}", starts)
        lines = mutableListOf()
        head = null
        over = null
    }
}

/**
 * [cards] of a match that is over, with what was said after the last ball (the interviews, the sign-off) in
 * a card of its own: it was no part of that over.
 */
internal fun withClosingNotes(cards: List<FeedCard>): List<FeedCard> {
    val last = cards.firstOrNull()?.takeIf { it.over != null } ?: return cards
    val notes = last.lines.takeWhile { it.ball.ballLabel == null }
    if (notes.isEmpty() || notes.size == last.lines.size) return cards
    val closing = FeedCard(last.innings, null, notes, "card_${notes.first().key}", startsInnings = false)
    return listOf(closing, last.copy(lines = last.lines.drop(notes.size))) + cards.drop(1)
}

/** What an over's heading says. A part nobody recorded is null and is left out. */
@Immutable
internal data class OverFacts(
    val bowler: String?,
    val runs: Int?,
    val wickets: Int,
    val maiden: Boolean,
    /** The over is still being bowled. */
    val soFar: Boolean,
    /** "50/2" when it ended. */
    val total: String?,
)

/**
 * [nowBowling] is the payload's bowler, who the card may not list yet. The newest over of a match
 * or an innings that is [finished] is short because it ended there, and nothing is still to come.
 */
internal fun overFactsOf(
    card: FeedCard,
    isNewest: Boolean,
    scorecard: Scorecard?,
    nowBowling: String?,
    finished: Boolean = false,
): OverFacts {
    val balls = card.lines.map { it.ball }.filter { it.ballLabel != null }
    val complete = isCompleteOver(balls)
    val soFar = isNewest && !complete && !finished
    val bowlers = scorecard?.innings?.getOrNull((card.innings ?: 0) - 1)?.bowlers.orEmpty().map { it.name }
    return OverFacts(
        // The crease card right above the over in progress names its bowler.
        bowler = if (soFar && !nowBowling.isNullOrBlank()) null else bowlerIn(balls, bowlers, nowBowling),
        runs = if (complete || isNewest) runsIn(balls) else null,
        wickets = balls.count { it.isWicket },
        maiden = isMaidenOver(balls),
        soFar = soFar,
        total = if (soFar) null else totalAfter(card, scorecard),
    )
}

/** What the over cost, or null when a ball of it is missing or was not understood. */
private fun runsIn(balls: List<ParsedBall>): Int? =
    if (startsAtFirstBall(balls) && balls.all { it.runs != null }) balls.sumOf { it.runs ?: 0 } else null

/** "50/2" at the end of [card]'s over, from the scorecard's own list of overs. */
private fun totalAfter(card: FeedCard, scorecard: Scorecard?): String? {
    val over = (card.over ?: return null) + 1
    val point = scorecard?.overs?.firstOrNull { it.innings == card.innings && it.over == over } ?: return null
    val score = point.score ?: return null
    return point.wickets?.takeIf { it < ALL_OUT }?.let { "$score/$it" } ?: "$score"
}

/** A feed joined partway through an over has not seen its first balls, so has no total for it. */
private fun startsAtFirstBall(balls: List<ParsedBall>): Boolean = balls.lastOrNull()?.ballLabel?.endsWith(".1") == true

/**
 * Who bowled [balls], from Cricbuzz's own "Zampa to Dixon, no run". Checked against the bowlers the card
 * names and [nowBowling], because a rewritten line can open the same way: "Goes to Dixon, who misses".
 */
internal fun bowlerIn(balls: List<ParsedBall>, bowlers: List<String>, nowBowling: String? = null): String? {
    val listed = bowlers.map(PlayerNameMatch::surnameOf)
    val now = nowBowling?.let(PlayerNameMatch::surnameOf)
    val said = balls.firstNotNullOfOrNull { ball ->
        BOWLER_TO.find(ball.ballText)?.groupValues?.get(1)
            ?.takeIf { name -> PlayerNameMatch.surnameOf(name).let { it.isNotEmpty() && (it in listed || it == now) } }
    } ?: return null
    // The card has not caught up with a bowler in their first over; the payload has.
    return fullNameIn(if (PlayerNameMatch.surnameOf(said) in listed) bowlers else listOfNotNull(nowBowling), said)
}

private val BOWLER_TO = Regex("""^(\p{Lu}[\p{L}.'’ -]{1,30}?) to \p{Lu}[\p{L}.'’ -]{1,30}?,""")
private const val ALL_OUT = 10
