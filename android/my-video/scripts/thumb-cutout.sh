#!/bin/sh
# Takes the batter, and the dust off his bat, out of public/film/epic.jpg for the YouTube thumbnail
# (macOS only: it uses the system's own subject detection). Writes epic-cut.png and epic-dust.png.
set -e
cd "$(dirname "$0")"; tmp=$(mktemp -d); film=../public/film
swiftc -O cutout.swift -o "$tmp/cutout"
sips -Z 3000 -s format png "$film/epic.jpg" --out "$tmp/p.png" >/dev/null; "$tmp/cutout" "$tmp/p.png"
# The batter: a smooth edge, lit warm, with the lime on his gloves turned to gold (red is never less than green).
ffmpeg -nostdin -v error -y -i "$tmp/p.png" -i "$tmp/p-cut.png" -filter_complex "
  [1]alphaextract,format=gray,erosion,erosion,erosion,erosion,gblur=sigma=6,lutyuv=y='clip((val-140)*4,0,255)',gblur=sigma=1.2[m];
  [0]format=gbrp,geq=r='max(r(X,Y),min(255,g(X,Y)*1.22))':g='g(X,Y)':b='b(X,Y)',format=rgb24,huesaturation=colors=y:saturation=-0.4:strength=2,huesaturation=colors=r:saturation=-0.3,curves=r='0/0.01 0.25/0.25 0.5/0.56 0.75/0.85 1/1':g='0/0.01 0.25/0.205 0.5/0.475 0.75/0.75 1/0.96':b='0/0.015 0.25/0.16 0.5/0.37 0.75/0.62 1/0.86',unsharp=7:7:0.6[p];
  [p][m]alphamerge" -frames:v 1 "$film/epic-cut.png"
# The dust: whatever is darker than the sky just around it, lit gold.
ffmpeg -nostdin -v error -y -i "$tmp/p.png" -filter_complex "
  [0]format=gray,split[a][b];[b]gblur=sigma=26[s];[a][s]blend=all_expr='clip((B-A-9)*5,0,255)',format=gray[d];
  color=0xFFC873:s=2000x3000,format=rgb24[g];[g][d]alphamerge=shortest=1" -frames:v 1 "$film/epic-dust.png"
