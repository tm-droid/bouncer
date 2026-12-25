import * as THREE from "three";
import { dice, paint } from "./film";

const V = (pts: [number, number][]) => pts.map(([x, y]) => new THREE.Vector2(x, y));

/** Ash, sealed but not shiny: long grain in bands of early and late wood, pale rays across it, handling marks, the maker's name small. */
const wood = (seed: number, name: boolean) => {
  const roll = dice(seed);
  const map = paint(1024, 2048, (g, w, h) => {
    g.fillStyle = "#b98a56"; g.fillRect(0, 0, w, h);
    // Growth rings, seen edge on: wide and pale, then a thin dark line, never evenly spaced.
    for (let x = 0; x < w; ) { const step = 14 + roll() * 46, lean = (roll() - 0.5) * 26, dark = 0.16 + roll() * 0.34; for (let k = 0; k < 9; k++) { g.strokeStyle = `rgba(92,54,22,${(dark * (k + 1)) / 24})`; g.lineWidth = 1.6; g.beginPath(); const x0 = x + step - k * 1.5; g.moveTo(x0, 0); g.bezierCurveTo(x0 + lean, h * 0.3, x0 - lean, h * 0.7, x0 + lean * 0.4, h); g.stroke(); } x += step; }
    for (let i = 0; i < 5200; i++) { const x = roll() * w, y = roll() * h, len = 20 + roll() ** 2 * 260; g.strokeStyle = roll() > 0.4 ? `rgba(74,42,16,${0.05 + roll() * 0.2})` : `rgba(255,222,168,${0.04 + roll() * 0.12})`; g.lineWidth = 0.5 + roll() * 1.3; g.beginPath(); g.moveTo(x, y); g.lineTo(x + (roll() - 0.5) * 5, y + len); g.stroke(); }
    // Ball marks and dirt, more of it near the ground.
    for (let i = 0; i < 260; i++) { const y = h * (1 - roll() ** 2.2); g.fillStyle = `rgba(62,44,26,${roll() * 0.2})`; g.beginPath(); g.ellipse(roll() * w, y, 3 + roll() * 26, 2 + roll() * 9, roll() * 3, 0, 7); g.fill(); }
    const damp = g.createLinearGradient(0, h, 0, h * 0.7); damp.addColorStop(0, "rgba(58,40,22,.72)"); damp.addColorStop(0.45, "rgba(70,48,26,.36)"); damp.addColorStop(1, "rgba(0,0,0,0)"); g.fillStyle = damp; g.fillRect(0, h * 0.7, w, h * 0.3);
    if (name) {
      g.save(); g.translate(w * 0.5, h * 0.36); g.rotate(-Math.PI / 2); g.scale(1, 1.62);
      g.font = "800 104px Nunito"; g.textAlign = "center"; g.textBaseline = "middle"; g.fillStyle = "rgba(20,15,10,.9)"; g.fillText("Bouncer", 0, 0); g.restore();
    }
  });
  const bump = paint(512, 1024, (g, w, h) => { g.fillStyle = "#808080"; g.fillRect(0, 0, w, h); for (let i = 0; i < 2600; i++) { const v = 60 + roll() * 110; g.strokeStyle = `rgba(${v},${v},${v},.4)`; g.lineWidth = 0.4 + roll() * 1.2; const x = roll() * w, y = roll() * h; g.beginPath(); g.moveTo(x, y); g.lineTo(x + (roll() - 0.5) * 3, y + 20 + roll() * 180); g.stroke(); } }, false);
  return new THREE.MeshPhysicalMaterial({ map, bumpMap: bump, bumpScale: 0.6, roughness: 0.58, clearcoat: 0.28, clearcoatRoughness: 0.34 });
};

export const STUMP = { height: 0.711, under: 0.12, r: 0.0185 };

