import { test } from "node:test";
import assert from "node:assert/strict";
import { nextDataVersion, sameContent } from "../src/version.ts";

const day = new Date("2026-12-13T12:00:00Z");

test("first version is date times ten", () => {
  assert.equal(nextDataVersion(null, day), 202612130);
});
test("older previous version yields today's base", () => {
  assert.equal(nextDataVersion(202612010, day), 202612130);
});
test("second publish on the same day increments", () => {
  assert.equal(nextDataVersion(202612130, day), 202612131);
});
test("sameContent ignores nothing in the body and compares deeply", () => {
  const a: any = { schemaVersion: 1, regulation: "Reg M-D", rules: {}, species: [], moves: [], abilities: [], items: [], typeChart: {} };
  assert.equal(sameContent(a, structuredClone(a)), true);
  assert.equal(sameContent(a, { ...a, regulation: "Reg M-E" }), false);
});
