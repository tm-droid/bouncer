#!/usr/bin/env node
// Counts flashes the way WCAG 2.3.1 does, so the fast cuts are safe for people with photosensitive epilepsy: a flash is
// the picture (or a quarter of it) going up and back down by a tenth of full brightness, with the darker end below 0.8.
// More than three in any second fails.   node scripts/flash-check.mjs [out/trailer.mp4]
import { execFileSync } from "node:child_process";

const file = process.argv[2] ?? "out/trailer.mp4", W = 32, H = 18, FPS = 30;
const raw = execFileSync("ffmpeg", ["-v", "error", "-i", file, "-vf", `fps=${FPS},scale=${W}:${H}:flags=area,format=gray`, "-f", "rawvideo", "-"], { maxBuffer: 1e9 });
const frames = Math.floor(raw.length / (W * H)), light = (v) => { const x = v / 255; return x <= 0.04045 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4; };
// Nine overlapping windows, each a quarter of the picture.
const windows = [0, 8, 16].flatMap((x) => [0, 4, 9].map((y) => [x, y]));
let worst = { count: 0, at: 0 };
for (const [x0, y0] of windows) {
  const swings = []; let ref = null, dir = 0;
  for (let f = 0; f < frames; f++) {
    let sum = 0; for (let y = y0; y < y0 + 9; y++) for (let x = x0; x < x0 + 16; x++) sum += light(raw[f * W * H + y * W + x]);
    const v = sum / 144;
    if (ref === null) { ref = v; continue; }
    if (dir >= 0 && v > ref || dir <= 0 && v < ref) { if (dir === 0 && Math.abs(v - ref) < 0.1) continue; if (dir === 0) { dir = Math.sign(v - ref); swings.push(f); } ref = v; } else if (Math.abs(v - ref) >= 0.1 && Math.min(v, ref) < 0.8) { dir = Math.sign(v - ref); swings.push(f); ref = v; }
  }
  // Two opposing swings make one flash.
  for (let i = 0; i < swings.length; i++) { const n = swings.filter((f) => f >= swings[i] && f < swings[i] + FPS).length / 2; if (n > worst.count) worst = { count: n, at: swings[i] / FPS }; }
}
console.log(`${worst.count > 3 ? "FAIL" : "ok"}: at most ${worst.count} flashes in a second${worst.count ? `, at ${worst.at.toFixed(1)} s` : ""}`);
process.exit(worst.count > 3 ? 1 : 0);
