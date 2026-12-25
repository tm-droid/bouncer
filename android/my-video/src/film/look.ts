import { loadFont } from "@remotion/fonts";
import { staticFile } from "remotion";

/** The app's own face (res/font/nunito.ttf), so the ad and the screens in it read as one thing. */
export const FACE = "Nunito";
export const fontReady = loadFont({ family: FACE, url: staticFile("fonts/nunito.ttf"), weight: "200 1000" });

export const BLACK = "#08080A";
export const WHITE = "#FFFFFF";
export const SOFT = "#A9A9B2";
export const GOLD = "#FFB63A";

/** An emulator frame: 1080 x 2400. */
export const SCREEN_W = 1080;
export const SCREEN_H = 2400;
