import * as THREE from "three";
import { dice, FilmCamera, HAZE, paint, Shot } from "./film";
import { makeBall, studio } from "./props";

/** Lamps on six masts; every light in the bowl comes from these. */
const MASTS = Array.from({ length: 6 }, (_, k) => { const a = (k / 6) * 6.283 + 0.42; return new THREE.Vector3(Math.sin(a) * 124, 66, Math.cos(a) * 124); });
const TAU = Math.PI * 2;

/** The field from above: bands mown both ways, the square worn to straw, the ring, and eleven men with four faint shadows each. */
const field = (): THREE.Group => {
  const g = new THREE.Group(), roll = dice(77), R = 78;
  const turf = paint(4096, 4096, (c, w) => {
    const m = w / 2, u = m / R; c.fillStyle = "#141b0e"; c.fillRect(0, 0, w, w); c.save(); c.beginPath(); c.arc(m, m, 73 * u, 0, 7); c.clip(); c.fillStyle = "#333f29"; c.fillRect(0, 0, w, w);
    for (let i = -12; i < 12; i++) if (i % 2) { c.fillStyle = "rgba(118,142,78,.30)"; c.fillRect(m + i * 6.2 * u, 0, 6.2 * u, w); }
    c.save(); c.translate(m, m); c.rotate(Math.PI / 2 + 0.02); for (let i = -12; i < 12; i++) if (i % 2) { c.fillStyle = "rgba(20,30,12,.16)"; c.fillRect(i * 6.2 * u, -m, 6.2 * u, w); } c.restore();
    // Turf is never one green: dry patches, wheel marks, bowlers' runs worn pale.
    for (let i = 0; i < 1500; i++) { const x = roll() * w, y = roll() * w, q = 12 + roll() ** 2 * 190, d = c.createRadialGradient(x, y, 0, x, y, q); d.addColorStop(0, roll() > 0.5 ? `rgba(142,130,76,${roll() * 0.12})` : `rgba(12,22,8,${roll() * 0.16})`); d.addColorStop(1, "rgba(0,0,0,0)"); c.fillStyle = d; c.fillRect(x - q, y - q, q * 2, q * 2); }
    for (let i = 0; i < 190000; i++) { c.fillStyle = `rgba(${roll() > 0.5 ? "160,170,104" : "8,16,4"},${roll() * 0.17})`; c.fillRect(roll() * w, roll() * w, 1 + roll() * 2, 2 + roll() * 5); }
    for (const e of [-1, 1]) for (let i = 0; i < 1600; i++) { const q = roll(), y = 11 + q * 17; c.fillStyle = `rgba(150,134,88,${roll() * 0.13 * (1 - q)})`; c.beginPath(); c.ellipse(m + (e * 1.2 + (roll() + roll() + roll() - 1.5) * 1.1) * u, m + e * y * u, 1 + roll() * 5, 2 + roll() * 8, 0, 0, 7); c.fill(); }
    // The square: strips at every stage of growing back, today's in the middle.
    const soft = (x: number, y: number, ww: number, hh: number, col: string) => { for (let k = 0; k < 7; k++) { c.fillStyle = col; const e = k * 0.09 * u; c.fillRect(x * u + m - e, y * u + m - e, ww * u + e * 2, hh * u + e * 2); } };
    soft(-13.5, -12.5, 27, 25, "rgba(92,98,56,.11)"); [-10.8, -7.7, -4.6, 1.55, 4.65, 7.75].forEach((x, i) => soft(x, -11.2, 2.9, 22.4, `rgba(${[104, 128, 150, 142, 118, 100][i]},${[104, 116, 126, 122, 112, 102][i]},${[60, 70, 82, 78, 66, 58][i]},.11)`)); soft(-1.52, -11.4, 3.05, 22.8, "rgba(186,160,114,.26)");
    for (let i = 0; i < 5200; i++) { c.fillStyle = `rgba(${roll() > 0.45 ? "212,190,146" : "78,60,36"},${roll() * 0.3})`; c.fillRect(m + (roll() - 0.5) * 3.05 * u, m + (roll() - 0.5) * 22.8 * u, 1 + roll() * 3, 1 + roll() * 9); }
    c.fillStyle = "rgba(240,236,224,.88)"; for (const e of [-1, 1]) { c.fillRect(m - 1.32 * u, m + e * 10.06 * u, 2.64 * u, 3); c.fillRect(m - 1.83 * u, m + e * 8.84 * u, 3.66 * u, 3); for (const x of [-1.32, 1.32]) c.fillRect(m + x * u - 1, m + Math.min(e * 8.84, e * 11.3) * u, 2.5, 2.46 * u); }
    c.fillStyle = "rgba(236,232,220,.8)"; for (let k = 0; k < 64; k++) { const a = (k / 64) * TAU, x = Math.cos(a) * 27.4, y = Math.sin(a) * 27.4 + Math.sign(Math.sin(a)) * 8; c.beginPath(); c.arc(m + x * u, m + y * u, 3.6, 0, 7); c.fill(); }
    // Six pools of light, overlapping, a little warmer under each mast.
    MASTS.forEach((p) => { const x = m + p.x * 0.4 * u, y = m + p.z * 0.4 * u, d = c.createRadialGradient(x, y, 0, x, y, 46 * u); d.addColorStop(0, "rgba(255,236,196,.09)"); d.addColorStop(1, "rgba(255,236,196,0)"); c.fillStyle = d; c.fillRect(0, 0, w, w); });
    const edge = c.createRadialGradient(m, m, 34 * u, m, m, 74 * u); edge.addColorStop(0, "rgba(0,0,0,0)"); edge.addColorStop(1, "rgba(0,0,0,.42)"); c.fillStyle = edge; c.fillRect(0, 0, w, w); c.restore();
  });
  turf.anisotropy = 16;
  const lawn = new THREE.Mesh(new THREE.CircleGeometry(R, 128), new THREE.MeshBasicMaterial({ map: turf, color: new THREE.Color(0.6, 0.6, 0.6) })); lawn.rotation.x = -Math.PI / 2; g.add(lawn);
  // Fielders, batters, umpires.
  const men: [number, number, string][] = [[-3, -21, "#1d6b3f"], [9, -31, "#1d6b3f"], [-31, -8, "#1d6b3f"], [30, 6, "#1d6b3f"], [-24, 21, "#1d6b3f"], [24, -24, "#1d6b3f"], [7, 34, "#1d6b3f"], [-52, 34, "#1d6b3f"], [58, 24, "#1d6b3f"], [-14, 62, "#1d6b3f"], [35, 55, "#1d6b3f"], [0.7, -9, "#2459b8"], [-1.4, 9, "#2459b8"], [2.4, 12.5, "#1a1a1c"], [-19, -9, "#1a1a1c"]];
  const cloth = new THREE.InstancedMesh(new THREE.CapsuleGeometry(0.25, 1.05, 3, 8), new THREE.MeshBasicMaterial(), men.length), heads = new THREE.InstancedMesh(new THREE.SphereGeometry(0.16, 8, 6), new THREE.MeshBasicMaterial({ color: "#5d4030" }), men.length);
  const fade = paint(16, 64, (c, w, h) => { const d = c.createLinearGradient(0, h, 0, 0); d.addColorStop(0, "#000"); d.addColorStop(1, "#fff"); c.fillStyle = d; c.fillRect(0, 0, w, h); }, false);
  const shade = new THREE.InstancedMesh(new THREE.PlaneGeometry(0.5, 3.6), new THREE.MeshBasicMaterial({ color: "#050703", alphaMap: fade, transparent: true, depthWrite: false, opacity: 0.13 }), men.length * 6), o = new THREE.Object3D(), c = new THREE.Color();
  men.forEach(([x, z, k], i) => { cloth.setMatrixAt(i, new THREE.Matrix4().setPosition(x, 0.8, z)); cloth.setColorAt(i, c.set(k).lerp(new THREE.Color("#8a8272"), 0.42).multiplyScalar(0.6)); heads.setMatrixAt(i, new THREE.Matrix4().setPosition(x, 1.68, z));
    MASTS.forEach((p, j) => { const a = Math.atan2(x - p.x, z - p.z); o.position.set(x + Math.sin(a) * 1.8, 0.03 + j * 0.004, z + Math.cos(a) * 1.8); o.rotation.set(-Math.PI / 2, 0, a, "YXZ"); o.rotation.y = a; o.rotation.z = 0; o.updateMatrix(); shade.setMatrixAt(i * 6 + j, o.matrix); }); });
  [cloth, heads, shade].forEach((m) => { m.frustumCulled = false; g.add(m); });
  return g;
};

