package com.tanush.bouncer.ui.components.v2

/**
 * "Renegades" for "Melbourne Renegades": what everyone calls a side whose city has two, so that the pair
 * is told apart at a glance and the name fits under a badge. Only for the leagues where the nickname is
 * the usual name; "Mumbai Indians" is nobody's "Indians", so every other side keeps its full name.
 */
internal fun teamShortName(name: String): String {
    val trimmed = name.trim()
    val women = WOMEN.containsMatchIn(trimmed)
    val base = trimmed.replace(WOMEN, "")
    val nickname = NICKNAMED[base.lowercase()] ?: return trimmed
    return if (women) "$nickname Women" else nickname
}

/** Cricbuzz's name for a side a later match will decide: a final's "TBC". */
internal fun isUndecided(name: String): Boolean = name.trim().uppercase() in UNDECIDED

private val UNDECIDED = setOf("TBC", "TBA", "TBD")
private val WOMEN = Regex("""\s+(?:Women|W)$""", RegexOption.IGNORE_CASE)

private val NICKNAMED: Map<String, String> = listOf(
    "Adelaide Strikers", "Brisbane Heat", "Hobart Hurricanes", "Melbourne Renegades", "Melbourne Stars",
    "Perth Scorchers", "Sydney Sixers", "Sydney Thunder",
    "Birmingham Phoenix", "London Spirit", "Manchester Originals", "Northern Superchargers", "Oval Invincibles",
    "Southern Brave", "Trent Rockets", "Welsh Fire",
).associate { it.lowercase() to it.substringAfter(' ') }
