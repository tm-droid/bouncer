package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.Series
import com.tanush.bouncer.utils.formatEpochDateRange
import java.time.ZoneId

internal const val FILTER_ALL = "All"
internal val SERIES_FILTER_OPTIONS = listOf(FILTER_ALL, "International", "League", "Domestic", "Women")

internal fun filterSeries(allSeries: List<Series>, filter: String): List<Series> = when (filter) {
    "International" -> allSeries.filter { it.category == Series.SeriesCategory.INTERNATIONAL }
    "League" -> allSeries.filter { it.category == Series.SeriesCategory.LEAGUE }
    "Domestic" -> allSeries.filter { it.category == Series.SeriesCategory.DOMESTIC }
    // Independent of category, so a women's T20 league appears under both "League" and "Women".
    "Women" -> allSeries.filter { it.isWomens }
    else -> allSeries
}

/**
 * [series] with its kind read from its name. The current list comes with a kind guessed from a few words, and
 * whatever has none of them is called international: the Ford Trophy and CSA's divisions led the page. One
 * that names no countries is domestic. The archive's kinds are Cricbuzz's own and are left alone.
 */
internal fun withKindFromName(series: Series): Series =
    if (series.category == Series.SeriesCategory.INTERNATIONAL && !BETWEEN_COUNTRIES.containsMatchIn(series.name)) {
        series.copy(category = Series.SeriesCategory.DOMESTIC)
    } else {
        series
    }

/** "England A", "England Lions" or an under-19 side: a country's cricket, but not its first team's. */
internal fun isReserveSeries(name: String): Boolean = RESERVE_SIDE.containsMatchIn(name)

private val BETWEEN_COUNTRIES = Regex(
    """\btour of\b|\bvs?\b|\bICC\b|\bACC\b|\bWorld\b|\bAsian?\b|\bAshes\b|\bGames\b|Continental|Europe|Champions Trophy|""" +
        """\bTri[- ]?(?:Series|Nations?)\b|Quadrangular""",
    RegexOption.IGNORE_CASE,
)
private val RESERVE_SIDE = Regex("""\bA\b|\bLions\b|\bU-?19\b|\b[Uu]nder[- ]19\b|\bEmerging\b|\bRising\b|\bXI\b""")

/**
 * What kind of series it is, for a row with nothing better to say. Category and women's cricket are separate
 * axes, so a women's T20 league reads "League, women" rather than having to pick one.
 */
internal fun seriesLabelOf(series: Series): String {
    val category = when (series.category) {
        Series.SeriesCategory.INTERNATIONAL -> "International"
        Series.SeriesCategory.LEAGUE -> "League"
        Series.SeriesCategory.DOMESTIC -> "Domestic"
    }
    return if (series.isWomens) "$category, women" else category
}

/**
 * "7 Aug – 20 Sep 2026" from the series' start and end.
 *
 * Cricbuzz sends both as epoch-millisecond strings, which the card used to print verbatim. A value
 * that is not a number is shown as it came, and a missing end shows the start alone.
 */
internal fun seriesDatesOf(series: Series, zone: ZoneId = ZoneId.systemDefault()): String =
    formatEpochDateRange(series.startDate, series.endDate, zone)
