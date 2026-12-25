/// <reference lib="dom" />
import * as THREE from "three";

/**
 * A page of the app as light in the scene. The film's tone curve, exposure and lens falloff are undone
 * here, so that what comes out of the camera is the page's own colours and its text stays clean.
 */
const page = (map: THREE.Texture, exposure: number, size: [number, number], dim: number) => {
  map.colorSpace = THREE.NoColorSpace; map.anisotropy = 16; map.generateMipmaps = true; map.minFilter = THREE.LinearMipmapLinearFilter;
  return new THREE.ShaderMaterial({
    uniforms: { map: { value: map }, exposure: { value: exposure }, size: { value: new THREE.Vector2(...size) }, dim: { value: dim } },
    vertexShader: `varying vec2 v; void main(){ v = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }`,
    fragmentShader: `varying vec2 v; uniform sampler2D map; uniform float exposure, dim; uniform vec2 size;
      void main(){ vec3 y = pow(min(texture2D(map, v).rgb, vec3(.945)), vec3(2.2)) * dim;
        vec3 a = 2.51 - 2.43 * y, b = .03 - .59 * y, c = -.14 * y; vec3 x = (-b + sqrt(max(b * b - 4. * a * c, 0.))) / (2. * a);
        vec2 q = gl_FragCoord.xy / size - .5; gl_FragColor = vec4(x / exposure / (1. - dot(q, q) * .7), 1.); }`,
  });
};

const round = (w: number, h: number, r: number) => { const s = new THREE.Shape(), x = w / 2 - r, y = h / 2 - r; s.absarc(x, y, r, 0, Math.PI / 2); s.absarc(-x, y, r, Math.PI / 2, Math.PI); s.absarc(-x, -y, r, Math.PI, Math.PI * 1.5); s.absarc(x, -y, r, Math.PI * 1.5, Math.PI * 2); s.closePath(); return s; };

/** A flat rounded piece of a page: `cut` is left, top, right, bottom on a page 1080 wide. */
const piece = (w: number, h: number, r: number, cut: [number, number, number, number], tall: number) => {
  const g = new THREE.ShapeGeometry(round(w, h, r), 24), p = g.attributes.position, u = g.attributes.uv;
  for (let i = 0; i < p.count; i++) { const a = p.getX(i) / w + 0.5, b = p.getY(i) / h + 0.5; u.setXY(i, (cut[0] + (cut[2] - cut[0]) * a) / 1080, 1 - (cut[3] + (cut[1] - cut[3]) * b) / tall); }
  return g;
};

export type Look = { exposure: number; size: [number, number]; dim?: number };

/** The phone: a metal band, black glass, and the page. Its origin is its middle and it faces +z. */
export const makePhone = (map: THREE.Texture, width: number, look: Look): THREE.Group => {
  const g = new THREE.Group(), edge = width * 0.03, sw = width - edge * 2, sh = (sw * 2400) / 1080, h = sh + edge * 2, d = width * 0.1, r = width * 0.135;
  const band = new THREE.ExtrudeGeometry(round(width - d * 0.3, h - d * 0.3, r - d * 0.15), { depth: d * 0.7, bevelSize: d * 0.15, bevelThickness: d * 0.15, bevelSegments: 8, curveSegments: 40 }); band.translate(0, 0, -d * 0.85);
  const metal = new THREE.Mesh(band, new THREE.MeshPhysicalMaterial({ color: "#3a332a", metalness: 1, roughness: 0.3 })); g.add(metal);
  const glass = new THREE.Mesh(new THREE.ShapeGeometry(round(width * 0.985, h - width * 0.015, r * 0.95), 40), new THREE.MeshBasicMaterial({ color: "#000000" })); glass.position.z = width * 0.0012; g.add(glass);
  const screen = new THREE.Mesh(piece(sw, sh, r - edge, [0, 0, 1080, 2400], 2400), page(map, look.exposure, look.size, look.dim ?? 1)); screen.position.z = width * 0.0026; g.add(screen);
  for (const [y, l] of [[0.24, 0.13], [0.36, 0.21]]) { const b = new THREE.Mesh(new THREE.CapsuleGeometry(d * 0.16, l * width, 6, 12), metal.material); b.position.set(width / 2 + d * 0.02, y * h - width * 0.18, -d * 0.45); g.add(b); }
  g.userData = { width, height: h, sw, sh };
  return g;
};

/** A card lifted off a phone's page, still over where it came from, with its shadow on the page beneath. */
export const lift = (phone: THREE.Group, map: THREE.Texture, cut: [number, number, number, number], look: Look, o: { up: number; grow?: number; dx?: number; dy?: number; corner?: number; tilt?: [number, number, number] }) => {
  const { sw, sh } = phone.userData as { sw: number; sh: number }, k = sw / 1080, w = (cut[2] - cut[0]) * k, h = (cut[3] - cut[1]) * k, r = (o.corner ?? 58) * k;
  const at = new THREE.Vector3(((cut[0] + cut[2]) / 2 - 540) * k, sh / 2 - ((cut[1] + cut[3]) / 2) * k, 0);
  const shade = new THREE.Mesh(new THREE.PlaneGeometry(w * 1.5, h * 1.7), new THREE.ShaderMaterial({ transparent: true, depthWrite: false, uniforms: { b: { value: new THREE.Vector2((w * 1.5) / 2, (h * 1.7) / 2) }, e: { value: new THREE.Vector2(w / 2, h / 2) }, s: { value: h * 0.3 } }, vertexShader: `varying vec2 v; uniform vec2 b; void main(){ v = position.xy; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }`, fragmentShader: `varying vec2 v; uniform vec2 e; uniform float s; void main(){ vec2 q = abs(v) - e + s * .5; float d = length(max(q, 0.)) + min(max(q.x, q.y), 0.); gl_FragColor = vec4(0., 0., 0., .62 * (1. - smoothstep(-s * .5, s, d))); }` }));
  shade.position.copy(at).add(new THREE.Vector3((o.dx ?? 0) * 0.6, (o.dy ?? 0) * 0.6 - o.up * 0.25, sw * 0.006)); phone.add(shade);
  const card = new THREE.Group(), grow = o.grow ?? 1;
  const body = new THREE.Mesh(new THREE.ExtrudeGeometry(round(w, h, r), { depth: sw * 0.012, bevelEnabled: false, curveSegments: 24 }), new THREE.MeshPhysicalMaterial({ color: "#d9d4c8", roughness: 0.4 })); body.position.z = -sw * 0.0125; card.add(body);
  card.add(new THREE.Mesh(piece(w, h, r, cut, 2400), page(map, look.exposure, look.size, 1)));
  card.position.copy(at).add(new THREE.Vector3(o.dx ?? 0, o.dy ?? 0, o.up)); card.scale.setScalar(grow); card.rotation.set(...(o.tilt ?? [0, 0, 0])); phone.add(card);
  return card;
};
