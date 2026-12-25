package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.models.CricketMatch

// What a match row says, as plain text.

/** One-utterance TalkBack description so the row reads as a unit, not fragments. */
internal fun matchCardDescription(match: CricketMatch): String = buildString {
    append(match.matchTitle)
    val team1 = match.teams.getOrNull(0)
    val team2 = match.teams.getOrNull(1)
    if (team1 != null && team2 != null) {
        append(". ")
        append(team1.name)
        if (team1.score.isNotBlank()) append(" ${team1.score}")
        append(" versus ")
        append(team2.name)
        if (team2.score.isNotBlank()) append(" ${team2.score}")
    }
    if (match.currentStatus.isNotBlank()) {
        append(". ")
        append(match.currentStatus)
    }
}

/** "131" for "131/10": a side that is all out needs no wickets, in a list as in a Test's score. */
internal fun scoreText(score: String): String = score.replace(TEN_DOWN, "")

/** Whether [status] says play is held up by the weather or the ground. */
internal fun isStoppage(status: String): Boolean = STOPPAGE.containsMatchIn(status)

private val TEN_DOWN = Regex("""/10(?!\d)""")
private val STOPPAGE = Regex("""\brain\b|\bdelay|bad light|wet (?:outfield|ground)|stops? play""", RegexOption.IGNORE_CASE)
