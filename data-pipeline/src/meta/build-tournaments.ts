import { existsSync, readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import { httpGet, sleep } from "./http.ts";
import { API, LimitlessError, MAX_PAGES, PAGE_SIZE, Pacer, lastPage, pickTournaments, teamSlots, type LimitlessTournament, type Standing } from "./limitless.ts";
import { letterOf, regulationName } from "./smogon.ts";
import { buildTeamLists, teamListProblems } from "./team-lists.ts";
import type { Tournament, TournamentFile, UsageFile, UsageFormat } from "./types.ts";
import { publishMeta, repoPath, tournamentProblems } from "./validate-meta.ts";

const MIN_TEAMS = 4;

/** A tournament that made it into tournaments.json, with the standings as downloaded (they hold player names: never write them). */
export interface SeenEvent { regulation: string; date: string; players: number; standings: Standing[] }

/** Builds tournaments.json from Limitless (spec 7.3). Stores no player names or ids: only placing, record and the team. [seen] collects the full standings for team-lists.json. */
export async function buildTournaments(pacer: Pacer, champions: GameData, usage: UsageFormat | null, oldVersion: number | null, now: Date, seen: SeenEvent[] = []): Promise<TournamentFile> {
  const letter = letterOf(champions.regulation);
  if (!letter) throw new Error(`No M-letter in regulation "${champions.regulation}"`);
  const list: LimitlessTournament[] = [];
  for (let p = 1; p <= MAX_PAGES; p++) {
    const page: LimitlessTournament[] = await pacer.json(`${API}/tournaments?game=VGC&limit=${PAGE_SIZE}&page=${p}`);
    list.push(...page);
    if (lastPage(page, now)) break;
  }

  const letters = letter > "a" ? [letter, String.fromCharCode(letter.charCodeAt(0) - 1)] : [letter];
  for (const l of letters) {
    const tournaments: Tournament[] = [];
    let dropped = 0;
    for (const t of pickTournaments(list, l, now)) {
      if (pacer.remaining < 2) { // standings + details
        console.warn(`::warning::Limitless call budget reached (${pacer.calls} calls): later ${regulationName(l)} tournaments left out.`);
        break;
      }
      let standings: Standing[], details: any;
      const teams = [];
      try {
        standings = await pacer.json(`${API}/tournaments/${t.id}/standings`);
        if (!Array.isArray(standings)) throw new Error("standings is not a list");
        for (const s of standings.filter((x) => x?.placing != null && x.placing >= 1 && x.placing <= 8 && x.record && x.decklist?.length === 6)
          .sort((a, b) => a.placing! - b.placing!)) {
          const slots = teamSlots(s.decklist!, champions, usage);
          if (typeof slots === "string") { dropped++; continue; }
          teams.push({ placing: s.placing!, wins: s.record.wins ?? 0, losses: s.record.losses ?? 0, ties: s.record.ties ?? 0, slots, spGuessed: true });
        }
        if (teams.length < MIN_TEAMS) continue;
        details = await pacer.json(`${API}/tournaments/${t.id}/details`);
      } catch (e) {
        if (e instanceof LimitlessError && e.fatal) throw e;
        console.warn(`Skipped tournament ${t.id}: ${(e as Error).message}`);
        continue;
      }
      tournaments.push({
        id: t.id, name: t.name, date: t.date.slice(0, 10), players: t.players,
        url: `https://play.limitlesstcg.com/tournament/${t.id}/standings`,
        regulation: regulationName(l),
        bestOf: details.phases?.at(-1)?.mode === "BO3" ? 3 : 1,
        teams,
      });
      seen.push({ regulation: regulationName(l), date: t.date.slice(0, 10), players: t.players, standings });
    }
    console.log(`${regulationName(l)}: ${tournaments.length} tournaments, ${dropped} teams dropped as not legal, ${pacer.calls} calls`);
    if (!tournaments.length) continue;
    tournaments.sort((a, b) => (a.date < b.date ? 1 : a.date > b.date ? -1 : b.players - a.players || (a.id < b.id ? -1 : 1)));
    return {
      schema: 1,
      version: nextDataVersion(oldVersion, now),
      generatedAt: now.toISOString(),
      label: "Limitless",
      source: "Limitless tournament results",
      sourceUrl: "https://play.limitlesstcg.com/tournaments/completed?game=VGC",
      regulation: regulationName(l),
      tournaments,
    };
  }
  throw new Error("No Limitless tournament qualified for the current or previous regulation.");
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const champions: GameData = JSON.parse(readFileSync(repoPath("data/champions.json"), "utf8"));
  const usagePath = repoPath("data/usage.json");
  const usage: UsageFile | null = existsSync(usagePath) ? JSON.parse(readFileSync(usagePath, "utf8")) : null;
  const pacer = new Pacer((u) => httpGet(u), sleep, Date.now);
  const seen: SeenEvent[] = [];
  await publishMeta("tournaments.json", (old) => buildTournaments(pacer, champions, usage?.doubles ?? null, old, new Date(), seen),
    (f) => tournamentProblems(f, champions));
  // After tournaments.json is written, so nothing here can hold it back.
  await publishMeta("team-lists.json", async (old) => buildTeamLists(seen, champions, old, new Date()), (f, old) => teamListProblems(f, champions, old));
}
