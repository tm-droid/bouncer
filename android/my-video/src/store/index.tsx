/// <reference lib="dom" />
import React, { useLayoutEffect, useRef } from "react";
import { AbsoluteFill, continueRender, delayRender, Folder, Img, registerRoot, staticFile, Still } from "remotion";
import * as THREE from "three";
import { fontReady, TITLE } from "../film/look";
import { FilmCamera } from "../moment/film";
import { scenes } from "./scenes";

type Props = { scene: string; title: string; exposures: number; width: number; height: number; size: number; top: number };

const Picture: React.FC<Props> = ({ scene, exposures, width, height }) => {
  const canvas = useRef<HTMLCanvasElement>(null);
  useLayoutEffect(() => {
    const wait = delayRender(scene), s = scenes[scene], load = new THREE.TextureLoader();
    Promise.all([fontReady.then(() => document.fonts.load("900 100px Nunito")), ...s.pages.map(async (n) => [n, await load.loadAsync(staticFile(`shots/${n}.png`))] as const)]).then(([, ...pages]) => {
      const film = new FilmCamera(canvas.current!, width, height), shot = s.build(film, width, height, Object.fromEntries(pages));
      shot.camera.aspect = width / height;
      film.expose(shot, 0.5, s.clock, 60, exposures); continueRender(wait);
    });
  }, [scene, exposures, width, height]);
  return <canvas ref={canvas} style={{ width, height }} />;
};

const Shot: React.FC<Props> = (p) => (
  <AbsoluteFill style={{ background: "#000" }}>
    <Picture {...p} />
    <div style={{ position: "absolute", left: 60, right: 60, top: p.top, textAlign: "center", ...TITLE, fontSize: p.size, textWrap: "balance" }}>{p.title}</div>
  </AbsoluteFill>
);
const Banner: React.FC<Props> = (p) => (
  <AbsoluteFill style={{ background: "#000" }}>
    <Picture {...p} />
    <AbsoluteFill style={{ background: "linear-gradient(90deg, rgba(0,0,0,.72), rgba(0,0,0,0) 48%)" }} />
    <div style={{ position: "absolute", left: 56, top: 150, ...TITLE }}>
      <div style={{ fontSize: 112 }}>Bouncer</div>
      <div style={{ fontSize: 31, letterSpacing: "0.07em", lineHeight: 1.2, marginTop: 12, color: "#D3D5DB" }}>Cricket, live and<br />ball by ball</div>
    </div>
  </AbsoluteFill>
);

/** YouTube keeps the middle 1546 x 423 clear on every screen, so the words and the wicket sit inside it. */
const Channel: React.FC<Props> = (p) => (
  <AbsoluteFill style={{ background: "#000" }}>
    <Picture {...p} />
    <AbsoluteFill style={{ background: "linear-gradient(90deg, rgba(0,0,0,.7) 18%, rgba(0,0,0,0) 60%)" }} />
    <div style={{ position: "absolute", left: 540, top: 570, ...TITLE, fontSize: 168, lineHeight: 0.92 }}>Every ball,<br />live</div>
  </AbsoluteFill>
);

/** YouTube shows it as small as a stamp, and puts the length over the bottom right corner. The app's ring comes up like a sun behind the trailer's batter, his bat up. */
// The bat's outline in the photo (1920 x 1080): the cut-out tool takes the batter and leaves the bat behind.
const BAT = [[430, 0], [470, 143], [507, 280], [537, 393], [564, 480], [580, 567], [604, 672], [640, 700], [700, 720], [726, 700], [728, 645], [749, 637], [727, 553], [700, 427], [667, 267], [637, 140], [609, 0]];
const RaisedBat: React.FC<{ x: number; y: number; k: number }> = ({ x, y, k }) => (
  <svg viewBox="0 0 1920 1080" style={{ position: "absolute", left: x, top: y, width: 1920 * k, height: 1080 * k }}>
    <defs>
      <filter id="soft"><feGaussianBlur stdDeviation="0.9" /></filter>
      <mask id="bat"><polygon points={BAT.join(" ")} fill="#fff" filter="url(#soft)" /></mask>
    </defs>
    <image href={staticFile("film/real-raise.png")} width={1920} height={1080} mask="url(#bat)" />
    <image href={staticFile("film/real-raise-cut.png")} width={1920} height={1080} />
  </svg>
);
const ThumbText: React.FC = () => (
  <>
    <AbsoluteFill style={{ background: "linear-gradient(0deg, rgba(4,4,6,.9), rgba(4,4,6,0) 36%)" }} />
    <div style={{ position: "absolute", left: 84, bottom: 176, ...TITLE, lineHeight: 0.84, fontSize: 272 }}>Bouncer</div>
    <div style={{ position: "absolute", left: 90, bottom: 88, whiteSpace: "nowrap", ...TITLE, fontSize: 70, letterSpacing: "0.08em", color: "#FFC24A" }}>Live cricket, ball by ball</div>
  </>
);
const Ring: React.FC<{ x: number; y: number; size: number }> = ({ x, y, size }) => (
  <>
    <AbsoluteFill style={{ background: `radial-gradient(circle at ${x + size / 2}px ${y + size / 2}px, rgba(255,160,50,.26), transparent 900px)` }} />
    <Img src={staticFile("icon.svg")} style={{ position: "absolute", left: x, top: y, width: size, height: size, maskImage: "radial-gradient(circle, #000 56%, transparent 69%)" }} />
  </>
);
const Thumb: React.FC = () => (
  <AbsoluteFill style={{ background: "#050507", overflow: "hidden" }}><Ring x={640} y={-290} size={1500} /><RaisedBat x={336} y={-4} k={1.19} /><ThumbText /></AbsoluteFill>
);
/** Upload order. */
const SHOTS: [string, string][] = [["live", "Every ball, live"], ["wicket", "Feel every wicket"], ["six", "And every six"], ["graphs", "See where it turned"], ["words", "Every ball in words"], ["teams", "Your teams first"], ["tables", "Series and tables"], ["dark", "Light or dark"]];
const Store: React.FC = () => (
  <Folder name="Store">
    {SHOTS.map(([scene, title]) => <Still key={scene} id={scene} component={Shot} width={1080} height={1920} defaultProps={{ scene, title, exposures: 128, width: 1080, height: 1920, size: 136, top: 96 }} />)}
    <Still id="banner" component={Banner} width={1024} height={500} defaultProps={{ scene: "banner", title: "", exposures: 160, width: 1024, height: 500, size: 0, top: 0 }} />
    <Still id="channel" component={Channel} width={2560} height={1440} defaultProps={{ scene: "channel", title: "", exposures: 96, width: 2560, height: 1440, size: 0, top: 0 }} />
    <Still id="thumb" component={Thumb} width={1920} height={1080} />
  </Folder>
);
registerRoot(Store);
