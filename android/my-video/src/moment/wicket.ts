import * as THREE from "three";
import { dice, FilmCamera, HAZE, paint, Shot } from "./film";
import { makeBail, makeBall, makeStadium, makeStump, studio } from "./props";
import stumping from "./stumping.json";
import bowled from "./wicket.json";

const q0 = new THREE.Quaternion(), q1 = new THREE.Quaternion();
const place = (track: typeof bowled, o: THREE.Object3D, body: number, t: number) => {
  const x = Math.min(Math.max((t - track.from) * track.rate, 0), track.frames.length - 1.001), i = Math.floor(x), k = x - i;
  const a = track.frames[i][body], b = track.frames[i + 1][body];
  o.position.set(a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k);
  o.quaternion.copy(q0.set(a[3], a[4], a[5], a[6]).slerp(q1.set(b[3], b[4], b[5], b[6]), k));
};

/** The strip on its last day: rolled clay with straw in it, cracked into plates, scuffed bare by boots, the creases worn through. */
const LONG = 12, WIDE = 3.05;
const pitch = () => {
  // Drawn twice from the same dice, once in colour and once as height, so every crack is where it looks.
  const draw = (color: boolean) => (g: CanvasRenderingContext2D, w: number, h: number) => {
    const roll = dice(3), m = w / WIDE, blob = (x: number, y: number, q: number, c: string, flat = 1) => { const d = g.createRadialGradient(0, 0, 0, 0, 0, q); d.addColorStop(0, c); d.addColorStop(1, "rgba(0,0,0,0)"); g.save(); g.translate(x, y); g.scale(1, flat); g.fillStyle = d; g.fillRect(-q, -q, q * 2, q * 2); g.restore(); };
    g.fillStyle = color ? "#6f5a3e" : "#808080"; g.fillRect(0, 0, w, h);
    for (let i = 0; i < 520; i++) { const v = roll(), q = 30 + roll() * 260, x = roll() * w, y = roll() * h; blob(x, y, q, color ? (v > 0.5 ? `rgba(176,150,108,${roll() * 0.16})` : `rgba(52,38,22,${roll() * 0.18})`) : `rgba(${v > 0.5 ? 170 : 86},${v > 0.5 ? 170 : 86},${v > 0.5 ? 170 : 86},.12)`); }
    for (let i = 0; i < 60000; i++) { const v = roll(), q = 0.4 + roll() ** 5 * 5; g.fillStyle = color ? (v > 0.55 ? `rgba(206,182,140,${roll() * 0.34})` : `rgba(44,31,17,${roll() * 0.42})`) : `rgba(${v * 255},${v * 255},${v * 255},.5)`; g.fillRect(roll() * w, roll() * h, q, q * (0.4 + roll())); }
    // Dead grass, pressed flat along the strip.
    for (let i = 0; i < 9000; i++) { const x = roll() * w, y = roll() * h, a = (roll() - 0.5) * 1.1 + 1.57, l = 4 + roll() * 22; g.strokeStyle = color ? `rgba(${166 + roll() * 40},${146 + roll() * 30},${86 + roll() * 20},${roll() * 0.34})` : `rgba(210,210,210,${roll() * 0.4})`; g.lineWidth = 0.6 + roll(); g.beginPath(); g.moveTo(x, y); g.lineTo(x + Math.cos(a) * l, y + Math.sin(a) * l); g.stroke(); }
    const crack = (x: number, y: number, a: number, w0: number, n: number) => { for (let k = 0; k < n; k++) { const x1 = x + Math.cos(a) * (10 + roll() * 26), y1 = y + Math.sin(a) * (10 + roll() * 26); g.strokeStyle = color ? "rgba(26,17,9,.8)" : "rgba(0,0,0,.95)"; g.lineWidth = Math.max(0.6, w0 * (1 - k / n)); g.beginPath(); g.moveTo(x, y); g.lineTo(x1, y1); g.stroke(); x = x1; y = y1; a += (roll() - 0.5) * 1.1; if (roll() > 0.86 && w0 > 1.2) crack(x, y, a + (roll() > 0.5 ? 1.3 : -1.3), w0 * 0.6, Math.floor(n * 0.6)); } };
    for (let i = 0; i < 120; i++) crack(roll() * w, roll() * h, roll() * 6.283, 1 + roll() * 2.4, 8 + Math.floor(roll() * 16));
    // Creases: painted by hand, worn away where feet land. y is metres down the strip from the stumps.
    const y0 = h * (1.5 / LONG), line = (x: number, y: number, ww: number, hh: number) => { if (color) { g.fillStyle = "rgba(226,222,210,.9)"; g.fillRect(x, y, ww, hh); } else { g.fillStyle = "rgba(180,180,180,.5)"; g.fillRect(x, y, ww, hh); } };
    line(w / 2 - 1.32 * m, y0 - 0.02 * m, 2.64 * m, 0.045 * m); line(0, y0 + 1.2 * m, w, 0.045 * m); for (const e of [-1.32, 1.28]) line(w / 2 + e * m, y0 - 1.2 * m, 0.042 * m, 2.42 * m);
    if (color) for (let i = 0; i < 15000; i++) { const on = roll(), x = roll() * w, y = on > 0.5 ? y0 + (roll() - 0.5) * 0.08 * m : y0 + 1.22 * m + (roll() - 0.5) * 0.08 * m; g.fillStyle = `rgba(${100 + roll() * 30},${80 + roll() * 24},${54 + roll() * 18},${roll() * 0.85})`; g.beginPath(); g.ellipse(x, y, 0.6 + roll() ** 3 * 9, 0.5 + roll() * 2.6, roll() * 3, 0, 7); g.fill(); }
    // Boot holes: bare, dusty, ringed with studs.
    for (let i = 0; i < 26; i++) { const x = w / 2 + (roll() - 0.5) * 1.9 * m, y = y0 + (0.5 + roll() * 1.2) * m, q = (0.06 + roll() * 0.12) * m; blob(x, y, q, color ? "rgba(188,160,116,.5)" : "rgba(20,20,20,.5)", 1.4); for (let k = 0; k < 9; k++) { g.fillStyle = color ? "rgba(34,23,12,.6)" : "rgba(0,0,0,.8)"; g.beginPath(); g.arc(x + (roll() - 0.5) * q * 1.4, y + (roll() - 0.5) * q * 2.2, 1.4 + roll() * 2.6, 0, 7); g.fill(); } }
  };
  const mat = new THREE.MeshStandardMaterial({ color: "#a59b8e", map: paint(1536, 4096, draw(true)), bumpMap: paint(1536, 4096, draw(false), false), bumpScale: 5, roughness: 0.96, envMapIntensity: 0.2 });
  const m = new THREE.Mesh(new THREE.PlaneGeometry(WIDE, LONG), mat); m.rotation.x = -Math.PI / 2; m.position.z = LONG / 2 - 1.5; m.receiveShadow = true; return m;
};

