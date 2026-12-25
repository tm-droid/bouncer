import * as THREE from "three";
import { dice, FilmCamera, HAZE, paint, Shot } from "./film";
import { makeStadium, studio } from "./props";

/** A bat standing on its toe, the maker's side towards +z: 0.86 m to the top of the handle. */
export const makeBat = (): THREE.Group => {
  const root = new THREE.Group(), bat = new THREE.Group(), roll = dice(3); bat.rotation.z = Math.PI; bat.position.y = 0.86; root.add(bat);
  const face = paint(512, 2048, (g, w, h) => { g.fillStyle = "#dcc498"; g.fillRect(0, 0, w, h); for (let i = 0; i < 9; i++) { g.strokeStyle = "rgba(132,86,38,.5)"; g.lineWidth = 3 + roll() * 2; const x = (i + 0.5 + (roll() - 0.5) * 0.4) * (w / 9); g.beginPath(); g.moveTo(x, 0); g.bezierCurveTo(x + 8, h * 0.3, x - 9, h * 0.7, x + 3, h); g.stroke(); } for (let i = 0; i < 500; i++) { g.strokeStyle = `rgba(110,72,32,${roll() * 0.14})`; g.beginPath(); const x = roll() * w, y = roll() * h; g.moveTo(x, y); g.lineTo(x + 2, y + 60 + roll() * 200); g.stroke(); }
    g.fillStyle = "#111114"; g.fillRect(w * 0.08, h * 0.12, w * 0.84, h * 0.36); g.save(); g.translate(w / 2, h * 0.3); g.rotate(Math.PI / 2); g.fillStyle = "#ffb63a"; g.font = "900 158px Nunito"; g.textAlign = "center"; g.textBaseline = "middle"; g.fillText("Bouncer", 0, 6); g.restore(); });
  const willow = new THREE.MeshPhysicalMaterial({ map: face, roughness: 0.48, clearcoat: 0.25 }); const W = 0.108, H = 0.56, n = 140, g = new THREE.BufferGeometry(), P: number[] = [], U: number[] = [], I: number[] = [], S = 64;
  for (let i = 0; i <= n; i++) { const q = i / n, y = 0.3 + q * H, sh = Math.min(1, 0.36 + Math.sqrt(q / 0.07) * 0.64), toe = q > 0.93 ? Math.sqrt(1 - ((q - 0.93) / 0.0705) ** 2) : 1, w = (W / 2) * (q < 0.07 ? sh : 1) * (0.55 + 0.45 * toe), swell = 0.018 + 0.026 * Math.exp(-(((q - 0.68) / 0.3) ** 2));
    for (let j = 0; j <= S; j++) { const a = (j / S) * Math.PI * 2, c = Math.cos(a), s = Math.sin(a), x = Math.sign(c) * Math.abs(c) ** 0.35 * w, z = s > 0 ? Math.abs(s) ** 0.4 * 0.014 : -(0.012 + swell * Math.max(0, 1 - (Math.abs(x) / (W / 2)) ** 1.6)) * Math.abs(s) ** 0.5; P.push(x, y, z); U.push(0.5 - (x / W) * 0.98, 1 - q); } }
  for (let i = 0; i < n; i++) for (let j = 0; j < S; j++) { const a = i * (S + 1) + j, b = a + S + 1; I.push(a, a + 1, b, b, a + 1, b + 1); }
  g.setAttribute("position", new THREE.Float32BufferAttribute(P, 3)); g.setAttribute("uv", new THREE.Float32BufferAttribute(U, 2)); g.setIndex(I); g.computeVertexNormals(); willow.side = THREE.DoubleSide; const blade = new THREE.Mesh(g, willow); blade.castShadow = blade.receiveShadow = true; bat.add(blade);
  const toe = new THREE.Mesh(new THREE.BoxGeometry(W * 0.6, 0.012, 0.034), new THREE.MeshStandardMaterial({ color: "#a98a5a", roughness: 0.6 })); toe.position.set(0, 0.3 + H - 0.006, -0.008); bat.add(toe);
  const grip = new THREE.Mesh(new THREE.CapsuleGeometry(0.0168, 0.3, 8, 32), new THREE.MeshStandardMaterial({ color: "#b98a3a", roughness: 0.75, bumpMap: paint(8, 256, (c, w, h) => { c.fillStyle = "#808080"; c.fillRect(0, 0, w, h); for (let y = 0; y < h; y += 8) { c.fillStyle = "#303030"; c.fillRect(0, y, w, 3); } }, false), bumpScale: 1.5 })); grip.position.y = 0.17; grip.castShadow = true; bat.add(grip);
  return root;
};

