package com.tanush.bouncer.ui.screens.news

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.NewsArticleData

internal enum class NewsAgeUnit { Now, Minutes, Hours, Days }

/** How long ago, in the largest unit that fits. [count] is 0 for [NewsAgeUnit.Now]. */
internal data class NewsAge(val unit: NewsAgeUnit, val count: Int)

/** A time still ahead counts as now: the phone's clock and Cricbuzz's need not agree to the minute. */
internal fun newsAgeOf(ageMs: Long): NewsAge = when {
    ageMs < MINUTE_MS -> NewsAge(NewsAgeUnit.Now, 0)
    ageMs < HOUR_MS -> NewsAge(NewsAgeUnit.Minutes, (ageMs / MINUTE_MS).toInt())
    ageMs < DAY_MS -> NewsAge(NewsAgeUnit.Hours, (ageMs / HOUR_MS).toInt())
    else -> NewsAge(NewsAgeUnit.Days, (ageMs / DAY_MS).toInt())
}

/** "1 hour ago". */
@Composable
internal fun newsAgeText(age: NewsAge): String = when (age.unit) {
    NewsAgeUnit.Now -> stringResource(R.string.news_age_now)
    NewsAgeUnit.Minutes -> pluralStringResource(R.plurals.news_age_minutes, age.count, age.count)
    NewsAgeUnit.Hours -> pluralStringResource(R.plurals.news_age_hours, age.count, age.count)
    NewsAgeUnit.Days -> pluralStringResource(R.plurals.news_age_days, age.count, age.count)
}

/** When [article] was published: its age, or the date once it is over a week old. Its source when it carried no time. */
@Composable
internal fun newsAgeText(article: NewsArticleData): String {
    if (!article.publishedTimeKnown) return article.source
    val age = newsAgeOf(System.currentTimeMillis() - article.publishedTime)
    val old = age.unit == NewsAgeUnit.Days && age.count > WEEK_DAYS
    return if (old) article.publishedDate().orEmpty() else newsAgeText(age)
}

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS
private const val WEEK_DAYS = 7
