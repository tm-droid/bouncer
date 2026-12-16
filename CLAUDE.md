# CLAUDE.md

Bouncer: a cricket app (live scores, AI ball commentary, win probability, widgets) on an Appwrite backend. Overview: `android/README.md`.

## Targets
- **Android (`android/`) is the only shipping target.** Its rules, commands and git/deploy flow are in `android/CLAUDE.md`. Read it before any work.
- **iOS (`ios/`) is deferred.** Don't plan, fix, build or test iOS unless asked. If you notice something about iOS, note it in one line in your report and move on.

## Starting at the repo root
- `android/.claude/` (hooks, `rules/*.md`, skills) only loads when a session starts in `android/`. From the root, open the `android/.claude/rules/*.md` file that matches the feature yourself, and follow the release-notes rule by hand (a commit touching `android/app/src/main/` must update `android/distribution/whatsnew/whatsnew-en-US`).
- Some commands in `android/CLAUDE.md` use Mac paths (detekt's JDK under `~/Library`, `/opt/homebrew/bin/sentry-cli`). On Linux use a local JDK 21 or older, and report what's missing rather than guess.

## Docs
- `android/docs/architecture.md`: structure and spec index.
- `android/docs/claude/*.md`: git/CI, build tooling, env and secrets, code style, skills.
- `docs/going-public.md`: secrets scan and readiness to make the repo public.
- CI: `.github/workflows/` (`ci.yml` gates the Play upload).
