package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.ui.components.premium.MomentWords
import com.tanush.bouncer.ui.components.premium.WinMoment
import com.tanush.bouncer.ui.components.premium.WinReading
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The two or three moves worth naming, in order. The largest come first, each from overs no other has
 * used. Two good overs in a row are one move ("41 in two overs").
 */
internal fun momentsOf(readings: List<WinReading>, lineBats: Boolean, facts: InningsFacts): List<WinMoment> {
    val move = { from: Int, at: Int ->
        val up = readings[at].chance >= readings[from].chance
        WinMoment(from, at, wordsFor(facts, readings[from].overs, readings[at].overs, battingGained = up == lineBats), up)
    }
    val singles = (1..readings.lastIndex).map { move(it - 1, it) }
    val pairs = singles.zipWithNext()
        .filter { (a, b) -> a.up == b.up && a.words is MomentWords.Runs && b.words is MomentWords.Runs }
        .map { (a, b) -> move(a.from, b.at) }
    val size = { moment: WinMoment -> abs(readings[moment.at].chance - readings[moment.from].chance) }
    val chosen = mutableListOf<WinMoment>()
    val limit = if (readings.size > SHORT_LINE) MOST_MOMENTS else FEWEST_MOMENTS
    (pairs + singles).filter { size(it) >= SMALLEST_MOVE }.sortedByDescending(size).forEach { next ->
        if (chosen.size < limit && chosen.none { next.from < it.at && it.from < next.at }) chosen += next
    }
    return chosen.sortedBy { it.at }
}

/** The event that explains a move the way it went. One that does not is not named: the over is. */
private fun wordsFor(facts: InningsFacts, from: Float, to: Float, battingGained: Boolean): MomentWords {
    // The record counts by the over, so a reading taken part of the way through one has no figure of its own.
    val overs = if (isWhole(from) && isWhole(to)) from.roundToInt() + 1..to.roundToInt() else IntRange.EMPTY
    val runs = overs.map { facts.runsIn(it) }.takeIf { it.size in 1..2 && null !in it }.orEmpty().filterNotNull()
    val said = if (battingGained) goodOvers(runs) else setback(facts.outBetween(from, to), overs.sumOf { facts.wicketsIn(it) }, runs)
    return said ?: MomentWords.Over(ceil(to).toInt())
}

private fun goodOvers(runs: List<Int>): MomentWords? =
    MomentWords.Runs(runs.sum(), runs.size).takeIf { runs.isNotEmpty() && runs.average() >= GOOD_OVER }

private fun setback(out: List<String>, counted: Int, runs: List<Int>): MomentWords? {
    val wickets = maxOf(out.size, counted)
    return when {
        wickets > 0 -> MomentWords.Out(out.takeIf { it.size == wickets && it.none(String::isBlank) }.orEmpty(), wickets)
        else -> runs.singleOrNull()?.takeIf { it <= QUIET_OVER }?.let(MomentWords::Quiet)
    }
}

private fun isWhole(overs: Float): Boolean = abs(overs - overs.roundToInt()) < WHOLE_WITHIN

private const val WHOLE_WITHIN = 0.01f

/** Smaller than this and the move is the model breathing. */
private const val SMALLEST_MOVE = 0.08f
private const val GOOD_OVER = 9.0
private const val QUIET_OVER = 4
private const val SHORT_LINE = 8
private const val FEWEST_MOMENTS = 2
private const val MOST_MOMENTS = 3
