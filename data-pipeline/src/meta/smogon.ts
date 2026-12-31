import type { GameData } from "../types.ts";
import type { OverallShare, Share, SpreadShare, UsageFormat, UsageMon } from "./types.ts";

export const CUTOFF = 1630;
export const MIN_USAGE = 0.005;
export const MAX_ENTRIES = 120;
/** What a format's name starts with, as a pattern: Showdown puts the year in the doubles name, so any year counts. */
export const KINDS = { doubles: "gen9championsvgc\\d{4}reg", singles: "gen9championsbssreg" } as const;

/** Showdown toID: lower-case, drop everything but a-z and 0-9. */
export const toID = (s: string): string => s.toLowerCase().replace(/[^a-z0-9]/g, "");
export const round4 = (x: number): number => Math.round(x * 1e4) / 1e4;
/** "Reg M-D" -> "d"; null when the name has no M-letter. */
export const letterOf = (regulation: string): string | null => /M-([A-Z])/i.exec(regulation)?.[1].toLowerCase() ?? null;
export const regulationName = (letter: string): string => `Reg M-${letter.toUpperCase()}`;

/** Nature name -> [raised, lowered] stat; neutral natures have nulls. */
export const NATURES: Record<string, [string | null, string | null]> = {
  Hardy: [null, null], Docile: [null, null], Serious: [null, null], Bashful: [null, null], Quirky: [null, null],
  Lonely: ["atk", "def"], Brave: ["atk", "spe"], Adamant: ["atk", "spa"], Naughty: ["atk", "spd"],
  Bold: ["def", "atk"], Relaxed: ["def", "spe"], Impish: ["def", "spa"], Lax: ["def", "spd"],
  Timid: ["spe", "atk"], Hasty: ["spe", "def"], Jolly: ["spe", "spa"], Naive: ["spe", "spd"],
  Modest: ["spa", "atk"], Mild: ["spa", "def"], Quiet: ["spa", "spe"], Rash: ["spa", "spd"],
  Calm: ["spd", "atk"], Gentle: ["spd", "def"], Sassy: ["spd", "spe"], Careful: ["spd", "spa"],
};

/** "Adamant:2/32/0/0/0/32" -> nature and SP; null when malformed or the SP break the data rules. */
export function parseSpread(s: string, rules: GameData["rules"]): { nature: string; sp: number[] } | null {
  const m = /^([A-Za-z]+):(\d+)\/(\d+)\/(\d+)\/(\d+)\/(\d+)\/(\d+)$/.exec(s);
  if (!m || !Object.hasOwn(NATURES, m[1])) return null;
  const sp = m.slice(2).map(Number);
  if (sp.some((v) => v > rules.maxSpPerStat) || sp.reduce((a, b) => a + b, 0) > rules.maxSpTotal) return null;
  return { nature: m[1], sp };
}

/** "YYYY-MM" folders of the stats index, newest first. */
export function parseMonths(html: string): string[] {
  return [...new Set([...html.matchAll(/href="(\d{4}-\d{2})\/"/g)].map((m) => m[1]))].sort().reverse();
}

/** Letters of "<prefix>m<x>-1630.txt" ([prefix] is a pattern) in a month listing, newest letter first. Best-of-3 ("regmcbo3") never matches. */
export function formatLetters(html: string, prefix: string): string[] {
  const re = new RegExp(`href="${prefix}m([a-z])-${CUTOFF}\\.txt"`, "g");
  return [...new Set([...html.matchAll(re)].map((m) => m[1]))].sort().reverse();
}

/** The full name behind "<prefix>m<letter>" in a month listing ("gen9championsvgc2027regmd"), the newest year when there are two. */
export function formatNamed(html: string, prefix: string, letter: string): string | null {
  const re = new RegExp(`href="(${prefix}m${letter})-${CUTOFF}\\.txt"`, "g");
  return [...html.matchAll(re)].map((m) => m[1]).sort().at(-1) ?? null;
}

/** A usage or leads table: [name, Usage % / 100] in rank order, and the "Total ...:" count. */
export function parseTable(txt: string): { rows: [string, number][]; total: number } {
  const rows: [string, number][] = [];
  for (const line of txt.split("\n")) {
    const m = /^\|\s*\d+\s*\|\s*(.+?)\s*\|\s*([\d.]+)%/.exec(line);
    if (m) rows.push([m[1], Number(m[2]) / 100]);
  }
  return { rows, total: Number(/^Total [a-z]+:\s*(\d+)/m.exec(txt)?.[1] ?? 0) };
}

export interface ChaosEntry {
  usage: number;
  Abilities: Record<string, number>; Items: Record<string, number>; Moves: Record<string, number>;
  Spreads: Record<string, number>; Teammates: Record<string, number>;
}
export interface Chaos { info: { metagame: string; "number of battles": number }; data: Record<string, ChaosEntry> }

/** A month whose table feeds trend and last month's numbers; [letter] is that month's format letter. */
export interface HistoryMonth { month: string; letter: string; txt: string }

export interface FormatInput {
  format: string; letter: string; month: string;
  chaos: Chaos; leadsTxt: string;
  history: HistoryMonth[]; // oldest first, months before [month]
  champions: GameData;
}

const byWeight = (a: [string, number], b: [string, number]) => b[1] - a[1] || (a[0] < b[0] ? -1 : a[0] > b[0] ? 1 : 0);

