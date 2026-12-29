import { test } from "node:test";
import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import { buildTournaments, type SeenEvent } from "../src/meta/build-tournaments.ts";
import { buildTeamLists, teamListProblems, teamSpecies } from "../src/meta/team-lists.ts";
import { buildUsage, STATS } from "../src/meta/build-usage.ts";
import type { HttpResponse } from "../src/meta/http.ts";
import { API, Pacer, guessSp, lastPage, pickTournaments, regulationOf, teamSlots, type DeckMon, type Standing } from "../src/meta/limitless.ts";
import { publishMeta, tournamentProblems } from "../src/meta/validate-meta.ts";

const fx = (name: string) => readFileSync(new URL(`fixtures/meta/${name}`, import.meta.url), "utf8");
const champions = JSON.parse(fx("champions-mini.json"));
const page = JSON.parse(fx("tournaments-page.json"));
const standings: Standing[] = JSON.parse(fx("standings.json"));
const NOW = new Date("2026-12-15T07:30:00Z");

const usage = await buildUsage(async (url) => {
  const path = url.slice(STATS.length);
  if (path === "") return "<a href=\"2026-11/\">2026-11/</a>";
  if (path === "2026-11/") return "<a href=\"gen9championsvgc2026regmc-1630.txt\"></a>";
  if (path.includes("/chaos/")) return fx("chaos.json");
  return fx("leads.txt");
}, champions, null, NOW);

test("regulation: a name hint wins over the format field", () => {
  const reg = (name: string, format: string) => regulationOf({ name, format });
  assert.equal(reg("Sketch Academy Sunday Regulation M-D Tournament", "CUSTOM"), "d");
  assert.equal(reg("VGC Trainer School; champions M/D #2", "M-C"), "d");
  assert.equal(reg("Sunday Nightmare Invitational 10- MD", "CUSTOM"), "d");
  assert.equal(reg("Sample Battle Frontier - CHAMPS M-D TOUR #2", "CUSTOM"), "d");
  assert.equal(reg("Women's League VGC #24", "CUSTOM"), null);
  assert.equal(reg("Torneo - Juntada diciembre 13", "M-C"), "c");
  // Real names from the 2026-12 run, and names that must not be read as a regulation.
  assert.equal(reg("Sheep Cup#16[Reg M-D](TWD600 to 1st)", "CUSTOM"), "d");
  assert.equal(reg("🍋Sitrus-Series🍋|Champions-MD|#85", "CUSTOM"), "d");
  assert.equal(reg("REG. M-D|👑CROWN FIGHT Bo3 TOUR #93👑", "CUSTOM"), "d");
  assert.equal(reg("Weekly Reg MD", "CUSTOM"), "d");
  assert.equal(reg("I'm a big fan Cup", "M-C"), "c");
  assert.equal(reg("Mad Monday", "CUSTOM"), null);
});

test("tournament pick: this regulation, 16+ players, last 35 days, most players first", () => {
  assert.deepEqual(pickTournaments(page, "d", NOW).map((t) => t.players), [39, 24]);
  assert.deepEqual(pickTournaments(page, "c", NOW).map((t) => t.players), [101]);
  assert.deepEqual(pickTournaments(page, "d", new Date("2027-02-01T00:00:00Z")), []);
  assert.equal(lastPage(page, NOW), true); // fewer than 100 on the page
  const full = Array.from({ length: 100 }, (_, i) => ({ ...page[0], date: i < 99 ? "2026-12-10T00:00:00Z" : "2026-10-01T00:00:00Z" }));
  assert.equal(lastPage(full, NOW), true);
  assert.equal(lastPage(full.map((t) => ({ ...t, date: "2026-12-10T00:00:00Z" })), NOW), false);
});

