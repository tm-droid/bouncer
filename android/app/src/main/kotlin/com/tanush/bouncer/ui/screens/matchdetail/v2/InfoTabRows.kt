package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.annotation.StringRes
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.ArchivedInfo
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchContext
import com.tanush.bouncer.ui.components.v2.teamShortName

// The Info tab's rows, built off the composition so they can be tested.

/** A label and what it is. [phrase] is the sentence [value] goes into, when it is not said alone. */
internal data class InfoRow(@StringRes val label: Int, val value: String, @StringRes val phrase: Int? = null)

/**
 * Where the match is, which one it is and when, in the order they are looked up. A blank one is left out.
 * The live list drops the toss once play starts; [preview]'s own sentence about it still has it.
 */
internal fun infoDetailRows(match: CricketMatch, preview: String = ""): List<InfoRow> = listOfNotNull(
    InfoRow(R.string.info_where, match.venue),
    matchNameRow(match),
    InfoRow(R.string.info_when, listOf(match.date, match.matchTime).filter { it.isNotBlank() }.joinToString(", ")),
    // "2nd Test" has said it already.
    InfoRow(R.string.match_info_format, match.matchType).takeUnless { match.matchDesc.contains(match.matchType, ignoreCase = true) },
    tossRow(match, preview),
    InfoRow(R.string.match_info_day, extractDayInfo(match.currentStatus, match.matchType)),
    InfoRow(R.string.match_info_series, match.seriesName),
).filter { it.value.isNotBlank() }

/** "11th of the season" in a league, else Cricbuzz's own words: "2nd Test", "Final". */
private fun matchNameRow(match: CricketMatch): InfoRow {
    val nth = NUMBERED_MATCH.matchEntire(match.matchDesc.trim())?.groupValues?.get(1)
    return if (nth != null && match.competitionType.equals("League", ignoreCase = true)) {
        InfoRow(R.string.info_match, nth, R.string.info_of_the_season)
    } else {
        InfoRow(R.string.info_match, match.matchDesc)
    }
}

private fun tossRow(match: CricketMatch, preview: String): InfoRow {
    val winner = match.tossWinner
    val decision = match.tossDecision
    if (winner == null || decision == null) {
        val listed = extractTossInfo(match.info, match.currentStatus)
        return InfoRow(R.string.match_info_toss, listed.ifEmpty { extractTossInfo(preview, "").replace(" won the toss and", "") })
    }
    val phrase = if (decision.equals("bat", ignoreCase = true)) R.string.info_chose_to_bat else R.string.info_chose_to_bowl
    return InfoRow(R.string.match_info_toss, teamShortName(winner), phrase)
}

/** The on-field pair from the match listing, on one row. */
internal fun listedUmpiresRow(match: CricketMatch): Pair<Int, String>? =
    listOfNotNull(match.umpire1, match.umpire2).filter { it.isNotBlank() }
        .takeIf { it.isNotEmpty() }
        ?.let { R.string.match_info_umpires to it.joinToString(", ") }

/**
 * The rows Cricinfo's facts add to the match-info card, in order, as (label, value). A list the
 * page left empty adds no row.
 */
internal fun officialRows(officials: MatchContext.Officials, showUmpires: Boolean): List<Pair<Int, String>> = buildList {
    if (showUmpires && officials.umpires.isNotEmpty()) add(R.string.match_info_umpires to officials.umpires.joinToString(", "))
    if (officials.tvUmpires.isNotEmpty()) add(R.string.match_info_tv_umpire to officials.tvUmpires.joinToString(", "))
    if (officials.referees.isNotEmpty()) add(R.string.match_info_referee to officials.referees.joinToString(", "))
    officials.reviews?.takeIf { it.isNotBlank() }?.let { add(R.string.match_info_reviews to it) }
    // Debutants are on Squads now, beside the elevens they are part of.
}

/** Referee and third umpire from a backfilled card; the on-field umpires are on the match, its best player on Summary. */
internal fun archivedOfficialRows(info: ArchivedInfo): List<Pair<Int, String>> = buildList {
    info.thirdUmpire?.let { add(R.string.match_info_tv_umpire to it) }
    info.referee?.let { add(R.string.match_info_referee to it) }
}

internal fun extractTossInfo(info: String, status: String): String {
    // Look for "X opted to bat/bowl" patterns
    val tossRegex = Regex("(\\w[\\w\\s]+?)\\s+(opted to|elected to|won the toss and|chose to)\\s+(bat|bowl|field)", RegexOption.IGNORE_CASE)
    val infoMatch = tossRegex.find(info) ?: tossRegex.find(status)
    return infoMatch?.value ?: ""
}

/** Which day of a Test it is, as a number. */
internal fun extractDayInfo(status: String, matchType: String): String {
    if (!matchType.lowercase().contains("test")) return ""
    return DAY.find(status)?.groupValues?.get(1).orEmpty()
}

private val NUMBERED_MATCH = Regex("""(\d+(?:st|nd|rd|th))\s+Match""", RegexOption.IGNORE_CASE)
private val DAY = Regex("""Day\s+(\d+)""", RegexOption.IGNORE_CASE)
