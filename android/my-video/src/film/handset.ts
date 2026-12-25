/// <reference lib="dom" />
import * as THREE from "three";

/** Lengths are in phone widths: the phone is 1 wide, its middle is the origin and it faces +z. */
export const PHONE = { width: 1, bezel: 0.021, corner: 0.152, depth: 0.108 };
const SCREEN = { w: 1 - PHONE.bezel * 2, h: ((1 - PHONE.bezel * 2) * 2400) / 1080 };
export const PHONE_H = SCREEN.h + PHONE.bezel * 2;
/** Where a point of the app's 1080 x 2400 page is on the phone. */
export const onPage = (x: number, y: number): [number, number, number] => [(x / 1080 - 0.5) * SCREEN.w, (0.5 - y / 2400) * SCREEN.h, 0];

const round = (w: number, h: number, r: number) => { const s = new THREE.Shape(), x = w / 2 - r, y = h / 2 - r; s.absarc(x, y, r, 0, Math.PI / 2); s.absarc(-x, y, r, Math.PI / 2, Math.PI); s.absarc(-x, -y, r, Math.PI, Math.PI * 1.5); s.absarc(x, -y, r, Math.PI * 1.5, Math.PI * 2); s.closePath(); return s; };

/** What the metal sees: a dark ground with its lamps behind the phone and one long soft light above. */
export const metalLight = (r: THREE.WebGLRenderer): THREE.Texture => {
  const s = new THREE.Scene(); s.background = new THREE.Color("#020203");
  const lamp = (yaw: number, pitch: number, w: number, h: number, c: string, k: number) => { const m = new THREE.Mesh(new THREE.PlaneGeometry(w, h), new THREE.MeshBasicMaterial({ color: new THREE.Color(c).multiplyScalar(k), side: THREE.DoubleSide })); m.position.set(Math.sin(yaw) * Math.cos(pitch) * 10, Math.sin(pitch) * 10, Math.cos(yaw) * Math.cos(pitch) * 10); m.lookAt(0, 0, 0); s.add(m); };
  lamp(Math.PI + 0.75, 0.35, 3.2, 7, "#ffdca6", 26); lamp(Math.PI - 0.95, 0.3, 2.2, 7, "#dfe8ff", 13); lamp(-1.75, 0.1, 1.2, 9, "#ffe6c0", 5); lamp(1.8, 0.15, 0.9, 9, "#e6ecff", 4); lamp(0, 1.35, 7, 2.2, "#fff0da", 5); lamp(0.5, -0.7, 5, 1, "#8a94aa", 0.5);
  const p = new THREE.PMREMGenerator(r), t = p.fromScene(s, 0.015).texture; p.dispose(); return t;
};

/**
 * The page under glass. The film's tone curve is undone for the page, so its colours and its text come out as the app
 * drew them; the glass over it mirrors the lamps on the far side of the ground, sharply, and bends at its rim.
 */