/** Turned on a lathe: domed and slotted top, two cut rings, a steel point under the ground. The origin is its middle. */
export const makeStump = (seed: number, spin: number): THREE.Mesh => {
  const { height, under, r } = STUMP, full = height + under, mid = full / 2, top = full;
  const ring = (y: number): [number, number][] => [[r, y - 0.004], [r * 0.9, y - 0.0026], [r * 0.88, y], [r * 0.9, y + 0.0026], [r, y + 0.004]];
  const pts: [number, number][] = [[0.0005, 0], [0.004, 0.012], [r * 0.82, under * 0.72], [r * 0.97, under * 0.95], [r, under + 0.02], ...ring(top - 0.125), ...ring(top - 0.108), [r, top - 0.012], [r * 0.95, top - 0.006], [r * 0.78, top - 0.0016], [r * 0.45, top - 0.0004], [r * 0.36, top - 0.004], [0.0004, top - 0.0045]];
  const geo = new THREE.LatheGeometry(V(pts), 72);
  // Lathe spaces the picture by point, not by height; the grain must not stretch.
  const pos = geo.attributes.position, uv = geo.attributes.uv;
  for (let i = 0; i < pos.count; i++) uv.setY(i, pos.getY(i) / full);
  geo.translate(0, -mid, 0); geo.rotateY(spin);
  const m = new THREE.Mesh(geo, wood(seed, true)); m.castShadow = m.receiveShadow = true;
  return m;
};

/** A lit bail: turned ends, and a clear barrel with a gold lamp in it. `lamp` is its glow, off until it moves. */
export const makeBail = (seed: number) => {
  const L = 0.1095, r = 0.0085;
  const end = (s: number): [number, number][] => [[0.0003, s * L * 0.5], [r * 0.5, s * L * 0.497], [r * 0.56, s * L * 0.42], [r * 0.62, s * L * 0.33], [r * 1.04, s * L * 0.318], [r * 1.04, s * L * 0.27]];
  const shell = new THREE.Group();
  const ash = wood(seed, false);
  for (const s of [-1, 1]) { const p = end(s); const g = new THREE.LatheGeometry(V(s < 0 ? p : [...p].reverse()), 40); const m = new THREE.Mesh(g, ash); m.castShadow = true; shell.add(m); }
  const lamp = new THREE.MeshPhysicalMaterial({ color: "#5a3a10", emissive: "#ff9a1c", emissiveIntensity: 0, roughness: 0.25, clearcoat: 1 });
  const barrel = new THREE.Mesh(new THREE.LatheGeometry(V([[r * 1.0, -L * 0.27], [r * 1.12, -L * 0.2], [r * 1.18, 0], [r * 1.12, L * 0.2], [r * 1.0, L * 0.27]]), 40), lamp); barrel.castShadow = true; shell.add(barrel);
  const light = new THREE.PointLight("#ffa630", 0, 3, 2); shell.add(light);
  return { shell, lamp, light };
};

