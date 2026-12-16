import test from "node:test";
import assert from "node:assert/strict";

import {
  FRESH_SKIP_MS,
  PRESENCE_TTL_MS,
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
  assert.deepEqual(plan.next, { 1: NOW });
});

test("a ping naming nothing listed writes nothing", () => {
  const map = { 2: NOW - 1_000 };
  const plan = planPresence({ requested: ["made-up"], allowed: new Set(["2"]), map, now: NOW });
  assert.deepEqual(plan.accepted, []);
  assert.equal(plan.write, false);
  assert.equal(plan.next, map);
});

test("a fresh stamp skips the write; a minute-old one does not", () => {
  const allowed = new Set(["1"]);
  assert.equal(planPresence({ requested: ["1"], allowed, map: { 1: NOW - 1_000 }, now: NOW }).write, false);
  assert.equal(planPresence({ requested: ["1"], allowed, map: { 1: NOW - FRESH_SKIP_MS }, now: NOW }).write, true);
});

test("expired and malformed entries are pruned, others' fresh viewers kept", () => {
  const map = { old: NOW - PRESENCE_TTL_MS - 1, other: NOW - 30_000, bad: "x" };
  const plan = planPresence({ requested: ["1"], allowed: new Set(["1"]), map, now: NOW });
  assert.deepEqual(plan.next, { other: NOW - 30_000, 1: NOW });
  assert.deepEqual(planPresence({ requested: ["1"], allowed: new Set(["1"]), map: [], now: NOW }).next, { 1: NOW });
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