test("decklists become validated team slots; a misspelt ability drops the team", () => {
  const results = standings.filter((s) => s.placing !== null).map((s) => teamSlots(s.decklist!, champions, usage.doubles));
  const bad = results.filter((r) => typeof r === "string");
  assert.deepEqual(bad, ["ability ligthining rod on raichu"]);
  const first = results[0] as Exclude<(typeof results)[number], string>;
  const raichu = first.find((s) => s.speciesId === "raichu")!;
  assert.deepEqual({ ...raichu, sp: undefined }, {
    speciesId: "raichu", ability: "lightningrod", item: "raichunitey", nature: "TIMID", sp: undefined,
    moves: ["zapcannon", "focusblast", "fakeout", "protect"],
  });
  assert.equal(first.find((s) => s.speciesId === "sneasler")!.nature, "ADAMANT");
});

test("a set written as it looks after Mega Evolution keeps its team", () => {
  const real = JSON.parse(readFileSync(new URL("../../data/champions.json", import.meta.url), "utf8"));
  const deck: DeckMon[] = structuredClone(standings[0].decklist!);
  const swap = (m: Partial<DeckMon>) => [{ ...deck[0], ...m }, ...deck.slice(1).map((x, i) => ({ ...x, item: i === 0 ? null : x.item }))];
  const first = (m: Partial<DeckMon>) => { const r = teamSlots(swap(m), real, null); return typeof r === "string" ? r : `${r[0].speciesId} ${r[0].ability}`; };
  assert.match(first({ id: "froslass", item: "Froslassite", ability: "Snow Warning", attacks: ["Blizzard", "Protect"] }), /^froslass (snowcloak|cursedbody)$/);
  assert.equal(first({ id: "charizard", item: "Charizardite Y", ability: "Drought", attacks: ["Heat Wave", "Protect"] }), "charizard blaze");
  assert.equal(first({ id: "floette", item: "Floettite", ability: "Fairy Aura", attacks: ["Moonblast", "Protect"] }), "floetteeternal flowerveil");
  // Without the stone, or with the other one, it is a mistake nobody can read.
  assert.equal(first({ id: "froslass", item: "Focus Sash", ability: "Snow Warning", attacks: ["Blizzard", "Protect"] }), "ability Snow Warning on froslass");
  assert.equal(first({ id: "charizard", item: "Charizardite X", ability: "Drought", attacks: ["Heat Wave", "Protect"] }), "ability Drought on charizard");
});

test("team rules: Species Clause, Item Clause, unknown species, unlearnable move, upcoming Mega Stone", () => {
  const deck: DeckMon[] = structuredClone(standings[0].decklist!);
  const swap = (i: number, patch: Partial<DeckMon>) => { const d = structuredClone(deck); d[i] = { ...d[i], ...patch }; return d; };
  assert.equal(teamSlots(swap(1, { ...deck[0] }), champions, null), "Species Clause");
  assert.equal(teamSlots(swap(2, { item: deck[3].item }), champions, null), "Item Clause");
  assert.equal(teamSlots(swap(0, { id: "missingno" }), champions, null), "species missingno");
  assert.equal(teamSlots(swap(0, { id: "charizard-mega-y" }), champions, null), "species charizard-mega-y");
  assert.match(teamSlots(swap(0, { attacks: ["Zap Cannon", "Protect"] }), champions, null) as string, /^move zapcannon on salamence/);
  const darkrainite = champions.items.find((i: any) => i.id === champions.species.find((s: any) => s.id === "darkraimega").megaItem).name;
  assert.equal(teamSlots(swap(0, { item: darkrainite }), champions, null), `item ${darkrainite}`);
  assert.equal(teamSlots(swap(0, { nature: null }), champions, null), "nature null");
  assert.equal(teamSlots(swap(0, { nature: "__proto__" }), champions, null), "nature __proto__");
  assert.equal(teamSlots(swap(0, { item: "Charizardite Y" }), champions, null), "item Charizardite Y on salamence");
  // A form whose id differs from its base species (Indeedee-F, Rotom-Wash, regional forms) may hold no item.
  const itemless = teamSlots(swap(0, { id: "indeedee-f", name: "Indeedee-F", item: null, ability: "Psychic Surge", attacks: ["Fake Out", "Helping Hand"] }), champions, null);
  assert.ok(typeof itemless !== "string", String(itemless));
  assert.equal(itemless[0].speciesId, "indeedeef");
  assert.equal(itemless[0].item, null);
  const two = teamSlots(swap(0, { attacks: [deck[0].attacks[0], "", deck[0].attacks[1]] }), champions, null);
  assert.ok(typeof two !== "string", String(two));
  assert.equal(two[0].moves.length, 4);
  assert.deepEqual(two[0].moves.slice(2), [null, null]);
});

