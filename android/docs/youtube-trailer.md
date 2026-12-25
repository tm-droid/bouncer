# YouTube trailer: what to publish

Published 25 December 2026: https://youtu.be/tckSq7lUVRo (public). Channel: Bouncer Cricket, https://www.youtube.com/@bouncer_cricket.

- **File:** `my-video/out/trailer.mp4`. **Thumbnail:** `my-video/out/store/youtube-thumbnail.png`
- **Channel picture:** `distribution/play-icon-512.png`. **Channel banner:** `my-video/out/store/youtube-channel-banner.png` (`node scripts/render-screenshots.mjs channel`)
- **Title:** Bouncer: live cricket scores, ball by ball | Official trailer
- **Category:** Sports. **Made for kids:** no. **Visibility:** public. **Embedding:** on (Google Play needs it). **Ads:** off.
- **Play link:** the app is on internal and closed testing only, so the Play page is "not found" for everyone else (checked 25 December 2026) and the description leaves the link out. Once https://play.google.com/store/apps/details?id=com.tanush.bouncer opens for the public, add it to the first line, and the end card can say "On Google Play" instead of "For Android" (`End` in `my-video/src/film/Trailer.tsx`).
- **Tags** (YouTube says they barely matter): cricket, live cricket score, cricket app, ball by ball commentary, win probability, cricket scorecard, T20 cricket, Android app, Bouncer cricket

## Description

```text
Live cricket scores, every ball in words, and who is winning, in one calm app. In testing on Android now.

13 needed off 3 balls. India v Pakistan, Melbourne, 2022, replayed ball by ball in the real app. The players and crowd shown are from a different match.

In Bouncer:
• Every ball as it lands, in words
• The chance of winning after each ball
• Graphs that show where a match turned
• Your teams first, with alerts
• Scorecards, series and points tables
• Light and dark

Match footage: "India vs Pakistan | Hong Kong Sixes 2026 | 30th October" by Cricket Hong Kong, China, https://www.youtube.com/watch?v=tpL1RJV0WgA, licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Cropped, regraded and cut.
Bouncer is not affiliated with or endorsed by any team, board or player shown.

#cricket #livescore #androidapp
```

The "Match footage" line is required by the clip's licence, which also covers the thumbnail. Only three hashtags, because YouTube shows at most three by the title.
No match hashtag such as #INDvPAK: people would click it for highlights, and YouTube can remove a video for misleading ones.

The link is in Play Console (Store listing, Video), sent for review on 25 December 2026, and in `play-store-listing-en-US.csv` and `PLAYSTORELISTING.md`.
