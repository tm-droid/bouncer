import * as THREE from "three";
import { dice, FilmCamera, HAZE, paint, Shot } from "./film";
import { makeMan } from "./man";
import { makeBall, makeStadium, studio } from "./props";

type P = [number, number, number];
const v = (p: P) => new THREE.Vector3(...p);

/** A limb in cloth: thicker at one end, round at both, a little loose. */
const limb = (r0: number, r1: number, len: number, mat: THREE.Material, folds = 0, seed = 1): THREE.Mesh => {
  const roll = dice(seed), ph = [roll() * 6, roll() * 6, roll() * 6], pts: THREE.Vector2[] = [], n = 26;
  for (let i = 0; i <= 8; i++) { const a = -Math.PI / 2 + (i / 8) * (Math.PI / 2); pts.push(new THREE.Vector2(Math.cos(a) * r0 + 0.0002, Math.sin(a) * r0)); }
  for (let i = 1; i < n; i++) { const q = i / n; pts.push(new THREE.Vector2(r0 + (r1 - r0) * q, q * len)); }
  for (let i = 0; i <= 8; i++) { const a = (i / 8) * (Math.PI / 2); pts.push(new THREE.Vector2(Math.cos(a) * r1 + 0.0002, len + Math.sin(a) * r1)); }
  const g = new THREE.LatheGeometry(pts, 40), p = g.attributes.position;
  if (folds) for (let i = 0; i < p.count; i++) { const x = p.getX(i), y = p.getY(i), z = p.getZ(i), a = Math.atan2(z, x), q = y / len; const f = 1 + folds * (Math.sin(q * 21 + a * 2 + ph[0]) * 0.5 + Math.sin(q * 34 - a * 3 + ph[1]) * 0.35 + Math.sin(a * 5 + q * 9 + ph[2]) * 0.3); p.setXYZ(i, x * f, y, z * f); }
  g.computeVertexNormals();
  const m = new THREE.Mesh(g, mat); m.castShadow = m.receiveShadow = true; return m;
};
const box = (w: number, h: number, d: number, r: number, mat: THREE.Material) => { const s = new THREE.Shape(), x = w / 2 - r, y = h / 2 - r; s.absarc(x, y, r, 0, Math.PI / 2); s.absarc(-x, y, r, Math.PI / 2, Math.PI); s.absarc(-x, -y, r, Math.PI, Math.PI * 1.5); s.absarc(x, -y, r, Math.PI * 1.5, Math.PI * 2);
  const b = Math.min(r, d / 2.2), g = new THREE.ExtrudeGeometry(s, { depth: d - 2 * b, bevelSize: b * 0.7, bevelThickness: b, bevelSegments: 5, curveSegments: 8 }); g.translate(0, 0, -(d - 2 * b) / 2); const m = new THREE.Mesh(g, mat); m.castShadow = m.receiveShadow = true; return m; };

