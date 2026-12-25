#!/bin/sh
# Cuts the real cricket in the trailer out of one Creative Commons video (public/film/sixes.mp4) and puts it under our
# lights: the channel's logo cropped off the left, the grass taken down to night, warm and grainy like the 3D shots.
#   "India vs Pakistan | Hong Kong Sixes 2026 | 30th October", Cricket Hong Kong, China, Creative Commons Attribution
#   https://www.youtube.com/watch?v=tpL1RJV0WgA   (the credit goes in our video's description: see the README)
# Every frame shown is one that was filmed: smoothing 25 a second up to 60 leaves scraps of bat hanging in the air.
set -e
cd "$(dirname "$0")/../public/film"
# name, first and last second, top of the crop (0 to 0.14), and any extra filter
cut() {
  ffmpeg -nostdin -v error -y -ss "$2" -to "$3" -i sixes.mp4 -an -vf "crop=iw*0.86:ih*0.86:iw*0.14:ih*$4,setpts=PTS-STARTPTS,${5}huesaturation=colors=g:saturation=-0.6:intensity=-0.35:strength=3,scale=1920:1080:flags=lanczos,unsharp=5:5:0.6,hue=s=0.72,curves=all='0/0 0.22/0.12 0.55/0.49 0.85/0.89 1/1',colorbalance=rs=.02:bs=-.02:rm=.05:bm=-.05:rh=.06:gh=.02:bh=-.08,vignette=PI/4.8,noise=alls=7:allf=t,format=yuv420p" -r 60 -c:v libx264 -crf 12 -preset fast "real-$1.mp4"
}
# Runs in the background three at a time; any that fails stops the script.
pids=""
go() { cut "$@" & pids="$pids $!"; }
done_all() { for p in $pids; do wait "$p"; done; pids=""; }
go wait 0.00 1.20 0.03
go strike 3.92 4.96 0
go drive 12.08 12.96 0
done_all
go gasp 23.00 23.40 0.05 "setpts=1.28*PTS,"
go roar 6.28 7.44 0.05
go cheer 7.52 8.56 0.02
done_all
go arms 25.64 26.44 0.05 "eq=gamma=1.4,"
done_all
