package com.tanush.bouncer.ui.screens

/**
 * Shown before anything is typed: the sides most people look for. Searching goes through the
 * whole team catalogue; this list only orders the empty state.
 */
private val SUGGESTED_TEAMS = listOf(
    "India", "Australia", "England", "South Africa", "Pakistan",
    "New Zealand", "West Indies", "Sri Lanka", "Bangladesh", "Afghanistan",
    "Ireland", "Zimbabwe",
    "Mumbai Indians", "Chennai Super Kings", "Royal Challengers Bengaluru",
    "Kolkata Knight Riders", "Delhi Capitals", "Rajasthan Royals",
    "Punjab Kings", "Sunrisers Hyderabad", "Gujarat Titans", "Lucknow Super Giants",
)

private const val MAX_RESULTS = 60

/**
 * The teams the Favourites "Add team" sheet lists for [query].
 *
 * [catalogue] is every side the app knows, name to short code (`TeamAcronymManager.allTeams()`,
 * ~1,000 sides). The sheet used to search a hardcoded list of twenty, so "Ireland", which
 * onboarding offers, and every women's, BBL, PSL, SA20, Hundred or county side came back as
 * "No teams found". A name or its code may match; names that start with the query come first,
 * then whole words that do, then anything containing it. Teams already followed are left out.
 */
internal fun favouriteTeamResults(
    query: String,
    catalogue: Map<String, String>,
    exclude: Collection<String>,
    popular: List<String> = SUGGESTED_TEAMS,
): List<String> {
    val excluded = exclude.mapTo(HashSet()) { it.lowercase() }
    val q = query.trim().lowercase()
    if (q.isEmpty()) return popular.filter { it.lowercase() !in excluded }
    val names = (catalogue.keys + popular).distinctBy { it.lowercase() }
    return names.asSequence()
        .filter { it.lowercase() !in excluded }
        .mapNotNull { name -> rankOf(name, catalogue[name].orEmpty(), q)?.let { name to it } }
        .sortedWith(compareBy<Pair<String, Int>> { it.second }.thenBy { it.first.length }.thenBy { it.first })
        .map { it.first }
        .take(MAX_RESULTS)
        .toList()
}

/** Lower is better; null when [name] and [code] do not match [q] at all. */
private fun rankOf(name: String, code: String, q: String): Int? {
    val lower = name.lowercase()
    return when {
        lower.startsWith(q) || code.equals(q, ignoreCase = true) -> 0
        lower.split(' ', '-').any { it.startsWith(q) } -> 1
        lower.contains(q) -> 2
        else -> null
    }
}
