import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { causedBy, removedBy } from "../src/meta/build-effects.ts";
import { EFFECTS } from "../src/meta/effects-text.ts";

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

test("text: abilities that block a status only at times come with their condition; White Herb undoes Sticky Web", () => {
  const listed = EFFECTS.filter((e) => e.blocks?.abilities?.includes("leafguard"));
  assert.deepEqual(listed.map((e) => e.id), ["brn", "par", "psn", "tox", "slp", "frz"]);
  for (const e of listed) {
    const note = e.details.find((d) => d.includes("Leaf Guard")) ?? "";
    for (const word of ["sun", "Hydration", "rain", "Flower Veil", "Grass types", "Healer", "Shed Skin", "chance", "Natural Cure"]) assert.ok(note.includes(word), `${e.id}: ${word}`);
  }
  assert.equal(EFFECTS.find((e) => e.id === "stickyweb")!.blocks!.items, "whiteherb");
});

test("workflows: published files are checked by App CI and before a data commit, never before a refresh", () => {
  const read = (p: string) => readFileSync(new URL(`../../${p}`, import.meta.url), "utf8").replaceAll("\r\n", "\n");
  const [app, data, meta] = ["app", "data", "meta"].map((n) => read(`.github/workflows/${n}.yml`));
  assert.ok(app.includes("run: npm run test:data"));
  assert.ok(!data.includes("test:data") && !meta.includes("test:data"));
  assert.equal(JSON.parse(read("data-pipeline/package.json")).scripts.test, "tsx --test test/*.test.ts");
  assert.match(data, /id: regulations\n\s+run: npm run build-regulations\n\s+- id: news\n\s+run: npm run regulation-moved/);
  // Runs after a failed effects build too, and the commit waits for it.
  assert.match(data, /- id: effects_fit\n\s+if: \$\{\{ !cancelled\(\) && steps\.news\.outcome == 'success' && \(env\.FULL == 'true' \|\| steps\.news\.outputs\.moved == 'true'\) \}\}\n\s+run: npm run check-effects/);
  assert.match(data, /name: Commit if changed\n\s+if: \$\{\{ !cancelled\(\) && steps\.effects_fit\.outcome == 'success' \}\}/);
});
