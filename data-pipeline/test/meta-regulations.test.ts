import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { goneNames, legalSets, mergeRegulations, readRecorded, regulationProblems, type Found } from "../src/meta/build-regulations.ts";
import { regulationMoved } from "../src/meta/regulation-moved.ts";
import type { GameData } from "../src/types.ts";
import type { Regulation, RegulationFile } from "../src/meta/types.ts";

const found = (name: string, species: string[], items: string[] = ["lifeorb"]): Found => ({ name, format: `[Gen 9 Champions] VGC 2026 ${name}`, legal: { species, items } });
const DATES: Record<string, string> = { "Reg M-B": "2026-06-17", "Reg M-C": "2026-09-09" };
const startOf = (f: Found) => DATES[f.name] ?? null;
const regFile = (regulations: Regulation[]): RegulationFile => ({ schema: 1, version: 1, generatedAt: "", source: "s", sourceUrl: "u", regulations });
/** champions.json with only these ids. */
const champions = (species: string[], items: string[]) =>
  ({ species: species.map((id) => ({ id })), items: items.map((id) => ({ id })), moves: [], abilities: [] }) as unknown as GameData;

test("regulations: dates chain, differences are against the one before, the first has no start or differences", () => {
  const [a, b, c] = mergeRegulations([], [found("Reg M-C", ["x", "z"]), found("Reg M-A", ["x"]), found("Reg M-B", ["x", "y"], ["lifeorb", "leek"])], startOf);
  assert.deepEqual([a.id, a.start, a.end, a.added, a.removed], ["regma", null, "2026-06-17", null, null]);
  assert.deepEqual([b.start, b.end, b.added], ["2026-06-17", "2026-09-09", { species: ["y"], items: ["leek"] }]);
  assert.deepEqual([c.end, c.added, c.removed], [null, { species: ["z"], items: [] }, { species: ["y"], items: ["leek"] }]);
});

test("regulations: past lists stay as recorded, the newest is refreshed, a dropped one is kept", () => {
  const old = mergeRegulations([], [found("Reg M-A", ["x"]), found("Reg M-B", ["x", "y"])], startOf);
  const fixed = mergeRegulations(old, [found("Reg M-B", ["x", "y", "fix"])], () => assert.fail("known start dates are not looked up again"));
  assert.deepEqual(fixed[1].legal.species, ["x", "y", "fix"]);
  assert.equal(fixed[1].start, "2026-06-17");
  const sinces: string[] = [];
  const next = mergeRegulations(old, [found("Reg M-B", ["drift"]), found("Reg M-C", ["x"])], (f, since) => (sinces.push(since), startOf(f)));
  assert.deepEqual(next.map((r) => r.legal.species), [["x"], ["x", "y"], ["x"]]);
  assert.deepEqual(sinces, ["2026-06-17"]);
  assert.equal(next[1].end, "2026-09-09");
});

test("legal sets follow each format's own mod and bans; cosmetic and battle-only forms are out, Megas in", () => {
  const species = [
    { id: "a", name: "A", baseSpecies: "A", cosmeticFormes: ["A-Pink"] }, { id: "apink", name: "A-Pink", baseSpecies: "A", forme: "Pink" },
    { id: "amega", name: "A-Mega", baseSpecies: "A", forme: "Mega", isMega: true, battleOnly: "A" },
    { id: "ablade", name: "A-Blade", baseSpecies: "A", forme: "Blade", battleOnly: "A" },
    { id: "banned", name: "Banned", baseSpecies: "Banned" }, { id: "old", name: "Old", baseSpecies: "Old", isNonstandard: "Past" },
  ];
  const mod = {
    species: { all: () => species, get: (n: string) => species.find((s) => s.name === n) },
    items: { all: () => [{ id: "lifeorb" }, { id: "choiceband" }, { id: "gem", isNonstandard: "Future" }] },
  };
  const dex = {
    mod: () => mod,
    formats: {
      all: () => [{ name: "[Gen 9 Champions] VGC 2026 Reg M-C", mod: "champions" }, { name: "[Gen 9 Champions] VGC 2026 Reg M-C (Bo3)" }, { name: "[Gen 9] VGC 2025 Reg I" }],
      getRuleTable: () => ({ isBannedSpecies: (s: any) => s.id === "banned", isBanned: (id: string) => id === "item:choiceband" }),
    },
  };
  assert.deepEqual(legalSets(dex), [{ name: "Reg M-C", format: "[Gen 9 Champions] VGC 2026 Reg M-C", legal: { species: ["a", "amega"], items: ["lifeorb"] } }]);
});

