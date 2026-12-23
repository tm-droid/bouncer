---
name: verify
description: Check a Bouncer change for real - unit tests, lint and detekt, then for anything visible run the real app on the emulator and look at the changed screen. Use before saying an Android or Appwrite function change works, and before committing one.
---
# Verify a Bouncer change

Run from `android/`. One Gradle build or emulator at a time (8 GB RAM); check for one already running (`adb devices`, `pgrep -f GradleWrapperMain`).

1. **Logic:** `./gradlew testDebugUnitTest --tests "*<Class>"` for what you touched. Before a push: all of `./gradlew test lintDebug`, plus detekt with the JDK flag in `CLAUDE.md`.
2. **Appwrite function:** `cd appwrite/functions/<name> && npm test`. If every file fails at once, packages are missing: run `npm ci --ignore-scripts` there first.
3. **Visible change:** run the real app.
   ```sh
   ~/Library/Android/sdk/emulator/emulator -avd "$(~/Library/Android/sdk/emulator/emulator -list-avds | grep -v INFO | head -1)" -no-snapshot-save -no-audio &   # skip if adb devices lists one
   timeout 240 sh -c 'adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 2; done' || echo 'emulator did not boot'
   ./gradlew installDebug
   adb logcat -c; adb shell am start -W -n com.tanush.bouncer/.BouncerActivity
   adb exec-out uiautomator dump /dev/tty                  # find the element, then: adb shell input tap X Y
   adb exec-out screencap -p > <scratch>/screen.png
   adb logcat -d -b crash; adb logcat -d "*:E" | grep -i bouncer
   ```
   Go to the changed screen with real data. A match opens directly with `adb shell am start -a android.intent.action.VIEW -d "app://bouncer/match/<matchId>"`. Open the screenshot yourself.
   Match IDs come from the app's own cache, once Home has loaded:
   ```sh
   for x in "" -wal -shm; do adb exec-out run-as com.tanush.bouncer cat databases/bouncer_db$x > <scratch>/bouncer_db$x; done
   sqlite3 <scratch>/bouncer_db "select matchId, team1Name, team2Name, status from matches limit 40"   # isLive is 0 even for a live match; go by status
   ```
   Also look at the states you touched: loading, empty, error, live and finished match, dark theme.
   Dark: `adb shell cmd uimode night yes`. Offline: `adb shell cmd connectivity airplane-mode enable`, then open a match not seen yet. Undo both (`no`, `disable`) afterwards.
4. **Shut down** the emulator if you started it: `adb emu kill`.

**Pass:** tests are green, the changed screen looks right with real data, and the crash buffer is empty. Say which states you could not reach (for example, no live match right now).

## Gotchas
- Never replace the real screen with a mock or a preview and call it checked.
- An emulator does not prove notifications, widgets or speed on a real phone. Testers cover those; say so.
- All checkouts and worktrees share one build folder, `~/Library/Caches/bouncer-android/`, so the APK there may be another branch's build. Use `installDebug` from your own worktree, never an APK you found.
- A first build in a new worktree can take 15 minutes or more on this Mac. Run it in the background.
- A new worktree has no `local.properties`. Copy it from the main checkout; never commit it.
- UiAutomator taps on onboarding's Skip can be dropped on the emulator. Use `adb shell input tap`, and check that the screen changed.
