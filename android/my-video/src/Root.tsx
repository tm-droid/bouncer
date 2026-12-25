import React from "react";
import { Composition } from "remotion";
import { FPS, Trailer, TRAILER_FRAMES } from "./film/Trailer";

export const RemotionRoot: React.FC = () => <Composition id="Trailer" component={Trailer} durationInFrames={TRAILER_FRAMES} fps={FPS} width={1920} height={1080} />;
