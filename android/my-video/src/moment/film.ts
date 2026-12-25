/// <reference lib="dom" />
/// <reference lib="es2019" />
import * as THREE from "three";
import { GRADE } from "../film/look";

/**
 * A film camera for a three.js scene. Every frame is many exposures averaged: the shutter stays open while
 * things move (motion blur), each exposure looks through a different point of the lens (depth of field) and
 * the lamps shift a little (soft shadows). Light is summed before it is turned into picture, as on film.
 */
export type Shot = {
  scene: THREE.Scene;
  camera: THREE.PerspectiveCamera;
  /** Puts everything where it is at `t` seconds, lamps moved within their own size by `jitter` (-1 to 1). */
  pose: (t: number, jitter: [number, number]) => void;
  look: { focus: (t: number) => number; aperture: number; exposure: (t: number) => number; bloom: number; shutter: number; beams?: { from: THREE.Vector3[]; strength: number; tint: string } };
};

/** The one colour of the air, in every shot. */
export const HAZE = "#ffd09a";

const QUAD = `varying vec2 v; void main(){ v = uv; gl_Position = vec4(position.xy, 0., 1.); }`;
const DEVELOP = `
precision highp float; varying vec2 v; uniform sampler2D film; uniform sampler2D glow; uniform float exposure, bloom, seed, black; uniform vec2 size; uniform vec3 lampA, lampB, tint; uniform float beams;
${GRADE}
vec3 aces(vec3 x){ return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.); }
float hash(vec2 p){ vec3 q = fract(vec3(p.xyx) * .1031 + seed * .1); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
// Beams in the haze: what each lamp sends past whatever stands in front of it.
vec3 shafts(vec3 lamp){
  if (lamp.z <= 0.) return vec3(0.);
  vec2 way = (lamp.xy - v) / 110.; vec2 p = v + way * hash(gl_FragCoord.xy); float fade = 1.; vec3 s = vec3(0.);
  for (int i = 0; i < 110; i++) { vec3 k = textureLod(glow, p, 3.).rgb; float l = max(k.r, max(k.g, k.b)); s += k * smoothstep(1.2, 5., l) * fade; fade *= .982; p += way; }
  return min(s / 110., vec3(4.));
}
void main(){
  vec3 c = texture2D(film, v).rgb;
  vec3 g = vec3(0.); float w = 0.;
  for (int i = 2; i < 8; i++) { float k = 1. / (1. + .35 * float(i)); vec2 px = pow(2., float(i)) / size; vec3 s = vec3(0.);
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) s += textureLod(glow, v + vec2(x, y) * px * .75, float(i)).rgb * (x == 0 ? 2. : 1.) * (y == 0 ? 2. : 1.);
    g += k * s / 16.; w += k; }
  c = mix(c, g / w, bloom);
  if (beams > 0.) c += (shafts(lampA) + shafts(lampB)) * tint * beams;
  c *= exposure;
  vec2 q = v - .5; c *= 1. - dot(q, q) * .7;
  // The darks lose their colour before they lose their light, as they do on film.
  float l = dot(c, vec3(.2126, .7152, .0722)); c = mix(vec3(l) * vec3(1.03, 1., .96), c, smoothstep(-.02, .06, l));
  c = grade(pow(aces(c), vec3(1. / 2.2)), 1., .06); // an app screen is often in this picture, and its black is neutral
  c += (hash(gl_FragCoord.xy) + hash(gl_FragCoord.xy + 91.) - 1.) * .022 * (1. - .6 * c);
  gl_FragColor = vec4(max(c, vec3(0.)) * (1. - black) + black * vec3(0.), 1.);
}`;

export class FilmCamera {
  readonly renderer: THREE.WebGLRenderer;
  private one: THREE.WebGLRenderTarget;
  private sum: THREE.WebGLRenderTarget;
  private quad = new THREE.Mesh(new THREE.PlaneGeometry(2, 2));
  private stage = new THREE.Scene();
  private flat = new THREE.OrthographicCamera(-1, 1, 1, -1, 0, 1);
  private add: THREE.ShaderMaterial;
  private develop: THREE.ShaderMaterial;

  constructor(canvas: HTMLCanvasElement, private w: number, private h: number) {
    this.renderer = new THREE.WebGLRenderer({ canvas, antialias: false, preserveDrawingBuffer: true, powerPreference: "high-performance" });
    this.renderer.setSize(w, h, false);
    this.renderer.shadowMap.enabled = true;
    this.renderer.shadowMap.type = THREE.PCFShadowMap;
    this.renderer.toneMapping = THREE.NoToneMapping;
    this.renderer.autoClear = false;
    const opt = { type: THREE.HalfFloatType, format: THREE.RGBAFormat, minFilter: THREE.LinearFilter, magFilter: THREE.LinearFilter } as const;
    this.one = new THREE.WebGLRenderTarget(w, h, { ...opt, depthBuffer: true });
    this.sum = new THREE.WebGLRenderTarget(w, h, { ...opt, type: THREE.FloatType, depthBuffer: false, generateMipmaps: true, minFilter: THREE.LinearMipmapLinearFilter });
    this.add = new THREE.ShaderMaterial({ vertexShader: QUAD, fragmentShader: `varying vec2 v; uniform sampler2D one; uniform float k; void main(){ gl_FragColor = vec4(min(texture2D(one, v).rgb, vec3(60.)) * k, k); }`, uniforms: { one: { value: this.one.texture }, k: { value: 1 } }, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneFactor, depthTest: false, depthWrite: false, transparent: true });
    this.develop = new THREE.ShaderMaterial({ vertexShader: QUAD, fragmentShader: DEVELOP, glslVersion: null, uniforms: { film: { value: this.sum.texture }, glow: { value: this.sum.texture }, exposure: { value: 1 }, bloom: { value: 0.1 }, seed: { value: 0 }, black: { value: 0 }, size: { value: new THREE.Vector2(w, h) }, lampA: { value: new THREE.Vector3() }, lampB: { value: new THREE.Vector3() }, tint: { value: new THREE.Color() }, beams: { value: 0 } }, depthTest: false, depthWrite: false });
    this.stage.add(this.quad);
  }

