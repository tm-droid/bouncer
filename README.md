# Bouncer

Bouncer is an Android app for following cricket: live scores, a line of commentary for every ball, and a win probability that moves as the match does.

<table>
  <tr>
    <td><picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/scorecard-dark.png">
      <img src="docs/screenshots/scorecard-light.png" width="250" alt="Scorecard tab of a live match, with the score, the win probability bar and the batting card">
    </picture></td>
    <td><picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/commentary-dark.png">
      <img src="docs/screenshots/commentary-light.png" width="250" alt="Commentary tab of the same match, one line for each ball">
    </picture></td>
    <td><picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/graphs-dark.png">
      <img src="docs/screenshots/graphs-light.png" width="250" alt="Graphs tab, with the win probability over the innings and its key moments">
    </picture></td>
  </tr>
  <tr>
    <td align="center">Scorecard</td>
    <td align="center">Commentary</td>
    <td align="center">Win probability</td>
  </tr>
</table>

The screenshots are the release build in an emulator during a live T20.

## What it does

- Live scores, scorecards and ball-by-ball commentary, with filters for wickets, boundaries and milestones
- Win probability from a model trained on [Cricsheet](https://cricsheet.org) data, with the moments that moved it
- Alerts for the teams and matches you follow
- Home screen widgets for a live match and for the countdown to the next one
- Series, points tables, squads, player profiles and comparisons, and news

The app is in closed testing on Google Play.

## How it is built

The app is Kotlin and Jetpack Compose. An [Appwrite](https://appwrite.io) backend collects match data, writes the commentary and serves both to the app. The win probability model is refitted every day by a GitHub Actions workflow.

| Folder | What is in it |
|---|---|
| [`android/`](android/README.md) | The app, its backend functions and its tools. Start with its README for setup and architecture. |
| `ios/` | An earlier iOS version, not being worked on at the moment |
| `docs/` | Notes about the repository |

## Building it

You need JDK 21 and the Android SDK.

```bash
cd android
cp local.properties.template local.properties
./gradlew assembleDebug
```

Set `sdk.dir` in `local.properties` to your own SDK path. [`android/README.md`](android/README.md) covers the rest.

## Licence

[MIT](LICENSE). Historical data comes from Cricsheet under the [Open Data Commons Attribution License](https://opendatacommons.org/licenses/by/1-0/). Bouncer is not affiliated with any cricket board, league or team.
