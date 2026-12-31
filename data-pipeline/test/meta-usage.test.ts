import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { STATS, buildUsage, chooseCurrent } from "../src/meta/build-usage.ts";
import { KINDS, formatNamed, formatLetters, letterOf, overall, parseMonths, parseSpread, parseTable, round4, toID } from "../src/meta/smogon.ts";
import { MAX_BYTES, decideWrites, sameMeta, usageProblems } from "../src/meta/validate-meta.ts";
import type { UsageFile } from "../src/meta/types.ts";

const fx = (name: string) => readFileSync(new URL(`fixtures/meta/${name}`, import.meta.url), "utf8");
const champions = JSON.parse(fx("champions-mini.json"));
const chaos = JSON.parse(fx("chaos.json"));
const NOW = new Date("2026-12-15T07:00:00Z");

/** A month folder listing in Smogon's nginx format. */
const listing = (files: string[]) =>
  "<html><body><pre><a href=\"../\">../</a>\n<a href=\"chaos/\">chaos/</a>\n" +
  files.map((f) => `<a href="${f}">${f}</a>                 01-Dec-2026 16:32             12345`).join("\n") + "\n</pre></body></html>";
const vgc = (l: string) => `gen9championsvgc2026regm${l}-1630.txt`;
const bss = (l: string) => `gen9championsbssregm${l}-1630.txt`;

const LISTINGS: Record<string, string[]> = {
  "2026-11": [vgc("c"), "gen9championsvgc2026regmcbo3-1630.txt", vgc("c").replace("1630", "1500"), bss("c")],
  "2026-10": [vgc("c"), bss("c")],
  "2026-09": [vgc("b"), bss("b")],
  "2026-08": [vgc("b"), bss("b")],
  "2026-07": [vgc("a"), bss("a")],
  "2026-06": [vgc("a")],
};
const usageTxt = fx("usage.txt");
const noFloette = usageTxt.split("\n").filter((l) => !l.includes("Floette-Mega")).join("\n");

/** Fake Smogon: the fixtures behind the URLs build-usage asks for; unknown URLs fail like a 404. */
function fakeSmogon(listings = LISTINGS) {
  const calls: string[] = [];
  const get = async (url: string) => {
    calls.push(url);
    const path = url.slice(STATS.length);
    if (path === "") return fx("stats-index.html");
    const month = /^(\d{4}-\d{2})\/$/.exec(path)?.[1];
    if (month) return listing(listings[month] ?? []);
    if (path.includes("/chaos/")) return JSON.stringify(chaos);
    if (path.includes("/leads/")) return fx("leads.txt");
    if (path.endsWith("-1630.txt")) return path.startsWith("2026-10/") ? noFloette : usageTxt;
    throw new Error(`404 ${url}`);
  };
  return { get, calls };
}

test("toID matches Showdown and champions.json ids", () => {
  assert.equal(toID("Charizard-Mega-Y"), "charizardmegay");
  assert.equal(toID("Indeedee-F"), "indeedeef");
  assert.equal(toID("ninetales-alola"), "ninetalesalola");
  assert.equal(toID("Farfetch’d"), "farfetchd");
  assert.equal(toID("Mr. Mime"), "mrmime");
});

test("regulation letter and stats index months, newest first", () => {
  assert.equal(letterOf("Reg M-D"), "d");
  const months = parseMonths(fx("stats-index.html"));
  assert.equal(months[0], "2026-11");
  assert.equal(months.at(-1), "2014-11");
});

test("format letters ignore best-of-3 and other cutoffs", () => {
  assert.deepEqual(formatLetters(listing(LISTINGS["2026-11"]), "gen9championsvgc2026reg"), ["c"]);
  assert.deepEqual(formatLetters(listing(["gen9championsvgc2026regmdbo3-1630.txt", vgc("d").replace("1630", "1760")]), "gen9championsvgc2026reg"), []);
  assert.deepEqual(formatLetters(listing([vgc("b"), vgc("c")]), "gen9championsvgc2026reg"), ["c", "b"]);
});

