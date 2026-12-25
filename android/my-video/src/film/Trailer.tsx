import React from "react";
import { AbsoluteFill, Audio, Easing, Img, interpolate, OffthreadVideo, Sequence, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import cue from "./cues.json";
import { BLACK, TITLE } from "./look";
import { PAGES } from "./pages";
import * as shots from "./shots";
import { PhoneShot } from "./Stage";

export const FPS = 60;
export const TRAILER_FRAMES = Math.round(cue.length * FPS);
const f = (s: number) => Math.round(s * FPS);
const out = Easing.bezier(0.16, 1, 0.3, 1);
const held = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const ramp = (t: number, from: number, to: number, a = 0, b = 1, easing = out) => interpolate(t, [from, to], [a, b], { ...held, easing });
const useSeconds = () => useCurrentFrame() / useVideoConfig().fps;

const Beat: React.FC<React.PropsWithChildren<{ from: number; to: number }>> = ({ from, to, children }) => (
  <Sequence from={f(from)} durationInFrames={f(to) - f(from)} layout="none">{children}</Sequence>
);

/** A line of words. It comes up all together, then drifts closer, slowly enough not to be noticed. */
const Words: React.FC<React.PropsWithChildren<{ at?: number; size?: number; style?: React.CSSProperties }>> = ({ at = 0, size = 150, style, children }) => {
  const t = useSeconds();
  return <div style={{ ...TITLE, fontSize: size, opacity: ramp(t, at, at + 0.22, 0, 1, Easing.linear), transform: `scale(${1 + Math.max(0, t - at) * 0.012})`, transformOrigin: "left bottom", ...style }}>{children}</div>;
};

/** Footage, with the frame rate and trim in seconds. */
const Film: React.FC<{ name: string; start?: number; rate?: number }> = ({ name, start = 0, rate = 1 }) => (
  <OffthreadVideo muted src={staticFile(`film/${name}.mp4`)} trimBefore={f(start)} playbackRate={rate} style={{ width: "100%", height: "100%", objectFit: "cover", display: "block" }} />
);

/** The black above and below the picture, as in a cinema. */
const BAR = 100;

/** Words stand on the dark grass, under the lights and clear of the phone. */
const Side: React.FC<React.PropsWithChildren<{ x?: number }>> = ({ x = 130, children }) => <AbsoluteFill style={{ justifyContent: "flex-end", paddingLeft: x, paddingBottom: BAR + 84 }}>{children}</AbsoluteFill>;

/** The crowd's lights go down behind the words, `x` across, when there are too many of them to read against. */
const Dusk: React.FC<{ x: number }> = ({ x }) => <AbsoluteFill style={{ opacity: ramp(useSeconds(), 0.45, 0.95), background: `radial-gradient(ellipse 38% 46% at ${x}% 80%, rgba(3,3,5,.86) 25%, transparent)` }} />;

/** The phone in the ground, by name: how it is filmed is in shots.ts, what is on it is in pages.ts. */
const Held: React.FC<{ name: keyof typeof shots }> = ({ name }) => <PhoneShot shot={shots[name]} page={PAGES[name]} />;

/** A shot from the ground, with a small push so the cut into it lands. The `real-` ones are cricket as it was filmed (scripts/real-shots.sh). */
const Shot: React.FC<{ name: string; start?: number; rate?: number; fadeIn?: number }> = ({ name, start, rate, fadeIn = 0 }) => {
  const t = useSeconds();
  return <AbsoluteFill style={{ background: "#000" }}><AbsoluteFill style={{ opacity: fadeIn ? ramp(t, 0, fadeIn, 0, 1, Easing.linear) : 1, transform: `scale(${1.07 - ramp(t, 0, 0.5) * 0.05})` }}><Film name={name} start={start} rate={rate} /></AbsoluteFill></AbsoluteFill>;
};

const End: React.FC = () => {
  const t = useSeconds();
  return (
    <AbsoluteFill style={{ background: "#000", alignItems: "center", justifyContent: "center" }}>
      <div style={{ width: 400, height: 400, marginTop: -120, opacity: ramp(t, 0, 0.7, 0, 1, Easing.inOut(Easing.quad)), transform: `scale(${ramp(t, 0, 2.2, 1.08, 1)})` }}><Img src={staticFile("icon.svg")} style={{ width: "100%", height: "100%", maskImage: "radial-gradient(circle, #000 56%, transparent 69%)" }} /></div>
      <Words at={0.4} size={176} style={{ marginTop: -4, transformOrigin: "center" }}>Bouncer</Words>
      <Words at={0.7} size={66} style={{ marginTop: 20, letterSpacing: "0.09em", transformOrigin: "center", color: "#FFC24A" }}>Live cricket, ball by ball</Words>
      <Words at={1.0} size={48} style={{ marginTop: 26, letterSpacing: "0.16em", transformOrigin: "center", color: "#B9BCC4" }}>For Android</Words>
      <AbsoluteFill style={{ background: "#000", opacity: ramp(t, cue.length - cue.end - 0.7, cue.length - cue.end - 0.05, 0, 1, Easing.linear) }} />
    </AbsoluteFill>
  );
};

export const Trailer: React.FC = () => (
  <AbsoluteFill style={{ background: BLACK }}>
    <Audio src={staticFile("film/score.m4a")} />
    <Beat from={cue.wait} to={cue.swing}><Shot name="real-wait" fadeIn={0.45} /></Beat>
    <Beat from={cue.swing} to={cue.phone}><Shot name="real-drive" /></Beat>
    <Beat from={cue.wait} to={cue.swing}><Side x={1290}><Words at={0.1}>India v<br />Pakistan</Words></Side></Beat>
    <Beat from={cue.phone} to={cue.four}><Held name="arrive" /><Side><Words at={0.4}>35 to win,<br />13 balls left</Words></Side></Beat>
    <Beat from={cue.four} to={cue.fourOut}><Shot name="four" /></Beat>
    <Beat from={cue.fourOut} to={cue.chance}><Held name="four" /><Side x={1090}><Words at={0.15}>Every ball<br />as it lands</Words></Side></Beat>
    <Beat from={cue.chance} to={cue.eyes1}><Held name="chance" /></Beat>
    <Beat from={cue.eyes1} to={cue.odds}><Shot name="real-eyes1" /></Beat>
    <Beat from={cue.odds} to={cue.mull1}><Held name="odds" /></Beat>
    <Beat from={cue.mull1} to={cue.bat - 0.62}><Shot name="real-mull" /></Beat>
    <Beat from={cue.bat - 0.62} to={cue.gasp}><Shot name="real-strike" /></Beat>
    <Beat from={cue.gasp} to={cue.cheer}><Shot name="real-gasp" /></Beat>
    <Beat from={cue.cheer} to={cue.sixOut}><Shot name="real-cheer" /></Beat>
    <Beat from={cue.sixOut} to={cue.wicket}><Held name="six" /><Side><Words at={1.55} size={132}>And a no-ball.<br />Win chance<br />3% to 64%</Words></Side></Beat>
    <Beat from={cue.wicket} to={cue.roar}><Shot name="wicket" /></Beat>
    <Beat from={cue.roar} to={cue.wicketOut}><Shot name="real-stand" /></Beat>
    <Beat from={cue.wicketOut} to={cue.eyes2}><Held name="wicket" /><Side><Words at={1.5}>2 to win,<br />1 ball left</Words></Side></Beat>
    <Beat from={cue.eyes2} to={cue.need2}><Shot name="real-eyes2" /></Beat>
    <Beat from={cue.need2} to={cue.mull2}><Held name="need2" /></Beat>
    <Beat from={cue.mull2} to={cue.bowl}><Shot name="real-mull2" /></Beat>
    <Beat from={cue.bowl} to={cue.ball}><Shot name="real-bowl" /></Beat>
    <Beat from={cue.ball} to={cue.wide}><Shot name="real-ball" /></Beat>
    <Beat from={cue.wide} to={cue.eyes3}><Held name="wide" /></Beat>
    <Beat from={cue.wide} to={cue.wide + 2.25}><Side><Words at={0.15} size={270}>Wide</Words></Side></Beat>
    <Beat from={cue.wide + 2.4} to={cue.eyes3}><Side><Words>Scores<br />level</Words></Side></Beat>
    <Beat from={cue.eyes3} to={cue.need1}><Shot name="real-eyes3" /></Beat>
    <Beat from={cue.need1} to={cue.last}><Held name="need1" /></Beat>
    <Beat from={cue.last} to={cue.won}><Shot name="real-last" /></Beat>
    <Beat from={cue.won} to={cue.fans}><Held name="won" /><Dusk x={80} /><Side x={1190}><Words at={0.75}>Off the<br />last ball</Words></Side></Beat>
    <Beat from={cue.fans} to={cue.tour}><Shot name="real-won" /></Beat>
    <Beat from={cue.tour} to={cue.words}><Held name="graphs" /><Side><Words at={1.25}>See where<br />it turned</Words></Side></Beat>
    <Beat from={cue.words} to={cue.teams}><Held name="words" /><Side x={1190}><Words>Every ball<br />in words</Words></Side></Beat>
    <Beat from={cue.teams} to={cue.end}><Held name="teams" /><Side><Words>Your teams<br />first</Words></Side></Beat>
    <Beat from={cue.end} to={cue.length}><End /></Beat>
    <AbsoluteFill style={{ borderTop: `${BAR}px solid #000`, borderBottom: `${BAR}px solid #000` }} />
  </AbsoluteFill>
);
