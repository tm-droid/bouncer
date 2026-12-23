// What one presence ping may do, as pure functions of what it named, what is on the match lists
// and what the `active-viewers` file holds. Kept free of the SDK so it is testable without it.

// Prune entries older than this so the file stays tiny. Must stay >= match-sync's
// VIEWER_TTL_MS so we never drop a viewer match-sync still counts as active.
export const PRESENCE_TTL_MS = 4 * 60 * 1000;
// A ping finding its match stamped more recently than this skips the write.
export const FRESH_SKIP_MS = 60 * 1000;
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
  return async function matchIds(now = Date.now(), onError = () => {}) {
    if (memo && now - memo.at < ttlMs) return memo.ids;
    const results = await Promise.allSettled(files.map((f) => readList(f)));
    const ids = new Set();
    let answered = 0;
    results.forEach((r, i) => {
      if (r.status === "fulfilled") {
        answered++;
        for (const id of idsFromListFile(r.value)) ids.add(id);
      } else {
        onError(`${files[i]} unreadable: ${r.reason?.message ?? r.reason}`);
      }
    });
    if (answered === 0) return null;
    memo = answered === files.length ? { ids, at: now } : null;
    return ids;
  };
}

/**
 * The outcome of a ping for [requested] ids against [allowed] (the match-list ids) and [map] (the
 * current `active-viewers` contents) at [now].
 *
 *  - `accepted`: named and on a list; `rejected`: named and on neither.
 *  - `write`: false when every accepted id was stamped under FRESH_SKIP_MS ago (nothing match-sync
 *    could see would change), or nothing was accepted.
 *  - `next`: the map to store when `write` is true, with every accepted id stamped and entries past
 *    PRESENCE_TTL_MS pruned.
 */
export function planPresence({ requested, allowed, map, now }) {
  const accepted = requested.filter((id) => allowed.has(id));
  const rejected = requested.filter((id) => !allowed.has(id));
  const current = map && typeof map === "object" && !Array.isArray(map) ? map : {};
  const stale = accepted.filter((id) => !(typeof current[id] === "number" && now - current[id] < FRESH_SKIP_MS));
  if (stale.length === 0) return { accepted, rejected, write: false, next: current };
  const next = { ...current };
  for (const id of accepted) next[id] = now;
  for (const [id, ts] of Object.entries(next)) {
    if (typeof ts !== "number" || now - ts > PRESENCE_TTL_MS) delete next[id];
  }
  return { accepted, rejected, write: true, next };
}
