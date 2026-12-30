/** A date a page gives: [day] "2026-09-09", or without a year "--11-22" when the page leaves it out. */
export interface Span { start: string | null; end: string | null }
/** One code as one page lists it. [over]: it stands in the page's list of expired codes. */
export interface Sighting extends Span { code: string; reward: string; over: boolean }
/** One code as published. [end] null: no page gives an end date; [over] then says whether it has ended. */
export interface GiftCode extends Span { code: string; reward: string; over?: true }
export interface CodeFile { schema: 1; version: number; generatedAt: string; sources: { name: string; url: string }[]; codes: GiftCode[] }

const CODE = /^[A-Z0-9]{6,20}$/;
const MONTHS = ["january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december"];
const NAMED: Record<string, string> = { amp: "&", nbsp: " ", quot: '"', apos: "'", lt: "<", gt: ">", ndash: "-", mdash: "-", eacute: "é" };

/** The text of a piece of HTML: tags out, entities read, one space between words. */
export const plain = (html: string): string => html
  .replace(/<[^>]*>/g, " ")
  .replace(/&(?:#(\d+)|#x([0-9a-f]+)|([a-z]+));/gi, (all, d, h, n) => (n ? NAMED[n.toLowerCase()] ?? all : String.fromCodePoint(Math.min(0x10ffff, d ? +d : parseInt(h, 16)))))
  .replace(/Pok\uFFFDmon/g, "Pokémon").replace(/\s+/g, " ").trim();

interface Part { day?: number; month?: number; year?: number; vague: boolean }
function part(text: string): Part {
  const t = text.toLowerCase();
  const m = MONTHS.findIndex((x) => new RegExp(`\\b${x}\\b`).test(t));
  const year = /\b(20\d\d)\b/.exec(t)?.[1];
  const day = /\b(\d{1,2})(?:st|nd|rd|th)?\b/.exec(t.replace(/\b20\d\d\b/, ""))?.[1];
  return { day: day ? +day : undefined, month: m < 0 ? undefined : m + 1, year: year ? +year : undefined, vague: /\b(early|mid|late|end of)\b/.test(t) };
}
const two = (n: number) => String(n).padStart(2, "0");
const iso = (p: Part): string | null => {
  if (p.vague || !p.day || !p.month) return null;
  const day = new Date(Date.UTC(p.year ?? 2024, p.month - 1, p.day));
  if (day.getUTCMonth() + 1 !== p.month) return null;
  return `${p.year ?? "-"}-${two(p.month)}-${two(p.day)}`;
};

/**
 * "June 17 to August 31 (14:59 UTC)", "14th to 15th June, 2026", "September 9th - December 31st 2026": a month or year named once counts
 * for both days. A single day is the end. "early September" is no date.
 */
export function parseSpan(text: string): Span {
  const sides = plain(text).replace(/\([^)]*\)/g, " ").split(/\s+(?:to|until|through)\s+|\s*[–—]\s*|\s+-\s+/i);
  if (sides.length > 2) return { start: null, end: null };
  const end = part(sides.at(-1)!);
  if (sides.length === 1) return { start: null, end: iso(end) };
  const start = part(sides[0]);
  start.month ??= end.month;
  end.month ??= start.month;
  if (end.year && !start.year) start.year = start.month && end.month && start.month > end.month ? end.year - 1 : end.year;
  if (start.year && !end.year) end.year = start.month && end.month && start.month > end.month ? start.year + 1 : start.year;
  return { start: iso(start), end: iso(end) };
}

const heading = (html: string, at: number) => plain([...html.slice(0, at).matchAll(/<h[2-4][^>]*>([\s\S]*?)<\/h[2-4]>/gi)].at(-1)?.[1] ?? "");

/** Pages that list codes in tables with a header row: a code column, a reward column and the dates in one or two columns. */
export function parseTables(html: string): Sighting[] {
  const out: Sighting[] = [];
  for (const table of html.matchAll(/<table[\s\S]*?<\/table>/gi)) {
    const rows = [...table[0].matchAll(/<tr[\s\S]*?<\/tr>/gi)].map((r) => [...r[0].matchAll(/<t[hd][^>]*>([\s\S]*?)<\/t[hd]>/gi)].map((c) => plain(c[1])));
    const head = (rows.shift() ?? []).map((h) => h.toLowerCase());
    const col = (re: RegExp) => head.findIndex((h) => re.test(h));
    const [code, reward, start, end, both] = [col(/\bcode\b/), col(/reward/), col(/^start/), col(/\bend\b|expires/), col(/window|dates/)];
    if (code < 0 || reward < 0) continue;
    const over = /expired/i.test(heading(html, table.index));
    for (const r of rows) {
      const id = (r[code] ?? "").toUpperCase();
      if (!CODE.test(id) || !/\d/.test(id)) continue; // "None (log-in bonus)"
      const span = both >= 0 ? parseSpan(r[both] ?? "") : { start: parseSpan(r[start] ?? "").end, end: parseSpan(r[end] ?? "").end };
      out.push({ code: id, reward: r[reward] ?? "", over, ...span });
    }
  }
  return out;
}

/** Serebii's "Shared Serial Code Events": a heading per reward, "Global: dates" and "the code <b>X</b>". Its single-use codes are not read. */
export function parseSerebii(html: string): Sighting[] {
  const at = html.indexOf('name="shared"');
  if (at < 0) return [];
  return html.slice(at).split(/<td[^>]*class="fooleft"[^>]*>/i).slice(1).flatMap((block) => {
    const code = /\bcode\s*<b>\s*([A-Za-z0-9]+)\s*<\/b>/i.exec(block)?.[1].toUpperCase() ?? "";
    if (!CODE.test(code)) return [];
    const dates = /<b>\s*Global:\s*<\/b>([\s\S]*?)<br/i.exec(block)?.[1] ?? "";
    return [{ code, reward: plain(/<h2>([\s\S]*?)<\/h2>/i.exec(block)?.[1] ?? ""), over: false, ...parseSpan(dates) }];
  });
}

export interface Page { name: string; url: string; parse: (html: string) => Sighting[] }
/** In the order their wording of a reward is preferred. */
export const PAGES: Page[] = [
  { name: "Gamertag Mythras", url: "https://gamertagmythras.com/blog/pokemon-champions/pokemon-champions-mystery-gift-codes", parse: parseTables },
  { name: "One More Catch", url: "https://www.onemorecatch.site/pokemon-champions-mystery-gift-codes-giveaways/", parse: parseTables },
  { name: "Serebii", url: "https://www.serebii.net/pokemonchampions/serialcode.shtml", parse: parseSerebii },
];

const dated = (d: string | null): d is string => d !== null && !d.startsWith("-");
const first = (list: string[]): string | null => [...list].sort()[0] ?? null;
/** A day without a year is the last one before [now], or the next when that is under 60 days away. */
export function withYear(d: string, now: Date): string {
  const limit = new Date(now.getTime() + 60 * 86_400_000).toISOString().slice(0, 10);
  const y = now.getUTCFullYear();
  const md = d.slice(-5);
  return [y + 1, y, y - 1].map((x) => `${x}-${md}`).find((x) => x <= limit)!;
}

/** What a page may bring into the app: short plain words. */
const wording = (s: string) => s.replace(/[^\p{L}\p{N} .,&'’()+:-]/gu, "").replace(/\s+/g, " ").trim().slice(0, 80).trim();

/**
 * [old] with what the pages say now. [seen]: one list per page that could be read. A new code needs two pages; a published one is kept
 * for good, and its dates change only while two pages still name it.
 */
export function mergeCodes(old: GiftCode[], seen: Sighting[][], now: Date): GiftCode[] {
  const by = new Map<string, Sighting[]>();
  for (const page of seen) {
    for (const s of new Map(page.map((x) => [x.code, x])).values()) by.set(s.code, [...(by.get(s.code) ?? []), s]);
  }
  const all = new Map(old.map((c) => [c.code, c]));
  for (const [code, s] of by) {
    if (s.length < 2) continue;
    const had = all.get(code);
    const pick = (of: (x: Sighting) => string | null, was: string | null | undefined) => {
      const days = s.map(of).filter((d) => d !== null);
      return first(days.filter(dated)) ?? was ?? first(days.map((d) => withYear(d, now)));
    };
    const reward = had?.reward ?? s.map((x) => wording(x.reward)).find((r) => r) ?? "";
    if (!reward) continue;
    const end = pick((x) => x.end, had?.end);
    let start = pick((x) => x.start, had?.start);
    if (start && end && start > end) start = null;
    const over = s.filter((x) => x.over).length >= (end ? 2 : 1);
    all.set(code, { code, reward, start, end, ...(over ? { over: true as const } : {}) });
  }
  return [...all.values()].sort((a, b) => (b.end ?? "9999").localeCompare(a.end ?? "9999") || a.code.localeCompare(b.code));
}

/** Problems that make codes.json unpublishable; empty = fine. No published code may go missing. */
export function codeProblems(f: CodeFile, old: CodeFile | null): string[] {
  const out: string[] = [];
  const day = /^\d{4}-\d{2}-\d{2}$/;
  if (!f.codes.length) out.push("no codes");
  if (f.codes.length > 500) out.push(`${f.codes.length} codes`);
  if (new Set(f.codes.map((c) => c.code)).size !== f.codes.length) out.push("a code twice");
  for (const c of f.codes) {
    if (!CODE.test(c.code)) out.push(`code ${c.code}`);
    if (!c.reward || c.reward !== wording(c.reward)) out.push(`${c.code}: reward ${c.reward}`);
    for (const d of [c.start, c.end]) if (d !== null && !day.test(d)) out.push(`${c.code}: date ${d}`);
    if (c.start && c.end && c.start > c.end) out.push(`${c.code}: ends before it starts`);
  }
  const have = new Set(f.codes.map((c) => c.code));
  for (const c of old?.codes ?? []) if (!have.has(c.code)) out.push(`${c.code} went missing`);
  return out;
}

/** Reads every page on its own: one that fails, or suddenly lists no code, is only a warning. */
export async function readPages(get: (url: string) => Promise<string>, pages: Page[] = PAGES): Promise<{ seen: Sighting[][]; warnings: string[] }> {
  const warnings: string[] = [];
  const got = await Promise.all(pages.map(async (p) => {
    try {
      const list = p.parse(await get(p.url));
      if (list.length) return list;
      warnings.push(`${p.name}: no codes found, has the page changed?`);
    } catch (e) { warnings.push(`${p.name}: ${(e as Error).message}`); }
    return null;
  }));
  return { seen: got.filter((x) => x !== null), warnings };
}
