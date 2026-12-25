import React from "react";
import { Composition, registerRoot } from "remotion";
import { MomentFilm, MomentProps } from "./Moment";

const IMPACT = 0.42;
const WIDE = { width: 1920, height: 1080, fps: 60, durationInFrames: 180 };
/** The two moments the trailer has no footage of. */
const shots: Record<string, MomentProps> = {
  wicket: { kind: "wicket", exposures: 96, impact: IMPACT, framing: { x: 0.09, y: 0.63, dist: 0.7, fov: 32, stumping: true } },
  four: { kind: "four", exposures: 72, impact: IMPACT, framing: { x: 0.12, y: 0.13, dist: 1, fov: 32 } },
};
const Moments: React.FC = () => <>{Object.entries(shots).map(([id, props]) => <Composition key={id} id={id} component={MomentFilm} {...WIDE} defaultProps={props} />)}</>;
registerRoot(Moments);
