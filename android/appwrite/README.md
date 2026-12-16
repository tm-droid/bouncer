# appwrite

`appwrite.config.json` declares the project's functions, the `cricket-stats` bucket and the
`bouncer-db` tables. Functions are in `functions/`, operator scripts in `tools/`.

## How far `appwrite.config.json` matches the live project

Permissions below are as the owner reported them live on 2026-12-16. Apply schema and permission
changes through the Appwrite MCP server, not `appwrite push` (see
`.claude/rules/appwrite-patterns.md`); this file is a record, and a push from it is not safe while
the gaps below stand.

**In step with live:**
- `cricket-stats` bucket: `read("any")` only. Functions write with an API key, which bypasses
  permissions; devices only download.
- `match-commentary`, `match-live-detail`, `match-scorecard`, `user-favourites`: `read("any")` only.
  `bouncer-match-sync` is their only writer.

**Not in step (not fixed here):**
- **`player-profiles` is missing.** The app reads and writes it (`AppwritePlayerProfilesClient`), so it
  exists live. The client names its columns (`name`, `country`, `role`, `team_name`, `stats_json`,
  `updated_at`, all strings, `updated_at` an ISO-8601 instant), but not their sizes, required flags
  or indexes, nor the table's permissions and row security, so a definition written from the code
  would be a guess. A push of a guessed definition can resize or drop live columns. Pull the real
  definition from the Console (or the MCP server) before adding it.
- **`player-forms`** is declared with guest create/read/update, but `ApiKeys.kt` says it was never
  created. Confirm in the Console, then delete it here or there.
- **`ai-commentary-cache`** still declares `create("any")`; its client is dormant. Confirm live.
- **Function `vars`** list every secret with `"value": ""`. A push could blank the live values.

## Files the functions keep in `cricket-stats`

Besides the match lists and caches the app reads, `bouncer-match-sync` holds `match-sync-lease`
(`functions/match-sync/src/runLease.js`) while a run is in flight: one run at a time, across
containers. A lease left by a killed run expires after 150 s. Deleting it by hand only lets two runs
overlap.
