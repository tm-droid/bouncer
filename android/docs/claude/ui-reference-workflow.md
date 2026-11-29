# UI reference and feedback workflow

Borrowed from a build-with-Claude video (Nov 2026): give the reference *flow*, not one screenshot,
and ask for changes with a recording instead of a marked-up still.

## Before a UI change: the reference flow
- The spec is `other-apps/cricbuzz|cricinfo|cricket guru` and `design/stitch-mocks/`
  (`.claude/rules/design-system.md`, "Density"). Read the matching captures first.
- A still shows a layout, not what a tap does. When the change is about flow or motion (a
  wicket arriving, a tab switch, a result), record the same moment in Cricbuzz or Cricinfo and
  pass it through the script below, so the comparison is frame against frame.

## Asking for a change: record, then narrate
1. Record the app doing the thing: `adb shell screenrecord --time-limit 30 /sdcard/f.mp4`, then
   `adb pull /sdcard/f.mp4`; or macOS Cmd-Shift-5 on the emulator window.
2. `tools/ui-feedback-frames.sh f.mp4` (2 fps; `tools/ui-feedback-frames.sh f.mp4 4` for fast
   motion). It prints the output folder: `contact_sheet.png` plus `frame_NNN.png` at 720px.
3. In chat give the folder path and say what is wrong, citing frame numbers
   ("frame 7: the chip covers the series name"). macOS dictation works for this.
   Claude reads the contact sheet first and opens single frames only where needed.

## What not to borrow
The video's app is a habit tracker whose motion is decoration (idle mascot, wiggling buttons,
tilt-follow). Bouncer's motion reports state changes only; event moments live in
`EventMomentV2`. Do not add idle or sensor-driven motion.
