import { setTimeout as sleep } from "node:timers/promises";

// The whole archive is tens of megabytes. Anything this small is an error page, whatever its status:
// on 2026-12-21 and 22 Cricsheet answered 200 with about 10 KB that was not a zip, and the refit crashed.
export const MIN_ARCHIVE_BYTES = 5 * 1024 * 1024;

/** Why `buffer` is not a complete zip archive, or null when it is. */
export function archiveProblem(buffer, minBytes = MIN_ARCHIVE_BYTES) {
  if (buffer.length < minBytes) return `only ${buffer.length} bytes`;
  if (buffer.readUInt32LE(0) !== 0x04034b50) return "not a zip";
  // The end-of-directory record is in the last 64 KB; without it the download was cut short.
  const end = buffer.lastIndexOf(Buffer.from([0x50, 0x4b, 0x05, 0x06]));
  if (end === -1 || end < buffer.length - 65_557) return "a truncated zip";
  return null;
}

/** Downloads the archive, trying again after each of `delays` when the answer is not a whole zip. */
export async function downloadArchive(
  url,
  { log = () => {}, fetchImpl = fetch, delays = [30_000, 120_000], minBytes = MIN_ARCHIVE_BYTES } = {}
) {
  for (let attempt = 0; ; attempt++) {
    try {
      const resp = await fetchImpl(url, { signal: AbortSignal.timeout(180_000) });
      if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
      const buffer = Buffer.from(await resp.arrayBuffer());
      const problem = archiveProblem(buffer, minBytes);
      if (problem) throw new Error(`${problem} (content-type ${resp.headers?.get?.("content-type") ?? "unknown"})`);
      return buffer;
    } catch (e) {
      if (attempt >= delays.length) throw e;
      log(`Download attempt ${attempt + 1} failed: ${e?.message}; trying again in ${delays[attempt] / 1000} s`);
      await sleep(delays[attempt]);
    }
  }
}
