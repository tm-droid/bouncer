import { Client, Functions, Storage } from "node-appwrite";
import { InputFile } from "node-appwrite/file";
import { parseJsonFile } from "./storageJson.js";
import { createMatchIdSource, planPresence, presenceIds, SYNC_KEY } from "./presencePlan.js";
import { replaceFile } from "./stateFile.js";

// Records a "viewer is watching match X" ping so bouncer-match-sync can gate LLM
// generation to matches someone actually has open (see match-sync/src/main.js).
// Presence is a small { [matchId]: epochMs } map in the cricket-stats bucket.
const BUCKET_ID = process.env.MATCH_CACHE_BUCKET_ID ?? "cricket-stats";
const PRESENCE_FILE = "active-viewers";
const SYNC_FUNCTION = process.env.MATCH_SYNC_FUNCTION_ID ?? "bouncer-match-sync";

export { presenceIds };

// The ids a ping may stamp: only matches on match-sync's own live or upcoming list. Anything else
// was accepted before, so a script naming every live id, or any made-up one, steered match-sync's
// fast tier (LLM rewrites, per-minute writes) and could crowd real viewers out of its 16-match cap.
// Memoised per container; the lists are public files match-sync rewrites at most once a minute.
let storageForLists = null;
const allowedMatchIds = createMatchIdSource({
  readList: async (fileId) => parseJsonFile(await storageForLists.getFileDownload(BUCKET_ID, fileId)),
});

export default async ({ req, res, log, error }) => {
  if (!process.env.APPWRITE_API_KEY) {
    return res.json({ error: "Missing APPWRITE_API_KEY" }, 500);
  }

  let body;
  try {
    body = typeof req.body === "string" ? JSON.parse(req.body) : req.body;
    if (!body || typeof body !== "object" || Array.isArray(body)) throw new Error();
  } catch {
    return res.json({ error: "Body must be a JSON object" }, 400);
  }
  // One id from an open match screen, or several from the Live Update service, which follows
  // every match the user has a live card for and pings them all in one execution.
  const requested = presenceIds(body);
  if (requested.length === 0) {
    return res.json({ error: "Missing matchId" }, 400);
  }

  const client = new Client()
    .setEndpoint(process.env.APPWRITE_FUNCTION_API_ENDPOINT)
    .setProject(process.env.APPWRITE_FUNCTION_PROJECT_ID)
    .setKey(process.env.APPWRITE_API_KEY);
  const storage = new Storage(client);
  storageForLists = storage;

  const now = Date.now();

  const allowed = await allowedMatchIds(now, (msg) => error(`Presence: ${msg}`));
  if (!allowed) {
    // Neither list could be read, so no id can be checked. Not a 200: the device must not count
    // this ping as accepted.
    return res.json({ ok: false, error: "match_lists_unavailable" }, 503);
  }

  // Read-modify-write the presence map. Concurrent pings can race (last write wins,
  // dropping another match's fresh timestamp) — accepted; the next heartbeat heals it.
  let map = {};
  try {
    map = parseJsonFile(await storage.getFileDownload(BUCKET_ID, PRESENCE_FILE));
  } catch (e) {
    if (typeof e?.code === "number" && e.code >= 400 && e.code !== 404) {
      // Appwrite answered with an error (a 5xx, a 429, a 402): the map exists but could not be
      // read, and writing an empty map over it would erase every other match's viewers. Anything
      // without a status (an unparseable body) still starts a fresh map, or one corrupt file would
      // refuse every ping forever.
      error(`Presence read failed: ${e?.message}`);
      return res.json({ ok: false, error: "presence_read_failed" }, 503);
    }
    map = {}; // first ping ever, or an unparseable file a fresh map may replace
  }

  // Already fresh: some viewer of this match pinged moments ago. Writing again changes nothing
  // match-sync can see and cost a delete+create per ping, so N people watching one match were N
  // writes per heartbeat. Capped at one per match per FRESH_SKIP_MS now.
  const plan = planPresence({ requested, allowed, live: allowedMatchIds.live(), map, now });
  const matchId = plan.accepted.join(",");
  if (plan.rejected.length > 0) log(`Presence: not live or upcoming, ignored: ${plan.rejected.join(",")}`);
  if (plan.accepted.length === 0) {
    // A well-formed answer, not a failure: the match is over or was never listed. The device reads
    // `ok` and does not count the ping as accepted.
    return res.json({ ok: false, reason: "not_live", accepted: [], rejected: plan.rejected });
  }
  if (!plan.write) {
    return res.json({ ok: true, matchId, accepted: plan.accepted, rejected: plan.rejected, nextPingMs: plan.nextPingMs, skipped: true });
  }

  try {
    await replaceFile({
      storage,
      bucketId: BUCKET_ID,
      fileId: PRESENCE_FILE,
      bytes: Buffer.from(JSON.stringify(plan.next), "utf8"),
      filename: "active-viewers.json",
      permissions: ["read(\"any\")"],
      makeInput: (bytes, name) => InputFile.fromBuffer(bytes, name),
    });
  } catch (e) {
    // A 5xx, not a 200: the device counts any 2xx as accepted, and this ping stamped nothing. The
    // next heartbeat tries again.
    error(`Presence write failed (${matchId}): ${e?.message}`);
    return res.json({ ok: false, error: "presence_write_failed", matchId }, 503);
  }

  // After the write, so the run it starts already counts this viewer. Asynchronous: the ping does not
  // wait for the run, and match-sync's own lease turns away one that would overlap another.
  let started = false;
  if (plan.startSync) {
    try {
      await new Functions(client).createExecution({ functionId: SYNC_FUNCTION, async: true });
      started = true;
    } catch (e) {
      // The viewer is recorded either way; the next heartbeat tries again.
      error(`Could not start ${SYNC_FUNCTION}: ${e?.code ?? ""} ${e?.message}`);
    }
  }

  const active = Object.keys(plan.next).filter((id) => id !== SYNC_KEY).length;
  log(`Presence ping: ${matchId} (${active} active${started ? `, started sync ${plan.next[SYNC_KEY].runs} this month` : ""}, next in ${Math.round(plan.nextPingMs / 1000)}s)`);
  return res.json({
    ok: true,
    matchId,
    accepted: plan.accepted,
    rejected: plan.rejected,
    active,
    nextPingMs: plan.nextPingMs,
  });
};
