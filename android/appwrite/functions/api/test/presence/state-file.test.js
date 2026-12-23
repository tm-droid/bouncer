import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

import { replaceFile } from "../../src/presence/stateFile.js";

const here = (p) => fileURLToPath(new URL(p, import.meta.url));

function fakeStorage({ deleteError, createErrors = [] } = {}) {
  const calls = [];
  return {
    calls,
    async deleteFile(bucket, id) {
      calls.push(["delete", id]);
      if (deleteError) throw deleteError;
    },
    async createFile(bucket, id, input, perms) {
      calls.push(["create", id, input, perms]);
      const e = createErrors.shift();
      if (e) throw e;
    },
  };
}

const args = (storage) => ({
  storage,
  bucketId: "b",
  fileId: "f",
  bytes: Buffer.from("{}"),
  filename: "f.json",
  permissions: ['read("any")'],
  makeInput: (bytes, name) => ({ bytes, name }),
  retryDelayMs: 0,
});

test("delete then create", async () => {
  const s = fakeStorage();
  await replaceFile(args(s));
  assert.deepEqual(s.calls.map((c) => c[0]), ["delete", "create"]);
  assert.equal(s.calls[1][2].name, "f.json");
});

test("a missing file is not a failure", async () => {
  const s = fakeStorage({ deleteError: Object.assign(new Error("nf"), { code: 404 }) });
  await replaceFile(args(s));
  assert.deepEqual(s.calls.map((c) => c[0]), ["delete", "create"]);
});

test("a failed delete is reported, not followed by a create doomed to 409", async () => {
  const s = fakeStorage({ deleteError: Object.assign(new Error("server"), { code: 503 }) });
  await assert.rejects(replaceFile(args(s)), (e) => e.step === "delete" && e.code === 503);
  assert.deepEqual(s.calls.map((c) => c[0]), ["delete"]);
});

test("a failed create is retried once, so the file is not left missing", async () => {
  const s = fakeStorage({ createErrors: [Object.assign(new Error("blip"), { code: 500 })] });
  await replaceFile(args(s));
  assert.deepEqual(s.calls.map((c) => c[0]), ["delete", "create", "create"]);
});

test("two failed creates throw; a 409 is not retried", async () => {
  const e500 = () => Object.assign(new Error("down"), { code: 500 });
  const s = fakeStorage({ createErrors: [e500(), e500()] });
  await assert.rejects(replaceFile(args(s)), (e) => e.step === "create");
  const raced = fakeStorage({ createErrors: [Object.assign(new Error("exists"), { code: 409 })] });
  await assert.rejects(replaceFile(args(raced)), (e) => e.code === 409);
  assert.deepEqual(raced.calls.map((c) => c[0]), ["delete", "create"]);
});

test("stateFile.js is byte-identical in every function that uses it", () => {
  const canonical = readFileSync(here("../../src/presence/stateFile.js"), "utf8");
  const copy = readFileSync(here("../../../match-sync/src/stateFile.js"), "utf8");
  assert.equal(copy, canonical, "match-sync/src/stateFile.js has drifted");
});
