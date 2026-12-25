import { loadFont } from "@remotion/fonts";
import type { CSSProperties } from "react";
import { staticFile } from "remotion";

/** Tall capitals, as on a sports film's poster (Barlow Condensed, OFL). The app's own face stays inside the app and on the ball and the rope. */
export const TITLE: CSSProperties = { fontFamily: "Barlow Condensed", fontWeight: 600, textTransform: "uppercase", letterSpacing: "0.012em", lineHeight: 0.96, color: "#F6F5F2" };
export const fontReady = Promise.all([
  loadFont({ family: "Nunito", url: staticFile("fonts/nunito.ttf"), weight: "200 1000" }),
  loadFont({ family: "Barlow Condensed", url: staticFile("fonts/barlow-condensed-600.woff2"), weight: "600" }),
]);

/** The grade: brown leaves the darks and they go cold, while lamps, skin and a white screen keep their own colour. `amount` 0 to 1; `cold` is how far greys go too. */
export const GRADE = `vec3 grade(vec3 c, float amount, float cold){ float l = dot(c, vec3(.2126, .7152, .0722)), brown = smoothstep(0., .035, c.r - c.b); return c * mix(vec3(1.), vec3(.60, .79, 1.10), amount * (1. - smoothstep(.16, .52, l)) * mix(cold, 1., brown)); }`;

export const BLACK = "#000";

/** An emulator frame: 1080 x 2400. */
export const SCREEN_W = 1080;
export const SCREEN_H = 2400;

/** How long the last shot stays dark, in seconds, before the result comes up and every light in the ground with it. */
export const LIT = 0.22;
