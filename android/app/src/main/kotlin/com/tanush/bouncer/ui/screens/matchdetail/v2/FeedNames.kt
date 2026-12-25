package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.MatchSquads
import com.tanush.bouncer.utils.PlayerNameMatch

/**
 * How the commentary names people. The server writes whole names into every line, and "Naman Dhir to Tharindu
 * Ratnayake" six times an over reads like a register. So a player has their whole name the first time a card
 * mentions them and their surname after that: "Bumrah". Where a surname says little they go by their first name,
 * as people talk: "Arshdeep" and not "Singh", and two Mendises are "Kusal" and "Kamindu".
 * Anyone whose first name is shared too keeps the whole of it.
 */
internal class FeedNames(names: Collection<String>) {
    private val wholeNames = names.map(::fullNameOf).filter { it.isNotBlank() }.distinct()
    private val shortNames: Map<String, String> = wholeNames.let { all ->
        val bySurname = all.groupingBy(PlayerNameMatch::surnameOf).eachCount()
        val byWord = all.flatMap { it.split(' ').distinct() }.groupingBy { it.lowercase() }.eachCount()
        all.mapNotNull { name ->
            val surname = PlayerNameMatch.surnameOf(name)
            val ownSurname = surnameIn(name).takeIf { bySurname[surname] == 1 }
            val firstName = firstNameIn(name, byWord)
            val short = if (surname in COMMON_SURNAMES) firstName ?: ownSurname else ownSurname ?: firstName
            short?.let { name to it }
        }.toMap()
    }

    /** Longest first and everyone, so "Mohammad Farhan Khan" is not read as "Mohammad Farhan". */
    private val anyName: Regex? = wholeNames.sortedByDescending { it.length }
        .joinToString("|") { Regex.escape(it) }.takeIf { it.isNotEmpty() }
        ?.let { Regex("""(?<![\p{L}-])(?:$it)(?![\p{L}-])""") }

    /** [lines] in the order they are read, each player whole once and then short. */
    fun shortened(lines: List<String>): List<String> {
        val pattern = anyName ?: return lines
        val met = HashSet<String>()
        return lines.map { line -> pattern.replace(line) { if (met.add(it.value)) it.value else shortNames[it.value] ?: it.value } }
    }
}

/** Everyone the scorecard and the team sheets name. */
internal fun feedNamesOf(scorecard: Scorecard?, squads: MatchSquads?): FeedNames = FeedNames(
    scorecard?.innings.orEmpty().flatMap { innings -> innings.batsmen.map { it.name } + innings.bowlers.map { it.name } } +
        listOfNotNull(squads?.team1, squads?.team2).flatMap { side -> (side.playingXi + side.bench + side.squad).map { it.name } },
)

/** "de Villiers", "Dhir"; null for a name with no surname to use: one word, or one that ends in an initial or "Jr". */
private fun surnameIn(name: String): String? {
    val words = name.split(' ').filter { it.isNotEmpty() }
    if (words.size < 2 || words.last().length < SHORTEST_NAME) return null
    val from = words.indices.reversed().drop(1).takeWhile { words[it].lowercase() in PARTICLES }.lastOrNull() ?: words.lastIndex
    return words.drop(from).joinToString(" ").takeIf { from > 0 }
}

/** "Rohit"; null for an initial, or a word that is in anyone else's name. */
private fun firstNameIn(name: String, byWord: Map<String, Int>): String? =
    name.substringBefore(' ').takeIf { it != name && it.length >= SHORTEST_NAME && byWord[it.lowercase()] == 1 }

/** Surnames so common that a commentator says the first name even when only one of them is playing. */
private val COMMON_SURNAMES = setOf(
    "singh", "sharma", "kumar", "yadav", "patel", "khan", "kaur", "ali", "ahmed", "shah", "reddy", "islam", "hossain", "rahman",
)

private val PARTICLES = setOf("de", "da", "du", "di", "van", "der", "den", "von", "le", "la")
private const val SHORTEST_NAME = 3
