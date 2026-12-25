#!/usr/bin/env node
// The trailer's sound, made from nothing but arithmetic, so there is no licence to clear and nothing for
// YouTube to claim. Every hit is placed from src/film/cues.json, the same file the picture is cut to.
import { execFileSync } from "node:child_process";
import { readFileSync, unlinkSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const cue = JSON.parse(readFileSync(join(root, "src/film/cues.json"), "utf8"));
const SR = 44100;
const N = Math.ceil(cue.length * SR);
const TAU = Math.PI * 2;

let seed = 20221023;
const rnd = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296);
const noise = () => rnd() * 2 - 1;
const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
const smooth = (x) => ((x = clamp(x)), x * x * (3 - 2 * x));

const bus = () => [new Float32Array(N), new Float32Array(N)];
const dry = bus();
const wet = bus(); // sent through the hall as well

/** Adds `f(t)` for `len` seconds from `at`, panned -1 to 1. */
const play = (at, len, gain, f, { pan = 0, send = 0 } = {}) => {
  const from = Math.round(at * SR);
  const l = gain * Math.cos(((pan + 1) * Math.PI) / 4);
  const r = gain * Math.sin(((pan + 1) * Math.PI) / 4);
  for (let i = 0; i < len * SR; i++) {
    const k = from + i;
    if (k < 0) continue;
    if (k >= N) break;
    const v = f(i / SR, i);
    dry[0][k] += v * l; dry[1][k] += v * r;
    if (send) { wet[0][k] += v * l * send; wet[1][k] += v * r * send; }
  }
};

/** State-variable filter; `hz` may change every sample. */
const svf = (mode, q = 0.8) => {
  let low = 0, band = 0;
  return (x, hz) => {
    const f = 2 * Math.sin((Math.PI * Math.min(hz, SR / 6.5)) / SR);
    const high = x - low - band / q;
    band += f * high; low += f * band;
    return mode === "low" ? low : mode === "high" ? high : band;
  };
};
/** A sine whose pitch falls from `a` to `b`. */
const drop = (a, b, tau) => { let ph = 0; return (t) => Math.sin((ph += (TAU * (b + (a - b) * Math.exp(-t / tau))) / SR)); };
const saw = (hz, start = rnd()) => { let p = start; return () => ((p = (p + hz / SR) % 1), p * 2 - 1); };

