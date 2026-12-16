import { readFileSync } from "node:fs";
import { createRequire } from "node:module";
import { pathToFileURL } from "node:url";
import { SHOWDOWN_DIR, ensureShowdown } from "../showdown.ts";
import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import { EFFECTS, type EffectText } from "./effects-text.ts";
import { toID } from "./smogon.ts";
import type { Effect, EffectFile, EffectLinks } from "./types.ts";
import { ids, publishMeta, repoPath, sizeProblem } from "./validate-meta.ts";

const STATUSES = ["brn", "par", "psn", "tox", "slp", "frz"];
const TERRAINS = ["electricterrain", "grassyterrain", "mistyterrain", "psychicterrain"];
/** Fields whose value names the effect a move starts. Fling data is skipped: an orb thrown by Fling is the move's doing. */
const CAUSE_KEYS = ["status", "volatileStatus", "weather", "terrain", "pseudoWeather", "sideCondition"];

/** All functions and values of a Showdown object as text, nested ones included. */
export function sourceOf(o: unknown, seen = new Set<unknown>()): string {
  if (typeof o === "function") return o.toString();
  if (o === null || typeof o !== "object") return JSON.stringify(o) ?? "";
  if (seen.has(o)) return "";
  seen.add(o);
  return Object.entries(o).filter(([k]) => k !== "fling" && k !== "desc" && k !== "shortDesc").map(([k, v]) => `${k}: ${sourceOf(v, seen)}`).join("\n");
}