/** One half of the leather, flat, seen from its pole: worn, handled, and stamped once in small gold print. */
const half = (seed: number, stamp: boolean) => {
  const roll = dice(seed), S = 1024, m = S / 2;
  const at = (k: number): [number, number] => { const a = roll() * 6.283, q = Math.sqrt(roll()) * m * k; return [m + Math.cos(a) * q, m + Math.sin(a) * q]; };
  const map = paint(S, S, (c) => {
    c.fillStyle = "#ddd6c8"; c.fillRect(0, 0, S, S);
    for (let i = 0; i < 900; i++) { const [x, y] = at(1), q = 12 + roll() * 90, g = c.createRadialGradient(x, y, 0, x, y, q); g.addColorStop(0, roll() > 0.45 ? `rgba(126,104,76,${roll() * 0.055})` : `rgba(255,252,244,${roll() * 0.08})`); g.addColorStop(1, "rgba(0,0,0,0)"); c.fillStyle = g; c.fillRect(x - q, y - q, q * 2, q * 2); }
    if (stamp) { c.save(); c.translate(m, m); c.fillStyle = "#8d6a1f"; c.textAlign = "center"; c.textBaseline = "middle"; c.font = "800 74px Nunito"; c.fillText("Bouncer", 0, 0); c.font = "700 27px Nunito"; c.fillText("156 g", 0, 54); c.strokeStyle = "#8d6a1f"; c.lineWidth = 3; for (const e of [-1, 1]) { c.beginPath(); c.moveTo(-104, e * 88 + 6); c.lineTo(104, e * 88 + 6); c.stroke(); } c.restore(); }
    // Print and polish rub off in the same places.
    for (let i = 0; i < 420; i++) { const [x, y] = at(0.5); c.fillStyle = `rgba(221,214,200,${roll() * 0.7})`; c.beginPath(); c.ellipse(x, y, 0.8 + roll() * 7, 0.6 + roll() * 2, roll() * 3, 0, 7); c.fill(); }
    // Where it has landed: grey-brown grazes in clusters, short and all one way within each.
    for (let k = 0; k < 46; k++) { const [x, y] = at(0.96), way = roll() * 3.14, wide = 8 + roll() ** 2 * 58, n = 14 + roll() * 60; for (let i = 0; i < n; i++) { const a = roll() * 6.283, q = roll() * wide, l = 2 + roll() * 15; c.strokeStyle = `rgba(${88 + roll() * 36},${68 + roll() * 28},${46 + roll() * 22},${0.06 + roll() * 0.3})`; c.lineWidth = 0.5 + roll() * 1.7; const X = x + Math.cos(a) * q, Y = y + Math.sin(a) * q * 0.6; c.beginPath(); c.moveTo(X, Y); c.lineTo(X + Math.cos(way) * l, Y + Math.sin(way) * l); c.stroke(); } }
    for (let i = 0; i < 9; i++) { const [x, y] = at(0.9); c.fillStyle = `rgba(74,86,34,${0.05 + roll() * 0.1})`; c.beginPath(); c.ellipse(x, y, 10 + roll() * 40, 4 + roll() * 12, roll() * 3, 0, 7); c.fill(); }
    const rim = c.createRadialGradient(m, m, m * 0.8, m, m, m); rim.addColorStop(0, "rgba(96,78,54,0)"); rim.addColorStop(1, "rgba(96,78,54,.34)"); c.fillStyle = rim; c.fillRect(0, 0, S, S);
  });
  const rough = paint(S, S, (c) => {
    c.fillStyle = "#808080"; c.fillRect(0, 0, S, S);
    for (let i = 0; i < 30000; i++) { const [x, y] = at(1), v = 70 + roll() * 116; c.fillStyle = `rgba(${v},${v},${v},.34)`; c.beginPath(); c.arc(x, y, 0.6 + roll() * 1.5, 0, 7); c.fill(); }
    for (let i = 0; i < 700; i++) { const [x, y] = at(0.97), l = 3 + roll() * 22, a = roll() * 6.283; c.strokeStyle = `rgba(20,20,20,${0.1 + roll() * 0.4})`; c.lineWidth = 0.6 + roll() * 1.4; c.beginPath(); c.moveTo(x, y); c.lineTo(x + Math.cos(a) * l, y + Math.sin(a) * l); c.stroke(); }
  }, false);
  return new THREE.MeshPhysicalMaterial({ map, bumpMap: rough, bumpScale: 0.9, roughness: 0.5, clearcoat: 0.32, clearcoatRoughness: 0.42, sheen: 0.25, sheenRoughness: 0.6, sheenColor: new THREE.Color("#fff1da") });
};

