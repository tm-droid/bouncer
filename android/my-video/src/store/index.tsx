/// <reference lib="dom" />
import React, { useLayoutEffect, useRef } from "react";
import { AbsoluteFill, continueRender, delayRender, Folder, registerRoot, staticFile, Still } from "remotion";
import * as THREE from "three";
import { manReady } from "../moment/man";
import { FACE, fontReady, WHITE } from "../film/look";
import { FilmCamera } from "../moment/film";
import { scenes } from "./scenes";

type Props = { scene: string; title: string; exposures: number; width: number; height: number; size: number; top: number };

const Picture: React.FC<Props> = ({ scene, exposures, width, height }) => {
  const canvas = useRef<HTMLCanvasElement>(null);
  useLayoutEffect(() => {
    const wait = delayRender(scene), s = scenes[scene], load = new THREE.TextureLoader();
    Promise.all([manReady(), fontReady.then(() => document.fonts.load("900 100px Nunito")), ...s.pages.map(async (n) => [n, await load.loadAsync(staticFile(`shots/${n}.png`))] as const)]).then(([, ...pages]) => {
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
    <div style={{ position: "absolute", left: 60, right: 60, top: p.top, textAlign: "center", fontFamily: FACE, fontWeight: 900, fontSize: p.size, lineHeight: 1.02, letterSpacing: -p.size * 0.026, color: WHITE, textWrap: "balance" }}>{p.title}</div>
  </AbsoluteFill>
);
const Banner: React.FC<Props> = (p) => (
  <AbsoluteFill style={{ background: "#000" }}>
    <Picture {...p} />
    <AbsoluteFill style={{ background: "linear-gradient(90deg, rgba(0,0,0,.72), rgba(0,0,0,0) 48%)" }} />
    <div style={{ position: "absolute", left: 56, top: 140, fontFamily: FACE, color: WHITE }}>
      <div style={{ fontWeight: 900, fontSize: 92, lineHeight: 1, letterSpacing: -2.6 }}>Bouncer</div>
      <div style={{ fontWeight: 700, fontSize: 27, lineHeight: 1.25, marginTop: 14, color: "#DEDEE2" }}>Cricket, live and<br />ball by ball</div>
    </div>
  </AbsoluteFill>
);

/** Upload order. */
const SHOTS: [string, string][] = [["live", "Every ball, live"], ["wicket", "Feel every wicket"], ["six", "And every six"], ["graphs", "See where it turned"], ["words", "Every ball in words"], ["teams", "Your teams first"], ["tables", "Every series, every table"], ["dark", "Light or dark"]];
const Store: React.FC = () => (
  <Folder name="Store">
    {SHOTS.map(([scene, title]) => <Still key={scene} id={scene} component={Shot} width={1080} height={1920} defaultProps={{ scene, title, exposures: 128, width: 1080, height: 1920, size: 118, top: 92 }} />)}
    <Still id="banner" component={Banner} width={1024} height={500} defaultProps={{ scene: "banner", title: "", exposures: 160, width: 1024, height: 500, size: 0, top: 0 }} />
  </Folder>
);
registerRoot(Store);
