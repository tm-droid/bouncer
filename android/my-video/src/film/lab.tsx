import React from "react";
import { Composition, registerRoot } from "remotion";
import { PAGES } from "./pages";
import { PhoneShot } from "./Stage";
import * as shots from "./shots";
/** Every phone shot by itself, to look at while it is being made: `npx remotion studio src/film/lab.tsx`. */
const ONE = Object.fromEntries(Object.entries(PAGES).map(([n, page]) => [n, () => <PhoneShot shot={shots[n as keyof typeof shots]} page={page} />]));
const Lab: React.FC = () => <>{Object.entries(ONE).map(([n, C]) => <Composition key={n} id={n} component={C} durationInFrames={330} fps={60} width={1920} height={1080} />)}</>;
registerRoot(Lab);
