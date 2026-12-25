#!/usr/bin/env node
// Bowls one ball at three stumps in a rigid-body engine and writes down where everything went, so the shot
// can be lit and filmed at any speed. Metres, kilograms, seconds; the laws of cricket set the sizes.
//   bowled    the stumps go flying: the store pictures (wicket.json)
//   stumping  only the bails do, as when Karthik was out: the trailer (stumping.json)
import RAPIER from "@dimforge/rapier3d-compat";
import { writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const STUMPING = process.argv[2] === "stumping";
await RAPIER.init();
const DT = 1 / 6000;
const FROM = -0.4, TO = 0.42; // around the moment of impact
const STUMP = { height: 0.711, radius: 0.0185, under: 0.12, gap: 0.0955, mass: 0.34 };
const BAIL = { length: 0.1095, radius: 0.0085, mass: 0.018 };
const BALL = { radius: 0.0362, mass: 0.16 };
const HIT = STUMPING ? { x: 0.02, y: 0.7455 } : { x: 0.034, y: 0.5 };
const PACE = STUMPING ? 16 : 35;

const world = new RAPIER.World({ x: 0, y: -9.81, z: 0 });
world.timestep = DT;
world.integrationParameters.numSolverIterations = 12;
const PROPS = 0x0001, GROUND = 0x0002;
const groups = (is, hits) => (is << 16) | hits;
world.createCollider(RAPIER.ColliderDesc.cuboid(6, 0.5, 6).setTranslation(0, -0.5, 0).setFriction(0.8).setRestitution(0.25).setCollisionGroups(groups(GROUND, PROPS)));

const full = STUMP.height + STUMP.under;
const stumps = [-1, 0, 1].map((side) => {
  const body = world.createRigidBody(RAPIER.RigidBodyDesc.dynamic().setTranslation(side * STUMP.gap, STUMP.height - full / 2, 0).setCcdEnabled(true).setAngularDamping(0.15));
  const shape = world.createCollider(RAPIER.ColliderDesc.cylinder(full / 2, STUMP.radius).setMass(STUMP.mass).setFriction(0.35).setRestitution(0.42).setCollisionGroups(groups(PROPS, PROPS)), body);
  return { body, shape, home: side * STUMP.gap, planted: true, side };
});
const bails = [-1, 1].map((side) => {
  const body = world.createRigidBody(RAPIER.RigidBodyDesc.dynamic().setTranslation((side * STUMP.gap) / 2, STUMP.height + BAIL.radius + 0.0006, 0).setRotation({ x: 0, y: 0, z: Math.SQRT1_2, w: Math.SQRT1_2 }).setCcdEnabled(true));
  world.createCollider(RAPIER.ColliderDesc.cylinder(BAIL.length / 2, BAIL.radius).setMass(BAIL.mass).setFriction(0.5).setRestitution(0.35).setCollisionGroups(groups(PROPS, PROPS | GROUND)), body);
  body.setBodyType(RAPIER.RigidBodyType.Fixed, true);
  return { body, side };
});
const ball = world.createRigidBody(RAPIER.RigidBodyDesc.dynamic().setTranslation(HIT.x, HIT.y, 0.12).setLinvel(0, 1.2, -PACE).setAngvel({ x: -150, y: 14, z: 9 }).setCcdEnabled(true));
world.createCollider(RAPIER.ColliderDesc.ball(BALL.radius).setMass(BALL.mass).setFriction(0.45).setRestitution(0.5).setCollisionGroups(groups(PROPS, PROPS | GROUND)), ball);

/** Earth holds a stump by two springs, at the surface and at its point, until it has been dragged 14 mm. */
const hold = (s) => {
  if (!s.planted) return;
  const c = s.body.translation(), q = s.body.rotation(), v = s.body.linvel(), w = s.body.angvel();
  const at = (y) => {
    const o = { x: 2 * (q.x * q.y - q.w * q.z) * y, y: (1 - 2 * (q.x * q.x + q.z * q.z)) * y, z: 2 * (q.y * q.z + q.w * q.x) * y };
    return { p: { x: c.x + o.x, y: c.y + o.y, z: c.z + o.z }, v: { x: v.x + w.y * o.z - w.z * o.y, y: v.y + w.z * o.x - w.x * o.z, z: v.z + w.x * o.y - w.y * o.x } };
  };
  for (const y of [0, -STUMP.under]) {
    const { p, v: u } = at(y - (STUMP.height - full / 2));
    const off = { x: p.x - s.home, y: p.y - y, z: p.z };
    if (Math.hypot(off.x, off.y, off.z) > 0.014) { s.planted = false; s.shape.setCollisionGroups(groups(PROPS, PROPS)); return; }
    const k = 26000, d = 60;
    s.body.applyImpulseAtPoint({ x: (-k * off.x - d * u.x) * DT, y: (-k * off.y - d * u.y) * DT, z: (-k * off.z - d * u.z) * DT }, p, true);
  }
};

const bodies = [...stumps.map((s) => s.body), ...bails.map((b) => b.body), ball];
const every = Math.round(1 / DT / 1000);
const r5 = (n) => Math.round(n * 1e5) / 1e5;
const pose = (b) => { const t = b.translation(), q = b.rotation(); return [t.x, t.y, t.z, q.x, q.y, q.z, q.w].map(r5); };
let hitAt = -1;
const after = [];
for (let i = 0; i < 40000; i++) {
  stumps.forEach(hold);
  world.step();
  if (hitAt < 0 && ball.linvel().z > -PACE * 0.97) {
    hitAt = i;
    bails.forEach(({ body, side }) => {
      body.setBodyType(RAPIER.RigidBodyType.Dynamic, true);
      // The groove flicks a bail up as its stump is torn from under it, or as the ball takes it: away, end over end.
      body.setLinvel(STUMPING ? { x: side * 0.5, y: 1.55 + side * 0.28, z: -1.25 + side * 0.4 } : { x: side * 0.55, y: 1.75 + side * 0.3, z: -1.5 + side * 0.55 }, true);
      body.setAngvel(STUMPING ? { x: -8 + side * 6, y: side * 9, z: side * 17 } : { x: -9 + side * 7, y: side * 13, z: side * 21 }, true);
    });
    if (STUMPING) {
      // Two light bails barely slow it. The two stumps they sat between ring where they stand.
      ball.setLinvel({ x: 0.5, y: 0.5, z: -PACE * 0.88 }, true);
      stumps.slice(1).forEach(({ body }) => { const c = body.translation(); body.applyImpulseAtPoint({ x: 0.02, y: 0, z: -0.3 }, { x: c.x, y: STUMP.height, z: 0 }, true); });
    }
  }
  if (hitAt >= 0) {
    if ((i - hitAt) % every === 0) after.push(bodies.map(pose));
    if ((i - hitAt) * DT > TO) break;
  }
}
// Before the hit only the ball moves: it pitches 5 m out and rises.
const still = after[0].slice(0, 5), b0 = after[0][5];
const before = [];
for (let k = Math.round(FROM * 1000); k < 0; k++) {
  const t = k / 1000, bounce = -5 / PACE;
  const y = t > bounce ? b0[1] + (b0[1] - BALL.radius) * (t / -bounce) * (1 + 0.16 * (1 + t / -bounce)) : BALL.radius + (bounce - t) * 7.5 - 4.9 * (bounce - t) ** 2;
  const a = -150 * t * 0.5; // unwound from the spin it lands with
  before.push([...still, [b0[0], y, b0[2] - PACE * t, Math.sin(a) * -1, 0, 0, Math.cos(a)].map(r5)]);
}
const out = join(dirname(fileURLToPath(import.meta.url)), `../src/moment/${STUMPING ? "stumping" : "wicket"}.json`);
writeFileSync(out, JSON.stringify({ from: FROM, rate: 1000, order: ["leg", "middle", "off", "bailA", "bailB", "ball"], frames: [...before, ...after] }));
for (const ms of [0, 10, 40, 100, 200, 400]) console.log(ms, after[ms].map((p) => p.slice(0, 3).map((n) => n.toFixed(2)).join(",")).join("  "));
console.log("planted", stumps.map((s) => s.planted), "ball v", Object.values(ball.linvel()).map((n) => n.toFixed(1)).join(" "));
