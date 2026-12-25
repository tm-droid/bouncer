import { Easing, interpolate } from "remotion";
import { onPage } from "./handset";
import { LIT } from "./look";
import type { ShotOf, Take } from "./Stage";

type P = [number, number, number];
const ease = Easing.bezier(0.45, 0, 0.15, 1), land = Easing.bezier(0.16, 1, 0.3, 1);
const go = (t: number, from: number, to: number, a = 0, b = 1, e = ease) => interpolate(t, [from, to], [a, b], { extrapolateLeft: "clamp", extrapolateRight: "clamp", easing: e });
const mix = (a: P, b: P, u: number): P => [a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u];
const add = (a: P, b: P): P => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
/** What the light and the lens do unless a shot says otherwise. */
const NIGHT = { beams: 1, crowd: 1, metal: 1, mirror: [[0.62, 0.42], [-0.75, 0.36]] as Take["mirror"], aperture: 0.032, fov: 26 };
/** The scoreboard at the top of the match page, and the line under it that says what is needed. */
const SCORE = onPage(540, 420), NEED = onPage(540, 700);

/** The ground is sharp and the phone is a shape in front of it; then the focus comes to the score. */
export const arrive: ShotOf = (t) => {
  const rack = go(t, 0.1, 0.8), push = go(t, 0, 2.9, 0, 1, Easing.out(Easing.quad));
  return { ...NIGHT, phone: { at: [0.62, -0.42, 0], turn: [-0.05, -0.34 + push * 0.13, 0] }, eye: [0.1 - push * 0.08, 0, 3.1 - push * 0.36], to: [0.08, 0.02, 0], focus: mix([0.6, 0.4, -9], [0.62, 0.35, 0.02], rack), aperture: 0.036, slow: t < 0.8 ? 3 : 1, screen: 0.35 + rack * 0.65, lamps: [{ yaw: 0.05, pitch: 0.165, power: 1 }, { yaw: -0.52, pitch: 0.17, power: 0.7 }] };
};

/** Closer, from the other side: the four goes up and the score follows it. */
export const four: ShotOf = (t) => {
  const push = go(t, 0, 2.9, 0, 1, Easing.out(Easing.quad)), at: P = [-0.47, -0.66, 0];
  return { ...NIGHT, block: 0.3, phone: { at, turn: [-0.03, 0.30 - push * 0.13, 0] }, eye: [-0.02 + push * 0.07, 0.02, 2.62 - push * 0.24], to: [0.02, 0.02, 0], focus: add(at, SCORE), lamps: [{ yaw: -0.005, pitch: 0.15, power: 1 + 0.4 * (1 - go(t, 0, 0.8)) }, { yaw: 0.46, pitch: 0.18, power: 0.7 }], mirror: [[-0.5 + push * 0.16, 0.36], [0.8, 0.4]] };
};

/** Along the glass, then square to it: the only line that matters. */
export const chance: ShotOf = (t) => {
  const u = go(t, 0, 1.45, 0, 1, Easing.bezier(0.45, 0, 0.12, 1)), slow = t * 0.012;
  return { ...NIGHT, phone: { at: [0, 0, 0], turn: [0, 0, 0] }, eye: mix([-0.42, NEED[1] - 0.52, 0.56], [0.09 - slow, NEED[1] + 0.03, 0.80 - slow], u), to: mix([0.06, NEED[1] + 0.05, 0], [0.004, NEED[1] + 0.004, 0], u), roll: 0.10 * (1 - u), focus: NEED, aperture: 0.024 - u * 0.012, slow: 3 - u * 1.8, lamps: [{ yaw: 0.35, pitch: 0.4, power: 1 }, { yaw: -0.5, pitch: 0.3, power: 0.6 }], mirror: [[0.62 - u * 0.1, 0.86 - u * 0.1], [-0.9, 0.5]], crowd: 0.8 };
};

