import * as THREE from "three";
import { staticFile } from "remotion";

/**
 * The batter: a real figure in simulated cloth, made by scripts/batter and read from public/film/batter.*.
 * Clothes and skin carry their own movement, point by point; helmet, gloves and pads ride on his bones.
 */
type Slice = [number, number];
type Piece = { name: string; finish: string; points: number; index: Slice; rest: Slice; colour: Slice; move?: Slice; lo?: number; hi?: number; bone?: string };
type Sheet = { rate: number; start: number; frames: number; used: string[]; bones: Slice; pieces: Piece[] };

let sheet: Sheet, data: ArrayBuffer;
let coming: Promise<void> | undefined;
/** Await this before the first pose. */
export const manReady = (): Promise<void> => (coming ??= Promise.all([
  fetch(staticFile("film/batter.json")).then((r) => r.json()).then((j) => { sheet = j; }), fetch(staticFile("film/batter.bin")).then((r) => r.arrayBuffer()).then((b) => { data = b; }),
]).then(() => undefined));

/** Grain for a surface, fixed to the figure rather than the screen: pores, leather or weave. */
const grained = (m: THREE.MeshPhysicalMaterial, scale: number, depth: number, weave = false) => {
  m.vertexColors = true;
  m.onBeforeCompile = (s) => {
    s.vertexShader = s.vertexShader.replace("#include <common>", "#include <common>\nattribute vec3 rest; varying vec3 vRest;").replace("#include <begin_vertex>", "#include <begin_vertex>\nvRest = rest;");
    s.fragmentShader = s.fragmentShader.replace("#include <common>", `#include <common>
varying vec3 vRest;
float h3(vec3 p){ p = fract(p * .3183099 + .1); p *= 17.; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
float n3(vec3 x){ vec3 i = floor(x), f = fract(x); f = f * f * (3. - 2. * f); return mix(mix(mix(h3(i), h3(i + vec3(1,0,0)), f.x), mix(h3(i + vec3(0,1,0)), h3(i + vec3(1,1,0)), f.x), f.y), mix(mix(h3(i + vec3(0,0,1)), h3(i + vec3(1,0,1)), f.x), mix(h3(i + vec3(0,1,1)), h3(i + vec3(1,1,1)), f.x), f.y), f.z); }
float grain(vec3 p){ return ${weave ? "n3(p * 1.) * .6 + n3(p * .12) * .4" : "n3(p) * .55 + n3(p * 2.7) * .3 + n3(p * .22) * .6"}; }`)
      .replace("#include <normal_fragment_maps>", `#include <normal_fragment_maps>
{ vec3 q = vRest * ${scale.toFixed(1)}; float fade = 1. - smoothstep(.35, 1.4, length(fwidth(q)));
  vec3 g = vec3(grain(q + vec3(.4,0,0)) - grain(q - vec3(.4,0,0)), grain(q + vec3(0,.4,0)) - grain(q - vec3(0,.4,0)), grain(q + vec3(0,0,.4)) - grain(q - vec3(0,0,.4)));
  normal = normalize(normal - g * ${depth.toFixed(3)} * fade); }`)
      .replace("#include <roughnessmap_fragment>", `#include <roughnessmap_fragment>\nroughnessFactor *= .82 + .36 * n3(vRest * 60.);`);
  };
  m.customProgramCacheKey = () => `${scale}/${depth}/${weave}`;
  return m;
};

const finishes = (): Record<string, THREE.Material> => ({
  skin: grained(new THREE.MeshPhysicalMaterial({ roughness: 0.58, sheen: 0.18, sheenRoughness: 0.5, sheenColor: new THREE.Color("#a8674a"), specularIntensity: 0.6, clearcoat: 0.08, clearcoatRoughness: 0.35 }), 900, 0.3),
  cloth: grained(new THREE.MeshPhysicalMaterial({ roughness: 0.78, sheen: 0.7, sheenRoughness: 0.45, sheenColor: new THREE.Color("#4d566e"), side: THREE.DoubleSide }), 1400, 0.22, true),
  band: grained(new THREE.MeshPhysicalMaterial({ roughness: 0.85, sheen: 0.3, side: THREE.DoubleSide }), 1200, 0.25, true),
  leather: grained(new THREE.MeshPhysicalMaterial({ roughness: 0.56, specularIntensity: 0.6, side: THREE.DoubleSide }), 520, 0.2),
  shell: grained(new THREE.MeshPhysicalMaterial({ roughness: 0.34, clearcoat: 0.55, clearcoatRoughness: 0.22 }), 260, 0.03),
  steel: grained(new THREE.MeshPhysicalMaterial({ roughness: 0.3, metalness: 1 }), 400, 0.04),
  eye: new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.08, clearcoat: 1 }),
});