test("SP guess: same-nature usage spread, else the top spread, else the nature preset", () => {
  const sp = (s: string) => { const v = s.split(":")[1].split("/").map(Number); return { hp: v[0], atk: v[1], def: v[2], spa: v[3], spd: v[4], spe: v[5] }; };
  const sneasler = usage.doubles!.pokemon.find((m) => m.id === "sneasler")!;
  const adamant = sneasler.spreads.find((s) => s.spread.startsWith("Adamant"))!;
  assert.deepEqual(guessSp("sneasler", null, "ADAMANT", champions, usage.doubles), sp(adamant.spread));
  assert.deepEqual(guessSp("sneasler", null, "HASTY", champions, usage.doubles), sp(sneasler.spreads[0].spread));
  // Charizard holding its Y stone takes the Charizard-Mega-Y entry's spreads.
  const megaY = usage.doubles!.pokemon.find((m) => m.id === "charizardmegay")!;
  const modest = megaY.spreads.find((s) => s.spread.startsWith("Modest"))!;
  assert.deepEqual(guessSp("charizard", "charizarditey", "MODEST", champions, usage.doubles), sp(modest.spread));
  assert.deepEqual(guessSp("salamence", null, "TIMID", champions, null), { hp: 2, atk: 0, def: 0, spa: 32, spd: 0, spe: 32 });
  assert.deepEqual(guessSp("salamence", null, "BRAVE", champions, null), { hp: 32, atk: 32, def: 2, spa: 0, spd: 0, spe: 0 });
  assert.deepEqual(guessSp("salamence", null, "BOLD", champions, null), { hp: 32, atk: 0, def: 0, spa: 32, spd: 0, spe: 2 });
  assert.deepEqual(guessSp("salamence", null, "SERIOUS", champions, null), { hp: 32, atk: 32, def: 0, spa: 0, spd: 0, spe: 2 });
});

/** A fake clock: sleeping moves time forward and is recorded. */
function clock() {
  let t = 0;
  const waits: number[] = [];
  return { now: () => t, wait: async (ms: number) => { waits.push(ms); t += ms; }, waits, tick: (ms: number) => { t += ms; } };
}
const res = (status: number, body: unknown = [], rateLimit?: string): HttpResponse =>
  ({ status, text: JSON.stringify(body), headers: { get: (h: string) => (h === "RateLimit" ? rateLimit ?? null : null) } });

test("pacing: 7 s between calls, the RateLimit window when r <= 2, one 300 s wait on 429, a call budget", async () => {
  const c = clock();
  const queue = [res(200), res(200, [], "\"50-in-5min\"; r=2; t=120"), res(429), res(200, { ok: 1 }), res(429), res(429)];
  const p = new Pacer(async () => { c.tick(500); return queue.shift()!; }, c.wait, c.now, 6);
  await p.json("a");
  await p.json("b");
  assert.deepEqual(c.waits, [7000]); // 7 s after the last answer
  assert.deepEqual(await p.json("c"), { ok: 1 }); // 429, then the retry succeeds
  assert.deepEqual(c.waits, [7000, 120_000, 300_000]);
  await assert.rejects(p.json("d"), /HTTP 429/);
  assert.equal(p.calls, 6);
  await assert.rejects(p.json("e"), /budget/);
  assert.equal(p.calls, 6);
});

function fakeLimitless(broken: (url: string) => HttpResponse | undefined = () => undefined) {
  const urls: string[] = [];
  const c = clock();
  const get = async (url: string) => {
    urls.push(url);
    const b = broken(url);
    if (b) return b;
    if (url.startsWith(`${API}/tournaments?`)) return res(200, page);
    if (url.endsWith("/standings")) return res(200, standings);
    if (url.endsWith("/details")) return res(200, { phases: [{ phase: 1, mode: "BO1" }, { phase: 2, mode: "BO3" }] });
    return res(404);
  };
  return { pacer: new Pacer(get, c.wait, c.now), urls, c };
}

