import test from "node:test";
import assert from "node:assert/strict";

import { ROUTE_LIMITS, callerKeys, createRateLimiter } from "../src/rateLimit.js";

const LIMITS = { "/r": { windowMs: 60_000, perIp: 5, perDevice: 2 } };
const T0 = 1_800_000_000_000;

function count(limiter, headers, n, now = T0) {
  let limited = 0;
  for (let i = 0; i < n; i++) if (limiter.check("/r", headers, now).limited) limited++;
  return limited;
}

test("a request without a device header is still limited, by its IP", () => {
  const limiter = createRateLimiter({ limits: LIMITS });
  assert.equal(count(limiter, { "x-appwrite-client-ip": "198.51.100.1" }, 5), 0);
  assert.equal(limiter.check("/r", { "x-appwrite-client-ip": "198.51.100.1" }, T0).by, "ip");
});

test("a fresh device id per request does not escape the IP bucket", () => {
  const limiter = createRateLimiter({ limits: LIMITS });
  let limited = 0;
  for (let i = 0; i < 8; i++) {
    const v = limiter.check("/r", { "x-appwrite-client-ip": "198.51.100.2", "x-bouncer-device": `uuid-${i}` }, T0);
    if (v.limited) limited++;
  }
  assert.equal(limited, 3);
});

test("one device behind a shared IP is held to its own, tighter bucket", () => {
  const limiter = createRateLimiter({ limits: LIMITS });
  const runaway = { "x-appwrite-client-ip": "198.51.100.3", "x-bouncer-device": "a" };
  assert.equal(count(limiter, runaway, 3), 1);
  assert.equal(limiter.check("/r", runaway, T0).by, "device");
  // Its neighbour on the same IP still gets the IP's remaining allowance (5 - 4 counted so far).
  assert.equal(limiter.check("/r", { "x-appwrite-client-ip": "198.51.100.3", "x-bouncer-device": "b" }, T0).limited, false);
});

test("no IP header at all lands in one shared bucket, not in no bucket", () => {
  const limiter = createRateLimiter({ limits: LIMITS });
  assert.equal(count(limiter, {}, 5), 0);
  assert.equal(limiter.check("/r", { "x-bouncer-device": "z" }, T0).limited, true);
  assert.equal(callerKeys({}).ip, "unknown");
});

test("the window resets", () => {
  const limiter = createRateLimiter({ limits: LIMITS });
  const h = { "x-appwrite-client-ip": "198.51.100.4" };
  assert.equal(count(limiter, h, 6), 1);
  assert.equal(limiter.check("/r", h, T0 + 60_000).limited, false);
});

test("an unidentified, blank or oversized device id is not a device key", () => {
  assert.equal(callerKeys({ "x-bouncer-device": "unidentified" }).device, null);
  assert.equal(callerKeys({ "x-bouncer-device": "  " }).device, null);
  assert.equal(callerKeys({ "x-bouncer-device": "x".repeat(65) }).device, null);
  assert.equal(callerKeys({ "X-Bouncer-Device": "abc", "X-Appwrite-Client-IP": "1.2.3.4" }).device, "abc");
  assert.equal(callerKeys({ "X-Appwrite-Client-IP": "1.2.3.4" }).ip, "1.2.3.4");
});

test("a route with no limit is never limited", () => {
  const limiter = createRateLimiter({ limits: LIMITS });
  for (let i = 0; i < 50; i++) assert.equal(limiter.check("/other", {}, T0).limited, false);
});

test("the counter map stays bounded however many callers there are", () => {
  const limiter = createRateLimiter({ limits: LIMITS, maxKeys: 100 });
  for (let i = 0; i < 1_000; i++) limiter.check("/r", { "x-appwrite-client-ip": `10.0.${i >> 8}.${i & 255}` }, T0);
  assert.ok(limiter.size() <= 100, `size ${limiter.size()}`);
});

test("every route a device calls has a limit, and the IP bucket is the looser one", () => {
  assert.deepEqual(Object.keys(ROUTE_LIMITS).sort(), ["/news", "/player-search", "/presence"]);
  for (const [route, l] of Object.entries(ROUTE_LIMITS)) {
    assert.ok(l.perIp >= l.perDevice, route);
    assert.ok(l.windowMs > 0 && l.perDevice > 0, route);
  }
});

test("a runaway device does not spend the allowance of others behind its address", () => {
  const limiter = createRateLimiter({ limits: { "/presence": { windowMs: 60_000, perDevice: 6, perIp: 40 } } });
  const from = (device) => ({ "x-appwrite-client-ip": "1.2.3.4", "x-bouncer-device": device });
  for (let i = 0; i < 200; i++) limiter.check("/presence", from("runaway"), 0);
  assert.equal(limiter.check("/presence", from("neighbour"), 0).limited, false);
});
