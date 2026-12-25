#!/bin/sh
# Takes the batter with his bat up out of the match clip (public/film/sixes.mp4, 1.0 s in) for the YouTube thumbnail
# (macOS only: it uses the system's own subject detection). Writes real-raise.png (the whole frame) and real-raise-cut.png
# (him alone, without the bat: its outline is in src/store/index.tsx).
set -e
cd "$(dirname "$0")"; tmp=$(mktemp -d); film=../public/film
swiftc -O cutout.swift -o "$tmp/cutout"
ffmpeg -nostdin -v error -y -ss 1.0 -i "$film/sixes.mp4" -frames:v 1 -vf "scale=2880:-1:flags=lanczos" "$tmp/p.png"; "$tmp/cutout" "$tmp/p.png"
# A smooth edge, and lit warm like the ring behind him.
ffmpeg -nostdin -v error -y -i "$tmp/p.png" -i "$tmp/p-cut.png" -filter_complex "
  [1]alphaextract,format=gray,erosion,erosion,gblur=sigma=3,lutyuv=y='clip((val-130)*4,0,255)',gblur=sigma=1[m];
  [0]format=gbrp,curves=r='0/0 0.25/0.22 0.5/0.55 0.75/0.84 1/1':g='0/0 0.25/0.18 0.5/0.47 0.75/0.75 1/0.95':b='0/0.01 0.25/0.16 0.5/0.40 0.75/0.64 1/0.84',unsharp=7:7:0.5,split[p][q];
  [p][m]alphamerge[o]" -map "[o]" -frames:v 1 "$film/real-raise-cut.png" -map "[q]" -frames:v 1 "$film/real-raise.png"
