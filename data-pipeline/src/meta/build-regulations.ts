import { readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { ensureShowdown, formatAddedOn } from "../showdown.ts";
import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import { regulationName } from "./smogon.ts";
import type { Legal, Regulation, RegulationFile } from "./types.ts";
import { ids, publishMeta, readJson, repoPath, sizeProblem } from "./validate-meta.ts";

/** Just before Showdown's first Champions commit: where the search for a start date begins when no earlier one is known. */
const FIRST = "2026-04-01";

export interface Found { name: string; format: string; legal: Legal }

/** What each "VGC <year> Reg M-X" format in this Showdown allows. Cosmetic and battle-only forms are left out; Megas are in. */
export function legalSets(dex: any): Found[] {
  return dex.formats.all().flatMap((f: any) => {
    const letter = /^\[Gen 9 Champions\] VGC \d{4} Reg M-([A-Z])$/.exec(f.name)?.[1];
    if (!letter) return [];
    const mod = dex.mod(f.mod);
    const rules = dex.formats.getRuleTable(f);
    const species = mod.species.all().filter((s: any) => !s.isNonstandard && s.tier !== "Illegal" && !rules.isBannedSpecies(s) &&
      (s.isMega || !s.battleOnly) && !(s.forme && mod.species.get(s.baseSpecies).cosmeticFormes?.includes(s.name)));
    const items = mod.items.all().filter((i: any) => !i.isNonstandard && !rules.isBanned(`item:${i.id}`));
    return [{ name: regulationName(letter), format: f.name, legal: { species: species.map((s: any) => s.id).sort(), items: items.map((i: any) => i.id).sort() } }];
  });
}

const minus = (a: string[], b: string[]) => a.filter((x) => !b.includes(x));
const diff = (a: Legal, b: Legal): Legal => ({ species: minus(a.species, b.species), items: minus(a.items, b.items) });

/**
 * [old] plus [found], in letter order, with end dates and differences worked out again. Only the newest regulation's
 * list is refreshed: a past one is kept as it was recorded, because Showdown drops or stops maintaining old formats.
 * [startOf] gives a new entry's start date. The first regulation gets none: Showdown added it together with the whole game.
 */
export function mergeRegulations(old: Regulation[], found: Found[], startOf: (f: Found, since: string) => string | null): Regulation[] {
  const all = new Map(old.map((r) => [r.name, r]));
  const sorted = [...found].sort((a, b) => (a.name < b.name ? -1 : 1));
  const newest = [...all.keys(), ...sorted.map((f) => f.name)].sort().at(-1);
  for (const f of sorted) {
    const had = all.get(f.name);
    if (had && f.name !== newest) continue;
    const before = [...all.values()].filter((r) => r.name < f.name).sort((a, b) => (a.name < b.name ? -1 : 1));
    const since = before.findLast((r) => r.start)?.start ?? FIRST;
    const start = had ? had.start : before.length ? startOf(f, since) : null;
    all.set(f.name, { id: f.name.toLowerCase().replace(/[^a-z]/g, ""), name: f.name, start, end: null, added: null, removed: null, legal: f.legal });
  }
  const list = [...all.values()].sort((a, b) => (a.name < b.name ? -1 : 1));
  return list.map((r, i) => ({
    ...r,
    end: list[i + 1]?.start ?? null,
    added: i ? diff(r.legal, list[i - 1].legal) : null,
    removed: i ? diff(list[i - 1].legal, r.legal) : null,
  }));
}

/** Problems that make regulations.json unpublishable; empty = fine. */
export function regulationProblems(f: RegulationFile, d: GameData): string[] {
  const out: string[] = [];
  const k = ids(d);
  if (!f.regulations.length) out.push("no regulations");
  for (const r of f.regulations) {
    if (!r.legal.species.length || !r.legal.items.length) out.push(`${r.name}: empty list`);
    for (const l of [r.legal, r.added, r.removed]) {
      for (const s of l?.species ?? []) if (!k.species.has(s)) out.push(`${r.name}: unknown species ${s}`);
      for (const i of l?.items ?? []) if (!k.items.has(i)) out.push(`${r.name}: unknown item ${i}`);
    }
    for (const day of [r.start, r.end]) if (day !== null && !/^\d{4}-\d{2}-\d{2}$/.test(day)) out.push(`${r.name}: date ${day}`);
    if (r.start && r.end && r.start >= r.end) out.push(`${r.name}: ends ${r.end} before it starts`);
  }
  return [...out, ...sizeProblem(f)];
}

/** `npm run build-regulations [-- <older Showdown commit>]`: the older commit is only for adding a regulation the pinned one dropped. */
if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const champions: GameData = JSON.parse(readFileSync(repoPath("data/champions.json"), "utf8"));
  const sha = process.argv[2] ?? readFileSync(repoPath("data-pipeline/showdown-version.txt"), "utf8").trim();
  const found = legalSets(ensureShowdown(sha));
  const old = readJson<RegulationFile>(repoPath("data/regulations.json"))?.regulations ?? [];
  const now = new Date();
  await publishMeta<RegulationFile>("regulations.json", async (oldVersion) => ({
    schema: 1,
    version: nextDataVersion(oldVersion, now),
    generatedAt: now.toISOString(),
    source: "Pokémon Showdown formats",
    sourceUrl: "https://pokemonshowdown.com/",
    regulations: mergeRegulations(old, found, (f, since) => {
      const day = formatAddedOn(sha, f.format, since);
      if (!day) console.warn(`::warning::No start date found for ${f.name}`);
      return day;
    }),
  }), (f) => regulationProblems(f, champions));
}