test("build-tournaments: Reg M-D events from names, validated top 8, guessed SP, no player data, newest first", async () => {
  const { pacer, urls, c } = fakeLimitless();
  const f = await buildTournaments(pacer, champions, usage.doubles, null, NOW);
  assert.equal(f.regulation, "Reg M-D");
  assert.equal(f.label, "Limitless");
  assert.deepEqual(f.tournaments.map((t) => [t.date, t.players, t.bestOf]), [["2026-12-14", 39, 3], ["2026-12-13", 24, 3]]);
  const t = f.tournaments[0];
  assert.equal(t.url, `https://play.limitlesstcg.com/tournament/${t.id}/standings`);
  assert.deepEqual(t.teams.map((x) => x.placing), [1, 2, 3, 4, 5, 6, 7]); // 8th has the misspelt ability
  assert.deepEqual([t.teams[0].wins, t.teams[0].losses, t.teams[0].ties, t.teams[0].spGuessed], [9, 2, 0, true]);
  assert.equal(urls.length, 5); // 1 page + 2 x (standings + details)
  assert.ok(c.waits.every((w) => w === 7000));
  const json = JSON.stringify(f);
  for (const key of ["\"player\"", "\"country\"", "\"decklist\"", "\"organizerId\""]) assert.ok(!json.includes(key), key);
  assert.deepEqual(tournamentProblems(f, champions), []);
  const again = await buildTournaments(fakeLimitless().pacer, champions, usage.doubles, null, NOW);
  assert.equal(JSON.stringify(again), json);
});

test("build-tournaments skips a tournament whose standings fail or lack a record, but stops on a second 429", async () => {
  const sketch = page.find((t: any) => t.players === 39).id;
  const { pacer } = fakeLimitless((u) => (u.includes(sketch) ? res(404) : undefined));
  const f = await buildTournaments(pacer, champions, usage.doubles, null, NOW);
  assert.deepEqual(f.tournaments.map((t) => t.players), [24]);
  const noRecord = standings.map((s) => (s.placing === 1 ? { ...s, record: null } : s));
  const g = await buildTournaments(fakeLimitless((u) => (u.endsWith("/standings") ? res(200, noRecord) : undefined)).pacer, champions, usage.doubles, null, NOW);
  assert.ok(g.tournaments.every((t) => t.teams[0].placing === 2));
  await assert.rejects(buildTournaments(fakeLimitless((u) => (u.endsWith("/standings") ? res(429) : undefined)).pacer, champions, null, null, NOW), /HTTP 429/);
});

test("build-tournaments falls back to the previous regulation when none qualify", async () => {
  const f = await buildTournaments(fakeLimitless().pacer, { ...champions, regulation: "Reg M-E" }, usage.doubles, null, NOW);
  assert.equal(f.regulation, "Reg M-D");
  assert.ok(f.tournaments.every((t) => t.regulation === "Reg M-D"));
  await assert.rejects(buildTournaments(fakeLimitless().pacer, { ...champions, regulation: "Reg M-B" }, null, null, NOW), /No Limitless tournament/);
});

test("tournament validation flags bad SP, bestOf and unknown ids", async () => {
  const f = await buildTournaments(fakeLimitless().pacer, champions, usage.doubles, null, NOW);
  const bad = structuredClone(f);
  bad.tournaments[0].bestOf = 2;
  bad.tournaments[0].teams[0].slots[0].sp.hp = 40;
  bad.tournaments[0].teams[0].slots[1].speciesId = "missingno";
  const p = tournamentProblems(bad, champions);
  assert.ok(p.some((x) => x.includes("bestOf 2")));
  assert.ok(p.some((x) => x.includes("SP on")));
  assert.ok(p.some((x) => x.includes("unknown species missingno")));
});