// ---- instruments
const boom = (at, gain = 1, long = 1) => {
  const s = drop(130, 34, 0.09);
  play(at, 2.4 * long, 0.95 * gain, (t) => Math.tanh(1.8 * s(t)) * Math.exp(-t / (0.55 * long)), { send: 0.25 });
  const f = svf("low"); play(at, 0.5, 0.5 * gain, (t) => f(noise(), 2400 * Math.exp(-t / 0.08) + 90) * Math.exp(-t / 0.12), { send: 0.5 });
};
const heart = (at, gain = 1) => [0, 0.21].forEach((d, i) => { const s = drop(82, 44, 0.03); play(at + d, 0.4, (i ? 0.5 : 0.75) * gain, (t) => s(t) * Math.exp(-t / 0.09) * smooth(t / 0.004)); });
const crack = (at, gain = 1) => {
  const f = svf("band", 1.6);
  play(at, 0.14, 1.5 * gain, (t) => f(noise(), 2300) * Math.exp(-t / 0.011), { send: 0.7 });
  [410, 905, 1480, 2310].forEach((hz, i) => play(at, 0.3, (0.5 / (i + 1)) * gain, (t) => Math.sin(TAU * hz * t) * Math.exp(-t / (0.045 / (1 + i * 0.4))), { send: 0.7 }));
};
const clatter = (at) => {
  crack(at, 0.9);
  for (let i = 0; i < 9; i++) {
    const d = 0.03 + i * 0.075 + rnd() * 0.05, hz = 620 + rnd() * 1500, pan = rnd() * 1.2 - 0.6;
    play(at + d, 0.22, 0.26 * Math.exp(-d / 0.5), (t) => (Math.sin(TAU * hz * t) + 0.6 * Math.sin(TAU * hz * 2.71 * t)) * Math.exp(-t / 0.024), { pan, send: 0.8 });
  }
};
/** A stand full of people: many narrow bands of noise, each wandering on its own. */
const crowd = (at, len, gain, env) => {
  [-0.8, -0.35, 0.05, 0.4, 0.8].forEach((pan, v) => {
    const a = svf("band", 1.3), b = svf("band", 1.7), w = 0.5 + rnd() * 0.7, p = rnd() * 9;
    play(at, len, gain * 0.62, (t) => {
      const sway = 1 + 0.22 * Math.sin(TAU * w * t + p) + 0.12 * Math.sin(TAU * w * 2.7 * t + p * 2);
      const x = noise();
      return (a(x, 620 + v * 70 + 130 * Math.sin(TAU * 0.23 * t + p)) + 0.55 * b(x, 1500 + v * 130)) * sway * env(t);
    }, { pan, send: 0.35 });
  });
};
const whoosh = (at, len, gain, a, b) => { const f = svf("band", 1.1); play(at, len, gain, (t) => { const x = t / len; return f(noise(), a * (b / a) ** x) * Math.sin(Math.PI * x) ** 2; }, { send: 0.3 }); };
const riser = (at, len, gain) => {
  const f = svf("high", 1); const o = [0, 0.006, -0.007].map((d) => ({ d, p: rnd() }));
  play(at, len, gain, (t) => {
    const x = t / len, hz = 73.4 * 2 ** (x * 2);
    const tone = o.reduce((s, v) => ((v.p = (v.p + (hz * (1 + v.d)) / SR) % 1), s + v.p * 2 - 1), 0) / 3;
    return (f(noise(), 600 + 5200 * x * x) * 0.4 + tone * 0.28) * x ** 2.4;
  }, { send: 0.4 });
};
const note = (n) => 440 * 2 ** ((n - 69) / 12);
const pad = (at, len, notes, gain, bright = 900, attack = 0.5, release = 1) => notes.forEach((n, i) => {
  [-0.35, 0.35].forEach((pan, s) => {
    const o = [saw(note(n) * (1 + (s ? 0.003 : -0.003))), saw(note(n) * (1 + (s ? -0.005 : 0.006)))], f = svf("low", 0.9);
    play(at, len + release, gain / notes.length, (t) => f(o[0]() + o[1](), bright * (0.75 + 0.25 * Math.sin(0.9 * t + i))) * smooth(t / attack) * (t > len ? smooth(1 - (t - len) / release) : 1), { pan, send: 0.45 });
  });
});
const kick = (at, gain = 1) => { const s = drop(165, 47, 0.028); play(at, 0.36, 0.95 * gain, (t) => Math.tanh(1.6 * s(t)) * Math.exp(-t / 0.12)); const c = svf("high"); play(at, 0.02, 0.22 * gain, (t) => c(noise(), 3000) * Math.exp(-t / 0.004)); };
const clap = (at) => [0, 0.011, 0.023].forEach((d) => { const f = svf("band", 1.4); play(at + d, 0.22, 0.5, (t) => f(noise(), 1700) * Math.exp(-t / (d > 0.02 ? 0.075 : 0.01)), { send: 0.5 }); });
const hat = (at, gain) => { const f = svf("high"); play(at, 0.06, gain, (t) => f(noise(), 6500) * Math.exp(-t / 0.018), { pan: 0.25 }); };
const pluck = (at, n, gain, pan) => { const o = saw(note(n)), f = svf("low", 1.6); play(at, 0.5, gain, (t) => f(o(), 380 + 3600 * Math.exp(-t / 0.07)) * Math.exp(-t / 0.16), { pan, send: 0.6 }); };
const bell = (at, n, gain) => [1, 2.01, 3.02, 4.6].forEach((m, i) => play(at, 3.5, gain / (1 + i * 1.6), (t) => Math.sin(TAU * note(n) * m * t) * Math.exp(-t / (1.3 / (1 + i * 0.7))) * smooth(t / 0.004), { send: 0.8, pan: i % 2 ? 0.3 : -0.3 }));

