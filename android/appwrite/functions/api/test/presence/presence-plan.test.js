import test from "node:test";
import assert from "node:assert/strict";

import {
  FRESH_SKIP_MS,
  PRESENCE_TTL_MS,
  SYNC_GAP_LIVE_MS,
  SYNC_GAP_WAITING_MS,
  SYNC_STAMP,
  createMatchIdSource,
  idsFromListFile,
  planPresence,
} from "../../src/presence/presencePlan.js";

const NOW = 1_800_000_000_000;
const list = (...ids) => ({ data: { matches: ids.map((id) => ({ id })) }, fetchedAt: NOW });

test("only ids on the live or upcoming list are stamped", () => {
  const plan = planPresence({ requested: ["1", "999"], allowed: new Set(["1", "2"]), map: {}, now: NOW });
  assert.deepEqual(plan.accepted, ["1"]);
  assert.deepEqual(plan.rejected, ["999"]);
  assert.equal(plan.write, true);
  assert.deepEqual(plan.next, { 1: NOW, [SYNC_STAMP]: NOW });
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
  assert.equal(planPresence({ requested: ["1"], allowed, map: { 1: NOW - 1_000, [SYNC_STAMP]: NOW - 1_000 }, now: NOW }).write, false);
  assert.equal(planPresence({ requested: ["1"], allowed, map: { 1: NOW - FRESH_SKIP_MS }, now: NOW }).write, true);
});

test("expired and malformed entries are pruned, others' fresh viewers kept", () => {
  const map = { old: NOW - PRESENCE_TTL_MS - 1, other: NOW - 30_000, bad: "x" };
  const plan = planPresence({ requested: ["1"], allowed: new Set(["1"]), map, now: NOW });
  assert.deepEqual(plan.next, { other: NOW - 30_000, 1: NOW, [SYNC_STAMP]: NOW });
  assert.deepEqual(planPresence({ requested: ["1"], allowed: new Set(["1"]), map: [], now: NOW }).next, { 1: NOW, [SYNC_STAMP]: NOW });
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

test("viewers of a live match start a run at most once per gap, however many they are", () => {
  const allowed = new Set(["1", "2"]);
  const live = allowed;
  let map = {};
  let starts = 0;
  // Ten viewers of two matches, each pinging every 40 s at a different moment, for ten minutes.
  for (let t = 0; t < 600_000; t += 4_000) {
    const plan = planPresence({ requested: [t % 8_000 ? "1" : "2"], allowed, live, map, now: NOW + t });
    if (plan.startSync) {
      starts++;
      assert.equal(plan.write, true);
    }
    map = plan.next;
  }
  assert.ok(starts >= 14 && starts <= 600_000 / SYNC_GAP_LIVE_MS + 1, `${starts} starts`);
});

test("one viewer pinging every 40 s starts a run each time", () => {
  const args = { requested: ["1"], allowed: new Set(["1"]), live: new Set(["1"]) };
  const first = planPresence({ ...args, map: {}, now: NOW });
  assert.equal(first.startSync, true);
  assert.equal(planPresence({ ...args, map: first.next, now: NOW + 40_000 }).startSync, true);
});

test("a match that has not started starts runs slowly, an unlisted one never", () => {
  const args = { requested: ["1"], allowed: new Set(["1"]), live: new Set() };
  const map = { [SYNC_STAMP]: NOW - 60_000 };
  assert.equal(planPresence({ ...args, map, now: NOW }).startSync, false);
  assert.equal(planPresence({ ...args, map: { [SYNC_STAMP]: NOW - SYNC_GAP_WAITING_MS }, now: NOW }).startSync, true);
  assert.equal(planPresence({ ...args, requested: ["made-up"], map: {}, now: NOW }).startSync, false);
});
