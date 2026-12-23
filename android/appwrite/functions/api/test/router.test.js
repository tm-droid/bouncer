import test from "node:test";
import assert from "node:assert/strict";
import handler, { ROUTES, routeOf, scheduledJobs, withTimeout } from "../src/main.js";

const at = (iso) => scheduledJobs(new Date(iso));

test("every hourly tick runs exactly one job, whatever minute Appwrite gives it", () => {
  // The three jobs together do not fit the 300 s timeout. And a minute no job claimed is how all
  // three stopped for two months when the Free plan's cron became an interval.
  for (let day = 1; day <= 31; day++) {
    for (let hour = 0; hour < 24; hour++) {
      const jobs = [0, 15, 30, 55].map((m) => scheduledJobs(new Date(Date.UTC(2026, 9, day, hour, m, 39))));
      for (const j of jobs) {
        assert.equal(j.length, 1, `${day} ${hour}`);
        assert.deepEqual(j, jobs[0], `${day} ${hour}`);
      }
    }
  }
});

test("highlights runs every even hour, its sweep hours included", () => {
  assert.deepEqual(at("2026-10-14T08:55:39Z"), ["highlights"]);
  assert.deepEqual(at("2026-10-14T10:55:39Z"), ["highlights"]);
});

test("the prune gets five or six ticks in the last twelve hours of a cycle; its own window decides", () => {
  const hours = [];
  for (let hour = 12; hour < 24; hour++) if (at(`2026-10-14T${hour}:55:39Z`).includes("prune")) hours.push(hour);
  assert.deepEqual(hours, [13, 15, 17, 19, 21, 23]);
});

test("the player index is rebuilt every third day of the month", () => {
  const days = [];
  for (let day = 1; day <= 31; day++) {
    if (scheduledJobs(new Date(Date.UTC(2026, 9, day, 5, 55))).includes("player-index")) days.push(day);
  }
  assert.deepEqual(days, [1, 4, 7, 10, 13, 16, 19, 22, 25, 28, 31]);
});

test("a path is matched without its trailing slash or query", () => {
  assert.equal(routeOf("/news"), "/news");
  assert.equal(routeOf("/news/"), "/news");
  assert.equal(routeOf("/player-search?x=1"), "/player-search");
  assert.equal(routeOf(undefined), "/");
  assert.deepEqual(Object.keys(ROUTES).sort(), ["/news", "/player-search", "/presence"]);
});

test("an unknown route is a 404, never a default handler", async () => {
  // A request with no path must not fall through to presence or news: the deploy tool's health
  // nudge posts `{}` to `/`, and an old build's body means nothing to another route's handler.
  const res = { json: (body, status = 200) => ({ body, status }) };
  const out = await handler({ req: { path: "/", headers: {} }, res, log() {}, error() {} });
  assert.equal(out.status, 404);
  assert.equal(out.body.error, "unknown_route");
});

test("each public route keeps the timeout it had as its own function", () => {
  // The function's timeout is 300 s for the prune. These are callable by anyone.
  assert.deepEqual(
    Object.fromEntries(Object.entries(ROUTES).map(([path, r]) => [path, r.timeoutMs])),
    { "/news": 30_000, "/player-search": 90_000, "/presence": 15_000 },
  );
});

test("a route that outlives its budget is answered for, not waited on", async () => {
  const never = new Promise(() => {});
  assert.equal(await withTimeout(never, 20, () => "timed out"), "timed out");
  assert.equal(await withTimeout(Promise.resolve("done"), 1000, () => "timed out"), "done");
});

test("every public route has a per-caller rate limit", async () => {
  // A route added without one would be callable by anyone at any rate, against an org-wide
  // executions quota the per-minute sync shares.
  const { ROUTE_LIMITS } = await import("../src/rateLimit.js");
  assert.deepEqual(Object.keys(ROUTE_LIMITS).sort(), Object.keys(ROUTES).sort());
});

test("a caller over its limit is answered 429 before the handler runs", async () => {
  const res = { json: (body, status = 200) => ({ body, status }) };
  // Until the limit, the presence handler answers (an error: no key, no body); after it, the router.
  const headers = { "x-appwrite-client-ip": "203.0.113.77" };
  let last;
  for (let i = 0; i < 100; i++) {
    last = await handler({ req: { path: "/presence", headers, body: "" }, res, log() {}, error() {} });
    if (last.status === 429) break;
  }
  assert.equal(last.status, 429);
  assert.equal(last.body.error, "rate_limited");
  assert.equal(last.body.ok, false);
});