test("regulations: a Pokémon, Mega and item that left champions.json stay in the older lists and in removed", () => {
  const list = mergeRegulations([], [found("Reg M-A", ["flygon", "flygonmega", "x"], ["flygonite", "lifeorb"]), found("Reg M-B", ["x", "y"])], startOf);
  const now = champions(["x", "y"], ["lifeorb"]);
  assert.deepEqual(list[1].removed, { species: ["flygon", "flygonmega"], items: ["flygonite"] });
  assert.deepEqual(regulationProblems(regFile(list), now), []);
  // Banned in the format only: still in champions.json.
  assert.deepEqual(regulationProblems(regFile(list), champions(["flygon", "flygonmega", "x", "y"], ["flygonite", "lifeorb"])), []);
  // The newest list must still fit champions.json, and the differences must fit the lists.
  assert.deepEqual(regulationProblems(regFile(list), champions(["x"], [])), ["Reg M-B: unknown species y", "Reg M-B: unknown item lifeorb"]);
  const wrong = [list[0], { ...list[1], removed: { species: ["typo"], items: [] } }];
  assert.deepEqual(regulationProblems(regFile(wrong), now), ["Reg M-B: added or removed does not match the lists"]);
});

test("regulations: ids that left champions.json keep Showdown's name, or the one recorded before", () => {
  const list = mergeRegulations([], [found("Reg M-A", ["flygon", "gone", "lost", "x"], ["focussash"])], startOf);
  const names: Record<string, string> = { flygon: "Flygon", focussash: "Focus Sash", x: "X" };
  const get = (id: string) => ({ name: names[id] ?? id, exists: id in names });
  assert.deepEqual(goneNames(list, champions(["x"], []), { species: { get }, items: { get } }, { gone: "Gone-Mega" }),
    { flygon: "Flygon", gone: "Gone-Mega", focussash: "Focus Sash" });
});

test("regulations: a missing start date is a problem, except on the first, and is looked up again", () => {
  const list = mergeRegulations([], [found("Reg M-A", ["x"]), found("Reg M-B", ["x"])], () => null);
  const now = champions(["x"], ["lifeorb"]);
  assert.deepEqual(regulationProblems(regFile(list), now), ["Reg M-B: no start date"]);
  const again = mergeRegulations(list, [found("Reg M-B", ["x"])], startOf);
  assert.deepEqual([again[0].end, again[1].start], ["2026-06-17", "2026-06-17"]);
  assert.deepEqual(regulationProblems(regFile(again), now), []);
});

test("regulations: an unreadable file stops the build, and so does a history that lost its beginning", () => {
  const dir = mkdtempSync(join(tmpdir(), "regulations-"));
  try {
    const path = join(dir, "regulations.json");
    assert.equal(readRecorded(path), null);
    for (const bad of ["", "{\"regulations\":[", "{}", "null"]) {
      writeFileSync(path, bad);
      assert.throws(() => readRecorded(path), bad);
    }
    const f = regFile(mergeRegulations([], [found("Reg M-A", ["x"])], startOf));
    writeFileSync(path, JSON.stringify(f));
    assert.deepEqual(readRecorded(path), f);
  } finally { rmSync(dir, { recursive: true }); }
  const late = mergeRegulations([], [found("Reg M-C", ["x"])], startOf);
  assert.deepEqual(regulationProblems(regFile(late), champions(["x"], ["lifeorb"])), ["history starts at Reg M-C, not Reg M-A"]);
});

test("a daily check publishes only for a new regulation or a changed newest list", () => {
  const old = regFile(mergeRegulations([], [found("Reg M-A", ["x"]), found("Reg M-B", ["x", "y"])], startOf));
  assert.equal(regulationMoved(old, { ...old, version: 2, generatedAt: "later" }), false);
  assert.equal(regulationMoved(old, regFile(mergeRegulations(old.regulations, [found("Reg M-B", ["x", "y", "z"])], startOf))), true);
  assert.equal(regulationMoved(old, regFile(mergeRegulations(old.regulations, [found("Reg M-C", ["x", "y"])], startOf))), true);
});