/** A made-up standings row: only the parts the team lists read, plus what they must never keep. */
const entry = (placing: number | null, record: unknown, ...mons: (string | [string, string])[]) => ({
  name: `Someone ${placing}`, player: `someone${placing}`, country: "ZZ", placing, record, drop: null,
  decklist: mons.map((m) => ({ id: typeof m === "string" ? m : m[0], item: typeof m === "string" ? null : m[1], ability: null, attacks: [], nature: null })),
}) as unknown as Standing;
const SIX = ["salamence", "raichu", "rillaboom", "sneasler", "basculegion", "heatran"];
const rec = (wins: number, losses: number, ties = 0) => ({ wins, losses, ties });
const event = (over: Partial<SeenEvent> = {}): SeenEvent => ({
  regulation: "Reg M-D", date: "2026-12-14", players: 20,
  standings: [
    entry(1, rec(7, 1), ...SIX),
    entry(2, rec(6, 2), "indeedee-f", "floette-eternal", "pelipper", "garchomp", "metagross", "charizard"),
    entry(null, rec(0, 2, 1), ["floette", "Floettite"], "pelipper", "garchomp", "metagross", "charizard", "raichu"),
  ], ...over,
});
const one = (date: string, w = 4): SeenEvent => event({ date, standings: [entry(1, rec(w, 1), ...SIX)] });
const lists = (...events: SeenEvent[]) => buildTeamLists(events, champions, null, NOW);
const read = (f: ReturnType<typeof lists>) => f.teams.map((t) => [t.slice(0, 6).map((x) => f.species[x]), ...t.slice(6)]);

test("team lists: one pool of sixes and records, dropped players too, that tells neither the event nor the placing", () => {
  const events = [event(), one("2026-12-10"), one("2026-12-12", 9)];
  const f = lists(...events);
  assert.deepEqual([f.regulation, f.from, f.to, f.events], ["Reg M-D", "2026-12-10", "2026-12-14", 3]);
  assert.deepEqual(f.species, [...f.species].sort());
  assert.deepEqual(new Set(read(f).map((t) => JSON.stringify(t))), new Set([
    [[...SIX].sort(), 7, 1, 0], [[...SIX].sort(), 4, 1, 0], [[...SIX].sort(), 9, 1, 0],
    [["charizard", "floetteeternal", "garchomp", "indeedeef", "metagross", "pelipper"], 6, 2, 0],
    [["charizard", "floetteeternal", "garchomp", "metagross", "pelipper", "raichu"], 0, 2, 1],
  ].map((t) => JSON.stringify(t))));
  // The same teams dealt to the events in another way, or placed in another order, give the same file.
  const all = events.flatMap((e) => e.standings).reverse();
  assert.deepEqual(lists({ ...events[0], standings: all.slice(0, 2) }, { ...events[1], standings: all.slice(2, 3) }, { ...events[2], standings: all.slice(3) }), f);
  assert.deepEqual(Object.keys(f).sort(), ["events", "from", "generatedAt", "label", "regulation", "schema", "source", "sourceUrl", "species", "teams", "to", "version"]);
  assert.doesNotMatch(JSON.stringify(f), /someone|ZZ|"name"|players|placing|decklist/i);
  assert.deepEqual(teamListProblems(f, champions, null), []);
});

test("team lists leave out hidden, short, unknown and doubled teams, and rows without a record", () => {
  const f = lists(event({ standings: [
    entry(1, rec(5, 0), ...SIX),
    { ...entry(2, rec(4, 1)), decklist: null },
    entry(3, rec(4, 1), ...SIX.slice(1)),
    entry(4, rec(3, 2), ...SIX.slice(1), "missingno"),
    entry(5, rec(3, 2), ...SIX.slice(1), "raichu"),
    entry(6, rec(3, 2), ...SIX.slice(1), "charizard-mega-y"),
    entry(7, rec(3, 2), ...SIX.slice(1), "floette"), // no Floettite: not surely the Eternal Flower form
    entry(8, null, ...SIX),
  ] }), event({ date: "2026-12-01", standings: [{ ...entry(1, rec(4, 1)), decklist: null }] }), // hides every list
    event({ date: "2026-12-02", players: 2 })); // three teams from two players: not to be trusted
  assert.deepEqual([f.events, f.from, f.to], [1, "2026-12-14", "2026-12-14"]);
  assert.deepEqual(read(f), [[[...SIX].sort(), 5, 0, 0]]);
  assert.throws(() => lists(event({ standings: [] })), /No tournament published/);
});

