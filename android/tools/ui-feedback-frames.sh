#!/usr/bin/env bash
# Turn a screen recording into frames Claude can read: a contact sheet for the overview and
# numbered frames for detail. Usage: tools/ui-feedback-frames.sh <video> [fps] [out_dir]
#   fps      frames sampled per second (default 2)
#   out_dir  default: a new temp dir; its path is printed last
# Record with `adb shell screenrecord /sdcard/f.mp4` (then `adb pull`) or macOS Cmd-Shift-5.
set -euo pipefail

video="${1:?usage: ui-feedback-frames.sh <video> [fps] [out_dir]}"
fps="${2:-2}"
out="${3:-$(mktemp -d "${TMPDIR:-/tmp}/ui-feedback.XXXXXX")}"
command -v ffmpeg >/dev/null || { echo "ffmpeg not found (brew install ffmpeg)" >&2; exit 1; }
[[ -f "$video" ]] || { echo "no such file: $video" >&2; exit 1; }
mkdir -p "$out"

# 720px tall keeps a phone frame readable at a fraction of a full screenshot's tokens.
ffmpeg -hide_banner -loglevel error -i "$video" \
  -vf "fps=${fps},scale=-2:720" "$out/frame_%03d.png"

count=$(find "$out" -name 'frame_*.png' | wc -l | tr -d ' ')
cols=6
rows=$(( (count + cols - 1) / cols ))
# One sheet of every frame, each 240px tall, so the whole flow is visible in one image.
ffmpeg -hide_banner -loglevel error -framerate 1 -i "$out/frame_%03d.png" \
  -vf "scale=-2:240,tile=${cols}x${rows}:padding=4:color=white" -frames:v 1 "$out/contact_sheet.png"

echo "$count frames at ${fps} fps"
echo "$out"
