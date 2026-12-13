import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";

const data = JSON.parse(readFileSync(new URL("../../data/champions.json", import.meta.url), "utf8"));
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
