/// <reference lib="dom" />
import React, { useLayoutEffect, useRef, useState } from "react";
import { AbsoluteFill, continueRender, delayRender, Freeze, OffthreadVideo, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import * as THREE from "three";
import { dice } from "../moment/film";
import { makePhone, metalLight, PhoneSet } from "./handset";
import { GRADE } from "./look";

type P = [number, number, number];
export type Lamp = { yaw: number; pitch: number; power: number };
/** Everything about one instant of a shot. The ground is so far off that only the way the camera points moves it. */
export type Take = {
  phone: { at: P; turn: P };
  eye: P; to: P; fov: number; roll?: number;
  /** What is sharp, and how far the lens is open, in phone widths. */
  focus: P; aperture: number;
  /** Which part of the crowd is behind, as a turn round the ground. */
  block?: number;
  /** How many more exposures than usual, where much of the picture is out of focus. */
  slow?: number;
  /** Lamps behind, up to three; beams come from the first two. */
  lamps: Lamp[]; beams: number; crowd: number; metal: number;
  /** The two banks mirrored in the glass, as directions. */
  mirror: [[number, number], [number, number]]; sheen?: number;
  screen?: number; flashes?: number;
};
export type ShotOf = (t: number) => Take;

const QUAD = `varying vec2 v; void main(){ v = uv; gl_Position = vec4(position.xy, 0., 1.); }`;

/** Lights out of focus: each is one round disc, drawn whole, so there is no pattern in it. */
const LIGHTS = {
  vertexShader: `attribute vec3 dir; attribute vec3 tint; attribute vec3 kind; uniform float disc, aspect, tiny, crowd, flashes, now, block; uniform vec3 lamps; varying vec2 q; varying vec3 c; varying vec2 cut; varying float soft, id;
    void main(){ id = kind.y < -.5 ? kind.z : -1.; vec3 to = dir; if (kind.y < -.5) to.xz = mat2(cos(block), sin(block), -sin(block), cos(block)) * to.xz; vec4 p = projectionMatrix * vec4(mat3(viewMatrix) * to, 1.); if (p.w <= 0.) { gl_Position = vec4(2., 2., 2., 1.); return; } vec2 at = p.xy / p.w; float own = kind.x * projectionMatrix[1][1]; float open = kind.y < -.5 ? disc : disc * .56; float r = sqrt(open * open + own * own + tiny * tiny);
      float pop = kind.y < -.5 ? pow(max(0., 1. - abs(fract(now * .37 + kind.z) - .5) * 60.), 2.) * flashes * 26. : 0.;
      float k = kind.y < -.5 ? crowd * (.82 + .18 * sin(now * 1.7 + kind.z * 40.)) + pop : (kind.y < .5 ? lamps.x : kind.y < 1.5 ? lamps.y : lamps.z);
      c = tint * k * pow(own / r, 1.25); q = position.xy; soft = clamp(tiny * 1.6 / r, .02, .9); cut = at * vec2(aspect, 1.) * .20; gl_Position = vec4(at + position.xy * vec2(r / aspect, r) * 1.02, 0., 1.); }`,
  fragmentShader: `varying vec2 q; varying vec3 c; varying vec2 cut; varying float soft, id; void main(){ float d = length(q * 1.02), a = smoothstep(1., 1. - soft, d); float e = length(q * 1.02 + cut); a *= smoothstep(1.06, 1.06 - soft - .03, e); a *= .86 + .24 * smoothstep(.6, 1., d);
    // Heads and shoulders in the row in front shade the edge of a few of them.
    if (id > .7) { float turn = id * 91.; a *= smoothstep(-.6, .5, dot(q, vec2(cos(turn), abs(sin(turn)))) + fract(id * 17.) * 1.5 - .25); } gl_FragColor = vec4(c * a, 1.); }`,
};

const DEVELOP = `precision highp float; varying vec2 v; uniform sampler2D ground, phone, bright; uniform vec2 size; uniform vec4 lamp[2]; uniform vec3 power; uniform float beams, seed, aspect;
  vec3 aces(vec3 x){ return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.); }
  ${GRADE}
  float hash(vec2 p){ vec3 q = fract(vec3(p.xyx) * .1031 + seed); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
  float open(vec2 p){ return clamp(1. - texture2D(phone, p).a, 0., 1.); }
  // Light in the air: how much of a lamp can be seen from here, past the phone.
  float shaft(vec4 l){ if (l.z <= 0.) return 0.; vec2 way = l.xy - v; vec2 w = way * vec2(aspect, 1.); float far = length(w), s = 0., n = hash(gl_FragCoord.xy); for (int i = 0; i < 48; i++) s += open(v + way * (float(i) + n) / 48.); s /= 48.;
    float a = atan(w.y, w.x), streak = .22 + .78 * pow(.5 + .5 * sin(a * 5. + 1.3 + l.w) * sin(a * 11. + l.w * 2.), 2.2) ; return pow(s, 2.2) * streak * (.004 / (.03 + far * far) + .088 * exp(-far * 2.3)); }
  void main(){
    vec4 p = texture2D(phone, v); p.a = min(p.a, 1.); vec3 g = texture2D(ground, v).rgb;
    vec3 warm = vec3(1., .80, .56); vec3 air = (warm * shaft(lamp[0]) * power.x + mix(warm, vec3(.8, .9, 1.), .35) * shaft(lamp[1]) * power.y) * beams;
    vec3 c = g * (1. - p.a) + p.rgb + air * (1. - p.a * .965);
    // Halation: bright light soaks into the film and comes back wide and warm.
    vec3 h = vec3(0.); float w = 0.; for (int i = 2; i < 8; i++) { float k = 1. / (1. + .3 * float(i)); vec2 px = pow(2., float(i)) / size; for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) h += k * textureLod(bright, v + vec2(x, y) * px * .8, float(i)).rgb * (x == 0 ? 2. : 1.) * (y == 0 ? 2. : 1.) / 16.; w += k; }
    c += h / w * vec3(.20, .155, .11);
    vec2 q = v - .5; c *= 1. - dot(q, q) * .55;
    // The darks lose their colour before they lose their light, as they do on film.
    float l = dot(c, vec3(.2126, .7152, .0722)); c = mix(vec3(l) * vec3(1.02, 1., .97), c, mix(smoothstep(-.012, .03, l), 1., p.a));
    c = grade(pow(aces(c), vec3(1. / 2.2)), 1. - .25 * p.a, .35); c += (hash(gl_FragCoord.xy + 7.) + hash(gl_FragCoord.xy + 91.) - 1.) * .021 * (1. - .75 * p.a);
    gl_FragColor = vec4(max(c, 0.), 1.); }`;

const aim = (yaw: number, pitch: number) => new THREE.Vector3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch));

