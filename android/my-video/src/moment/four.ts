import * as THREE from "three";
import { dice, FilmCamera, HAZE, paint, Shot } from "./film";
import { makeBall, makeStadium, studio } from "./props";

export type FourFraming = { x: number; y: number; dist: number; fov: number };

/** Short turf after dew: narrow blades, dark at the foot and pale at the tip, leaning the way the mower went, dead ones among them. */
const grass = (): THREE.Group => {
  const roll = dice(5), n = 210000, group = new THREE.Group();
  const blade = new THREE.PlaneGeometry(0.0024, 0.024, 1, 3); blade.translate(0, 0.012, 0);
  const p = blade.attributes.position, col: number[] = []; for (let i = 0; i < p.count; i++) { const h = p.getY(i) / 0.024; p.setX(i, p.getX(i) * (1 - h * h * 0.9)); p.setZ(i, h * h * 0.0095); const v = 0.1 + h * h * 0.8; col.push(v, v, v * (1 - h * 0.12)); }
  blade.setAttribute("color", new THREE.Float32BufferAttribute(col, 3)); blade.computeVertexNormals();
  // Turned most of the way to the sky, a blade takes the light as turf does and not as a strip of plastic.
  const q = blade.attributes.normal; for (let i = 0; i < q.count; i++) { const v = new THREE.Vector3(q.getX(i) * 0.5, q.getY(i) * 0.5 + 0.8, q.getZ(i) * 0.5).normalize(); q.setXYZ(i, v.x, v.y, v.z); }
  const m = new THREE.InstancedMesh(blade, new THREE.MeshLambertMaterial({ side: THREE.DoubleSide, vertexColors: true }), n); m.receiveShadow = true; m.frustumCulled = false;
  const o = new THREE.Object3D(), c = new THREE.Color(), tips: THREE.Vector3[] = [];
  for (let i = 0; i < n; i++) { const far = roll() ** 1.6, z = -1.75 + far * 6.5, x = (roll() - 0.5) * (1.7 + far * 9), clump = Math.sin(x * 21 + Math.sin(z * 17) * 2) * Math.sin(z * 26 + x * 5) * 0.5 + 0.5, dead = roll() > 0.965;
    o.position.set(x, -0.002, z); o.rotation.set((dead ? 1.0 : 0.16) + (roll() - 0.5) * 0.8, roll() * 6.283, (roll() - 0.5) * 0.8 + 0.12); const s = (0.5 + roll() * 0.55 + clump * 0.32) * (dead ? 0.7 : 1); o.scale.set((0.7 + roll() * 0.7) * (1 + far * 1.5), s, s); o.updateMatrix(); m.setMatrixAt(i, o.matrix);
    m.setColorAt(i, dead ? c.setHSL(0.14 + roll() * 0.03, 0.42, 0.055 + roll() * 0.05) : c.setHSL(0.215 + roll() * 0.055, 0.46 + roll() * 0.16, 0.06 + roll() * 0.085 + clump * 0.04));
    if (tips.length < 5200 && far < 0.62 && roll() > 0.82) tips.push(new THREE.Vector3(0, 0.0235, 0.009).applyMatrix4(o.matrix)); }
  group.add(m);
  // Dew, one bead to a tip.
  const dew = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 8, 6), new THREE.MeshPhysicalMaterial({ color: "#59636b", roughness: 0.3, envMapIntensity: 3 }), tips.length); dew.frustumCulled = false; const d = new THREE.Matrix4(); tips.forEach((v, i) => { const s = 0.00035 + roll() ** 4 * 0.0008; dew.setMatrixAt(i, d.makeScale(s, s, s).setPosition(v)); }); group.add(dew);
  return group;
};