test("current format: the current letter in the last 3 months, else the newest letter of the newest month", async () => {
  const months = ["2026-12", "2026-11", "2026-10", "2026-09"];
  const at = (m: Record<string, string[]>) => async (month: string) => listing(m[month] ?? []);
  const p = "gen9championsvgc2026reg";
  assert.deepEqual(await chooseCurrent(months, at({ "2026-12": [vgc("d")], "2026-11": [vgc("c")] }), p, "d"), { month: "2026-12", letter: "d" });
  assert.deepEqual(await chooseCurrent(months, at({ "2026-11": [vgc("c")], "2026-10": [vgc("d")] }), p, "d"), { month: "2026-10", letter: "d" });
  // M-D only as best-of-3: fall back to the newest month's main ladder letter.
  assert.deepEqual(await chooseCurrent(months, at({ "2026-12": ["gen9championsvgc2026regmdbo3-1630.txt", vgc("c")] }), p, "d"), { month: "2026-12", letter: "c" });
  assert.deepEqual(await chooseCurrent(months, at({ "2026-09": [vgc("d")], "2026-11": [vgc("b"), vgc("c")] }), p, "d"), { month: "2026-11", letter: "c" });
  assert.equal(await chooseCurrent(months, at({}), p, "d"), null);
});

test("usage and leads tables parse to share of teams", () => {
  const t = parseTable(usageTxt);
  assert.equal(t.total, 1063949);
  assert.equal(t.rows[0][0], "Sneasler");
  assert.equal(round4(t.rows[0][1]), 0.4141);
  assert.equal(parseTable(fx("leads.txt")).rows[1][0], "Incineroar");
});

test("spreads must have a known nature and SP within the data rules", () => {
  const rules = champions.rules;
  assert.deepEqual(parseSpread("Adamant:2/32/0/0/0/32", rules), { nature: "Adamant", sp: [2, 32, 0, 0, 0, 32] });
  assert.equal(parseSpread("Jolly:32/32/32/0/0/0", rules), null);  // 96 > 66
  assert.equal(parseSpread("Jolly:33/0/0/0/0/0", rules), null);    // 33 > 32
  assert.equal(parseSpread("Silly:2/32/0/0/0/32", rules), null);
  assert.equal(parseSpread("Adamant:2/32/0/0/32", rules), null);
  assert.equal(parseSpread("constructor:2/32/0/0/0/32", rules), null);
});

test("build-usage picks the M-C ladder when M-D has no stats yet, with trend months and regulation changes", async () => {
  const { get, calls } = fakeSmogon();
  const f = await buildUsage(get, champions, 202612150, NOW);
  const d = f.doubles!;
  assert.equal(d.format, "gen9championsvgc2026regmc");
  assert.equal(d.regulation, "Reg M-C");
  assert.equal(d.month, "2026-11");
  assert.equal(d.cutoff, 1630);
  assert.equal(d.battles, 1063949);
  assert.deepEqual(d.months, ["2026-06", "2026-07", "2026-08", "2026-09", "2026-10", "2026-11"]);
  assert.deepEqual(d.regChanges, ["2026-08", "2026-10"]);
  // Singles has no 2026-06 stats: that month is left out of its trend.
  assert.equal(f.singles!.format, "gen9championsbssregmc");
  assert.deepEqual(f.singles!.months, ["2026-07", "2026-08", "2026-09", "2026-10", "2026-11"]);
  assert.equal(f.version, 202612151);
  assert.equal(f.label, "Smogon");
  assert.equal(f.sourceUrl, "https://www.smogon.com/stats/2026-11/");
  assert.ok(calls.every((u) => !u.includes("bo3")), "best-of-3 files are never fetched");
  assert.deepEqual(usageProblems(f, champions), []);
});

