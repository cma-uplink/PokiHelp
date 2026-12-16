import { execFileSync, execSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

export const SHOWDOWN_DIR = fileURLToPath(new URL("../.cache/pokemon-showdown/", import.meta.url));
const REPO = "https://github.com/smogon/pokemon-showdown.git";

/** Shallow-fetches Showdown at `sha`, builds it once, and returns its Dex. */
export function ensureShowdown(sha: string): any {
  const stamp = join(SHOWDOWN_DIR, ".pokihelp-built");
  const built = existsSync(stamp) && readFileSync(stamp, "utf8").trim() === sha;
  if (!built) {
    mkdirSync(SHOWDOWN_DIR, { recursive: true });
    const run = (cmd: string) => execSync(cmd, { cwd: SHOWDOWN_DIR, stdio: "inherit" });
    if (!existsSync(join(SHOWDOWN_DIR, ".git"))) { run("git init -q"); run(`git remote add origin ${REPO}`); }
    run(`git fetch -q --depth 1 origin ${sha}`);
    run("git checkout -q --force FETCH_HEAD");
    run("npm ci --ignore-scripts --no-audit --no-fund");
    run("node build");
    writeFileSync(stamp, sha);
  }
  const require = createRequire(join(SHOWDOWN_DIR, "package.json"));
  return require("./dist/sim/index.js").Dex;
}

/** UTC day Showdown added the format [name], searching its history from [since] (YYYY-MM-DD) up to [sha]; null when not found. */
export function formatAddedOn(sha: string, name: string, since: string): string | null {
  const git = (...args: string[]) => execFileSync("git", args, { cwd: SHOWDOWN_DIR, encoding: "utf8" });
  git("fetch", "-q", "--filter=blob:none", `--shallow-since=${since}`, "origin", sha);
  const added = git("log", "--reverse", "--format=%cI", `-S"${name}"`, sha, "--", "config/formats.ts").split("\n")[0].trim();
  return added ? new Date(added).toISOString().slice(0, 10) : null;
}
