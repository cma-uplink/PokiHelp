import { test } from "node:test";
import assert from "node:assert/strict";
import { causedBy, removedBy } from "../src/meta/build-effects.ts";

test("causes are read from move data and from code, nested parts included, but not from comparisons or Fling", () => {
  assert.deepEqual([...causedBy({ status: "brn" })], ["brn"]);
  assert.deepEqual([...causedBy({ secondaries: [{ chance: 30, volatileStatus: "flinch" }] })], ["flinch"]);
  assert.deepEqual([...causedBy({ weather: "RainDance" })], ["raindance"]);
  assert.deepEqual([...causedBy({ condition: { onHit(t: any) { t.trySetStatus("psn"); } } })], ["psn"]);
  assert.deepEqual([...causedBy({ onHit(t: any) { if (t.status === "par") return; t.side.addSideCondition("spikes"); } })], ["spikes"]);
  assert.deepEqual([...causedBy({ secondary: { onHit(this: any, t: any) { t.trySetStatus(this.sample(["psn", "par"])); } } })], ["psn", "par"]);
  assert.deepEqual([...causedBy({ fling: { status: "par" } })], []);
});

test("removals: named side conditions, all terrains, thawing moves", () => {
  assert.deepEqual([...removedBy({ onTryHit(p: any) { p.side.removeSideCondition("reflect"); } })], ["reflect"]);
  assert.equal(removedBy({ onHit(this: any) { this.field.clearTerrain(); } }).size, 4);
  assert.deepEqual([...removedBy({ flags: { defrost: 1 } })], ["frz"]);
  assert.deepEqual([...removedBy({ onHit(s: any) { s.sideConditions["spikes"] = 1; } })], []);
});
