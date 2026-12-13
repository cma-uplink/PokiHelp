import { test } from "node:test";
import assert from "node:assert/strict";
import { extract } from "../src/extract.ts";

const sp = (id: string, extra: object = {}) => ({
  id, num: 1, name: id, types: ["Normal"], baseStats: { hp: 1, atk: 1, def: 1, spa: 1, spd: 1, spe: 1 },
  abilities: { "0": "Ability", "1": "", H: "" }, baseSpecies: id, forme: "", spriteid: id, ...extra,
});

function fakeDex(species: any[]) {
  const mod = {
    types: { all: () => [{ name: "Normal" }], get: () => ({ damageTaken: {} }) },
    moves: { all: () => [] },
    abilities: { all: () => [] },
    items: { all: () => [] },
    species: { all: () => species, get: () => ({}), getMovePool: () => new Set() },
  };
  const format = { name: "[Gen 9 Champions] VGC 2026 Reg M-D", mod: "champions", gameType: "doubles" };
  return { mod: () => mod, formats: { all: () => [format], getRuleTable: () => ({ evLimit: 66 }) } };
}

test("extract maps battleOnly from Showdown species", () => {
  const out = extract(fakeDex([
    sp("a", { battleOnly: "Aegislash" }),
    sp("b", { battleOnly: ["Darmanitan", "Darmanitan-Galar"] }),
    sp("c"),
  ]), []);
  const by = Object.fromEntries(out.species.map((s) => [s.id, s.battleOnly]));
  assert.equal(by.a, "Aegislash");
  assert.equal(by.b, "Darmanitan");
  assert.equal(by.c, null);
});
