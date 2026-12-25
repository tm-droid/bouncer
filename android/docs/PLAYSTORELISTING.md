# Play Store Listing — Bouncer

## Data Safety Form

> **Owner action required.** This section is the source for Play Console > App content > Data
> safety, but the Console does not read this file: **copy these answers into the Play Console form
> by hand** and submit it. The answers below were re-derived from the code on 2026-12-16 and
> replace the June 2026 answers, which were wrong in several places (they claimed
> `sendDefaultPii(true)`, described the device UUID as a favourites-sync id after that sync was
> deleted, omitted search history, app interactions and the SDK installation ids, and marked
> Sentry as "shared"). Whenever a file cited below changes what leaves the device, update this
> section and the Console form together.

**What the Console holds, as far as is known (2026-12-24).** The form was last uploaded on 2026-10-08
and cannot be read back through the API. It matches the table below except that **In-app search
history** is missing. To fix it: export the form as CSV, add that type, upload it
(`applications/{package}/dataSafety`, or the Console's Import from CSV).

### What leaves the device, and where (evidence)

| What | Sent to | When | Evidence |
|---|---|---|---|
| Per-install random UUID (`appwrite_device_id`) as the `x-bouncer-device` header | Appwrite (`bouncer-api` function) | Every function execution: news, player search, presence pings | `app/.../data/remote/DeviceIdentity.kt:19-60`, `app/.../data/remote/AppwriteClient.kt:186-192` |
| Its use on the server: per-device rate-limit bucket next to the caller IP (in memory); IP and device id logged when a request is rate-limited | Appwrite function logs | On a 429 | `appwrite/functions/api/src/rateLimit.js:52-61, 95-105`, `appwrite/functions/api/src/main.js:130` |
| Ids of the matches the user has open or follows (presence pings, every 90 s while watching) | Appwrite (`bouncer-api/presence`) | Open match screen, Live Update service | `app/.../services/MatchPresenceReporter.kt:25-31, 61-87`; server stores match id and time only, no device id: `appwrite/functions/api/src/presence/main.js` |
| Player search text | Appwrite (`bouncer-api/player-search`); the query text is written to the function log | Each search | `app/.../network/PlayerProfileScraper.kt` (`searchPlayersDetailed`), `appwrite/functions/api/src/player-search/main.js:57, 85` |
| Crash reports, ANRs, performance traces (OkHttp and database spans), Sentry Logs and Metrics, breadcrumbs (incl. HTTP request URLs and "Searching players: <query>"), user-interaction tracing, screenshot and view hierarchy attached to a crash, Session Replay (around an error only, in 10% of sessions, text and images masked) | Sentry (sentry.io, US ingest) | Only while diagnostics are on | `app/src/main/AndroidManifest.xml:227-261`, `app/.../SentryOptionsConfig.kt:56-115`, `app/build.gradle.kts` (`sentry { tracingInstrumentation }`: DATABASE, OKHTTP), `app/.../network/HttpClientProvider.kt:84-148` |
| Sentry's own installation id, set as the event's `user.id` by the Android SDK by default (the app never calls `Sentry.setUser`) | Sentry | With every event, while diagnostics are on | SDK default; confirm on one event in Sentry before submitting |
| Firebase installation ID and FCM registration token; FCM topic subscriptions for followed matches | Google (Firebase Cloud Messaging) | Push registration; following a match | `app/.../services/BouncerFirebaseMessagingService.kt:85-95` (token is not sent to our backend), `app/.../managers/MatchSubscriptionManager.kt:197-204` |

Not collected: `sendDefaultPii` is **false** (`AndroidManifest.xml:240`, `SentryOptionsConfig.kt:60`),
so Sentry attaches no IP address or request detail. No account, name, email, phone, contacts,
location permission, photos, files, or advertising ID (firebase-analytics is deliberately absent,
`app/build.gradle.kts` dependencies block). Favourite teams stay on the device
(`managers/FavouriteTeamsManager.kt:50`: "No remote favourites sync").

Diagnostics are on by default and can be switched off in Settings > Share diagnostics
(`app/.../Diagnostics.kt`, `ui/screens/settings/SettingsGroups.kt:152`). Off means Sentry is
never started, so nothing in the Sentry rows above is sent. The Appwrite and Firebase rows are not
covered by that switch.

### Data Safety Answers (copy into Play Console)

**Does your app collect or share any of the required user data types?** Yes.

**Is all of the user data collected by your app encrypted in transit?** Yes. Appwrite
(`https://sgp.cloud.appwrite.io/v1`, `local.properties.template`), Sentry (https DSN) and FCM are
HTTPS-only, and the app (target SDK 36) does not enable cleartext traffic in its manifest.

**Do you provide a way for users to request that their data is deleted?** No. The policy has a contact
address, but no data here can be traced to the person writing: there is no account, and the app does
not show its installation ids. (Play's account-deletion requirement does not apply, since no account
can be created.) Answering Yes would promise something that cannot be done.

**Shared with third parties:** No, for every type below. Appwrite, Sentry and Firebase process data
on the developer's behalf (service providers), which Play counts as *collection*, not *sharing*.
The LLM providers that write commentary (Google Gemini and Groq, plus Cerebras and SambaNova in
`appwrite/functions/match-sync/src/llm.js:78-100, 175-176`) receive match data only, never user
data.

| Data type (Play category) | Collected | Required or optional | Ephemeral | Purposes |
|---|---|---|---|---|
| **App activity > App interactions** (matches viewed or followed, sent with the device id; Sentry breadcrumbs, interaction traces, session replay) | Yes | Required (presence pings have no switch; the Sentry part alone would be optional) | No | App functionality (presence decides which matches get live commentary), Analytics (Sentry) |
| **App activity > In-app search history** (player search text) | Yes | Required (a search sends its text; no switch) | No (kept in Appwrite function logs) | App functionality |
| **App info and performance > Crash logs** | Yes | Optional (Settings > Share diagnostics) | No | App functionality, Analytics |
| **App info and performance > Diagnostics** (performance traces, ANRs, logs, metrics, crash screenshots, replay) | Yes | Optional (same switch) | No | App functionality, Analytics |
| **Device or other IDs** (install UUID; Sentry installation id; Firebase installation ID) | Yes | Required (the install UUID and FCM's id are sent regardless of the diagnostics switch) | No | App functionality (push), Fraud prevention, security and compliance (per-device rate limits), Analytics (Sentry) |
| Personal info, Financial info, Health and fitness, Messages, Photos and videos, Audio, Files and docs, Calendar, Contacts, Location, Web browsing history | No | | | |

Notes for the form and the privacy policy:
- The crash screenshot (`io.sentry.attach-screenshot=true`, `AndroidManifest.xml:256`) is not
  covered by Session Replay's masking and can show whatever was on screen, including typed search
  text. Declared above as Diagnostics. Turning it off would remove that exposure.
- Location: not collected. Appwrite sees the caller IP for rate limiting and Sentry receives
  connections from it, but neither derives a location for the app. To keep Sentry from storing IPs
  at all, switch on "Prevent Storing of IP Addresses" in the Sentry project's security settings.
- Outside the form, but for the privacy policy: the device itself fetches pages from cricbuzz.com
  and espncricinfo.com (`app/.../network/ScrapeFetcher.kt`) and plays highlights in a YouTube
  embed (`ui/components/HighlightEmbed.kt`), so those sites see the device's IP address and requests.

### Privacy Policy Disclosure Requirements

The text is kept in `docs/privacy-policy.md`. The policy (`PRIVACY_POLICY_URL` in `ui/screens/AboutScreenV2.kt:161`, a GitHub gist) must say:

1. **Sentry diagnostics, on by default with an in-app switch to turn them off** — crash logs, ANRs,
   performance traces, logs and metrics, breadcrumbs (HTTP URLs, player search text), session
   replay (masked), a screenshot and view hierarchy on crash, and Sentry's installation id.
2. **Appwrite backend** — a random per-install id sent with every request and used for rate
   limiting; the matches being watched or followed (presence); player search text, kept in
   function logs; the caller IP, used for rate limiting and logged when a limit is hit.
3. **Firebase Cloud Messaging** — Firebase installation ID and registration token for push
   notifications, and topic subscriptions for followed matches. The token is not sent to our backend.
4. **AI commentary** — generated on the server by Google Gemini and Groq (Cerebras and SambaNova as
   fallbacks) from match data only; no user data is sent to them.
5. **Highlightly** — team names only, sent by the server for highlight lookup.
6. **Third-party sites the device contacts directly** — cricbuzz.com, espncricinfo.com, YouTube.
7. **Deletion** — what uninstalling removes, and why the rest cannot be traced to a person.

---

## Store Listing Content

### Title
**28 chars (limit: 30)**

```
Bouncer: Live Cricket Scores
```

The name alone does not say what the app is, and every rival names the sport ("Cricbuzz - Live
Cricket Scores").

### Short Description
**73 chars (limit: 80)**

```
Live scores, every ball described, win chances and alerts for your teams.
```

"It hits different" is the tagline on the closing beat of the ad and the Play Store showcase video.
It opens the full description, where it costs none of the 80 characters shown in search.

**Promo video** (Play Console → Store listing → Promo video):
`https://youtu.be/8hGBRcYCWzo` — rendered from `my-video/` (Remotion, see its README);
thumbnail is the `Thumbnail` still there. Re-render and re-upload when a shown screen changes.

**Phone screenshots** (Play Console → Store listing → Phone screenshots; 2–8, PNG/JPEG, 9:16 or
16:9, each side 320–3,840 px, ≤ 8 MB): rendered from `my-video/` with `npm run screenshots`, which
writes seven 1080×1920 PNGs to `my-video/out/screenshots/` and fails on any file outside Play's
rules. Upload in file order — `01-home`, `02-overview`, `03-commentary`, `04-scorecard`,
`05-series`, `06-news`, `07-widgets`. Each is the ad's rebuilt screen (same IND v AUS fixture) in a
device frame under that beat's headline; the copy claims only what the app does. The 1080×2400
`Stills/*` are 9:20 and Play refuses them. Same rule as the video: re-render when a shown screen
changes.

---

### Full Description
**1,437 chars (limit: 4,000)**

```
It hits different.

Open Bouncer and the score is right there: who's batting and what they need. No account to make, just the cricket.

Live scores
Tests, ODIs, T20s, The Hundred and domestic cricket, all in one place. Your teams come first, and every match shows its score, its wickets and what's left to win.

Every ball
All the commentary on one page, grouped by over, newest first. Narrow it to just the wickets, or just the fours and sixes.

Who's winning
A live win chance for each side, and a graph showing the moments that turned the match.

The full scorecard
Batting, bowling, extras, partnerships and every wicket as it fell.

Players and series
Career numbers and recent form, two players side by side, plus fixtures, results and points tables.

Alerts you choose
Follow a match or a team and pick what you hear about: wickets, fours and sixes, milestones, the start or the result. Set a reminder so you don't miss the first ball.

On your home screen
Widgets for live scores and for counting down to the next match, and a live score in your notifications that you can glance at without opening the app.

Highlights and news
Video highlights and cricket news, inside the app.

Light and dark themes, and your last scores saved for when the signal drops. Bouncer runs no ads of its own. Highlights play from YouTube, which may show some.

Bouncer is an independent app. It isn't connected to any cricket board, team or league.
```

**Claims discipline.** Every line above is backed by shipped code. Do not
reintroduce the copy this block replaced: "Powered by Llama 3.3 70B / Groq,
Cerebras, SambaNova" (device keys removed 2026-08-04 — generation is server-side,
and most stored commentary rows are raw Cricbuzz passthrough), "custom neural
network ... 35 contextual features ... Monte Carlo fallback" (overstates the
`bouncer-win-probability` function), "Android Auto support" (removed from the app on 2026-12-16; the live listing still claimed it on
2026-12-24), and "GLASSMORPHISM DESIGN / Material You
dynamic theming" (removed by the August 2026 restraint pass).

---

### What's New
**~390 chars (limit: 500)**

```
First release.

• Live scores for Tests, ODIs, T20s, The Hundred and domestic cricket
• Ball-by-ball commentary, in match order
• Live win probability with a swing chart
• Full scorecards: extras, fall of wickets, partnerships
• Highlights, news, player profiles and comparison
• Home-screen, lock-screen and countdown widgets
• Light and dark themes
```

---

### Permissions Rationale (for Play Console)

| Permission | Why needed |
|------------|------------|
| `INTERNET` | Live score polling, AI commentary, widget sync |
| `VIBRATE` | Notification haptic feedback (wickets, boundaries) |
| `POST_NOTIFICATIONS` | Match event push notifications (Android 13+) |
| `FOREGROUND_SERVICE` | `LiveUpdateService` — the ongoing live-score notification for followed matches |
| `FOREGROUND_SERVICE_DATA_SYNC` | Same service; it holds the Realtime connection that feeds that notification. See "Foreground service declaration" below |
| `RECEIVE_BOOT_COMPLETED` | Restart polling workers after device reboot |
| `POST_PROMOTED_NOTIFICATIONS` | Lets the followed match's score be a Live Update on Android 16 |
| `ACCESS_NETWORK_STATE` | Tells "you are offline" from "the server failed" |

Exact-alarm permissions are deliberately not declared: match reminders may arrive a few minutes late.

---

### Foreground service declaration

**Play Console → Monitor and improve → App content → Foreground service permissions.**
Separate from the store listing above. Required because the app targets Android 14+.

The app declares exactly one foreground service type. `LiveUpdateService`
(`services/LiveUpdateService.kt`, manifest `android:foregroundServiceType="dataSync"`) is the only
service that calls `startForeground`, and it passes `FOREGROUND_SERVICE_TYPE_DATA_SYNC`. Nothing
else in the app uses a typed foreground service — background score polling, series sync and player
caching are all WorkManager, which needs no declaration.

**Use case:** Network processing → Other.
Custom text: `Real-time live score updates over a websocket for matches the user follows`.

Not backup/restore, not import/export, not local processing. The service neither uploads nor
writes files; it receives score rows over a connection the user opened by following a match.

**Description of functionality**

```
Bouncer shows live cricket scores. When a user taps the bell on a live match ("Follow live
updates"), the app starts a foreground service that keeps a websocket connection open to our
backend (Appwrite Realtime) and receives that match's score row every time it changes, about once
a minute while play is on. Each update is rendered into an ongoing "Live Update" notification that
stays in the notification shade and on the lock screen: current score, batters, bowler, recent
balls and the match situation. The service runs only while the user is following at least one live
match. It stops itself when the last followed match ends, when the user taps Stop or swipes the
notification away, and when the user unfollows the match. Nothing is uploaded; the connection only
receives score data for matches the user asked to watch.
```

**User impact if the task is deferred**

```
The Live Update notification does not appear, or appears with a stale score, so the user misses
wickets and boundaries in a match they explicitly asked to follow. Following a match is the only
control the feature has; there is no other way to get the live card.
```

**User impact if the task is interrupted**

```
The notification stays on screen but freezes at the last score received. The app falls back to a
periodic background poll, so the card catches up slowly rather than ball by ball, and the service
is re-armed the next time the app is opened. The app already handles this deliberately for the
Android 15 six-hour data-sync limit: onTimeout detaches the service from the foreground, leaves
the cards posted and switches to the poll, rather than dropping the user's followed matches.
```

**Video:** `distribution/declarations/fgs-datasync.mp4` — a real screen recording of the debug
build, 41 s, showing Home, the bell tap that starts the service, the resulting ongoing notification,
and Stop. Play takes a **link**, so upload it unlisted to the same YouTube channel as the promo
video and paste the URL here once submitted. See `distribution/declarations/README.md` for how to
re-record it.

**If a reviewer asks why not FCM or a user-initiated data transfer job:** a score changes every
ball for the length of a match, which is hundreds of pushes per match, and a user-initiated data
transfer job is for a bounded transfer with a known end, which a live match does not have. The
service is user-initiated (the bell), user-visible (the notification is its only output) and
self-terminating (it stops when the match does).