/** In tight on the signal with the ground alight behind; then back and aside to let the figure be said. */
export const six: ShotOf = (t) => {
  const back = go(t, 0.95, 2.15), breath = t * 0.035, lit = 1 - go(t, 0, 1.6, 0, 1, Easing.out(Easing.quad)), at = mix([0, -0.70, 0], [0.57, -0.66, 0], back);
  return { ...NIGHT, block: -0.25, phone: { at, turn: [-0.03, 0.05 - back * 0.26 + t * 0.012, 0] }, eye: [back * 0.04, 0.02, 1.92 - breath * (1 - back) + back * 0.72 - back * breath], to: [back * 0.05, 0.02, 0], focus: add(at, SCORE), crowd: 1 + lit * 0.9, flashes: lit, metal: 1 + lit * 0.7, beams: 1 + lit * 0.5, lamps: [{ yaw: -0.27 + back * 0.33, pitch: 0.155, power: 1.05 + lit * 0.5 }, { yaw: 0.33 + back * 0.25, pitch: 0.175, power: 0.75 + lit * 0.4 }], mirror: [[0.62, 0.42], [-0.6, 0.38]] };
};

/** The ground has gone quiet: one lamp left, and a slow walk in. */
export const wicket: ShotOf = (t) => {
  const push = go(t, 0, 3.2, 0, 1, Easing.linear), back = go(t, 1.25, 2.1), at = mix([0, -0.68, 0], [0.57, -0.66, 0], back);
  return { ...NIGHT, phone: { at, turn: [-0.02, 0.17 - push * 0.05 - back * 0.32, 0] }, eye: [0.05, -0.02, 2.3 - push * 0.2 + back * 0.3], to: [0.02 + back * 0.03, 0.03, 0], focus: add(at, SCORE), crowd: 0.34, metal: 0.5, beams: 0.7, lamps: [{ yaw: -0.225 + back * 0.28, pitch: 0.17, power: 0.42 }], mirror: [[0.9, 0.5], [-0.9, 0.5]], sheen: 0.6 };
};

/** Between the faces, one line of the page at a time, never from the same place twice. `side` is which way the camera leans. */
const macro = (y: number, side: number, near: number): ShotOf => (t) => {
  const line = onPage(540, y), in_ = t * 0.05;
  return { ...NIGHT, phone: { at: [0, 0, 0], turn: [0, 0, 0] }, eye: [line[0] + side * (0.20 - t * 0.05), line[1] - 0.10, near - in_], to: [line[0] + side * 0.01, line[1] + 0.006, 0], roll: side * 0.035, focus: line, aperture: 0.015, slow: 1.4, crowd: 0.4, sheen: 0.6, beams: 0.7, lamps: [{ yaw: 0.35 * side, pitch: 0.4, power: 0.6 }], mirror: [[0.62 * side, 0.8], [-0.9 * side, 0.5]] };
};
export const odds = macro(742, 1, 0.62), need2 = macro(680, -1, 0.74), need1 = macro(680, 1, 0.66);

/** The wide: on the commentary as the line writes itself, then up to what it did to the score. */
export const wide: ShotOf = (t) => {
  const up = go(t, 2.2, 2.95), at: P = [0.345, 0, 0], row = add(at, onPage(540, 1450)), score = add(at, onPage(540, 520)), aim = mix(row, score, up), drift = t * 0.02;
  return { ...NIGHT, block: 0.18, phone: { at, turn: [0, -0.20 + drift, 0] }, eye: [0.03, aim[1] - 0.04, 1.97 - drift * 2], to: [0.05, aim[1], 0], focus: aim, aperture: 0.018, crowd: 0.3, metal: 0.5, beams: 0.6, sheen: 0.6, lamps: [{ yaw: -0.16, pitch: 0.17, power: 0.34 }], mirror: [[0.9, 0.5], [-0.9, 0.5]] };
};

