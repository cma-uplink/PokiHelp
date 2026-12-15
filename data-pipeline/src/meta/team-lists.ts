import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import type { SeenEvent } from "./build-tournaments.ts";
import { isTeamSpecies, type DeckMon } from "./limitless.ts";
import { toID } from "./smogon.ts";
import type { TeamListFile } from "./types.ts";
import { sizeProblem } from "./validate-meta.ts";

/**
 * Our id for the form a team holds, or null. Limitless lists the base form of a Mega, like we do. Some players enter plain
 * "floette" holding Floettite: only the Eternal Flower form can use that stone, so the stone names the form.
 */
export function teamSpecies(m: DeckMon, d: GameData): string | null {
  const id = toID(m.id);
  const item = toID(m.item ?? "");
  const held = d.species.some((s) => s.id === id) ? id
    : toID(d.species.find((s) => s.megaItem === item && s.battleOnly && toID(s.baseSpecies) === id)?.battleOnly ?? "");
  return d.species.some((s) => s.id === held && isTeamSpecies(s)) ? held : null;
}

const compareRows = (a: number[], b: number[]) => a.map((x, i) => x - b[i]).find((x) => x !== 0) ?? 0;

/** Builds team-lists.json (team page spec, section 5). Items, moves and abilities are not read, so a typo there drops nobody. */
export function buildTeamLists(seen: SeenEvent[], champions: GameData, oldVersion: number | null, now: Date): TeamListFile {
  const num = new Map(champions.species.map((s) => [s.id, s.num]));
  let dropped = 0;
  const events = seen.map((e) => ({
    date: e.date, players: e.players,
    teams: e.standings.flatMap((s) => {
      const six = (s?.decklist ?? []).map((m) => teamSpecies(m, champions)).filter((x) => x !== null);
      if (!s?.record || s.decklist?.length !== 6 || new Set(six.map((x) => num.get(x))).size !== 6) { dropped++; return []; }
      return [{ six, record: [s.record.wins ?? 0, s.record.losses ?? 0, s.record.ties ?? 0] }];
    }),
  })).filter((e) => e.teams.length);
  if (!events.length) throw new Error("No tournament published its team lists.");

  const species = [...new Set(events.flatMap((e) => e.teams.flatMap((t) => t.six)))].sort();
  const index = new Map(species.map((id, i) => [id, i]));
  const tournaments = events.map((e) => ({
    date: e.date, players: e.players,
    teams: e.teams.map((t) => [...t.six.map((id) => index.get(id)!).sort((a, b) => a - b), ...t.record]).sort(compareRows),
  })).sort((a, b) => (a.date < b.date ? 1 : a.date > b.date ? -1 : b.players - a.players));
  console.log(`Team lists: ${events.reduce((n, e) => n + e.teams.length, 0)} teams from ${events.length} of ${seen.length} tournaments, ${dropped} left out`);
  return {
    schema: 1,
    version: nextDataVersion(oldVersion, now),
    generatedAt: now.toISOString(),
    label: "Limitless",
    source: "Limitless tournament results",
    sourceUrl: "https://play.limitlesstcg.com/tournaments/completed?game=VGC",
    regulation: seen[0].regulation,
    species,
    tournaments,
  };
}

/** Problems that make team-lists.json unpublishable; empty = fine. An unexpected field or number is one: it could be player data. */
export function teamListProblems(f: TeamListFile, d: GameData): string[] {
  const out: string[] = [];
  const known = new Map(d.species.filter(isTeamSpecies).map((s) => [s.id, s.num]));
  if (f.schema !== 1) out.push(`schema ${f.schema}`);
  if (!f.label || !f.source || !f.sourceUrl || !Number.isInteger(f.version)) out.push("missing label, source, sourceUrl or version");
  if (!/^Reg M-[A-Z]$/.test(f.regulation)) out.push(`regulation ${f.regulation}`);
  if (new Set(f.species).size !== f.species.length) out.push("a species listed twice");
  for (const id of f.species) if (!known.has(id)) out.push(`unknown species ${id}`);
  if (!f.tournaments.length) out.push("no tournaments");
  f.tournaments.forEach((t, i) => {
    const at = `tournament ${i}`;
    if (Object.keys(t).sort().join() !== "date,players,teams") out.push(`${at}: fields ${Object.keys(t)}`);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(t.date)) out.push(`${at}: date ${t.date}`);
    if (!t.teams.length || !Number.isInteger(t.players) || t.teams.length > t.players) out.push(`${at}: ${t.teams.length} teams, ${t.players} players`);
    t.teams.forEach((row, j) => {
      const nums = row.slice(0, 6).map((x) => known.get(f.species[x]));
      if (row.length !== 9 || row.some((x) => !Number.isInteger(x) || x < 0) || nums.includes(undefined) || new Set(nums).size !== 6) {
        out.push(`${at}: team ${j} is ${JSON.stringify(row)}`);
      }
    });
  });
  return [...out, ...sizeProblem(f)];
}
