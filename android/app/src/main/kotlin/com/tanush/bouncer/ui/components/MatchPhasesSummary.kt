package com.tanush.bouncer.ui.components

/** How many phases each side won, and who won more; null leader when level. */
internal data class PhaseTally(val team1: Int, val team2: Int, val balanced: Int) {
    val total: Int = team1 + team2 + balanced
    val leader: MomentumShift? = when {
        team1 > team2 -> MomentumShift.TEAM1_STRONG
        team2 > team1 -> MomentumShift.TEAM2_STRONG
        else -> null
    }
}

/** Finished phases only: nobody has won the one still being played. */
internal fun phaseTally(phases: List<MatchPhaseData>): PhaseTally {
    val shifts = phases.filterNot { it.isActive }.map { it.momentumShift }
    return PhaseTally(
        team1 = shifts.count { it == MomentumShift.TEAM1_STRONG },
        team2 = shifts.count { it == MomentumShift.TEAM2_STRONG },
        balanced = shifts.count { it == MomentumShift.BALANCED },
    )
}

/** What the phases add up to, in one sentence. [first] is whether it is about the side in the first column. */
internal sealed interface PhaseFact {
    data class SoFar(val first: Boolean) : PhaseFact
    data class Every(val first: Boolean) : PhaseFact
    data class Most(val first: Boolean, val won: Int, val of: Int) : PhaseFact
    /** Each side was faster in as many parts as the other. */
    data class Shared(val each: Int) : PhaseFact
    data object Level : PhaseFact
    /** Too little to compare. */
    data object Figures : PhaseFact
}

/** Only from the parts both sides have batted in. Against a par score neither is faster than the other. */
internal fun phaseFactOf(phases: List<MatchPhaseData>): PhaseFact {
    val tally = phaseTally(phases.filter { it.team1Runs != null && it.team2Runs != null })
    if (tally.total == 0) return PhaseFact.Figures
    val leader = tally.leader ?: return if (tally.team1 == 0) PhaseFact.Level else PhaseFact.Shared(tally.team1)
    val first = leader == MomentumShift.TEAM1_STRONG
    val won = maxOf(tally.team1, tally.team2)
    return when {
        tally.total == 1 -> PhaseFact.SoFar(first)
        won == tally.total -> PhaseFact.Every(first)
        else -> PhaseFact.Most(first, won, tally.total)
    }
}

/** "7-15" as overs. Null for a range the feed wrote some other way. */
internal fun phaseRange(overs: String): IntRange? {
    val (from, to) = WHOLE_OVERS.matchEntire(overs.trim())?.destructured ?: return null
    return (from.toInt()..to.toInt()).takeIf { !it.isEmpty() }
}

private val WHOLE_OVERS = Regex("""(\d{1,3})\s*[-–]\s*(\d{1,3})""")
