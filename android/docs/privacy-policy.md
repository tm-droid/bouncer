# Privacy Policy for Bouncer

Last updated: December 24, 2026

Bouncer has no user accounts and does not ask for your name, email address or phone number. It is not aimed at children under 13.

## Data the app sends

**Diagnostics, to Sentry (sentry.io).** Crash reports, performance traces, app interaction logs (including the names you search for) and, for a sample of sessions in which something goes wrong, session replays. Text and images are masked in session replays. These carry an installation id made by Sentry. A crash report may include a screenshot of the screen at the moment of the crash, which is not masked. The app does not attach your IP address to these reports. You can turn all of this off in Settings › Share diagnostics.

**A push notification token, to Google Firebase.** Created when the app first runs, and used to deliver the match alerts you switch on (wickets, boundaries, milestones, match start and result). It identifies an installation of the app, not you.

**A random installation id, to our backend (Appwrite).** Made on your device and sent with each request, only to limit how often one installation can call our services. Your IP address is used for the same limit. Both are written to the server's log if the limit is reached.

**The matches you follow, to our backend.** While a match is open or followed, the app tells the backend that someone is watching that match, so its live data is kept current. Only the match and the time are saved.

**Player searches, to our backend.** When you search for a player, what you type is sent to find the profile, and is kept in the server's log.

## Third-party sites the app contacts directly

Scores, fixtures, news and player profiles are fetched by your device from Cricbuzz and ESPNcricinfo. Highlight clips are played from YouTube. Team and news images come from those sites' image servers. As with any website, these services receive your device's IP address and can apply their own privacy policies.

## Data we do not collect

- Name, email address or any account identity
- Location
- Contacts
- Phone number or device identifiers such as IMEI
- Health, fitness or financial information
- Messages or other communications

## Who processes data

- **Sentry** — diagnostics (https://sentry.io/privacy/)
- **Google Firebase** — push notifications (https://firebase.google.com/support/privacy)
- **Appwrite** — our backend: live match data, commentary, news and highlights
- **Google (Gemini), Groq, Cerebras and SambaNova** — commentary is written on our servers from public match data; nothing about you or your device is sent to them
- **Highlightly** — our servers look up highlights by team name; nothing about you or your device is sent to them

All data is sent over HTTPS. No data is sold.

## Stored on your device

Your favourite teams, followed matches, reminders, settings and cached match data are stored on your device. If Android backup is on, your settings, favourites, followed matches and the random installation id are included in your Google backup and restored on a new device.

## Retention

Diagnostics are kept by Sentry, and server logs by Appwrite, for the retention period of our plans with them. Push tokens last until the app is uninstalled or reinstalled. Uninstalling the app removes everything stored on the device. Because there are no accounts, we cannot tell which diagnostics or log lines came from you, so we cannot look them up or delete them on request.

## Your controls

- Settings › Share diagnostics turns diagnostics off.
- The bell on a match, and Settings › Notifications, control alerts. Android Settings › Apps › Bouncer › Notifications turns all of them off.
- Uninstalling the app removes all locally stored data.

## Contact

Privacy questions: tanush.bouncer@gmail.com