/** The rest of the square and the outfield, mown in bands. */
const outfield = () => {
  const map = paint(1024, 1024, (g, w, h) => { const roll = dice(8); g.fillStyle = "#27331a"; g.fillRect(0, 0, w, h); g.fillStyle = "#303d20"; g.fillRect(0, 0, w / 2, h); for (let i = 0; i < 26000; i++) { g.strokeStyle = `rgba(${roll() > 0.5 ? "120,136,72" : "10,18,6"},${roll() * 0.34})`; const x = roll() * w, y = roll() * h; g.beginPath(); g.moveTo(x, y); g.lineTo(x + (roll() - 0.5) * 5, y + 3 + roll() * 9); g.stroke(); } });
  map.repeat.set(40, 40); const m = new THREE.Mesh(new THREE.PlaneGeometry(240, 240), new THREE.MeshLambertMaterial({ map })); m.rotation.x = -Math.PI / 2; m.position.y = -0.012; m.receiveShadow = true; return m;
};

/** What the stumps bring up: a few clods, many crumbs, and dust that hangs. */
const dirt = () => {
  const roll = dice(19), n = 1500, group = new THREE.Group(), o = new THREE.Object3D(), c = new THREE.Color();
  // Broken clay has faces and corners, and no two pieces are alike: four shapes, stretched three ways.
  const shapes = [0, 1, 2, 3].map(() => { const geo = new THREE.IcosahedronGeometry(1, 1), p = geo.attributes.position, seen = new Map<string, number>(); for (let i = 0; i < p.count; i++) { const key = [p.getX(i), p.getY(i), p.getZ(i)].map((v) => v.toFixed(2)).join(); if (!seen.has(key)) seen.set(key, 0.5 + roll() * 0.75); const k = seen.get(key)!; p.setXYZ(i, p.getX(i) * k, p.getY(i) * k * 0.7, p.getZ(i) * k); } geo.computeVertexNormals(); return geo; });
  const mat = new THREE.MeshStandardMaterial({ color: "#ffffff", roughness: 1, flatShading: true, envMapIntensity: 0.4 });
  const sets = shapes.map((geo) => { const m = new THREE.InstancedMesh(geo, mat, n / 4); m.castShadow = true; m.frustumCulled = false; group.add(m); return m; });
  const bits = Array.from({ length: n }, (_, i) => {
    const mid = roll() > 0.3, a = roll() * 6.283, big = roll() ** 9, out = roll() ** 1.6 * (1.9 - big), up = 0.25 + roll() ** 1.7 * (3.7 - big * 1.8), k = 0.55 + roll() * 0.7;
    sets[i % 4].setColorAt(Math.floor(i / 4), c.set(roll() > 0.7 ? "#4f3a22" : "#87694a").multiplyScalar(k));
    return { x: (mid ? 0 : 0.0955) + Math.cos(a) * 0.02, z: Math.sin(a) * 0.02, vx: Math.cos(a) * out + (mid ? -0.45 : 0.6), vy: up, vz: Math.sin(a) * out - 1.0, s: 0.00035 + roll() ** 5 * 0.0024 + big * 0.0085, spin: (roll() - 0.5) * 90, wait: roll() * 0.016, drag: 5 * (1 - big) + 0.6, turn: roll() * 6, sx: 0.7 + roll() * 0.7 };
  });
  const puffMap = paint(128, 128, (g) => { const r = dice(4); g.fillStyle = "#000"; g.fillRect(0, 0, 128, 128); for (let i = 0; i < 90; i++) { const x = 64 + (r() - 0.5) * 62, y = 64 + (r() - 0.5) * 62, q = 8 + r() * 24, d = g.createRadialGradient(x, y, 0, x, y, q); d.addColorStop(0, "rgba(255,255,255,.12)"); d.addColorStop(1, "rgba(255,255,255,0)"); g.fillStyle = d; g.fillRect(0, 0, 128, 128); } }, false);
  const puffs = Array.from({ length: 46 }, () => { const mid = roll() > 0.32, a = roll() * 6.283, m = new THREE.Sprite(new THREE.SpriteMaterial({ map: puffMap, color: "#d8b487", blending: THREE.AdditiveBlending, depthWrite: false, transparent: true, opacity: 0, rotation: roll() * 6.283 })); group.add(m); return { m, x: mid ? 0 : 0.0955, vx: Math.cos(a) * (0.2 + roll() * 1.1) + (mid ? -0.25 : 0.4), vy: 0.15 + roll() ** 1.5 * 1.5, vz: Math.sin(a) * 0.6 - 0.35, s: 0.025 + roll() * 0.05, k: 0.06 + roll() * 0.11 }; });
  const pose = (t: number) => {
    bits.forEach((b, i) => { const s = Math.max(0, t - b.wait), e = (1 - Math.exp(-b.drag * s)) / b.drag, y = b.vy * e - 4.9 * s * s; o.position.set(b.x + b.vx * e, Math.max(y, -0.004 + b.s * 0.4), b.z + b.vz * e); o.rotation.set(b.turn + b.spin * s, b.turn * 2 + b.spin * s * 0.7, 0); o.scale.set(b.s * b.sx, b.s, b.s * (1.7 - b.sx)).multiplyScalar(s > 0 ? 1 : 0); o.updateMatrix(); sets[i % 4].setMatrixAt(Math.floor(i / 4), o.matrix); });
    sets.forEach((m) => (m.instanceMatrix.needsUpdate = true));
    puffs.forEach((p) => { const s = Math.max(0, t), e = (1 - Math.exp(-7 * s)) / 7; p.m.position.set(p.x + p.vx * e, 0.012 + p.vy * e, p.vz * e); p.m.scale.setScalar(p.s * (1 + 26 * e)); p.m.material.opacity = t > 0 ? p.k * Math.min(1, s / 0.006) * Math.exp(-s * 3.2) : 0; });
  };
  return { mesh: group, pose };
};

