/**
 * Next.js flight-payload parsing.
 *
 * Cricbuzz serves App Router pages: there is no `__NEXT_DATA__` block, only a stream of
 * `self.__next_f.push([1, "<payload>"])` calls whose second element is a JSON fragment with a
 * short hex-and-colon prefix. Every server-side reader of a Cricbuzz page goes through this —
 * the match list, the live page, the scorecard and the profile pages — so it lives in one file.
 *
 * Vendored byte-identically into every function directory that needs it, for the same reason
 * `cricbuzz-http.js` is: `tools/deploy-function.mjs` builds each deployment with
 * `tar -C <that function's dir> .`, so nothing outside a function's own directory reaches the
 * container. `NextFlightVendorParityTest` fails the build if the copies drift.
 *
 * Port of `forEachNextFlightPayload` in `CricBuzzScraper.kt`.
 */

function parseLenient(s) {
  try {
    return JSON.parse(s);
  } catch {
    return null;
  }
}

function normalizeNextFlightPayload(raw) {
  let normalized = String(raw).trim();
  const colonIndex = normalized.indexOf(":");
  if (colonIndex >= 1 && colonIndex <= 9) {
    const prefix = normalized.slice(0, colonIndex);
    if ([...prefix].every((c) => /[0-9a-f]/i.test(c))) {
      normalized = normalized.slice(colonIndex + 1);
    }
  }
  if (normalized.startsWith("I")) normalized = normalized.slice(1);
  normalized = normalized.trim();
  return normalized.startsWith("{") || normalized.startsWith("[") ? normalized : null;
}

function findMatchingParenEnd(html, openParenIdx) {
  let parenCount = 0;
  let inString = false;
  let escape = false;
  for (let i = openParenIdx; i < html.length; i++) {
    const ch = html[i];
    if (escape) {
      escape = false;
      continue;
    }
    if (ch === "\\") {
      escape = true;
      continue;
    }
    if (ch === '"') {
      inString = !inString;
      continue;
    }
    if (inString) continue;
    if (ch === "(") parenCount++;
    else if (ch === ")") {
      parenCount--;
      if (parenCount === 0) return i;
    }
  }
  return -1;
}

/** The string a `push([1, "..."])` call carries, or null for any other push. */
function pushedString(scriptContent) {
  const el = parseLenient(scriptContent);
  return Array.isArray(el) && typeof el[1] === "string" ? el[1] : null;
}

/**
 * The `id:value` rows of a stretch of flight stream.
 *
 * A row ends at a newline, except a text row (`id:T<byte length in hex>,<text>`), which ends after
 * that many UTF-8 bytes and has no newline, so the next row starts right behind it.
 */
function flightRows(stream) {
  const rows = [];
  const textRow = /[0-9a-f]+:T([0-9a-f]+),/y;
  let pos = 0;
  while (pos < stream.length) {
    textRow.lastIndex = pos;
    const text = textRow.exec(stream);
    if (text) {
      pos = textRow.lastIndex;
      for (let bytes = Number.parseInt(text[1], 16); bytes > 0 && pos < stream.length; ) {
        const code = stream.codePointAt(pos);
        bytes -= code < 0x80 ? 1 : code < 0x800 ? 2 : code < 0x10000 ? 3 : 4;
        pos += code < 0x10000 ? 1 : 2;
      }
      continue;
    }
    const newline = stream.indexOf("\n", pos);
    const end = newline === -1 ? stream.length : newline;
    rows.push(stream.slice(pos, end));
    pos = end + 1;
  }
  return rows;
}

/**
 * Every JSON row on the page, in order.
 *
 * Cricbuzz used to send one row per push. Since late November 2026 it sends the whole stream in one
 * push, and Next.js may also cut a row across two. So a push that is not one row by itself is joined
 * with its neighbours and split on the stream's own row boundaries.
 */
function forEachNextFlightPayload(html, cb) {
  const startMarker = "self.__next_f.push(";
  let pending = "";
  const flush = () => {
    for (const row of flightRows(pending)) {
      const payload = normalizeNextFlightPayload(row);
      const parsed = payload && parseLenient(payload);
      if (parsed) cb(parsed);
    }
    pending = "";
  };
  let startIndex = 0;
  while (true) {
    const idx = html.indexOf(startMarker, startIndex);
    if (idx === -1) break;
    const openParenIdx = idx + startMarker.length - 1;
    const endIdx = findMatchingParenEnd(html, openParenIdx);
    if (endIdx === -1) {
      startIndex = idx + 1;
      continue;
    }
    startIndex = endIdx + 1;
    const pushed = pushedString(html.substring(openParenIdx + 1, endIdx));
    if (pushed === null) continue;
    const payload = normalizeNextFlightPayload(pushed);
    const parsed = payload && parseLenient(payload);
    if (parsed) {
      flush();
      cb(parsed);
    } else {
      pending += pushed;
    }
  }
  flush();
}

export { forEachNextFlightPayload };
