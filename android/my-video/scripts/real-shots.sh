#!/bin/sh
# Cuts the real cricket in the trailer out of one Creative Commons video (public/film/sixes.mp4) and puts it under our
# lights: the channel's logo cropped off the left, the grass taken down to night, warm and grainy like the 3D shots.
#   "India vs Pakistan | Hong Kong Sixes 2026 | 30th October", Cricket Hong Kong, China, Creative Commons Attribution
#   https://www.youtube.com/watch?v=tpL1RJV0WgA   (the credit goes in our video's description: see the README)
# Every frame shown is one that was filmed: smoothing 25 a second up to 60 leaves scraps of bat hanging in the air.
set -e
cd "$(dirname "$0")/../public/film"
# name, first and last second, top of the crop, any extra filter, then how much of the frame to keep and its left edge
cut() {
  ffmpeg -nostdin -v error -y -ss "$2" -to "$3" -i sixes.mp4 -an -vf "crop=iw*${6:-0.86}:ih*${6:-0.86}:iw*${7:-0.14}:ih*$4,setpts=PTS-STARTPTS,${5}huesaturation=colors=g+y:saturation=-0.55:intensity=-0.28:strength=2,scale=1920:1080:flags=lanczos,unsharp=5:5:0.5,curves=r='0/0 0.2/0.12 0.5/0.48 0.8/0.84 1/0.99':g='0/0 0.2/0.135 0.5/0.465 0.8/0.81 1/0.98':b='0/0.03 0.2/0.17 0.5/0.465 0.8/0.77 1/0.94',vignette=PI/4.8,noise=alls=7:allf=t,format=yuv420p" -r 60 -c:v libx264 -crf 12 -preset fast "real-$1.mp4"
}
# The shots with the pitch in them were filmed by day: less colour and less light, to sit beside the night.
DUSK="eq=saturation=0.72:brightness=-0.035:gamma=0.86,"
# Runs in the background three at a time; any that fails stops the script.
pids=""
go() { cut "$@" & pids="$pids $!"; }
done_all() { for p in $pids; do wait "$p"; done; pids=""; }
go wait 0.00 1.20 0.03
go strike 3.92 4.96 0 "$DUSK"
go drive 12.08 12.96 0 "$DUSK"
done_all
go gasp 23.00 23.40 0.05 "setpts=1.28*PTS,"
# Both ends of the stand, and the green flag going up: the wicket.
go stand 11.20 12.04 0.02
go cheer 7.52 8.56 0.02
done_all
# The faces between the balls: the batter's eyes behind the grille (three different moments), a Pakistan player thinking.
FACE="eq=gamma=1.32:saturation=0.8,"
go eyes1 0.36 0.80 0.17 "setpts=1.25*PTS,$FACE" 0.36 0.42
go eyes2 0.80 1.20 0.15 "setpts=1.35*PTS,$FACE" 0.36 0.44
go eyes3 0.04 0.40 0.20 "setpts=1.3*PTS,$FACE" 0.32 0.40
done_all
go mull 1.44 1.64 0.12 "setpts=2.9*PTS,eq=saturation=0.62:gamma=1.0:brightness=-0.02," 0.46 0.15
go mull2 1.44 1.64 0.15 "setpts=2.9*PTS,eq=saturation=0.62:gamma=1.05:brightness=-0.02," 0.32 0.19
# The wide: the boots of Pakistan's bowler come down as he lets it go, then the ball on its way, before any bat is near it.
go bowl 3.48 3.70 0.56 "setpts=2.4*PTS,$DUSK" 0.38 0.56
go ball 4.08 4.30 0.50 "setpts=2*PTS,$DUSK" 0.44 0.22
done_all
# The last ball, lofted over the bowler.
go last 12.48 12.84 0.02 "setpts=1.5*PTS,eq=saturation=0.8," 0.74 0.24
# The same fans as `cheer`, closer in.
go won 7.68 8.56 0.10 "setpts=1.3*PTS," 0.56 0.26
done_all