test("entries: unknown names and usage under 0.5% dropped, ranks 1..n by usage, Mega base, lead and last month", async () => {
  const d = (await buildUsage(fakeSmogon().get, champions, null, NOW)).doubles!;
  const ids = d.pokemon.map((m) => m.id);
  assert.ok(!ids.includes("missingno") && !ids.includes("beedrill"));
  assert.deepEqual(d.pokemon.map((m) => m.rank), ids.map((_, i) => i + 1));
  const usages = d.pokemon.map((m) => m.usage);
  assert.deepEqual(usages, [...usages].sort((a, b) => b - a));
  const by = Object.fromEntries(d.pokemon.map((m) => [m.id, m]));
  assert.equal(by.charizardmegay.base, "charizard");
  assert.equal(by.floettemega.base, "floetteeternal"); // the team form, not plain Floette
  assert.equal(by.sneasler.base, null);
  assert.equal(by.charizardmegay.items[0].id, "charizarditey");
  assert.equal(by.sneasler.lead, 0.0797);
  assert.equal(by.sneasler.prevUsage, 0.4141);
  assert.equal(by.sneasler.prevRank, 1);
  assert.equal(by.incineroar.prevRank, 2); // Missingno is not counted
  assert.equal(by.floettemega.prevUsage, null);
  assert.equal(by.floettemega.prevRank, null);
  assert.deepEqual(by.floettemega.trend, [0.1564, 0.1564, 0.1564, 0.1564, null, by.floettemega.usage]);
  assert.equal(by.sneasler.trend.length, d.months.length);
});

test("shares: weight over the ability total, rounded to 4 places; nothing and empty moves; top-N caps", async () => {
  const d = (await buildUsage(fakeSmogon().get, champions, null, NOW)).doubles!;
  const by = Object.fromEntries(d.pokemon.map((m) => [m.id, m]));
  const raw = chaos.data.Sneasler;
  const total = Object.values(raw.Abilities as Record<string, number>).reduce((a, b) => a + b, 0);
  assert.equal(by.sneasler.abilities[0].p, round4(raw.Abilities.unburden / total));
  assert.equal(by.sneasler.items.length, 8);
  assert.equal(by.sneasler.moves.length, 12);
  assert.equal(by.sneasler.otherItems, Math.max(0, round4(1 - by.sneasler.items.reduce((a, s) => a + s.p, 0))));
  const chomp = by.garchomp;
  assert.ok(chomp.items.some((s) => s.id === "" && s.p === 0.05), "nothing -> \"\"");
  assert.ok(chomp.moves.every((s) => s.id !== ""));
  assert.ok(chomp.spreads.every((s) => !s.spread.startsWith("Silly") && s.spread !== "Jolly:32/32/32/0/0/0"));
  assert.ok(chomp.teammates.every((s) => s.id !== "missingno"));
  assert.ok(chomp.teammates.every((s) => champions.species.some((x: any) => x.id === s.id)));
  assert.equal(chomp.otherSpreads, Math.max(0, round4(1 - chomp.spreads.reduce((a, s) => a + s.p, 0))));
});

test("overall usage: each Pokémon weighs by its usage, the tail under the list's cut counts, unknown ids do not", async () => {
  const entry = (usage: number, Abilities: object, Items: object) => ({ usage, Abilities, Items, Moves: {}, Spreads: {}, Teammates: {} });
  const mini: any = { info: {}, data: {
    Garchomp: entry(0.3, { roughskin: 200 }, { lifeorb: 100, choicescarf: 100 }),
    Sneasler: entry(0.1, { unburden: 50 }, { lifeorb: 50, nothing: 0 }),
    Beedrill: entry(0.001, { swarm: 4 }, { focussash: 3, madeup: 1 }),
    Empty: entry(0.5, {}, {}),
  } };
  const items = overall(mini, "Items", new Set(["lifeorb", "choicescarf", "focussash"]));
  // (0.3 * 0.5 + 0.1) / 0.401, 0.15 / 0.401, 0.00075 / 0.401
  assert.deepEqual(items, [{ id: "lifeorb", pct: 0.62344 }, { id: "choicescarf", pct: 0.37406 }, { id: "focussash", pct: 0.00187 }]);
  const d = (await buildUsage(fakeSmogon().get, champions, null, NOW)).doubles!;
  assert.ok(d.itemUsage.length && d.abilityUsage.length && d.moveUsage.length);
  assert.ok(d.itemUsage.every((s) => s.id !== "" && s.id !== "nothing"));
  assert.deepEqual(d.moveUsage.map((s) => s.pct), d.moveUsage.map((s) => s.pct).sort((a, b) => b - a));
});

