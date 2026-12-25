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

/** YouTube shows it as small as a stamp, and puts the length over the bottom right corner. The app's ring comes up like a sun behind a real batter, and lights his back. */
const Thumb: React.FC = () => {
  const photo: React.CSSProperties = { position: "absolute", left: -214, top: 0, width: 1920, height: 1080 }, rim = `url(${staticFile("film/real-batter-rim.png")})`;
  return (
    <AbsoluteFill style={{ background: "#050507", overflow: "hidden" }}>
      <AbsoluteFill style={{ background: "radial-gradient(circle at 62% 40%, rgba(255,160,50,.20), transparent 60%)" }} />
      <Img src={staticFile("icon.svg")} style={{ position: "absolute", left: 500, top: -330, width: 1500, height: 1500, maskImage: "radial-gradient(circle, #000 56%, transparent 69%)" }} />
      {/* The cutout nibbles at the bat, so the bat is shown from the whole photo. */}
      <Img src={staticFile("film/real-batter.png")} style={{ ...photo, clipPath: "polygon(15.4% 0, 24.4% 0, 27.2% 26%, 30.6% 62%, 30.6% 66%, 22% 67.5%, 18% 26%)" }} />
      <Img src={staticFile("film/real-batter-cut.png")} style={photo} />
      <div style={{ ...photo, maskImage: rim, maskSize: "100% 100%", background: "linear-gradient(200deg, #FFE2A8, #FF9E2C 70%)", clipPath: "inset(0 0 0 44%)", mixBlendMode: "screen", opacity: 0.9 }} />
      <AbsoluteFill style={{ background: "linear-gradient(0deg, rgba(4,4,6,.94) 4%, rgba(4,4,6,.42) 30%, rgba(4,4,6,0) 50%)" }} />
      <div style={{ position: "absolute", right: 92, bottom: 172, ...TITLE, lineHeight: 0.84, fontSize: 252 }}>Bouncer</div>
      <div style={{ position: "absolute", right: 98, bottom: 92, width: 796, textAlign: "left", ...TITLE, fontSize: 58, letterSpacing: "0.115em", color: "#FFC24A" }}>Live cricket, ball by ball</div>
    </AbsoluteFill>
  );
};

/** Upload order. */
const SHOTS: [string, string][] = [["live", "Every ball, live"], ["wicket", "Feel every wicket"], ["six", "And every six"], ["graphs", "See where it turned"], ["words", "Every ball in words"], ["teams", "Your teams first"], ["tables", "Every series, every table"], ["dark", "Light or dark"]];
const Store: React.FC = () => (
  <Folder name="Store">
    {SHOTS.map(([scene, title]) => <Still key={scene} id={scene} component={Shot} width={1080} height={1920} defaultProps={{ scene, title, exposures: 128, width: 1080, height: 1920, size: 136, top: 96 }} />)}
    <Still id="banner" component={Banner} width={1024} height={500} defaultProps={{ scene: "banner", title: "", exposures: 160, width: 1024, height: 500, size: 0, top: 0 }} />
    <Still id="thumb" component={Thumb} width={1920} height={1080} />
  </Folder>
);
registerRoot(Store);