/**
 * Seconds in the scene for seconds on screen, both from the hit. The ball arrives at the speed it was
 * bowled; from just before it lands to the end, time runs at a twelfth and then slowly picks up.
 */
export const wicketClock = (s: number): number => {
  if (s < -0.12) return -0.0165 + (s + 0.12);
  if (s < 0) { const x = (s + 0.12) / 0.12; return -0.0165 * (1 - x) ** 1.6 - 0; }
  return 0.043 * s + 0.0075 * s * s * s;
};

/** `stumping`: the bails go and the stumps stay. */
export type Framing = { x: number; y: number; dist: number; fov: number; stumping?: boolean };

export const wicketShot = (film: FilmCamera, aspect: number, frame: Framing): Shot => {
  const scene = new THREE.Scene(), track = frame.stumping ? stumping : bowled;
  scene.environment = studio(film.renderer); scene.environmentIntensity = 0.4;
  scene.fog = new THREE.FogExp2("#050506", 0.012);
  const stumps = [makeStump(11, -0.3), makeStump(23, -0.5), makeStump(37, -0.42)], bails = [makeBail(5), makeBail(6)], ball = makeBall(), crumbs = dirt();
  if (!frame.stumping) scene.add(crumbs.mesh);
  scene.add(...stumps, ...bails.map((b) => b.shell), ball, pitch(), outfield(), makeStadium(-0.36, 0.55));
  const lamp = (x: number, y: number, z: number, c: string, k: number) => {
    const l = new THREE.SpotLight(c, k / 62, 0, 0.95, 0.9, 0); l.position.set(x, y, z); l.target.position.set(0, 0.36, 0); l.castShadow = true; l.shadow.mapSize.set(2048, 2048); l.shadow.camera.near = 3; l.shadow.camera.far = 16; l.shadow.bias = -0.0004; l.shadow.normalBias = 0.004; scene.add(l, l.target);
    return { l, home: l.position.clone() };
  };
  // Floodlights from behind on both sides, and only a breath of light from the camera's.
  const lamps = [lamp(-4.6, 3.1, 5.4, "#ffe9c8", 760), lamp(5.8, 3.4, 3.2, "#dbe6ff", 620), lamp(3.4, 2.6, -4.6, "#fff2e0", 62)];
  const camera = new THREE.PerspectiveCamera(frame.fov, aspect, 0.05, 260);
  const look = new THREE.Vector3(frame.x, frame.y, 0);
  return {
    scene, camera,
    pose: (t, [a, b]) => {
      stumps.forEach((s, i) => place(track, s, i, t)); bails.forEach((s, i) => place(track, s.shell, i + 3, t)); place(track, ball, 5, t); crumbs.pose(t);
      // The bails light the moment they leave their grooves, and flicker as the real ones do.
      const on = t <= 0.0012 ? 0 : 1; bails.forEach((s) => { s.lamp.emissiveIntensity = on * 2.7; s.light.intensity = on * 0.16; });
      lamps.forEach(({ l, home }) => l.position.set(home.x + a * 0.28, home.y + b * 0.28, home.z - a * 0.2));
      // The camera sits low behind the stumps and gives ground as they come at it.
      const push = Math.max(0, t) * 0.9;
      camera.position.set(0.62 * frame.dist + push * 0.2, 0.2 + push * 0.12, -1.42 * frame.dist - push); camera.lookAt(look.x, look.y + push * 0.3, look.z);
      camera.updateMatrixWorld();
    },
    look: { focus: () => camera.position.distanceTo(new THREE.Vector3(0, 0.45, 0)), aperture: 0.014, exposure: () => 0.9, bloom: 0.1, shutter: 0.6, beams: { from: [new THREE.Vector3(Math.sin(-0.33) * 92, 24.5, Math.cos(-0.33) * 92)], strength: 0.16, tint: HAZE } },
  };
};