/** The stage: a phone hanging in the middle of a ground at night, filmed through a long lens. */
class Set {
  private r: THREE.WebGLRenderer; private flat = new THREE.OrthographicCamera(-1, 1, 1, -1, 0, 1); private quad = new THREE.Mesh(new THREE.PlaneGeometry(2, 2)); private bare = new THREE.Scene();
  private ground: THREE.WebGLRenderTarget; private one: THREE.WebGLRenderTarget; private sum: THREE.WebGLRenderTarget; private bright: THREE.WebGLRenderTarget;
  private sky = new THREE.Scene(); private lights: THREE.ShaderMaterial; private haze: THREE.ShaderMaterial; private lampDirs: THREE.InstancedBufferAttribute;
  private stage = new THREE.Scene(); private phone: PhoneSet; private camera: THREE.PerspectiveCamera; private add: THREE.ShaderMaterial; private pick: THREE.ShaderMaterial; private develop: THREE.ShaderMaterial;
  constructor(canvas: HTMLCanvasElement, private w: number, private h: number, readonly page: THREE.Texture) {
    const r = (this.r = new THREE.WebGLRenderer({ canvas, antialias: false, preserveDrawingBuffer: true, powerPreference: "high-performance" })); r.setSize(w, h, false); r.toneMapping = THREE.NoToneMapping; r.autoClear = false;
    const half = { type: THREE.HalfFloatType, format: THREE.RGBAFormat, minFilter: THREE.LinearFilter, magFilter: THREE.LinearFilter } as const, deep = { ...half, generateMipmaps: true, minFilter: THREE.LinearMipmapLinearFilter } as const;
    this.ground = new THREE.WebGLRenderTarget(w, h, { ...half, depthBuffer: false }); this.one = new THREE.WebGLRenderTarget(w, h, { ...half, depthBuffer: true, samples: 0 }); this.sum = new THREE.WebGLRenderTarget(w, h, { ...half, type: THREE.FloatType, depthBuffer: false }); this.bright = new THREE.WebGLRenderTarget(w >> 1, h >> 1, { ...deep, depthBuffer: false });
    this.camera = new THREE.PerspectiveCamera(26, w / h, 0.02, 60); this.bare.add(this.quad);
    // Two tiers of phones and lamps in the crowd, gangways between the blocks, and a rail of light along the front of each tier.
    const roll = dice(77), dir: number[] = [], tint: number[] = [], kind: number[] = [];
    for (let b = 0; b < 3; b++) for (let i = 0; i < 24; i++) { dir.push(0, 0, -1); tint.push(1, 0.86, 0.62); kind.push(0.0046, b, 0); }
    let n = 0; while (n < 2600) { const yaw = (roll() - 0.5) * 2.3, tier = roll() > 0.45 ? 1 : 0, u = roll(), pitch = tier ? 0.062 + u * 0.075 : -0.028 + u * 0.05, gang = Math.abs(((yaw * 9 + (tier ? 0.5 : 0)) % 1 + 1) % 1 - 0.5); if (gang < 0.045) continue; n++;
      const d = aim(yaw, pitch), k = roll() ** 9 * 2.6 + 0.02, warm = roll() > 0.52; dir.push(d.x, d.y, d.z); tint.push(...(warm ? [k, k * 0.70, k * 0.36] : [k * 0.74, k * 0.86, k])); kind.push(0.0021, -1, roll()); }
    const g = new THREE.InstancedBufferGeometry(); g.setIndex([0, 1, 2, 0, 2, 3]); g.setAttribute("position", new THREE.Float32BufferAttribute([-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0], 3)); this.lampDirs = new THREE.InstancedBufferAttribute(new Float32Array(dir), 3); g.setAttribute("dir", this.lampDirs); g.setAttribute("tint", new THREE.InstancedBufferAttribute(new Float32Array(tint), 3)); g.setAttribute("kind", new THREE.InstancedBufferAttribute(new Float32Array(kind), 3)); g.instanceCount = dir.length / 3;
    const plain = { depthTest: false, depthWrite: false }, plus = { ...plain, transparent: true, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneFactor } as const;
    this.lights = new THREE.ShaderMaterial({ ...LIGHTS, ...plus, uniforms: { disc: { value: 0 }, aspect: { value: w / h }, tiny: { value: 1.6 / h }, crowd: { value: 1 }, flashes: { value: 0 }, now: { value: 0 }, block: { value: 0 }, lamps: { value: new THREE.Vector3() } } });
    this.haze = new THREE.ShaderMaterial({ ...plain, uniforms: { inv: { value: new THREE.Matrix4() }, lamp: { value: [0, 1, 2].map(() => new THREE.Vector4()) }, crowd: { value: 1 }, soft: { value: 0 } }, vertexShader: `varying vec3 d; uniform mat4 inv; void main(){ vec4 p = inv * vec4(position.xy, .5, 1.); d = p.xyz / p.w; gl_Position = vec4(position.xy, 0., 1.); }`,
      fragmentShader: `precision highp float; varying vec3 d; uniform vec4 lamp[3]; uniform float crowd, soft; void main(){ vec3 r = normalize(d); vec3 c = vec3(.0007, .0007, .0009); float e = .008 + soft;
        // The stands as a faint mass, the rails, and the grass falling away below them.
        c += vec3(.0042, .0034, .0028) * crowd * (smoothstep(-.03 - e, -.02 + e, r.y) - smoothstep(.13 - e, .15 + e, r.y)); for (int i = 0; i < 2; i++) { float y = i == 0 ? -.037 : .050; float s = .0022 + soft * .8; c += vec3(1., .62, .20) * crowd * .055 * (.0022 / s) * exp(-(r.y - y) * (r.y - y) / (s * s)) * 1.8; }
        c += vec3(.0012, .0019, .0009) * smoothstep(-.03, -.09, r.y) * exp((r.y + .06) * 7.) * crowd;
        for (int i = 0; i < 3; i++) { float a = acos(clamp(dot(r, lamp[i].xyz), -1., 1.)); c += vec3(1., .78, .52) * lamp[i].w * (.024 * exp(-a * 11.) + .0060 / (.03 + a * a * 14.)); } gl_FragColor = vec4(c, 1.); }` });
    const lights = new THREE.Mesh(g, this.lights); lights.frustumCulled = false; lights.renderOrder = 2; const haze = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), this.haze); haze.frustumCulled = false; haze.renderOrder = 1; this.sky.add(haze, lights);
    this.phone = makePhone(page, metalLight(r)); this.phone.glass.uniforms.size.value.set(w, h); this.stage.add(this.phone.root);
    this.add = new THREE.ShaderMaterial({ ...plus, vertexShader: QUAD, fragmentShader: `varying vec2 v; uniform sampler2D one; uniform float k; void main(){ vec4 c = texture2D(one, v); gl_FragColor = vec4(clamp(c.rgb, 0., 24.), c.a) * k; }`, uniforms: { one: { value: this.one.texture }, k: { value: 1 } } });
    this.pick = new THREE.ShaderMaterial({ ...plain, vertexShader: QUAD, fragmentShader: `varying vec2 v; uniform sampler2D a, b; void main(){ vec4 p = texture2D(b, v); vec3 c = texture2D(a, v).rgb * (1. - p.a) + p.rgb * .35; float l = max(c.r, max(c.g, c.b)); gl_FragColor = vec4(min(c, vec3(14.)) * smoothstep(.5, 2.2, l), 1.); }`, uniforms: { a: { value: this.ground.texture }, b: { value: this.sum.texture } } });
    this.develop = new THREE.ShaderMaterial({ ...plain, vertexShader: QUAD, fragmentShader: DEVELOP, uniforms: { ground: { value: this.ground.texture }, phone: { value: this.sum.texture }, bright: { value: this.bright.texture }, size: { value: new THREE.Vector2(w, h) }, lamp: { value: [new THREE.Vector4(), new THREE.Vector4()] }, power: { value: new THREE.Vector3() }, beams: { value: 0 }, seed: { value: 0 }, aspect: { value: w / h } } });
  }
  private stand(k: Take) { const c = this.camera; c.fov = k.fov; c.position.set(...k.eye); c.up.set(Math.sin(k.roll ?? 0), Math.cos(k.roll ?? 0), 0); c.lookAt(...k.to); c.updateProjectionMatrix(); c.updateMatrixWorld(); this.phone.root.position.set(...k.phone.at); this.phone.root.rotation.set(...k.phone.turn); this.phone.root.updateMatrixWorld(); }
  private pass(m: THREE.ShaderMaterial, to: THREE.WebGLRenderTarget | null) { this.quad.material = m; this.r.setRenderTarget(to); this.r.render(this.bare, this.flat); }
  /** How far the page slides across the picture while the shutter is open, in pixels: more of it wants more exposures. */
  private moved(shot: ShotOf, at: number, fps: number) {
    const [a, b] = [-0.25, 0.25].map((d) => { this.stand(shot(at + d / fps)); return [[-0.4, 0.95], [0.4, 0.95], [0, 0]].map(([x, y]) => new THREE.Vector3(x, y, 0).applyMatrix4(this.phone.root.matrixWorld).project(this.camera)); });
    this.stand(shot(at)); return Math.max(...a.map((p, i) => Math.hypot(((p.x - b[i].x) * this.w) / 2, ((p.y - b[i].y) * this.h) / 2)));
  }
  expose(shot: ShotOf, at: number, fps: number, few: number) {
    const { r, camera: c } = this, k = shot(at); this.stand(k);
    const away = (() => { const f = new THREE.Vector3(...k.focus).distanceTo(this.camera.position), d = this.phone.root.position.distanceTo(this.camera.position); return (k.aperture * Math.abs(d - f)) / f; })(), moved = this.moved(shot, at, fps), exposures = Math.min(few * 16, Math.round(few * (k.slow ?? 1) * (1 + Math.min(9, away * 220 + moved / 4))));
    const depth = (q: Take) => new THREE.Vector3(...q.focus).sub(c.position).dot(new THREE.Vector3(0, 0, -1).applyQuaternion(c.quaternion));
    // The ground: lamps and crowd, each a disc as wide as the lens makes it at this focus.
    const L = this.lights.uniforms, tan = Math.tan((k.fov * Math.PI) / 360), disc = k.aperture / (tan * depth(k)), lamps = [0, 1, 2].map((i) => k.lamps[i] ?? { yaw: 3, pitch: 0, power: 0 });
    lamps.forEach((l, b) => { const m = new THREE.Matrix4().lookAt(new THREE.Vector3(), aim(l.yaw, l.pitch), new THREE.Vector3(0, 1, 0)), x = new THREE.Vector3().setFromMatrixColumn(m, 0), y = new THREE.Vector3().setFromMatrixColumn(m, 1), f = aim(l.yaw, l.pitch); for (let i = 0; i < 24; i++) { const q = f.clone().addScaledVector(x, ((i % 6) - 2.5) * 0.0105).addScaledVector(y, (Math.floor(i / 6) - 1.5) * 0.0105); this.lampDirs.setXYZ(b * 24 + i, q.x, q.y, q.z); } this.haze.uniforms.lamp.value[b].set(f.x, f.y, f.z, l.power); }); this.lampDirs.needsUpdate = true;
    L.disc.value = disc; L.crowd.value = k.crowd; L.flashes.value = k.flashes ?? 0; L.now.value = at; L.block.value = k.block ?? 0; L.lamps.value.set(...(lamps.map((l) => l.power * 46) as P)); this.haze.uniforms.crowd.value = k.crowd; this.haze.uniforms.soft.value = disc * tan;
    const spin = new THREE.Matrix4().extractRotation(c.matrixWorld); this.haze.uniforms.inv.value.copy(spin).multiply(c.projectionMatrixInverse);
    r.setRenderTarget(this.ground); r.setClearColor(0, 1); r.clear(); r.render(this.sky, c);
    this.develop.uniforms.lamp.value.forEach((v: THREE.Vector4, i: number) => { const way = aim(lamps[i].yaw, lamps[i].pitch), ahead = way.dot(new THREE.Vector3(0, 0, -1).applyQuaternion(c.quaternion)) > 0.1, p = way.multiplyScalar(1000).add(c.position).project(c); v.set(p.x / 2 + 0.5, p.y / 2 + 0.5, ahead ? 1 : 0, i * 2.1); }); this.develop.uniforms.power.value.set(lamps[0].power, lamps[1].power, 0);
    // The phone: many exposures through the lens while the shutter is open.
    r.setRenderTarget(this.sum); r.setClearColor(0, 0); r.clear(); const u = this.phone.glass.uniforms;
    for (let i = 0; i < exposures; i++) {
      const q = shot(at + shutter(spread(i)) / fps); this.stand(q); const focus = depth(q), rad = Math.sqrt((i + 0.5) / exposures) * q.aperture, a = i * 2.399963, dx = Math.cos(a) * rad, dy = Math.sin(a) * rad, jx = (i * 0.5698402909) % 1, jy = (i * 0.3247179572 + 0.5) % 1;
      u.soft.value = Math.max(0, Math.log2(Math.max(1e-4, (q.aperture * Math.abs(c.position.distanceTo(this.phone.root.position) - focus)) / focus / Math.sqrt(exposures)) * 1080 * 2.6)); u.bright.value = q.screen ?? 1; u.sheen.value = q.sheen ?? 1; q.mirror.forEach(([y, p], n) => u.dirs.value[n].set(Math.sin(y) * Math.cos(p), Math.sin(p), Math.cos(y) * Math.cos(p)));
      this.phone.root.traverse((o) => { const m = (o as THREE.Mesh).material as THREE.MeshPhysicalMaterial; if (m?.envMap) m.envMapIntensity = q.metal; });
      const right = new THREE.Vector3().setFromMatrixColumn(c.matrixWorld, 0), up = new THREE.Vector3().setFromMatrixColumn(c.matrixWorld, 1); c.position.addScaledVector(right, dx).addScaledVector(up, dy); c.updateMatrixWorld();
      const half = Math.tan((c.fov * Math.PI) / 360) * focus; c.projectionMatrix.elements[8] += -dx / (half * c.aspect) + ((jx - 0.5) * 2) / this.w; c.projectionMatrix.elements[9] += -dy / half + ((jy - 0.5) * 2) / this.h; c.projectionMatrixInverse.copy(c.projectionMatrix).invert();
      r.setRenderTarget(this.one); r.setClearColor(0, 0); r.clear(); r.render(this.stage, c); this.add.uniforms.k.value = 1 / exposures; this.pass(this.add, this.sum);
    }
    this.pass(this.pick, this.bright); this.develop.uniforms.beams.value = k.beams; this.develop.uniforms.seed.value = (at * 7.13) % 1; this.pass(this.develop, null); (r.getContext() as WebGL2RenderingContext).finish();
  }
  dispose() { [this.ground, this.one, this.sum, this.bright].forEach((t) => t.dispose()); this.r.dispose(); this.r.forceContextLoss(); }
}