/** Him and his bat, its face down the ground and square to its own length. */
const makeBatter = () => {
  const { root, pose: move } = makeMan(), gold = new THREE.MeshPhysicalMaterial({ color: "#b98a3a", roughness: 0.75 });
  const add = <T extends THREE.Object3D>(m: T): T => { root.add(m); return m; };
  // Bat, from the top of the handle down.
  const bat = add(new THREE.Group()); { const roll = dice(3);
    const face = paint(512, 2048, (g, w, h) => { g.fillStyle = "#d9b67c"; g.fillRect(0, 0, w, h); for (let i = 0; i < 9; i++) { g.strokeStyle = "rgba(132,86,38,.5)"; g.lineWidth = 3 + roll() * 2; const x = (i + 0.5 + (roll() - 0.5) * 0.4) * (w / 9); g.beginPath(); g.moveTo(x, 0); g.bezierCurveTo(x + 8, h * 0.3, x - 9, h * 0.7, x + 3, h); g.stroke(); } for (let i = 0; i < 500; i++) { g.strokeStyle = `rgba(110,72,32,${roll() * 0.14})`; g.beginPath(); const x = roll() * w, y = roll() * h; g.moveTo(x, y); g.lineTo(x + 2, y + 60 + roll() * 200); g.stroke(); }
      g.fillStyle = "#111114"; g.fillRect(w * 0.08, h * 0.12, w * 0.84, h * 0.36); g.save(); g.translate(w / 2, h * 0.3); g.rotate(Math.PI / 2); g.fillStyle = "#ffb63a"; g.font = "900 190px Nunito"; g.textAlign = "center"; g.textBaseline = "middle"; g.fillText("Bouncer", 0, 6); g.restore(); });
    const willow = new THREE.MeshPhysicalMaterial({ map: face, roughness: 0.48, clearcoat: 0.25 }); const W = 0.108, H = 0.56, n = 40, g = new THREE.BufferGeometry(), P: number[] = [], U: number[] = [], I: number[] = [], S = 28;
    for (let i = 0; i <= n; i++) { const q = i / n, y = 0.3 + q * H, sh = Math.min(1, 0.36 + Math.sqrt(q / 0.07) * 0.64), toe = q > 0.93 ? Math.sqrt(1 - ((q - 0.93) / 0.0705) ** 2) : 1, w = (W / 2) * (q < 0.07 ? sh : 1) * (0.55 + 0.45 * toe), swell = 0.018 + 0.026 * Math.exp(-(((q - 0.68) / 0.3) ** 2));
      for (let j = 0; j <= S; j++) { const a = (j / S) * Math.PI * 2, c = Math.cos(a), s = Math.sin(a), x = Math.sign(c) * Math.abs(c) ** 0.35 * w, z = s > 0 ? Math.abs(s) ** 0.4 * 0.014 : -(0.012 + swell * Math.max(0, 1 - (Math.abs(x) / (W / 2)) ** 1.6)) * Math.abs(s) ** 0.5; P.push(x, y, z); U.push(0.5 + (x / W) * 0.98, 1 - q); } }
    for (let i = 0; i < n; i++) for (let j = 0; j < S; j++) { const a = i * (S + 1) + j, b = a + S + 1; I.push(a, a + 1, b, b, a + 1, b + 1); }
    g.setAttribute("position", new THREE.Float32BufferAttribute(P, 3)); g.setAttribute("uv", new THREE.Float32BufferAttribute(U, 2)); g.setIndex(I); g.computeVertexNormals(); willow.side = THREE.DoubleSide; const blade = new THREE.Mesh(g, willow); blade.castShadow = blade.receiveShadow = true; bat.add(blade);
    const toe = box(W * 0.62, 0.012, 0.034, 0.005, willow); toe.position.set(0, 0.3 + H - 0.004, -0.008); bat.add(toe);
    const handle = limb(0.0165, 0.0175, 0.33, gold); bat.add(handle); }

  const pose = (t: number) => {
    const { bat: dir, top, face } = move(t), bf = face.clone().addScaledVector(dir, -face.dot(dir)).normalize(), bx = new THREE.Vector3().crossVectors(dir, bf);
    bat.matrixAutoUpdate = false; bat.matrix.makeBasis(bx, dir, bf).setPosition(top);
    root.updateMatrixWorld(true);
  };
  return { root, pose };
};

/** Turns the ground so that a tower of lamps stands behind his head, from where the camera usually is. */
const FACING = 0.17;

export type HitFraming = { from: P; to: P; fov: number; empty?: boolean; facing?: number; front?: number; behind?: Behind };

/** For a backdrop: where the lamp shows, and the box (x, y, width, height, corner) of what stands before it. All in parts of the frame. */
export type Behind = { lamp: [number, number]; box: [number, number, number, number, number] };

/** Seconds of the stroke for seconds on screen from the hit: full pace in, held as bat meets ball, then on its way. */
export const hitClock = (s: number): number => (s < -0.16 ? -0.052 + (s + 0.16) * 0.85 : s < 0 ? -0.052 * (-s / 0.16) ** 1.35 : 0.06 * s + 0.2 * s * s * s);

/** The swing alone, stretched out, for the opening: `s` seconds from the hit, which it never quite shows. */
export const swingClock = (s: number): number => (s < 0 ? -0.4 * (-s / 1.75) ** 1.25 : 0.05 * s);

