import test from "node:test";
import assert from "node:assert/strict";
import { BETWEEN_PATH, betweenTimes, isHourlyRun } from "../src/between.js";

const NOW = Date.UTC(2026, 11, 23, 12, 44, 25);
const MIN = 60_000;
const minutes = (times) => times.map((t) => Math.round((Date.parse(t) - NOW) / MIN));

test("a live match books the rest of the hour, on whole minutes, clear of the next hourly run", () => {
  const times = betweenTimes({ liveCount: 1, now: NOW });
  assert.equal(times.length, 11);
  assert.ok(times.every((t) => t.endsWith(":00.000Z")));
  assert.ok(minutes(times).every((m) => m >= 5 && m <= 56), minutes(times).join());
});

test("nothing live books only from the first start within the hour", () => {
  assert.deepEqual(betweenTimes({ liveCount: 0, now: NOW }), []);
  assert.deepEqual(betweenTimes({ liveCount: 0, startsMs: [NOW + 3 * 60 * MIN, NaN, NOW - MIN], now: NOW }), []);
  const times = betweenTimes({ liveCount: 0, startsMs: [NOW + 31 * MIN], now: NOW });
  assert.ok(minutes(times).every((m) => m >= 31));
  assert.equal(times.length, 5);
});

test("only the hourly run books: a booked run arrives with the same trigger", () => {
  const headers = { "x-appwrite-trigger": "schedule" };
  assert.equal(isHourlyRun({ headers, path: "/" }), true);
  assert.equal(isHourlyRun({ headers, path: BETWEEN_PATH }), false);
  assert.equal(isHourlyRun({ headers: { "x-appwrite-trigger": "http" }, path: "/" }), false);
});
