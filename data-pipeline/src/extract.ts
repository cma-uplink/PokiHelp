import type { Ability, GameDataBody, Item, Move, Species } from "./types.ts";

const toID = (s: string) => s.toLowerCase().replace(/[^a-z0-9]+/g, "");
// Showdown damageTaken codes: 0 neutral, 1 weak (x2), 2 resist (x0.5), 3 immune (x0).
const CODE_TO_MULT: Record<number, number> = { 1: 2, 2: 0.5, 3: 0 };
// Max SP per stat, from Showdown sim/team-validator.ts ("more than 32 Stat Points").
const MAX_SP_PER_STAT = 32;
// Showdown move flags the damage calc reads: Tough Claws, Iron Fist, Strong Jaw, Punk Rock, Mega Launcher, Sharpness, Bulletproof;
// charge and noparentalbond: moves Parental Bond does not double. wind, powder, dance and heal: only for the app's move filters.
export const MOVE_FLAGS = ["contact", "punch", "bite", "sound", "pulse", "slicing", "bullet", "charge", "noparentalbond", "wind", "powder", "dance", "heal"];

export function extract(dex: any, extraUpcoming: Species[]): GameDataBody {
  const mod = dex.mod("champions");
  // Descriptions live in Showdown's text tables, not on the data objects; the mod's own text wins.
  const text = mod.loadTextData();
  const descOf = (table: string, id: string): string => text[table]?.[id]?.shortDesc || text[table]?.[id]?.desc || "";

  const types: string[] = mod.types.all()
    .filter((t: any) => !t.isNonstandard && t.name !== "Stellar")
    .map((t: any) => t.name);
  const typeChart: Record<string, Record<string, number>> = {};
  for (const att of types) {
    for (const def of types) {
      const code = mod.types.get(def).damageTaken[att];
      const mult = CODE_TO_MULT[code];
      if (mult !== undefined) (typeChart[att] ??= {})[def] = mult;
    }
  }

  const moves: Move[] = mod.moves.all()
    .filter((m: any) => !m.isNonstandard && !m.isZ && !m.isMax)
    .map((m: any) => ({
      id: m.id, name: m.name, type: m.type, category: m.category,
      power: m.basePower, accuracy: m.accuracy === true ? null : m.accuracy,
      pp: m.pp, priority: m.priority, target: m.target, desc: descOf("Moves", m.id),
      flags: MOVE_FLAGS.filter((f) => m.flags?.[f]),
      recoil: !!(m.recoil || m.hasCrashDamage),
      secondary: !!m.secondaries?.length,
      willCrit: !!m.willCrit,
    }));
  const legalMoves = new Set(moves.map((m) => m.id));

  // Showdown's own resolver: Champions learnsets do not inherit from pre-evolutions.
  const learnsetOf = (s: any): string[] =>
    [...mod.species.getMovePool(s.id)].filter((m: string) => legalMoves.has(m)).sort();

  const toSpecies = (s: any, status: "legal" | "upcoming"): Species => ({
    id: s.id, num: s.num, name: s.name, types: [...s.types],
    baseStats: { ...s.baseStats },
    abilities: {
      "0": toID(s.abilities["0"]),
      "1": s.abilities["1"] ? toID(s.abilities["1"]) : null,
      H: s.abilities.H ? toID(s.abilities.H) : null,
    },
    baseSpecies: toID(s.baseSpecies), forme: s.forme || null,
    megaItem: s.requiredItem && s.isMega ? toID(s.requiredItem) : null,
    // Showdown gives a base-forme name (or a list of them); keep the first.
    battleOnly: s.battleOnly ? [s.battleOnly].flat()[0] : null,
    status, learnset: learnsetOf(s), spriteId: s.spriteid, weightkg: s.weightkg,
  });

  // Cosmetic-only forms (Vivillon patterns, Alcremie flavours) share stats with the base form.
  const isCosmetic = (s: any) => s.forme && mod.species.get(s.baseSpecies).cosmeticFormes?.includes(s.name);
  const all = mod.species.all().filter((s: any) => !isCosmetic(s));
  const species: Species[] = [
    ...all.filter((s: any) => !s.isNonstandard && s.tier !== "Illegal").map((s: any) => toSpecies(s, "legal")),
    ...all.filter((s: any) => s.isNonstandard === "Future").map((s: any) => toSpecies(s, "upcoming")),
  ];
  const known = new Set(species.map((s) => s.id));
  for (const e of extraUpcoming) if (!known.has(e.id)) species.push({ ...e, status: "upcoming" });
  species.sort((a, b) => a.num - b.num || a.id.localeCompare(b.id));

  // Upcoming Megas reference abilities/items Showdown flags as Future/Unobtainable; keep those so references resolve.
  const upcoming = species.filter((s) => s.status === "upcoming");
  const neededAbilities = new Set(upcoming.flatMap((s) => Object.values(s.abilities).filter(Boolean) as string[]));
  const neededItems = new Set(upcoming.map((s) => s.megaItem).filter(Boolean) as string[]);
  // Every Gen 9 ability, so the calc can try one Champions lacks; `champions` is the Champions mod's own verdict (isNonstandard).
  const abilities: Ability[] = mod.abilities.all()
    .filter((a: any) => (!a.isNonstandard || !dex.abilities.get(a.id).isNonstandard || neededAbilities.has(a.id)) && a.id !== "noability")
    .map((a: any) => ({ id: a.id, name: a.name, desc: descOf("Abilities", a.id), champions: !a.isNonstandard }));

  const items: Item[] = mod.items.all()
    .filter((i: any) => !i.isNonstandard || neededItems.has(i.id))
    .map((i: any) => ({ id: i.id, name: i.name, desc: descOf("Items", i.id), fling: i.fling?.basePower ?? null }));

  const format = dex.formats.all()
    .filter((f: any) => f.mod === "champions" && f.gameType === "doubles" && /VGC/i.test(f.name) && /Reg/i.test(f.name))
    .sort((a: any, b: any) => a.name.localeCompare(b.name))
    .pop(); // latest regulation by name (Reg M-D over Reg M-C)
  if (!format) throw new Error("No Champions VGC format found in Showdown formats");
  const regulation = format.name.match(/Reg(?:ulation)?\s*[A-Z](?:-[A-Z])?/i)?.[0] ?? format.name;
  const maxSpTotal = dex.formats.getRuleTable(format).evLimit;
  if (typeof maxSpTotal !== "number") throw new Error(`No SP limit on format ${format.name}`);

  return {
    schemaVersion: 2, regulation,
    rules: { level: 50, maxSpPerStat: MAX_SP_PER_STAT, maxSpTotal },
    species, moves, abilities, items, typeChart,
  };
}
