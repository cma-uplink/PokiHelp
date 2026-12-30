import { test } from "node:test";
import assert from "node:assert/strict";
import { codeProblems, mergeCodes, parseSerebii, parseSpan, parseTables, readPages, withYear, type GiftCode, type Page, type Sighting } from "../src/meta/codes.ts";

const NOW = new Date("2026-12-30T12:00:00Z");
const saw = (code: string, over: Partial<Sighting> = {}): Sighting => ({ code, reward: "100 Quick Coupons", start: null, end: null, over: false, ...over });
const had = (code: string, over: Partial<GiftCode> = {}): GiftCode => ({ code, reward: "Machamp", start: "2026-04-08", end: "2026-08-31", ...over });

test("dates as the pages write them", () => {
  const cases: [string, string | null, string | null][] = [
    ["September 9th - December 31st 2026", "2026-09-09", "2026-12-31"],
    ["August 28th 2026 - September 5th 2026", "2026-08-28", "2026-09-05"],
    ["9th September to 31st December, 2026", "2026-09-09", "2026-12-31"],
    ["14th to 15th June, 2026", "2026-06-14", "2026-06-15"],
    ["31st May, 2026", null, "2026-05-31"],
    ["December 20 to January 5, 2027", "2026-12-20", "2027-01-05"],
    ["December 20, 2026 to January 5", "2026-12-20", "2027-01-05"],
    ["November 11 to 22 (23:59 UTC)", "--11-11", "--11-22"],
    ["June 17 to August 31 (14:59 UTC)", "--06-17", "--08-31"],
    ["August 28 to early September", "--08-28", null],
    ["June 3 to mid-June", "--06-03", null],
    ["February 31, 2026", null, null],
    ["no end known", null, null],
    ["", null, null],
  ];
  for (const [text, start, end] of cases) assert.deepEqual(parseSpan(text), { start, end }, text);
});

test("a day without a year is the last one, or one coming soon", () => {
  assert.equal(withYear("--11-22", NOW), "2026-11-22");
  assert.equal(withYear("--01-10", NOW), "2027-01-10");
  assert.equal(withYear("--04-08", NOW), "2026-04-08");
});

const TABLES = `<h2>Working codes</h2><table class="x"><thead><tr><th>Code</th><th>Reward</th><th>Started</th><th>Listed end</th></tr></thead>
<tbody><tr><td><code>10M1NTRNR</code></td><td>100 Quick Coupons</td><td>September 9, 2026</td><td>December 31, 2026</td></tr></tbody></table>
<h2>Which Codes Have <b>Expired</b>?</h2><table><tr><th>Mystery Gift code</th><th>Reward</th><th>Dates active</th></tr>
<tr><td>None (log-in bonus)</td><td>Raichu</td><td>17th June to 2nd September, 2026</td></tr>
<tr><td>CHAMP10N</td><td>Machamp &amp; more</td><td>8th April to 31st August, 2026</td></tr></table>
<h2>Gifts</h2><table><tr><th>Gift</th><th>How you get it</th></tr><tr><td>SNEASLER22</td><td>Play</td></tr></table>`;

test("tables: active and expired, gifts without a code left out", () => {
  assert.deepEqual(parseTables(TABLES), [
    { code: "10M1NTRNR", reward: "100 Quick Coupons", over: false, start: "2026-09-09", end: "2026-12-31" },
    { code: "CHAMP10N", reward: "Machamp & more", over: true, start: "2026-04-08", end: "2026-08-31" },
  ]);
});

test("Serebii: shared codes only, never the single-use ones above them", () => {
  const block = (h: string, dates: string, code: string) => `<tr><td class="fooleft" colspan="2"><h2>${h}</h2></td></tr><td><b>Global:</b> ${dates}<br /><p>It is obtained with the code <b>${code}</b></p></td>`;
  const html = block("CoroCoro - Lucario", "May 1st - May 31st 2026", "S1NGLEUSE1") + `<h2><a name="shared"></a>Shared</h2>` +
    block("Gyarados", "May 24th 2026 - May 31st 2026", "DRAG0NDANCEPTC26 ") + `<tr><td class="fooleft"><h2>Login gift</h2></td></tr><td>No code</td>`;
  assert.deepEqual(parseSerebii(html), [{ code: "DRAG0NDANCEPTC26", reward: "Gyarados", over: false, start: "2026-05-24", end: "2026-05-31" }]);
  assert.deepEqual(parseSerebii("<h2>A new page</h2>"), []);
});

