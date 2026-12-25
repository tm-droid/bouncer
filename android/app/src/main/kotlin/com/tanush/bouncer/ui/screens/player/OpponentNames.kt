package com.tanush.bouncer.ui.screens.player

/**
 * Team names by code, for the codes only one side has. A profile lists opponents as "ENG"; the app's own list
 * says who that is, and where two sides share a code there is no telling which was meant.
 */
internal fun namesByCode(codeByName: Map<String, String>): Map<String, String> =
    codeByName.entries
        .groupBy(keySelector = { it.value.trim().uppercase() }, valueTransform = { it.key })
        .filterValues { it.size == 1 }
        .mapValues { it.value.single() }

/** "England" for "ENG"; a code nobody owns, or a name already in full, is shown as it came. */
internal fun opponentName(opponent: String, namesByCode: Map<String, String>): String =
    namesByCode[opponent.trim().uppercase()] ?: opponent.trim()
