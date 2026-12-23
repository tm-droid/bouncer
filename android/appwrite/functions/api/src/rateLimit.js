// Per-caller rate limits for the public routes of bouncer-api.
//
// The routes are `execute("any")`, and executions are an org-wide quota shared with
// bouncer-match-sync's every-minute schedule: a flood of anonymous calls can stop every function,
// the scheduled sync included. The only limit there used to be was on /player-search, keyed on the
// client-supplied `x-bouncer-device` header and skipped when that header was missing, so a caller
// that left it out, or sent a fresh UUID each time, was never limited.
//
// Every request is now counted against the caller's IP, which Appwrite itself puts on the execution
// as `x-appwrite-client-ip` ("the IP of the client creating the execution"). Callers cannot supply
// it: the executions API answers 400 to any caller-supplied `x-appwrite-*` header (measured
// 2026-10-13, see main.js). A request that arrives without it is counted in one shared "unknown"
// bucket, so a missing header narrows what a caller gets instead of switching the limit off.
// `x-bouncer-device` is still honoured as a second, tighter bucket when present: devices behind one
// carrier NAT share an IP, and the device bucket is what stops one runaway install from spending
// the whole IP's allowance. It is never a way around the IP bucket.
//
// Counters live in container memory, so the limit is per container and therefore approximate: a
// caller spread across several warm containers gets a multiple of it. Persisting a counter per
// request would cost a database write per execution against a 250k/month write budget, which is
// the very spend this guards. The bound that matters, one caller cannot hold the quota, holds.

/** Fixed windows, per route. `perIp` is looser than `perDevice` because an IP can be many phones. */
export const ROUTE_LIMITS = {
  // A search box fires several queries per search; the device also debounces and caches.
  "/player-search": { windowMs: 60_000, perDevice: 20, perIp: 60 },
  // A device heartbeats every 20 s at the fastest, from an open match screen and from the Live Update service.
  "/presence": { windowMs: 60_000, perDevice: 8, perIp: 60 },
  // The headline list plus one call per article opened.
  "/news": { windowMs: 60_000, perDevice: 30, perIp: 90 },
};

/** Longest device id honoured; DeviceIdentity sends a 36-character UUID. */
const MAX_DEVICE_ID_LENGTH = 64;
/** What `DeviceIdentity.id` reports before it is initialised: shared by many installs, so no key. */
const UNIDENTIFIED_DEVICE = "unidentified";
const UNKNOWN_IP = "unknown";

/** Header lookup that tolerates any casing the runtime hands over. */
function header(headers, name) {
  if (!headers || typeof headers !== "object") return "";
  const direct = headers[name];
  if (direct !== undefined && direct !== null) return String(direct);
  for (const [k, v] of Object.entries(headers)) {
    if (k.toLowerCase() === name && v !== undefined && v !== null) return String(v);
  }
  return "";
}

/**
 * The keys a request is counted under: the Appwrite-supplied client IP (or "unknown") and, when the
 * device sent a usable id, that id.
 */
export function callerKeys(headers) {
  const ip = header(headers, "x-appwrite-client-ip").trim() || UNKNOWN_IP;
  const rawDevice = header(headers, "x-bouncer-device").trim();
  const device =
    rawDevice && rawDevice !== UNIDENTIFIED_DEVICE && rawDevice.length <= MAX_DEVICE_ID_LENGTH
      ? rawDevice
      : null;
  return { ip, device };
}

/**
 * A limiter over [limits] (route -> `{windowMs, perIp, perDevice}`). `check` counts the request and
 * says whether it is over either bucket. A route with no entry is never limited.
 *
 * [maxKeys] bounds the counter map: keys come from callers, so an unbounded map is a memory leak an
 * attacker can drive. Expired windows are swept first, then the oldest keys.
 */
export function createRateLimiter({ limits = ROUTE_LIMITS, maxKeys = 5_000 } = {}) {
  const counters = new Map(); // key -> { start, count, windowMs }

  function hit(key, windowMs, max, now) {
    let c = counters.get(key);
    if (!c || now - c.start >= windowMs) {
      counters.delete(key); // re-inserted below, so the map stays in rough age order
      c = { start: now, count: 0, windowMs };
      counters.set(key, c);
    }
    c.count += 1;
    return c.count > max;
  }

  function bound(now) {
    if (counters.size <= maxKeys) return;
    for (const [k, c] of counters) if (now - c.start >= c.windowMs) counters.delete(k);
    for (const k of counters.keys()) {
      if (counters.size <= maxKeys) break;
      counters.delete(k);
    }
  }

  return {
    /** `{limited, by, ip, device}`; `by` is "ip", "device" or null. */
    check(route, headers, now = Date.now()) {
      const { ip, device } = callerKeys(headers);
      const limit = limits[route];
      if (!limit) return { limited: false, by: null, ip, device };
      // The device first: what it is refused is not charged to the IP, or one runaway phone would block everyone
      // behind its address. A caller that switches ids to dodge this bucket still spends the IP's.
      const deviceOver = device ? hit(`${route}|device|${device}`, limit.windowMs, limit.perDevice, now) : false;
      const ipOver = !deviceOver && hit(`${route}|ip|${ip}`, limit.windowMs, limit.perIp, now);
      bound(now);
      return { limited: ipOver || deviceOver, by: ipOver ? "ip" : deviceOver ? "device" : null, ip, device };
    },
    /** For tests and logs. */
    size: () => counters.size,
  };
}