/** Top [n] keys by weight as shares of [total]; [map] renames a key, null drops it. */
function top(weights: Record<string, number>, total: number, n: number, map: (k: string) => string | null): Share[] {
  const out: Share[] = [];
  for (const [k, w] of Object.entries(weights).sort(byWeight)) {
    const id = map(k);
    if (id === null || out.some((s) => s.id === id)) continue;
    out.push({ id, p: round4(w / total) });
    if (out.length === n) break;
  }
  return out;
}

/**
 * Every [known] id with its share of all Pokémon on teams, most used first: each chaos entry counts by its usage, the
 * long tail under MIN_USAGE included. "No item" and shares that round to 0 are left out, so items sum to a bit under 1.
 */
export function overall(chaos: Chaos, field: "Items" | "Abilities" | "Moves", known: Set<string>): OverallShare[] {
  const sums: Record<string, number> = {};
  let all = 0;
  for (const e of Object.values(chaos.data)) {
    const total = Object.values(e.Abilities).reduce((a, b) => a + b, 0);
    if (!total) continue;
    all += e.usage;
    for (const [id, w] of Object.entries(e[field])) if (known.has(id)) sums[id] = (sums[id] ?? 0) + (e.usage * w) / total;
  }
  return Object.entries(sums).sort(byWeight).map(([id, w]) => ({ id, pct: Math.round((w / all) * 1e5) / 1e5 })).filter((s) => s.pct > 0);
}

const rest = (shares: { p: number }[]) => Math.max(0, round4(1 - shares.reduce((a, s) => a + s.p, 0)));

/** Known species ids of a table in rank order, with their usage. */
function knownRows(txt: string, species: Set<string>): Map<string, number> {
  return new Map(parseTable(txt).rows.map(([n, u]) => [toID(n), u] as [string, number]).filter(([id]) => species.has(id)));
}

/** One format of usage.json from the chaos file, the leads table and earlier months' tables (spec 7.2 steps 4-7). */
export function buildFormat(inp: FormatInput): { format: UsageFormat; dropped: string[] } {
  const d = inp.champions;
  const species = new Map(d.species.map((s) => [s.id, s]));
  const ids = new Set(species.keys());
  const items = new Set(d.items.map((i) => i.id));
  const moves = new Set(d.moves.map((m) => m.id));
  const abilities = new Set(d.abilities.map((a) => a.id));
  const dropped: string[] = [];

  const entries = Object.entries(inp.chaos.data)
    .filter(([name]) => ids.has(toID(name)) || (dropped.push(name), false))
    .filter(([, e]) => e.usage >= MIN_USAGE)
    .sort((a, b) => b[1].usage - a[1].usage || (toID(a[0]) < toID(b[0]) ? -1 : 1))
    .slice(0, MAX_ENTRIES);

  const leads = knownRows(inp.leadsTxt, ids);
  const tables = inp.history.map((h) => knownRows(h.txt, ids));
  const prev = tables.at(-1);
  const prevRanks = new Map([...(prev?.keys() ?? [])].map((id, i) => [id, i + 1]));

  const pokemon: UsageMon[] = entries.map(([name, e], i) => {
    const id = toID(name);
    const s = species.get(id)!;
    const total = Object.values(e.Abilities).reduce((a, b) => a + b, 0);
    const itemShares = top(e.Items, total, 8, (k) => (k === "nothing" ? "" : items.has(k) ? k : null));
    const spreads: SpreadShare[] = Object.entries(e.Spreads).sort(byWeight)
      .filter(([k]) => parseSpread(k, d.rules) !== null).slice(0, 8)
      .map(([spread, w]) => ({ spread, p: round4(w / total) }));
    return {
      id,
      rank: i + 1,
      usage: round4(e.usage),
      prevUsage: prev?.has(id) ? round4(prev.get(id)!) : null,
      prevRank: prevRanks.get(id) ?? null,
      lead: leads.has(id) ? round4(leads.get(id)!) : null,
      base: s.forme?.includes("Mega") ? toID(s.battleOnly ?? s.baseSpecies) : null,
      trend: [...tables.map((t) => (t.has(id) ? round4(t.get(id)!) : null)), round4(e.usage)],
      abilities: top(e.Abilities, total, Infinity, (k) => (abilities.has(k) ? k : null)),
      items: itemShares,
      moves: top(e.Moves, total, 12, (k) => (moves.has(k) ? k : null)),
      spreads,
      teammates: top(e.Teammates, total, 10, (k) => (ids.has(toID(k)) && toID(k) !== id ? toID(k) : null)),
      otherItems: rest(itemShares),
      otherSpreads: rest(spreads),
    };
  });

  const months = [...inp.history.map((h) => h.month), inp.month];
  const letters = [...inp.history.map((h) => h.letter), inp.letter];
  return {
    format: {
      format: inp.format,
      regulation: regulationName(inp.letter),
      month: inp.month,
      cutoff: CUTOFF,
      battles: inp.chaos.info["number of battles"],
      months,
      regChanges: months.filter((_, i) => i > 0 && letters[i] !== letters[i - 1]),
      pokemon,
      itemUsage: overall(inp.chaos, "Items", items),
      abilityUsage: overall(inp.chaos, "Abilities", abilities),
      moveUsage: overall(inp.chaos, "Moves", moves),
    },
    dropped,
  };
}
