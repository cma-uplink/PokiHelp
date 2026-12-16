import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { isDeepStrictEqual } from "node:util";
import type { GameData } from "../types.ts";
import { MAX_ENTRIES, NATURES } from "./smogon.ts";
import type { Share, TournamentFile, UsageFile } from "./types.ts";

export const MAX_BYTES = 600 * 1024;
export const repoPath = (p: string): string => fileURLToPath(new URL(p, new URL("../../../", import.meta.url)));

const inUnit = (x: unknown) => typeof x === "number" && x >= 0 && x <= 1;
export const sizeProblem = (f: unknown) => {
  const bytes = Buffer.byteLength(JSON.stringify(f));
  return bytes > MAX_BYTES ? [`file is ${bytes} bytes, over ${MAX_BYTES}`] : [];
};

export function ids(d: GameData) {
  return {
    species: new Set(d.species.map((s) => s.id)),
    items: new Set(d.items.map((i) => i.id)),
    moves: new Set(d.moves.map((m) => m.id)),
    abilities: new Set(d.abilities.map((a) => a.id)),
  };
}

/** Problems that make usage.json unpublishable (spec 7.2 step 9); empty = fine. */
export function usageProblems(f: UsageFile, d: GameData): string[] {
  const out: string[] = [];
  const k = ids(d);
  if (f.schema !== 1) out.push(`schema ${f.schema}`);
  if (!f.label || !f.source || !f.sourceUrl || !Number.isInteger(f.version)) out.push("missing label, source, sourceUrl or version");
  if (!f.doubles && !f.singles) out.push("no format");
  for (const fmt of [f.doubles, f.singles]) {
    if (!fmt) continue;
    const at = fmt.format;
    if (!fmt.pokemon.length || fmt.pokemon.length > MAX_ENTRIES) out.push(`${at}: ${fmt.pokemon.length} entries`);
    if (fmt.months.at(-1) !== fmt.month) out.push(`${at}: months must end with ${fmt.month}`);
    const shares = (mon: string, what: string, list: Share[], max: number, known?: Set<string>) => {
      if (list.length > max) out.push(`${mon}: ${list.length} ${what}`);
      for (const s of list) {
        if (!inUnit(s.p)) out.push(`${mon}: ${what} ${s.id} share ${s.p}`);
        if (known && !known.has(s.id)) out.push(`${mon}: unknown ${what} ${s.id}`);
      }
    };
    for (const [what, list, known] of [["item", fmt.itemUsage, k.items], ["ability", fmt.abilityUsage, k.abilities], ["move", fmt.moveUsage, k.moves]] as const) {
      if (!list.length) out.push(`${at}: no overall ${what} usage`);
      for (const s of list) if (!inUnit(s.pct) || !known.has(s.id)) out.push(`${at}: overall ${what} ${s.id} ${s.pct}`);
    }
    fmt.pokemon.forEach((m, i) => {
      if (m.rank !== i + 1) out.push(`${at}: ${m.id} rank ${m.rank}, expected ${i + 1}`);
      if (!k.species.has(m.id)) out.push(`${at}: unknown species ${m.id}`);
      if (m.base !== null && !k.species.has(m.base)) out.push(`${m.id}: unknown base ${m.base}`);
      for (const [name, x] of [["usage", m.usage], ["otherItems", m.otherItems], ["otherSpreads", m.otherSpreads]] as const) {
        if (!inUnit(x)) out.push(`${m.id}: ${name} ${x}`);
      }
      for (const [name, x] of [["prevUsage", m.prevUsage], ["lead", m.lead]] as const) if (x !== null && !inUnit(x)) out.push(`${m.id}: ${name} ${x}`);
      if (m.prevRank !== null && !(Number.isInteger(m.prevRank) && m.prevRank >= 1)) out.push(`${m.id}: prevRank ${m.prevRank}`);
      if (m.trend.length !== fmt.months.length || m.trend.some((x) => x !== null && !inUnit(x))) out.push(`${m.id}: bad trend`);
      shares(m.id, "ability", m.abilities, Infinity, k.abilities);
      shares(m.id, "item", m.items.filter((s) => s.id !== ""), 8, k.items);
      shares(m.id, "move", m.moves, 12, k.moves);
      shares(m.id, "teammate", m.teammates, 10, k.species);
      if (m.spreads.length > 8 || m.spreads.some((s) => !inUnit(s.p))) out.push(`${m.id}: bad spreads`);
    });
  }
  return [...out, ...sizeProblem(f)];
}