/** A white ball thirty overs old: two cups of leather, the raised join, and six rows of thread run along it. */
export const makeBall = (r = 0.0362): THREE.Group => {
  const roll = dice(7), g = new THREE.Group();
  // How far the surface stands at a height off the join: a ridge with the cut down its middle, and a shallow bed for each outer row.
  const bed = (y: number, at: number, wide: number) => Math.exp(-(((Math.abs(y) - at) / wide) ** 2));
  const stand = (y: number) => 1 + 0.019 / (1 + Math.exp((Math.abs(y) - 0.085) / 0.011)) - 0.022 * Math.exp(-((y / 0.0085) ** 2)) - 0.006 * bed(y, 0.145, 0.02) - 0.006 * bed(y, 0.215, 0.02);
  const N = 90, M = 160;
  for (const s of [1, -1]) {
    const pos: number[] = [], uv: number[] = [], idx: number[] = [];
    for (let i = 0; i <= N; i++) { const q = i / N, a = (q ** 0.72) * (Math.PI / 2), y = Math.cos(a), k = Math.sin(a), R = r * stand(y); for (let j = 0; j <= M; j++) { const b = (j / M) * Math.PI * 2, f = (a / (Math.PI / 2)) * 0.5; pos.push(Math.cos(b) * k * R, s * y * R, Math.sin(b) * k * R); uv.push(0.5 + Math.cos(b) * f, 0.5 - s * Math.sin(b) * f); } }
    for (let i = 0; i < N; i++) for (let j = 0; j < M; j++) { const a = i * (M + 1) + j, b = a + M + 1; if (s > 0) idx.push(a, a + 1, b, b, a + 1, b + 1); else idx.push(a, b, a + 1, b, b + 1, a + 1); }
    const geo = new THREE.BufferGeometry(); geo.setAttribute("position", new THREE.Float32BufferAttribute(pos, 3)); geo.setAttribute("uv", new THREE.Float32BufferAttribute(uv, 2)); geo.setIndex(idx); geo.computeVertexNormals();
    const m = new THREE.Mesh(geo, half(s > 0 ? 71 : 72, s > 0)); m.castShadow = m.receiveShadow = true; g.add(m);
  }
  // Thread: waxed, dull, gone grey with handling. Each stitch leans, and the rows beside each other lean opposite ways.
  const rows = [-0.215, -0.145, -0.05, 0.05, 0.145, 0.215], per = 84, tint = new THREE.Color();
  const st = new THREE.InstancedMesh(new THREE.CapsuleGeometry(r * 0.0115, r * 0.047, 4, 8), new THREE.MeshStandardMaterial({ color: "#ffffff", roughness: 0.85 }), rows.length * per); st.castShadow = st.receiveShadow = true;
  const along = new THREE.Vector3(), up = new THREE.Vector3(0, 1, 0), dir = new THREE.Vector3(), out = new THREE.Vector3(), o = new THREE.Object3D();
  rows.forEach((y, k) => { for (let i = 0; i < per; i++) {
    const a = ((i + (k % 2) * 0.5 + (roll() - 0.5) * 0.12) / per) * Math.PI * 2, R = r * (stand(y) + 0.0035), c = Math.sqrt(1 - y * y); out.set(Math.cos(a) * c, y, Math.sin(a) * c); along.set(-Math.sin(a), 0, Math.cos(a));
    const lean = (k % 2 ? 1 : -1) * (0.34 + (roll() - 0.5) * 0.14); dir.copy(along).addScaledVector(up, lean).normalize(); o.position.copy(out).multiplyScalar(R); o.quaternion.setFromUnitVectors(up, dir); o.updateMatrix(); st.setMatrixAt(k * per + i, o.matrix);
    const v = 0.6 + roll() * 0.6; st.setColorAt(k * per + i, tint.set("#3d463c").multiplyScalar(v)); } });
  g.add(st);
  return g;
};

/** A round patch of light with a soft edge, so that many lens samples of it add up to one clean disc. */
const spark = () => paint(64, 64, (c) => { const g = c.createRadialGradient(32, 32, 0, 32, 32, 32); g.addColorStop(0, "#fff"); g.addColorStop(0.35, "rgba(255,255,255,.8)"); g.addColorStop(1, "rgba(255,255,255,0)"); c.fillStyle = "#000"; c.fillRect(0, 0, 64, 64); c.fillStyle = g; c.fillRect(0, 0, 64, 64); }, false);

/**
 * The far side of the ground at night, all out of focus: lamp banks on masts, two tiers of people under a roof,
 * the boards between them, and here and there a phone. The first child is the lamps and carries the rest.
 */