test("same input gives the same bytes; content equality ignores version and time", async () => {
  const a = await buildUsage(fakeSmogon().get, champions, null, NOW);
  const b = await buildUsage(fakeSmogon().get, champions, null, NOW);
  assert.equal(JSON.stringify(a), JSON.stringify(b));
  const later = await buildUsage(fakeSmogon().get, champions, a.version, new Date("2026-12-22T07:00:00Z"));
  assert.notEqual(later.version, a.version);
  assert.ok(sameMeta(a, later));
});

test("validation: size cap, shares outside 0..1, ranks and unknown ids", async () => {
  const f: UsageFile = await buildUsage(fakeSmogon().get, champions, null, NOW);
  assert.ok(usageProblems({ ...f, source: "x".repeat(MAX_BYTES) }, champions).some((p) => p.includes("bytes")));
  const bad = structuredClone(f);
  bad.doubles!.pokemon[0].items[0].p = 1.2;
  bad.doubles!.pokemon[1].rank = 1;
  bad.doubles!.pokemon[2].teammates.push({ id: "missingno", p: 0.1 });
  bad.doubles!.itemUsage.push({ id: "missingitem", pct: 0.1 });
  const problems = usageProblems(bad, champions);
  assert.ok(problems.some((p) => p.includes("overall item missingitem")));
  assert.ok(problems.some((p) => p.includes("share 1.2")));
  assert.ok(problems.some((p) => p.includes("rank 1, expected 2")));
  assert.ok(problems.some((p) => p.includes("unknown teammate missingno")));
  assert.deepEqual(usageProblems({ ...f, doubles: null, singles: null }, champions), ["no format"]);
});

test("a missing leads table gives lead null instead of failing the month", async () => {
  const { get } = fakeSmogon();
  const f = await buildUsage(async (u) => { if (u.includes("/leads/")) throw new Error(`${u}: HTTP 404`); return get(u); }, champions, null, NOW);
  assert.ok(f.doubles!.pokemon.every((m) => m.lead === null));
  assert.deepEqual(usageProblems(f, champions), []);
});

test("writes: real files always replace a stale or Sample asset; versions only go up", () => {
  const meta = (version: number, label: string) => ({ version, generatedAt: "t", label });
  const real = meta(202612150, "Smogon");
  const next = meta(202612151, "Smogon");
  // data/ changed: both.
  assert.deepEqual(decideWrites(meta(202612010, "Old"), null, true, next), { data: next, asset: next });
  assert.deepEqual(decideWrites(null, null, false, next), { data: next });
  // Unchanged and asset in sync, or no asset folder: nothing.
  assert.deepEqual(decideWrites(real, real, true, next), {});
  assert.deepEqual(decideWrites(real, null, false, next), {});
  // Unchanged data/, Sample or missing asset with a lower version: copy data/ as it is.
  assert.deepEqual(decideWrites(real, meta(1, "Sample"), true, next), { asset: real });
  assert.deepEqual(decideWrites(real, null, true, next), { asset: real });
  // A Sample asset that outranks data/: publish the new, higher version to both.
  const high = meta(202612160, "Sample");
  const above = meta(202612161, "Smogon");
  assert.deepEqual(decideWrites(real, high, true, above), { data: above, asset: above });
});

test("usage: a new year in Showdown's format name is read like the old one", () => {
  const html = listing(["gen9championsvgc2026regmd-1630.txt", "gen9championsvgc2027regmd-1630.txt", "gen9championsvgc2027regmebo3-1630.txt"]);
  assert.deepEqual(formatLetters(html, KINDS.doubles), ["d"]);
  assert.equal(formatNamed(html, KINDS.doubles, "d"), "gen9championsvgc2027regmd");
  assert.equal(formatNamed(html, KINDS.doubles, "e"), null);
});
