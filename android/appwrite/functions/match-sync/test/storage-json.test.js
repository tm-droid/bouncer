import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { parseJsonFile, fileText } from "../src/storageJson.js";

const here = (p) => fileURLToPath(new URL(p, import.meta.url));

// The shape node-appwrite (15 and 33) returns for an application/json file, and the one every
// reader assumed it would never see.
test("an already-parsed object passes straight through", () => {
  const map = { 153904: 1785287019229 };
  assert.deepEqual(parseJsonFile(map), map);
});

// The shape node-appwrite 33 returns: json-bigint builds every object with Object.create(null),
// nested ones too, and an integer past 2^53 becomes a BigInt.
test("a json-bigint object comes back as ordinary objects", () => {
  const nested = Object.assign(Object.create(null), { p: 0.512, over: 3 });
  const raw = Object.assign(Object.create(null), { 153904: nested, list: [Object.assign(Object.create(null), { a: 1 })] });
  Object.defineProperty(raw, "toString", { value: () => "sdk", enumerable: false });
  const parsed = parseJsonFile(raw);
  assert.equal(Object.getPrototypeOf(parsed), Object.prototype);
  assert.equal(Object.getPrototypeOf(parsed[153904]), Object.prototype);
  assert.equal(Object.getPrototypeOf(parsed.list[0]), Object.prototype);
  assert.deepEqual(parsed, { 153904: { p: 0.512, over: 3 }, list: [{ a: 1 }] });
  // What a reader written against JSON.parse does with it, and what threw on the raw object.
  assert.equal(parsed.hasOwnProperty("153904"), true);
  assert.equal(`${parsed[153904]}`, "[object Object]");
  assert.throws(() => `${nested}`, TypeError);
});

test("a BigInt from json-bigint becomes a number, so the file can be written back", () => {
  const raw = Object.assign(Object.create(null), { big: 9007199254740993n });
  assert.throws(() => JSON.stringify(raw), TypeError);
  const parsed = parseJsonFile(raw);
  assert.equal(typeof parsed.big, "number");
  assert.equal(JSON.stringify(parsed), JSON.stringify({ big: 9007199254740993 }));
  assert.equal(fileText(raw), JSON.stringify({ big: 9007199254740993 }));
});

test("bytes are still decoded", () => {
  const bytes = Buffer.from(JSON.stringify({ version: 3 }), "utf8");
  assert.deepEqual(parseJsonFile(bytes), { version: 3 });
});

test("an ArrayBuffer and a typed-array view are decoded", () => {
  const bytes = Buffer.from('{"a":1}', "utf8");
  const view = new Uint8Array(bytes);
  assert.deepEqual(parseJsonFile(view), { a: 1 });
  assert.deepEqual(parseJsonFile(view.buffer.slice(view.byteOffset, view.byteOffset + view.byteLength)), { a: 1 });
});

test("a JSON string is parsed", () => {
  assert.deepEqual(parseJsonFile('{"a":1}'), { a: 1 });
});

test("a missing file is null, not a throw", () => {
  assert.equal(parseJsonFile(null), null);
  assert.equal(parseJsonFile(undefined), null);
});

test("genuinely malformed bytes still throw", () => {
  assert.throws(() => parseJsonFile(Buffer.from("not json", "utf8")));
});

test("fileText handles the non-JSON files too", () => {
  // live-count is a bare number written as plain text; poll-live-matches parseInts it.
  assert.equal(fileText(Buffer.from("7", "utf8")), "7");
  assert.equal(parseInt(fileText(7)), 7);
  assert.equal(fileText("7"), "7");
  assert.equal(fileText(null), "");
});

test("the reader regression it fixes", () => {
  // Reproduces the exact failure: every call site did this unconditionally, and the resulting
  // throw was swallowed by a catch that reported "file missing".
  assert.throws(
    () => Buffer.from({ 153904: 1 }),
    /must be of type string or an instance of Buffer/,
  );
  assert.deepEqual(parseJsonFile({ 153904: 1 }), { 153904: 1 });
});

test("storageJson.js is byte-identical across every function that reads storage", () => {
  const canonical = readFileSync(here("../src/storageJson.js"), "utf8");
  // poll-live-matches is not here: it was merged into match-sync and its directory is gone.
  // presence, news and player-search are handlers of `api` now, each still with its own copy.
  for (const dir of ["api/src/presence", "api/src/news", "api/src/player-search"]) {
    const copy = readFileSync(here(`../../${dir}/storageJson.js`), "utf8");
    assert.equal(copy, canonical, `${dir}/storageJson.js has drifted`);
  }
});
