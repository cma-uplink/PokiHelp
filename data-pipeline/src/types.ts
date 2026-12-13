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
}

export interface Move {
  id: string; name: string; type: string;
  category: "Physical" | "Special" | "Status";
  power: number; accuracy: number | null; pp: number; priority: number;
  target: string; desc: string;
}

export interface Ability { id: string; name: string; desc: string }
export interface Item { id: string; name: string; desc: string }
export interface Rules { level: number; maxSpPerStat: number; maxSpTotal: number }

export interface GameDataBody {
  schemaVersion: 1;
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