export const hitShot = (film: FilmCamera, aspect: number, f: HitFraming): Shot => {
  const scene = new THREE.Scene(); scene.environment = studio(film.renderer); scene.environmentIntensity = f.front === undefined ? 0.045 : 0.02;
  const facing = f.facing ?? FACING; scene.add(makeStadium(Math.PI + facing, 0.8));
  const roll = dice(19);
  const dirt = paint(2048, 2048, (c, w, h) => { c.fillStyle = "#5e4a31"; c.fillRect(0, 0, w, h); for (let i = 0; i < 24000; i++) { const k = roll(); c.fillStyle = k > 0.5 ? `rgba(150,122,84,${roll() * 0.3})` : `rgba(28,18,10,${roll() * 0.3})`; c.beginPath(); c.ellipse(roll() * w, roll() * h, 1 + roll() * 6, 1 + roll() * 3, roll() * 3, 0, 7); c.fill(); } });
  dirt.repeat.set(5, 5); const pitch = new THREE.Mesh(new THREE.PlaneGeometry(22, 3.2), new THREE.MeshStandardMaterial({ map: dirt, bumpMap: dirt, bumpScale: 2, roughness: 0.95 })); pitch.rotation.x = -Math.PI / 2; pitch.receiveShadow = true;
  const turf = new THREE.Mesh(new THREE.PlaneGeometry(140, 140), new THREE.MeshStandardMaterial({ color: "#12240c", roughness: 1 })); turf.rotation.x = -Math.PI / 2; turf.position.y = -0.004; turf.receiveShadow = true;
  const chalk = new THREE.Mesh(new THREE.PlaneGeometry(0.05, 3.4), new THREE.MeshStandardMaterial({ color: "#d8d5cc", roughness: 1 })); chalk.rotation.x = -Math.PI / 2; chalk.position.set(0.72, 0.002, 0); chalk.receiveShadow = true;
  if (!f.empty) scene.add(pitch, chalk); scene.add(turf);
  const man = f.empty ? undefined : makeBatter(), ball = makeBall(); if (man) scene.add(man.root, ball);
  const lamp = (x: number, y: number, z: number, c: string, k: number, wide = 0.42) => { const l = new THREE.SpotLight(c, k, 0, wide, 0.8, 2); l.position.set(x, y, z); l.target.position.set(0.1, 1, 0); l.castShadow = true; l.shadow.mapSize.set(2048, 2048); l.shadow.camera.near = 2; l.shadow.camera.far = 16; l.shadow.bias = -0.0004; l.shadow.normalBias = 0.006; scene.add(l, l.target); return { l, home: l.position.clone() }; };
  // Lit from behind on both sides, as a ground at night lights a man seen from the boundary; a breath of light in front.
  const lamps = [lamp(-4.2, 4.6, -4.6, "#ffe2b2", 980), lamp(4.8, 4.4, -3.6, "#d6e4ff", 820), lamp(3.6, 3.8, 5.4, "#ffe9cc", f.front ?? 17)];
  const n = 900, dust = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 6, 5), new THREE.MeshStandardMaterial({ color: "#e9dcc2", roughness: 0.9, emissive: "#ffdca0", emissiveIntensity: 0.25 }), n); dust.frustumCulled = false; if (!f.empty) scene.add(dust);
  const meet = v([0.31, 0.34, 0.31]); const bits = Array.from({ length: n }, () => ({ d: new THREE.Vector3((0.2 + roll() ** 1.8 * 6.4), (roll() - 0.3) * (roll() + 0.4) * 4.2, (roll() - 0.45) * (roll() + 0.3) * 3.6), s: 0.00035 + roll() ** 7 * 0.0022, k: 5 + roll() * 16 }));
  const camera = new THREE.PerspectiveCamera(f.fov, aspect, 0.05, 260), o = new THREE.Object3D();
  const tower = new THREE.Vector3(Math.sin(Math.PI + facing + 0.03) * 92, 24.5, Math.cos(Math.PI + facing + 0.03) * 92);
  if (f.behind) { const [x, y, w, h, r] = f.behind.box, tall = 2 * Math.tan((f.fov * Math.PI) / 360) * 1.6, wide = tall * aspect; const card = box(w * wide, h * tall, 0.002, r * wide, new THREE.MeshBasicMaterial({ color: "#000" })); card.position.set((x + w / 2 - 0.5) * wide, (0.5 - y - h / 2) * tall, -1.6); camera.add(card); scene.add(camera); }
  return {
    scene, camera,
    pose: (t, [a, b]) => {
      if (f.behind) { const half = Math.tan((f.fov * Math.PI) / 360), [x, y] = f.behind.lamp; camera.position.set(...f.from); camera.lookAt(tower); camera.rotateY(Math.atan((x - 0.5) * 2 * half * aspect)); camera.rotateX(Math.atan((y - 0.5) * 2 * half)); camera.updateMatrixWorld(); lamps.forEach(({ l }) => (l.intensity = 0)); return; }
      man?.pose(t);
      if (t < 0) ball.position.set(meet.x + 0.05 - t * 27, meet.y + t * 1.5 + 0.06, meet.z + t * 0.6); else ball.position.set(meet.x + 0.05 + t * 25, meet.y + 0.06 + t * 17, meet.z + t * 11);
      ball.rotation.set(0.4 + t * 9, 0.3, t * (t < 0 ? -38 : 46));
      bits.forEach((p, i) => { const q = Math.max(0, t), g = (1 - Math.exp(-p.k * q)) / p.k; o.position.set(meet.x + 0.02 + p.d.x * g, meet.y + 0.05 + p.d.y * g - 1.2 * q * q, meet.z + p.d.z * g); o.scale.setScalar(t > 0 ? p.s : 0); o.updateMatrix(); dust.setMatrixAt(i, o.matrix); }); dust.instanceMatrix.needsUpdate = true;
      lamps.forEach(({ l, home }) => l.position.set(home.x + a * 0.22, home.y + b * 0.22, home.z));
      const drift = Math.max(0, t) * 0.5; camera.position.set(f.from[0] - drift * 0.4, f.from[1], f.from[2] - drift); camera.lookAt(f.to[0] + drift * 0.3, f.to[1] + drift * 0.55, f.to[2]); camera.updateMatrixWorld();
    },
    look: { focus: () => (f.empty ? 1.6 : camera.position.distanceTo(v([0.2, 1.1, 0.1]))), aperture: 0.02, exposure: () => 1.1, bloom: 0.13, shutter: 0.6, beams: { from: [facing + 0.03, facing - 0.95].map((a) => new THREE.Vector3(Math.sin(Math.PI + a) * 92, 24.5, Math.cos(Math.PI + a) * 92)), strength: f.behind ? 0.3 : f.empty ? 0.1 : 0.27, tint: HAZE } },
  };
};
