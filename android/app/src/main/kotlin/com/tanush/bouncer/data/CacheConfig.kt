package com.tanush.bouncer.data

object CacheConfig {
    const val AI_CACHE_TTL_MS = 3_600_000L       // 1 hour
    const val HIGHLIGHTS_FRESHNESS_MS = 3_600_000L // 1 hour
    // Spacing between two *page runs* while a backlog is still draining. The 1-hour freshness
    // marker is only recorded once the drain finishes, so without this every match-detail open
    // issued another full page run and a single one of those can reach
    // READ_GUARD_MAX_READS_PER_MINUTE on its own — pausing DB_READ app-wide for five minutes.
    const val HIGHLIGHTS_DRAIN_INTERVAL_MS = 300_000L // 5 minutes
    // Sentinel for Room DB rows that should never expire (completed-match commentary).
    // Long.MAX_VALUE > any cutoffMs query → always returned by getCommentary().
    const val AI_CACHE_PERMANENT_TIMESTAMP = Long.MAX_VALUE
    const val PLAYER_FORM_TTL_MS = 24 * 3_600_000L // 24 hours
    const val PLAYER_PROFILE_TTL_MS = 7L * 24 * 3_600_000L // 7 days — mirrors Room worker TTL
    // 2.5 min: Appwrite poll-live-matches runs every 1 min; 150s gives a half-cycle buffer
    // so a slow or skipped run doesn't immediately mark the cache stale.
    const val MATCH_CACHE_TTL_MS = 150_000L

    // In-memory TTLs for the raw match-list response (MatchesResponseCache), checked BEFORE the
    // Appwrite Storage download rather than after it. Both sit above the backend cron's 1-minute
    // write cadence, so a caller asking more often than that stops re-downloading bytes it has.
    const val MATCHES_RESPONSE_TTL_LIVE_MS = 30_000L
    const val MATCHES_RESPONSE_TTL_STATIC_MS = 600_000L // upcoming/recent change a few times a day

    /**
     * How old a downloaded `{type}-matches` file may be before the device treats it as stale.
     *
     * Stale no longer means discarded. `CricketRepository` serves the file anyway and simply does
     * not cache it, so the next call retries the download — showing a slightly old list beats
     * showing none. It used to mean "fall through to the Vercel API", which was a second scraper
     * hosted separately for data Appwrite already had.
     *
     * Per-type because `bouncer-poll-live-matches` only rewrites a file when its content actually
     * changed or its refresh floor elapsed — fixtures legitimately sit unchanged for hours. A single
     * 150s bound (the old [MATCH_CACHE_TTL_MS]) would mark every unchanged upcoming/recent file
     * stale. Each value sits above the server's floor for that type so a file written exactly at
     * the floor is still accepted.
     */
    fun matchStorageMaxAgeMs(type: String): Long =
        if (type.lowercase() == "live") LIVE_STORAGE_MAX_AGE_MS else STATIC_STORAGE_MAX_AGE_MS

    const val LIVE_STORAGE_MAX_AGE_MS = 180_000L // server floor 120s + headroom
    const val STATIC_STORAGE_MAX_AGE_MS = 900_000L // server floor 600s + headroom
    // Appwrite Realtime reconnect backoff (exponential + jittered, reset on successful subscribe).
    const val REALTIME_RECONNECT_MIN_MS = 2_000L
    const val REALTIME_RECONNECT_MAX_MS = 60_000L
    // How often a subscribed client wakes to check that its socket is still delivering events.
    const val REALTIME_HEARTBEAT_MS = 300_000L // 5 minutes

    // Grace period before a channel with no remaining subscribers is actually closed. Without it a
    // screen rotation or tab switch tears the websocket down and re-handshakes it every time a
    // ViewModel is recreated.
    const val REALTIME_LINGER_MS = 30_000L

