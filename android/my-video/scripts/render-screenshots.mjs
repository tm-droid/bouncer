#!/usr/bin/env node
// Renders the Play Store pictures (src/store) into out/store/, numbered in upload order: eight phone
// screenshots and the banner. Then checks each against Play's rules: a PNG with no transparency, the exact
// size, at most 8 MB (the banner 15 MB). Exits non-zero if one breaks them. `node … live banner` does only those.
import { execFileSync } from "node:child_process";
import { mkdirSync, readFileSync, statSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const out = join(root, "out", "store");
const SHOTS = ["live", "wicket", "six", "graphs", "words", "teams", "tables", "dark"];
const MB = 1024 * 1024;
const PICTURES = [
  ...SHOTS.map((id, i) => ({ id, file: `${i + 1}-${id}.png`, width: 1080, height: 1920, max: 8 * MB })),
  { id: "banner", file: "banner.png", width: 1024, height: 500, max: 15 * MB },
  { id: "channel", file: "youtube-channel-banner.png", width: 2560, height: 1440, max: 6 * MB },
  { id: "thumb", file: "youtube-thumbnail.png", width: 1920, height: 1080, max: 50 * MB },
];

/** Width, height and colour type out of the IHDR chunk, which always comes first. */
const header = (file) => {
  const b = readFileSync(file);
  if (b.toString("latin1", 1, 4) !== "PNG") throw new Error(`${file}: not a PNG`);
  return { width: b.readUInt32BE(16), height: b.readUInt32BE(20), clear: b[25] === 4 || b[25] === 6 };
};

mkdirSync(out, { recursive: true });
const only = process.argv.slice(2);
const unknown = only.filter((id) => !PICTURES.some((p) => p.id === id));
if (unknown.length) throw new Error(`No picture called ${unknown.join(", ")}. There are: ${PICTURES.map((p) => p.id).join(", ")}`);
const broken = PICTURES.filter(({ id }) => !only.length || only.includes(id)).filter(({ id, file, width, height, max }) => {
  const path = join(out, file);
  execFileSync("npx", ["remotion", "still", "src/store/index.tsx", id, path, "--gl=angle", "--log=error"], { cwd: root, stdio: "inherit" });
  const it = header(path), bytes = statSync(path).size;
  const ok = it.width === width && it.height === height && !it.clear && bytes <= max;
  console.log(`${ok ? "ok  " : "FAIL"} ${file} ${it.width}x${it.height} ${(bytes / MB).toFixed(1)} MB${it.clear ? " has transparency" : ""}`);
  return !ok;
});
if (broken.length) process.exit(1);
