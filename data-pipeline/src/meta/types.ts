// Mirrors app core/data/meta/MetaFiles.kt (spec 5.1). The app parses exactly these shapes.
import type { Stats } from "../types.ts";

/** One option and its share of this Pokémon's teams, 0..1. id "" = no item. */
export interface Share { id: string; p: number }
/** spread is Smogon's "Adamant:2/32/0/0/0/32" (nature, then SP HP/Atk/Def/SpA/SpD/Spe). */
export interface SpreadShare { spread: string; p: number }

export interface UsageMon {
  id: string;
  rank: number;
  usage: number;
  prevUsage: number | null;
  prevRank: number | null;
  lead: number | null;
  base: string | null;
  trend: (number | null)[];
  abilities: Share[];
  items: Share[];
  moves: Share[];
  spreads: SpreadShare[];
  teammates: Share[];
  otherItems: number;
  otherSpreads: number;
}

/** One item, ability or move across the whole format: pct is the share of all Pokémon on teams that run it, 0..1. */
export interface OverallShare { id: string; pct: number }

export interface UsageFormat {
  format: string;
  regulation: string;
  month: string;
  cutoff: number;
  battles: number;
  months: string[];
  regChanges: string[];
  pokemon: UsageMon[];
  itemUsage: OverallShare[];
  abilityUsage: OverallShare[];
  moveUsage: OverallShare[];
}

export interface UsageFile {
  schema: 1;
  version: number;
  generatedAt: string;
  label: string;
  source: string;
  sourceUrl: string;
  doubles: UsageFormat | null;
  singles: UsageFormat | null;
}

/** TeamsStore TeamSlot: nature by enum name ("ADAMANT"), moves always 4 entries. */
export interface TeamSlot {
  speciesId: string;
  ability: string | null;
  item: string | null;
  nature: string;
  sp: Stats;
  moves: (string | null)[];
}

export interface TourTeam { placing: number; wins: number; losses: number; ties: number; slots: TeamSlot[]; spGuessed: boolean }

export interface Tournament {
  id: string; name: string; date: string; players: number;
  url: string;
  regulation: string;
  bestOf: number;
  teams: TourTeam[];
}

export interface TournamentFile {
  schema: 1; version: number; generatedAt: string;
  label: string;
  source: string;
  sourceUrl: string;
  regulation: string;
  tournaments: Tournament[];
}

/**
 * team-lists.json: for counting only, the team lists from the tournaments in tournaments.json (the biggest recent ones where
 * at least four of the top eight showed a legal team). A team is nine numbers: six indexes into [species] (ascending), then
 * wins, losses and ties. No names, ids, countries, links or placings, and nothing that ties a team to its tournament: all
 * teams are one pool, sorted by those numbers.
 */
export interface TeamListFile {
  schema: 1; version: number; generatedAt: string;
  label: string; source: string; sourceUrl: string;
  regulation: string;     // of every team here; Doubles only
  from: string; to: string; // days of the first and last tournament
  events: number;         // how many tournaments
  species: string[];      // team species ids, sorted
  teams: number[][];
}

/** champions.json species and item ids. */
export interface Legal { species: string[]; items: string[] }

export interface Regulation {
  id: string;             // "regmd"
  name: string;           // "Reg M-D", as in usage.json and tournaments.json
  /** Day Showdown switched to it (UTC), and the day the next one replaced it. null = not known; end null on the newest = current. */
  start: string | null;
  end: string | null;
  /** Differences from the regulation before; null on the first one. */
  added: Legal | null;
  removed: Legal | null;
  /** Everything legal in it: Megas are in, battle-only and cosmetic forms are not. */
  legal: Legal;
}

export interface RegulationFile {
  schema: 1; version: number; generatedAt: string;
  source: string; sourceUrl: string;
  /** Showdown's names for recorded ids that champions.json no longer has; left out when there are none. */
  names?: Record<string, string>;
  regulations: Regulation[]; // oldest first
}

export type EffectKind = "status" | "weather" | "terrain" | "field";
/** champions.json ids. */
export interface EffectLinks { moves: string[]; abilities: string[]; items: string[] }

export interface Effect {
  id: string;             // Showdown's condition id: "par", "raindance", "trickroom"
  kind: EffectKind;
  name: string;
  summary: string;        // one sentence
  details: string[];      // short sentences, one fact each
  causes: EffectLinks;
  blocks: EffectLinks;    // stops it, removes it or ignores it
}

export interface EffectFile {
  schema: 1; version: number; generatedAt: string;
  source: string; sourceUrl: string;
  effects: Effect[];
}