/** Problems that make tournaments.json unpublishable; empty = fine. */
export function tournamentProblems(f: TournamentFile, d: GameData): string[] {
  const out: string[] = [];
  const k = ids(d);
  const species = new Map(d.species.map((s) => [s.id, s]));
  const natures = new Set(Object.keys(NATURES).map((n) => n.toUpperCase()));
  if (f.schema !== 1) out.push(`schema ${f.schema}`);
  if (!f.label || !f.source || !f.sourceUrl || !Number.isInteger(f.version)) out.push("missing label, source, sourceUrl or version");
  if (!/^Reg M-[A-Z]$/.test(f.regulation)) out.push(`regulation ${f.regulation}`);
  for (const t of f.tournaments) {
    if (!t.id || !t.name || !/^\d{4}-\d{2}-\d{2}$/.test(t.date) || !Number.isInteger(t.players)) out.push(`${t.id}: bad fields`);
    if (t.url !== `https://play.limitlesstcg.com/tournament/${t.id}/standings`) out.push(`${t.id}: url ${t.url}`);
    if (t.regulation !== f.regulation) out.push(`${t.id}: regulation ${t.regulation}`);
    if (t.bestOf !== 1 && t.bestOf !== 3) out.push(`${t.id}: bestOf ${t.bestOf}`);
    if (t.teams.length === 0 || t.teams.length > 8) out.push(`${t.id}: ${t.teams.length} teams`);
    for (const team of t.teams) {
      const at = `${t.id} #${team.placing}`;
      if (!(team.placing >= 1 && team.placing <= 8) || team.slots.length !== 6) out.push(`${at}: placing or slot count`);
      for (const s of team.slots) {
        const sp = species.get(s.speciesId);
        if (!sp) { out.push(`${at}: unknown species ${s.speciesId}`); continue; }
        if (s.item !== null && !k.items.has(s.item)) out.push(`${at}: unknown item ${s.item}`);
        if (s.ability !== null && !k.abilities.has(s.ability)) out.push(`${at}: unknown ability ${s.ability}`);
        if (s.moves.length !== 4 || s.moves.some((m) => m !== null && !k.moves.has(m))) out.push(`${at}: bad moves on ${s.speciesId}`);
        if (!natures.has(s.nature)) out.push(`${at}: nature ${s.nature}`);
        const v = Object.values(s.sp);
        if (v.length !== 6 || v.some((x) => x < 0 || x > d.rules.maxSpPerStat) || v.reduce((a, b) => a + b, 0) > d.rules.maxSpTotal) {
          out.push(`${at}: SP on ${s.speciesId}`);
        }
      }
    }
  }
  return [...out, ...sizeProblem(f)];
}

type MetaFile = { version: number; generatedAt: string };
const body = ({ version, generatedAt, ...rest }: MetaFile) => rest;

/** Same content apart from version and generatedAt. */
export const sameMeta = (a: MetaFile, b: MetaFile): boolean => isDeepStrictEqual(body(a), body(b));

/**
 * What to write, given data/<name> ([old]), the app asset copy ([asset]; null when missing or unreadable), whether the
 * asset folder exists, and the new build ([file], whose version is above both old and asset versions). A real file must
 * always beat whatever is bundled, so a stale or Sample asset is refreshed even when data/ did not change.
 */
export function decideWrites<T extends MetaFile>(old: T | null, asset: T | null, hasAssetDir: boolean, file: T): { data?: T; asset?: T } {
  if (!old || !sameMeta(old, file)) return hasAssetDir ? { data: file, asset: file } : { data: file };
  if (!hasAssetDir || isDeepStrictEqual(asset, old)) return {};
  // data/ is current but the asset is not: copy data/ when it already outranks the asset, else publish a higher version.
  return (asset?.version ?? -Infinity) < old.version ? { asset: old } : { data: file, asset: file };
}

export const readJson = <T>(f: string): T | null => {
  try { return JSON.parse(readFileSync(f, "utf8")); } catch { return null; }
};

/**
 * Builds data/<name>, validates it, and writes data/<name> and app/src/main/assets/meta/<name> (only when that folder
 * exists: PT0 owns it) as decideWrites says. Versions are nextDataVersion(max(data, asset version), today), so they
 * always exceed the asset's. A failed build throws and a failed validation
 * sets the exit code: both end the job red with nothing written for this file.
 */
export async function publishMeta<T extends MetaFile>(name: string, build: (oldVersion: number | null) => Promise<T>, problems: (f: T, old: T | null) => string[]) {
  const out = repoPath(`data/${name}`);
  const assetPath = repoPath(`app/src/main/assets/meta/${name}`);
  const hasAssetDir = existsSync(dirname(assetPath));
  const old = existsSync(out) ? readJson<T>(out) : null;
  const asset = hasAssetDir && existsSync(assetPath) ? readJson<T>(assetPath) : null;
  const versions = [old?.version, asset?.version].filter((v): v is number => Number.isInteger(v));
  const file = await build(versions.length ? Math.max(...versions) : null);
  const p = problems(file, old);
  if (p.length) {
    console.error(`${name}: validation failed (${p.length}):\n` + p.slice(0, 50).join("\n"));
    process.exitCode = 1; // not exit(): the same job may still publish another file
    return;
  }
  const w = decideWrites(old, asset, hasAssetDir, file);
  if (!hasAssetDir) console.log(`app/src/main/assets/meta missing: data/${name} only.`);
  if (!w.data && !w.asset) { console.log(`${name} unchanged (version ${old?.version}). Nothing written.`); return; }
  if (w.asset) writeFileSync(assetPath, JSON.stringify(w.asset));
  if (w.data) { mkdirSync(dirname(out), { recursive: true }); writeFileSync(out, JSON.stringify(w.data)); }
  const v = (w.data ?? w.asset)!;
  console.log(`Wrote ${name} version ${v.version} to ${[w.data && "data", w.asset && "assets"].filter(Boolean).join(" and ")}, ` +
    `${(Buffer.byteLength(JSON.stringify(v)) / 1024).toFixed(0)} KB`);
}
