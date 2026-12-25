# Bouncer trailer and store pictures

A [Remotion](https://remotion.dev) project for the YouTube and Google Play trailer, the Play phone
screenshots and the Play banner. Every phone in them shows the real app, filmed on the emulator while it
replayed the last overs of India v Pakistan, Melbourne, 23 October 2022. Nothing in a phone is drawn here.

## What makes what

| Part | Source |
|---|---|
| The edit (1920x1080, 60 fps) | `src/film/Trailer.tsx`, cut to the times in `src/film/cues.json` |
| Sound | `scripts/soundtrack.mjs`, made from arithmetic so there is no licence to clear, placed by the same `cues.json` |
| The four, the wicket and the grounds | `src/moment/*`: three.js, filmed through `film.ts` (motion blur, depth of field, beams, grain) |
| Real cricket | `scripts/real-shots.sh` cuts and grades `public/film/sixes.mp4` (below) into `real-*.mp4` |
| The wicket's flight | `scripts/wicket-physics.mjs` (Rapier) writes `src/moment/wicket.json` (stumps flying, for the store pictures); with `stumping`, `stumping.json` (bails only, for the trailer: it was a stumping, though here a ball takes them and not the keeper) |
| App recordings and screens | `public/film/*-app.mp4`, `public/shots/*` |
| Screenshots and banner | `src/store/*` |

The look: backlight, light beams, shallow focus, grain, cold darks (`GRADE` in `src/film/look.ts`) and a
wide film frame. Titles are Barlow Condensed capitals ([OFL](https://github.com/jpt/barlow)): the app's round
face looked machine-made at that size, so it stays inside the app and on the ball and rope.

The YouTube thumbnail is the app's ring behind a real batter: [a photo by Yogendra Singh](https://unsplash.com/photos/cricket-batsman-hitting-ball-on-field-dE3exzmYlKc)
under the [Unsplash License](https://unsplash.com/license) (free to use, credit optional). Save it as `public/film/epic.jpg` (not in git);
`scripts/thumb-cutout.sh` cuts him out and lights him gold (macOS only). It must say Bouncer first, not the match.

The batters and the fans are real, from ["India vs Pakistan | Hong Kong Sixes 2026 | 30th October"](https://www.youtube.com/watch?v=tpL1RJV0WgA)
by Cricket Hong Kong, China, under [Creative Commons Attribution](https://creativecommons.org/licenses/by/4.0/)
(checked on YouTube, 25 December 2026). Its music, titles and logo are not used. The licence asks for credit, so
the video's description must carry this line (it is not in the picture):

> Match footage: "India vs Pakistan | Hong Kong Sixes 2026 | 30th October" by Cricket Hong Kong, China, https://www.youtube.com/watch?v=tpL1RJV0WgA, licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Cropped, regraded and cut.

What eight critics (India and Pakistan fans, a newcomer, an editor and others) changed, worth keeping: fans must belong to the side
that is cheering; the story never goes back after the win; every phone shot in the chase says what is needed; nothing on
screen may contradict the commentary; no "Google Play" on the end card until anyone can install it from there.

The score is one dark orchestral piece from the first ball to the name (D minor, one figure in the low strings). No pop drums,
claps or plucks when the app comes up: they made it feel like another film.

Never use ICC, IPL or BBL broadcast clips: they would be claimed on YouTube.

## Commands

```bash
npm i
npm run lint
node scripts/soundtrack.mjs                 # public/film/score.m4a
sh scripts/real-shots.sh                    # the real shots into public/film, from sixes.mp4
sh scripts/thumb-cutout.sh                  # the thumbnail's batter, from epic.jpg
npm run shots                               # the 3D shots into public/film (about 5 min)
npm run trailer                             # out/trailer.mp4 (about 7 min)
node scripts/flash-check.mjs                # the fast cuts stay under three flashes a second (WCAG 2.3.1)
npm run screenshots                         # out/store: 8 phone screenshots, the banner and the YouTube thumbnail
```

`.github/workflows/render-video.yml` does the 3D shots on GitHub's machines instead: push a branch
called `render/...` with a `render.json` beside this file, such as
`{"shots": ["four", "wicket"]}`, then `gh run download <id>` and move `shot-*/*.mp4` into
`public/film/`. The repo is public, so is anything pushed there.

The clip, the shots and the sound are not in git: the first commands make all but the clip and the thumbnail photo again.
Upload the trailer to YouTube, then paste its link into Play Console, Store listing, Video.