/** From low down, round the phone, in the dark for a moment; then every light in the ground. */
export const won: ShotOf = (t) => {
  const s = t - LIT, on = s < 0 ? 0 : go(s, 0, 0.22, 0, 1, Easing.out(Easing.quad)), fade = go(s, 0.2, 2.6, 0, 1, Easing.out(Easing.quad)), glow = on * (1.7 - fade * 0.65), round = go(t, -0.6, 2.4, 0, 1, Easing.inOut(Easing.sin)), a = -0.30 + round * 0.56, low = -0.52 + round * 0.14, d = 2.42 + go(s, 0, 2.2, 0, 0.32, land), at: P = [-0.34, -0.60, 0], to: P = [0, 0.10, 0];
  return { ...NIGHT, phone: { at, turn: [0, 0, 0] }, eye: [Math.sin(a) * d, 0.10 + low, Math.cos(a) * d * 0.97], to, focus: add(at, SCORE), crowd: 0.30 + glow * 0.95, flashes: on * (1 - fade * 0.7), metal: 0.45 + glow * 0.8, beams: 0.5 + glow * 0.75, sheen: 0.7,
    lamps: [{ yaw: 0.27 - round * 0.52, pitch: 0.395 - round * 0.13, power: 0.12 + glow }, { yaw: 0.72 - round * 0.48, pitch: 0.36 - round * 0.10, power: 0.05 + glow * 0.8 }, { yaw: -0.18 - round * 0.48, pitch: 0.36 - round * 0.10, power: 0.05 + glow * 0.8 }], mirror: [[0.9, 0.5], [-0.9, 0.5]] };
};

/** The tour: one phone, a new place to stand for each thing it shows. */
export const graphs: ShotOf = (t) => {
  const back = go(t, 0.75, 1.75, 0, 1, Easing.bezier(0.5, 0, 0.12, 1)), climb = go(t, 0, 0.95, 0, 1, Easing.bezier(0.5, 0, 0.3, 1)), after = Math.max(0, t - 1.75) * 0.012;
  const at: P = [0.415, 0.16, 0], line = add(at, [onPage(600 + climb * 215, 1)[0], onPage(1, 1560 - climb * 285)[1], 0]), chart = add(at, onPage(540, 1360));
  return { ...NIGHT, block: 0.18, phone: { at, turn: [-0.02, -0.10 - (1 - back) * 0.26, 0.02 * (1 - back)] }, eye: mix([line[0] - 0.24, line[1] - 0.10, 0.74], [0.02, chart[1] - 0.02, 2.26 - after], back), to: mix([line[0] - 0.02, line[1], 0], [0.02, chart[1], 0], back), focus: mix(line, chart, back), aperture: 0.017, slow: 1.4, roll: -0.05 * (1 - back), lamps: [{ yaw: -0.12, pitch: 0.165, power: 0.9 }, { yaw: -0.42, pitch: 0.16, power: 0.6 }], mirror: [[0.9, 0.5], [-0.8, 0.4]] };
};
export const words: ShotOf = (t) => {
  const u = go(t, 0, 2.5, 0, 1, Easing.out(Easing.quad)), at: P = [-0.335, 0.10, 0], line = add(at, onPage(540, 1400));
  return { ...NIGHT, block: -0.4, phone: { at, turn: [0, 0.20 - u * 0.10, 0] }, eye: [0.02, line[1] - 0.01, 2.28 - u * 0.10], to: [0.02, line[1], 0], focus: line, aperture: 0.02, lamps: [{ yaw: 0.20, pitch: 0.17, power: 0.8 }, { yaw: 0.44, pitch: 0.17, power: 0.6 }], mirror: [[-0.9, 0.5], [0.8, 0.5]] };
};
export const teams: ShotOf = (t) => {
  const u = go(t, 0, 2.2, 0, 1, Easing.out(Easing.quad)), at: P = [0.56, -0.50, 0];
  return { ...NIGHT, block: 0.42, phone: { at, turn: [-0.05, -0.36 + u * 0.16, 0] }, eye: [0.02, 0, 2.82 - u * 0.22], to: [0.05, 0.02, 0], focus: add(at, onPage(540, 620)), lamps: [{ yaw: 0.03, pitch: 0.17, power: 1 }, { yaw: -0.48, pitch: 0.17, power: 0.65 }], mirror: [[0.7 - u * 0.2, 0.40], [-0.8, 0.4]] };
};
