import { execSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const CACHE = fileURLToPath(new URL("../.cache/pokemon-showdown/", import.meta.url));
const REPO = "https://github.com/smogon/pokemon-showdown.git";

/** Shallow-fetches Showdown at `sha`, builds it once, and returns its Dex. */
export function ensureShowdown(sha: string): any {
  const stamp = join(CACHE, ".pokihelp-built");
  const built = existsSync(stamp) && readFileSync(stamp, "utf8").trim() === sha;
  if (!built) {
    mkdirSync(CACHE, { recursive: true });
    const run = (cmd: string) => execSync(cmd, { cwd: CACHE, stdio: "inherit" });
    if (!existsSync(join(CACHE, ".git"))) { run("git init -q"); run(`git remote add origin ${REPO}`); }
    run(`git fetch -q --depth 1 origin ${sha}`);
    run("git checkout -q --force FETCH_HEAD");
    run("npm ci --ignore-scripts --no-audit --no-fund");
    run("node build");
    writeFileSync(stamp, sha);
  }
  const require = createRequire(join(CACHE, "package.json"));
  return require("./dist/sim/index.js").Dex;
}
