import { test } from "node:test";
import assert from "node:assert/strict";
import AdmZip from "adm-zip";
import { archiveProblem, downloadArchive } from "../src/download.js";

const zip = new AdmZip();
zip.addFile("1.json", Buffer.from("{}"));
const good = zip.toBuffer();
const page = Buffer.from("<html>busy</html>".repeat(600));
const answer = (body, status = 200) => ({ ok: status < 400, status, arrayBuffer: async () => body });
const from = (...answers) => async () => answers.shift();

test("an error page, a small body and a cut-off zip are all refused", () => {
  assert.equal(archiveProblem(good, 1), null);
  assert.match(archiveProblem(good), /only \d+ bytes/);
  assert.match(archiveProblem(page, 1), /not a zip/);
  assert.match(archiveProblem(good.subarray(0, good.length - 30), 1), /truncated/);
});

test("a bad answer is tried again, and a good one after it is used", async () => {
  const got = await downloadArchive("x", { fetchImpl: from(answer(page), answer("", 503), answer(good)), delays: [0, 0], minBytes: 1 });
  assert.deepEqual(got, good);
});

test("when every attempt is bad the reason is thrown, not a zip parser crash", async () => {
  await assert.rejects(downloadArchive("x", { fetchImpl: from(answer(page), answer(page)), delays: [0], minBytes: 1 }), /not a zip/);
});
