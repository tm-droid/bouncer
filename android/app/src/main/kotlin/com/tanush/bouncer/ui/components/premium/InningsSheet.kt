package com.tanush.bouncer.ui.components.premium

import androidx.compose.runtime.Immutable
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.PlayerImageRegistry
import com.tanush.bouncer.ui.screens.matchdetail.v2.dismissalsIn
import com.tanush.bouncer.ui.screens.matchdetail.v2.fullNameOf
import com.tanush.bouncer.utils.PlayerNameMatch

// An innings as the Scorecard tab lays it out. No Compose beyond the annotations, so it is tested.

/** One row of an innings' first card. */
@Immutable
internal sealed interface BattingLine {
    data object Heading : BattingLine
    data class Batter(val index: Int) : BattingLine
    data object Extras : BattingLine
    data object Total : BattingLine
    data object StillToBat : BattingLine
}

/** Who was out, "48/2" as they went, and the over. */
@Immutable
internal data class InningsWicket(val batter: String, val profileUrl: String, val total: String, val overs: String)

/**
 * One innings. [isPlaying] is the one under way: the black header above already says whose it is and what
 * they have made, so it alone has no heading and closes with its own total. Every other is headed by its
 * side and total, and folds away when there is another to read.
 */
@Immutable
internal data class InningsSheet(
    val index: Int,
    val innings: Innings,
    val side: InningsSide,
    val isPlaying: Boolean,
    val folds: Boolean,
    val stillToBat: List<String>,
    /** The striker's and the current bowler's rows on the card, or -1. */
    val striker: Int,
    val bowler: Int,
) {
    val wickets: List<InningsWicket> = wicketsOf(innings)

    val battingLines: List<BattingLine> = buildList {
        if (!isPlaying) add(BattingLine.Heading)
        innings.batsmen.indices.forEach { add(BattingLine.Batter(it)) }
        if (innings.extras.isNotBlank()) add(BattingLine.Extras)
        if (isPlaying && totalScore(innings).isNotBlank()) add(BattingLine.Total)
        if (stillToBat.isNotEmpty()) add(BattingLine.StillToBat)
    }
}

/** Every innings, the latest first: during a chase that is the one being played. */
internal fun inningsSheetsOf(scorecard: Scorecard, play: ScorecardPlay): List<InningsSheet> {
    val all = scorecard.innings
    val sides = inningsSidesOf(all, play.teams)
    return all.mapIndexed { index, innings ->
        val playing = play.isLive && index == all.lastIndex
        InningsSheet(
            index = index,
            innings = innings,
            side = sides[index],
            isPlaying = playing,
            folds = !playing && all.size > 1,
            stillToBat = yetToBat(innings, play.squads).map { fullNameOf(it.name) },
            striker = if (playing) strikerRow(innings, play.strikerName) else -1,
            bowler = if (playing) indexOfPlayer(innings.bowlers.map { it.name }, play.bowlerName) else -1,
        )
    }.asReversed()
}

/** The striker's row, unless the card already has them out: the live feed can be a wicket behind it. */
private fun strikerRow(innings: Innings, name: String?): Int {
    val row = indexOfPlayer(innings.batsmen.map { it.name }, name)
    return if (innings.batsmen.getOrNull(row)?.isNotOut == true) row else -1
}

/**
 * The wickets as the innings went, oldest first. A fall whose batter the card does not name is kept as it
 * came, so the list never skips from 48/2 to 90/4.
 */
internal fun wicketsOf(innings: Innings): List<InningsWicket> {
    val named = dismissalsIn(innings).associateBy { it.total.substringAfter('/') }
    return innings.fallOfWickets
        .sortedBy { NUMBER.find(it.overs)?.value?.toDoubleOrNull() ?: 0.0 }
        .mapIndexed { index, fall ->
            val down = fall.number.takeIf { it > 0 } ?: (index + 1)
            val runs = NUMBER.find(fall.score)?.value
            named["$down"]?.let { InningsWicket(it.batter.name, it.batter.profileUrl, it.total, it.overs) }
                ?: InningsWicket(fall.batsman, "", runs?.let { "$it/$down" } ?: fall.score, fall.overs)
        }
}

/**
 * Which of a card's [names] is [wanted], or -1. The live feed and the card are different pages: one writes
 * "Dixon" or "H Dixon" where the other has "Harry Dixon", so a surname will do when only one row has it.
 */
internal fun indexOfPlayer(names: List<String>, wanted: String?): Int {
    val key = PlayerImageRegistry.key(wanted.orEmpty())
    if (key.isEmpty()) return -1
    val keys = names.map { PlayerImageRegistry.key(it) }
    val exact = keys.indexOf(key)
    if (exact >= 0) return exact
    return keys.indices.filter { samePerson(keys[it], key) }.singleOrNull() ?: -1
}

private fun samePerson(a: String, b: String): Boolean {
    val sameSurname = a.substringAfterLast(' ') == b.substringAfterLast(' ')
    val oneIsSurnameOnly = ' ' !in a || ' ' !in b
    return a.isNotEmpty() && sameSurname && (oneIsSurnameOnly || sameFirstName(a.substringBefore(' '), b.substringBefore(' ')))
}

/** "h" or "hm" for "harry", "dan" for "daniel". Kusal and Kamindu Mendis share only a letter. */
private fun sameFirstName(a: String, b: String): Boolean {
    val (short, long) = listOf(PlayerNameMatch.foldGivenName(a), PlayerNameMatch.foldGivenName(b)).sortedBy { it.length }
    return long.startsWith(short) || short.length <= LONGEST_INITIALS && short.first() == long.first()
}

private const val LONGEST_INITIALS = 2
private val NUMBER = Regex("""\d+(?:\.\d+)?""")