/** The boundary: foam wedges end to end, each in a printed sleeve that has been dragged about, sat on and rained on. It gives where the ball meets it. */
const cushion = (hit: number) => {
  const L = 7.2, H = 0.23, D = 0.27, seg = 420, PART = 1.8, OFF = 0.98;
  // Where along its own piece a point is, and how near the join.
  const part = (x: number) => { const q = (x + OFF + 90) % PART; return Math.min(q, PART - q); };
  const print = (color: boolean) => (g: CanvasRenderingContext2D, w: number, h: number) => { const roll = dice(9), m = w / L;
    g.fillStyle = color ? "#101013" : "#808080"; g.fillRect(0, 0, w, h);
    if (color) { g.fillStyle = "#d8952a"; g.fillRect(0, h * 0.115, w, 6); g.font = "800 78px Nunito"; g.textBaseline = "middle"; g.textAlign = "center"; }
    for (let k = -1; k < 6; k++) { const x = (k * PART - OFF + L / 2) * m; if (color) { g.save(); g.translate(w - (x + (PART / 2) * m), h * 0.52); g.scale(0.72, 1); g.fillStyle = "#d8952a"; g.fillText("Bouncer", 0, 0); g.restore(); }
      // The sleeve is sewn an inch from each end, and puckers there.
      const e = w - x; g.fillStyle = color ? "rgba(0,0,0,.95)" : "#000"; g.fillRect(e - 3, 0, 6, h); for (const s of [-1, 1]) { g.setLineDash([9, 6]); g.strokeStyle = color ? "rgba(190,180,160,.5)" : "#e0e0e0"; g.lineWidth = 2; g.beginPath(); g.moveTo(e + s * 20, 0); g.lineTo(e + s * 20, h); g.stroke(); g.setLineDash([]);
        for (let i = 0; i < 16; i++) { const y = roll() * h, l = 30 + roll() * 110, d = g.createLinearGradient(e + s * 14, 0, e + s * (14 + l), 0); d.addColorStop(0, color ? "rgba(150,150,160,.12)" : `rgba(${roll() > 0.5 ? 235 : 20},0,0,.6)`.replace(/(\d+),0,0/, "$1,$1,$1")); d.addColorStop(1, "rgba(0,0,0,0)"); g.strokeStyle = d; g.lineWidth = 3 + roll() * 7; g.beginPath(); g.moveTo(e + s * 14, y); g.quadraticCurveTo(e + s * (14 + l * 0.5), y + (roll() - 0.5) * 16, e + s * (14 + l), y + (roll() - 0.5) * 30); g.stroke(); } } }
    for (let i = 0; i < 150; i++) { const x = roll() * w, y = roll() * h, l = 40 + roll() * 240, v = roll() > 0.5 ? 200 : 60; if (!color) { g.strokeStyle = `rgba(${v},${v},${v},.13)`; g.lineWidth = 3 + roll() * 14; g.beginPath(); g.moveTo(x, y); g.bezierCurveTo(x + l * 0.3, y + (roll() - 0.5) * 70, x + l * 0.6, y + (roll() - 0.5) * 70, x + l, y + (roll() - 0.5) * 40); g.stroke(); } }
    // Weave, scuffs, and grass and mud splashed up from the foot.
    for (let i = 0; i < 26000; i++) { const v = roll() > 0.5 ? 255 : 0; g.fillStyle = `rgba(${v},${v},${v},${roll() * (color ? 0.045 : 0.1)})`; g.fillRect(roll() * w, roll() * h, 1 + roll() * 5, 1); }
    if (color) { for (let i = 0; i < 2600; i++) { const y = h * (1 - roll() ** 2.4 * 0.62); g.fillStyle = roll() > 0.4 ? `rgba(96,92,52,${roll() * 0.28})` : `rgba(120,104,78,${roll() * 0.24})`; g.beginPath(); g.ellipse(roll() * w, y, 0.8 + roll() ** 3 * 16, 0.6 + roll() ** 2 * 5, roll() * 3, 0, 7); g.fill(); } for (let i = 0; i < 80; i++) { g.strokeStyle = `rgba(205,200,190,${roll() * 0.22})`; g.lineWidth = 0.6 + roll() * 1.6; const x = roll() * w, y = roll() * h; g.beginPath(); g.moveTo(x, y); g.lineTo(x + (roll() - 0.5) * 130, y + (roll() - 0.5) * 26); g.stroke(); } } };
  const r = 0.03, face: [number, number][] = [[-D / 2, 0], [-r, H - r], [-r * 0.5, H - r * 0.25], [r * 0.5, H - r * 0.25], [r, H - r], [D / 2, 0]], v = [0, 0.93, 0.97, 1, 1, 1];
  const pos: number[] = [], uv: number[] = [], idx: number[] = [], rows = 22;
  const outline: [number, number, number][] = []; face.slice(0, -1).forEach(([x, y], k) => { const n = k === 0 ? rows : 1; for (let j = 0; j < n; j++) { const q = j / n; outline.push([x + (face[k + 1][0] - x) * q, y + (face[k + 1][1] - y) * q, v[k] + (v[k + 1] - v[k]) * q]); } }); outline.push([D / 2, 0, 1]);
  for (let i = 0; i <= seg; i++) for (const [x, y, t] of outline) { const w = (i / seg - 0.5) * L, near = part(w), up = y / H, own = Math.floor((w + OFF + 90) / PART);
    // Foam is never flat: it bellies between the ends, sinks at the ridge, and rounds off into each join.
    const round = 1 - 0.055 * Math.exp(-((near / 0.022) ** 2)), belly = Math.sin(Math.min(1, up) * Math.PI) * (0.008 + 0.006 * Math.sin(w * 9 + own * 2)), sag = -0.013 * up * (0.5 + 0.5 * Math.sin(w * 3.4 + own * 1.7)) - 0.004 * up * Math.sin(w * 17 + own);
    pos.push(w, y * round + sag, x * round - (x < 0 ? belly : 0) + (own % 2 ? 0.011 : -0.006)); uv.push(1 - i / seg, t); }
  const c = outline.length; for (let i = 0; i < seg; i++) for (let j = 0; j < c - 1; j++) { const a = i * c + j; idx.push(a, a + 1, a + c, a + 1, a + c + 1, a + c); }
  const geo = new THREE.BufferGeometry(); geo.setAttribute("position", new THREE.Float32BufferAttribute(pos, 3)); geo.setAttribute("uv", new THREE.Float32BufferAttribute(uv, 2)); geo.setIndex(idx); geo.computeVertexNormals();
  const rest = Float32Array.from(pos);
  const mesh = new THREE.Mesh(geo, new THREE.MeshPhysicalMaterial({ map: paint(4096, 256, print(true)), bumpMap: paint(4096, 256, print(false), false), bumpScale: 5, roughness: 0.6, clearcoat: 0.14, clearcoatRoughness: 0.5, side: THREE.DoubleSide })); mesh.castShadow = mesh.receiveShadow = true;
  const bend = (t: number) => {
    const p = geo.attributes.position as THREE.BufferAttribute, on = t > 0;
    const push = on ? 0.085 * Math.exp(-t * 16) * Math.cos(t * 62) + 0.026 * (1 - Math.exp(-t * 30)) : 0, lift = on ? 0.05 * Math.exp(-t * 9) * Math.max(0, Math.sin(t * 40)) : 0;
    for (let i = 0; i < p.count; i++) { const x = rest[i * 3], y = rest[i * 3 + 1], z = rest[i * 3 + 2], d = x - hit, near = Math.exp(-((d - 0) ** 2) / 0.014), wide = Math.exp(-(d ** 2) / 0.32); const dent = z < 0 ? 1 : 0.55;
      // The skin ripples out from the dent and dies away.
      const ripple = on ? 0.006 * Math.exp(-t * 14) * Math.exp(-(d ** 2) / 0.09) * Math.sin(Math.abs(d) * 70 - t * 260) * (z < 0 ? 1 : 0) : 0;
      p.setXYZ(i, x, y + lift * wide * 0.6, z + ripple + push * (near * dent * (0.4 + (y / H) * 0.8) + wide * 0.35)); }
    p.needsUpdate = true; geo.computeVertexNormals();
  };
  return { mesh, bend };
};