const glass = (page: THREE.Texture, second: THREE.Texture | null) => new THREE.ShaderMaterial({
  uniforms: { page: { value: page }, second: { value: second ?? page }, wipe: { value: -9 }, bright: { value: 1 }, sheen: { value: 1 }, soft: { value: 0 }, size: { value: new THREE.Vector2(1, 1) }, dirs: { value: [new THREE.Vector3(), new THREE.Vector3()] } },
  vertexShader: `varying vec2 p; varying vec3 at; varying mat3 turn; void main(){ p = position.xy; vec4 w = modelMatrix * vec4(position, 1.); at = w.xyz; turn = mat3(modelMatrix); gl_Position = projectionMatrix * viewMatrix * w; }`,
  fragmentShader: `precision highp float; varying vec2 p; varying vec3 at; varying mat3 turn; uniform sampler2D page, second; uniform float wipe, bright, sheen, soft; uniform vec2 size; uniform vec3 dirs[2];
    const vec2 H = vec2(${(0.5 - 0.0085).toFixed(5)}, ${(PHONE_H / 2 - 0.0085).toFixed(5)}), S = vec2(${(SCREEN.w / 2).toFixed(5)}, ${(SCREEN.h / 2).toFixed(5)});
    const float R = ${(PHONE.corner - 0.0085).toFixed(5)}, RS = ${(PHONE.corner - PHONE.bezel).toFixed(5)};
    float box(vec2 q, vec2 h, float r){ vec2 d = abs(q) - h + r; return length(max(d, 0.)) + min(max(d.x, d.y), 0.) - r; }
    // A bank of lamps, seen in the glass: rows of bulbs with a little bloom round them.
    float bank(vec3 r, vec3 d){ vec3 x = normalize(cross(vec3(0., 1., 0.), d)), y = cross(d, x); if (dot(r, d) < .2) return 0.; vec2 q = vec2(dot(r, x), dot(r, y)) / dot(r, d) / .021; vec2 e = abs(q) - vec2(3., 2.); float in_ = smoothstep(.5, -.5, max(e.x, e.y));
      vec2 c = fract(q) - .5; float bulbs = smoothstep(.40, .22, length(c)) * in_; float glow = exp(-dot(q / vec2(4.6, 3.4), q / vec2(4.6, 3.4))); return bulbs * .8 + glow * .22; }
    void main(){
      float d = box(p, H, R), s = box(p, S, RS); vec2 uv = p / (S * 2.) + .5;
      vec3 c = texture2D(page, uv, soft - .6).rgb; if (wipe > -5.) { float w = smoothstep(-.16, .16, (p.x * .55 + p.y) / 1.3 + wipe); c = mix(c, texture2D(second, uv, soft - .6).rgb, w); }
      c *= smoothstep(.0008, -.0008, s); float hole = length(p - vec2(0., S.y - .040)) ; c *= smoothstep(.0155, .0170, hole);
      vec3 y = pow(min(c, vec3(.955)), vec3(2.2)) * bright, a = 2.51 - 2.43 * y, b = .03 - .59 * y, k = -.14 * y; vec3 x = (-b + sqrt(max(b * b - 4. * a * k, 0.))) / (2. * a);
      vec2 q = gl_FragCoord.xy / size - .5; x /= 1. - dot(q, q) * .55;
      // The rim of the glass rolls away over its last millimetre.
      vec2 g = vec2(box(p + vec2(.001, 0.), H, R) - d, box(p + vec2(0., .001), H, R) - d) / .001; float roll = smoothstep(-.013, 0., d);
      vec3 n = normalize(turn * normalize(vec3(g * roll * roll * 1.5, 1.))), v = normalize(cameraPosition - at), r = reflect(-v, n); float f = .04 + .96 * pow(1. - clamp(dot(n, v), 0., .9999), 5.);
      vec3 m = bank(r, dirs[0]) * vec3(1., .88, .68) * 30. + bank(r, dirs[1]) * vec3(.82, .9, 1.) * 24.; float stands = exp(-(r.y - .10) * (r.y - .10) / .0081) * .35 * step(0., r.z);
      m += vec3(1., .85, .62) * stands + vec3(1., .9, .72) * roll * roll * .9;
      float lens = smoothstep(.0085, .006, hole); x += lens * vec3(.008, .010, .018);
      gl_FragColor = vec4(max(x + m * f * sheen, 0.), 1.); }`,
});

export type PhoneSet = { root: THREE.Group; glass: THREE.ShaderMaterial };

/** A phone with a brushed metal band, buttons, and glass over a page. `second` is another state of the same page, for a wipe. */
export const makePhone = (page: THREE.Texture, second: THREE.Texture | null, light: THREE.Texture): PhoneSet => {
  const root = new THREE.Group(), d = PHONE.depth, bevel = 0.021;
  const metal = new THREE.MeshPhysicalMaterial({ color: "#8f877b", metalness: 1, roughness: 0.27, envMap: light, envMapIntensity: 1, clearcoat: 0.25, clearcoatRoughness: 0.2 });
  const dull = new THREE.MeshPhysicalMaterial({ color: "#4b463f", metalness: 1, roughness: 0.5, envMap: light }), black = new THREE.MeshPhysicalMaterial({ color: "#050506", metalness: 0, roughness: 0.3, envMap: light });
  const band = new THREE.ExtrudeGeometry(round(1 - bevel * 2, PHONE_H - bevel * 2, PHONE.corner - bevel), { depth: d - bevel * 2, bevelSize: bevel, bevelThickness: bevel, bevelSegments: 12, curveSegments: 48 }); band.translate(0, 0, -d + bevel); root.add(new THREE.Mesh(band, metal));
  const back = new THREE.Mesh(new THREE.ShapeGeometry(round(0.965, PHONE_H - 0.035, PHONE.corner - 0.017), 40), black); back.rotation.y = Math.PI; back.position.z = -d - 0.0006; root.add(back);
  // Antenna breaks in the band.
  for (const y of [0.33, -0.33]) for (const x of [-1, 1]) { const m = new THREE.Mesh(new THREE.BoxGeometry(0.0016, 0.0085, d * 0.72), dull); m.position.set(x * 0.5, y * PHONE_H, -d / 2); root.add(m); }
  for (const [y, l] of [[0.62, 0.115], [0.36, 0.21]]) { const g = new THREE.ExtrudeGeometry(round(0.034, l, 0.017), { depth: 0.006, bevelSize: 0.003, bevelThickness: 0.004, bevelSegments: 4, curveSegments: 16 }), b = new THREE.Mesh(g, metal); b.rotation.y = Math.PI / 2; b.position.set(0.4985, y, -d / 2); root.add(b); }
  const front = glass(page, second), face = new THREE.Mesh(new THREE.ShapeGeometry(round(1 - 0.017, PHONE_H - 0.017, PHONE.corner - 0.0085), 48), front); face.position.z = 0.0012; root.add(face);
  return { root, glass: front };
};
