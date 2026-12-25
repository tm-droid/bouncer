# Bouncer trailer and store pictures

A [Remotion](https://remotion.dev) project for the YouTube and Google Play trailer, the Play phone
screenshots and the Play banner. Every phone in them shows the real app, filmed on the emulator while it
replayed the last overs of India v Pakistan, Melbourne, 23 October 2022. Nothing in a phone is drawn here.

## What makes what

| Part | Source |
|---|---|
| The edit (1920x1080, 60 fps) | `src/film/Trailer.tsx`, cut to the times in `src/film/cues.json` |
| Sound | `scripts/soundtrack.mjs`, made from arithmetic so there is no licence to clear, placed by the same `cues.json` |
| Cricket shots | `src/moment/*`: three.js, filmed through `film.ts` (motion blur, depth of field, beams, grain) |
| The batter | `scripts/batter/*`: a MakeHuman body (CC0) from the `anny` package, posed after Muybridge's photographs of a cover drive, with his clothes simulated by Blender's engine |
| The stumps' flight | `scripts/wicket-physics.mjs` (Rapier) writes `src/moment/wicket.json` |
| App recordings and screens | `public/film/*-app.mp4`, `public/shots/*` |
| Screenshots and banner | `src/store/*` |

The look is four things and no more: backlight, light beams, shallow focus, grain. All cricket footage is
rendered. Real broadcast clips belong to the ICC and would be claimed on YouTube.

## Commands

```bash
npm i
npm run lint
node scripts/soundtrack.mjs                 # public/film/score.m4a
sh scripts/batter/make.sh ~/bouncer-batter   # the batter into public/film (about 20 min, once)
npm run shots                               # the 3D shots and backdrops into public/film (about 10 min)
npm run trailer                             # out/trailer.mp4 (about 6 min)
npm run screenshots                         # out/store: 8 phone screenshots and the banner
```

`.github/workflows/render-video.yml` does the batter and the shots on GitHub's machines instead: push a branch
called `render/...` with a `render.json` beside this file, such as
`{"cloth": true, "shots": ["swing", "hit"], "plain": ["six-wide"]}`, then `gh run download`. The repo is public, so
is anything pushed there.

The batter, rendered shots, backdrops and sound are not in git: the first commands make them again.
Upload the trailer to YouTube, then paste its link into Play Console, Store listing, Video.
