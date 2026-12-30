import type { GameData, Stats } from "../types.ts";
import type { Get, Sleep } from "./http.ts";
import { NATURES, parseSpread, toID } from "./smogon.ts";
import type { TeamSlot, UsageFormat } from "./types.ts";

export const API = "https://play.limitlesstcg.com/api";
export const WINDOW_DAYS = 35;
export const MIN_PLAYERS = 16;
export const MAX_TOURNAMENTS = 20;
export const MAX_PAGES = 5;
export const PAGE_SIZE = 100;
export const MAX_CALLS = 40;
export const GAP_MS = 7_000;
export const RETRY_429_MS = 300_000;

export interface LimitlessTournament { id: string; game: string; format: string; name: string; date: string; players: number }
export interface DeckMon { id: string; name?: string; item: string | null; ability: string | null; attacks: string[]; nature: string | null }
export interface Standing { placing: number | null; record: { wins: number; losses: number; ties: number }; decklist: DeckMon[] | null }

/**
 * Spec 7.3 step 3: a name hint wins, then a format "M-X"; null when unknown (CUSTOM, no hint). A hint needs context:
 * "Reg"/"Regulation" before it ("Reg MD", "REG. M-D"), a separator ("M-D", "M/D"), or a compact upper-case "MD" token,
 * so "I'm a ..." is not read as M-A.
 */
export function regulationOf(t: { name: string; format: string }): string | null {
  const byName = /\bReg(?:ulation)?\.?\s*M\s*[-/]?\s*([A-Z])\b/i.exec(t.name) ?? /\bM\s*[-/]\s*([A-Z])\b/i.exec(t.name) ??
    /\bM([A-H])\b/.exec(t.name);
  if (byName) return byName[1].toLowerCase();
  return /^M-([A-Z])$/.exec(t.format)?.[1].toLowerCase() ?? null;
}

const windowStart = (now: Date) => now.getTime() - WINDOW_DAYS * 86_400_000;

/** True when a tournaments page reaches past the window (or is the last page), so paging stops. */
export const lastPage = (page: LimitlessTournament[], now: Date): boolean =>
  page.length < PAGE_SIZE || Date.parse(page[page.length - 1].date) < windowStart(now);

/** Spec 7.3 step 4: this letter, 16+ players, inside the window; most players first, then newest; at most 20. */
export function pickTournaments(list: LimitlessTournament[], letter: string, now: Date): LimitlessTournament[] {
  const from = windowStart(now);
  return list
    .filter((t) => regulationOf(t) === letter && t.players >= MIN_PLAYERS && Date.parse(t.date) >= from)
    .sort((a, b) => b.players - a.players || Date.parse(b.date) - Date.parse(a.date) || (a.id < b.id ? -1 : 1))
    .slice(0, MAX_TOURNAMENTS);
}

/**
 * Limitless calls, paced (spec 7.3 step 8): 7 s apart, or the RateLimit window when r <= 2; a 429 waits 300 s and retries
 * once, a second failure throws; at most [maxCalls] calls, then throws. Throwing means the job writes nothing.
 */
/** [fatal]: a second 429 or the call budget; the job must stop. Other failures can skip one tournament. */
export class LimitlessError extends Error {
  constructor(message: string, readonly fatal: boolean) { super(message); }
}

export class Pacer {
  calls = 0;
  private next = 0;
  constructor(private get: Get, private wait: Sleep, private now: () => number, readonly maxCalls = MAX_CALLS) {}

  get remaining(): number { return this.maxCalls - this.calls; }

  async json(url: string): Promise<any> {
    for (let attempt = 0; ; attempt++) {
      if (this.calls >= this.maxCalls) throw new LimitlessError(`Limitless call budget of ${this.maxCalls} used up`, true);
      const delay = this.next - this.now();
      if (delay > 0) await this.wait(delay);
      this.calls++;
      const res = await this.get(url);
      this.next = this.now() + GAP_MS;
      const rl = /\br=(\d+);\s*t=(\d+)/.exec(res.headers.get("RateLimit") ?? "");
      if (rl && Number(rl[1]) <= 2) this.next = Math.max(this.next, this.now() + Number(rl[2]) * 1000);
      if (res.status === 429 && attempt === 0) { this.next = Math.max(this.next, this.now() + RETRY_429_MS); continue; }
      if (res.status !== 200) throw new LimitlessError(`${url}: HTTP ${res.status}`, res.status === 429);
      return JSON.parse(res.text);
    }
  }
}

const statsOf = (v: number[]): Stats => ({ hp: v[0], atk: v[1], def: v[2], spa: v[3], spd: v[4], spe: v[5] });
const natureName = (n: string) => n.charAt(0).toUpperCase() + n.slice(1).toLowerCase();

/**
 * Spec 7.3 step 6: SP of the most used usage.json spread for this species (its Mega entry when it holds that Mega's stone)
 * with the same nature, else its most used spread, else a preset for the nature.
 */
