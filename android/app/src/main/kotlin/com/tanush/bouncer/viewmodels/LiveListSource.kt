package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.CricketRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.CricBuzzScraper
import com.tanush.bouncer.utils.sentryBreadcrumb
import io.sentry.Sentry
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * How old the server's Live list may be before Home stops trusting it. `match-sync` rewrites the
 * file at least every two minutes (`REFRESH_FLOOR_LIVE_MS`) and every minute the scores move, so
 * past five minutes the function has stopped, not merely skipped an unchanged run. Generous on
 * purpose: the age is the device clock against the server's, and a phone a minute or two off must
 * not fall back to scraping every minute.
 */
internal const val PUBLISHED_LIST_MAX_AGE_MS = 300_000L

/**
 * The on-device scrape is a fallback, rate-limited to one attempt this often per ViewModel,
 * failed attempts included. It used to be the Live list's only source, on a six-second poll.
 */
internal const val FALLBACK_SCRAPE_MIN_INTERVAL_MS = 60_000L

/**
 * Bound on OkHttp's cache for the published file. Home polls once a minute and the server writes at
 * most once a minute, so anything under the poll interval makes each poll see the newest file.
 */
internal const val PUBLISHED_LIST_HTTP_MAX_AGE_S = 30

internal enum class LiveListSource {
    /** The server's list, fresh. */
    PUBLISHED,

    /** Scrape Cricbuzz on the device: the server's list is missing or stale and no scrape is recent. */
    SCRAPE,

    /**
     * The server's list although it is stale: a scrape was tried under a minute ago. Served only
     * when nothing is on screen, since storing it would stamp a frozen list as just fetched.
     */
    STALE_PUBLISHED,

    /** Nothing new to serve: no server list, and a scrape was tried under a minute ago. */
    KEEP_CURRENT,
}

/**
 * Where Home's Live list comes from this poll.
 *
 * @param publishedAgeMs age of the server's file by the device clock, or null when it could not be
 *   read. A negative age (the device clock behind the server's) reads as fresh.
 * @param msSinceLastScrape time since the last on-device scrape was attempted, or null for never.
 */
internal fun chooseLiveListSource(publishedAgeMs: Long?, msSinceLastScrape: Long?): LiveListSource = when {
    publishedAgeMs != null && publishedAgeMs <= PUBLISHED_LIST_MAX_AGE_MS -> LiveListSource.PUBLISHED
    msSinceLastScrape == null || msSinceLastScrape >= FALLBACK_SCRAPE_MIN_INTERVAL_MS -> LiveListSource.SCRAPE
    publishedAgeMs != null -> LiveListSource.STALE_PUBLISHED
    else -> LiveListSource.KEEP_CURRENT
}

/** The server's Live list, mapped to the app's model, and when the server wrote it. */
class PublishedLiveList internal constructor(val matches: List<CricketMatch>, val fetchedAtMs: Long)

/**
 * The `live-matches` file `bouncer-match-sync` publishes every minute, as [CricketMatch]es, or null
 * when it cannot be read or predates summaries that name both sides.
 */
suspend fun readPublishedLiveList(): PublishedLiveList? = readPublishedLiveList(CricBuzzScraper())

// Off the caller's thread: Home calls this from viewModelScope (Main), and the JSON decode and the
// mapping of up to 40 matches are the cost.
internal suspend fun readPublishedLiveList(scraper: CricBuzzScraper): PublishedLiveList? = withContext(Dispatchers.IO) {
    readAndMapPublishedLive(scraper)
}

private suspend fun readAndMapPublishedLive(scraper: CricBuzzScraper): PublishedLiveList? {
    val published = CricketRepository.getPublishedMatches("live", PUBLISHED_LIST_HTTP_MAX_AGE_S) ?: return null
    val summaries = published.response.matches
    val matches = summaries.mapNotNull(scraper::matchOfPublished)
    if (matches.size != summaries.size) {
        // A file written before summaries carried their sides. Half a list would read as matches
        // having ended, so the whole file is treated as unreadable and the caller falls back.
        sentryBreadcrumb(
            "live.list",
            "Published live list has summaries without sides",
            SentryLevel.WARNING,
            mapOf("summaries" to summaries.size, "usable" to matches.size),
        )
        return null
    }
    return PublishedLiveList(matches, published.fetchedAtMs)
}

