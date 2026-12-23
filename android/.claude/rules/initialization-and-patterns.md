---
paths:
  - "app/src/main/kotlin/**/BouncerApp.kt"
---

# Initialization & Non-Obvious Patterns

## App Startup Sequence (BouncerApp.kt)

Order matters for dependency + error isolation:

0. **Diagnostics.start()** — starts Sentry unless the user has switched diagnostics off
1. **Global exception handler** — Installed after Sentry. Logs the crash, then delegates to the previous handler (Sentry's), which records it as a fatal, unhandled event. It must not call `Sentry.captureException`: that sent every crash as a handled error first (ANDROID-5Y never looked like a crash)
2. **PreferenceStore.initialize()** — constructs the DataStore and starts its first read on `Dispatchers.IO`; **no read on the main thread**. An IO coroutine then `awaitHydrated()`s and restores the **AppwriteReadGuard** 402 latches, then reschedules reminders. (Both used to run on main behind a `runBlocking` `warmUp()`, paid by every FCM/WorkManager/widget wake.) A synchronous `PreferencesHelper` read that arrives before the first load joins it on its own thread rather than answering a default; `PreferenceStore.hydratedState` is there for a splash screen to hold on.
3. **TeamLogoManager / TeamColorsLoader / PlayerImages** — on `Dispatchers.IO`
4. **TeamAcronymManager.initialize()** — records the asset only; the 30 KB JSON is parsed on first use, or preloaded on IO when the first activity is created (`onFirstActivityCreated`)
5. **FavouriteTeamsManager.initialize()** — Restore persisted user favorites
6. **MatchSubscriptionManager.initialize()** — once, on IO; the worker schedule `join()`s that job so its first value is the saved set (it used to be initialised a second time for that)
7. **MatchCacheService.initDiskCache()**, then **NewsDiskCache.initialize(cacheDir)** and **SeriesDiskCache.initialize(cacheDir)**
8. **AppwriteClient.initialize()** — Creates SDK singleton; sets `isReady = false` if keys blank. The reachability ping runs when the first activity starts, never in a background wake.
9. **AppwriteAICache / AppwriteHighlightsClient / …Client.initialize()**
10. **NotificationInboxManager.initialize()** — Local notification inbox state
11. **AppwriteRealtime subscriptions** — Registers highlights → Room upsert with `RealtimeLifecycleController`, which starts it on the first activity start (never in a background-only process). No AI-cache subscription.
12. **Coil** — not built in onCreate: `BouncerApp` is Coil's `ImageLoaderFactory`, so the loader is built on the first image request
13. **Workers** — on IO after a short delay: SeriesSync, DatabaseCleanup, then ScorePollingWorker kept in step with the followed set

Each step wrapped in `initializeSafely()` block (try-catch + Sentry breadcrumb). If one manager fails, others still initialize.

## Core Patterns

**TabTemplate UI:** Live/Upcoming/Recent tabs for match data (HomeScreenV2)

**Widgets:** one snapshot and one writer (`WidgetSnapshotSource` → `WidgetSnapshotStore`), refreshed by `WidgetUpdateWorker`, which does nothing when no widget is placed. `WidgetManager` was deleted.

**Commentary generation is server-side only.** `bouncer-match-sync` writes every line into `match-commentary` and the device reads it. `CommentaryFusionService` — a second, complete pipeline that called `bouncer-generate-commentary` per ball — was deleted: nothing in the app ever constructed it, only its own tests referenced it, and it was still wired to the live function and its per-device rate limiter. Do not reintroduce a device-side generator.

**Deep linking:** Match details accessible via `app://bouncer/match/{matchId}` intent URLs (scheme `app`, host `bouncer`)

**MCP integration:** none. `mcp/` held a 13-line stub returning `"Echo: $message"` against `http://localhost:8080/mcp`, fronted by a DevTools screen that shipped in release; it was deleted rather than implemented. Do not recreate it as a placeholder.

**Global exception handler:** logs, then hands off to Sentry's handler; crashes appear in Sentry as `level:fatal`, unhandled

## Why This Order

- Exception handler first: catches initialization failures
- PreferenceStore before anything that reads a preference; its readers wait with `awaitHydrated()` off main
- The read-guard latch restore runs as soon as the store is read; an Appwrite read that gets ahead of it can cost one refused request, which re-latches
- MatchCacheService before Appwrite: `AppwriteHighlightsClient` Realtime callback writes to Room DAO, needs DB initialized first
- Appwrite inits before Realtime subscriptions: subscriptions reference already-initialized clients
- ScorePollingWorker last: depends on all services ready

## Failure Isolation

`initializeSafely()` wraps each step so a failed manager doesn't cascade. Sentry breadcrumb logged for each init attempt, making startup issues debuggable.

```kotlin
initializeSafely("ManagerName") { ManagerName.initialize(this) }
// Logs breadcrumb on success or failure. Exceptions don't propagate up.
```
