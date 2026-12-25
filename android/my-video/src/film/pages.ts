import type { Page } from "./Stage";
import { LIT } from "./look";
import type * as shots from "./shots";

/** What is on the phone in each shot. The recordings are of the real app; seconds are seconds in the file. */
export const PAGES: Record<keyof typeof shots, Page> = {
  arrive: { video: "four-app", start: 1.35, until: 2.2 },
  four: { video: "four-app", start: 2.3 },
  chance: { still: "q118" },
  six: { video: "six-app", start: 2.24 },
  wicket: { video: "wicket-app", start: 2.24 },
  odds: { still: "q118" },
  need2: { still: "need2" },
  wide: { video: "wide-app", start: 0.56 },
  need1: { still: "need1" },
  won: { video: "won-app", start: 2.76 - LIT },
  // The tour is in the dark, like the ground it is held up in.
  graphs: { still: "dark-graphs" },
  words: { still: "dark-comm" },
  teams: { still: "dark-home" },
};
