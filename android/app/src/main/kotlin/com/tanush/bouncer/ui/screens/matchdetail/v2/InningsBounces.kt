package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.premium.Bounce
import com.tanush.bouncer.ui.components.premium.BounceChart
import com.tanush.bouncer.ui.components.premium.BounceRow

/** The whole overs of one innings, before the one being bowled is added. */
internal data class InningsBounces(val innings: Int, val bounces: List<Bounce>)

/**
 * The innings worth comparing: both of a limited-overs match, or the latest two of a Test, where a bounce
 * is ten overs because ninety single ones are a texture. An over the history has no figure for is left as
 * a gap.
 */
internal fun inningsBouncesOf(scorecard: Scorecard?, format: MatchFormat): List<InningsBounces> {
    val played = scorecard?.overs.orEmpty().map { it.innings }.distinct().sorted()
    val shown = if (format == MatchFormat.TEST) played.takeLast(2) else played.filter { it <= 2 }
    val each = oversInBounce(format)
    return shown.map { InningsBounces(it, bouncesOf(inningsFacts(scorecard, it), each)) }.filter { it.bounces.isNotEmpty() }
}

internal fun oversInBounce(format: MatchFormat): Int = if (format == MatchFormat.TEST) TEN else 1

internal fun bouncesOf(facts: InningsFacts, each: Int): List<Bounce> {
    if (each == 1) return facts.overs.mapNotNull { over -> facts.runsIn(over)?.let { Bounce(over, over, it, facts.wicketsIn(over)) } }
    val last = facts.overs.maxOrNull() ?: return emptyList()
    return (0 until last step each).mapNotNull { before ->
        val to = minOf(before + each, last)
        val runs = facts.scoreAfter(to)?.let { now -> facts.scoreAfter(before)?.let { now - it } }
        runs?.let { Bounce(before + 1, to, it, wicketsAcross(facts, before, to)) }
    }
}

private fun wicketsAcross(facts: InningsFacts, before: Int, to: Int): Int {
    val counted = facts.wicketsAfter(to)?.let { now -> facts.wicketsAfter(before)?.let { now - it } } ?: 0
    return maxOf(counted, facts.outBetween(before.toFloat(), to.toFloat()).size)
}

/**
 * The over (or ten) being bowled, from the header's score less what the history had when it began. Null
 * between overs, and when the history has not caught up with the over before.
 */
internal fun liveBounceOf(facts: InningsFacts, now: InningsNow, each: Int): Bounce? {
    val done = now.balls / CricketConstants.BALLS_PER_OVER
    val part = now.balls % CricketConstants.BALLS_PER_OVER
    val before = done / each * each
    if (part == 0 && before == done) return null
    val runs = facts.scoreAfter(before)?.let { now.runs - it }?.takeIf { it >= 0 } ?: return null
    val fallen = facts.wicketsAfter(before)?.let { was -> now.wickets?.let { it - was } } ?: 0
    return Bounce(before + 1, if (part == 0) done else done + 1, runs, fallen.coerceAtLeast(0), live = true)
}

/** The rows as drawn, the side in gold first. Null when no over has a figure. */
internal fun bounceChartOf(
    match: CricketMatch,
    scorecard: Scorecard?,
    innings: List<InningsBounces>,
    situation: LiveSituation?,
): BounceChart? {
    val each = oversInBounce(CricketConstants.formatFromMatchType(match.matchType, match.matchTitle))
    val shown = withLiveOver(innings, liveInningsOf(match, scorecard, situation, each)).takeLast(2)
    if (shown.isEmpty()) return null
    val lead = leadTeamOf(match, scorecard, situation)
    val teams = shown.map { teamOfInnings(match, scorecard, it.innings) }
    // The later one when nothing says, or when a follow-on gives one side both.
    val gold = teams.indexOfLast { it != null && it == lead }.takeIf { it >= 0 } ?: shown.lastIndex
    val rows = shown.mapIndexed { i, played ->
        BounceRow(
            name = teams[i]?.let { sideName(match, it) } ?: codeOf(scorecard, played.innings),
            secondInnings = teams[i] != null && (1 until played.innings).any { teamOfInnings(match, scorecard, it) == teams[i] },
            lead = i == gold,
            bounces = played.bounces,
        )
    }
    return BounceChart(rows.sortedByDescending { it.lead }, each, live = rows.any { row -> row.bounces.any { it.live } })
}

private fun liveInningsOf(match: CricketMatch, scorecard: Scorecard?, situation: LiveSituation?, each: Int): InningsBounces? {
    if (matchPhaseOf(match) != MatchPhase.IN_PLAY) return null
    val now = inningsNowOf(match, situation) ?: return null
    return liveBounceOf(inningsFacts(scorecard, now.innings), now, each)?.let { InningsBounces(now.innings, listOf(it)) }
}

/** The history's own figure for an over wins once it has one: the header's score can be the older of the two. */
internal fun withLiveOver(innings: List<InningsBounces>, live: InningsBounces?): List<InningsBounces> {
    if (live == null) return innings
    val over = live.bounces.single()
    val whole = innings.firstOrNull { it.innings == live.innings }?.bounces.orEmpty()
    if (whole.any { it.to >= over.to }) return innings
    val joined = InningsBounces(live.innings, whole.filter { it.from != over.from } + over)
    return (innings.filter { it.innings != live.innings } + joined).sortedBy { it.innings }
}

private fun codeOf(scorecard: Scorecard?, innings: Int): String =
    scorecard?.overs.orEmpty().firstNotNullOfOrNull { point -> point.team.takeIf { point.innings == innings } }.orEmpty()

private const val TEN = 10