export type Man = { root: THREE.Group; pose: (t: number) => { bat: THREE.Vector3; top: THREE.Vector3; face: THREE.Vector3 } };

export const makeMan = (): Man => {
  const root = new THREE.Group(), look = finishes(), F = sheet.frames, B = sheet.used.length + 1;
  const bones = new Float32Array(data, sheet.bones[0], sheet.bones[1]), rides: { m: THREE.Mesh; at: number }[] = [], moves: { g: THREE.BufferGeometry; out: Float32Array; src: Uint16Array; n: number; lo: number; k: number }[] = [];
  for (const p of sheet.pieces) {
    const g = new THREE.BufferGeometry(), rest = new Float32Array(data, p.rest[0], p.rest[1]);
    g.setIndex(new THREE.BufferAttribute(new Uint32Array(data, p.index[0], p.index[1]), 1)); g.setAttribute("rest", new THREE.BufferAttribute(rest, 3)); g.setAttribute("position", new THREE.BufferAttribute(rest.slice(), 3));
    // Colours are kept as the root of the light they give back, so the dark cloth has steps to spare.
    g.setAttribute("color", new THREE.BufferAttribute(Float32Array.from(new Uint8Array(data, p.colour[0], p.colour[1]), (c) => (c / 255) ** 2), 3)); g.computeVertexNormals();
    const m = new THREE.Mesh(g, look[p.finish]); m.castShadow = m.receiveShadow = true; m.frustumCulled = false; root.add(m);
    if (p.move) moves.push({ g, out: g.attributes.position.array as Float32Array, src: new Uint16Array(data, p.move[0], p.move[1]), n: p.points * 3, lo: p.lo!, k: (p.hi! - p.lo!) / 65535 });
    else { m.matrixAutoUpdate = false; rides.push({ m, at: sheet.used.indexOf(p.bone!) }); }
  }
  let last = NaN;
  const x = new THREE.Vector3(), y = new THREE.Vector3(), z = new THREE.Vector3(), o = new THREE.Vector3(), bat = new THREE.Vector3(), top = new THREE.Vector3(), face = new THREE.Vector3();
  const pose = (t: number) => {
    if (t === last) return { bat, top, face }; last = t;
    // A smooth curve through the four frames round this instant.
    const q = Math.min(Math.max((t - sheet.start) * sheet.rate, 0), F - 1.001), i = Math.floor(q), u = q - i, u2 = u * u, u3 = u2 * u;
    const w = [(-u3 + 2 * u2 - u) / 2, (3 * u3 - 5 * u2 + 2) / 2, (-3 * u3 + 4 * u2 + u) / 2, (u3 - u2) / 2], f = [Math.max(i - 1, 0), i, Math.min(i + 1, F - 1), Math.min(i + 2, F - 1)];
    for (const { g, out, src, n, lo, k } of moves) {
      const [a, b, c, d] = f.map((e) => e * n), [wa, wb, wc, wd] = w.map((e) => e * k);
      for (let j = 0; j < n; j++) out[j] = lo + src[a + j] * wa + src[b + j] * wb + src[c + j] * wc + src[d + j] * wd;
      g.attributes.position.needsUpdate = true; g.computeVertexNormals();
    }
    const at = (j: number, e: number) => f.reduce((s, r, h) => s + bones[(r * B + j) * 12 + e] * w[h], 0);
    for (const { m, at: j } of rides) {
      x.set(at(j, 0), at(j, 1), at(j, 2)).normalize(); y.set(at(j, 3), at(j, 4), at(j, 5)); y.addScaledVector(x, -x.dot(y)).normalize(); z.crossVectors(x, y); o.set(at(j, 9), at(j, 10), at(j, 11)); m.matrix.makeBasis(x, y, z).setPosition(o); m.matrixWorldNeedsUpdate = true;
    }
    bat.set(at(B - 1, 0), at(B - 1, 1), at(B - 1, 2)).normalize(); top.set(at(B - 1, 3), at(B - 1, 4), at(B - 1, 5)); face.set(at(B - 1, 6), at(B - 1, 7), at(B - 1, 8));
    return { bat, top, face };
  };
  return { root, pose };
};
