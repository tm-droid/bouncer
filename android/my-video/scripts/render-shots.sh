#!/bin/sh
# Films every 3D shot and backdrop the trailer uses, one at a time: each needs the whole graphics chip.
set -e
cd "$(dirname "$0")/.."
for c in swing hit six-wide four-wide wicket-wide; do
  npx remotion render src/moment/index.tsx $c "public/film/${c%-wide}.mp4" --gl=angle --concurrency=1 --codec=h264 --crf=12 --image-format=png --log=error
done
for c in board centre right left; do
  npx remotion still src/moment/index.tsx "behind-$c" "public/film/behind-$c.png" --gl=angle --log=error
done