/** Halves, then quarters, then eighths: however many are taken, they cover the open shutter evenly, so nothing bunches up. */
const spread = (i: number) => { let v = 0.5 ** 8, half = 0.5; for (let n = i; n > 0; n >>= 1, half /= 2) v += (n & 1) * half; return v; };
/** The shutter opens and closes softly over one frame: a hard one leaves two edges on small text, which reads as double. */
const shutter = (u: number) => (u < 0.5 ? Math.sqrt(u / 2) - 0.5 : 0.5 - Math.sqrt((1 - u) / 2));

const asPage = (t: THREE.Texture) => { t.colorSpace = THREE.NoColorSpace; t.anisotropy = 16; t.generateMipmaps = true; t.minFilter = THREE.LinearMipmapLinearFilter; t.magFilter = THREE.LinearFilter; return t; };

/** The page shown: a recording of the app from `start` (seconds in the file) and stopped at `until`, or a still. */
export type Page = { video: string; start: number; rate?: number; until?: number } | { still: string };

export const PhoneShot: React.FC<{ shot: ShotOf; page: Page; exposures?: number }> = ({ shot, page, exposures = 20 }) => {
  const frame = useCurrentFrame(), { fps, width, height } = useVideoConfig(), canvas = useRef<HTMLCanvasElement>(null), set = useRef<Set | null>(null), [ready, setReady] = useState(false);
  const waiting = useRef<{ frame: number; handle: number } | null>(null), film = "video" in page;
  useLayoutEffect(() => {
    const h = delayRender("phone"), load = new THREE.TextureLoader(), get = (n: string) => load.loadAsync(staticFile(`shots/${n}.png`)).then(asPage); let gone = false;
    const start = (a: THREE.Texture) => { if (!gone && canvas.current) { set.current = new Set(canvas.current, width, height, a); setReady(true); } continueRender(h); };
    if ("video" in page) { const c = document.createElement("canvas"); c.width = 1080; c.height = 2400; start(asPage(new THREE.CanvasTexture(c))); } else get(page.still).then(start);
    return () => { gone = true; set.current?.dispose(); set.current = null; };
    // One stage for the life of a shot.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  useLayoutEffect(() => {
    if (!ready || !set.current) return;
    if (!film) { set.current.expose(shot, frame / fps, fps, exposures); return; }
    const handle = delayRender(`page ${frame}`); waiting.current = { frame, handle };
    return () => { if (waiting.current?.handle === handle) waiting.current = null; continueRender(handle); };
  }, [ready, frame, film, shot, fps, exposures]);
  const drawn = (image: CanvasImageSource) => {
    const w = waiting.current, s = set.current; if (!w || !s) return;
    const c = s.page.image as HTMLCanvasElement; c.getContext("2d")!.drawImage(image, 0, 0, 1080, 2400); s.page.needsUpdate = true; s.expose(shot, w.frame / fps, fps, exposures); waiting.current = null; continueRender(w.handle);
  };
  let video: React.ReactNode = null;
  if ("video" in page && ready) { const rate = page.rate ?? 1, last = page.until === undefined ? Infinity : Math.round(((page.until - page.start) / rate) * fps); video = <Freeze frame={Math.min(frame, last)} active={frame > last}><OffthreadVideo muted src={staticFile(`film/${page.video}.mp4`)} trimBefore={Math.round(page.start * fps)} playbackRate={rate} onVideoFrame={drawn} style={{ position: "absolute", width: 10, height: 22, opacity: 0 }} /></Freeze>; }
  return <AbsoluteFill style={{ background: "#000" }}>{video}<canvas ref={canvas} style={{ width, height }} /></AbsoluteFill>;
};
