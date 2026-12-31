import { readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import { fetchText as httpText } from "./http.ts";
import { CUTOFF, KINDS, buildFormat, formatLetters, formatNamed, letterOf, parseMonths, type HistoryMonth } from "./smogon.ts";
import type { UsageFile, UsageFormat } from "./types.ts";
import { publishMeta, repoPath, usageProblems } from "./validate-meta.ts";

export const STATS = "https://www.smogon.com/stats/";
const TREND_MONTHS = 5;
const FALLBACK_MONTHS = 12;

type Text = (url: string) => Promise<string>;

/** Spec 7.2 step 3: the newest of the last 3 months with the current letter, else the newest month and letter with any stats. */
export async function chooseCurrent(months: string[], listing: Text, prefix: string, letter: string): Promise<{ month: string; letter: string } | null> {
  for (const month of months.slice(0, 3)) if (formatLetters(await listing(month), prefix).includes(letter)) return { month, letter };
  // shortcut: looks back 12 months only; if Champions stats stop for a year the job fails loudly instead of crawling every folder.
  for (const month of months.slice(0, FALLBACK_MONTHS)) {
    const letters = formatLetters(await listing(month), prefix);
    if (letters.length) return { month, letter: letters[0] };
  }
  return null;
}

/** Builds usage.json from Smogon (spec 7.2); [get] returns a URL's text and throws on failure. */
export async function buildUsage(get: Text, champions: GameData, oldVersion: number | null, now: Date): Promise<UsageFile> {
  const letter = letterOf(champions.regulation);
  if (!letter) throw new Error(`No M-letter in regulation "${champions.regulation}"`);
  const months = parseMonths(await get(STATS));
  const cache = new Map<string, Promise<string>>();
  const listing: Text = (m) => cache.get(m) ?? (cache.set(m, get(`${STATS}${m}/`)), cache.get(m)!);

  const formats: Record<string, UsageFormat | null> = { doubles: null, singles: null };
  let newest = "";
  for (const [kind, prefix] of Object.entries(KINDS)) {
    const cur = await chooseCurrent(months, listing, prefix, letter);
    if (!cur) { console.warn(`No ${kind} stats found.`); continue; }
    const format = formatNamed(await listing(cur.month), prefix, cur.letter)!; // chooseCurrent found it in this listing
    const chaos = JSON.parse(await get(`${STATS}${cur.month}/chaos/${format}-${CUTOFF}.json`));
    // No leads table: entries get lead null rather than losing the whole month.
    const leadsTxt = await get(`${STATS}${cur.month}/leads/${format}-${CUTOFF}.txt`)
      .catch((e: Error) => (console.warn(`No ${kind} leads: ${e.message}`), ""));
    const history: HistoryMonth[] = [];
    const at = months.indexOf(cur.month);
    for (const month of months.slice(at + 1, at + 1 + TREND_MONTHS)) {
      const html = await listing(month);
      const l = formatLetters(html, prefix)[0];
      if (l) history.unshift({ month, letter: l, txt: await get(`${STATS}${month}/${formatNamed(html, prefix, l)}-${CUTOFF}.txt`) });
    }
    const { format: f, dropped } = buildFormat({ format, letter: cur.letter, month: cur.month, chaos, leadsTxt, history, champions });
    console.log(`${kind}: ${format} ${cur.month}, ${f.pokemon.length} entries, ${dropped.length} names not in champions.json` +
      (dropped.length ? ` (${dropped.slice(0, 10).join(", ")})` : ""));
    formats[kind] = f;
    if (cur.month > newest) newest = cur.month;
  }
  if (!formats.doubles && !formats.singles) throw new Error("No Champions usage stats found on Smogon.");
  return {
    schema: 1,
    version: nextDataVersion(oldVersion, now),
    generatedAt: now.toISOString(),
    label: "Smogon",
    source: "Smogon / Pokémon Showdown usage stats",
    sourceUrl: `${STATS}${newest}/`,
    doubles: formats.doubles,
    singles: formats.singles,
  };
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const champions: GameData = JSON.parse(readFileSync(repoPath("data/champions.json"), "utf8"));
  await publishMeta("usage.json", (old) => buildUsage((u) => httpText(u), champions, old, new Date()),
    (f) => usageProblems(f, champions));
}