/** The bowl: three tiers of people in blocks under a ribbed roof, lit from the masts and falling away into the dark at the back. */
const bowl = (): THREE.Group => {
  const g = new THREE.Group(), roll = dice(78), o = new THREE.Object3D(), FAR = -34, up = new THREE.Vector3(0, 1, 0);
  // What reaches a point: from each mast across the ground, so a stand is lit by the towers facing it.
  const lit = (p: THREE.Vector3, back: number) => { let k = 0; for (const m of MASTS) { const d = m.clone().sub(p), l = d.length(); const facing = -(d.x * p.x + d.z * p.z) / (l * Math.hypot(p.x, p.z)); k += Math.max(0, facing * 0.8 + 0.12) * (15000 / (l * l + 9000)); } return k * (1 - back * 0.62); };
  const shell = (profile: [number, number, number][], tint: string, vary?: (a: number) => number) => {
    const n = 240, pos: number[] = [], col: number[] = [], idx: number[] = [], c = new THREE.Color(), k = profile.length;
    for (let i = 0; i <= n; i++) { const a = (i / n) * TAU, v = vary ? vary(a) : 1; for (const [r, y, l] of profile) { pos.push(Math.sin(a) * r, y, Math.cos(a) * r); c.set(tint).multiplyScalar(l * v); col.push(c.r, c.g, c.b); } }
    for (let i = 0; i < n; i++) for (let j = 0; j < k - 1; j++) { const a = i * k + j, b = a + k; idx.push(a, b, a + 1, b, b + 1, a + 1); }
    const geo = new THREE.BufferGeometry(); geo.setAttribute("position", new THREE.Float32BufferAttribute(pos, 3)); geo.setAttribute("color", new THREE.Float32BufferAttribute(col, 3)); geo.setIndex(idx); const m = new THREE.Mesh(geo, new THREE.MeshBasicMaterial({ vertexColors: true, side: THREE.DoubleSide })); g.add(m); return m;
  };
  const TIERS = [{ r: 81, y: 2, rows: 19, rise: 0.48, run: 0.86 }, { r: 98.5, y: 13.4, rows: 17, rise: 0.66, run: 0.82 }, { r: 112.5, y: 27, rows: 16, rise: 0.82, run: 0.78 }];
  TIERS.forEach((t) => { const r1 = t.r + t.rows * t.run, y1 = t.y + t.rows * t.rise; shell([[t.r - 0.7, t.y - 0.9, 0.5], [r1, y1 - 0.9, 0.16]], "#3a3530"); shell([[r1, y1 - 0.9, 0.12], [r1, y1 + 2.6, 0.03]], "#6b4a26", (a) => (Math.sin(a * 90) > 0.2 ? 1.6 : 0.5)); shell([[t.r - 0.8, t.y - 2.1, 0.32], [t.r - 0.8, t.y - 0.1, 0.62]], "#57534d"); });
  shell([[74.5, 0, 0.3], [79.5, 0.02, 0.16]], "#4c4b46");
  // Two rings of advertising screens: the name in gold on black, among panels that are only a colour.
  const ads = (r: number, y: number, h: number, count: number, bright: number) => {
    const map = paint(4096, 64, (c, w, hh) => { c.fillStyle = "#050505"; c.fillRect(0, 0, w, hh); const d = dice(12 + count); for (let i = 0; i < 16; i++) { const x = (i * w) / 16, k = i % 4; if (k === 0) { c.fillStyle = "#e9a42c"; c.font = "800 46px Nunito"; c.textAlign = "center"; c.textBaseline = "middle"; c.fillText("Bouncer", x + w / 32, hh / 2 + 2); } else { c.fillStyle = ["#2a1c08", "#3a2509", "#141416"][k - 1]; c.fillRect(x, 0, w / 16, hh); c.fillStyle = "rgba(233,164,44,.5)"; for (let j = 0; j < 5; j++) c.fillRect(x + 20 + d() * 190, hh * 0.38, 8 + d() * 26, hh * 0.24); } } });
    map.repeat.set(count, 1); const m = new THREE.Mesh(new THREE.CylinderGeometry(r, r, h, 240, 1, true), new THREE.MeshBasicMaterial({ map, color: new THREE.Color(bright, bright, bright), side: THREE.BackSide })); map.repeat.x = -count; m.position.y = y; g.add(m); };
  ads(76.4, 0.62, 1.0, 5, 1.5); ads(97.6, 12.1, 1.15, 6, 1.0);
  // The rope: foam wedges in pairs of black and gold.
  const rope = new THREE.Mesh(new THREE.TorusGeometry(70, 0.24, 5, 300), new THREE.MeshBasicMaterial({ map: paint(1024, 4, (c, w, h) => { for (let i = 0; i < 8; i++) { c.fillStyle = i % 4 === 3 ? "#c98a24" : "#d8d3c6"; c.fillRect((i * w) / 8, 0, w / 8 - 4, h); } }), color: new THREE.Color(0.62, 0.62, 0.62) })); (rope.material as THREE.MeshBasicMaterial).map!.repeat.set(22, 1); rope.rotation.x = Math.PI / 2; rope.position.y = 0.18; g.add(rope);

  type One = { p: THREE.Vector3; a: number; c: THREE.Color; h: THREE.Color; s: number }; const crowd: One[] = [], glow: { p: THREE.Vector3; c: THREE.Color; s: number }[] = [];
  const shirts = ["#2d5fae", "#2d5fae", "#264f96", "#3f74c4", "#cfcac0", "#8e8a84", "#2a2a2e", "#1f6b43", "#26784c", "#b9702c", "#5a4636"].map((h) => { const c = new THREE.Color(h), v = c.r * 0.3 + c.g * 0.5 + c.b * 0.2; return c.lerp(new THREE.Color(v * 1.12, v, v * 0.86), 0.62); }), skins = ["#5a3b28", "#6d4a33", "#40291c"].map((h) => new THREE.Color(h));
  TIERS.forEach((t, ti) => { for (let row = 0; row < t.rows; row++) { const r = t.r + row * t.run, y = t.y + row * t.rise, n = Math.floor((r * TAU) / 0.62);
    for (let i = 0; i < n; i++) { const a = (i / n) * TAU, z = Math.cos(a) * r; if (z < FAR) continue; const block = (a / TAU) * 32, in_ = block - Math.floor(block); if (in_ < 0.035) continue;
      // Ways out through the middle of each block, empty seats gathering near the back.
      if (Math.abs(in_ - 0.52) < 0.05 && row > 5 && row < 10) continue; if (roll() < 0.05 + (row / t.rows) ** 3 * 0.22) continue;
      const p = new THREE.Vector3(Math.sin(a) * r, y + (roll() - 0.5) * 0.12, z), l = lit(p, row / t.rows) * (0.15 + roll() * 0.13) * (ti === 2 ? 0.8 : 1); const c = shirts[Math.floor(roll() * shirts.length)].clone().multiplyScalar(l), h = skins[Math.floor(roll() * 3)].clone().multiplyScalar(l * 1.3); crowd.push({ p, a, c, h, s: 0.92 + roll() * 0.24 + (roll() > 0.9 ? 0.3 : 0) });
      if (roll() > 0.9945) { const b = 0.7 + roll() ** 3 * 4; glow.push({ p: p.clone().add(new THREE.Vector3(0, 0.7, 0)), s: 0.16 + roll() * 0.12, c: roll() > 0.25 ? new THREE.Color(b * 0.85, b * 0.93, b) : new THREE.Color(b, b * 0.76, b * 0.46) }); } } } });
  const bodies = new THREE.InstancedMesh(new THREE.BoxGeometry(0.44, 0.62, 0.28), new THREE.MeshBasicMaterial(), crowd.length), heads = new THREE.InstancedMesh(new THREE.OctahedronGeometry(0.145, 0), new THREE.MeshBasicMaterial(), crowd.length);
  crowd.forEach((w, i) => { o.position.copy(w.p); o.position.y += 0.05; o.quaternion.setFromAxisAngle(up, w.a + Math.PI); o.scale.set(1, w.s, 1); o.updateMatrix(); bodies.setMatrixAt(i, o.matrix); bodies.setColorAt(i, w.c); o.position.y += 0.31 * w.s + 0.14; o.scale.setScalar(1); o.updateMatrix(); heads.setMatrixAt(i, o.matrix); heads.setColorAt(i, w.h); }); bodies.frustumCulled = heads.frustumCulled = false; g.add(bodies, heads);

  // The roof: pale membrane between steel ribs, catching a little from above, with a rail of small lamps under its edge.
  shell([[113, 41.5, 0.34], [120, 43.4, 0.24], [130, 43, 0.1], [131, 38, 0.03]], "#5b554c", (a) => 0.72 + 0.28 * Math.cos(a * 64)); 
  const rib = new THREE.InstancedMesh(new THREE.BoxGeometry(0.34, 0.5, 18), new THREE.MeshBasicMaterial({ color: "#1b1917" }), 64); for (let i = 0; i < 64; i++) { const a = (i / 64) * TAU; o.position.set(Math.sin(a) * 121.5, 43.6, Math.cos(a) * 121.5); o.rotation.set(0, a, 0); o.scale.setScalar(1); o.updateMatrix(); rib.setMatrixAt(i, o.matrix); } rib.frustumCulled = false; g.add(rib);
  for (let i = 0; i < 190; i++) { const a = (i / 190) * TAU; if (i % 6 === 5) continue; const b = 0.9 + roll() * 0.8; glow.push({ p: new THREE.Vector3(Math.sin(a) * 113, 41, Math.cos(a) * 113), s: 0.3, c: new THREE.Color(b, b * 0.76, b * 0.46) }); }

  // Masts in lattice, and heads of separate lamps in a dark frame.
  const steel = new THREE.MeshBasicMaterial({ color: "#121110" }), pipe = (a: THREE.Vector3, b: THREE.Vector3, r: number) => { const m = new THREE.Mesh(new THREE.CylinderGeometry(r, r, a.distanceTo(b), 6), steel); m.position.copy(a).lerp(b, 0.5); m.quaternion.setFromUnitVectors(up, b.clone().sub(a).normalize()); g.add(m); };
  const bulbs: THREE.Matrix4[] = [];
  MASTS.forEach((m) => { if (m.z < -60) return; o.position.copy(m); o.scale.setScalar(1); o.lookAt(0, 0, 0); o.updateMatrixWorld(); const f = o.matrixWorld.clone(), at = (x: number, y: number, z: number) => new THREE.Vector3(x, y, z).applyMatrix4(f);
    const plate = new THREE.Mesh(new THREE.PlaneGeometry(15.6, 10.6), steel); plate.position.copy(at(0, 0, -0.5)); plate.quaternion.copy(o.quaternion); plate.material.side = THREE.DoubleSide; g.add(plate);
    for (let i = 0; i < 9; i++) for (let j = 0; j < 6; j++) bulbs.push(f.clone().setPosition(at((i - 4) * 1.62, (j - 2.5) * 1.62, 0.1)));
    const out = new THREE.Vector3(m.x, 0, m.z).normalize(), side = new THREE.Vector3().crossVectors(up, out), leg = (h: number, sx: number, sz: number) => { const w = 2.6 - h * 0.022; return out.clone().multiplyScalar(125.4 + sz * w).addScaledVector(side, sx * w).setY(h); };
    for (const [x, z] of [[-1, -1], [1, -1], [1, 1], [-1, 1]]) pipe(leg(30, x, z), leg(64, x, z), 0.17); for (let h = 30; h < 62; h += 5.6) { pipe(leg(h, -1, -1), leg(h + 5.6, 1, -1), 0.09); pipe(leg(h, 1, -1), leg(h + 5.6, -1, -1), 0.09); pipe(leg(h, -1, -1), leg(h, 1, -1), 0.09); } });
  const disc = paint(64, 64, (c) => { const d = c.createRadialGradient(32, 32, 0, 32, 32, 32); d.addColorStop(0, "#fff"); d.addColorStop(0.5, "rgba(255,255,255,.75)"); d.addColorStop(1, "rgba(255,255,255,0)"); c.fillStyle = "#000"; c.fillRect(0, 0, 64, 64); c.fillStyle = d; c.fillRect(0, 0, 64, 64); }, false);
  const light = (size: number, n: number) => { const m = new THREE.InstancedMesh(new THREE.PlaneGeometry(size, size), new THREE.MeshBasicMaterial({ map: disc, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, side: THREE.DoubleSide }), n); m.frustumCulled = false; m.renderOrder = 3; g.add(m); return m; };
  const lamps = light(1.5, bulbs.length), white = new THREE.Color(1, 0.94, 0.84).multiplyScalar(17); bulbs.forEach((b, i) => { lamps.setMatrixAt(i, b); lamps.setColorAt(i, white); });
  const eye = new THREE.Vector3(2, 90, -130);
  // The town goes on beyond it, street by street, into the haze.
  for (let s = 0; s < 150; s++) { const a = (roll() - 0.5) * 2.5, r = 230 + roll() ** 1.4 * 2100, way = roll() > 0.5 ? 0.35 : 0.35 + Math.PI / 2, len = 80 + roll() * 420, n = Math.floor(len / 26), warm = roll() > 0.22, x0 = Math.sin(a) * r, z0 = Math.cos(a) * r; for (let i = 0; i < n; i++) { const x = x0 + Math.sin(way) * i * 26, z = z0 + Math.cos(way) * i * 26, d = Math.hypot(x, z); if (d < 175 || z < 0) continue; const b = (0.18 + roll() ** 3 * 1.0) * Math.exp(-d / 1100); glow.push({ p: new THREE.Vector3(x, 5 + roll() * 3, z), s: 0.7 + d / 900, c: warm ? new THREE.Color(b, b * 0.6, b * 0.26) : new THREE.Color(b * 0.72, b * 0.84, b) }); } }
  for (let i = 0; i < 520; i++) { const a = (roll() - 0.5) * 2.4, d = 180 + roll() ** 1.6 * 1900, b = (0.1 + roll() ** 6 * 1.3) * Math.exp(-d / 1100); glow.push({ p: new THREE.Vector3(Math.sin(a) * d, 3 + roll() ** 3 * 34, Math.cos(a) * d), s: 0.6 + d / 1100, c: new THREE.Color(b, b * 0.72, b * 0.42) }); }
  const dots = light(2, glow.length); glow.forEach((d, i) => { o.position.copy(d.p); o.lookAt(eye); o.scale.setScalar(d.s); o.updateMatrix(); dots.setMatrixAt(i, o.matrix); dots.setColorAt(i, d.c); }); o.scale.setScalar(1);
  // The sky over a lit city is not black at the horizon.
  const sky = new THREE.Mesh(new THREE.SphereGeometry(2500, 32, 32), new THREE.ShaderMaterial({ side: THREE.BackSide, depthWrite: false, vertexShader: "varying float h; void main(){ h = normalize(position).y; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }", fragmentShader: "varying float h; void main(){ float k = exp(-abs(h + .03) * 13.); gl_FragColor = vec4(vec3(.0030, .0032, .0042) + vec3(.034, .021, .010) * k, 1.); }" })); sky.renderOrder = -1; g.add(sky);
  const land = new THREE.Mesh(new THREE.RingGeometry(130, 2400, 64), new THREE.MeshBasicMaterial({ color: "#040404" })); land.rotation.x = -Math.PI / 2; land.position.y = -0.5; g.add(land);
  return g;
};

