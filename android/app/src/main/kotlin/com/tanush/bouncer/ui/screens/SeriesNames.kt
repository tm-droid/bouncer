package com.tanush.bouncer.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.withoutSeason

// What a series is called on screen, worked out from Cricbuzz's name for it.

/**
 * The two sides of a tour. [namesBoth] when "England v South Africa" says all the series' name does; an A or
 * under-19 side's hosts may play under another name (England Lions), so that series keeps its own.
 */
internal data class TourSides(val first: String, val second: String, val namesBoth: Boolean)

/** The sides in "England tour of South Africa, 2026-27" or "Afghanistan vs India in India 2026", else null. */
internal fun tourSidesOf(seriesName: String): TourSides? {
    val name = withoutSeason(seriesName)
    val match = TOUR.matchEntire(name) ?: VERSUS.matchEntire(name) ?: return null
    val first = match.groupValues[1].trim()
    val second = match.groupValues[2].trim()
    if (second.contains(',') || second.contains(" and ", ignoreCase = true)) return null
    val women = WOMEN.containsMatchIn(first) && !WOMEN.containsMatchIn(second)
    return TourSides(
        first = first,
        second = if (women) "$second Women" else second,
        namesBoth = !SECOND_SIDE.containsMatchIn(first) && !SECOND_SIDE.containsMatchIn(second),
    )
}

/** "England v South Africa", "Big Bash League": the name without its season, and a tour as its two sides. */
@Composable
internal fun seriesTitle(seriesName: String): String {
    val tour = remember(seriesName) { tourSidesOf(seriesName) }
    return if (tour?.namesBoth == true) {
        stringResource(R.string.match_line_versus, tour.first, tour.second)
    } else {
        remember(seriesName) { withoutSeason(seriesName) }
    }
}

/**
 * The letters a competition with no logo is known by: "VH" for the Vijay Hazare Trophy, and a third for
 * a league, because everyone says "BBL" and "IPL".
 */
internal fun seriesInitials(seriesName: String): String {
    val words = withoutSeason(seriesName).split(SPACES)
        .filter { word -> word.firstOrNull()?.isLetter() == true && word.none(Char::isDigit) && word.lowercase() !in SILENT }
    val count = if (words.getOrNull(2).equals("League", ignoreCase = true)) LEAGUE_LETTERS else LETTERS
    return words.take(count).joinToString("") { it.take(1).uppercase() }.ifEmpty { seriesName.trim().take(LETTERS).uppercase() }
}

private val TOUR = Regex("""^(.+?)\s+tour\s+of\s+(.+)$""", RegexOption.IGNORE_CASE)
private val VERSUS = Regex("""^(.+?)\s+vs?\s+(.+?)(?:\s+in\s+.+)?$""", RegexOption.IGNORE_CASE)
private val WOMEN = Regex("""\bWomen\b""", RegexOption.IGNORE_CASE)
private val SECOND_SIDE = Regex("""\b(?:A|U19|XI|Lions|Emerging)\b""")
private val SPACES = Regex("""\s+""")
private val SILENT = setOf(
    "the", "of", "and", "in", "tour", "icc", "acc", "csa", "men's", "men’s", "mens", "women's", "women’s", "womens", "women",
)
private const val LETTERS = 2
private const val LEAGUE_LETTERS = 3