/** Which way the first tower of lamps stands. */
const FACING = 0.17;

/** The middle of the ground at night: the strip, the stands and the towers, with the light from behind. */
export const groundShot = (film: FilmCamera, aspect: number, front = 17): Shot => {
  const scene = new THREE.Scene(); scene.environment = studio(film.renderer); scene.environmentIntensity = 0.045; scene.add(makeStadium(Math.PI + FACING, 0.8));
  const roll = dice(19);
  const dirt = paint(2048, 2048, (c, w, h) => { c.fillStyle = "#5e4a31"; c.fillRect(0, 0, w, h); for (let i = 0; i < 24000; i++) { const k = roll(); c.fillStyle = k > 0.5 ? `rgba(150,122,84,${roll() * 0.3})` : `rgba(28,18,10,${roll() * 0.3})`; c.beginPath(); c.ellipse(roll() * w, roll() * h, 1 + roll() * 6, 1 + roll() * 3, roll() * 3, 0, 7); c.fill(); } });
  dirt.repeat.set(5, 5); const pitch = new THREE.Mesh(new THREE.PlaneGeometry(22, 3.2), new THREE.MeshStandardMaterial({ map: dirt, bumpMap: dirt, bumpScale: 2, roughness: 0.95 })); pitch.rotation.x = -Math.PI / 2; pitch.receiveShadow = true;
  const turf = new THREE.Mesh(new THREE.PlaneGeometry(140, 140), new THREE.MeshStandardMaterial({ color: "#12240c", roughness: 1 })); turf.rotation.x = -Math.PI / 2; turf.position.y = -0.004; turf.receiveShadow = true;
  const chalk = new THREE.Mesh(new THREE.PlaneGeometry(0.05, 3.4), new THREE.MeshStandardMaterial({ color: "#d8d5cc", roughness: 1 })); chalk.rotation.x = -Math.PI / 2; chalk.position.set(0.72, 0.002, 0); chalk.receiveShadow = true;
  scene.add(pitch, chalk, turf);
  const lamp = (x: number, y: number, z: number, c: string, k: number, wide = 0.42) => { const l = new THREE.SpotLight(c, k, 0, wide, 0.8, 2); l.position.set(x, y, z); l.target.position.set(0.1, 1, 0); l.castShadow = true; l.shadow.mapSize.set(2048, 2048); l.shadow.camera.near = 2; l.shadow.camera.far = 16; l.shadow.bias = -0.0004; l.shadow.normalBias = 0.006; scene.add(l, l.target); return { l, home: l.position.clone() }; };
  // From behind on both sides, as lamps on towers are; a breath of light in front.
  const lamps = [lamp(-4.2, 4.6, -4.6, "#ffe2b2", 980), lamp(4.8, 4.4, -3.6, "#d6e4ff", 820), lamp(3.6, 3.8, 5.4, "#ffe9cc", front)];
  const camera = new THREE.PerspectiveCamera(40, aspect, 0.05, 260);
  return {
    scene, camera,
    pose: (_t, [a, b]) => lamps.forEach(({ l, home }) => l.position.set(home.x + a * 0.22, home.y + b * 0.22, home.z)),
    look: { focus: () => 1.6, aperture: 0.02, exposure: () => 1, bloom: 0.045, shutter: 0.6, beams: { from: [], strength: 0.1, tint: HAZE } },
  };
};
