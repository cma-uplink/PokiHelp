import { test } from "node:test";
import assert from "node:assert/strict";
import { legalSets, mergeRegulations, type Found } from "../src/meta/build-regulations.ts";

const found = (name: string, species: string[], items: string[] = ["lifeorb"]): Found => ({ name, format: `[Gen 9 Champions] VGC 2026 ${name}`, legal: { species, items } });
const DATES: Record<string, string> = { "Reg M-B": "2026-06-17", "Reg M-C": "2026-09-09" };
const startOf = (f: Found) => DATES[f.name] ?? null;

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