    // How long the app must stay backgrounded before the always-on subscriptions are dropped.
    // Long enough that switching out to reply to a message does not churn the sockets.
    const val REALTIME_BACKGROUND_GRACE_MS = 60_000L
    // Silence beyond this is treated as a dead socket and forces a resubscribe. Generous, because
    // silence is ambiguous: a channel with no live match is quiet for legitimate reasons, and a
    // resubscribe costs a websocket handshake but no billed reads.
    const val REALTIME_STALE_TIMEOUT_MS = 1_800_000L // 30 minutes
    // Appwrite sentinel for rows that should never expire (completed-match commentary).
    const val AI_CACHE_PERMANENT_EXPIRY_ISO = "2099-01-01T00:00:00.000Z"
    // Any expiry more than a year out is treated as the permanent sentinel on read.
    const val AI_CACHE_PERMANENT_THRESHOLD_MS = 365L * 24 * 60 * 60 * 1000
    const val AI_CACHE_MAX_PERMANENT_ENTRIES = 500
    const val AI_CACHE_EVICTION_BATCH = 50
    // Local Room ceiling for ai_commentary_cache, evicted least-recently-accessed first.
    // Permanent rows carry AI_CACHE_PERMANENT_TIMESTAMP, so the time-based deleteExpired() can
    // never touch them — without a row ceiling the table grows for the life of the install.
    const val AI_CACHE_MAX_ROWS = 2_000
    // Remote permanent-row eviction costs two billed list reads, so it is amortised rather than
    // run on every permanent write (a completed match writes one row per ball).
    const val AI_CACHE_EVICTION_CHECK_EVERY_N_WRITES = 25
    // Replay of permanent rows whose Appwrite mirror was dropped (write breaker open, network
    // failure). Bounded per pass and spaced out: the trigger is a breaker CLOSING, so an unbounded
    // drain would spike the very write window that was just unblocked. A batch is half of
    // WRITE_GUARD_MAX_WRITES_PER_MINUTE, leaving the rest for live traffic. A pass that does not
    // drain the backlog is not a loss — rows keep syncedAt = null and the next breaker-close or
    // app start resumes. (It was 50 against a 100/minute cap until the write caps were lowered
    // on 2026-12-16; 50 at the new 30/minute cap would trip it on its own.)
    const val AI_CACHE_REPLAY_BATCH = 15
    const val AI_CACHE_REPLAY_SPACING_MS = 200L
    // Appwrite read-budget guard (402 limit_databases_reads_exceeded protection).
    // Breaker is a latch: once open, a single probe read is allowed only every 6h —
    // the org read budget resets monthly, so fast retries are pointless and billed.
    const val READ_GUARD_PROBE_INTERVAL_MS = 21_600_000L // 6 hours
    const val READ_GUARD_REPORT_INTERVAL_MS = 21_600_000L // Sentry re-alert at most every 6h per reason
    // Rate caps are counted over SLIDING windows. Fixed windows let 2x the cap through across a
    // boundary — 199 reads at t=59s plus 200 at t=61s is 399 reads in two seconds, untripped.
    //
    // Note these are billed-row counts, not call counts: recordSuccess(rows) charges a limit(100)
    // page as 100. A paging loop therefore gets ~2 pages per minute, not ~100. (An earlier comment
    // here claimed ~100 pages fit under this cap; that was wrong by 50x.)
    //
    // 400, raised from 200 on 2026-09-15. The app's largest legitimate single read is a
    // commentary page, AppwriteMatchCommentaryClient.FEED_LIMIT = 150 rows — which since
    // 2026-09-17 is a page the reader tapped for, not the first paint (FIRST_PAGE_LIMIT = 48).
    // At 200 a reader who opened two matches in a minute — or one match while the highlights
    // drain ran its 100-row page — crossed the cap and paused EVERY Appwrite read app-wide for
    // five minutes (ANDROID-44, ANDROID-4G; the two reports name highlights.page and
    // commentary.ordered because the cap is per-quota and app-wide, so the name is only
    // whoever crossed the line, not whoever spent the budget). Ordinary use must not trip a
    // cap whose purpose is catching a runaway loop.
    const val READ_GUARD_MAX_READS_PER_MINUTE = 400

    // 600, lowered from 1,500 on 2026-12-16 (Appwrite audit H4). The Free plan's 500k reads a
    // month is ~694 an hour for the WHOLE project, match-sync's own reads included, so a 1,500
    // cap let one device spend twice the project's hourly rate without ever tripping. 600 sits
    // under that rate and still covers a heavy hour of real use: a match open costs ~50 rows
    // (48-row first page, detail and scorecard rows), so ~5 opens plus two 150-row page-backs.
    // A per-device cap cannot protect a project-wide quota on its own — N devices at their caps
    // still add up — it only guarantees no single device, bug or loop can outspend the project.
    const val READ_GUARD_MAX_READS_PER_HOUR = 600
    const val READ_GUARD_MINUTE_WINDOW_MS = 60_000L
    const val READ_GUARD_HOUR_WINDOW_MS = 3_600_000L
    // Tripping a rate cap pauses reads for this long and then self-clears. It deliberately does
    // NOT latch the 402 breaker: a rate cap is local evidence of too many reads, whereas a 402 is
    // the server telling us the month's budget is gone. Conflating them turned a transient
    // over-count into a 6-hour app-wide read outage that survived process restarts.
    const val READ_GUARD_RATE_CAP_PAUSE_MS = 300_000L // 5 minutes

    // A 402 whose quota we could not identify is attributed by the funnel that threw it (that
    // funnel's own class, plus BANDWIDTH — the shared API+Storage+Realtime pool any path can
    // breach). Because that attribution is partly inference, such a breaker re-probes sooner than
    // one opened by an explicitly identified quota.
    const val READ_GUARD_UNKNOWN_402_PROBE_INTERVAL_MS = 3_600_000L // 1 hour

    // Write-side rate caps, counted the same sliding way as the read windows above.
    //
    // 30/min and 120/h, lowered from 100 and 750 on 2026-12-16 (Appwrite audit H4). 750/h was over
    // twice the Free plan's whole-project rate (250k writes a month is ~347 an hour, match-sync
    // included). The device's only live writer now is the player-profile mirror — at most two
    // writes (update, then create on a 404) per profile opened, skipped while Room's copy is
    // fresh — since AICacheService is not started and the favourites sync is gone. 120/h is 60 profile
    // opens an hour, far above real browsing, and a third of the project's hourly rate.
    const val WRITE_GUARD_MAX_WRITES_PER_MINUTE = 30
    const val WRITE_GUARD_MAX_WRITES_PER_HOUR = 120

    // Execution rate caps. Until player search existed, every function call was driven by a match
    // event or a fixed heartbeat, so EXECUTIONS was breaker-only: it reacted to a 402 and never
    // pre-emptively paused. A search box breaks that assumption — it is driven by typing, and a
    // debounce regression turns one lookup into one per keystroke with nothing between it and the
    // plan budget. Sized well above the real profile (a commentary call per ball, a presence ping
    // per 90s, a debounced search) so only a genuine loop trips it.
    const val EXECUTIONS_GUARD_MAX_PER_MINUTE = 30
    const val EXECUTIONS_GUARD_MAX_PER_HOUR = 400
}
