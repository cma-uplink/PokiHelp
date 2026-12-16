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
  return { mod: () => mod, abilities: { get: (id: string) => mod.abilities.all().find((a: any) => a.id === id)?.base ?? {} }, formats: { all: () => [format], getRuleTable: () => ({ evLimit: 66 }) } };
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

test("extract exports the damage calc's move flags, recoil, secondaries, weight and Fling power", () => {
  const dex: any = fakeDex([sp("a", { weightkg: 95 })]);
  const mod = dex.mod();
  mod.moves.all = () => [
    { id: "flareblitz", name: "Flare Blitz", type: "Fire", category: "Physical", basePower: 120, accuracy: 100, pp: 15, priority: 0,
      target: "normal", flags: { contact: 1, protect: 1, defrost: 1 }, recoil: [33, 100], secondaries: [{ chance: 10, status: "brn" }] },
    { id: "highjumpkick", name: "High Jump Kick", type: "Fighting", category: "Physical", basePower: 130, accuracy: 90, pp: 10, priority: 0,
      target: "normal", flags: { contact: 1 }, hasCrashDamage: true },
    { id: "frostbreath", name: "Frost Breath", type: "Ice", category: "Special", basePower: 60, accuracy: 90, pp: 10, priority: 0,
      target: "normal", flags: {}, willCrit: true },
    { id: "endeavor", name: "Endeavor", type: "Normal", category: "Physical", basePower: 0, accuracy: 100, pp: 5, priority: 0,
      target: "normal", flags: { contact: 1, noparentalbond: 1 } },
    { id: "solarbeam", name: "Solar Beam", type: "Grass", category: "Special", basePower: 120, accuracy: 100, pp: 10, priority: 0,
      target: "normal", flags: { charge: 1, protect: 1 } },
    { id: "bleakwindstorm", name: "Bleakwind Storm", type: "Flying", category: "Special", basePower: 100, accuracy: 80, pp: 10, priority: 0,
      target: "allAdjacentFoes", flags: { wind: 1, powder: 1, dance: 1, heal: 1, protect: 1 } },
  ];
  mod.items.all = () => [{ id: "ironball", name: "Iron Ball", fling: { basePower: 130 } }, { id: "airballoon", name: "Air Balloon" }];
  const out = extract(dex, []);
  const [flare, hjk, frost, endeavor, solarbeam, kinds] = out.moves;
  assert.deepEqual(flare.flags, ["contact"]);
  assert.deepEqual(endeavor.flags, ["contact", "noparentalbond"]);
  assert.deepEqual(solarbeam.flags, ["charge"]);
  assert.deepEqual(kinds.flags, ["wind", "powder", "dance", "heal"]);
  assert.equal(flare.recoil, true);
  assert.equal(flare.secondary, true);
  assert.equal(hjk.recoil, true);
  assert.equal(hjk.secondary, false);
  assert.equal(frost.willCrit, true);
  assert.equal(out.species[0].weightkg, 95);
  assert.deepEqual(out.items.map((i) => i.fling), [130, null]);
  assert.equal(out.schemaVersion, 2);
});

test("extract keeps Gen 9 abilities Champions lacks, flagged, and drops past and fan-made ones", () => {
  const dex: any = fakeDex([sp("a")]);
  dex.mod().abilities.all = () => [
    { id: "intimidate", name: "Intimidate" },
    { id: "tintedlens", name: "Tinted Lens", isNonstandard: "Unobtainable", base: {} },
    { id: "mountaineer", name: "Mountaineer", isNonstandard: "CAP", base: { isNonstandard: "CAP" } },
    { id: "noability", name: "No Ability" },
  ];
  const out = extract(dex, []);
  assert.deepEqual(out.abilities.map((a) => [a.id, a.champions]), [["intimidate", true], ["tintedlens", false]]);
});