  /** Exposes one frame. `clock` turns seconds on screen into seconds in the scene, so time itself can slow. */
  expose(shot: Shot, at: number, clock: (s: number) => number, fps: number, exposures: number) {
    const { renderer: r } = this;
    const { camera, look } = shot;
    r.setRenderTarget(this.sum); r.setClearColor(0, 1); r.clear();
    const home = camera.position.clone();
    for (let i = 0; i < exposures; i++) {
      // Sequences that cover the shutter, the lens and the pixel evenly without repeating a pattern.
      // The lens is a sunflower: no arms and no gaps, so a light out of focus is an even disc. Time runs in another order.
      const a = (i * 0.7548776662 + 0.5) % 1, b = (i * 0.5698402909) % 1, c = (i * 0.3247179572 + 0.5) % 1, d = (i + 0.5) / exposures;
      const t = clock(at + ((a - 0.5) * look.shutter) / fps);
      shot.pose(t, [b * 2 - 1, c * 2 - 1]);
      camera.updateMatrixWorld();
      const now = camera.position.clone(), focus = look.focus(t);
      const rad = Math.sqrt(d) * look.aperture, ang = i * 2.399963;
      const right = new THREE.Vector3().setFromMatrixColumn(camera.matrixWorld, 0), up = new THREE.Vector3().setFromMatrixColumn(camera.matrixWorld, 1);
      const dx = Math.cos(ang) * rad, dy = Math.sin(ang) * rad;
      camera.position.addScaledVector(right, dx).addScaledVector(up, dy);
      camera.updateProjectionMatrix();
      // Slide the frustum so that everything at the focus distance stays put.
      const half = Math.tan((camera.fov * Math.PI) / 360) * focus;
      camera.projectionMatrix.elements[8] += -dx / (half * camera.aspect) + ((b - 0.5) * 2) / this.w;
      camera.projectionMatrix.elements[9] += -dy / half + ((c - 0.5) * 2) / this.h;
      camera.projectionMatrixInverse.copy(camera.projectionMatrix).invert();
      camera.updateMatrixWorld();
      r.setRenderTarget(this.one); r.setClearColor(0, 1); r.clear();
      r.render(shot.scene, camera);
      camera.position.copy(now);
      this.pass(this.add, this.sum, { k: 1 / exposures });
    }
    camera.position.copy(home);
    const t = clock(at), u = this.develop.uniforms;
    if (look.beams) {
      shot.pose(t, [0, 0]); camera.updateProjectionMatrix(); camera.updateMatrixWorld();
      [u.lampA, u.lampB].forEach((lamp, i) => { const at3 = look.beams!.from[i]; if (!at3) { lamp.value.set(0, 0, 0); return; } const q = at3.clone().project(camera); lamp.value.set(q.x / 2 + 0.5, q.y / 2 + 0.5, q.z < 1 ? 1 : 0); });
      u.tint.value.set(look.beams.tint);
    }
    u.beams.value = look.beams?.strength ?? 0;
    this.pass(this.develop, null, { exposure: look.exposure(at), bloom: look.bloom, seed: (at * 91.7) % 10 });
    (r.getContext() as WebGL2RenderingContext).finish();
  }

  private pass(m: THREE.ShaderMaterial, to: THREE.WebGLRenderTarget | null, values: Record<string, number>) {
    for (const [k, v] of Object.entries(values)) m.uniforms[k].value = v;
    this.quad.material = m;
    this.renderer.setRenderTarget(to);
    this.renderer.render(this.stage, this.flat);
  }
}

/** Repeatable randomness: every machine films the same grass. */
export const dice = (seed: number) => () => {
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};

export const paint = (w: number, h: number, draw: (g: CanvasRenderingContext2D, w: number, h: number) => void, color = true): THREE.CanvasTexture => {
  const c = document.createElement("canvas"); c.width = w; c.height = h;
  draw(c.getContext("2d")!, w, h);
  const t = new THREE.CanvasTexture(c);
  t.wrapS = t.wrapT = THREE.RepeatWrapping; t.anisotropy = 8;
  if (color) t.colorSpace = THREE.SRGBColorSpace;
  return t;
};
