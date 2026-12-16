export interface Stats { hp: number; atk: number; def: number; spa: number; spd: number; spe: number }

export interface Species {
  id: string; num: number; name: string;
  types: string[];
  baseStats: Stats;
  abilities: { "0": string; "1": string | null; H: string | null };
  baseSpecies: string;
  forme: string | null;
  megaItem: string | null;
  battleOnly?: string | null;
  status: "legal" | "upcoming";
  learnset: string[];
  spriteId: string;
  weightkg: number;
}

export interface Move {
  id: string; name: string; type: string;
  category: "Physical" | "Special" | "Status";
  power: number; accuracy: number | null; pp: number; priority: number;
  target: string; desc: string;
  /** Showdown flags the calc or the move filters use (see MOVE_FLAGS in extract.ts). */
  flags: string[];
  /** Recoil or crash damage (Reckless). */
  recoil: boolean;
  /** Has secondary effects that Sheer Force removes. */
  secondary: boolean;
  /** Always lands a critical hit (Frost Breath, Wicked Blow). */
  willCrit: boolean;
}

/** [champions] false: in Gen 9 but not (yet) in Champions; the calc still offers it, marked. */
export interface Ability { id: string; name: string; desc: string; champions: boolean }
export interface Item { id: string; name: string; desc: string; fling: number | null }
export interface Rules { level: number; maxSpPerStat: number; maxSpTotal: number }

export interface GameDataBody {
  schemaVersion: 2;
  regulation: string;
  rules: Rules;
  species: Species[];
  moves: Move[];
  abilities: Ability[];
  items: Item[];
  typeChart: Record<string, Record<string, number>>;
}

export interface GameData extends GameDataBody {
  dataVersion: number;
  generatedAt: string;
  showdownCommit: string;
}