/** A cricket ground at night from above. */
const ground = (): THREE.Group => new THREE.Group().add(field(), bowl());

const ease = (x: number) => 1 - (1 - Math.min(Math.max(x, 0), 1)) ** 3;
const smooth = (x: number) => { x = Math.min(Math.max(x, 0), 1); return x * x * (3 - 2 * x); };

export type SixFraming = { x: number; y: number; near: number; fov: number; leave: number };

/** The camera climbs out of the ground with the ball, and the ball goes on without it. Time is seconds from the hit. */
export const sixShot = (film: FilmCamera, aspect: number, f: SixFraming): Shot => {
  const scene = new THREE.Scene(); scene.environment = studio(film.renderer); scene.environmentIntensity = 0.3; scene.background = new THREE.Color("#04050a");
  scene.add(ground());
  // The lit field throws light back up at whatever is over it.
  scene.add(new THREE.HemisphereLight("#2a2c33", "#8d9270", 0.75));
  const camera = new THREE.PerspectiveCamera(f.fov, aspect, 0.03, 2600); scene.add(camera);
  const ball = makeBall(); camera.add(ball);
  const lamp = (x: number, y: number, z: number, c: string, k: number) => { const l = new THREE.SpotLight(c, k, 0, 0.5, 0.6, 2); l.position.set(x, y, z); l.castShadow = true; l.shadow.mapSize.set(1024, 1024); l.shadow.camera.near = 0.2; l.shadow.camera.far = 5; l.shadow.bias = -0.0002; l.shadow.normalBias = 0.0008; camera.add(l, l.target); return { l, home: l.position.clone() }; };
  const lamps = [lamp(-1.5, 0.75, -1.35, "#ffe2b4", 24), lamp(1.5, 0.5, -1.7, "#cfe0ff", 15), lamp(0.1, 0.9, 0.5, "#fff4e4", 2.6)];
  let focus = f.near;
  return {
    scene, camera,
    pose: (t, [a, b]) => {
      // Straight up from the square at first, then slower, as anything thrown does.
      const rise = ease((t + 0.42) / 2.7);
      camera.position.set(-6 + rise * 10, 9 + rise * 98, -58 - rise * 74);
      camera.lookAt(-14 + rise * 2, 24 + rise * 8, 30); camera.rotateZ(-0.07 + rise * 0.09);
      // In from below at full pace; held beside the lens; away over the top.
      const come = 1 - ease((t + 0.36) / 0.4), go = Math.max(0, t - f.leave);
      const z = -f.near - come * 5.5 - go * go * 9, halfH = Math.tan((f.fov * Math.PI) / 360) * f.near;
      ball.position.set(f.x * halfH * aspect + come * -0.75 + go * go * 0.9, f.y * halfH - come * 2.6 + smooth(t / 1.6) * 0.006 + go * go * 4.2, z);
      ball.rotation.set(0.3 + t * 0.42, -0.02 + t * 0.2, 0.42 + t * 0.16);
      focus = Math.min(-z, 6);
      lamps.forEach(({ l, home }) => { l.position.set(home.x + a * 0.07, home.y + b * 0.07, home.z); l.target.position.copy(ball.position); });
      camera.updateMatrixWorld();
    },
    look: { focus: () => focus, aperture: 0.00085, exposure: () => 1.05, bloom: 0.08, shutter: 0.36, beams: { from: [0, 5].map((k) => MASTS[k]), strength: 0.05, tint: HAZE } },
  };
};
