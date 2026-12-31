import { execFileSync } from "node:child_process";
import { appendFileSync, readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { isDeepStrictEqual } from "node:util";
import type { RegulationFile } from "./types.ts";
import { repoPath } from "./validate-meta.ts";

/** Whether the newest regulation is another one, or allows other Pokémon or items, than in [old]. */
export function regulationMoved(old: RegulationFile, now: RegulationFile): boolean {
  const [a, b] = [old.regulations.at(-1), now.regulations.at(-1)];
  return a?.id !== b?.id || !isDeepStrictEqual(a?.legal, b?.legal);
}

/** `npm run regulation-moved`: compares the freshly built file with the committed one and tells the workflow ("moved=true"). */
if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const old = JSON.parse(execFileSync("git", ["show", "HEAD:data/regulations.json"], { encoding: "utf8", maxBuffer: 1 << 26 }));
  const moved = regulationMoved(old, JSON.parse(readFileSync(repoPath("data/regulations.json"), "utf8")));
  console.log(moved ? "The regulation changed." : "Same regulation as before.");
  if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `moved=${moved}\n`);
}
