// What one presence ping may do, as pure functions of what it named, what is on the match lists
// and what the `active-viewers` file holds. Kept free of the SDK so it is testable without it.

// Prune entries older than this so the file stays tiny. Must stay >= match-sync's
// VIEWER_TTL_MS so we never drop a viewer match-sync still counts as active.
export const PRESENCE_TTL_MS = 4 * 60 * 1000;
// A ping finding its match stamped more recently than this skips the write.
export const FRESH_SKIP_MS = 20 * 1000;

// ── Viewers start match-sync ────────────────────────────────────────────────
//
// The Free plan runs a function at most hourly by itself (since 2026-10-19), and a live match needs
// updates inside a minute. So a ping also starts a run, which spends compute only while someone has a
// match open or follows it. The gap between runs is shared by all viewers of all matches, so many
// viewers cost what one does.
//
// The plan's quota is monthly (100 GB-hours for every function together), so the gap follows it: fast
// while this month's runs are behind the calendar, slower as they get ahead of it, never stopping.

/** Started runs a month may hold: 60 of the 100 GB-hours, at 8 s of a 512 MB container each (3-15 s measured). */
export const MONTHLY_RUNS = 54_000;
/** Part of the month's runs usable before its first day is over, so a big opening weekend is not slowed. */
export const HEAD_START = 0.1;
/** [runs used as a share of the runs due by now, gap in ms]; between two points the gap is interpolated. */
export const GAP_CURVE = [[0.7, 20_000], [1, 45_000], [1.3, 5 * 60_000]];
/** Nothing named is live yet: often enough to notice the match has started. */
export const SYNC_GAP_WAITING_MS = 5 * 60 * 1000;
/** How often a device waiting for a match to start pings; inside PRESENCE_TTL_MS with one ping to spare. */
export const WAITING_PING_MS = 90 * 1000;
/** Where the pacing state lives in the viewers map. An object, so match-sync never reads it as a viewer. */
export const SYNC_KEY = "sync";

/** The pacing state in a viewers map at [now]: when a run last started, and how many did this month (UTC). */
export function syncState(map, now) {
  const month = new Date(now).toISOString().slice(0, 7);
  const s = map?.[SYNC_KEY];
  const at = typeof s?.at === "number" ? s.at : 0;
  return { at, month, runs: s?.month === month && typeof s.runs === "number" ? s.runs : 0 };
}

/** The gap to keep between runs for a live match, from how this month's [runs] compare with the calendar. */
export function liveGapMs(runs, now) {
  const d = new Date(now);
  const start = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), 1);
  const end = Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 1);
  const due = MONTHLY_RUNS * Math.min(1, (now - start) / (end - start) + HEAD_START);
  const share = runs / due;
  if (share <= GAP_CURVE[0][0]) return GAP_CURVE[0][1];
  for (let i = 1; i < GAP_CURVE.length; i++) {
    const [x0, y0] = GAP_CURVE[i - 1];
    const [x1, y1] = GAP_CURVE[i];
    if (share < x1) return Math.round(y0 + ((share - x0) / (x1 - x0)) * (y1 - y0));
  }
  return GAP_CURVE.at(-1)[1];
}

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
 *  - `nextPingMs`: when the device should ping again, which is how the pace reaches it.
 *  - `next`: the map to store when `write` is true, with every accepted id stamped and entries past
 *    PRESENCE_TTL_MS pruned.
 */
export function planPresence({ requested, allowed, live = new Set(), map, now }) {
  const accepted = requested.filter((id) => allowed.has(id));
  const rejected = requested.filter((id) => !allowed.has(id));
  const current = map && typeof map === "object" && !Array.isArray(map) ? map : {};
  const stale = accepted.filter((id) => !(typeof current[id] === "number" && now - current[id] < FRESH_SKIP_MS));
  const sync = syncState(current, now);
  const watchingLive = accepted.some((id) => live.has(id));
  const gap = watchingLive ? liveGapMs(sync.runs, now) : SYNC_GAP_WAITING_MS;
  const nextPingMs = Math.min(gap, WAITING_PING_MS);
  const startSync = accepted.length > 0 && now - sync.at >= gap;
  const verdict = { accepted, rejected, startSync, nextPingMs };
  if (stale.length === 0 && !startSync) return { ...verdict, write: false, next: current };
  const next = { ...current };
  for (const id of accepted) next[id] = now;
  for (const [id, ts] of Object.entries(next)) {
    if (typeof ts !== "number" || now - ts > PRESENCE_TTL_MS) delete next[id];
  }
  next[SYNC_KEY] = startSync ? { ...sync, at: now, runs: sync.runs + 1 } : sync;
  return { ...verdict, write: true, next };
}
