import cue from "./cues.json";
import type { Page } from "./Stage";
import type * as shots from "./shots";

/** What is on the phone in each shot. The recordings are of the real app; seconds are seconds in the file. */
export const PAGES: Record<keyof typeof shots, Page> = {
  arrive: { video: "four-app", start: 1.35, until: 2.2 },
  four: { video: "four-app", start: 2.3 },
  chance: { still: "q118" },
  six: { video: "six-app", start: 2.24 },
  wicket: { video: "wicket-app", start: 2.24 },
  won: { video: "won-app", start: 2.76 - (cue.won - cue.level) },
  graphs: { video: "graphs-app", start: 1.15, until: 2.22 },
  words: { video: "words-app", start: 0.6 },
  teams: { still: "home" },
  dark: { still: "live118", then: "dark118" },
};
