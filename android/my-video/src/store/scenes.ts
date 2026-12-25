import * as THREE from "three";
import { FilmCamera, Shot } from "../moment/film";
import { fourShot } from "../moment/four";
import { groundShot, makeBat } from "../moment/ground";
import { makeBall } from "../moment/props";
import { sixShot } from "../moment/six";
import { wicketShot } from "../moment/wicket";
import { lift, Look, makePhone } from "./phone3d";

type P = [number, number, number];
export type Pages = Record<string, THREE.Texture>;
export type Scene = { pages: string[]; clock: (s: number) => number; build: (film: FilmCamera, w: number, h: number, pages: Pages) => Shot };

const still = (t: number) => (s: number) => t + s * 0.03;
const stand = (o: THREE.Object3D, at: P, turn: P = [0, 0, 0]) => { o.position.set(...at); o.rotation.set(...turn); return o; };

/** Takes a shot from the ground, and films it from somewhere else. */
const from = (shot: Shot, eye: P, to: P, fov: number, look: Partial<Shot["look"]>, sharp: () => THREE.Vector3): Shot => {
  shot.camera.fov = fov;
  return { ...shot, pose: (t, j) => { shot.pose(t, j); shot.camera.position.set(...eye); shot.camera.lookAt(...to); shot.camera.updateMatrixWorld(); },
    look: { ...shot.look, bloom: 0.045, exposure: () => 1, focus: () => shot.camera.position.distanceTo(sharp()), ...look } };
};

/** The page with one card taken off it, for the phone that card has been lifted from. */
const without = (page: THREE.Texture, [left, top, right, bottom]: [number, number, number, number]): THREE.Texture => {
  const from = page.image as HTMLImageElement, c = document.createElement("canvas"); c.width = from.width; c.height = from.height;
  const g = c.getContext("2d")!; g.drawImage(from, 0, 0); g.fillStyle = "#fff"; g.beginPath(); g.roundRect(left, top, right - left, bottom - top, 44); g.fill();
  return new THREE.CanvasTexture(c);
};

/** The stadium is the group with the lamps in it; turning it puts a tower where it is wanted. */
const turnGround = (shot: Shot, by: number, facing: number, towers = [0.03]): THREE.Vector3[] => {
  const ground = shot.scene.children.find((c) => c.type === "Group" && c.children.length === 2 && c.children.every((m) => (m as THREE.InstancedMesh).isInstancedMesh));
  if (!ground) throw new Error("no stadium in this shot");
  ground.rotation.y = by;
  return towers.map((a) => new THREE.Vector3(Math.sin(facing + by + a) * 92, 24.5, Math.cos(facing + by + a) * 92));
};

/** Where the six sits on the commentary page, top and bottom. */
const WORDS = [1190, 1437];

const HAZE = "#ffd09a", HIT = Math.PI + 0.17;
/** Only the stands and the lamps: the phones here run off the foot of the picture, so there is no ground to stand on. */
const night = (film: FilmCamera, w: number, h: number) => {
  const shot = groundShot(film, w / h);
  shot.scene.children.forEach((c) => { if ((c as THREE.Mesh).geometry?.type === "PlaneGeometry") c.visible = false; });
  return shot;
};

