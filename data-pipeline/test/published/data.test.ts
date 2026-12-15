import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { effectProblems } from "../../src/meta/build-effects.ts";
import { regulationProblems } from "../../src/meta/build-regulations.ts";

const data = JSON.parse(readFileSync(new URL("../../../data/champions.json", import.meta.url), "utf8"));
const desc = (list: any[], id: string) => list.find((x) => x.id === id)?.desc;

test("bundled data has descriptions for well-known entries", () => {
  assert.ok(desc(data.moves, "earthquake"));
  assert.ok(desc(data.abilities, "roughskin"));
  assert.ok(desc(data.items, "lifeorb"));
});

test("nearly all moves, abilities and items have a description", () => {
  for (const key of ["moves", "abilities", "items"]) {
    const list: any[] = data[key];
    const filled = list.filter((x) => x.desc).length;
    assert.ok(filled / list.length > 0.98, `${key}: ${filled}/${list.length}`);
  }
});

const file = (name: string) => JSON.parse(readFileSync(new URL(`../../../data/${name}`, import.meta.url), "utf8"));
const hasKind = (id: string, flag: string) => data.moves.find((m: any) => m.id === id).flags.includes(flag);

test("move kinds for the app's filters", () => {
  assert.ok(hasKind("tailwind", "wind") && hasKind("hurricane", "wind"));
  assert.ok(hasKind("spore", "powder") && hasKind("dragondance", "dance") && hasKind("recover", "heal"));
  assert.ok(!hasKind("earthquake", "wind"));
});

test("regulations.json is publishable and its newest entry fits champions.json", () => {
  const f = file("regulations.json");
  assert.deepEqual(regulationProblems(f, data), []);
  const last = f.regulations.at(-1);
  assert.equal(last.name, data.regulation);
  assert.equal(last.end, null);
  // Not equal: a format can ban a Pokémon that champions.json still calls legal.
  const legal = new Set(data.species.filter((s: any) => s.status === "legal" && (s.megaItem || !s.battleOnly)).map((s: any) => s.id));
  assert.deepEqual(last.legal.species.filter((id: string) => !legal.has(id)), []);
});

test("effects.json is publishable and has the links everyone knows", () => {
  const f = file("effects.json");
  assert.deepEqual(effectProblems(f, data), []);
  const e = Object.fromEntries(f.effects.map((x: any) => [x.id, x]));
  // Only what is still in Champions: a regulation may remove an item named here.
  const has = (id: string, side: "causes" | "blocks", kind: string, ...want: string[]) =>
    want.filter((w) => data[kind].some((x: any) => x.id === w)).forEach((w) => assert.ok(e[id][side][kind].includes(w), `${id} ${side} ${w}`));
  has("brn", "causes", "moves", "willowisp", "scald");
  has("brn", "causes", "abilities", "flamebody", "spicyspray", "synchronize");
  has("brn", "causes", "items", "flameorb");
  has("brn", "blocks", "abilities", "waterveil", "waterbubble", "purifyingsalt");
  has("par", "blocks", "abilities", "limber");
  has("par", "blocks", "items", "cheriberry", "lumberry");
  has("psn", "causes", "moves", "toxicspikes", "direclaw");
  has("slp", "blocks", "abilities", "insomnia", "sweetveil");
  has("frz", "blocks", "moves", "scald", "sunnyday");
  has("confusion", "blocks", "abilities", "owntempo");
  has("flinch", "blocks", "abilities", "innerfocus");
  has("raindance", "causes", "abilities", "drizzle");
  has("raindance", "blocks", "abilities", "cloudnine");
  has("sandstorm", "blocks", "abilities", "overcoat", "magicguard");
  has("grassyterrain", "blocks", "moves", "icespinner");
  has("reflect", "blocks", "moves", "brickbreak");
  has("stealthrock", "blocks", "moves", "rapidspin", "defog");
  has("spikes", "blocks", "abilities", "levitate");
  has("stickyweb", "blocks", "items", "whiteherb");
  assert.ok(!e.brn.blocks.abilities.includes("limber"));
});

test("team-lists.json is publishable, Doubles of the current regulation, and holds counts only", async () => {
  const { teamListProblems } = await import("../../src/meta/team-lists.ts");
  const f = file("team-lists.json");
  assert.deepEqual(teamListProblems(f, data), []);
  assert.equal(f.regulation, file("tournaments.json").regulation);
  assert.deepEqual(Object.keys(f).sort(), ["generatedAt", "label", "regulation", "schema", "source", "sourceUrl", "species", "tournaments", "version"]);
});