test("a code needs two pages, and the earlier end wins", () => {
  const got = mergeCodes([], [[saw("TW0PAGES1", { end: "2026-09-05" }), saw("0NEPAGE11")], [saw("TW0PAGES1", { end: "2026-09-01" })]], NOW);
  assert.deepEqual(got, [{ code: "TW0PAGES1", reward: "100 Quick Coupons", start: null, end: "2026-09-01" }]);
  // Twice on one page is still one page.
  assert.deepEqual(mergeCodes([], [[saw("0NEPAGE11"), saw("0NEPAGE11")], []], NOW), []);
});

test("a date with a year beats one without", () => {
  const got = mergeCodes([], [[saw("NA1CCHAMP", { end: "--06-14" })], [saw("NA1CCHAMP", { end: "2026-06-15" })]], NOW);
  assert.equal(got[0].end, "2026-06-15");
  // Next year the page still says "June 14": the published day stays.
  const later = mergeCodes(got, [[saw("NA1CCHAMP", { end: "--06-14" })], [saw("NA1CCHAMP", { end: "--06-14" })]], new Date("2027-12-01T00:00:00Z"));
  assert.equal(later[0].end, "2026-06-15");
});

test("a published code stays for good, and a longer run is taken over", () => {
  const old = [had("CHAMP10N")];
  assert.deepEqual(mergeCodes(old, [[], []], NOW), old);
  assert.deepEqual(mergeCodes(old, [[saw("CHAMP10N", { end: "2027-01-31" })], []], NOW), old); // one page alone changes nothing
  const longer = mergeCodes(old, [[saw("CHAMP10N", { end: "2027-01-31" })], [saw("CHAMP10N", { end: "2027-01-31" })]], NOW);
  assert.equal(longer[0].end, "2027-01-31");
  assert.equal(longer[0].reward, "Machamp"); // its wording does not flip with the pages
});

test("without an end date a page's expired list decides", () => {
  assert.equal(mergeCodes([], [[saw("N0ENDDATE")], [saw("N0ENDDATE")]], NOW)[0].over, undefined);
  assert.equal(mergeCodes([], [[saw("N0ENDDATE", { over: true })], [saw("N0ENDDATE")]], NOW)[0].over, true);
});

test("a page's wording can't bring markup, links or long text into the app", () => {
  const got = mergeCodes([], [[saw("TW0PAGES1", { reward: `<b>Gift</b> https://x.example/${"a".repeat(200)}` })], [saw("TW0PAGES1")]], NOW);
  assert.ok(got[0].reward.length <= 80 && !/[<>/]/.test(got[0].reward));
});

test("problems stop the file", () => {
  const file = (codes: GiftCode[]) => ({ schema: 1 as const, version: 1, generatedAt: "", sources: [], codes });
  assert.deepEqual(codeProblems(file([had("CHAMP10N")]), null), []);
  assert.deepEqual(codeProblems(file([had("CHAMP10N")]), file([had("G0NE12345")])), ["G0NE12345 went missing"]);
  assert.equal(codeProblems(file([]), null).length, 1);
  assert.equal(codeProblems(file([had("CHAMP10N", { end: "2026-01-01" })]), null).length, 1);
});

test("a page that fails or changed is a warning, the others still count", async () => {
  const page = (name: string): Page => ({ name, url: name, parse: parseTables });
  const r = await readPages(async (u) => { if (u === "down") throw new Error("HTTP 503"); return u === "changed" ? "<p>new look</p>" : TABLES; }, ["ok", "down", "changed"].map(page));
  assert.equal(r.seen.length, 1);
  assert.deepEqual(r.warnings, ["down: HTTP 503", "changed: no codes found, has the page changed?"]);
});
