import { test } from "node:test";
import assert from "node:assert/strict";
import { validate } from "../src/validate.ts";
import type { GameData } from "../src/types.ts";

function sample(): GameData {
  return {
    schemaVersion: 2, dataVersion: 202612130, generatedAt: "2026-12-13T00:00:00Z",
    showdownCommit: "24c80eefdadc02bbcac1d3a3e69c9f89dad244f7",
    regulation: "Reg M-D",
    rules: { level: 50, maxSpPerStat: 32, maxSpTotal: 66 },
    species: [{
      id: "garchomp", num: 445, name: "Garchomp", types: ["Dragon", "Ground"],
      baseStats: { hp: 108, atk: 130, def: 95, spa: 80, spd: 85, spe: 102 },
      abilities: { "0": "sandveil", "1": null, H: "roughskin" },
      baseSpecies: "garchomp", forme: null, megaItem: null, status: "legal",
      learnset: ["earthquake"], spriteId: "garchomp", weightkg: 95,
    }],
    moves: [{ id: "earthquake", name: "Earthquake", type: "Ground", category: "Physical",
      power: 100, accuracy: 100, pp: 10, priority: 0, target: "allAdjacent", desc: "Hits adjacent Pokémon.",
      flags: [], recoil: false, secondary: false, willCrit: false }],
    abilities: [{ id: "sandveil", name: "Sand Veil", desc: "", champions: true }, { id: "roughskin", name: "Rough Skin", desc: "", champions: true }],
    items: [],
    typeChart: { Ice: { Dragon: 2, Ground: 2 } },
  };
}

const opts = { minLegal: 1, maxLegal: 10 };

test("valid sample has no problems", () => {
  assert.deepEqual(validate(sample(), opts), []);
});

test("schema violation is reported", () => {
  const d = sample() as any;
  d.rules.level = 100;
  assert.ok(validate(d, opts).some((p) => p.includes("/rules/level")));
});

test("unknown learnset move is reported", () => {
  const d = sample();
  d.species[0].learnset.push("fakemove");
  assert.ok(validate(d, opts).includes("garchomp: unknown move fakemove"));
});

test("unknown ability is reported", () => {
  const d = sample();
  d.species[0].abilities.H = "fakeability";
  assert.ok(validate(d, opts).includes("garchomp: unknown ability fakeability"));
});

test("unknown mega item is reported", () => {
  const d = sample();
  d.species[0].megaItem = "garchompite";
  assert.ok(validate(d, opts).includes("garchomp: unknown item garchompite"));
});

test("unknown type is reported", () => {
  const d = sample();
  d.species[0].types = ["Dragon", "Shadow"];
  assert.ok(validate(d, opts).includes("garchomp: unknown type Shadow"));
});

test("legal count out of range is reported", () => {
  assert.ok(validate(sample(), { minLegal: 2, maxLegal: 10 }).some((p) => p.startsWith("legal species count 1")));
});

test("missing required upcoming species is reported", () => {
  assert.ok(validate(sample(), { ...opts, requiredUpcoming: ["darkraimega"] }).includes("missing upcoming species darkraimega"));
});

test("battleOnly string passes and non-string fails", () => {
  const ok = sample();
  ok.species[0].battleOnly = "Garchomp";
  assert.deepEqual(validate(ok, opts), []);
  const bad = sample() as any;
  bad.species[0].battleOnly = 5;
  assert.ok(validate(bad, opts).some((p) => p.includes("battleOnly")));
});
