import test from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:http";
import { Client, Query, Storage, TablesDB } from "node-appwrite";
import { InputFile } from "node-appwrite/file";
import { parseJsonFile } from "../src/storageJson.js";

// What this function assumes about node-appwrite, checked against the installed SDK and a local
// stand-in for the Appwrite API. The SDK went from 15 to 33 in one step (December 2026) with no
// Appwrite endpoint to test against, so each assumption the code makes is pinned here instead.

/** A local HTTP server answering `${METHOD} ${path}` from [routes]; records every request. */
async function fakeAppwrite(routes) {
  const seen = [];
  const server = createServer((req, res) => {
    const chunks = [];
    req.on("data", (chunk) => chunks.push(chunk));
    req.on("end", () => {
      const url = new URL(req.url, "http://127.0.0.1");
      const body = Buffer.concat(chunks).toString("utf8");
      seen.push({ method: req.method, path: url.pathname, search: url.searchParams, headers: req.headers, body });
      const route = routes[`${req.method} ${url.pathname}`];
      const reply = route
        ? route({ url, body })
        : { status: 404, json: { message: "Route not found.", code: 404, type: "general_route_not_found" } };
      const headers = { ...(reply.headers ?? {}) };
      let payload = reply.raw ?? "";
      if (reply.json !== undefined) {
        headers["content-type"] = "application/json";
        payload = JSON.stringify(reply.json);
      }
      res.writeHead(reply.status ?? 200, headers);
      res.end(payload);
    });
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const client = new Client().setEndpoint(`http://127.0.0.1:${port}/v1`).setProject("proj").setKey("key");
  const close = () =>
    new Promise((resolve) => {
      server.closeAllConnections();
      server.close(() => resolve());
    });
  return { client, seen, close };
}

const DOWNLOAD = "/v1/storage/buckets/cricket-stats/files/active-viewers/download";

test("a JSON file download arrives parsed, and parseJsonFile makes it ordinary objects", async () => {
  const api = await fakeAppwrite({
    [`GET ${DOWNLOAD}`]: () => ({ json: { 153904: 1785287019229, nested: { p: 0.512 } } }),
  });
  try {
    const storage = new Storage(api.client);
    const raw = await storage.getFileDownload("cricket-stats", "active-viewers");
    assert.equal(Buffer.isBuffer(raw) || raw instanceof ArrayBuffer, false, "auto-parsed, not bytes");
    const map = parseJsonFile(raw);
    assert.equal(Object.getPrototypeOf(map), Object.prototype);
    assert.equal(Object.getPrototypeOf(map.nested), Object.prototype);
    assert.deepEqual(map, { 153904: 1785287019229, nested: { p: 0.512 } });
    assert.equal(api.seen[0].headers["x-appwrite-project"], "proj");
    assert.equal(api.seen[0].headers["x-appwrite-key"], "key");
  } finally {
    await api.close();
  }
});

test("a non-JSON download arrives as bytes and still decodes", async () => {
  const api = await fakeAppwrite({
    [`GET ${DOWNLOAD}`]: () => ({ raw: '{"a":1}', headers: { "content-type": "application/octet-stream" } }),
  });
  try {
    const raw = await new Storage(api.client).getFileDownload("cricket-stats", "active-viewers");
    assert.ok(raw instanceof ArrayBuffer);
    assert.deepEqual(parseJsonFile(raw), { a: 1 });
  } finally {
    await api.close();
  }
});

test("an API error throws with the code and type every caller branches on", async () => {
  const api = await fakeAppwrite({
    [`GET ${DOWNLOAD}`]: () => ({
      status: 404,
      json: { message: "File not found", code: 404, type: "storage_file_not_found" },
    }),
  });
  try {
    await assert.rejects(new Storage(api.client).getFileDownload("cricket-stats", "active-viewers"), (e) => {
      assert.equal(e.code, 404);
      assert.equal(e.type, "storage_file_not_found");
      assert.equal(e.message, "File not found");
      return true;
    });
  } finally {
    await api.close();
  }
});

test("a redirect is thrown, not followed (node-appwrite 31+)", async () => {
  const api = await fakeAppwrite({
    [`GET ${DOWNLOAD}`]: () => ({ status: 302, headers: { location: "http://127.0.0.1:1/elsewhere" } }),
  });
  try {
    await assert.rejects(new Storage(api.client).getFileDownload("cricket-stats", "active-viewers"), (e) => {
      assert.equal(e.code, 302);
      return true;
    });
    assert.equal(api.seen.length, 1);
  } finally {
    await api.close();
  }
});

test("createFile takes the permissions as its fourth positional argument", async () => {
  const api = await fakeAppwrite({
    "POST /v1/storage/buckets/cricket-stats/files": () => ({ status: 201, json: { $id: "slow-sync-state" } }),
  });
  try {
    const file = InputFile.fromBuffer(Buffer.from('{"x":1}', "utf8"), "slow-sync-state.json");
    await new Storage(api.client).createFile("cricket-stats", "slow-sync-state", file, ['read("any")']);
    const { body, headers } = api.seen[0];
    assert.match(headers["content-type"], /^multipart\/form-data/);
    assert.match(body, /name="permissions\[\]"\s+read\("any"\)/);
    assert.match(body, /name="fileId"\s+slow-sync-state/);
    assert.doesNotMatch(body, /name="folder"/);
    assert.match(body, /\{"x":1\}/);
  } finally {
    await api.close();
  }
});

test("TablesDB rows go to the tablesdb endpoints with the arguments match-sync passes", async () => {
  const rows = "/v1/tablesdb/bouncer-db/tables/match-commentary/rows";
  const api = await fakeAppwrite({
    [`GET ${rows}`]: () => ({ json: { total: 1, rows: [{ $id: "r1", sort_key: 42 }] } }),
    [`POST ${rows}`]: () => ({ status: 201, json: { $id: "r2" } }),
    [`PATCH ${rows}/r2`]: () => ({ json: { $id: "r2" } }),
    [`GET ${rows}/r2`]: () => ({ json: { $id: "r2", scorecard: "{}" } }),
    [`DELETE ${rows}/r2`]: () => ({ status: 204 }),
  });
  try {
    const db = new TablesDB(api.client);
    const list = await db.listRows("bouncer-db", "match-commentary", [
      Query.equal("match_id", "153904"),
      Query.orderDesc("sort_key"),
      Query.limit(1),
    ]);
    assert.equal(list.rows[0].sort_key, 42);
    const sent = api.seen[0].search.getAll("queries[0]").concat(api.seen[0].search.getAll("queries[2]"));
    assert.deepEqual(sent.map((q) => JSON.parse(q).method), ["equal", "limit"]);

    await db.createRow("bouncer-db", "match-commentary", "r2", { match_id: "153904" }, ['read("any")']);
    assert.deepEqual(JSON.parse(api.seen[1].body), {
      rowId: "r2",
      data: { match_id: "153904" },
      permissions: ['read("any")'],
    });

    await db.updateRow("bouncer-db", "match-commentary", "r2", { match_id: "153904" });
    assert.deepEqual(JSON.parse(api.seen[2].body), { data: { match_id: "153904" } });

    const row = await db.getRow("bouncer-db", "match-commentary", "r2");
    assert.equal(row.scorecard, "{}");

    await db.deleteRow("bouncer-db", "match-commentary", "r2");
    assert.deepEqual(
      api.seen.map((r) => `${r.method} ${r.path}`),
      [`GET ${rows}`, `POST ${rows}`, `PATCH ${rows}/r2`, `GET ${rows}/r2`, `DELETE ${rows}/r2`],
    );
  } finally {
    await api.close();
  }
});

test("a row that already exists is a 409 the create-first paths can see", async () => {
  const rows = "/v1/tablesdb/bouncer-db/tables/match-commentary/rows";
  const api = await fakeAppwrite({
    [`POST ${rows}`]: () => ({
      status: 409,
      json: { message: "Row with the requested ID already exists.", code: 409, type: "row_already_exists" },
    }),
  });
  try {
    await assert.rejects(new TablesDB(api.client).createRow("bouncer-db", "match-commentary", "r1", {}), (e) => {
      assert.equal(e.code, 409);
      return true;
    });
  } finally {
    await api.close();
  }
});
