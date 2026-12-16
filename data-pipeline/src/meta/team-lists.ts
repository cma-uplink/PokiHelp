import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import type { SeenEvent } from "./build-tournaments.ts";
import { isTeamSpecies, type DeckMon } from "./limitless.ts";
import { toID } from "./smogon.ts";
import type { TeamListFile } from "./types.ts";
import { sizeProblem } from "./validate-meta.ts";

const MIN_EVENTS = 3;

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

/**
 * Builds team-lists.json (team page spec, section 5) from the standings of the tournaments in tournaments.json. Items, moves
 * and abilities are not read, so a typo there drops nobody. All teams go into one sorted pool: a team with its event's date
 * or size could be looked up on the event's page, next to the player's name.
 */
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
  })).filter((e) => {
    if (e.teams.length > e.players) console.warn(`::warning::Team lists: an event with ${e.teams.length} teams from ${e.players} players left out.`);
    return e.teams.length > 0 && e.teams.length <= e.players;
  });
  if (!events.length) throw new Error("No tournament published its team lists.");

  const teams = events.flatMap((e) => e.teams);
  const species = [...new Set(teams.flatMap((t) => t.six))].sort();
  const index = new Map(species.map((id, i) => [id, i]));
  const dates = events.map((e) => e.date).sort();
  console.log(`Team lists: ${teams.length} teams from ${events.length} of ${seen.length} tournaments, ${dropped} teams left out`);
  return {
    schema: 1,
    version: nextDataVersion(oldVersion, now),
    generatedAt: now.toISOString(),
    label: "Limitless",
    source: "Limitless tournament results",
    sourceUrl: "https://play.limitlesstcg.com/tournaments/completed?game=VGC",
    regulation: seen[0].regulation,
    from: dates[0],
    to: dates[dates.length - 1],
    events: events.length,
    species,
    teams: teams.map((t) => [...t.six.map((id) => index.get(id)!).sort((a, b) => a - b), ...t.record]).sort(compareRows),
  };
}

const FIELDS = "events,from,generatedAt,label,regulation,schema,source,sourceUrl,species,teams,to,version";

/**
 * Problems that make team-lists.json unpublishable; empty = fine. An unexpected field or number is one: it could be player
 * data. So is a file much smaller than the published one ([old]): failed downloads must not shift every share and win rate.
 * shortcut: an event scene that really halves is refused every week too; delete data/team-lists.json to accept the new size.
 */
export function teamListProblems(f: TeamListFile, d: GameData, old: TeamListFile | null): string[] {
  const out: string[] = [];
  const known = new Map(d.species.filter(isTeamSpecies).map((s) => [s.id, s.num]));
  const isDate = (x: string) => /^\d{4}-\d{2}-\d{2}$/.test(x);
  if (Object.keys(f).sort().join() !== FIELDS) out.push(`fields ${Object.keys(f)}`);
  if (f.schema !== 1) out.push(`schema ${f.schema}`);
  if (!f.label || !f.source || !f.sourceUrl || !Number.isInteger(f.version)) out.push("missing label, source, sourceUrl or version");
  if (!/^Reg M-[A-Z]$/.test(f.regulation)) out.push(`regulation ${f.regulation}`);
  if (!isDate(f.from) || !isDate(f.to) || f.from > f.to) out.push(`dates ${f.from} to ${f.to}`);
  if (new Set(f.species).size !== f.species.length) out.push("a species listed twice");
  for (const id of f.species) if (!known.has(id)) out.push(`unknown species ${id}`);
  if (!f.teams.length) out.push("no teams");
  f.teams.forEach((row, i) => {
    const nums = row.slice(0, 6).map((x) => known.get(f.species[x]));
    if (row.length !== 9 || row.some((x) => !Number.isInteger(x) || x < 0) || nums.includes(undefined) || new Set(nums).size !== 6) {
      out.push(`team ${i} is ${JSON.stringify(row)}`);
    }
    if (i && compareRows(f.teams[i - 1], row) > 0) out.push(`team ${i} is out of order`);
  });
  if (!(f.events >= MIN_EVENTS)) out.push(`only ${f.events} tournaments`);
  if (old && f.regulation < old.regulation) out.push(`${f.regulation} is an older regulation than the old file's ${old.regulation}`);
  if (old && f.regulation === old.regulation) {
    if (f.events * 2 < old.events) out.push(`${f.events} tournaments, the old file has ${old.events}`);
    if (f.teams.length * 2 < old.teams.length) out.push(`${f.teams.length} teams, the old file has ${old.teams.length}`);
  }
  return [...out, ...sizeProblem(f)];
}
