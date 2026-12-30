import { readFileSync, existsSync } from "node:fs";
import { nextDataVersion } from "../version.ts";
import { codeProblems, mergeCodes, PAGES, readPages, type CodeFile } from "./codes.ts";
import { fetchText, httpGet, sleep } from "./http.ts";
import { publishMeta, repoPath } from "./validate-meta.ts";

/** `npm run build-codes`. STRICT=true (the daily run) ends red when a page could not be read; hourly runs only warn. */
const plainClient: typeof fetch = (url, init) => fetch(url, { ...init, headers: { "User-Agent": "Mozilla/5.0 (compatible; codes-check/1.0)" } });
const { seen, warnings } = await readPages((url) => fetchText(url, (u) => httpGet(u, sleep, plainClient)));
for (const w of warnings) console.log(`::warning::${w}`);
if (warnings.length && process.env.STRICT === "true") process.exitCode = 1;

if (seen.length < 2) console.log(`Only ${seen.length} page(s) readable: the published list stays.`);
else {
  const now = new Date();
  const path = repoPath("data/codes.json");
  const old: CodeFile | null = existsSync(path) ? JSON.parse(readFileSync(path, "utf8")) : null;
  await publishMeta<CodeFile>("codes.json", async (oldVersion) => ({
    schema: 1,
    version: nextDataVersion(oldVersion, now),
    generatedAt: now.toISOString(),
    sources: PAGES.map(({ name, url }) => ({ name, url })),
    codes: mergeCodes(old?.codes ?? [], seen, now),
  }), codeProblems);
}
