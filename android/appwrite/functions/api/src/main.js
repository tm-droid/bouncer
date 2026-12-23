// bouncer-api: every on-demand route and every low-frequency scheduled job, in one function.
//
// Appwrite's Free plan allows two functions per project. `bouncer-match-sync` is one; this is the
// other. It holds what were five functions (news-sync, player-search, match-presence,
// highlights-sync, match-commentary-prune), each still a self-contained handler in its own
// directory with its own tests. This file only decides which one an execution is for.
//
// Every handler imports the one `node-appwrite` (33) installed here, and uses TablesDB, not the
// deprecated Databases service. Until December 2026 two majors were installed side by side (15 for
// news, player-search and presence; 26 for highlights and the prune's bulk deletes).

import news from "./news/main.js";
import playerSearch from "./player-search/main.js";
import presence from "./presence/main.js";
import highlights from "./highlights/main.js";
import prune from "./prune/main.js";
import { createRateLimiter } from "./rateLimit.js";

/**
 * On-demand routes, by the execution's path. The device sends one of these; nothing else is served.
 *
 * Each carries the timeout it had as its own function. The function's own timeout is 300 s, sized
 * for the prune, and these routes are `execute("any")`: without a cap of their own, a hung upstream
 * would let any caller hold a container ten times longer than before, against a 100 GB-hour plan.
 */
export const ROUTES = {
  "/news": { handler: news, timeoutMs: 30_000 },
  // `players: []` keeps the shape the device parses; it was this handler's own 429 body.
  "/player-search": { handler: playerSearch, timeoutMs: 90_000, limitedBody: { players: [] } },
  "/presence": { handler: presence, timeoutMs: 15_000, limitedBody: { ok: false } },
};

/**
 * Per-caller limits for every route above, counted before the handler runs (see rateLimit.js for
 * why the key is Appwrite's client IP and not the device's own header). Container-scoped.
 */
const limiter = createRateLimiter();

/**
 * [work]'s result, or [onTimeout]'s once [ms] has passed.
 *
 * This bounds the EXECUTION, which is what is billed and what holds the container: returning ends
 * it. It does not cancel [work]. The handlers take no abort signal, so a request already in flight
 * finishes or dies by its own timeout; every upstream call a route makes must therefore keep one.
 */
export async function withTimeout(work, ms, onTimeout) {
  let timer;
  const expired = new Promise((resolve) => {
    timer = setTimeout(() => resolve(onTimeout()), ms);
  });
  try {
    return await Promise.race([work, expired]);
  } finally {
    clearTimeout(timer);
  }
}

/**
 * Which scheduled job an hourly tick runs, as a pure function of the clock (UTC).
 *
 * Since 2026-10-19 Appwrite's Free plan has no cron, only an interval of 60 minutes or more, and the
 * minute it lands on is Appwrite's choice (it was :55, a minute no job had claimed, so for two months
 * nothing here ran). So only the hour decides. One job per tick: together they would not fit the
 * 300 s timeout (the prune alone is budgeted most of it).
 *  - highlights: every even hour.
 *  - prune: every odd hour. It does nothing outside the last twelve hours of a billing cycle
 *    (`prune/budget.js`), so a tick that skips costs one GitHub Pages request.
 *  - player index rebuild: 05:00 on every third day of the month, in the prune's place.
 */
export function scheduledJobs(now) {
  const hour = now.getUTCHours();
  if (hour % 2 === 0) return ["highlights"];
  if (hour === 5 && (now.getUTCDate() - 1) % 3 === 0) return ["player-index"];
  return ["prune"];
}

const JOBS = {
  highlights,
  prune,
  // The handler rebuilds its index when it sees `x-appwrite-trigger: schedule`, a header Appwrite
  // sets on this execution and refuses from callers.
  "player-index": playerSearch,
};

/** `/news/` and `/news?x=1` are `/news`; anything else is returned as it came. */
export function routeOf(path) {
  const clean = String(path ?? "").split("?")[0].replace(/\/+$/, "");
  return clean === "" ? "/" : clean;
}

export default async (context) => {
  const { req, res, log, error } = context;

  // The scheduler's header is the only thing that reaches the jobs, and the routes are public, so
  // it matters that a caller cannot send it. Measured 2026-10-13: the executions API answers 400 to
  // any caller-supplied `x-appwrite-*` header, and this function has no domain. Giving it a domain
  // is a decision to re-measure that, not a setting.
  if (req.headers?.["x-appwrite-trigger"] === "schedule") {
    const jobs = scheduledJobs(new Date());
    if (jobs.length === 0) return res.json({ scheduled: true, ran: [] });
    // At most one job per tick by construction; a loop rather than an index so that stays an
    // assertion of `scheduledJobs`, not an assumption here.
    const ran = [];
    let last = null;
    for (const name of jobs) {
      log(`scheduled job: ${name}`);
      try {
        last = await JOBS[name](context);
        ran.push(name);
      } catch (e) {
        error(`scheduled job ${name} threw: ${e?.stack ?? e?.message}`);
        return res.json({ scheduled: true, ran, failed: name, error: e?.message }, 500);
      }
    }
    return last ?? res.json({ scheduled: true, ran });
  }

  const path = routeOf(req.path);
  const route = ROUTES[path];
  if (!route) return res.json({ error: "unknown_route", path: req.path ?? null }, 404);
  const verdict = limiter.check(path, req.headers);
  if (verdict.limited) {
    log(`${path}: rate limited by ${verdict.by} (ip ${verdict.ip}, device ${verdict.device ?? "none"})`);
    return res.json({ ...(route.limitedBody ?? {}), error: "rate_limited", reason: "rate_limited" }, 429);
  }
  return withTimeout(route.handler(context), route.timeoutMs, () => {
    error(`${path} exceeded its ${route.timeoutMs / 1000}s budget`);
    return res.json({ error: "route_timeout", path }, 504);
  });
};
