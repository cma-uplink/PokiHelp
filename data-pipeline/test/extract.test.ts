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
    loadTextData: () => ({ Moves: {}, Abilities: {}, Items: {} }),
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

test("extract fills move, ability and item desc from Showdown text data", () => {
  const dex: any = fakeDex([sp("a")]);
  const mod = dex.mod();
  mod.moves.all = () => [{ id: "earthquake", name: "Earthquake", type: "Ground", category: "Physical", basePower: 100, accuracy: 100, pp: 10, priority: 0, target: "allAdjacent" }];
  mod.abilities.all = () => [{ id: "roughskin", name: "Rough Skin" }];
  mod.items.all = () => [{ id: "lifeorb", name: "Life Orb" }];
  mod.loadTextData = () => ({
    Moves: { earthquake: { shortDesc: "Hits adjacent." } },
    Abilities: { roughskin: { desc: "Long text.", shortDesc: "" } },
    Items: { lifeorb: { shortDesc: "1.3x damage." } },
  });
  const out = extract(dex, []);
  assert.equal(out.moves[0].desc, "Hits adjacent.");
  assert.equal(out.abilities[0].desc, "Long text.");
  assert.equal(out.items[0].desc, "1.3x damage.");
});
