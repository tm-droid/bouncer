package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PointsTableEntry

enum class FormResult(val letter: String) { WON("W"), LOST("L"), DRAWN("D"), TIED("T"), NO_RESULT("NR") }

private val WON_BY = Regex("""^(.+?)\s+won\b""", RegexOption.IGNORE_CASE)

/** "Match tied (Joburg Super Kings won the Super Over)": the side that won the tie-break won the match. */
private val TIE_BREAK_WON_BY = Regex("""\btied\b\W*(.+?)\s+won\b""", RegexOption.IGNORE_CASE)

/**
 * [team]'s result in a finished [match], read from Cricbuzz's own status line ("India won by 5
 * wkts", "Match drawn"). Null when the line names a winner that is neither side as the app spells
 * it — a short code, a sponsor name — because a guessed W/L is worse than a missing one.
 */
internal fun formResult(match: CricketMatch, team: String): FormResult? {
    if (!match.isCompleted || match.teams.none { sameTeamName(it.name, team) }) return null
    val status = match.currentStatus.ifBlank { match.status }.trim()
    val winner = (TIE_BREAK_WON_BY.find(status) ?: WON_BY.find(status))?.groupValues?.get(1)?.trim()
        ?: return undecidedResult(status.lowercase())
    return when {
        sameTeamName(winner, team) -> FormResult.WON
        match.teams.any { sameTeamName(it.name, winner) } -> FormResult.LOST
        else -> null
    }
}

/**
 * Case, spacing and punctuation blind: Cricbuzz spells one side "KwaZulu-Natal Inland - Tuskers" in
 * the team row and "KwaZulu - Natal Inland - Tuskers" in the status line.
 */
internal fun sameTeamName(a: String, b: String): Boolean {
    fun key(s: String) = s.filter { it.isLetterOrDigit() }.lowercase()
    return key(a).let { it.isNotEmpty() && it == key(b) }
}

private fun undecidedResult(lower: String): FormResult? = when {
    "drawn" in lower || lower.startsWith("draw") -> FormResult.DRAWN
    "tied" in lower -> FormResult.TIED
    "no result" in lower || "abandoned" in lower -> FormResult.NO_RESULT
    else -> null
}

/** [team]'s finished matches, newest first — `startDateMs` descending, undated ones last. */
internal fun resultsFor(matches: List<CricketMatch>, team: String): List<CricketMatch> =
    matches.filter { m -> m.isCompleted && m.teams.any { it.name.equals(team, ignoreCase = true) } }
        .distinctBy { it.id }
        .sortedByDescending { it.startDateMs ?: Long.MIN_VALUE }

/** A side's matches by where they stand, each list in the order it is read. */
internal data class TeamMatches(
    val live: List<CricketMatch>,
    /** Soonest first. */
    val upcoming: List<CricketMatch>,
    /** Newest first. */
    val results: List<CricketMatch>,
) {
    val isEmpty: Boolean get() = live.isEmpty() && upcoming.isEmpty() && results.isEmpty()

    /** The match that says what the side is playing in now: the one on, else the next, else the last. */
    val current: CricketMatch? get() = live.firstOrNull() ?: upcoming.firstOrNull() ?: results.firstOrNull()
}

internal fun teamMatchesOf(matches: List<CricketMatch>, team: String): TeamMatches {
    val undecided = matches
        .filter { match -> !match.isCompleted && match.teams.any { it.name.equals(team, ignoreCase = true) } }
        .distinctBy { it.id }
        .sortedBy { it.startDateMs ?: Long.MAX_VALUE }
    val (upcoming, live) = undecided.partition { !it.isLive }
    return TeamMatches(live, upcoming, resultsFor(matches, team).take(MAX_RESULTS))
}

/** 0 or 1: which side of [match] the page is about, for a sentence told from its end. */
internal fun sideIndexOf(match: CricketMatch, team: String): Int =
    match.teams.indexOfFirst { it.name.equals(team, ignoreCase = true) }.coerceAtLeast(0)

/** [team]'s own row, or null when the table has no such side. */
internal fun standingOf(table: List<PointsTableEntry>, team: String): PointsTableEntry? =
    table.firstOrNull { sameTeamName(it.teamName, team) }?.takeIf { it.position > 0 && it.matches > 0 }

private const val MAX_RESULTS = 10
