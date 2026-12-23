import test from "node:test";
import assert from "node:assert/strict";

import { MAX_QUERY_CHARS, MAX_QUERY_TOKENS, boundQuery, rankPlayers } from "../../src/player-search/playerIndex.js";

test("a normal name passes through unchanged, trimmed", () => {
  assert.equal(boundQuery("  virat kohli "), "virat kohli");
  assert.equal(boundQuery(undefined), "");
  assert.equal(boundQuery(42), "42");
});

test("a huge query is cut to the character and word caps", () => {
  const q = boundQuery("a".repeat(200_000));
  assert.equal(q.length, MAX_QUERY_CHARS);
  assert.equal(boundQuery("one two three four five six").split(" ").length, MAX_QUERY_TOKENS);
  assert.equal(boundQuery("one   two\tthree\nfour five"), "one two three four");
});

test("a pathological query ranks quickly", () => {
  const players = Array.from({ length: 600 }, (_, i) => ({ id: String(i), name: `Player Number${i} Surname${i}` }));
  const started = Date.now();
  rankPlayers(players, boundQuery(`${"x".repeat(100_000)} ${"y".repeat(100_000)}`));
  assert.ok(Date.now() - started < 2_000, `took ${Date.now() - started} ms`);
});
