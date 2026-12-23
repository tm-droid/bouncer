import { test } from "node:test";
import assert from "node:assert/strict";
import { forEachNextFlightPayload } from "../src/nextflight.js";

const rowsOf = (...pushes) => {
  const out = [];
  const html = pushes.map((p) => `<script>self.__next_f.push(${JSON.stringify([1, p])})</script>`).join("");
  forEachNextFlightPayload(html, (d) => out.push(d));
  return out;
};

// Cricbuzz moved from one row per push to the whole stream in one push in late November 2026. The old
// reader then found nothing on any page, and the match lists stood still for a month.
test("reads every row of a page sent in one push", () => {
  assert.deepEqual(
    rowsOf('1:"$Sreact.fragment"\n9:I[33,[],"x"]\na:{"n":1}\nb:T5,caf\u00e9c:{"n":2}\nd:[{"n":3}]\n'),
    [[33, [], "x"], { n: 1 }, { n: 2 }, [{ n: 3 }]],
  );
});

test("joins a row cut across two pushes", () => {
  assert.deepEqual(rowsOf('a:{"n":1}\nb:{"n":[2', ",3]}\n"), [{ n: 1 }, { n: [2, 3] }]);
});

test("still reads one row per push, with or without its newline", () => {
  assert.deepEqual(rowsOf('a:{"n":1}', 'b:{"n":2}\n', '1:HL["x"]'), [{ n: 1 }, { n: 2 }]);
});