// ---- the match
const hit = cue.impact;
crowd(0, cue.won, 0.10, (t) => smooth(t / 1.5) * (t > cue.wicket + hit && t < cue.won - 0.2 ? 0.45 : 1));

// He waits, then the swing, cut off as the bat meets the ball.
heart(0.35, 0.7);
riser(0.1, cue.black - 0.1, 0.5); whoosh(cue.black - 0.5, 0.55, 0.9, 240, 2600);
crack(cue.black, 1.2); boom(cue.black, 1.1, 1.4);
pad(cue.black, cue.four - cue.black - 0.5, [26, 38, 45], 0.5, 210, 0.6, 0.4);
boom(cue.phone, 0.5);
for (let t = cue.phone + 0.5; t < cue.four - 0.3; t += 0.8) heart(t, 0.8);

whoosh(cue.four, hit, 0.8, 300, 2000); boom(cue.four + hit, 0.85);
crowd(cue.four + hit, 3.4, 0.4, (t) => smooth(t / 0.4) * Math.exp(-Math.max(0, t - 0.8) / 1.0));
pad(cue.four + hit, 3.4, [33, 45, 52, 57], 0.5, 900, 0.05, 0.5);
boom(cue.fourOut + 0.1, 0.5);

for (let t = cue.chance; t < cue.bat - 0.7; t += 0.62) heart(t, 1);
riser(cue.bat - 1.7, 1.7, 0.55);
crack(cue.bat, 1.3); boom(cue.bat, 1.25, 1.3); whoosh(cue.bat, 1.1, 0.9, 260, 3400);
// The stand draws breath as it goes up, and lets go as it clears the rope.
crowd(cue.bat + 0.15, 1.1, 0.45, (t) => smooth(t / 0.7) * (1 - 0.7 * smooth((t - 0.75) / 0.3)));
crowd(cue.cheer - 0.06, 4.6, 0.9, (t) => smooth(t / 0.14) * Math.exp(-Math.max(0, t - 0.9) / 1.2)); boom(cue.cheer, 0.7);
pad(cue.bat, 5.4, [38, 50, 57, 62, 66], 0.62, 1500, 0.05, 0.6);
boom(cue.sixOut + 0.1, 0.6);
riser(cue.wicket - 0.9, 0.9 + hit, 0.42);

whoosh(cue.wicket, hit, 0.9, 500, 1900);
clatter(cue.wicket + hit); boom(cue.wicket + hit, 1.25, 1.5);
crowd(cue.wicket + hit + 0.12, 1.6, 0.42, (t) => smooth(t / 0.35) * Math.exp(-t / 0.9));
// The other half of the ground has its say, and the cut to the phone shuts the door on it.
crowd(cue.roar - 0.06, 1.7, 0.8, (t) => smooth(t / 0.12) * (1 - smooth((t - 1.1) / 0.45)));
pad(cue.wicket + hit, 2.7, [26, 38, 41, 45], 0.55, 420, 0.03, 0.9);
for (let t = cue.wicketOut + 0.3; t < cue.won - 0.4; t += t > cue.level + 0.6 ? 0.5 : 0.8) heart(t, 1);
riser(cue.level + 0.3, cue.won - cue.level - 0.3, 0.62);

crack(cue.won - 0.06, 1.1); boom(cue.won, 1.35, 1.5);
crowd(cue.won, cue.tour - cue.won + 2.5, 0.85, (t) => smooth(t / 0.3) * (t < cue.tour - cue.won - 0.2 ? 1 : Math.exp(-(t - (cue.tour - cue.won - 0.2)) / 0.9)));
boom(cue.arms, 0.6);
pad(cue.won, cue.tour - cue.won - 0.25, [38, 50, 57, 62, 66, 69], 0.95, 2300, 0.03, 0.3);
[74, 78, 81, 86].forEach((n, i) => bell(cue.won + 0.12 * i, n, 0.13));
whoosh(cue.tour - 0.7, 0.75, 0.8, 300, 4200);

