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
const Side: React.FC<React.PropsWithChildren<{ right?: boolean }>> = ({ right, children }) => <AbsoluteFill style={{ justifyContent: "flex-end", paddingLeft: right ? 1090 : 130, paddingBottom: BAR + 84 }}>{children}</AbsoluteFill>;

/** The phone in the ground, by name: how it is filmed is in shots.ts, what is on it is in pages.ts. */
const Held: React.FC<{ name: keyof typeof shots }> = ({ name }) => <PhoneShot shot={shots[name]} page={PAGES[name]} />;

/** A shot from the ground, with a small push so the cut into it lands. The `real-` ones are cricket as it was filmed (scripts/real-shots.sh). */
const Shot: React.FC<{ name: string; start?: number; rate?: number; fadeIn?: number }> = ({ name, start, rate, fadeIn = 0 }) => {
  const t = useSeconds();
  return <AbsoluteFill style={{ background: "#000" }}><AbsoluteFill style={{ opacity: fadeIn ? ramp(t, 0, fadeIn, 0, 1, Easing.linear) : 1, transform: `scale(${1.07 - ramp(t, 0, 0.5) * 0.05})` }}><Film name={name} start={start} rate={rate} /></AbsoluteFill></AbsoluteFill>;
};

const TOUR = [
  { name: "graphs", words: <>See where<br />it turned</> },
  { name: "words", words: <>Every ball<br />in words</>, right: true },
  { name: "teams", words: <>Your teams<br />first</> },
  { name: "dark", words: "Light or dark" },
] as const;

const End: React.FC = () => {
  const t = useSeconds();
  return (
    <AbsoluteFill style={{ background: "#000", alignItems: "center", justifyContent: "center" }}>
      <div style={{ width: 430, height: 430, marginTop: -150, opacity: ramp(t, 0, 0.7, 0, 1, Easing.inOut(Easing.quad)), transform: `scale(${ramp(t, 0, 2.2, 1.08, 1)})` }}><Img src={staticFile("icon.svg")} style={{ width: "100%", height: "100%", maskImage: "radial-gradient(circle, #000 56%, transparent 69%)" }} /></div>
      <Words at={0.45} size={176} style={{ marginTop: 6, transformOrigin: "center" }}>Bouncer</Words>
      <Words at={0.8} size={44} style={{ marginTop: 22, letterSpacing: "0.14em", transformOrigin: "center", color: "#B9BCC4" }}>Cricket, live and ball by ball</Words>
      <AbsoluteFill style={{ background: "#000", opacity: ramp(t, cue.length - cue.end - 0.7, cue.length - cue.end - 0.05, 0, 1, Easing.linear) }} />
    </AbsoluteFill>
  );
};

export const Trailer: React.FC = () => (
  <AbsoluteFill style={{ background: BLACK }}>
    <Audio src={staticFile("film/score.m4a")} />
    <Beat from={cue.wait} to={cue.swing}><Shot name="real-wait" fadeIn={0.45} /></Beat>
    <Beat from={cue.swing} to={cue.black}><Shot name="real-drive" /></Beat>
    <Beat from={cue.black + 0.25} to={cue.phone}><AbsoluteFill style={{ alignItems: "center", justifyContent: "center" }}><Words size={176} style={{ transformOrigin: "center" }}>India v Pakistan</Words></AbsoluteFill></Beat>
    <Beat from={cue.phone} to={cue.four}><Held name="arrive" /><Side><Words at={0.7}>Two overs<br />left</Words></Side></Beat>
    <Beat from={cue.four} to={cue.fourOut}><Shot name="four" /></Beat>
    <Beat from={cue.fourOut} to={cue.chance}><Held name="four" /><Side right><Words at={0.15}>Every ball<br />as it lands</Words></Side></Beat>
    <Beat from={cue.chance} to={cue.bat - 0.62}><Held name="chance" /></Beat>
    <Beat from={cue.bat - 0.62} to={cue.gasp}><Shot name="real-strike" /></Beat>
    <Beat from={cue.gasp} to={cue.cheer}><Shot name="real-gasp" /></Beat>
    <Beat from={cue.cheer} to={cue.sixOut}><Shot name="real-cheer" /></Beat>
    <Beat from={cue.sixOut} to={cue.wicket}><Held name="six" /><Side><Words at={1.75}>3% to 64%<br />in one ball</Words></Side></Beat>
    <Beat from={cue.wicket} to={cue.roar}><Shot name="wicket" /></Beat>
    <Beat from={cue.roar} to={cue.wicketOut}><Shot name="real-roar" /></Beat>
    <Beat from={cue.wicketOut} to={cue.level}><Held name="wicket" /></Beat>
    <Beat from={cue.level} to={cue.arms}><Held name="won" /></Beat>
    <Beat from={cue.arms} to={cue.tour}><Shot name="real-arms" /></Beat>
    {TOUR.map((stop, i) => (
      <Beat key={stop.name} from={cue.tour + i * cue.tourBeat} to={i === TOUR.length - 1 ? cue.end : cue.tour + (i + 1) * cue.tourBeat}>
        <Held name={stop.name} /><Side right={"right" in stop}><Words>{stop.words}</Words></Side>
      </Beat>
    ))}
    <Beat from={cue.end} to={cue.length}><End /></Beat>
    <AbsoluteFill style={{ borderTop: `${BAR}px solid #000`, borderBottom: `${BAR}px solid #000` }} />
  </AbsoluteFill>
);
