package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.SeriesStatsRow
import com.tanush.bouncer.models.SeriesStatsTable

/** No column sorted: the order Cricbuzz ranked the table in. */
internal const val NO_SORT = -1

/**
 * [rows] ordered by figure column [column] (an index into each row's cells), largest first when
 * [descending]. A cell that is not a number ("-", "") sorts last either way; ties keep Cricbuzz's order.
 */
internal fun sortedStatRows(rows: List<SeriesStatsRow>, column: Int, descending: Boolean): List<SeriesStatsRow> {
    if (column < 0) return rows
    val (numeric, other) = rows.map { it to statNumber(it.cells.getOrNull(column)) }.partition { it.second != null }
    val ordered = if (descending) numeric.sortedByDescending { it.second } else numeric.sortedBy { it.second }
    return (ordered + other).map { it.first }
}

/** "1,234", "45*", "52.3%" read as numbers; anything else is null. */
private fun statNumber(cell: String?): Double? =
    cell?.trim()?.trimEnd('*', '%')?.replace(",", "")?.toDoubleOrNull()

/** One lazy-list key per row: the player's id, the index when it is blank, and a suffix on a repeat. */
internal fun statRowKeys(rows: List<SeriesStatsRow>): List<String> {
    val seen = HashSet<String>()
    return rows.mapIndexed { i, row ->
        val base = if (row.playerId.isBlank()) "row_i$i" else "row_${row.playerId}"
        if (seen.add(base)) base else "${base}_i$i"
    }
}

/**
 * Which figure a stat is about, as an index into [figures] (a table's headings after the player's): RUNS for
 * "Most Runs", ECON for "Best Economy". -1 for a stat or a heading Cricbuzz adds later.
 */
internal fun rankedColumn(statType: String, figures: List<String>): Int {
    val names = RANKED_BY[statType] ?: return NO_SORT
    return figures.indexOfFirst { figure -> names.any { it.equals(figure.trim(), ignoreCase = true) } }
}

/** [table] with its figure [column] moved to the front, so it needs no swipe to reach; untouched when -1. */
internal fun rankedFirst(table: SeriesStatsTable, column: Int): SeriesStatsTable {
    if (column <= 0) return table
    fun <T> List<T>.ledBy(index: Int) = if (index in indices) listOf(this[index]) + filterIndexed { i, _ -> i != index } else this
    return table.copy(
        headers = table.headers.take(1) + table.headers.drop(1).ledBy(column),
        rows = table.rows.map { it.copy(cells = it.cells.ledBy(column)) },
    )
}

/** A heading as the table writes it: "Runs" for Cricbuzz's "RUNS", but "SR", "BBI" and "100s" as they are. */
internal fun statHeading(heading: String): String {
    val text = heading.trim()
    val initials = text.length <= INITIALS && text != "AVG"
    return if (initials || text.any { !it.isLetter() || it.isLowerCase() }) text else text.lowercase().replaceFirstChar(Char::uppercase)
}

private const val INITIALS = 3

/** Each stat's heading as Cricbuzz has been seen, or can be expected, to write it. */
private val RANKED_BY: Map<String, Set<String>> = mapOf(
    "mostRuns" to setOf("RUNS"),
    "highestScore" to setOf("HS", "HIGHEST"),
    "highestAvg" to setOf("AVG"),
    "highestSr" to setOf("SR"),
    "mostHundreds" to setOf("100s", "100"),
    "mostFifties" to setOf("50s", "50"),
    "mostNineties" to setOf("90s", "90"),
    "mostFours" to setOf("4s"),
    "mostSixes" to setOf("6s"),
    "mostWickets" to setOf("WKTS", "WKT"),
    "lowestAvg" to setOf("AVG"),
    "bestBowlingInnings" to setOf("BBI", "BEST"),
    "mostFiveWickets" to setOf("5-FERS"),
    "lowestEcon" to setOf("ECON", "ECO"),
    "lowestSr" to setOf("SR"),
)
