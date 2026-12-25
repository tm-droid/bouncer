package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.models.CricketMatch

// A live match as one line of a list, worked out from the match alone. No Compose, so it is tested.

/** Whose innings a live row is about, what they need or have done, and their score. */
internal data class LiveRowFacts(
    /** An index into the match's teams. */
    val side: Int,
    /** The need, lead or trail; null in a first innings. */
    val line: BoardLine?,
    /** How long that innings has run. */
    val overs: String?,
    /** Only a target that rain has changed: any other is the first innings plus one. */
    val target: Int?,
    val score: String,
    /** Runs of the target, or overs of a first innings; null when the whole is not known. */
    val progress: Float?,
    val note: LiveNote?,
)

/** What the sentence cannot say: "Rain stops play", "Day 2, stumps", "Innings Break". */
internal data class LiveNote(val text: String, val stopped: Boolean = false)

internal fun liveRowFactsOf(match: CricketMatch): LiveRowFacts? {
    if (match.teams.size < 2) return null
    val stated = statedLeadOf(match)
    val batting = battingIndexOf(match)
    val side = batting ?: longestBattingSide(match)
    val team = match.teams[side]
    val line = if (batting == null) null else requirementOf(match) ?: stated?.second
    // At the break nobody bats, but the innings just made still took its overs. A Test's could be either side's.
    val overs = if (batting == null && isTestMatch(match)) null else oversSoFar(team)
    val target = boardTargetOf(match, null)
    return LiveRowFacts(
        side = side,
        line = line,
        overs = overs,
        target = target?.takeIf { it.revised }?.runs,
        score = currentScoreOf(team),
        progress = progressOf(match, batting, target),
        note = noteOf(match, explained = batting != null && (line != null || overs != null)),
    )
}

private fun oversSoFar(team: CricketMatch.Team): String? = heroOvers(team).takeIf { team.score.isNotBlank() }

/** The innings being played: "145/3" of "312 & 145/3". */
internal fun currentScoreOf(team: CricketMatch.Team): String =
    scoreText(splitInningsScore(team.score).lastOrNull()?.let(::inningsText) ?: team.score)

private fun requirementOf(match: CricketMatch): BoardLine? = when (val line = boardLineOf(match, null)) {
    is BoardLine.Status, is BoardLine.HeadingFor, null -> null
    is BoardLine.NeedFrom, is BoardLine.NeedToWin, is BoardLine.Lead, is BoardLine.Trail -> line
}

/** With nobody known to be in, the side that has batted most: the one whose score there is to show. */
private fun longestBattingSide(match: CricketMatch): Int {
    val innings = match.teams.take(2).map { splitInningsScore(it.score).size }
    return if (innings[1] > innings[0]) 1 else 0
}

/**
 * Cricbuzz's own "India lead by 207 runs" in a Test. The list rarely says which side is in once both have
 * batted, so this is often the only word on who is ahead.
 */
internal fun statedLeadOf(match: CricketMatch): Pair<Int, BoardLine>? {
    if (!isTestMatch(match)) return null
    val found = LEAD.find(match.currentStatus) ?: return null
    val runs = found.groupValues[2].toIntOrNull() ?: return null
    val before = match.currentStatus.substring(0, found.range.first)
    val side = match.teams.take(2).indexOfFirst { endsWithName(before, it.name) || endsWithName(before, it.acronym) }
    if (side < 0) return null
    return side to if (found.groupValues[1].equals("lead", ignoreCase = true)) BoardLine.Lead(runs) else BoardLine.Trail(runs)
}

private fun endsWithName(text: String, name: String): Boolean =
    name.isNotBlank() && Regex("""(?:^|\W)${Regex.escape(name.trim())}$""", RegexOption.IGNORE_CASE).containsMatchIn(text)

private fun progressOf(match: CricketMatch, batting: Int?, target: BoardTarget?): Float? {
    if (batting == null) return null
    val team = match.teams[batting]
    val runs = splitInningsScore(team.score).lastOrNull()?.runs
    if (target != null) return ((runs ?: 0) / target.runs.toFloat()).coerceIn(0f, 1f)
    if (runs == null || match.teams[1 - batting].score.isNotBlank()) return null
    val format = CricketConstants.formatFromMatchType(match.matchType, match.matchTitle)
    // The Hundred is written in sets of five balls, not overs of six.
    val total = CricketConstants.inningsBalls(format).takeUnless { format == MatchFormat.HUNDRED } ?: return null
    val bowled = ballsFaced(team) ?: return null
    return (bowled / total.toFloat()).coerceIn(0f, 1f)
}

private fun noteOf(match: CricketMatch, explained: Boolean): LiveNote? {
    val status = match.currentStatus.trim()
    if (status.isEmpty()) return null
    if (isStoppage(status)) return LiveNote(status, stopped = true)
    val day = DAY.find(status)
    if (day != null) return LiveNote("${day.groupValues[1]}, ${day.groupValues[2].trim().lowercase()}")
    return LiveNote(status).takeUnless { explained }
}

private val LEAD = Regex("""\s+(lead|trail)s?\s+by\s+(\d+)""", RegexOption.IGNORE_CASE)
private val DAY = Regex("""\b(Day\s*\d+)\s*[:,]\s*([^-]+)""", RegexOption.IGNORE_CASE)
