# CLAUDE.md

# Bouncer Android App

Cricket live-scoring, match analytics and team management app. Kotlin/Compose, Appwrite backend (functions hold all provider API keys), Sentry. Package `com.tanush.bouncer`, module `:app`, sources in `app/src/main/kotlin/com/tanush/bouncer/` (`ui/`, `viewmodels/`, `managers/`, `data/`, `network/`, `services/`, `analysis/`, `liveactivity/`). The git root is the parent folder `Bouncer/` (also holds `ios/` and `.github/workflows/ci.yml`); this folder is `android/`.

## Rules
- Find the root cause before patching. Never suppress or filter errors (Sentry filters, swallowing try/catch) to hide a bug. When a bug spans many items, search for ALL occurrences before calling it fixed.
- An audit = read the code. After a change you can see on screen, run the real app on the emulator and look at that screen (`verify` skill at the repo root: `../.claude/skills/verify/SKILL.md`). Never substitute mocks for real screens driven by the real ViewModels.
- Audit-then-fix: trace transitive/build-classpath deps too, and verify each fix resolves the issue.
- V2 naming: active screens carry the `V2` suffix; do not recreate deleted V1 files (see `docs/claude/code-style.md`).
- Never delete manifest-registered classes or WorkManager workers on grep evidence alone. Do not reintroduce proguard keeps for models/DTOs or the blanket `-keep class com.tanush.bouncer.** { *; }`.
- detekt `maxIssues: 0`: new/modified code must be clean; never re-baseline touched files (`app/config/detekt.yml`, `app/config/detekt-baseline.xml`).
- Appwrite: prefer the MCP server over CLI push. No provider API keys belong in the app or in `local.properties`; they live in the Appwrite function environments. Verify env vars are set, do not assume.

## Commands (run from `android/`)
```bash
cp local.properties.template local.properties   # ids/DSN are prefilled; only SENTRY_USER_AUTH_TOKEN and release-signing values are secrets
./gradlew installDebug                           # install on emulator/device
./gradlew testDebugUnitTest --tests "*MatchUtilsTest"   # single test (--tests fails on aggregate `test`)
./gradlew test                                   # all unit tests
./gradlew lintDebug                              # run with detekt before every push
./gradlew detekt "-Dorg.gradle.java.home=$HOME/Library/Java/JavaVirtualMachines/jbr-21.0.10/Contents/Home"   # detekt 1.23 crashes on JDK 25; needs JDK <=21
./gradlew assembleDebug -PenableComposeCompilerReports   # Compose metrics
cd appwrite/functions/<name> && npm test         # function tests (node --test); functions: api, match-commentary-prune, match-sync, train-win-probability
```
Release builds need `sentry-cli` at `/opt/homebrew/bin/sentry-cli` (see `docs/claude/build-tooling.md`). `./gradlew clean build` only if the cache is corrupted.

## Git & Deploy
- "push" = `git push` to main. Never open a PR unless asked.
- Before pushing: unit tests, `lintDebug` and detekt must pass. CI (`../.github/workflows/ci.yml`) gates the Play upload on them plus every function's `node --test`.
- Every push to main uploads to Play with `distribution/whatsnew/whatsnew-en-US` as "What's new". A commit touching `app/src/main/` must update it (<=500 chars, user-facing); `.claude/hooks/release-notes-check.sh` blocks the commit otherwise (`SKIP_RELEASE_NOTES=1` only when nothing user-visible changed).
- Before force-pushing, check the SHA matches the intended fix. After deploys, verify the change is actually live (hardcoded dates, cache, hydration).

## Reference docs (read when relevant)
- `docs/architecture.md`: cross-module structure, dependencies, spec index. Read before large features.
- `docs/claude/git-ci.md`: pushing, CI, release notes, force-update, Play upload.
- `docs/claude/build-tooling.md`: detekt, release builds (JDK, sentry-cli).
- `docs/claude/env-secrets.md`: Appwrite queries/config, env vars.
- `docs/claude/code-style.md`: writing code, deleting apparently dead code.
- `docs/claude/skills.md`: skill/workflow per task.
- `.claude/rules/*.md`: feature-level rules (Appwrite functions, win probability, scraping, widgets, testing...), auto-load by path in Claude Code; open the matching file manually in Codex.
- `agents/data.md`, `agents/ui.md`: data/scraping and UI guidance.