/**
 * [fresh], a match from the server's list, with what that list does not carry taken from a copy of
 * the same match this device scraped: the venue, the toss, the umpires and Cricbuzz's own crest.
 * A match usually reaches Live from Upcoming or from the saved list, both scraped, so this keeps a
 * row from losing its ground and crest the moment its source changes.
 */
internal fun withCarriedOverDetails(fresh: CricketMatch, previous: CricketMatch?): CricketMatch {
    if (previous == null) return fresh
    return fresh.copy(
        venue = fresh.venue.ifBlank { previous.venue },
        tossWinner = fresh.tossWinner ?: previous.tossWinner,
        tossDecision = fresh.tossDecision ?: previous.tossDecision,
        umpire1 = fresh.umpire1 ?: previous.umpire1,
        umpire2 = fresh.umpire2 ?: previous.umpire2,
        teams = fresh.teams.map { team ->
            val crest = previous.teams
                .firstOrNull { it.teamId.isNotBlank() && it.teamId == team.teamId }
                ?.logoUrl
            if (crest != null) team.copy(logoUrl = crest) else team
        },
    )
}

/**
 * Home's Live list: the server's published file first, the on-device scrape only when that file is
 * missing or stale, and then at most once every [FALLBACK_SCRAPE_MIN_INTERVAL_MS].
 *
 * Serialised, so a poll tick, a resume fetch and a pull-to-refresh landing together cannot each
 * decide that a scrape is due.
 */
internal class LiveListLoader(
    private val readPublished: suspend () -> PublishedLiveList?,
    private val scrape: suspend () -> List<CricketMatch>,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var lastScrapeAtMs: Long? = null

    /**
     * The list to show, or null when nothing newer than what is on screen is available.
     *
     * @param known matches this device already holds, by id, to carry details over from.
     * @param holdsList whether a Live list is already on screen. A stale server list replaces
     *   nothing then: it would be stored as just fetched, and the list's age would read as fresh.
     * @throws Exception from the scrape when it fails, unless a stale server list is served instead.
     */
    suspend fun load(known: Map<String, CricketMatch>, holdsList: Boolean): List<CricketMatch>? = mutex.withLock {
        val published = readPublished()
        val now = nowMs()
        val source = chooseLiveListSource(
            publishedAgeMs = published?.let { now - it.fetchedAtMs },
            msSinceLastScrape = lastScrapeAtMs?.let { now - it },
        )
        when (source) {
            LiveListSource.PUBLISHED -> published?.let { carryOver(it, known) }
            LiveListSource.STALE_PUBLISHED -> published?.takeUnless { holdsList }?.let {
                sentryBreadcrumb("live.list", "Serving a stale published live list", SentryLevel.WARNING,
                    mapOf("ageMs" to now - it.fetchedAtMs))
                carryOver(it, known)
            }
            LiveListSource.SCRAPE -> scrapeOrStale(published, holdsList, known, now)
            LiveListSource.KEEP_CURRENT -> null
        }
    }

    /** Scrapes; if that fails, serves [published] instead when nothing is on screen. */
    private suspend fun scrapeOrStale(
        published: PublishedLiveList?,
        holdsList: Boolean,
        known: Map<String, CricketMatch>,
        now: Long,
    ): List<CricketMatch> {
        lastScrapeAtMs = now
        Sentry.metrics().count("live.list.fallback_scrape", 1.0)
        sentryBreadcrumb(
            "live.list",
            if (published == null) "Published live list unreadable; scraping on device"
            else "Published live list stale; scraping on device",
            SentryLevel.WARNING,
            published?.let { mapOf("publishedAgeMs" to now - it.fetchedAtMs) }.orEmpty(),
        )
        return try {
            scrape()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The scraper has already reported what it could not fetch. With nothing on screen a
            // list a few minutes old beats an error; otherwise the failure stands, and the stale
            // banner says so over the list already shown.
            if (published == null || holdsList) throw e
            sentryBreadcrumb("live.list", "Fallback scrape failed; serving the stale published list",
                SentryLevel.WARNING, mapOf("error" to e.javaClass.simpleName))
            carryOver(published, known)
        }
    }

    private fun carryOver(published: PublishedLiveList, known: Map<String, CricketMatch>): List<CricketMatch> =
        published.matches.map { withCarriedOverDetails(it, known[it.id]) }
}
