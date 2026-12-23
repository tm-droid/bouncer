import test from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:http";
import { Client, Query, TablesDB } from "node-appwrite";

// The prune's bulk delete, checked against the installed node-appwrite (33; it was the reason `api`
// carried a second major, 26, until December 2026) and a local stand-in for the Appwrite API.
// match-sync/test/sdk-contract.test.js covers downloads, uploads and single-row calls.

async function fakeAppwrite(reply) {
  const seen = [];
  const server = createServer((req, res) => {
    const chunks = [];
    req.on("data", (chunk) => chunks.push(chunk));
    req.on("end", () => {
      seen.push({ method: req.method, path: new URL(req.url, "http://127.0.0.1").pathname, body: Buffer.concat(chunks).toString("utf8") });
      const { status, json } = reply();
      res.writeHead(status, { "content-type": "application/json" });
      res.end(JSON.stringify(json));
    });
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const client = new Client().setEndpoint(`http://127.0.0.1:${server.address().port}/v1`).setProject("proj").setKey("key");
  const close = () =>
    new Promise((resolve) => {
      server.closeAllConnections();
      server.close(() => resolve());
    });
  return { client, seen, close };
}

test("deleteRows sends one DELETE with the queries in the body and returns the count", async () => {
  const api = await fakeAppwrite(() => ({ status: 200, json: { total: 2, rows: [{ $id: "a" }, { $id: "b" }] } }));
  try {
    const result = await new TablesDB(api.client).deleteRows({
      databaseId: "bouncer-db",
      tableId: "match-commentary",
      queries: [Query.equal("match_id", ["1", "2"]), Query.lessThan("$createdAt", "2026-12-01T00:00:00.000Z"), Query.limit(100)],
    });
    assert.equal(result.total, 2);
    assert.equal(api.seen.length, 1);
    assert.equal(api.seen[0].method, "DELETE");
    assert.equal(api.seen[0].path, "/v1/tablesdb/bouncer-db/tables/match-commentary/rows");
    const queries = JSON.parse(api.seen[0].body).queries.map((q) => JSON.parse(q));
    assert.deepEqual(queries[0], { method: "equal", attribute: "match_id", values: ["1", "2"] });
    assert.deepEqual(queries.map((q) => q.method), ["equal", "lessThan", "limit"]);
  } finally {
    await api.close();
  }
});

test("a write-budget 402 reaches the prune's check with its code and type", async () => {
  const api = await fakeAppwrite(() => ({
    status: 402,
    json: { message: "Writes limit exceeded", code: 402, type: "limit_databases_writes_exceeded" },
  }));
  try {
    await assert.rejects(
      new TablesDB(api.client).deleteRows({ databaseId: "bouncer-db", tableId: "match-commentary", queries: [] }),
      (e) => {
        assert.equal(e.code, 402);
        assert.equal(e.type, "limit_databases_writes_exceeded");
        return true;
      },
    );
  } finally {
    await api.close();
  }
});