/** Effect ids a move, ability or item starts: named in its data, or set by name in its code. */
export function causedBy(o: unknown): Set<string> {
  const src = sourceOf(o);
  const data = new RegExp(`\\b(?:${CAUSE_KEYS.join("|")}): ["'](\\w+)["']`, "g");
  const calls = /\b(?:trySetStatus|setStatus|addVolatile|setWeather|setTerrain|addPseudoWeather|addSideCondition)\(\s*["'](\w+)["']/g;
  const out = new Set([data, calls].flatMap((re) => [...src.matchAll(re)].map((m) => toID(m[1]))));
  // Dire Claw and Tri Attack pick one of a few statuses: this.sample(["psn", "par", "slp"]).
  if (/[sS]etStatus\(/.test(src)) for (const m of src.matchAll(/\.sample\(\[([^\]]*)\]\)/g)) for (const s of m[1].matchAll(/["'](\w+)["']/g)) out.add(s[1]);
  return out;
}

/** Effect ids a move, ability or item removes: side conditions it names, all terrains for "clear terrain" and freezing for the moves that thaw. */
export function removedBy(o: any): Set<string> {
  const src = sourceOf(o);
  const out = new Set<string>();
  if (/removeSideCondition\(/.test(src)) for (const m of src.matchAll(/["'](\w+)["']/g)) if (!STATUSES.includes(m[1])) out.add(m[1]);
  if (/clearTerrain\(/.test(src)) TERRAINS.forEach((t) => out.add(t));
  if (/\.status === "brn"\)? \{\s*\w+\.cureStatus/.test(src)) out.add("brn");
  if (o.flags?.defrost || o.thawsTarget) out.add("frz");
  return out;
}

const VOLATILES = ["confusion", "flinch"];
const HAZARDS = ["stealthrock", "spikes", "toxicspikes", "stickyweb"];

/** Tries every status, hazard and Sandstorm on a Pokémon with this ability or item in Showdown's own battle code; returns the ones that did nothing. */
function immuneTo(Battle: any, ability: string, item: string): Set<string> {
  const out = new Set<string>();
  const set = (species: string, a: string, i: string) => ({ name: species, species, ability: a, item: i, moves: ["tackle"], nature: "Serious", evs: {}, level: 50 });
  for (const effect of [...STATUSES, ...VOLATILES, ...HAZARDS, "sandstorm"]) {
    const b = new Battle({
      formatid: "gen9championscustomgame", seed: [1, 2, 3, 4],
      p1: { name: "a", team: [set("Kangaskhan", ability, item)] }, p2: { name: "b", team: [set("Kangaskhan", "scrappy", "")] },
    });
    if (b.requestState === "teampreview") b.makeChoices();
    const [mon, foe] = [b.p1.active[0], b.p2.active[0]];
    mon.hp = mon.maxhp;
    const boost = mon.boosts.spe;
    if (STATUSES.includes(effect)) mon.setStatus(effect, foe, b.dex.moves.get("tackle"));
    else if (VOLATILES.includes(effect)) mon.addVolatile(effect, foe, b.dex.moves.get("tackle"));
    else if (effect === "sandstorm") { b.field.setWeather(effect, foe, b.dex.moves.get(effect)); b.eachEvent("Weather"); }
    else { b.p1.addSideCondition(effect, foe, b.dex.moves.get(effect)); b.singleEvent("SwitchIn", b.dex.conditions.get(effect), b.p1.sideConditions[effect], mon); }
    b.runEvent("Update", mon);
    if (!mon.status && !VOLATILES.some((v) => mon.volatiles[v]) && mon.hp === mon.maxhp && mon.boosts.spe >= boost) out.add(effect);
  }
  return out;
}

const words = (s?: string) => s?.split(" ") ?? [];

/** effects.json entries. Only ids Champions has are used: [champions] decides, so a hand-written id that is gone is an error. */
export function buildEffects(dex: any, Battle: any, champions: GameData): { effects: Effect[]; problems: string[] } {
  const mod = dex.mod("champions");
  const problems: string[] = [];
  const lists = {
    moves: champions.moves.map((m) => mod.moves.get(m.id)),
    abilities: champions.abilities.filter((a) => a.champions).map((a) => mod.abilities.get(a.id)),
    items: champions.items.map((i) => mod.items.get(i.id)).filter((i: any) => !i.megaStone),
  };
  const kinds = Object.keys(lists) as (keyof EffectLinks)[];
  const known = Object.fromEntries(kinds.map((k) => [k, new Set(lists[k].map((x: any) => x.id))])) as Record<keyof EffectLinks, Set<string>>;

  const immune = new Map<string, Set<string>>();
  const none = immuneTo(Battle, "scrappy", "");
  if (none.size) problems.push(`the immunity test does nothing for ${[...none]}`);
  for (const a of lists.abilities) immune.set(a.id, immuneTo(Battle, a.id, ""));
  for (const i of lists.items) immune.set(i.id, immuneTo(Battle, "scrappy", i.id));

  const links = (e: EffectText, of: "causes" | "blocks"): EffectLinks => Object.fromEntries(kinds.map((k) => {
    const hand = words(e[of]?.[k]);
    for (const id of hand) if (!known[k].has(id)) problems.push(`${e.id}: hand-listed ${k} ${id} is not in Champions`);
    const auto = lists[k].filter((x: any) => of === "causes" ? causedBy(x).has(e.id)
      : x.id !== e.id && (removedBy(x).has(e.id) || immune.get(x.id)?.has(e.id) || (e.kind === "weather" && x.suppressWeather))).map((x: any) => x.id);
    return [k, [...new Set([...hand, ...auto])].sort()];
  })) as unknown as EffectLinks;

  const damageCode = sourceOf(mod.data.Scripts.actions?.modifyDamage);
  const effects = EFFECTS.map((e) => {
    const src = sourceOf(mod.conditions.get(e.id)) + (e.id === "brn" ? damageCode : "");
    for (const c of e.checks) if (!c.test(src)) problems.push(`${e.id}: Showdown's code no longer matches ${c}; check our text`);
    const { id, kind, name, summary, details } = e;
    return { id, kind, name, summary, details, causes: links(e, "causes"), blocks: links(e, "blocks") };
  });
  return { effects, problems };
}

/** Problems that make effects.json unpublishable; empty = fine. */
export function effectProblems(f: EffectFile, d: GameData): string[] {
  const out: string[] = [];
  const k = ids(d);
  if (!f.effects.length) out.push("no effects");
  if (new Set(f.effects.map((e) => e.id)).size !== f.effects.length) out.push("duplicate effect id");
  for (const e of f.effects) {
    if (!e.name || !e.summary || !e.details.length) out.push(`${e.id}: missing text`);
    if (!Object.values(e.causes).some((l) => l.length)) out.push(`${e.id}: nothing causes it`);
    for (const l of [e.causes, e.blocks]) {
      for (const kind of ["moves", "abilities", "items"] as const) for (const id of l[kind]) if (!k[kind].has(id)) out.push(`${e.id}: unknown ${kind} ${id}`);
    }
  }
  return [...out, ...sizeProblem(f)];
}

/** `npm run build-effects`, or `npm run check-effects` to only test the published file against champions.json. */
if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const champions: GameData = JSON.parse(readFileSync(repoPath("data/champions.json"), "utf8"));
  if (process.argv[2] === "--check") {
    const bad = effectProblems(JSON.parse(readFileSync(repoPath("data/effects.json"), "utf8")), champions);
    if (bad.length) console.error(`effects.json does not fit champions.json (${bad.length}):\n` + bad.slice(0, 50).join("\n"));
    process.exit(bad.length ? 1 : 0);
  }
  const dex = ensureShowdown(readFileSync(repoPath("data-pipeline/showdown-version.txt"), "utf8").trim());
  const { Battle } = createRequire(`${SHOWDOWN_DIR}package.json`)("./dist/sim/index.js");
  const { effects, problems } = buildEffects(dex, Battle, champions);
  const now = new Date();
  await publishMeta<EffectFile>("effects.json", async (old) => ({
    schema: 1,
    version: nextDataVersion(old, now),
    generatedAt: now.toISOString(),
    source: "Pokémon Showdown battle code (Champions)",
    sourceUrl: "https://pokemonshowdown.com/",
    effects,
  }), (f) => [...problems, ...effectProblems(f, champions)]);
}
