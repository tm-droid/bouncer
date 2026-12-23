// One match-sync run at a time.
//
// The function is scheduled every minute with a 120 s timeout and a 90 s LLM budget, so a run that
// overruns its minute overlaps the next. Overlapping runs corrupted each other: run state lives at
// module scope and is shared by every execution in a warm container (`readsThisRun` reset under a
// run mid-flight, `llmDeadlineAt` moved, `backlogCtx` nulled), and two runs that both
// read-modify-wrote `rewrite-backlog` or `poll-state` lost each other's updates, which drops held
// commentary deliveries without a trace.
//
// A run now takes a lease before it touches any of that, and a run that cannot get one returns
// without doing anything. Two layers:
//
//  1. In this container: a run that finds another run of this container still in flight skips at
//     once, with no Storage call. This is the overlap that shares module state.
//  2. Across containers: a lease file in the bucket. Creating a file whose id exists answers 409,
//     which is an atomic test-and-set. The file names its run and when it expires; a run that
//     finds an expired lease (its holder was killed before it could release) deletes it and tries
//     once more. The expiry outlives the function timeout, so a run that is still alive never
//     loses its lease to the next one.
//
// The lease is released at the end of every run, so the next minute starts on time. A killed run
// costs at most the minutes until its lease expires.
//
// What it does not cover: Storage has no conditional delete, so two runs that find the same
// expired lease at the same moment can both remove it and both win. That needs a run killed before
// it released and two runs starting within the same few hundred milliseconds after it, which a
// once-a-minute schedule does not produce.
//
// No SDK import: [makeInput] wraps the SDK's `InputFile.fromBuffer`, so this is testable alone.

export const LEASE_FILE_ID = "match-sync-lease";
/** The function's timeout is 120 s; the lease outlives it so a live holder never loses it. */
export const LEASE_TTL_MS = 150_000;

/** What the lease file says, or null when it says nothing usable. */
export function parseLease(raw) {
  if (!raw || typeof raw !== "object") return null;
  const expiresAt = Number(raw.expiresAt);
  if (!Number.isFinite(expiresAt) || typeof raw.runId !== "string") return null;
  return { runId: raw.runId, expiresAt, startedAt: Number(raw.startedAt) || 0 };
}

/**
 * A run-lease manager for one container. `acquire` resolves to
 *   `{ acquired: true, lease }` — go ahead, and call `release(lease)` on every way out;
 *   `{ acquired: false, reason, holder }` — another run holds it ("in_container" | "held");
 *   `{ acquired: true, lease, degraded: message }` — the lease could not be read or written
 *     for a reason other than another holder. The run goes ahead: a Storage fault that stops the
 *     lease would stop the run's own writes too, and failing closed here would stop the match lists
 *     and every surface they feed on a fault the run might not even hit.
 */
export function createRunLease({
  storage,
  bucketId,
  makeInput,
  readJson,
  fileId = LEASE_FILE_ID,
  ttlMs = LEASE_TTL_MS,
  newRunId = () => `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`,
}) {
  // This container's run, `{runId, expiresAt}`. It expires like the file does: a run that timed out with a call that
  // never settles does not release, and would otherwise make every later run in this container skip.
  let inFlight = null;

  async function create(lease) {
    const bytes = Buffer.from(JSON.stringify(lease), "utf8");
    await storage.createFile(bucketId, fileId, makeInput(bytes, `${fileId}.json`), ['read("any")']);
  }

  async function readHolder() {
    try {
      return { lease: parseLease(await readJson(fileId)) };
    } catch (e) {
      // Released between our 409 and this read: free again.
      if (e?.code === 404) return { gone: true };
      return { error: e };
    }
  }

  return {
    async acquire(now = Date.now()) {
      if (inFlight && inFlight.expiresAt > now) return { acquired: false, reason: "in_container", holder: inFlight };
      const lease = { runId: newRunId(), startedAt: now, expiresAt: now + ttlMs };
      // Claimed before the first await, so a second run arriving in this container meanwhile sees it.
      inFlight = { runId: lease.runId, expiresAt: lease.expiresAt };
      try {
        for (let attempt = 0; attempt < 2; attempt++) {
          try {
            await create(lease);
            return { acquired: true, lease: { ...lease, fileHeld: true } };
          } catch (e) {
            if (e?.code !== 409) {
              return { acquired: true, lease, degraded: `lease create failed: ${e?.message ?? e}` };
            }
          }
          if (attempt > 0) break;
          const held = await readHolder();
          if (held.error) {
            return { acquired: true, lease, degraded: `lease read failed: ${held.error?.message ?? held.error}` };
          }
          if (held.lease && held.lease.expiresAt > now) {
            inFlight = null;
            return { acquired: false, reason: "held", holder: held.lease };
          }
          if (!held.gone) {
            // Expired or unreadable: its holder died without releasing. Remove it and try once more;
            // a second 409 means another run got there first, and that run is the holder.
            try {
              await storage.deleteFile(bucketId, fileId);
            } catch (e) {
              if (e?.code !== 404) {
                return { acquired: true, lease, degraded: `stale lease delete failed: ${e?.message ?? e}` };
              }
            }
          }
        }
        inFlight = null;
        return { acquired: false, reason: "held", holder: null };
      } catch (e) {
        inFlight = null;
        throw e;
      }
    },

    /**
     * Ends [lease]: clears this container's mark and, when the run holds the lease file, deletes it.
     * Never throws; returns a message when the file could not be released, for the caller to log
     * (the lease then expires on its own).
     *
     * Within its expiry the file can only be this run's (nobody takes an unexpired lease), so it is
     * deleted directly. Past it, another run may hold the file by now and it is read first: a run
     * that outlived its lease must not delete the next holder's.
     */
    async release(lease, now = Date.now()) {
      if (!lease) return null;
      if (inFlight?.runId === lease.runId) inFlight = null;
      if (!lease.fileHeld) return null;
      try {
        if (now >= lease.expiresAt) {
          const held = await readHolder();
          if (held.gone) return null;
          if (held.error) return `lease release read failed: ${held.error?.message ?? held.error}`;
          if (held.lease?.runId !== lease.runId) return null;
        }
        await storage.deleteFile(bucketId, fileId);
        return null;
      } catch (e) {
        if (e?.code === 404) return null;
        return `lease release failed: ${e?.message ?? e}`;
      }
    },
  };
}
