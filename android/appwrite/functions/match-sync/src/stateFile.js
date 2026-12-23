// Replacing a small JSON state file in an Appwrite Storage bucket.
//
// Appwrite cannot overwrite a file, so a writer deletes and then creates under the same id. Every
// writer did that as `deleteFile(...).catch(() => {})` followed by `createFile`, which has two
// failure modes:
//
//  - a delete that failed for any reason (a 5xx, a timeout, a 402) was ignored, and the create then
//    failed with a 409 against the file that was never deleted, reported as a write failure with
//    the cause thrown away;
//  - a create that failed after a successful delete left no file at all until the next write, and
//    every reader in that gap got a 404 (a lost `active-viewers` closes match-sync's viewer gate, a
//    lost `poll-state` re-announces match starts).
//
// `replaceFile` treats only a 404 on delete as "already gone", reports any other delete failure
// without creating, and retries a failed create once. It does not make the swap atomic; nothing on
// Storage can. It is copied, byte-identical, into each function that uses it (functions deploy as
// isolated archives), and a test keeps the copies in step.

const CREATE_RETRY_DELAY_MS = 300;

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/**
 * Replaces [fileId] in [bucketId] with [bytes]. [makeInput] turns `(bytes, filename)` into the
 * SDK's upload input (`InputFile.fromBuffer`), so this module needs no SDK import. Throws, with the
 * step in the message, when the file could not be replaced; resolves when it was.
 */
export async function replaceFile({
  storage,
  bucketId,
  fileId,
  bytes,
  filename,
  permissions,
  makeInput,
  retryDelayMs = CREATE_RETRY_DELAY_MS,
}) {
  try {
    await storage.deleteFile(bucketId, fileId);
  } catch (e) {
    if (e?.code !== 404) {
      const err = new Error(`delete ${fileId} failed: ${e?.message ?? e}`);
      err.code = e?.code;
      err.step = "delete";
      throw err;
    }
  }
  try {
    await storage.createFile(bucketId, fileId, makeInput(bytes, filename), permissions);
    return;
  } catch (e) {
    // A 409 means another writer created the file in between: its content stands, and writing
    // over it would take another delete. Anything else is worth one more try, because the file is
    // now missing for every reader.
    if (e?.code === 409) {
      const err = new Error(`create ${fileId} lost a race: ${e?.message ?? e}`);
      err.code = 409;
      err.step = "create";
      throw err;
    }
  }
  await sleep(retryDelayMs);
  try {
    await storage.createFile(bucketId, fileId, makeInput(bytes, filename), permissions);
  } catch (e) {
    const err = new Error(`create ${fileId} failed twice; the file is missing until the next write: ${e?.message ?? e}`);
    err.code = e?.code;
    err.step = "create";
    throw err;
  }
}
