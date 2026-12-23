package com.tanush.bouncer.services

import com.tanush.bouncer.data.remote.AppwriteClient
import com.tanush.bouncer.data.remote.FunctionOutcome
import com.tanush.bouncer.utils.sentryBreadcrumb
import com.tanush.bouncer.utils.sentryCaptureThrottled
import io.sentry.SentryLevel
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tells the backend "a viewer currently has this match open" so bouncer-match-sync can gate
 * its per-ball LLM generation to matches someone is actually watching (idle matches cost nothing).
 *
 * Fire-and-forget in effect — a failed ping only means match-sync skips this match for one cron
 * tick and the next heartbeat heals it — but **not** silent. This was a bare `runCatching {}` with
 * no handler, and the gate it feeds went dead for five days without a single signal: every
 * match-sync run logged "0 with viewers", so only the 45-minute slow tier wrote commentary and the
 * app fell through to rendering raw Cricbuzz text. A heartbeat nobody can see failing is a feature
 * that switches itself off.
 */
object MatchPresenceReporter {
    private const val FUNCTION_ID = "bouncer-api/presence"

    /** How often a watcher re-pings until the server has said, and the bounds of what it may say. */
    private const val DEFAULT_HEARTBEAT_MS = 40_000L
    private const val MIN_HEARTBEAT_MS = 15_000L
    private const val MAX_HEARTBEAT_MS = 90_000L

    /**
     * How long a watcher waits before its next ping. A ping also starts the server's sync, so this is
     * how often a watched match updates. The server sets it (`nextPingMs`) from how much of the
     * month's compute is left: `liveGapMs` in `functions/api/src/presence/presencePlan.js`.
     */
    @Volatile
    var heartbeatMs: Long = DEFAULT_HEARTBEAT_MS
        private set

    /**
     * A match pinged this recently is not pinged again. An open match screen and the Live Update
     * service both heartbeat, so a match that was open and followed cost two executions per heartbeat
     * for one viewer. Shorter than the shortest heartbeat, or a watcher would skip its own next ping.
     */
    internal const val RECENT_PING_MS = MIN_HEARTBEAT_MS - 3_000L

    /** How the server keys a match id: `sanitizeMatchId` in `functions/api/src/presence/presencePlan.js`. */
    private val SERVER_ID_DISALLOWED = Regex("[^a-zA-Z0-9._-]")
    private const val SERVER_ID_MAX_LENGTH = 64

    private val lastAcceptedAt = ConcurrentHashMap<String, Long>()

    /** Replaced in tests. */
    internal var clock: () -> Long = System::currentTimeMillis

    internal fun forgetPings() {
        lastAcceptedAt.clear()
        heartbeatMs = DEFAULT_HEARTBEAT_MS
    }

    internal fun pingedRecently(matchId: String, nowMs: Long): Boolean =
        lastAcceptedAt[matchId]?.let { nowMs - it in 0 until RECENT_PING_MS } == true

    private fun markAccepted(ids: Collection<String>, nowMs: Long) {
        // Followed matches come and go; entries past the window are of no further use.
        lastAcceptedAt.entries.removeAll { nowMs - it.value >= RECENT_PING_MS }
        ids.forEach { lastAcceptedAt[it] = nowMs }
    }

    /** True when the backend accepted the ping; false means match-sync still sees this match as unwatched. */
    suspend fun ping(matchId: String): Boolean {
        if (matchId.isBlank()) return false
        val nowMs = clock()
        if (pingedRecently(matchId, nowMs)) return true
        val accepted = send(JSONObject().put("matchId", matchId).toString(), listOf(matchId))
        markAccepted(accepted, nowMs)
        return matchId in accepted
    }

    /**
     * Every match in [matchIds] in one execution — the Live Update service follows several at once,
     * and one call per match per heartbeat would multiply executions by the number followed.
     *
     * True only when the backend accepted every match named; the ones it did accept are remembered
     * either way, so a followed match that has ended does not cost the others their dedupe window.
     */
    suspend fun pingAll(matchIds: Collection<String>): Boolean {
        val nowMs = clock()
        val named = matchIds.filter { it.isNotBlank() }.distinct()
        if (named.isEmpty()) return false
        val ids = named.filterNot { pingedRecently(it, nowMs) }
        if (ids.isEmpty()) return true
        val accepted = send(JSONObject().put("matchIds", JSONArray(ids)).toString(), ids)
        markAccepted(accepted, nowMs)
        return accepted.containsAll(ids)
    }

