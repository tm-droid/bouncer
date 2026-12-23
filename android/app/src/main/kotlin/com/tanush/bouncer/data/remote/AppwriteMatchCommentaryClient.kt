package com.tanush.bouncer.data.remote

import com.tanush.bouncer.ApiKeys
import com.tanush.bouncer.models.TimelineEventType
import io.appwrite.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One commentary line plus what actually happened on the delivery.
 *
 * [event] is `bouncer-match-sync`'s verdict, classified from the RAW Cricbuzz text *before* the
 * line was rewritten into broadcast prose. It has to travel as data because it is not recoverable
 * from [text]: the rewrite turns a four into "races away to the rope", so the `\bFOUR\b` regex the
 * commentary filters used to rely on matched only the rows where generation failed and the raw text
 * was written through.
 *
 * Three distinct states, and the difference between the last two is the point:
 *  - `WICKET` / `SIX` / `FOUR` — the server saw it.
 *  - [TimelineEventType.OTHER] — the server saw an ordinary delivery. Not a boundary, full stop.
 *  - `null` — the server never had an opinion: a scraped fallback line, or a row written before
 *    the `event` column existed. Only here do callers fall back to text classification.
 *
 * Collapsing the last two would undo the fix: a dot ball with no verdict sends the filter back to
 * searching broadcast prose for the word "six", which is a word commentators write about the
 * target score. See `CommentaryEntry.eventType`.
 */
/**
 * @param ball the server's own ball label for this delivery — `"18.5"`, or The Hundred's
 *   `"Ball 72"` — straight off the row's `ball` column, and null for a row that has none (an
 *   on-device scrape fallback, or a row written before the column existed).
 *
 *   The UI used to re-derive this by regexing the prose for a leading `18.5`, which only works
 *   when the line carries the prefix. `bouncer-match-sync` adds it on the AI path but writes raw
 *   Cricbuzz text unprefixed when the provider chain produces nothing, and that passthrough is the
 *   dominant path in production — so the over and ball number simply vanished from those rows.
 *   Reading the column the server already writes fixes every row, past and future, and is the only
 *   thing that can work for `Ball 72`, which no over-shaped regex will ever match.
 */
data class CommentaryEntry(
    val text: String,
    val event: TimelineEventType?,
    val ball: String? = null,
    /**
     * The row's `sort_key`, which is what the feed is ordered by. Null for a line that did not come
     * from the table (the on-device scrape fallback), which sorts as newest.
     */
    val sortKey: Double? = null,
    /**
     * Total runs off the delivery, extras included — `bouncer-match-sync`'s reading of Cricbuzz's
     * own outcome clause, taken before the line was rewritten.
     *
     * Null is **not** zero. It means no verdict: a row written before the column existed, a scrape
     * fallback line, or a clause the server did not recognise. The commentary tab draws no result
     * pill for a null, because the alternative is what this column was added to stop — the number
     * does not survive the rewrite ("1 run" becomes "scampers through for a single"), `event` is
     * four-valued and cannot carry it, and the device's prose fallback defaulted to 0, so every
     * single rendered as a dot ball and an over of six of them rendered as a MAIDEN.
     */
    val runs: Int? = null,
    /**
     * The kind of delivery, where it is not an ordinary one: `WIDE`, `NOBALL`, `BYE`, `LEGBYE` —
     * `bouncer-match-sync`'s reading of Cricbuzz's outcome clause, taken before the rewrite.
     *
     * Null is "no verdict", not "ordinary delivery", exactly as for [runs] and [event]. It travels
     * as data because the rewrite destroys it: a wide reads "strays down leg", so the commentary
     * tab's `text.contains("wide")` test was the same guess-from-prose failure that put a dot ball
     * on every single. Only where this is null does the tab fall back to reading the text.
     */
    val extra: String? = null,
    /**
     * Which innings this delivery belongs to, from the row's `innings` column, or null for a line
     * that did not come from the table.
     *
     * The feed is ordered by wall clock, which is correct and is not the same as cricket order: a
     * Test's third innings over 60 is genuinely NEWER than its second innings over 80. Without this
     * the commentary tab had nothing to say so with, and re-sorted the whole feed by over number to
     * compensate — which is what put over 89 immediately above over 83 and a wicket at 60.2 above
     * one at 80.5.
     *
     * Historical rows carry `bouncer-match-sync`'s write-time innings, which is the innings being
     * batted when the row was WRITTEN, so an innings tail written after the change is mislabelled.
     * Treat a change in this value as a divider, never as a sort key.
     */
    val innings: Int? = null,
)

