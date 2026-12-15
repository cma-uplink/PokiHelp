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

export interface UsageFormat {
  format: string;
  regulation: string;
  month: string;
  cutoff: number;
  battles: number;
  months: string[];
  regChanges: string[];
  pokemon: UsageMon[];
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
