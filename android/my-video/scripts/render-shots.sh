#!/bin/sh
# Films the trailer's two 3D shots, one at a time: each needs the whole graphics chip.
set -e
cd "$(dirname "$0")/.."
for c in four wicket; do
  npx remotion render src/moment/index.tsx $c "public/film/$c.mp4" --gl=angle --concurrency=1 --codec=h264 --crf=12 --image-format=png --log=error
done