export function guessSp(speciesId: string, item: string | null, nature: string, d: GameData, usage: UsageFormat | null): Stats {
  const mons = usage?.pokemon ?? [];
  const mon = mons.find((m) => m.base === speciesId && item !== null && m.items[0]?.id === item) ?? mons.find((m) => m.id === speciesId);
  const spreads = (mon?.spreads ?? []).map((s) => parseSpread(s.spread, d.rules)).filter((s) => s !== null);
  const pick = spreads.find((s) => s.nature.toUpperCase() === nature) ?? spreads[0];
  if (pick) return statsOf(pick.sp);

  const [plus, minus] = NATURES[natureName(nature)];
  const base = d.species.find((s) => s.id === speciesId)!.baseStats;
  const attack = minus === "atk" ? "spa" : minus === "spa" ? "atk" : plus === "atk" || plus === "spa" ? plus : base.atk >= base.spa ? "atk" : "spa";
  const sp: Stats = { hp: 32, atk: 0, def: 0, spa: 0, spd: 0, spe: 2 };
  sp[attack] = 32;
  if (plus === "spe") { sp.hp = 2; sp.spe = 32; }
  if (minus === "spe") { sp.spe = 0; sp.def = 2; }
  return sp;
}

/** Team species: legal, not a Mega and not a battle-only form (the app's teamRoster). */
export const isTeamSpecies = (s: GameData["species"][number]): boolean =>
  s.status === "legal" && !s.battleOnly && !s.forme?.includes("Mega");

/**
 * A player often writes the set as it looks after Mega Evolution: "Froslass, Froslassite, Snow Warning" or "Floette, Floettite"
 * (a real 2nd place went missing that way). The species is then the form that holds the stone, and the ability the one most
 * sets of it have before it evolves. Anything else stays as written.
 */
function asHeld(m: DeckMon, d: GameData, usage: UsageFormat | null): { species: string; ability: string } {
  const species = toID(m.id), ability = toID(m.ability ?? ""), item = toID(m.item ?? "");
  const own = (s: GameData["species"][number] | undefined) => s ? [s.abilities["0"], s.abilities["1"], s.abilities.H].filter((a) => a !== null) : [];
  const mega = item === "" ? undefined : d.species.find((x) => x.status === "legal" && x.megaItem === item && toID(x.baseSpecies) === toID(d.species.find((s) => s.id === species)?.baseSpecies ?? species));
  if (!mega) return { species, ability };
  const forms = d.species.filter((s) => isTeamSpecies(s) && s.id === species);
  const holder = forms[0] ?? d.species.find((s) => isTeamSpecies(s) && s.id === toID(mega.battleOnly ?? mega.baseSpecies));
  if (!holder || own(holder).includes(ability) || !own(mega).includes(ability)) return { species: holder?.id ?? species, ability };
  const mons = usage?.pokemon ?? [];
  const usual = [mons.find((x) => x.base === holder.id && x.items[0]?.id === item), mons.find((x) => x.id === holder.id)]
    .flatMap((x) => x?.abilities ?? []).map((a) => a.id).find((a) => own(holder).includes(a));
  return { species: holder.id, ability: usual ?? holder.abilities["0"]! };
}

/**
 * A Limitless decklist as six team slots, or why it is not a legal team (spec 7.3 step 5): species in the team roster,
 * ability, item and moves in champions.json and learnable, a nature, Species Clause and Item Clause. SP are guessed.
 */
export function teamSlots(deck: DeckMon[], d: GameData, usage: UsageFormat | null): TeamSlot[] | string {
  if (deck.length !== 6) return `${deck.length} Pokémon`;
  const species = new Map(d.species.map((s) => [s.id, s]));
  const items = new Set(d.items.map((i) => i.id));
  const moves = new Set(d.moves.map((m) => m.id));
  const notInChampions = new Set(d.abilities.filter((a) => !a.champions).map((a) => a.id));
  const usedStones = new Set(d.species.filter((s) => s.status === "legal").map((s) => s.megaItem));
  const upcomingStones = new Set(d.species.filter((s) => s.status !== "legal" && s.megaItem && !usedStones.has(s.megaItem)).map((s) => s.megaItem));

  const slots: TeamSlot[] = [];
  for (const m of deck) {
    const held = asHeld(m, d, usage);
    const s = species.get(held.species);
    if (!s || !isTeamSpecies(s)) return `species ${m.id}`;
    const ability = held.ability;
    if (![s.abilities["0"], s.abilities["1"], s.abilities.H].includes(ability) || notInChampions.has(ability)) return `ability ${m.ability} on ${s.id}`;
    const item = m.item ? toID(m.item) : null;
    if (item !== null && (!items.has(item) || upcomingStones.has(item))) return `item ${m.item}`;
    // No item means no Mega Stone to check: matching null would hit every non-Mega species and refuse any form.
    const megas = item === null ? [] : d.species.filter((x) => x.megaItem === item);
    if (megas.length && !megas.some((x) => toID(x.battleOnly ?? x.baseSpecies) === s.id)) return `item ${m.item} on ${s.id}`;
    const ms = m.attacks.map(toID).filter((x) => x !== "");
    if (ms.length === 0 || ms.length > 4 || new Set(ms).size !== ms.length) return `moves on ${s.id}`;
    const badMove = ms.find((x) => !moves.has(x) || !s.learnset.includes(x));
    if (badMove) return `move ${badMove} on ${s.id}`;
    if (!m.nature || !Object.hasOwn(NATURES, natureName(m.nature))) return `nature ${m.nature}`;
    const nature = m.nature.toUpperCase();
    slots.push({
      speciesId: s.id, ability, item, nature,
      sp: guessSp(s.id, item, nature, d, usage),
      moves: [...ms, ...Array(4 - ms.length).fill(null)],
    });
  }
  const nums = slots.map((x) => species.get(x.speciesId)!.num);
  if (new Set(nums).size !== 6) return "Species Clause";
  const held = slots.map((x) => x.item).filter((x) => x !== null);
  if (new Set(held).size !== held.length) return "Item Clause";
  return slots;
}