    /**
     * Which of [sent] the server says it stamped, from a 2xx body, whose pace [heartbeatMs] takes on.
     *
     * A 2xx alone is not acceptance. The server answers `{ok: false}` with a 200 for a match that is
     * on neither its live nor its upcoming list, and an older server answered a failed write the
     * same way; counting those as accepted is how a real viewer's failed ping read as delivered.
     * `accepted` names the stamped ids in the server's sanitised form; a body with `ok: true` and
     * no list (a server older than that field) accepted all of them.
     */
    internal fun acceptedIds(body: String, sent: Collection<String>): Set<String> {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptySet()
        json.optLong("nextPingMs").takeIf { it > 0 }?.let {
            heartbeatMs = it.coerceIn(MIN_HEARTBEAT_MS, MAX_HEARTBEAT_MS)
        }
        if (!json.optBoolean("ok", false)) return emptySet()
        val list = json.optJSONArray("accepted") ?: return sent.toSet()
        val stamped = (0 until list.length()).map { list.optString(it) }.filter { it.isNotEmpty() }.toSet()
        return sent.filter { serverId(it) in stamped }.toSet()
    }

    /** The id as the server keys it. */
    private fun serverId(matchId: String): String =
        matchId.replace(SERVER_ID_DISALLOWED, "").take(SERVER_ID_MAX_LENGTH)

    /** The ids of [sent] the backend accepted; empty for every failure. */
    private suspend fun send(body: String, sent: List<String>): Set<String> {
        val matchId = sent.joinToString(",")
        return try {
            // Detailed, not `executeFunction`: that flattens a latched EXECUTIONS guard, an
            // uninitialised SDK, a FAILED execution and a 4xx/5xx into one null, and the event this
            // path raises then could not say which. The server side is healthy far more often than
            // not, so the outcome class is the whole diagnosis.
            val outcome = AppwriteClient.executeFunctionDetailed(FUNCTION_ID, body)
            val accepted = if (outcome is FunctionOutcome.Success) acceptedIds(outcome.body, sent) else emptySet()
            if (accepted.isEmpty()) {
                // A breadcrumb, not an event. Every non-2xx way to get here is already reported,
                // once, by `executeFunctionDetailed` under this function's id: an uninitialised SDK,
                // a latched EXECUTIONS guard, a FAILED execution, and "returned HTTP <status>"
                // (ANDROID-3H) — a failed server-side write is a 503 now, so it is among them. The
                // one case it deliberately does not report is the device being offline — and that
                // case alone was most of what this capture raised (ANDROID-3M), because a
                // `captureMessage` never reaches the exception filter that drops it. A 2xx with
                // `ok: false` is the server declining a match it does not list as live or upcoming.
                sentryBreadcrumb(
                    "service.presence",
                    "Presence ping not accepted — match-sync will treat this match as unwatched",
                    SentryLevel.WARNING,
                    mapOf("matchId" to matchId, "outcome" to outcomeLabel(outcome))
                )
            } else {
                sentryBreadcrumb(
                    "service.presence",
                    "Presence ping accepted",
                    SentryLevel.DEBUG,
                    mapOf("matchId" to accepted.joinToString(","), "declined" to (sent - accepted).joinToString(","))
                )
            }
            accepted
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            sentryCaptureThrottled(
                key = "presence.ping.failed",
                message = "Match presence ping failed: ${e.message}",
                data = mapOf("matchId" to matchId)
            )
            emptySet()
        }
    }

    /**
     * Names the failure without carrying a body: an HTTP status is the actionable half, and the
     * response body can hold match text that has no business being a Sentry tag.
     */
    private fun outcomeLabel(outcome: FunctionOutcome): String = when (outcome) {
        is FunctionOutcome.HttpError -> "http_${outcome.statusCode}"
        FunctionOutcome.Unavailable -> "unavailable"
        is FunctionOutcome.Success -> "declined"
    }
}
