package com.tanush.bouncer.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * "India A" and "England Lions" take their parent's colours, because what is left of the name once
 * the parent is out of it only says which of the parent's elevens this is. "Delhi Warriors" and
 * "Western Australia" are other teams, and stay without a colour until they have one of their own.
 */
internal fun parentSideColours(table: Map<String, Pair<Color, Color>>, key: String): Pair<Color, Color>? {
    val padded = " $key "
    return table.entries.firstOrNull { (name, _) ->
        padded.contains(" $name ") &&
            padded.replaceFirst(" $name ", " ").split(' ').all { it.isEmpty() || it in SIDE_WORDS || AGE_GROUP.matches(it) }
    }?.value
}

/** Words that name one of a team's own elevens rather than another team. */
private val SIDE_WORDS = setOf(
    "a", "b", "c", "d", "xi", "at20", "blue", "green", "red", "lions", "emerging", "team", "young", "under",
    "development", "academy", "legends", "masters", "champions", "cricket", "board", "association", "president",
    "presidents", "chairman", "chairmans", "patrons", "invitational", "s",
)
private val AGE_GROUP = Regex("u?\\d{1,2}s?")
