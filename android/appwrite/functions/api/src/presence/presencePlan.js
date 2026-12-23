// What one presence ping may do, as pure functions of what it named, what is on the match lists
// and what the `active-viewers` file holds. Kept free of the SDK so it is testable without it.

// Prune entries older than this so the file stays tiny. Must stay >= match-sync's
// VIEWER_TTL_MS so we never drop a viewer match-sync still counts as active.
export const PRESENCE_TTL_MS = 4 * 60 * 1000;
// A ping finding its match stamped more recently than this skips the write.
export const FRESH_SKIP_MS = 35 * 1000;

// ── Viewers start match-sync ────────────────────────────────────────────────
//
// The Free plan runs a function at most hourly by itself (since 2026-10-19), and a live match needs
// updates inside a minute. So a ping also starts a run, which spends compute only while someone has a
// match open or follows it. The device pings every 40 s; the gaps below are shared by all viewers of
// all matches, so many viewers cost what one does. A run is ~15 s of a 512 MB container: 90 an hour
// is ~0.19 GB-hours of the plan's 100 a month, about 500 watched hours.
export const SYNC_GAP_LIVE_MS = 35 * 1000;
/** Nothing named is live yet: often enough to notice the match has started. */
export const SYNC_GAP_WAITING_MS = 5 * 60 * 1000;
/** When a ping last started a run, kept in the viewers map. No match has this id, so it is never a viewer. */
export const SYNC_STAMP = "sync-run";
// Bounds one ping's reach: a device follows a handful of matches, never dozens.
export const MAX_IDS_PER_PING = 10;

/**
 * The lists a ping is checked against: a match that is live now, or a fixture about to start (the
 * device pings a fixture inside its lead window, before Cricbuzz moves it to the live tab).
 * Both are written by match-sync's poll (`poll.js`, FILE_IDS) as `{ data: { matches: [{id}] } }`.
 */
export const MATCH_LIST_FILES = ["live-matches", "upcoming-matches"];
/** How long a container trusts the lists it read. The live list is rewritten at most every minute. */
export const LIST_MEMO_MS = 60 * 1000;

export const sanitizeMatchId = (id) => String(id).replace(/[^a-zA-Z0-9._-]/g, "").slice(0, 64);

/** The sanitised, de-duplicated ids a ping names — `matchIds` (array) and/or `matchId`. */
export function presenceIds(body) {
  const raw = [...(Array.isArray(body?.matchIds) ? body.matchIds : []), body?.matchId];
  const ids = raw.filter((v) => v !== undefined && v !== null).map(sanitizeMatchId).filter(Boolean);
  return [...new Set(ids)].slice(0, MAX_IDS_PER_PING);
}

/** The match ids a parsed match-list file names, sanitised the way a ping's ids are. */
export function idsFromListFile(parsed) {
  const matches = parsed?.data?.matches;
  const ids = new Set();
  if (!Array.isArray(matches)) return ids;
  for (const m of matches) {
    if (m?.id === undefined || m?.id === null) continue;
    const id = sanitizeMatchId(m.id);
    if (id) ids.add(id);
  }
  return ids;
}

/**
 * The ids presence will accept, read through [readList] (fileId -> parsed JSON, throws on failure)
 * and memoised for [ttlMs]. Resolves to null only when no list could be read: then nothing can be
 * validated, and the ping is answered as unavailable rather than accepted blind.
 *
 * One list failing is tolerated (the other still answers for its matches); the memo is kept only
 * from a read in which both answered, so a half-read does not stick for a minute.
 */
export function createMatchIdSource({ readList, ttlMs = LIST_MEMO_MS, files = MATCH_LIST_FILES }) {
  let memo = null; // { ids, at }
  let live = new Set();
  const matchIds = async function (now = Date.now(), onError = () => {}) {
    if (memo && now - memo.at < ttlMs) return memo.ids;
    const results = await Promise.allSettled(files.map((f) => readList(f)));
    const ids = new Set();
    let answered = 0;
    results.forEach((r, i) => {
      if (r.status === "fulfilled") {
        answered++;
        const listed = idsFromListFile(r.value);
        if (files[i] === "live-matches") live = listed;
        for (const id of listed) ids.add(id);
      } else {
        onError(`${files[i]} unreadable: ${r.reason?.message ?? r.reason}`);
      }
    });
    if (answered === 0) return null;
    memo = answered === files.length ? { ids, at: now } : null;
    return ids;
  };
  /** The ids on the live list, as last read. */
  matchIds.live = () => live;
  return matchIds;
}

/**
 * The outcome of a ping for [requested] ids against [allowed] (the match-list ids) and [map] (the
 * current `active-viewers` contents) at [now].
 *
 *  - `accepted`: named and on a list; `rejected`: named and on neither.
 *  - `write`: false when every accepted id was stamped under FRESH_SKIP_MS ago (nothing match-sync
 *    could see would change), or nothing was accepted.
 *  - `startSync`: whether this ping should start a match-sync run; that also makes it a write, since
 *    the start is stamped in the map.
 *  - `next`: the map to store when `write` is true, with every accepted id stamped and entries past
 *    PRESENCE_TTL_MS pruned.
 */
export function planPresence({ requested, allowed, live = new Set(), map, now }) {
  const accepted = requested.filter((id) => allowed.has(id));
  const rejected = requested.filter((id) => !allowed.has(id));
  const current = map && typeof map === "object" && !Array.isArray(map) ? map : {};
  const stale = accepted.filter((id) => !(typeof current[id] === "number" && now - current[id] < FRESH_SKIP_MS));
  const gap = accepted.some((id) => live.has(id)) ? SYNC_GAP_LIVE_MS : SYNC_GAP_WAITING_MS;
  const lastStart = typeof current[SYNC_STAMP] === "number" ? current[SYNC_STAMP] : 0;
  const startSync = accepted.length > 0 && now - lastStart >= gap;
  if (stale.length === 0 && !startSync) return { accepted, rejected, startSync, write: false, next: current };
  const next = { ...current };
  for (const id of accepted) next[id] = now;
  if (startSync) next[SYNC_STAMP] = now;
  for (const [id, ts] of Object.entries(next)) {
    const ttl = id === SYNC_STAMP ? SYNC_GAP_WAITING_MS : PRESENCE_TTL_MS;
    if (typeof ts !== "number" || now - ts > ttl) delete next[id];
  }
  return { accepted, rejected, startSync, write: true, next };
}