data class CommentaryEvent(
    val matchId: String,
    val commentary: String,
    val sortKey: Double,
    val event: TimelineEventType?,
    val ball: String? = null,
    val runs: Int? = null,
    val extra: String? = null,
    val innings: Int? = null,
)

/**
 * One `match-commentary` row as a feed line, or null for a row with no commentary text.
 *
 * Also how an archived row is read (`ArchivedMatch.commentary`): the archive keeps the table's
 * column names so both go through this one mapping.
 */
internal fun commentaryEntryOf(data: Map<String, Any?>): CommentaryEntry? {
    val text = (data["commentary"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return CommentaryEntry(
        text = text,
        event = parseCommentaryEvent(data["event"] as? String),
        ball = (data["ball"] as? String)?.takeIf { it.isNotBlank() },
        sortKey = (data["sort_key"] as? Number)?.toDouble(),
        runs = (data["runs"] as? Number)?.toInt(),
        extra = (data["extra"] as? String)?.takeIf { it.isNotBlank() },
        innings = (data["innings"] as? Number)?.toInt(),
    )
}

/** The same line as a realtime event, or null for a line with no `sort_key` (it has no identity). */
internal fun CommentaryEntry.toEvent(matchId: String): CommentaryEvent? =
    sortKey?.let { CommentaryEvent(matchId, text, it, event, ball, runs, extra, innings) }

/**
 * Parse the `event` column. Unknown or absent values are null, never a throw: the column is a
 * string rather than an enum precisely so a server-side vocabulary change degrades to "the client
 * will classify this one from text" instead of failing the write and losing the commentary.
 */
internal fun parseCommentaryEvent(raw: String?): TimelineEventType? = when (raw) {
    "WICKET" -> TimelineEventType.WICKET
    "SIX" -> TimelineEventType.SIX
    "FOUR" -> TimelineEventType.FOUR
    "NONE" -> TimelineEventType.OTHER
    else -> null
}

// A Test day is ~90 overs and `match-commentary` now stores every delivery, so 60 rows could not
// hold a session, let alone an innings — the tab showed a window narrower than the over groups it
// was drawing. Reads bill per row returned, and at ~2% of the plan's monthly read budget this is
// affordable; `olderThan` pages beyond it rather than raising it further.
internal const val FEED_LIMIT = 150

// The FIRST page is deliberately smaller than the ones behind it.
//
// Reads bill per row RETURNED, so opening a match cost 150 of them — about 25 overs — no matter
// what the reader wanted. The common case by far is a glance at the last over or two, and that
// glance was paying for a session it never scrolled to. 48 rows is ~8 overs of ordinary cricket,
// and a third of the reads.
//
// It does NOT make the page's over groups whole: a page boundary always cuts the oldest over, and
// 48 rows is 8 overs only if nobody bowls an extra. That is safe rather than lucky — `overTotalRuns`
// and `isMaidenOver` state a figure only for six legal deliveries, so the part-over at the seam
// says nothing it cannot support, and the next page rejoins it into one block.
//
// Someone who does scroll back pays nothing extra per row — the first tap fetches a full FEED_LIMIT
// page, so reading deep costs what it always did and only the entry price moved.
private const val FIRST_PAGE_LIMIT = 48

// Every column `queryRows` reads. A name here that the table lacks fails the query, which the
// fallback ladder would then serve degraded — add the column to the table before listing it.
private val SELECTED_COLUMNS = listOf("commentary", "event", "ball", "sort_key", "runs", "extra", "innings")

/**
 * Rows to ask for. The first page of a feed is [FIRST_PAGE_LIMIT]; everything else is [FEED_LIMIT].
 *
 * @param olderThan the page's `sort_key` cursor — null is the first page.
 * @param degraded true for a rung below [FeedOrder.SORT_KEY]. Those rungs cannot page at all (the
 *   cursor filters on `sort_key`, the very attribute whose index is missing), so the one page they
 *   serve is the whole feed that reader will get — it is sized as a deep page, not an entry one.
 */
internal fun commentaryPageLimit(olderThan: Double?, degraded: Boolean = false): Int =
    if (olderThan == null && !degraded) FIRST_PAGE_LIMIT else FEED_LIMIT

/** One feed query: a match, an optional cursor either side, an order, a page size, the columns read. */
private fun feedQueries(matchId: String, order: FeedOrder, olderThan: Double?, newerThan: Double?): List<String> =
    buildList {
        add(Query.equal("match_id", matchId))
        if (olderThan != null) add(Query.lessThan("sort_key", olderThan))
        if (newerThan != null) add(Query.greaterThan("sort_key", newerThan))
        when (order) {
            FeedOrder.SORT_KEY -> add(Query.orderDesc("sort_key"))
            FeedOrder.CREATED_AT -> add(Query.orderDesc("\$createdAt"))
            FeedOrder.NONE -> Unit
        }
        // A catch-up is sized as a deep page: it replaces whatever the socket missed.
        add(Query.limit(if (newerThan != null) FEED_LIMIT else pageLimitFor(order, olderThan)))
        // Bandwidth only — reads still bill per row. Skips `provider`, `ai_generated`,
        // `created_at` and `match_id`, which nothing on the device reads.
        add(Query.select(SELECTED_COLUMNS))
    }

private fun pageLimitFor(order: FeedOrder, olderThan: Double?): Int =
    commentaryPageLimit(olderThan, degraded = order != FeedOrder.SORT_KEY)

// One page of a match's wickets, or of its boundaries, asked for by the `event` column.
//
// The Wickets and Boundaries chips used to filter the LOADED feed, which opens at 48 rows — so a
// reader saw the last eight overs' events and had no way to the rest, because "load earlier" is
// offered under All. Reads bill per row returned: a T20's wickets are 10-20 rows and its boundaries
// 40-70, where paging the whole match in to find them is ~250. 60 holds every wicket of any match
// and most limited-overs boundary lists in one page; a Test's boundaries page behind it.
internal const val COMMENTARY_EVENT_PAGE_LIMIT = 60

/**
 * One event-filtered query: a match, the `event` values wanted, an optional cursor.
 *
 * No index of its own. `idx_match_sort` (`match_id`, `sort_key`) narrows to one match's rows in
 * feed order and `event` is tested over those — measured on the live table on 2026-10-04.
 */
internal fun commentaryEventQueries(matchId: String, events: List<String>, olderThan: Double?): List<String> =
    buildList {
        add(Query.equal("match_id", matchId))
        add(Query.equal("event", events))
        if (olderThan != null) add(Query.lessThan("sort_key", olderThan))
        add(Query.orderDesc("sort_key"))
        add(Query.limit(COMMENTARY_EVENT_PAGE_LIMIT))
        add(Query.select(SELECTED_COLUMNS))
    }

/**
 * What a page is ordered by, which is also the ladder it degrades down.
 *
 * [SORT_KEY] is the feed's real order and needs a user index. [CREATED_AT] is the rung below it:
 * `$createdAt` is a built-in and is always orderable, so it still returns the NEWEST rows when that
 * index is missing. [NONE] returns rows in whatever order Appwrite has them — creation order, i.e.
 * the OLDEST of the match — which the client-side sort then presents newest-first. That last rung
 * is a genuinely wrong window presented as the right one, so it exists only as the last resort
 * before a blank feed, and the rung above it is what should answer.
 */
private enum class FeedOrder(val queryName: String) {
    SORT_KEY("commentary.ordered"),
    CREATED_AT("commentary.created"),
    NONE("commentary.unordered"),
}

// Reads the server-generated per-ball commentary feed (written by bouncer-match-sync)
// for a single match, and exposes an app-lifetime Realtime stream of new lines. The
// on-device scrape is gone — this is the sole source of match-detail commentary.
// The Realtime channel is table-wide (started once); ViewModels filter [events] by matchId.
object AppwriteMatchCommentaryClient : AppwriteTableClient("AppwriteMatchCommentary") {
    private const val TABLE_ID = "match-commentary"

    fun initialize() {
        initTable(ApiKeys.appwriteAiCacheDbId, TABLE_ID)
    }

    // Newest-first list of commentary lines for the match. Null when the table could not be read
    // (not ready, guard blocked, every fallback rung failed) — distinct from an empty list, which
    // is a read that succeeded and found no rows for this match.
    suspend fun getForMatch(matchId: String): List<CommentaryEntry>? = fetchPage(matchId, olderThan = null)

    /**
     * The next page back, strictly older than [olderThan].
     *
     * Paged on `sort_key` rather than a cursor id: the id is `sha256("$matchId:$timestamp")` and
     * means nothing in sort order, whereas the key the feed is ordered by is already in hand from
     * the last row on screen. Reads bill per row, so a page is only fetched when a reader asks for
     * one.
     *
     * Null when the read failed, which is not "there is nothing older".
     */
    suspend fun getOlderThan(matchId: String, olderThan: Double): List<CommentaryEntry>? =
        fetchPage(matchId, olderThan)

    /**
     * Rows strictly newer than [newerThan], newest-first, capped at one deep page — what the feed
     * missed while its socket was down. Bills only the rows missed, where re-reading the first page
     * would bill all of it. Only the `sort_key` rung: the fallbacks cannot filter on the attribute
     * whose index just failed, and a missed-rows catch-up is not worth an arbitrary window.
     */
    suspend fun getNewerThan(matchId: String, newerThan: Double): List<CommentaryEntry> =
        getNewerThanOrNull(matchId, newerThan).orEmpty()

    /**
     * [getNewerThan], but null when the read failed (not ready, guard blocked, query error) rather
     * than empty, for a caller that must not take a failure for "nothing new".
     */
    suspend fun getNewerThanOrNull(matchId: String, newerThan: Double): List<CommentaryEntry>? {
        if (!isReady) return null
        return withContext(Dispatchers.IO) {
            runCatching { queryRows(matchId, FeedOrder.SORT_KEY, olderThan = null, newerThan = newerThan) }
                .onFailure { logSilentFailure("Commentary catch-up fetch failed", it) }
                .getOrNull()
        }
    }

    /**
     * The match's rows whose `event` is one of [events], newest-first, one page strictly older than
     * [olderThan] (or the newest page). Null when the read failed, which a caller must not take for
     * "this match has none".
     *
     * Only the `sort_key` rung, like [getNewerThan]: a page in any other order cannot be paged
     * behind, and the caller still has the loaded feed to filter.
     */
    suspend fun getEvents(matchId: String, events: List<String>, olderThan: Double? = null): List<CommentaryEntry>? {
        if (!isReady) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val queries = commentaryEventQueries(matchId, events, olderThan)
                guardedRead("commentary.events") {
                    it.listRows(databaseId = dbId, tableId = tableId, queries = queries)
                }?.rows?.mapNotNull { row -> commentaryEntryOf(row.data) }
            }.onFailure { logSilentFailure("Commentary event fetch failed", it) }.getOrNull()
        }
    }

    private suspend fun fetchPage(matchId: String, olderThan: Double?): List<CommentaryEntry>? {
        if (!isReady) return null
        return withContext(Dispatchers.IO) {
            // Ordering on sort_key needs a user index; without it the query 400s. Degrade one rung
            // at a time rather than straight to an unordered fetch — `$createdAt` needs no index
            // and still answers with the newest rows, where an unordered fetch answers with the
            // oldest and says nothing about it.
            runCatching {
                queryRows(matchId, FeedOrder.SORT_KEY, olderThan)
            }.recoverCatching { e ->
                logSilentFailure("Commentary sort_key fetch failed; retrying on \$createdAt", e)
                // A degraded rung cannot page — the cursor filters on sort_key, which is the
                // attribute that just failed — so it only ever serves the first page. A caller
                // asking for older lines gets nothing rather than an arbitrary page presented as
                // "older".
                if (olderThan != null) emptyList() else queryRows(matchId, FeedOrder.CREATED_AT, null)
            }.recoverCatching { e ->
                logSilentFailure("Commentary \$createdAt fetch failed; retrying unordered", e)
                if (olderThan != null) emptyList() else queryRows(matchId, FeedOrder.NONE, null)
            }.onFailure { e ->
                logSilentFailure("Commentary feed fetch failed", e)
            }.getOrNull()
        }
    }

    private suspend fun queryRows(
        matchId: String,
        order: FeedOrder,
        olderThan: Double?,
        newerThan: Double? = null,
    ): List<CommentaryEntry>? {
        val queries = feedQueries(matchId, order, olderThan, newerThan)
        val rows = guardedRead(order.queryName) {
            it.listRows(databaseId = dbId, tableId = tableId, queries = queries)
        }?.rows ?: return null
        // Every rung but SORT_KEY is sorted client-side: $createdAt is close to sort_key order but
        // is not it, and NONE is not ordered at all.
        val sorted = if (order == FeedOrder.SORT_KEY) {
            rows
        } else {
            rows.sortedByDescending { (it.data["sort_key"] as? Number)?.toDouble() ?: 0.0 }
        }
        return sorted.mapNotNull { row -> commentaryEntryOf(row.data) }
    }

    /**
     * New commentary lines for one match, for as long as the flow is collected.
     *
     * Row ids here are `sha256("$matchId:$timestamp")`, unknowable client-side, and Appwrite has no
     * query-filtered channels — so unlike the detail client this must use the table channel and
     * filter locally. The lever is therefore DURATION, not selectivity: the socket is held only
     * while a match-detail screen is alive instead of for the whole process. Concurrent collectors
     * share one socket via the base class refcount.
     */
    fun observeCommentary(matchId: String): Flow<CommentaryEvent> = callbackFlow {
        if (!isReady) {
            close()
            return@callbackFlow
        }
        val handle = acquireChannel(tableChannel()) { response ->
            val isWrite = response.events.any { it.contains(".create") || it.contains(".update") }
            if (!isWrite) return@acquireChannel
            @Suppress("UNCHECKED_CAST")
            val payload = response.payload as? Map<String, Any> ?: return@acquireChannel
            if (payload["match_id"] as? String != matchId) return@acquireChannel
            val commentary = (payload["commentary"] as? String)?.takeIf { it.isNotBlank() }
                ?: return@acquireChannel
            val sortKey = (payload["sort_key"] as? Number)?.toDouble() ?: 0.0
            val event = parseCommentaryEvent(payload["event"] as? String)
            val ball = (payload["ball"] as? String)?.takeIf { it.isNotBlank() }
            val runs = (payload["runs"] as? Number)?.toInt()
            val extra = (payload["extra"] as? String)?.takeIf { it.isNotBlank() }
            val innings = (payload["innings"] as? Number)?.toInt()
            trySend(CommentaryEvent(matchId, commentary, sortKey, event, ball, runs, extra, innings))
        }
        awaitClose { handle.close() }
    }
}