export const makeStadium = (facing: number, brightness = 1): THREE.Group => {
  const roll = dice(41), g = new THREE.Group(), o = new THREE.Object3D(), c = new THREE.Color();
  const soft = spark(), lamp = new THREE.MeshBasicMaterial({ map: soft, blending: THREE.AdditiveBlending, depthWrite: false, transparent: true, side: THREE.DoubleSide, color: new THREE.Color(1, 0.93, 0.8).multiplyScalar(40 * brightness), fog: false });
  const bulbs: THREE.Matrix4[] = [], masts: THREE.Mesh[] = [], steel = new THREE.MeshBasicMaterial({ color: "#060607", fog: false });
  [[-0.95, 24], [0.03, 25], [0.86, 24]].forEach(([a, y]) => {
    o.position.set(Math.sin(facing + a) * 92, y, Math.cos(facing + a) * 92); o.lookAt(0, 0, 0); o.updateMatrixWorld();
    for (let i = 0; i < 5; i++) for (let j = 0; j < 3; j++) bulbs.push(o.matrixWorld.clone().setPosition(new THREE.Vector3((i - 2) * 1.62, (j - 1) * 1.62, 0).applyMatrix4(o.matrixWorld)));
    const m = new THREE.Mesh(new THREE.CylinderGeometry(0.35, 0.8, y, 8), steel); m.position.set(Math.sin(facing + a) * 93, y / 2 - 2, Math.cos(facing + a) * 93); masts.push(m);
  });
  const towers = new THREE.InstancedMesh(new THREE.PlaneGeometry(1.15, 1.15), lamp, bulbs.length); bulbs.forEach((m, i) => towers.setMatrixAt(i, m)); towers.frustumCulled = false; towers.renderOrder = 3; g.add(towers); towers.add(...masts);

  const SPAN = 2.7, ring = (a: number, r: number, y: number) => new THREE.Vector3(Math.sin(a) * r, y, Math.cos(a) * r);
  // Tiers, boards and roof as one curved skin: [radius, height, how much light it catches, tint].
  const skin = (from: [number, number], to: [number, number], light: (u: number, v: number) => THREE.Color) => {
    const n = 220, k = 6, pos: number[] = [], col: number[] = [], idx: number[] = [];
    for (let i = 0; i <= n; i++) for (let j = 0; j <= k; j++) { const a = facing + (i / n - 0.5) * SPAN, v = j / k, p = ring(a, from[0] + (to[0] - from[0]) * v, from[1] + (to[1] - from[1]) * v), q = light(i / n, v); pos.push(p.x, p.y, p.z); col.push(q.r * brightness, q.g * brightness, q.b * brightness); }
    for (let i = 0; i < n; i++) for (let j = 0; j < k; j++) { const a = i * (k + 1) + j, b = a + k + 1; idx.push(a, b, a + 1, b, b + 1, a + 1); }
    const geo = new THREE.BufferGeometry(); geo.setAttribute("position", new THREE.Float32BufferAttribute(pos, 3)); geo.setAttribute("color", new THREE.Float32BufferAttribute(col, 3)); geo.setIndex(idx);
    towers.add(new THREE.Mesh(geo, new THREE.MeshBasicMaterial({ vertexColors: true, side: THREE.DoubleSide, fog: false })));
  };
  const near = (u: number) => { const a = (u - 0.5) * SPAN; return 0.55 + 0.75 * [-0.95, 0.03, 0.86].reduce((s, t) => s + Math.exp(-(((a - t) / 0.3) ** 2)), 0); };
  skin([76, 1.4], [83, 8], (u, v) => c.setRGB(0.05, 0.043, 0.036).multiplyScalar(near(u) * (1 - v * 0.6)));
  skin([82.5, 11], [92, 19.6], (u, v) => c.setRGB(0.042, 0.036, 0.031).multiplyScalar(near(u) * (1 - v * 0.72)));
  skin([82.4, 9.7], [82.4, 10.9], (u) => c.setRGB(0.5, 0.31, 0.1).multiplyScalar([0.1, 0.34, 0.3, 0.16, 0.38, 0.07][Math.floor(u * 38) % 6] * near(u)));
  skin([82, 20.6], [91, 21.4], (u, v) => c.setRGB(0.03, 0.027, 0.024).multiplyScalar(near(u) * (1 - v)));

  // People, in rows and blocks, with stairs between: a dim grain at this distance, warm where the lamps reach.
  type Dot = { p: THREE.Vector3; s: number; c: THREE.Color }; const dots: Dot[] = [];
  const stair = (a: number) => { const x = ((a - facing) * 14) % 1; return Math.abs(x < 0 ? x + 1 : x) < 0.07; };
  for (const [r0, y0, dr, dy, rows] of [[76.4, 2.3, 0.86, 0.8, 8], [83, 12, 0.92, 0.84, 10]] as const) for (let k = 0; k < rows; k++) { const r = r0 + k * dr; for (let a = facing - SPAN / 2; a < facing + SPAN / 2; a += (0.78 + roll() * 0.5) / r) { if (stair(a) || roll() > 0.86) continue; const lit = (0.02 + roll() ** 3.4 * 0.2) * near((a - facing) / SPAN + 0.5) * (1 - (k / rows) * 0.6), t = roll();
    dots.push({ p: ring(a, r, y0 + k * dy), s: 0.62, c: t > 0.82 ? new THREE.Color(lit * 1.5, lit * 1.4, lit * 1.25) : t > 0.45 ? new THREE.Color(lit * 0.55, lit * 0.66, lit) : new THREE.Color(lit, lit * 0.7, lit * 0.46) }); } }
  // Phones come in knots of friends; a few are held still and bright.
  for (let k = 0; k < 74; k++) { const a = facing + (roll() - 0.5) * SPAN * 0.98, up = roll() > 0.4, row = roll() * (up ? 10 : 8), many = 1 + Math.floor(roll() ** 2 * 7); for (let i = 0; i < many; i++) { const q = Math.min(Math.max(row + (roll() - 0.5) * 3, 0), up ? 10 : 8), b = (0.35 + roll() ** 3 * 3.6), cold = roll() > 0.3; dots.push({ p: ring(a + (roll() - 0.5) * 0.085, (up ? 83 : 76.4) + q * 0.9, (up ? 12.3 : 2.6) + q * 0.82), s: 0.66 + roll() * 0.24, c: cold ? new THREE.Color(b * 0.8, b * 0.9, b) : new THREE.Color(b, b * 0.74, b * 0.44) }); } }
  // The line of small lamps along the edge of the roof is what says stadium.
  for (let k = 0; k * 0.03 < SPAN; k++) if (k % 5 !== 4) { const b = 0.35 + roll() * 0.5; dots.push({ p: ring(facing - SPAN / 2 + k * 0.03, 81.9, 20.5), s: 0.5, c: new THREE.Color(b, b * 0.76, b * 0.48) }); }
  // Boxes behind glass, between the tiers.
  for (let a = facing - SPAN / 2; a < facing + SPAN / 2; a += 0.019) if (roll() > 0.45) { const b = 0.16 + roll() * 0.42; dots.push({ p: ring(a, 83.4, 9.1), s: 0.85, c: new THREE.Color(b, b * 0.7, b * 0.4) }); }
  const crowd = new THREE.InstancedMesh(new THREE.PlaneGeometry(2, 2), new THREE.MeshBasicMaterial({ map: soft, blending: THREE.AdditiveBlending, depthWrite: false, transparent: true, fog: false, side: THREE.DoubleSide }), dots.length); crowd.frustumCulled = false; crowd.renderOrder = 2;
  dots.forEach((d, i) => { o.position.copy(d.p); o.lookAt(0, 3, 0); o.scale.setScalar(d.s); o.updateMatrix(); crowd.setMatrixAt(i, o.matrix); crowd.setColorAt(i, d.c.multiplyScalar(0.35 + 0.65 * brightness)); }); o.scale.setScalar(1);
  g.add(crowd);
  return g;
};

/** Softboxes for the varnish and leather to reflect. */
export const studio = (renderer: THREE.WebGLRenderer): THREE.Texture => {
  const s = new THREE.Scene(); s.background = new THREE.Color("#030304");
  const box = (x: number, y: number, z: number, w: number, h: number, c: string, k: number) => { const m = new THREE.Mesh(new THREE.PlaneGeometry(w, h), new THREE.MeshBasicMaterial({ color: new THREE.Color(c).multiplyScalar(k), side: THREE.DoubleSide })); m.position.set(x, y, z); m.lookAt(0, 0, 0); s.add(m); };
  box(-6, 4, 5, 2.2, 5, "#fff1d8", 9); box(6, 5, 4, 1.4, 5, "#dfe9ff", 7); box(5, 2.5, -6, 1.2, 4, "#fff4e2", 3); box(0, 9, 0, 5, 5, "#cfd8ea", 0.8);
  const p = new THREE.PMREMGenerator(renderer), t = p.fromScene(s, 0.01).texture; p.dispose(); return t;
};