/** Seconds in the scene from the hit, for seconds on screen from the hit. */
export const fourClock = (s: number): number => (s < -0.1 ? -0.012 + (s + 0.1) * 0.62 : s < 0 ? -0.012 * (-s / 0.1) ** 1.4 : 0.085 * s + 0.02 * s * s * s);

export const fourShot = (film: FilmCamera, aspect: number, f: FourFraming): Shot => {
  const scene = new THREE.Scene(); scene.environment = studio(film.renderer); scene.environmentIntensity = 0.26; scene.add(new THREE.HemisphereLight("#30333a", "#76805a", 0.7)); scene.fog = new THREE.FogExp2("#040506", 0.05);
  const HIT = 0, BACK = 0.62, R = 0.0362;
  const rope = cushion(HIT); const line = new THREE.Group(); line.add(rope.mesh); line.position.set(0, 0, BACK);
  const soil = new THREE.Mesh(new THREE.PlaneGeometry(60, 60), new THREE.MeshLambertMaterial({ color: "#0d1408" })); soil.rotation.x = -Math.PI / 2; soil.receiveShadow = true;
  const ball = makeBall(R); const world = new THREE.Group(); world.add(line, ball, grass(), soil); scene.add(world, makeStadium(-0.62, 0.4));
  // Water thrown up by the ball: behind it as it runs, and all at once when it stops.
  const roll = dice(61), n = 4200;
  const drops = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 8, 6), new THREE.MeshBasicMaterial({ blending: THREE.AdditiveBlending, transparent: true, depthWrite: false }), n); drops.frustumCulled = false; world.add(drops);
  const V = 23, water = Array.from({ length: n }, (_, i) => { const burst = i > 1100, born = burst ? roll() * 0.006 : -0.075 * roll(), a = roll() * 6.283;
    return { born, x: HIT + (roll() - 0.5) * 0.03, z: BACK - 0.17 + (burst ? 0 : born * V), vx: Math.cos(a) * roll() * (burst ? 1.9 : 0.55), vy: (burst ? 0.5 + roll() ** 1.3 * 3.1 : 0.3 + roll() * 1.35), vz: burst ? -0.35 - roll() * 2.1 : 2 + roll() * 5, s: 0.00016 + roll() ** 7 * 0.0011 }; });
  // Lit from behind, a drop is a point of light, and each catches it differently.
  const glint = new THREE.Color(); for (let i = 0; i < n; i++) { const k = 0.12 + roll() ** 5 * 2.6; drops.setColorAt(i, glint.setRGB(k, k * 0.95, k * 0.86)); }
  const o = new THREE.Object3D();
  const lamp = (x: number, y: number, z: number, c: string, k: number) => { const l = new THREE.SpotLight(c, k, 0, 0.32, 0.7, 2); l.position.set(x, y, z); l.target.position.set(0, 0.1, 0.4); l.castShadow = true; l.shadow.mapSize.set(2048, 2048); l.shadow.camera.near = 2; l.shadow.camera.far = 14; l.shadow.bias = -0.0003; l.shadow.normalBias = 0.002; scene.add(l, l.target); return { l, home: l.position.clone() }; };
  const lamps = [lamp(-3.9, 2.5, 4.6, "#ffe6bd", 420), lamp(4.4, 2.9, 3.4, "#dce7ff", 300), lamp(-2.2, 2.3, -3.8, "#fff1dd", 60)];
  const camera = new THREE.PerspectiveCamera(f.fov, aspect, 0.02, 260);
  const stop = BACK - 0.175;
  return {
    scene, camera,
    pose: (t, [a, b]) => {
      const s = Math.max(0, t), z = t < 0 ? stop + t * V : stop - 1.9 * s, skip = t < 0 ? Math.abs(Math.sin((t * V) / 0.55)) * 0.022 : 0;
      ball.position.set(HIT, R + 0.006 + skip + (t < 0 ? 0 : 2.35 * s - 4.9 * s * s), z); ball.rotation.set(t < 0 ? (z / R) * 0.55 : (stop / R) * 0.55 - s * 21, 0.35, 0.5);
      rope.bend(t);
      water.forEach((d, i) => { const q = t - d.born, y = 0.02 + d.vy * q - 4.9 * q * q, on = q > 0 && y > 0; o.position.set(d.x + d.vx * q, y, Math.min(d.z + d.vz * q, stop + 0.06)); o.scale.setScalar(on ? d.s : 0); o.updateMatrix(); drops.setMatrixAt(i, o.matrix); }); drops.instanceMatrix.needsUpdate = true;
      lamps.forEach(({ l, home }) => l.position.set(home.x + a * 0.2, home.y + b * 0.2, home.z));
      const back = s * 0.35;
      camera.position.set(0.62 * f.dist + f.x, 0.105 * f.dist + back * 0.1, -0.44 * f.dist - back); camera.lookAt(f.x, f.y, stop); camera.updateMatrixWorld();
    },
    look: { focus: () => camera.position.distanceTo(new THREE.Vector3(HIT, 0.06, stop - 0.01)), aperture: 0.0062, exposure: () => 1.05, bloom: 0.1, shutter: 0.6, beams: { from: [new THREE.Vector3(Math.sin(-0.59) * 92, 24.5, Math.cos(-0.59) * 92)], strength: 0.12, tint: HAZE } },
  };
};
