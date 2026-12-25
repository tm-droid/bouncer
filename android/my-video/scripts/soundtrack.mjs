#!/usr/bin/env node
// The trailer's sound, made from nothing but arithmetic, so there is no licence to clear and nothing for
// YouTube to claim. Every hit is placed from src/film/cues.json, the same file the picture is cut to.
import { execFileSync, spawnSync } from "node:child_process";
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
const heart = (at, gain = 1) => [0, 0.21].forEach((d, i) => { const s = drop(82, 44, 0.03), f = svf("band", 1.2); play(at + d, 0.4, (i ? 0.5 : 0.75) * gain, (t) => (s(t) + 5 * f(noise(), 420) * Math.exp(-t / 0.03)) * Math.exp(-t / 0.09) * smooth(t / 0.004)); });
const crack = (at, gain = 1) => {
  const f = svf("band", 1.6);
  play(at, 0.14, 1.5 * gain, (t) => f(noise(), 2300) * Math.exp(-t / 0.011), { send: 0.7 });
  [410, 905, 1480, 2310].forEach((hz, i) => play(at, 0.3, (0.5 / (i + 1)) * gain, (t) => Math.sin(TAU * hz * t) * Math.exp(-t / (0.045 / (1 + i * 0.4))), { send: 0.7 }));
};
const clatter = (at, gain = 1) => {
  for (let i = 0; i < 9; i++) {
    const d = 0.03 + i * 0.075 + rnd() * 0.05, hz = 620 + rnd() * 1500, pan = rnd() * 1.2 - 0.6;
    play(at + d, 0.22, 0.26 * gain * Math.exp(-d / 0.5), (t) => (Math.sin(TAU * hz * t) + 0.6 * Math.sin(TAU * hz * 2.71 * t)) * Math.exp(-t / 0.024), { pan, send: 0.8 });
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
/** The people you can pick out of it: shouts on an open vowel, hands, and the few who can whistle. */
const people = (at, len, gain, { rise = 0.25, whistles = 3, low = false } = {}) => {
  const when = () => at + rise * rnd() + (len - rise) * rnd() ** 1.5;
  for (let i = 0; i < len * 30; i++) {
    const hz = (low ? 105 : 165) * 2 ** (rnd() * 1.25), long = 0.3 + rnd() * 0.8, bend = 0.12 + rnd() * 0.2, b = [svf("band", 5), svf("band", 6), svf("band", 7)], open = 0.85 + rnd() * 0.35, wob = 4 + rnd() * 3;
    let ph = rnd();
    play(when(), long, gain * (0.05 + 0.11 * rnd() ** 2), (t) => {
      const x = t / long, now = hz * (1 + bend * Math.sin(Math.PI * Math.min(1, x * 1.3))) * (1 + 0.012 * Math.sin(TAU * wob * t)); ph = (ph + now / SR) % 1;
      const v = ph * 2 - 1 + noise() * 0.25;
      return (b[0](v, 760 * open) + 0.7 * b[1](v, 1240 * open) + 0.35 * b[2](v, 2700)) * smooth(x / 0.18) * smooth((1 - x) / 0.35);
    }, { pan: rnd() * 1.8 - 0.9, send: 0.6 });
  }
  for (let i = 0; i < len * 46; i++) { const f = svf("band", 1.8), hz = 900 + rnd() * 1300; play(when(), 0.05, gain * (0.10 + 0.3 * rnd() ** 3), (t) => f(noise(), hz) * Math.exp(-t / 0.009), { pan: rnd() * 1.8 - 0.9, send: 0.5 }); }
  for (let i = 0; i < whistles; i++) { const a = 1900 + rnd() * 700, long = 0.35 + rnd() * 0.4; let ph = 0; play(when(), long, gain * 0.05, (t) => { const x = t / long; ph += (TAU * a * (1 + 0.32 * smooth(x * 2.2) - 0.18 * smooth(x * 2.2 - 1.1))) / SR; return (Math.sin(ph) + noise() * 0.06) * smooth(x / 0.1) * smooth((1 - x) / 0.2); }, { pan: rnd() * 1.6 - 0.8, send: 0.9 }); }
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
/** The big brass: a low chord that opens like a door. */
const braam = (at, n, gain, long = 1.6) => [0, 7, 12].forEach((up, i) => [-0.5, 0.5].forEach((pan, k) => {
  const o = [0.997, 1.0015, 1.004].map((d) => saw(note(n + up) * d * (k ? 1.002 : 0.999))), f = svf("low", 1.1);
  play(at, long * 1.7, (gain * [0.5, 0.3, 0.32][i]) / 2, (t) => Math.tanh(1.7 * f((o[0]() + o[1]() + o[2]()) / 2, 110 + 1250 * smooth(t / 0.13) * Math.exp(-t / (long * 0.5)))) * smooth(t / 0.03) * Math.exp(-Math.max(0, t - long * 0.35) / (long * 0.42)), { pan, send: 0.5 });
}));
/** A drum the size of a table, hit with a felt stick in a big room. */
const taiko = (at, gain = 1, high = 0) => { const s = drop(150 + high * 60, 58 + high * 34, 0.035), f = svf("band", 0.9); play(at, 1.1, 0.8 * gain, (t) => (Math.tanh(1.5 * s(t)) * Math.exp(-t / 0.24) + 0.5 * f(noise(), 520 + high * 500) * Math.exp(-t / 0.035)) * smooth(t / 0.002), { pan: high ? 0.3 : -0.1, send: 0.55 }); };
/** Low strings, bow bounced off them. */
const spic = (at, n, gain, pan = 0) => { const o = [0.996, 1, 1.005].map((d) => saw(note(n) * d)), f = svf("low", 1.1), h = svf("high", 0.7); play(at, 0.34, gain * 1.6, (t) => h(f((o[0]() + o[1]() + o[2]()) / 3 + noise() * 0.10 * Math.exp(-t / 0.02), 500 + 1900 * Math.exp(-t / 0.05)), 90) * smooth(t / 0.008) * Math.exp(-t / 0.085), { pan, send: 0.55 }); };
/** Strings held long, with the hand rocking on them. `tremble` makes the bow shake instead. */
const strings = (at, len, notes, gain, { from = 500, to = from, attack = 0.5, release = 0.6, tremble = 0 } = {}) => notes.forEach((n, i) => [-0.45, 0.45].forEach((pan, k) => {
  const d = [0.996, 1.001, 1.005], ph = d.map(() => rnd()), f = svf("low", 0.8), v = 4.8 + rnd(), p = rnd() * 6;
  play(at, len + release, (gain * 1.25) / notes.length, (t) => {
    const hz = note(n) * (1 + 0.0035 * smooth(t / 0.6) * Math.sin(TAU * v * t + p)); let x = 0;
    d.forEach((e, j) => { ph[j] = (ph[j] + (hz * (e + k * 0.0012)) / SR) % 1; x += ph[j] * 2 - 1; });
    return f(x / 2, from + (to - from) * smooth(t / len)) * smooth(t / attack) * (t > len ? smooth(1 - (t - len) / release) : 1) * (1 - tremble * (0.5 + 0.5 * Math.sin(TAU * 13 * t + i)));
  }, { pan: pan * (1 - i * 0.08), send: 0.55 });
}));
/** Voices a long way back, on an open vowel. */
const choir = (at, len, notes, gain, release = 1.2) => notes.forEach((n) => [-0.6, 0.6].forEach((pan) => {
  const f = [svf("band", 4), svf("band", 5), svf("band", 6)], v = 4.5 + rnd() * 1.2, p = rnd() * 6; let ph = rnd();
  play(at, len + release, (gain * 1.3) / notes.length, (t) => { ph = (ph + (note(n) * (1 + 0.006 * Math.sin(TAU * v * t + p))) / SR) % 1; const x = ph * 2 - 1 + noise() * 0.05; return (f[0](x, 620) + 0.6 * f[1](x, 1050) + 0.22 * f[2](x, 2600)) * smooth(t / 0.35) * (t > len ? smooth(1 - (t - len) / release) : 1); }, { pan, send: 0.9 });
}));
/** The air pulled out of the room before a hit, and gone by the time it lands. */
const suck = (at, len, gain) => { const f = svf("high", 0.7), g = svf("band", 0.8); play(at - len, len, gain, (t) => { const x = t / len; return (f(noise(), 2600 + 3400 * x) * 0.7 + g(noise(), 300 + 900 * x)) * x ** 3.2 * smooth((1 - x) / 0.02); }, { send: 0.35 }); };
/** A clock nobody is looking at. */
const tick = (at, gain, high) => { const f = svf("band", 7); play(at, 0.09, gain, (t) => f(noise(), high ? 3300 : 2500) * Math.exp(-t / 0.007), { pan: high ? 0.25 : -0.25, send: 0.7 }); };
/** Falls away under everything. */
const under = (at, gain, long = 2.2) => { const s = drop(74, 26, long * 0.45); play(at, long, gain, (t) => s(t) * smooth(t / 0.02) * smooth((long - t) / (long * 0.6))); };
const bell = (at, n, gain) => [1, 2.01, 3.02, 4.6].forEach((m, i) => play(at, 3.5, gain / (1 + i * 1.6), (t) => Math.sin(TAU * note(n) * m * t) * Math.exp(-t / (1.3 / (1 + i * 0.7))) * smooth(t / 0.004), { send: 0.8, pan: i % 2 ? 0.3 : -0.3 }));

// ---- the match. One key (D minor) and one figure in the low strings from the first ball to the name, so the app's part of
// the film is the same piece of music as the cricket's.
const hit = cue.impact, lit = cue.won + 0.22, stop = cue.end - 0.22;
const FIGURE = [38, 38, 41, 38, 45, 38, 41, 40];
/** The figure, from one time to another. `up` adds the octave above as it grows. */
const drive = (from, to, step, a, b, up = 0, notes = FIGURE) => { for (let t = from, k = 0; t < to - 0.02; t += step, k++) { const x = (t - from) / (to - from), g = (a + (b - a) * x) * (k % 4 ? 0.72 : 1); spic(t, notes[k % 8], g, -0.3); spic(t + 0.004, notes[k % 8] + 12, g * (0.35 + up * x), 0.3); } };

crowd(0, cue.won, 0.09, (t) => smooth(t / 1.5) * (t > cue.wicket + hit && t < cue.won - 0.2 ? 0.4 : 1));
// Air over the ground at night, so the quiet parts are not dull.
{ const f = svf("high", 0.7), g = svf("high", 0.7); play(0, cue.won, 0.012, (t) => f(noise(), 5200) * (0.7 + 0.3 * Math.sin(0.8 * t)), { pan: -0.8 }); play(0, cue.won, 0.012, (t) => g(noise(), 5600) * (0.7 + 0.3 * Math.sin(1.1 * t + 2)), { pan: 0.8 }); }

// He waits, then the swing, cut off as the bat meets the ball. The biggest hits are kept for later.
heart(0.35, 0.8); strings(0, cue.phone - 0.15, [26, 38, 45], 0.5, { from: 160, to: 700, attack: 1.1, release: 0.05, tremble: 0.5 });
suck(cue.phone - 0.02, 1.0, 0.6);
crack(cue.phone, 1.1); boom(cue.phone, 0.8, 1.3); braam(cue.phone, 26, 0.75, 1.4);
drive(cue.phone + 0.75, cue.four - 0.1, 0.25, 0.10, 0.34); strings(cue.phone + 0.3, cue.four - cue.phone - 0.5, [38, 45, 50], 0.4, { from: 220, to: 520, attack: 0.9, release: 0.2 });
for (let t = cue.phone + 0.75; t < cue.four - 0.3; t += 1) taiko(t, 0.42);

whoosh(cue.four, hit, 0.8, 300, 2000); boom(cue.four + hit, 0.75); taiko(cue.four + hit, 0.9);
crowd(cue.four + hit, 3.4, 0.34, (t) => smooth(t / 0.4) * Math.exp(-Math.max(0, t - 0.8) / 1.0)); people(cue.four + hit + 0.1, 1.9, 0.7, { whistles: 1 });
strings(cue.four + hit, cue.chance - cue.four - hit - 0.35, [34, 46, 53, 58, 62], 0.55, { from: 900, to: 420, attack: 0.05, release: 0.3 });
drive(cue.fourOut + 0.05, cue.chance - 0.1, 0.25, 0.26, 0.34, 0, FIGURE.map((n) => (n === 38 ? 34 : n))); boom(cue.fourOut + 0.1, 0.45);

// Three balls left. Everything stops but the heart and the clock, and each cut takes the bow a step higher.
boom(cue.chance, 0.6); under(cue.chance, 0.5);
for (let t = cue.chance + 0.1, gap = 0.72; t < cue.bat - 0.66; t += gap, gap = Math.max(0.34, gap * 0.88)) heart(t, 1);
for (let t = cue.chance + 0.5, k = 0; t < cue.bat - 0.6; t += 0.25, k++) tick(t, 0.3 + 0.012 * k, k % 2);
strings(cue.chance + 0.3, cue.bat - cue.chance - 0.55, [62, 63], 0.28, { from: 700, to: 3400, attack: 1.6, release: 0.03, tremble: 0.7 });
[cue.eyes1, cue.odds, cue.mull1].forEach((t, k) => { taiko(t, 0.65 + k * 0.12); braam(t, 26 + k, 0.30 + k * 0.10, 0.45); });
drive(cue.eyes1, cue.bat - 0.3, 0.125, 0.10, 0.34, 0.3); riser(cue.bat - 1.7, 1.55, 0.42); suck(cue.bat - 0.13, 0.5, 0.6);
// A blink of nothing, then the bat.
crack(cue.bat, 1.35); boom(cue.bat, 1.3, 1.4); braam(cue.bat, 26, 0.9, 1.7); under(cue.bat, 0.6); whoosh(cue.bat, 1.1, 0.9, 260, 3400);
// The stand draws breath as it goes up, and lets go as it clears the rope.
crowd(cue.bat + 0.15, 1.1, 0.45, (t) => smooth(t / 0.7) * (1 - 0.7 * smooth((t - 0.75) / 0.3))); people(cue.bat + 0.2, 0.7, 0.5, { whistles: 0, rise: 0.4 });
crowd(cue.cheer - 0.06, 4.4, 0.72, (t) => smooth(t / 0.18) * Math.exp(-Math.max(0, t - 0.9) / 1.2)); people(cue.cheer - 0.05, 3.0, 1.5, { whistles: 5 });
boom(cue.cheer, 0.8); taiko(cue.cheer, 1); braam(cue.cheer, 34, 0.7, 1.6);
strings(cue.cheer, 2.6, [46, 53, 58, 62, 65], 0.62, { from: 1900, to: 700, attack: 0.05, release: 0.7 }); choir(cue.cheer, 2.4, [58, 62, 65], 0.4);
boom(cue.sixOut + 0.1, 0.55); for (let k = 0; k < 6; k++) taiko(cue.sixOut + 0.6 + k * 0.5, 0.6 - k * 0.05);
drive(cue.sixOut + 0.6, cue.wicket - 0.1, 0.25, 0.36, 0.20); suck(cue.wicket + hit, 1.1, 0.55);

// Only the bails go: a tick of wood, not a crash, and the floor falls away under it.
whoosh(cue.wicket, hit, 0.7, 500, 1900);
crack(cue.wicket + hit + 0.02, 0.62); clatter(cue.wicket + hit + 0.05, 0.5); boom(cue.wicket + hit + 0.02, 0.85, 1.6); braam(cue.wicket + hit + 0.02, 25, 0.75, 1.9); under(cue.wicket + hit, 0.7, 3);
crowd(cue.wicket + hit + 0.12, 1.6, 0.34, (t) => smooth(t / 0.35) * Math.exp(-t / 0.9)); people(cue.wicket + hit + 0.15, 0.9, 0.6, { low: true, whistles: 0 });
// The other half of the ground has its say, and dies away under the phone.
crowd(cue.roar - 0.06, 2.6, 0.62, (t) => smooth(t / 0.2) * (1 - 0.85 * smooth((t - 0.85) / 0.35)) * smooth((2.6 - t) / 0.9)); people(cue.roar - 0.05, 1.5, 1.4, { low: true, whistles: 3 });
strings(cue.wicketOut - 0.4, cue.eyes2 - cue.wicketOut + 0.2, [26, 38, 41, 44], 0.45, { from: 260, to: 420, attack: 0.8, release: 0.2, tremble: 0.35 });

// One ball left, for as long as it can be made to last: a heart that quickens, a clock, and a low hit on every cut.
for (let t = cue.wicketOut + 0.6, gap = 0.8; t < cue.last - 0.1; t += gap, gap = Math.max(0.3, gap * 0.9)) if (t < cue.bowl + 0.2 || t > cue.wide + 0.9) heart(t, 1);
for (let t = cue.eyes2, k = 0; t < cue.last - 0.15; t += 0.25, k++) if (t < cue.bowl || t > cue.wide + 1.5) tick(t, 0.34 + 0.006 * k, k % 2);
[cue.eyes2, cue.need2, cue.mull2].forEach((t, k) => { taiko(t, 0.65 + k * 0.1); braam(t, 26 + k, 0.30 + k * 0.10, 0.45); });
strings(cue.eyes2, cue.wide - cue.eyes2 - 0.12, [62, 63], 0.28, { from: 700, to: 2900, attack: 0.9, release: 0.03, tremble: 0.7 });
// The bowler lets go, and the wide lands as a hole in the music with the line writing itself across it.
taiko(cue.bowl + 0.36, 0.9); boom(cue.bowl + 0.36, 0.4); whoosh(cue.ball - 0.05, 0.42, 0.8, 300, 2600); suck(cue.wide - 0.06, 0.5, 0.45);
boom(cue.wide, 1.1, 1.5); strings(cue.wide, 0.7, [56, 62, 63, 68], 0.7, { from: 2600, to: 700, attack: 0.02, release: 0.5 }); braam(cue.wide, 32, 0.7, 1.5); under(cue.wide, 0.6); crowd(cue.wide + 0.1, 1.9, 0.40, (t) => smooth(t / 0.25) * Math.exp(-t / 0.8)); people(cue.wide + 0.15, 1.0, 0.7, { whistles: 0 });
strings(cue.wide + 0.9, cue.last - cue.wide - 1.1, [62, 63, 69], 0.32, { from: 600, to: 4200, attack: 1.8, release: 0.03, tremble: 0.7 });
drive(cue.wide + 2.2, cue.last - 0.25, 0.125, 0.08, 0.36, 0.35);
[cue.eyes3, cue.need1].forEach((t, k) => { taiko(t, 0.85 + k * 0.1); braam(t, 28 + k, 0.45 + k * 0.1, 0.4); });
riser(cue.wide + 1.4, cue.last - cue.wide - 1.55, 0.5);
crack(cue.last + 0.12, 1.25); boom(cue.last + 0.12, 0.7); whoosh(cue.last + 0.12, cue.won - cue.last, 0.8, 300, 3200); suck(lit - 0.05, 0.45, 0.6);

// Every light in the ground: brass, voices, and all of the people.
boom(lit, 1.6, 1.6); boom(lit + 0.01, 0.6); braam(lit, 34, 0.95, 1.2); under(lit, 0.5);
crowd(lit - 0.05, cue.tour - lit + 2.6, 0.82, (t) => smooth(t / 0.3) * (t < cue.tour - lit - 0.2 ? 1 : Math.exp(-(t - (cue.tour - lit - 0.2)) / 1.0))); people(lit, cue.tour - lit + 0.7, 2.0, { whistles: 9, rise: 0.4 });
strings(lit, 1.75, [46, 53, 58, 62, 65, 70], 0.85, { from: 2600, to: 1500, attack: 0.04, release: 0.4 }); choir(lit, 1.75, [58, 62, 65, 70], 0.42, 0.5);
strings(lit + 1.9, cue.tour - lit - 2.1, [48, 55, 60, 64, 67], 0.85, { from: 1700, to: 2600, attack: 0.12, release: 0.2 }); choir(lit + 1.9, cue.tour - lit - 2.1, [60, 64, 67, 72], 0.42, 0.3);
[0, 0.75, 1, 1.9, 2.4].forEach((d) => taiko(lit + d, 0.95)); boom(cue.fans, 0.6);
suck(cue.tour, 0.6, 0.55);

// ---- the app. No beat to dance to: the same figure in the low strings, drums far apart, and a chord that climbs with every page.
const pages = [[cue.tour, cue.words, [38, 50, 57, 62], 26], [cue.words, cue.teams, [34, 50, 58, 65], 34], [cue.teams, cue.end, [33, 52, 57, 61, 69], 33]];
pages.forEach(([from, to, chord, root], n) => {
  const until = Math.min(to, stop), len = until - from;
  boom(from, 0.75 + n * 0.1, 1.3); braam(from, root, 0.5 + n * 0.12, 1.5); taiko(from, 0.9);
  strings(from, len - 0.05, chord, 0.5 + n * 0.12, { from: 420 + n * 380, to: 900 + n * 800, attack: 0.25, release: 0.12 });
  if (n) choir(from, len - 0.05, chord.slice(1), 0.14 + n * 0.08, 0.12);
  drive(from + (n ? 0.5 : 0.6), until, 0.25, 0.20 + n * 0.06, 0.30 + n * 0.08, n * 0.2, FIGURE.map((k) => (k === 38 ? root + (root < 30 ? 12 : 0) : n === 2 && k === 41 ? 40 : k)));
  for (let t = from + (n ? 1 : 1.1); t < until - (n === 2 ? 0.9 : 0.1); t += 1) taiko(t, 0.5 + n * 0.14);
});
// The drums run at the door.
for (let k = 0; k < 6; k++) taiko(cue.end - 1 + k * 0.125, 0.4 + k * 0.1);
riser(cue.end - 2.0, 1.75, 0.45); suck(stop, 0.9, 0.6);

// The name: everything at once, still in the minor, then two low notes and the room.
boom(cue.end, 1.7, 1.8); boom(cue.end + 0.01, 0.8); braam(cue.end, 26, 1.1, 2.6); under(cue.end, 0.8, 3); taiko(cue.end, 1);
strings(cue.end, cue.length - cue.end - 1.9, [26, 38, 50, 57, 62, 65], 0.85, { from: 2200, to: 500, attack: 0.03, release: 1.8 }); choir(cue.end + 0.05, cue.length - cue.end - 2.1, [57, 62, 65], 0.32, 1.9);
bell(cue.end + 0.06, 50, 0.22); bell(cue.end + 1.0, 45, 0.12);

// ---- the hall: eight damped combs into two all-passes, each side its own lengths
const hall = (input, spread) => {
  const out = new Float32Array(N);
  [1557, 1617, 1491, 1422, 1277, 1356, 1188, 1116].forEach((len) => {
    const d = new Float32Array(Math.round((len + spread) * 1.6)); let i = 0, lp = 0;
    for (let k = 0; k < N; k++) { const y = d[i]; lp = y * 0.62 + lp * 0.38; d[i] = input[k] + lp * 0.885; i = (i + 1) % d.length; out[k] += y / 8; }
  });
  [556, 225].forEach((len) => {
    const d = new Float32Array(len + spread); let i = 0;
    for (let k = 0; k < N; k++) { const y = d[i], x = out[k]; d[i] = x + y * 0.5; out[k] = y - x * 0.5; i = (i + 1) % d.length; }
  });
  return out;
};
// The breath before the name, and the blink before the bat: the room goes quiet too. What lands after them is played on top.
const HUSH = [[stop - 0.06, cue.end, 0.02], [cue.bat - 0.14, cue.bat, 0.12]];
const quiet = (t) => HUSH.reduce((g, [from, to, floor]) => (t < from || t >= to ? g : g * (floor + (1 - floor) * (1 - smooth((t - from) / 0.07)))), 1);
const rev = [hall(wet[0], 0), hall(wet[1], 23)];
// What was ringing does not come back when the hush lifts; the hall fills again from what is played next.
for (const [, to] of HUSH.slice(0, 1)) for (const r of rev) for (let k = Math.round(to * SR); k < Math.min(N, (to + 0.5) * SR); k++) r[k] *= 0.35 + 0.65 * smooth((k / SR - to) / 0.5);

const pcm = Buffer.alloc(44 + N * 4);
pcm.write("RIFF", 0); pcm.writeUInt32LE(36 + N * 4, 4); pcm.write("WAVEfmt ", 8); pcm.writeUInt32LE(16, 16); pcm.writeUInt16LE(1, 20); pcm.writeUInt16LE(2, 22);
pcm.writeUInt32LE(SR, 24); pcm.writeUInt32LE(SR * 4, 28); pcm.writeUInt16LE(4, 32); pcm.writeUInt16LE(16, 34); pcm.write("data", 36); pcm.writeUInt32LE(N * 4, 40);
for (let k = 0; k < N; k++) {
  const fade = smooth((N - k) / (SR * 1.2));
  for (let c = 0; c < 2; c++) pcm.writeInt16LE(Math.round(Math.tanh((dry[c][k] + rev[c][k] * 1.05) * 0.6 * quiet(k / SR)) * fade * 32000), 44 + k * 4 + c * 2);
}
const raw = join(root, "public/film/score.wav");
const out = join(root, "public/film/score.m4a");
writeFileSync(raw, pcm);
// One gain for the whole film, then a limiter for the odd peak: levelling as it goes would make the quiet parts loud and the win no bigger than the first ball.
const heard = Number(/I:\s*(-[\d.]+) LUFS\s*Threshold/.exec(spawnSync("ffmpeg", ["-hide_banner", "-i", raw, "-af", "ebur128", "-f", "null", "-"], { encoding: "utf8" }).stderr.split("Summary:")[1])[1]);
execFileSync("ffmpeg", ["-v", "error", "-y", "-i", raw, "-af", `aresample=192000,volume=${(-14 - heard).toFixed(2)}dB,alimiter=limit=0.82:attack=3:release=80:level=false`, "-ar", "48000", "-c:a", "aac", "-b:a", "256k", out], { stdio: "inherit" });
unlinkSync(raw);
console.log(out);
