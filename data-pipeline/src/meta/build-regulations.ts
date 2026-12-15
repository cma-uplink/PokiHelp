import { existsSync, readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { isDeepStrictEqual } from "node:util";
import { ensureShowdown, formatAddedOn } from "../showdown.ts";
import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import { regulationName } from "./smogon.ts";
import type { Legal, Regulation, RegulationFile } from "./types.ts";
import { ids, publishMeta, repoPath, sizeProblem } from "./validate-meta.ts";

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
    const start = had?.start ?? (before.length ? startOf(f, since) : null);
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

/** The published file; null when there is none. Throws when it can't be read: an empty start would lose the past regulations. */
export function readRecorded(path: string): RegulationFile | null {
  if (!existsSync(path)) return null;
  const f: RegulationFile = JSON.parse(readFileSync(path, "utf8"));
  if (!Array.isArray(f?.regulations)) throw new Error(`${path} has no regulations list`);
  return f;
}

/** Names for the recorded ids that [d] no longer has, from Showdown or else as recorded in [old]. An id without either is left out. */
export function goneNames(regulations: Regulation[], d: GameData, dex: any, old: Record<string, string> = {}): Record<string, string> {
  const k = ids(d);
  const out: Record<string, string> = {};
  for (const { legal } of regulations) for (const kind of ["species", "items"] as const) for (const id of legal[kind]) {
    if (k[kind].has(id)) continue;
    const s = dex[kind].get(id);
    const name = s.exists ? s.name : old[id];
    if (name) out[id] = name;
  }
  return out;
}

/** Problems that make regulations.json unpublishable; empty = fine. Only the newest list must fit champions.json: later regulations can remove things. */
export function regulationProblems(f: RegulationFile, d: GameData): string[] {
  const out: string[] = [];
  const k = ids(d);
  const [first, newest] = [f.regulations[0], f.regulations.at(-1)];
  if (!first || !newest) return ["no regulations"];
  if (first.name !== regulationName("a")) out.push(`history starts at ${first.name}, not ${regulationName("a")}`);
  for (const s of newest.legal.species) if (!k.species.has(s)) out.push(`${newest.name}: unknown species ${s}`);
  for (const i of newest.legal.items) if (!k.items.has(i)) out.push(`${newest.name}: unknown item ${i}`);
  for (const [i, r] of f.regulations.entries()) {
    if (!r.legal.species.length || !r.legal.items.length) out.push(`${r.name}: empty list`);
    const before = f.regulations[i - 1];
    if (!isDeepStrictEqual([r.added, r.removed], before ? [diff(r.legal, before.legal), diff(before.legal, r.legal)] : [null, null])) {
      out.push(`${r.name}: added or removed does not match the lists`);
    }
    if (before && !r.start) out.push(`${r.name}: no start date`);
    for (const day of [r.start, r.end]) if (day !== null && !/^\d{4}-\d{2}-\d{2}$/.test(day)) out.push(`${r.name}: date ${day}`);
    if (r.start && r.end && r.start >= r.end) out.push(`${r.name}: ends ${r.end} before it starts`);
  }
  return [...out, ...sizeProblem(f)];
}

/** `npm run build-regulations [-- <older Showdown commit>]`: the older commit is only for adding a regulation the pinned one dropped. */
if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const champions: GameData = JSON.parse(readFileSync(repoPath("data/champions.json"), "utf8"));
  const sha = process.argv[2] ?? readFileSync(repoPath("data-pipeline/showdown-version.txt"), "utf8").trim();
  const dex = ensureShowdown(sha);
  const old = readRecorded(repoPath("data/regulations.json"));
  const now = new Date();
  const regulations = mergeRegulations(old?.regulations ?? [], legalSets(dex), (f, since) => formatAddedOn(sha, f.format, since));
  const names = goneNames(regulations, champions, dex.mod("champions"), old?.names);
  await publishMeta<RegulationFile>("regulations.json", async (oldVersion) => ({
    schema: 1,
    version: nextDataVersion(oldVersion, now),
    generatedAt: now.toISOString(),
    source: "Pokémon Showdown formats",
    sourceUrl: "https://pokemonshowdown.com/",
    ...(Object.keys(names).length ? { names } : {}),
    regulations,
  }), (f) => regulationProblems(f, champions));
}
