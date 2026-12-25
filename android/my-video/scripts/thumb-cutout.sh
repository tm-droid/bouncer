#!/bin/sh
# Cuts the batter out of real-batter.png for the YouTube thumbnail (macOS only: it uses the system's own subject detection).
# Writes real-batter-cut.png, and real-batter-rim.png: the edge that faces the ring behind him.
set -e
cd "$(dirname "$0")"; here=$PWD; tmp=$(mktemp -d); film=../public/film
swiftc -O cutout.swift -o "$tmp/cutout"
cp "$film/real-batter.png" "$tmp/b.png"; "$tmp/cutout" "$tmp/b.png"
# The system's mask is coarse: it is smoothed everywhere but at the helmet's grille, which is thin.
ffmpeg -nostdin -v error -y -i "$tmp/b.png" -i "$tmp/b-cut.png" -filter_complex "
  [1]format=rgba,alphaextract,format=gray,split[m0][m1];
  [m0]gblur=sigma=9,lutyuv=y='clip((val-138)*6,0,255)',gblur=sigma=1[soft];[m1]erosion,gblur=sigma=2,lutyuv=y='clip((val-90)*2.2,0,255)',crop=410:330:890:390[grille];
  [soft][grille]overlay=890:390,format=gray,split=3[a][a1][a2];
  [0]format=rgb24[p];[p][a]alphamerge[cut];
  [a1]split[s0][s1];[s1]crop=iw-14:ih:14:0,pad=iw+14:ih:0:0:black[s2];[s0][s2]blend=all_mode=subtract,gblur=sigma=5[r];
  [r][a2]blend=all_mode=multiply,format=gray[rm];color=white:s=2560x1440,format=rgb24[w];[w][rm]alphamerge=shortest=1[rim]" \
  -map "[cut]" -frames:v 1 "$film/real-batter-cut.png" -map "[rim]" -frames:v 1 "$film/real-batter-rim.png"