// ---- the app, on the beat: D, A, B minor, A
const beat = cue.tourBeat / 4;
const CHORDS = [[38, 62, 66, 69], [33, 61, 64, 69], [35, 62, 66, 71], [33, 61, 64, 69]];
boom(cue.tour, 0.9);
CHORDS.forEach((chord, bar) => {
  const at = cue.tour + bar * cue.tourBeat;
  pad(at, cue.tourBeat - 0.06, chord.slice(1), 0.42, 1300 + bar * 180, 0.02, 0.08);
  for (let b = 0; b < 4; b++) { kick(at + b * beat); if (b % 2) clap(at + b * beat); hat(at + (b + 0.5) * beat, 0.3); hat(at + (b + 0.25) * beat, 0.12); hat(at + (b + 0.75) * beat, 0.12); }
  for (let e = 0; e < 8; e++) {
    const o = saw(note(chord[0])), f = svf("low", 1.2);
    if (e % 2 || e === 0) play(at + (e * beat) / 2, beat / 2, 0.42, (t) => f(o(), 260 + 700 * Math.exp(-t / 0.05)) * smooth(t / 0.004) * smooth((beat / 2 - t) / 0.03));
  }
  [1, 2, 3, 2, 1, 3, 2, 3, 1, 2, 3, 2, 3, 1, 2, 3].forEach((v, s) => pluck(at + (s * beat) / 4, chord[v] + 12, 0.2, s % 2 ? 0.45 : -0.45));
});
riser(cue.end - 1.6, 1.6, 0.42);

boom(cue.end, 1.15, 1.6);
pad(cue.end, cue.length - cue.end - 2.2, [26, 38, 50, 57, 62, 66], 0.8, 1500, 0.02, 2.1);
[74, 81, 86].forEach((n, i) => bell(cue.end + 0.05 + 0.16 * i, n, 0.12));

// ---- the hall: eight damped combs into two all-passes, each side its own lengths
const hall = (input, spread) => {
  const out = new Float32Array(N);
  [1557, 1617, 1491, 1422, 1277, 1356, 1188, 1116].forEach((len) => {
    const d = new Float32Array(Math.round((len + spread) * 1.6)); let i = 0, lp = 0;
    for (let k = 0; k < N; k++) { const y = d[i]; lp = y * 0.62 + lp * 0.38; d[i] = input[k] + lp * 0.86; i = (i + 1) % d.length; out[k] += y / 8; }
  });
  [556, 225].forEach((len) => {
    const d = new Float32Array(len + spread); let i = 0;
    for (let k = 0; k < N; k++) { const y = d[i], x = out[k]; d[i] = x + y * 0.5; out[k] = y - x * 0.5; i = (i + 1) % d.length; }
  });
  return out;
};
const rev = [hall(wet[0], 0), hall(wet[1], 23)];

const pcm = Buffer.alloc(44 + N * 4);
pcm.write("RIFF", 0); pcm.writeUInt32LE(36 + N * 4, 4); pcm.write("WAVEfmt ", 8); pcm.writeUInt32LE(16, 16); pcm.writeUInt16LE(1, 20); pcm.writeUInt16LE(2, 22);
pcm.writeUInt32LE(SR, 24); pcm.writeUInt32LE(SR * 4, 28); pcm.writeUInt16LE(4, 32); pcm.writeUInt16LE(16, 34); pcm.write("data", 36); pcm.writeUInt32LE(N * 4, 40);
for (let k = 0; k < N; k++) {
  const fade = smooth((N - k) / (SR * 1.2));
  for (let c = 0; c < 2; c++) pcm.writeInt16LE(Math.round(Math.tanh((dry[c][k] + rev[c][k] * 0.9) * 0.62) * fade * 32000), 44 + k * 4 + c * 2);
}
const raw = join(root, "public/film/score.wav");
const out = join(root, "public/film/score.m4a");
writeFileSync(raw, pcm);
execFileSync("ffmpeg", ["-v", "error", "-y", "-i", raw, "-af", "loudnorm=I=-14:TP=-1.2:LRA=12", "-ar", "48000", "-c:a", "aac", "-b:a", "256k", out], { stdio: "inherit" });
unlinkSync(raw);
console.log(out);
