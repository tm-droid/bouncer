import test from "node:test";
import assert from "node:assert/strict";

import {
  FRESH_SKIP_MS,
  PRESENCE_TTL_MS,
  GAP_CURVE,
  MONTHLY_RUNS,
  SYNC_GAP_WAITING_MS,
  SYNC_KEY,
  liveGapMs,
  createMatchIdSource,
  idsFromListFile,
  planPresence,
} from "../../src/presence/presencePlan.js";

const NOW = 1_800_000_000_000;
const started = (runs = 1, at = NOW) => ({ at, month: new Date(NOW).toISOString().slice(0, 7), runs });
const list = (...ids) => ({ data: { matches: ids.map((id) => ({ id })) }, fetchedAt: NOW });

test("only ids on the live or upcoming list are stamped", () => {
  const plan = planPresence({ requested: ["1", "999"], allowed: new Set(["1", "2"]), map: {}, now: NOW });
  assert.deepEqual(plan.accepted, ["1"]);
  assert.deepEqual(plan.rejected, ["999"]);
  assert.equal(plan.write, true);
  assert.deepEqual(plan.next, { 1: NOW, [SYNC_KEY]: started() });
});

test("a ping naming nothing listed writes nothing", () => {
  const map = { 2: NOW - 1_000 };
  const plan = planPresence({ requested: ["made-up"], allowed: new Set(["2"]), map, now: NOW });
  assert.deepEqual(plan.accepted, []);
  assert.equal(plan.write, false);
  assert.equal(plan.next, map);
});

test("a fresh stamp skips the write; an older one does not", () => {
  const allowed = new Set(["1"]);
  assert.equal(planPresence({ requested: ["1"], allowed, map: { 1: NOW - 1_000, [SYNC_KEY]: started(1, NOW - 1_000) }, now: NOW }).write, false);
  assert.equal(planPresence({ requested: ["1"], allowed, map: { 1: NOW - FRESH_SKIP_MS }, now: NOW }).write, true);
});

test("expired and malformed entries are pruned, others' fresh viewers kept", () => {
  const map = { old: NOW - PRESENCE_TTL_MS - 1, other: NOW - 30_000, bad: "x" };
  const plan = planPresence({ requested: ["1"], allowed: new Set(["1"]), map, now: NOW });
  assert.deepEqual(plan.next, { other: NOW - 30_000, 1: NOW, [SYNC_KEY]: started() });
  assert.deepEqual(planPresence({ requested: ["1"], allowed: new Set(["1"]), map: [], now: NOW }).next, { 1: NOW, [SYNC_KEY]: started() });
});

test("list files are read as match-sync writes them, ids sanitised like a ping's", () => {
  assert.deepEqual([...idsFromListFile(list(151543, "152/507", null))], ["151543", "152507"]);
  assert.deepEqual([...idsFromListFile(null)], []);
  assert.deepEqual([...idsFromListFile({ data: {} })], []);
});

test("the lists are memoised, and one unreadable list does not stick", async () => {
  let reads = 0;
  let upcomingFails = true;
  const source = createMatchIdSource({
    readList: async (f) => {
      reads++;
      if (f === "upcoming-matches" && upcomingFails) throw new Error("boom");
      return f === "live-matches" ? list("1") : list("2");
    },
  });
  const errors = [];
  assert.deepEqual([...(await source(NOW, (m) => errors.push(m)))], ["1"]);
  assert.equal(errors.length, 1);
  upcomingFails = false;
  // The half-read was not memoised, so the next ping reads again and sees both.
  assert.deepEqual([...(await source(NOW + 1))].sort(), ["1", "2"]);
  const before = reads;
  await source(NOW + 30_000);
  assert.equal(reads, before, "served from the memo");
  await source(NOW + 61_000);
  assert.equal(reads, before + 2, "re-read after the memo expired");
});

test("no readable list is null: nothing can be validated", async () => {
  const source = createMatchIdSource({ readList: async () => { throw new Error("down"); } });
  assert.equal(await source(NOW), null);
});

test("many viewers of a live match cost what one does", () => {
  const allowed = new Set(["1", "2"]);
  let map = {};
  // Ten viewers of two matches, one ping every 2 s between them, for ten minutes.
  for (let t = 0; t < 600_000; t += 2_000) {
    const plan = planPresence({ requested: [t % 4_000 ? "1" : "2"], allowed, live: allowed, map, now: NOW + t });
    if (plan.startSync) assert.equal(plan.write, true);
    map = plan.next;
  }
  assert.equal(map[SYNC_KEY].runs, 600_000 / GAP_CURVE[0][1]);
});

test("one viewer pinging when told to starts a run every time", () => {
  const args = { requested: ["1"], allowed: new Set(["1"]), live: new Set(["1"]) };
  let now = NOW;
  let map = {};
  for (let i = 0; i < 5; i++) {
    const plan = planPresence({ ...args, map, now });
    assert.equal(plan.startSync, true);
    map = plan.next;
    now += plan.nextPingMs;
  }
});

test("the pace follows the month: fast while behind it, slower ahead of it, never stopped", () => {
  const mid = Date.UTC(2026, 11, 16, 12);
  const fast = GAP_CURVE[0][1];
  const slowest = GAP_CURVE.at(-1)[1];
  assert.equal(liveGapMs(0, mid), fast);
  assert.equal(liveGapMs(MONTHLY_RUNS * 0.3, mid), fast);
  const gaps = [0.4, 0.5, 0.6, 0.7, 0.8, 0.9].map((share) => liveGapMs(MONTHLY_RUNS * share, mid));
  assert.deepEqual(gaps, [...gaps].sort((a, b) => a - b));
  assert.ok(gaps[2] <= 35_000, `on pace is ${gaps[2]} ms`);
  assert.ok(slowest <= 60_000, "a live score is never more than a minute behind");
  assert.equal(liveGapMs(MONTHLY_RUNS * 5, mid), slowest);
  // A new month starts fast again, from zero.
  assert.equal(liveGapMs(0, Date.UTC(2027, 0, 1)), fast);
});

test("watching around the clock all month stays inside the plan", () => {
  let runs = 0;
  let now = Date.UTC(2026, 11, 1);
  const end = Date.UTC(2027, 0, 1);
  while (now < end) {
    runs++;
    now += liveGapMs(runs, now);
  }
  assert.ok(runs <= MONTHLY_RUNS * 1.3, `${runs} runs`);
  assert.ok(runs >= MONTHLY_RUNS * 0.8, `${runs} runs`);
});

test("the month's count restarts with the month and survives a malformed value", () => {
  const args = { requested: ["1"], allowed: new Set(["1"]), live: new Set(["1"]), now: NOW };
  const old = planPresence({ ...args, map: { [SYNC_KEY]: { at: 1, month: "2020-01", runs: 9e9 } } });
  assert.deepEqual(old.next[SYNC_KEY], started());
  assert.deepEqual(planPresence({ ...args, map: { [SYNC_KEY]: NOW } }).next[SYNC_KEY], started());
});

test("a match that has not started starts runs slowly, an unlisted one never", () => {
  const args = { requested: ["1"], allowed: new Set(["1"]), live: new Set(), now: NOW };
  assert.equal(planPresence({ ...args, map: { [SYNC_KEY]: started(1, NOW - 30_000) } }).startSync, false);
  assert.equal(planPresence({ ...args, map: { [SYNC_KEY]: started(1, NOW - SYNC_GAP_WAITING_MS) } }).startSync, true);
  assert.equal(planPresence({ ...args, requested: ["made-up"], map: {} }).startSync, false);
});
