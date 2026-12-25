import React from "react";
import { Composition, registerRoot } from "remotion";
import { MomentFilm, MomentProps } from "./Moment";

const IMPACT = 0.42;
/** The match page's three moments, in the shape of its header, and the same three for a wide screen. */
const APP = { width: 1080, height: 920, fps: 60, durationInFrames: 126 };
const WIDE = { width: 1920, height: 1080, fps: 60, durationInFrames: 180 };
const shots: Record<string, MomentProps & { size: typeof APP }> = {
  wicket: { kind: "wicket", exposures: 96, impact: IMPACT, framing: { x: 0.33, y: 0.42, dist: 1, fov: 34 }, size: APP },
  six: { kind: "six", exposures: 72, impact: IMPACT, framing: { x: 0.44, y: 0.02, near: 0.24, fov: 44, leave: 1.35 }, size: APP },
  four: { kind: "four", exposures: 72, impact: IMPACT, framing: { x: 0.12, y: 0.13, dist: 1, fov: 34 }, size: APP },
  "wicket-wide": { kind: "wicket", exposures: 96, impact: IMPACT, framing: { x: 0.34, y: 0.4, dist: 0.95, fov: 32 }, size: WIDE },
  hit: { kind: "hit", exposures: 64, impact: 1.3, framing: { from: [0.95, 0.62, 3.75], to: [0.42, 1.1, 0], fov: 30.5 }, size: { ...WIDE, durationInFrames: 168 } },
  swing: { kind: "swing", exposures: 48, impact: 1.8, framing: { from: [1.5, 0.95, 2.3], to: [0.2, 1.36, 0], fov: 31, facing: 0.5, front: 1.6 }, size: { ...WIDE, durationInFrames: 112 } },
  plate: { kind: "hit", exposures: 128, impact: 2, framing: { from: [0.95, 0.62, 3.75], to: [0.12, 1.5, 0], fov: 34, empty: true }, size: { ...WIDE, durationInFrames: 1 } },
  "plate-tall": { kind: "hit", exposures: 128, impact: 2, framing: { from: [0.95, 0.62, 3.75], to: [0.12, 1.5, 0], fov: 46, empty: true }, size: { ...WIDE, width: 1080, height: 1920, durationInFrames: 1 } },
  "behind-board": { kind: "hit", exposures: 128, impact: 2, framing: { from: [0.95, 0.62, 3.75], to: [0, 1, 0], fov: 34, empty: true, behind: { lamp: [0.45, 0.17], box: [0.4588, 0.0746, 0.4261, 1.2000, 0.0515] } }, size: { ...WIDE, durationInFrames: 1 } },
  "behind-centre": { kind: "hit", exposures: 128, impact: 2, framing: { from: [0.95, 0.62, 3.75], to: [0, 1, 0], fov: 34, empty: true, behind: { lamp: [0.5, 0.055], box: [0.2869, 0.0746, 0.4261, 1.2000, 0.0515] } }, size: { ...WIDE, durationInFrames: 1 } },
  "behind-right": { kind: "hit", exposures: 128, impact: 2, framing: { from: [0.95, 0.62, 3.75], to: [0, 1, 0], fov: 34, empty: true, behind: { lamp: [0.488, 0.16], box: [0.4998, 0.0072, 0.3857, 1.2000, 0.0467] } }, size: { ...WIDE, durationInFrames: 1 } },
  "behind-left": { kind: "hit", exposures: 128, impact: 2, framing: { from: [0.95, 0.62, 3.75], to: [0, 1, 0], fov: 34, empty: true, behind: { lamp: [0.512, 0.16], box: [0.1144, 0.0072, 0.3857, 1.2000, 0.0467] } }, size: { ...WIDE, durationInFrames: 1 } },
  "six-wide": { kind: "six", exposures: 72, impact: IMPACT, framing: { x: 0.36, y: 0.02, near: 0.31, fov: 32, leave: 1.35 }, size: WIDE },
  "four-wide": { kind: "four", exposures: 72, impact: IMPACT, framing: { x: 0.12, y: 0.13, dist: 1, fov: 32 }, size: WIDE },
};
const Moments: React.FC = () => <>{Object.entries(shots).map(([id, { size, ...props }]) => <Composition key={id} id={id} component={MomentFilm} {...size} defaultProps={props as MomentProps} />)}</>;
registerRoot(Moments);