test("a Limitless id becomes the form a team holds", () => {
  const id = (mon: string, item: string | null = null) => teamSpecies({ id: mon, item, ability: null, attacks: [], nature: null }, champions);
  assert.deepEqual([id("indeedee-f"), id("floette-eternal", "Floettite"), id("floette", "Floettite"), id("floette"), id("garchomp-mega")],
    ["indeedeef", "floetteeternal", "floetteeternal", null, null]);
});

test("team list validation: shape, indexes, records, duplicates and any field that is not expected", () => {
  const good = lists(event(), one("2026-12-10"), one("2026-12-12"));
  const bad = (change: (f: any) => void) => { const f: any = structuredClone(good); change(f); return teamListProblems(f, champions, null); };
  assert.deepEqual(bad(() => {}), []);
  for (const change of [
    (f: any) => { f.schema = 2; },
    (f: any) => { f.regulation = "M-D"; },
    (f: any) => { f.teams = []; },
    (f: any) => { f.species[0] = "missingno"; },
    (f: any) => { f.species[0] = f.species[1]; },
    (f: any) => { f.from = "yesterday"; },
    (f: any) => { f.from = "2026-12-15"; }, // after the last one
    (f: any) => { f.tournaments = []; },
    (f: any) => { f.players = 60; },
    (f: any) => { f.teams[0][0] = 99; },
    (f: any) => { f.teams[0][1] = f.teams[0][0]; },
    (f: any) => { f.teams[0][6] = -1; },
    (f: any) => { f.teams[0].push(1); }, // a tenth number could be a placing
    (f: any) => { f.teams.reverse(); }, // an order that could tell something
  ]) assert.notDeepEqual(bad(change), [], String(change));
});

test("a shrunken team list file is refused, so the old one stays", () => {
  const days = (n: number, per = 1) => lists(...Array.from({ length: n }, (_, i) => event({ date: `2026-12-0${i + 1}`,
    standings: Array.from({ length: per }, () => entry(1, rec(1, 1), ...SIX)) })));
  const check = (f: ReturnType<typeof lists>, old: ReturnType<typeof lists> | null) => teamListProblems(f, champions, old);
  assert.match(check(days(2), null).join(), /2 tournaments/); // under three, also the first time
  assert.deepEqual(check(days(3), null), []);
  assert.deepEqual(check(days(4), days(8)), []); // exactly half
  assert.match(check(days(3), days(8)).join(), /3 tournaments, the old file has 8/);
  assert.deepEqual(check(days(4, 5), days(4, 10)), []);
  assert.match(check(days(4, 4), days(4, 10)).join(), /16 teams, the old file has 40/);
  // A new regulation starts small; falling back to an older one is never an update.
  assert.deepEqual(check({ ...days(3), regulation: "Reg M-E" }, days(8)), []);
  assert.match(check(days(8), { ...days(3), regulation: "Reg M-E" }).join(), /older regulation/);
});

test("the team lists come from the tournaments.json downloads, with no extra request", async () => {
  const { pacer, urls } = fakeLimitless();
  const seen: SeenEvent[] = [];
  const f = await buildTournaments(pacer, champions, usage.doubles, null, NOW, seen);
  assert.equal(urls.length, 5);
  assert.deepEqual(seen.map((s) => [s.regulation, s.date, s.players]), [["Reg M-D", "2026-12-14", 39], ["Reg M-D", "2026-12-13", 24]]);
  const l = lists(...seen);
  assert.equal(l.regulation, f.regulation);
  assert.equal(l.teams.length, 18); // 9 each: the dropped player and the misspelt ability count here
  assert.deepEqual(teamListProblems(l, champions, null), ["only 2 tournaments"]);
});

test("a file that fails validation is not written, ends the job red and lets the next file through", async () => {
  const before = process.exitCode;
  await publishMeta("never-written.json", async () => ({ version: 1, generatedAt: "" }), () => ["broken on purpose"]);
  assert.equal(process.exitCode, 1);
  process.exitCode = before;
  assert.equal(existsSync(new URL("../../data/never-written.json", import.meta.url)), false);
});
