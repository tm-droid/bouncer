package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.screens.sameTeamName

/** How a finished match ended, in parts: who won, who lost, and by how much. */
internal data class ResultWords(
    /** 0 or 1, or null for a draw, a tie or no result. */
    val winner: Int?,
    /** "5 wickets", "an innings and 20 runs", or null when the line does not give one. */
    val margin: String?,
    /** The line says rain changed the match, so the two totals alone do not explain the result. */
    val rain: Rain? = null,
)

/** [target] is what the side batting second was set, when the line says. */
internal data class Rain(val target: Int?)

/**
 * [match]'s result read from Cricbuzz's own line ("India won by 5 wkts"), or null while it is not over.
 * A line that names neither side as the app spells them has no [ResultWords.winner], because a guessed
 * winner is worse than showing the line itself.
 */
internal fun resultWordsOf(match: CricketMatch): ResultWords? {
    if (!match.isCompleted) return null
    val line = match.currentStatus.ifBlank { match.status }.trim()
    val superOver = SUPER_OVER.find(line)
    val name = (superOver ?: WON.find(line))?.groupValues?.get(1)?.trim() ?: return ResultWords(null, null)
    val winner = match.teams.take(2)
        .indexOfFirst { sameTeamName(it.name, name) || it.acronym.isNotBlank() && it.acronym.equals(name, ignoreCase = true) }
    if (winner < 0) return ResultWords(null, null)
    val margin = if (superOver != null) null else MARGIN.find(line)?.groupValues?.get(1)
    return ResultWords(winner, margin?.let(::spelledOut), rainIn(line))
}

private fun rainIn(line: String): Rain? =
    if (RAIN.containsMatchIn(line)) Rain(TARGET.find(line)?.groupValues?.get(1)?.toIntOrNull()) else null

/** "5 wkts" is "5 wickets". What follows it, "(DLS method), 17 overs game due to rain", is [Rain]'s. */
private fun spelledOut(margin: String): String = margin
    .substringBefore('(')
    .substringBefore(',')
    .replace(WICKETS) { "${it.groupValues[1]} ${if (it.groupValues[1] == "1") "wicket" else "wickets"}" }
    .trim()

private val WON = Regex("""^(.+?)\s+won\b""", RegexOption.IGNORE_CASE)
private val SUPER_OVER = Regex("""\btied\b\W*(.+?)\s+won\b""", RegexOption.IGNORE_CASE)
private val MARGIN = Regex("""\bwon by\s+(.+)$""", RegexOption.IGNORE_CASE)
private val RAIN = Regex("""\b(?:DLS|D/L|VJD|rain)\b""", RegexOption.IGNORE_CASE)
private val TARGET = Regex("""\btarget\s+(\d+)""", RegexOption.IGNORE_CASE)
private val WICKETS = Regex("""\b(\d+)\s+(?:wkts?|wickets?)\b""", RegexOption.IGNORE_CASE)
