package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.runtime.Immutable
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.PlayerImageRegistry
import com.tanush.bouncer.ui.components.premium.indexOfPlayer
import com.tanush.bouncer.utils.PlayerNameMatch

// Who was out, when and how, and the whole names the feed calls them by. No Compose, so it is tested.

/** "Kusal Mendis" for "Kusal Mendis (c & wk)". A surname alone never says which Sharma or Singh. */
internal fun fullNameOf(name: String): String = PlayerImageRegistry.withoutRoleTags(name)

/** The whole name a card's [names] have for [said], which the live feed can shorten; [said] when they have none. */
internal fun fullNameIn(names: List<String>, said: String): String =
    fullNameOf(names.getOrNull(indexOfPlayer(names, said)) ?: said)

/** One batter out: their innings, the side's total as they went, and the ball that did it. */
@Immutable
internal data class Dismissal(val batter: BatsmanStats, val total: String, val overs: String)

/** An innings' wickets, latest first. A fall of wicket whose batter the card does not name is left out. */
internal fun dismissalsIn(innings: Innings): List<Dismissal> {
    val ordered = innings.fallOfWickets.sortedBy { LEADING_NUMBER.find(it.overs)?.value?.toDoubleOrNull() ?: 0.0 }
    return ordered.mapIndexedNotNull { index, fall ->
        val batter = batterOf(fall, innings.batsmen) ?: return@mapIndexedNotNull null
        val runs = LEADING_NUMBER.find(fall.score)?.value ?: return@mapIndexedNotNull null
        val down = fall.number.takeIf { it > 0 } ?: (index + 1)
        Dismissal(batter, "$runs/$down", LEADING_NUMBER.find(fall.overs)?.value.orEmpty())
    }.asReversed()
}

private fun batterOf(fall: FallOfWicket, batsmen: List<BatsmanStats>): BatsmanStats? =
    batsmen.firstOrNull { it.name.equals(fall.batsman, ignoreCase = true) }
        ?: batsmen.filter { PlayerNameMatch.surnameOf(it.name) == PlayerNameMatch.surnameOf(fall.batsman) }.singleOrNull()

/** Who was out to [ball], when the card has caught up with it. */
internal fun dismissalOn(ball: ParsedBall, scorecard: Scorecard?): Dismissal? {
    if (!ball.isWicket || ball.ballLabel == null) return null
    val innings = scorecard?.innings?.getOrNull((ball.innings ?: return null) - 1) ?: return null
    return dismissalsIn(innings).singleOrNull { it.overs == ball.ballLabel }
}

/** "c and b Webster" for Cricbuzz's "c & b Webster". */
internal fun howOutText(dismissal: String): String = dismissal.replace("&", "and").replace(SPACES, " ").trim()

private val LEADING_NUMBER = Regex("""\d+(?:\.\d+)?""")
private val SPACES = Regex("\\s+")
