# YouTube trailer: what to publish

Not published yet (on hold since 25 December 2026). Channel: Bouncer Cricket.

- **File:** `my-video/out/trailer.mp4`. **Thumbnail:** `my-video/out/store/youtube-thumbnail.png`
- **Title:** Bouncer: live cricket scores, ball by ball | Official trailer
- **Category:** Sports. **Made for kids:** no. **Visibility:** public. **Embedding:** on (Google Play needs it). **Ads:** off.
- **Before publishing:** the app is on internal and closed testing only, so check that the Play link opens for someone who is not a tester. Once it does, the end card can say "On Google Play" instead of "For Android" (`End` in `my-video/src/film/Trailer.tsx`).
- **Tags** (YouTube says they barely matter): cricket, live cricket score, cricket app, ball by ball commentary, win probability, cricket scorecard, T20 cricket, Android app, Bouncer cricket

## Description

```text
Live cricket scores, every ball in words, and who is winning, in one calm app. On Android: https://play.google.com/store/apps/details?id=com.tanush.bouncer

13 needed off 3 balls. India v Pakistan, Melbourne, 2022, replayed ball by ball in the real app.

In Bouncer:
• Every ball as it lands, in words
• The chance of winning after each ball
• Graphs that show where a match turned
• Your teams first, with alerts
• Scorecards, series and points tables
• Light and dark

Match footage: "India vs Pakistan | Hong Kong Sixes 2026 | 30th October" by Cricket Hong Kong, China, https://www.youtube.com/watch?v=tpL1RJV0WgA, licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Cropped, regraded and cut.
Thumbnail photo: Yogendra Singh on Unsplash.
Bouncer is not affiliated with or endorsed by any team, board or player shown.

#cricket #livescore #androidapp
```

The "Match footage" line is required by the clip's licence; the thumbnail photo's credit is a courtesy. Only three hashtags, because YouTube shows at most three by the title.
No match hashtag such as #INDvPAK: people would click it for highlights, and YouTube can remove a video for misleading ones.

After publishing: put the link in Play Console (Store listing, Video), `play-store-listing-en-US.csv` and `PLAYSTORELISTING.md`.