export const scenes: Record<string, Scene> = {
  live: { pages: ["q118"], clock: still(0.02), build: (film, w, h, p) => {
    const shot = groundShot(film, w / h, 115), look: Look = { exposure: 1, size: [w, h] };
    const phone = makePhone(p.q118, 0.62, look); stand(phone, [-0.05, 0.672, 0], [-0.07, 0.1, 0]); shot.scene.add(phone);
    const bat = makeBat(); stand(bat, [0.335, 0.004, 0.2], [-0.2, -0.3, 0.13]); shot.scene.add(bat);
    const ball = makeBall(); stand(ball, [0.15, 0.034, 0.34], [0.75, 0.3, 0.4]); shot.scene.add(ball);
    return from(shot, [0.16, 0.34, 2.12], [0.045, 0.74, 0], 46, { aperture: 0.006, beams: { from: turnGround(shot, 0, HIT, [0.03, -0.95]), strength: 0.3, tint: HAZE } }, () => new THREE.Vector3(0, 0.6, 0.06));
  } },
  wicket: { pages: ["qout"], clock: still(0.016), build: (film, w, h, p) => {
    const shot = wicketShot(film, w / h, { x: 0, y: 0.4, dist: 1, fov: 40 }), look: Look = { exposure: 1, size: [w, h] };
    const phone = makePhone(p.qout, 0.72, look); stand(phone, [0.02, 0.6, 0.42], [0, Math.PI + 0.06, 0]); shot.scene.add(phone);
    const beams = turnGround(shot, 0, -0.36);
    return from(shot, [0.12, 0.3, -1.75], [0.02, 0.66, 0], 48, { aperture: 0.006, beams: { from: beams, strength: 0.13, tint: HAZE } }, () => new THREE.Vector3(0, 0.6, 0.15));
  } },
  six: { pages: ["qsix"], clock: still(0.25), build: (film, w, h, p) => {
    const shot = sixShot(film, w / h, { x: 0.5, y: -0.55, near: 0.24, fov: 46, leave: 3 }), look: Look = { exposure: 1, size: [w, h] };
    const phone = makePhone(p.qsix, 0.15, look); stand(phone, [0.002, -0.052, -0.4], [-0.12, 0.2, -0.1]); shot.camera.add(phone);
    return { ...shot, look: { ...shot.look, bloom: 0.045, exposure: () => 1, focus: () => 0.4, aperture: 0.0004 } };
  } },
  graphs: { pages: ["graphs"], clock: still(-0.1), build: (film, w, h, p) => {
    const shot = night(film, w, h), look: Look = { exposure: 1, size: [w, h] };
    const phone = makePhone(without(p.graphs, [32, 1024, 1048, 1710]), 1.42, { ...look, dim: 0.5 }); stand(phone, [0.04, 1.1, 0], [-0.06, 0.34, 0.05]); shot.scene.add(phone);
    lift(phone, p.graphs, [32, 1024, 1048, 1710], look, { up: 0.4, grow: 1.04, dx: -0.17, dy: 0.1, tilt: [0.02, -0.2, 0] });
    return from(shot, [0, 0.3, 4.2], [0, 1.6, 0], 45, { aperture: 0.02, beams: { from: turnGround(shot, 0.05, HIT), strength: 0.09, tint: HAZE } }, () => new THREE.Vector3(0, 0.9, 0.4));
  } },
  words: { pages: ["words"], clock: still(-0.1), build: (film, w, h, p) => {
    const shot = night(film, w, h), look: Look = { exposure: 1, size: [w, h] };
    const phone = makePhone(without(p.words, [32, WORDS[0], 1048, WORDS[1]]), 1.66, { ...look, dim: 0.7 }); stand(phone, [0.16, 1.06, -0.3], [-0.08, -0.3, 0.08]); shot.scene.add(phone);
    lift(phone, p.words, [32, WORDS[0], 1048, WORDS[1]], look, { up: 0.42, grow: 1.04, dx: -0.03, dy: 0.035, corner: 44, tilt: [0.02, 0.16, -0.03] });
    return from(shot, [0, 0.3, 4.2], [0, 1.6, 0], 45, { aperture: 0.03, beams: { from: turnGround(shot, 0.22, HIT), strength: 0.34, tint: HAZE } }, () => new THREE.Vector3(0, 1, 0.2));
  } },
  teams: { pages: ["home"], clock: still(-0.2), build: (film, w, h, p) => {
    const shot = fourShot(film, w / h, { x: 0, y: 0.1, dist: 1, fov: 34 }), look: Look = { exposure: 1, size: [w, h] };
    const phone = makePhone(p.home, 0.17, look); stand(phone, [0, 0.176, 0.35], [0.14, Math.PI - 0.1, 0]); shot.scene.add(phone);
    const ball = makeBall(); stand(ball, [-0.088, 0.04, 0.2], [0.75, 2.9, 0.4]); shot.scene.add(ball);
    return from(shot, [0.05, 0.12, -0.35], [-0.004, 0.205, 0.35], 38, { aperture: 0.005, beams: { from: turnGround(shot, 0, -0.62), strength: 0.2, tint: HAZE } }, () => new THREE.Vector3(0, 0.18, 0.32));
  } },
  tables: { pages: ["bblt", "bblm"], clock: still(-0.1), build: (film, w, h, p) => {
    const shot = night(film, w, h), look: Look = { exposure: 1, size: [w, h] };
    const back = makePhone(p.bblm, 1.25, { ...look, dim: 0.6 }); stand(back, [0.66, 1.2, -0.75], [0, -0.3, -0.07]); shot.scene.add(back);
    const phone = makePhone(p.bblt, 1.36, look); stand(phone, [-0.13, 1.1, 0], [-0.03, 0.18, 0.04]); shot.scene.add(phone);
    return from(shot, [0, 0.3, 4.2], [0, 1.6, 0], 45, { aperture: 0.02, beams: { from: turnGround(shot, 0.17, HIT), strength: 0.34, tint: HAZE } }, () => new THREE.Vector3(-0.1, 1, 0.05));
  } },
  dark: { pages: ["dark118", "live118"], clock: still(-0.1), build: (film, w, h, p) => {
    const shot = night(film, w, h), look: Look = { exposure: 1, size: [w, h] };
    const light = makePhone(p.live118, 1.2, look); stand(light, [-0.33, 1.24, -0.35], [0, 0.26, 0.08]); shot.scene.add(light);
    const dark = makePhone(p.dark118, 1.12, look); stand(dark, [0.28, 1.0, 0.15], [0, -0.22, -0.06]); shot.scene.add(dark);
    return from(shot, [0, 0.3, 4.2], [0, 1.6, 0], 45, { aperture: 0.012, beams: { from: turnGround(shot, -0.12, HIT), strength: 0.34, tint: HAZE } }, () => new THREE.Vector3(0, 1, 0));
  } },
  banner: { pages: [], clock: still(0.016), build: (film, w, h) => {
    const shot = wicketShot(film, w / h, { x: 0, y: 0.4, dist: 1, fov: 40 });
    return from(shot, [-0.1, 0.24, -1.5], [0.24, 0.44, 0], 36, { aperture: 0.007, bloom: 0.09, beams: { from: turnGround(shot, 0, -0.36), strength: 0.2, tint: HAZE } }, () => new THREE.Vector3(0, 0.5, 0));
  } },
  // The channel's banner: only the middle strip shows on phones and computers, all of it on a TV.
  channel: { pages: [], clock: still(0.016), build: (film, w, h) => {
    const shot = wicketShot(film, w / h, { x: 0, y: 0.4, dist: 1, fov: 40 });
    return from(shot, [-0.1, 0.3, -3.3], [0.68, 0.4, 0], 50, { aperture: 0.012, bloom: 0.09, beams: { from: turnGround(shot, 0, -0.36), strength: 0.2, tint: HAZE } }, () => new THREE.Vector3(0, 0.5, 0));
  } },
};
