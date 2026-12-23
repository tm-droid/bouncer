// Runs between the hourly ones, for live matches nobody has open.
//
// The Free plan's schedule is at most hourly (since 2026-10-19). A watched match does not need it: a
// viewer's ping starts runs (`functions/api/src/presence/presencePlan.js`). An unwatched one does.
// Cricbuzz's live page holds 20 deliveries, so an hourly run loses most of an innings, and the match
// archive keeps those holes for good. So each hourly run books the rest of its hour as delayed
// executions, and only for the part of it in which a match is live.
//
// Booked by the hourly run alone, all at once, so a run never books its own successor: a chain could
// fork or die, and this cannot. A delayed execution also arrives with the `schedule` trigger, so the
// two are told apart by the path.
//
// Compute: 11 runs an hour of 3-15 s at 512 MB, 8 to 16 GB-hours a month if a match is always live.

export const BETWEEN_PATH = "/between";
export const BETWEEN_GAP_MS = 5 * 60 * 1000;
const HOUR_MS = 60 * 60 * 1000;

/** Whether this execution is the hourly one, which books the others. */
export function isHourlyRun(req) {
  return req?.headers?.["x-appwrite-trigger"] === "schedule" && !String(req?.path ?? "").startsWith(BETWEEN_PATH);
}

/**
 * The times, as ISO strings on a whole minute, to run before the next hourly run: every
 * BETWEEN_GAP_MS while a match is live now, else from the first fixture that starts within the hour.
 */
export function betweenTimes({ liveCount, startsMs = [], now }) {
  const next = Math.min(...startsMs.filter((t) => Number.isFinite(t) && t > now), Infinity);
  const from = liveCount > 0 ? now : next;
  const times = [];
  for (let t = now + BETWEEN_GAP_MS; t < now + HOUR_MS - BETWEEN_GAP_MS / 2; t += BETWEEN_GAP_MS) {
    if (t >= from) times.push(new Date(Math.ceil(t / 60_000) * 60_000).toISOString());
  }
  return times;
}
