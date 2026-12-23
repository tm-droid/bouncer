import test from "node:test";
import assert from "node:assert/strict";

import { LEASE_FILE_ID, LEASE_TTL_MS, createRunLease, parseLease } from "../src/runLease.js";

const NOW = 1_800_000_000_000;

/** A bucket with Appwrite's one rule that matters here: creating an existing id is a 409. */
function fakeBucket() {
  const files = new Map();
  const err = (code) => Object.assign(new Error(`code ${code}`), { code });
  return {
    files,
    failCreate: null,
    async createFile(bucket, id, input) {
      if (this.failCreate) throw this.failCreate;
      if (files.has(id)) throw err(409);
      files.set(id, JSON.parse(input.bytes.toString("utf8")));
    },
    async deleteFile(bucket, id) {
      if (!files.has(id)) throw err(404);
      files.delete(id);
    },
    async readJson(id) {
      if (!files.has(id)) throw err(404);
      return files.get(id);
    },
  };
}

let seq = 0;
function leaseOn(bucket) {
  return createRunLease({
    storage: bucket,
    bucketId: "cricket-stats",
    makeInput: (bytes, name) => ({ bytes, name }),
    readJson: (id) => bucket.readJson(id),
    newRunId: () => `run-${++seq}`,
  });
}

test("a second run in the same container skips without touching Storage", async () => {
  const bucket = fakeBucket();
  const lease = leaseOn(bucket);
  const first = await lease.acquire(NOW);
  assert.equal(first.acquired, true);
  const second = await lease.acquire(NOW + 60_000);
  assert.deepEqual([second.acquired, second.reason], [false, "in_container"]);
  assert.equal(await lease.release(first.lease, NOW + 70_000), null);
  assert.equal(bucket.files.has(LEASE_FILE_ID), false);
  assert.equal((await lease.acquire(NOW + 120_000)).acquired, true);
});

test("a run in another container skips while the lease is live", async () => {
  const bucket = fakeBucket();
  const a = leaseOn(bucket);
  const b = leaseOn(bucket);
  const held = await a.acquire(NOW);
  const skipped = await b.acquire(NOW + 60_000);
  assert.deepEqual([skipped.acquired, skipped.reason], [false, "held"]);
  assert.equal(skipped.holder.runId, held.lease.runId);
  // B's skip leaves B free to run next time, and A's lease untouched.
  await a.release(held.lease, NOW + 90_000);
  assert.equal((await b.acquire(NOW + 120_000)).acquired, true);
});

test("an expired lease left by a killed run is taken over", async () => {
  const bucket = fakeBucket();
  const dead = leaseOn(bucket);
  await dead.acquire(NOW); // never released
  const next = leaseOn(bucket);
  assert.equal((await next.acquire(NOW + 60_000)).acquired, false);
  const later = await next.acquire(NOW + LEASE_TTL_MS + 1);
  assert.equal(later.acquired, true);
  assert.equal(bucket.files.get(LEASE_FILE_ID).runId, later.lease.runId);
});

test("the lease outlives the function's 120 s timeout", () => {
  assert.ok(LEASE_TTL_MS > 120_000);
});

test("a run that outlived its lease does not delete the next holder's", async () => {
  const bucket = fakeBucket();
  const slow = leaseOn(bucket);
  const mine = await slow.acquire(NOW);
  const other = leaseOn(bucket);
  const theirs = await other.acquire(NOW + LEASE_TTL_MS + 1);
  assert.equal(theirs.acquired, true);
  await slow.release(mine.lease, NOW + LEASE_TTL_MS + 5_000);
  assert.equal(bucket.files.get(LEASE_FILE_ID).runId, theirs.lease.runId);
});

test("a lease Storage cannot write lets the run go ahead, says so, and still guards the container", async () => {
  const bucket = fakeBucket();
  bucket.failCreate = Object.assign(new Error("server"), { code: 503 });
  const lease = leaseOn(bucket);
  const got = await lease.acquire(NOW);
  assert.equal(got.acquired, true);
  assert.match(got.degraded, /create failed/);
  assert.equal((await lease.acquire(NOW + 1)).reason, "in_container");
  assert.equal(await lease.release(got.lease, NOW + 2), null);
  bucket.failCreate = null;
  assert.equal((await lease.acquire(NOW + 3)).acquired, true);
});

test("an unreadable lease file is treated as abandoned", async () => {
  const bucket = fakeBucket();
  bucket.files.set(LEASE_FILE_ID, { garbage: true });
  const got = await leaseOn(bucket).acquire(NOW);
  assert.equal(got.acquired, true);
  assert.equal(parseLease({ garbage: true }), null);
  assert.equal(parseLease(null), null);
});

test("two containers racing for an expired lease leave a lease one of them holds", async () => {
  const bucket = fakeBucket();
  await leaseOn(bucket).acquire(NOW);
  const t = NOW + LEASE_TTL_MS + 1;
  const [x, y] = await Promise.all([leaseOn(bucket).acquire(t), leaseOn(bucket).acquire(t)]);
  assert.equal([x, y].filter((r) => r.acquired).length >= 1, true);
  const holder = bucket.files.get(LEASE_FILE_ID).runId;
  const winners = [x, y].filter((r) => r.acquired && !r.degraded).map((r) => r.lease.runId);
  assert.ok(winners.includes(holder));
});

test("a run that never released does not hold this container past its lease", async () => {
  const files = new Set();
  const storage = {
    createFile: async (_bucket, id) => {
      if (files.has(id)) throw Object.assign(new Error("exists"), { code: 409 });
      files.add(id);
    },
    deleteFile: async (_bucket, id) => files.delete(id),
  };
  const leases = createRunLease({ storage, bucketId: "b", makeInput: (bytes) => bytes, readJson: async () => ({ runId: "old", expiresAt: 150_000 }) });
  const stuck = await leases.acquire(0);
  assert.equal(stuck.acquired, true);
  assert.equal((await leases.acquire(60_000)).reason, "in_container");
  const next = await leases.acquire(180_000);
  assert.equal(next.acquired, true);
  await leases.release(stuck.lease, 180_001); // the old run wakes up: it must not free the new one
  assert.equal((await leases.acquire(180_002)).acquired, false);
});
