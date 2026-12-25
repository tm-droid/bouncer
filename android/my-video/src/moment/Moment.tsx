import React, { useLayoutEffect, useRef, useState } from "react";
import { AbsoluteFill, continueRender, delayRender, useCurrentFrame, useVideoConfig } from "remotion";
import { fontReady } from "../film/look";
import { FilmCamera, Shot } from "./film";
import { fourClock, FourFraming, fourShot } from "./four";
import { Framing, wicketClock, wicketShot } from "./wicket";

export type MomentProps = { exposures: number; impact: number } & (
  | { kind: "wicket"; framing: Framing } | { kind: "four"; framing: FourFraming }
);

/** One moment, filmed for a frame of any shape. `impact` is when, in seconds, the ball arrives. */
export const MomentFilm: React.FC<MomentProps> = (props) => {
  const { exposures, impact } = props;
  const frame = useCurrentFrame();
  const { width, height, fps } = useVideoConfig();
  const canvas = useRef<HTMLCanvasElement>(null);
  const set = useRef<{ film: FilmCamera; shot: Shot; clock: (s: number) => number } | null>(null);
  const [ready, setReady] = useState(false);
  useLayoutEffect(() => { const h = delayRender("face"); fontReady.then(() => document.fonts.load("900 100px Nunito")).then(() => { setReady(true); continueRender(h); }); }, []);
  useLayoutEffect(() => {
    if (!ready || !canvas.current) return;
    if (!set.current) {
      const film = new FilmCamera(canvas.current, width, height), aspect = width / height;
      set.current = props.kind === "wicket" ? { film, shot: wicketShot(film, aspect, props.framing), clock: wicketClock }
        : { film, shot: fourShot(film, aspect, props.framing), clock: fourClock };
    }
    const { film, shot, clock } = set.current;
    film.expose(shot, frame / fps, (s) => clock(s - impact), fps, exposures);
  }, [frame, ready, width, height, fps, exposures, impact, props]);
  return <AbsoluteFill style={{ background: "#000" }}><canvas ref={canvas} style={{ width, height }} /></AbsoluteFill>;
};
