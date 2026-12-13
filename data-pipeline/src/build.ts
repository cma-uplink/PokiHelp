import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { ensureShowdown } from "./showdown.ts";
import { extract } from "./extract.ts";
import { validate } from "./validate.ts";
import { nextDataVersion, sameContent } from "./version.ts";
import type { GameData, GameDataBody } from "./types.ts";

const root = new URL("../../", import.meta.url);
const path = (p: string) => fileURLToPath(new URL(p, root));
const OUT = path("data/champions.json");
const ASSET = path("app/src/main/assets/champions.json");

const sha = readFileSync(path("data-pipeline/showdown-version.txt"), "utf8").trim();
const extra = JSON.parse(readFileSync(path("data-pipeline/upcoming-extra.json"), "utf8"));

const body = extract(ensureShowdown(sha), extra);
const old: GameData | null = existsSync(OUT) ? JSON.parse(readFileSync(OUT, "utf8")) : null;

if (old && old.showdownCommit === sha) {
  const { dataVersion, generatedAt, showdownCommit, ...oldBody } = old;
  if (sameContent(oldBody as GameDataBody, body)) {
    console.log(`Unchanged (dataVersion ${old.dataVersion}). Nothing written.`);
    process.exit(0);
  }
}

const data: GameData = {
  ...body,
  dataVersion: nextDataVersion(old?.dataVersion ?? null, new Date()),
  generatedAt: new Date().toISOString(),
  showdownCommit: sha,
};
const requiredUpcoming = body.species.filter((s) => s.status === "upcoming").map((s) => s.id);
const problems = validate(data, { requiredUpcoming });
if (problems.length) {
  console.error(`Validation failed (${problems.length}):\n` + problems.slice(0, 50).join("\n"));
  process.exit(1);
}

const json = JSON.stringify(data);
for (const file of [OUT, ASSET]) { mkdirSync(dirname(file), { recursive: true }); writeFileSync(file, json); }
const legal = data.species.filter((s) => s.status === "legal").length;
console.log(`Wrote dataVersion ${data.dataVersion}: ${legal} legal, ${requiredUpcoming.length} upcoming, ` +
  `${data.moves.length} moves, ${data.abilities.length} abilities, ${data.items.length} items, ` +
  `${data.regulation}, maxSpTotal ${data.rules.maxSpTotal}, ${(json.length / 1024).toFixed(0)} KB`);
