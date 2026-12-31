# PokiHelp v1 Foundation Implementation Plan (Part 1 of 2)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build everything in PokiHelp v1 that does not depend on the visual design. That covers the data pipeline, the CI workflows, the Android project, the domain logic and the data layer. The result is an installable APK that loads the real Champions data and updates it from GitHub.

**Architecture:** A TypeScript pipeline loads Pokémon Showdown's `champions` mod through Showdown's own `Dex`. It writes one validated JSON file, both to `data/` and into the app's assets. The Android app (Kotlin, Jetpack Compose, single module) parses that JSON into immutable models. Pure domain functions compute stats, matchups, coverage and search. `DataRepository` picks the newest valid data and silently downloads updates.

**Tech Stack:**
- Pipeline: Node 26, tsx 4.23, ajv 8.20, `node:test`.
- Android: Gradle 9.9.4, AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, Compose BOM 2026.12.00, kotlinx.serialization 1.13.0, coroutines 1.11.0, OkHttp 5.5.1, Coil 3.7.0, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-v1-design.md`

**Part 2** (the UI screens, theme and components, plus the favorites and settings stores they need) gets its own plan. It is written after the user's Claude Design exports land in `docs/design/`, per spec section 7.

## Global Constraints

- Native Android: Kotlin + Jetpack Compose + Material 3. Single Gradle module `:app`, with packages `data`, `domain`, `ui`.
- Package and application ID: `app.pokihelp`. minSdk 26, targetSdk = compileSdk.
- No database, no DI framework. Wiring goes in one `AppContainer` class.
- All Showdown parsing happens in `data-pipeline/`. The app reads only `champions.json`.
- Sprites are never bundled. URLs are built at runtime from `spriteId`, and the base URL is one constant.
- Stat formula (level 50): HP = base + SP + 75. Other stats = floor((base + SP + 20) × nature), where nature is 1.1, 1.0 or 0.9.
- Max 32 SP per stat. The total cap comes from Showdown's ruleset (`rules.maxSpTotal`) and is never hard-coded in the app.
- Data URL: `https://raw.githubusercontent.com/cma-uplink/PokiHelp/main/data/champions.json`. Confirm the GitHub owner with the user in Task 4.
- Update check at most every 6 hours, unless forced.
- `schemaVersion` = 1. `dataVersion` is a Long, `YYYYMMDD * 10 + n`, and strictly increasing.
- Disclaimer text: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."
- Code comments, commits and docs are written in normal English.
- Shell: Git Bash on Windows. `JAVA_HOME=C:\Java\jdk-17` (the `java` on PATH is 1.8, so always rely on `JAVA_HOME`). `ANDROID_HOME=C:\Android\Sdk`.

**Spec amendment (made in Task 1):** spec 5.2 says `accuracy` is "a number, or `true` for moves that cannot miss". This plan uses `null` for can't-miss moves instead, so Kotlin can model it as `Int?` without a custom serializer. Task 1 updates the spec line.

## File Map

```
data-pipeline/
  package.json             scripts: build-data, test
  showdown-version.txt     pinned Showdown commit SHA
  upcoming-extra.json      hand-maintained upcoming species ([] initially)
  schema.json              JSON Schema for champions.json
  src/types.ts             TypeScript types for the output schema
  src/validate.ts          validate(data, opts) -> string[] problems
  src/showdown.ts          ensureShowdown(sha) -> Dex (clone + build + require)
  src/extract.ts           extract(dex, extra) -> GameDataBody (pure mapping)
  src/version.ts           nextDataVersion(old, today), sameContent(a, b)
  src/build.ts             entry: fetch, extract, validate, write
  test/validate.test.ts
  test/version.test.ts
data/champions.json        generated
app/src/main/assets/champions.json   generated copy (bundled in APK)
.github/workflows/data.yml
.github/workflows/app.yml
settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml, gradlew*, gradle/wrapper/*
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/java/app/pokihelp/
  PokiHelpApp.kt           Application; owns AppContainer
  MainActivity.kt          temporary status screen (replaced in Part 2)
  AppContainer.kt          manual wiring
  data/GameData.kt         @Serializable models + GameJson
  data/GameDataValidator.kt
  data/DataRepository.kt   load / checkForUpdate
  data/OkHttpFetcher.kt
  domain/Types.kt          ALL_TYPES
  domain/Stats.kt          Stat, Nature, statsAt50
  domain/Matchups.kt       multiplier, defensive, groups, coverage
  domain/Search.kt         normalize, search
  domain/DexQuery.kt       DexFilter, DexSort, dexList
  domain/Sprites.kt        sprite URL builders
app/src/test/java/app/pokihelp/
  RealData.kt              loads assets/champions.json for tests
  TestData.kt              tiny hand-built GameData
  domain/StatsTest.kt, MatchupsTest.kt, SearchTest.kt, DexQueryTest.kt, SpritesTest.kt
  data/GameDataTest.kt, GameDataValidatorTest.kt, DataRepositoryTest.kt
LICENSE
```

---

### Task 1: Pipeline validator

**Files:**
- Create: `data-pipeline/package.json` (via npm), `data-pipeline/schema.json`, `data-pipeline/src/types.ts`, `data-pipeline/src/validate.ts`, `data-pipeline/test/validate.test.ts`
- Modify: `docs/superpowers/specs/2026-12-13-pokihelp-v1-design.md` (accuracy line), `.gitignore`

**Interfaces:**
- Produces: `validate(data: unknown, opts?: { minLegal?: number; maxLegal?: number; requiredUpcoming?: string[] }): string[]` returns problems (an empty array means valid). Types `GameData`, `GameDataBody`, `Species`, `Move`, `Ability`, `Item`, `Rules`, `Stats` in `src/types.ts`.

- [ ] **Step 1: Initialize the package**

```bash
mkdir -p "/c/Claude Projects/PokiHelp/data-pipeline" && cd "/c/Claude Projects/PokiHelp/data-pipeline"
npm init -y >/dev/null
npm install ajv@8.20.0
npm install -D tsx@4.23.16 @types/node
npm pkg set type=module scripts.build-data="tsx src/build.ts" scripts.test="tsx --test test/*.test.ts" private=true
printf 'node_modules/\ndata-pipeline/.cache/\n' >> ../.gitignore
```

- [ ] **Step 2: Write `src/types.ts`**

```ts
export interface Stats { hp: number; atk: number; def: number; spa: number; spd: number; spe: number }

export interface Species {
  id: string; num: number; name: string;
  types: string[];
  baseStats: Stats;
  abilities: { "0": string; "1": string | null; H: string | null };
  baseSpecies: string;
  forme: string | null;
  megaItem: string | null;
  status: "legal" | "upcoming";
  learnset: string[];
  spriteId: string;
}

export interface Move {
  id: string; name: string; type: string;
  category: "Physical" | "Special" | "Status";
  power: number; accuracy: number | null; pp: number; priority: number;
  target: string; desc: string;
}

export interface Ability { id: string; name: string; desc: string }
export interface Item { id: string; name: string; desc: string }
export interface Rules { level: number; maxSpPerStat: number; maxSpTotal: number }

export interface GameDataBody {
  schemaVersion: 1;
  regulation: string;
  rules: Rules;
  species: Species[];
  moves: Move[];
  abilities: Ability[];
  items: Item[];
  typeChart: Record<string, Record<string, number>>;
}

export interface GameData extends GameDataBody {
  dataVersion: number;
  generatedAt: string;
  showdownCommit: string;
}
```

- [ ] **Step 3: Write `schema.json`**

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "type": "object",
  "required": ["schemaVersion", "dataVersion", "generatedAt", "showdownCommit", "regulation", "rules", "species", "moves", "abilities", "items", "typeChart"],
  "properties": {
    "schemaVersion": { "const": 1 },
    "dataVersion": { "type": "integer", "minimum": 1 },
    "generatedAt": { "type": "string" },
    "showdownCommit": { "type": "string", "pattern": "^[0-9a-f]{40}$" },
    "regulation": { "type": "string", "minLength": 1 },
    "rules": {
      "type": "object",
      "required": ["level", "maxSpPerStat", "maxSpTotal"],
      "properties": {
        "level": { "const": 50 },
        "maxSpPerStat": { "type": "integer", "minimum": 1 },
        "maxSpTotal": { "type": "integer", "minimum": 1 }
      }
    },
    "species": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["id", "num", "name", "types", "baseStats", "abilities", "baseSpecies", "forme", "megaItem", "status", "learnset", "spriteId"],
        "properties": {
          "id": { "type": "string", "pattern": "^[a-z0-9]+$" },
          "num": { "type": "integer" },
          "name": { "type": "string" },
          "types": { "type": "array", "minItems": 1, "maxItems": 2, "items": { "type": "string" } },
          "baseStats": {
            "type": "object",
            "required": ["hp", "atk", "def", "spa", "spd", "spe"],
            "additionalProperties": { "type": "integer", "minimum": 1 }
          },
          "abilities": {
            "type": "object",
            "required": ["0", "1", "H"],
            "properties": {
              "0": { "type": "string" },
              "1": { "type": ["string", "null"] },
              "H": { "type": ["string", "null"] }
            }
          },
          "baseSpecies": { "type": "string" },
          "forme": { "type": ["string", "null"] },
          "megaItem": { "type": ["string", "null"] },
          "status": { "enum": ["legal", "upcoming"] },
          "learnset": { "type": "array", "items": { "type": "string" } },
          "spriteId": { "type": "string", "minLength": 1 }
        }
      }
    },
    "moves": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["id", "name", "type", "category", "power", "accuracy", "pp", "priority", "target", "desc"],
        "properties": {
          "category": { "enum": ["Physical", "Special", "Status"] },
          "power": { "type": "integer", "minimum": 0 },
          "accuracy": { "type": ["integer", "null"] },
          "pp": { "type": "integer", "minimum": 1 },
          "priority": { "type": "integer" }
        }
      }
    },
    "abilities": { "type": "array", "items": { "type": "object", "required": ["id", "name", "desc"] } },
    "items": { "type": "array", "items": { "type": "object", "required": ["id", "name", "desc"] } },
    "typeChart": {
      "type": "object",
      "additionalProperties": {
        "type": "object",
        "additionalProperties": { "enum": [0, 0.5, 2] }
      }
    }
  }
}
```

- [ ] **Step 4: Write the failing test `test/validate.test.ts`**

```ts
import { test } from "node:test";
import assert from "node:assert/strict";
import { validate } from "../src/validate.ts";
import type { GameData } from "../src/types.ts";

function sample(): GameData {
  return {
    schemaVersion: 1, dataVersion: 202612130, generatedAt: "2026-12-13T00:00:00Z",
    showdownCommit: "24c80eefdadc02bbcac1d3a3e69c9f89dad244f7",
    regulation: "Reg M-D",
    rules: { level: 50, maxSpPerStat: 32, maxSpTotal: 66 },
    species: [{
      id: "garchomp", num: 445, name: "Garchomp", types: ["Dragon", "Ground"],
      baseStats: { hp: 108, atk: 130, def: 95, spa: 80, spd: 85, spe: 102 },
      abilities: { "0": "sandveil", "1": null, H: "roughskin" },
      baseSpecies: "garchomp", forme: null, megaItem: null, status: "legal",
      learnset: ["earthquake"], spriteId: "garchomp",
    }],
    moves: [{ id: "earthquake", name: "Earthquake", type: "Ground", category: "Physical",
      power: 100, accuracy: 100, pp: 10, priority: 0, target: "allAdjacent", desc: "Hits adjacent Pokémon." }],
    abilities: [{ id: "sandveil", name: "Sand Veil", desc: "" }, { id: "roughskin", name: "Rough Skin", desc: "" }],
    items: [],
    typeChart: { Ice: { Dragon: 2, Ground: 2 } },
  };
}

const opts = { minLegal: 1, maxLegal: 10 };

test("valid sample has no problems", () => {
  assert.deepEqual(validate(sample(), opts), []);
});

test("schema violation is reported", () => {
  const d = sample() as any;
  d.rules.level = 100;
  assert.ok(validate(d, opts).some((p) => p.includes("/rules/level")));
});

test("unknown learnset move is reported", () => {
  const d = sample();
  d.species[0].learnset.push("fakemove");
  assert.ok(validate(d, opts).includes("garchomp: unknown move fakemove"));
});

test("unknown ability is reported", () => {
  const d = sample();
  d.species[0].abilities.H = "fakeability";
  assert.ok(validate(d, opts).includes("garchomp: unknown ability fakeability"));
});

test("unknown mega item is reported", () => {
  const d = sample();
  d.species[0].megaItem = "garchompite";
  assert.ok(validate(d, opts).includes("garchomp: unknown item garchompite"));
});

test("unknown type is reported", () => {
  const d = sample();
  d.species[0].types = ["Dragon", "Shadow"];
  assert.ok(validate(d, opts).includes("garchomp: unknown type Shadow"));
});

test("legal count out of range is reported", () => {
  assert.ok(validate(sample(), { minLegal: 2, maxLegal: 10 }).some((p) => p.startsWith("legal species count 1")));
});

test("missing required upcoming species is reported", () => {
  assert.ok(validate(sample(), { ...opts, requiredUpcoming: ["darkraimega"] }).includes("missing upcoming species darkraimega"));
});
```

- [ ] **Step 5: Run it to verify it fails**

Run: `cd "/c/Claude Projects/PokiHelp/data-pipeline" && npm test`
Expected: FAIL, cannot find module `../src/validate.ts`.

- [ ] **Step 6: Write `src/validate.ts`**

```ts
import { readFileSync } from "node:fs";
import AjvModule from "ajv";
import type { GameData } from "./types.ts";

const schema = JSON.parse(readFileSync(new URL("../schema.json", import.meta.url), "utf8"));
// ajv is CommonJS; under Node ESM the class may sit on .default.
const Ajv = ((AjvModule as any).default ?? AjvModule) as typeof AjvModule;
const checkSchema = new (Ajv as any)({ allErrors: true }).compile(schema);

export interface ValidateOptions { minLegal?: number; maxLegal?: number; requiredUpcoming?: string[] }

/** Returns a list of problems; an empty list means the data is publishable. */
export function validate(data: unknown, opts: ValidateOptions = {}): string[] {
  const { minLegal = 300, maxLegal = 500, requiredUpcoming = [] } = opts;
  if (!checkSchema(data)) {
    return (checkSchema.errors ?? []).map((e) => `schema ${e.instancePath || "/"} ${e.message}`);
  }
  const d = data as GameData;
  const problems: string[] = [];
  const types = new Set(Object.keys(d.typeChart));
  for (const row of Object.values(d.typeChart)) for (const t of Object.keys(row)) types.add(t);
  const moves = new Set(d.moves.map((m) => m.id));
  const abilities = new Set(d.abilities.map((a) => a.id));
  const items = new Set(d.items.map((i) => i.id));
  const ids = new Set(d.species.map((s) => s.id));

  for (const s of d.species) {
    for (const t of s.types) if (!types.has(t)) problems.push(`${s.id}: unknown type ${t}`);
    for (const m of s.learnset) if (!moves.has(m)) problems.push(`${s.id}: unknown move ${m}`);
    for (const a of [s.abilities["0"], s.abilities["1"], s.abilities.H]) {
      if (a !== null && !abilities.has(a)) problems.push(`${s.id}: unknown ability ${a}`);
    }
    if (s.megaItem !== null && !items.has(s.megaItem)) problems.push(`${s.id}: unknown item ${s.megaItem}`);
  }
  for (const m of d.moves) if (!types.has(m.type)) problems.push(`move ${m.id}: unknown type ${m.type}`);

  const legal = d.species.filter((s) => s.status === "legal").length;
  if (legal < minLegal || legal > maxLegal) problems.push(`legal species count ${legal} outside ${minLegal}-${maxLegal}`);
  for (const id of requiredUpcoming) if (!ids.has(id)) problems.push(`missing upcoming species ${id}`);
  return problems;
}
```

- [ ] **Step 7: Run tests to verify they pass**

Run: `npm test`
Expected: 8 tests pass.

- [ ] **Step 8: Amend the spec's accuracy line**

In `docs/superpowers/specs/2026-12-13-pokihelp-v1-design.md`, replace
`` - `accuracy` is a number, or `true` for moves that cannot miss. ``
with
`` - `accuracy` is a number, or `null` for moves that cannot miss. ``
In the sample JSON in section 5.2 nothing changes, because Earthquake has accuracy 100.

- [ ] **Step 9: Commit**

```bash
cd "/c/Claude Projects/PokiHelp"
git add .gitignore data-pipeline/package.json data-pipeline/package-lock.json data-pipeline/schema.json data-pipeline/src data-pipeline/test docs/superpowers/specs
git commit -m "Add data pipeline validator with JSON Schema and integrity checks"
```

---

### Task 2: Pipeline extraction and first data build

**Files:**
- Create: `data-pipeline/showdown-version.txt`, `data-pipeline/upcoming-extra.json`, `data-pipeline/src/version.ts`, `data-pipeline/src/showdown.ts`, `data-pipeline/src/extract.ts`, `data-pipeline/src/build.ts`, `data-pipeline/test/version.test.ts`
- Generated: `data/champions.json`, `app/src/main/assets/champions.json`

**Interfaces:**
- Consumes: `validate()` and the types from Task 1.
- Produces: `data/champions.json` (and its asset copy), matching spec 5.2 with the accuracy amendment. `nextDataVersion(old: number | null, today: Date): number`. `sameContent(a: GameDataBody, b: GameDataBody): boolean`.

- [ ] **Step 1: Write the failing test `test/version.test.ts`**

```ts
import { test } from "node:test";
import assert from "node:assert/strict";
import { nextDataVersion, sameContent } from "../src/version.ts";

const day = new Date("2026-12-13T12:00:00Z");

test("first version is date times ten", () => {
  assert.equal(nextDataVersion(null, day), 202612130);
});
test("older previous version yields today's base", () => {
  assert.equal(nextDataVersion(202612010, day), 202612130);
});
test("second publish on the same day increments", () => {
  assert.equal(nextDataVersion(202612130, day), 202612131);
});
test("sameContent ignores nothing in the body and compares deeply", () => {
  const a: any = { schemaVersion: 1, regulation: "Reg M-D", rules: {}, species: [], moves: [], abilities: [], items: [], typeChart: {} };
  assert.equal(sameContent(a, structuredClone(a)), true);
  assert.equal(sameContent(a, { ...a, regulation: "Reg M-E" }), false);
});
```

- [ ] **Step 2: Run it to verify it fails**

Run: `npm test`
Expected: FAIL, cannot find module `../src/version.ts`.

- [ ] **Step 3: Write `src/version.ts`**

```ts
import { isDeepStrictEqual } from "node:util";
import type { GameDataBody } from "./types.ts";

/** Date-based version YYYYMMDD*10 + n that always exceeds the previous one. */
export function nextDataVersion(old: number | null, today: Date): number {
  const ymd = today.getUTCFullYear() * 10000 + (today.getUTCMonth() + 1) * 100 + today.getUTCDate();
  const base = ymd * 10;
  return old !== null && old >= base ? old + 1 : base;
}

export function sameContent(a: GameDataBody, b: GameDataBody): boolean {
  return isDeepStrictEqual(a, b);
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `npm test`
Expected: all tests pass (8 validate + 4 version).

- [ ] **Step 5: Pin Showdown and create the extra-upcoming file**

```bash
cd "/c/Claude Projects/PokiHelp/data-pipeline"
curl -s https://api.github.com/repos/smogon/pokemon-showdown/commits/master | grep -m1 '"sha"' | cut -d'"' -f4 > showdown-version.txt
cat showdown-version.txt   # expect a 40-char hex SHA
echo '[]' > upcoming-extra.json
```

- [ ] **Step 6: Write `src/showdown.ts`**

```ts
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
    run("npm ci --no-audit --no-fund");
    run("node build");
    writeFileSync(stamp, sha);
  }
  const require = createRequire(join(CACHE, "package.json"));
  return require("./dist/sim/index.js").Dex;
}
```

- [ ] **Step 7: Write `src/extract.ts`**

```ts
import type { Ability, GameDataBody, Item, Move, Species } from "./types.ts";

const toID = (s: string) => s.toLowerCase().replace(/[^a-z0-9]+/g, "");
// Showdown damageTaken codes: 0 neutral, 1 weak (x2), 2 resist (x0.5), 3 immune (x0).
const CODE_TO_MULT: Record<number, number> = { 1: 2, 2: 0.5, 3: 0 };
// Max SP per stat, from Showdown sim/team-validator.ts ("more than 32 Stat Points").
const MAX_SP_PER_STAT = 32;

export function extract(dex: any, extraUpcoming: Species[]): GameDataBody {
  const mod = dex.mod("champions");

  const types: string[] = mod.types.all()
    .filter((t: any) => !t.isNonstandard && t.name !== "Stellar")
    .map((t: any) => t.name);
  const typeChart: Record<string, Record<string, number>> = {};
  for (const att of types) {
    for (const def of types) {
      const code = mod.types.get(def).damageTaken[att];
      const mult = CODE_TO_MULT[code];
      if (mult !== undefined) (typeChart[att] ??= {})[def] = mult;
    }
  }

  const moves: Move[] = mod.moves.all()
    .filter((m: any) => !m.isNonstandard && !m.isZ && !m.isMax)
    .map((m: any) => ({
      id: m.id, name: m.name, type: m.type, category: m.category,
      power: m.basePower, accuracy: m.accuracy === true ? null : m.accuracy,
      pp: m.pp, priority: m.priority, target: m.target, desc: m.shortDesc || m.desc || "",
    }));
  const legalMoves = new Set(moves.map((m) => m.id));

  const abilities: Ability[] = mod.abilities.all()
    .filter((a: any) => !a.isNonstandard && a.id !== "noability")
    .map((a: any) => ({ id: a.id, name: a.name, desc: a.shortDesc || a.desc || "" }));

  const items: Item[] = mod.items.all()
    .filter((i: any) => !i.isNonstandard)
    .map((i: any) => ({ id: i.id, name: i.name, desc: i.shortDesc || i.desc || "" }));

  const learnsetOf = (s: any): string[] => {
    const out = new Set<string>();
    const addFrom = (id: string | undefined) => {
      const ls = id ? mod.data.Learnsets[id]?.learnset : undefined;
      if (ls) for (const m of Object.keys(ls)) out.add(m);
      return Boolean(ls);
    };
    // Forms without their own learnset (Megas, battle-only forms) use the base form's.
    addFrom(s.id) || addFrom(s.changesFrom && toID(s.changesFrom)) || addFrom(toID(s.baseSpecies));
    for (let p = s.prevo; p; p = mod.species.get(p).prevo) addFrom(toID(p));
    return [...out].filter((m) => legalMoves.has(m)).sort();
  };

  const toSpecies = (s: any, status: "legal" | "upcoming"): Species => ({
    id: s.id, num: s.num, name: s.name, types: [...s.types],
    baseStats: { ...s.baseStats },
    abilities: {
      "0": toID(s.abilities["0"]),
      "1": s.abilities["1"] ? toID(s.abilities["1"]) : null,
      H: s.abilities.H ? toID(s.abilities.H) : null,
    },
    baseSpecies: toID(s.baseSpecies), forme: s.forme || null,
    megaItem: s.requiredItem && s.isMega ? toID(s.requiredItem) : null,
    status, learnset: learnsetOf(s), spriteId: s.spriteid,
  });

  const all = mod.species.all();
  const species: Species[] = [
    ...all.filter((s: any) => !s.isNonstandard && s.tier !== "Illegal").map((s: any) => toSpecies(s, "legal")),
    ...all.filter((s: any) => s.isNonstandard === "Future").map((s: any) => toSpecies(s, "upcoming")),
  ];
  const known = new Set(species.map((s) => s.id));
  for (const e of extraUpcoming) if (!known.has(e.id)) species.push({ ...e, status: "upcoming" });
  species.sort((a, b) => a.num - b.num || a.id.localeCompare(b.id));

  const format = dex.formats.all()
    .filter((f: any) => f.mod === "champions" && f.gameType === "doubles" && /VGC/i.test(f.name) && /Reg/i.test(f.name))
    .pop();
  if (!format) throw new Error("No Champions VGC format found in Showdown formats");
  const regulation = format.name.match(/Reg(?:ulation)?\s*[A-Z](?:-[A-Z])?/i)?.[0] ?? format.name;
  const maxSpTotal = dex.formats.getRuleTable(format).evLimit;
  if (typeof maxSpTotal !== "number") throw new Error(`No SP limit on format ${format.name}`);

  return {
    schemaVersion: 1, regulation,
    rules: { level: 50, maxSpPerStat: MAX_SP_PER_STAT, maxSpTotal },
    species, moves, abilities, items, typeChart,
  };
}
```

- [ ] **Step 8: Write `src/build.ts`**

```ts
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { ensureShowdown } from "./showdown.ts";
import { extract } from "./extract.ts";
import { validate } from "./validate.ts";
import { nextDataVersion, sameContent } from "./version.ts";
import type { GameData, GameDataBody } from "./types.ts";

const root = new URL("../../", import.meta.url);
const path = (p: string) => fileURLToPath(new URL(p, root));
const OUT = path("data/champions.json");
const ASSET = path("app/src/main/assets/champions.json");

const sha = readFileSync(path("data-pipeline/showdown-version.txt"), "utf8").trim();
const extra = JSON.parse(readFileSync(path("data-pipeline/upcoming-extra.json"), "utf8"));

const body = extract(ensureShowdown(sha), extra);
const old: GameData | null = existsSync(OUT) ? JSON.parse(readFileSync(OUT, "utf8")) : null;

if (old && old.showdownCommit === sha) {
  const { dataVersion, generatedAt, showdownCommit, ...oldBody } = old;
  if (sameContent(oldBody as GameDataBody, body)) {
    console.log(`Unchanged (dataVersion ${old.dataVersion}). Nothing written.`);
    process.exit(0);
  }
}

const data: GameData = {
  ...body,
  dataVersion: nextDataVersion(old?.dataVersion ?? null, new Date()),
  generatedAt: new Date().toISOString(),
  showdownCommit: sha,
};
const requiredUpcoming = body.species.filter((s) => s.status === "upcoming").map((s) => s.id);
const problems = validate(data, { requiredUpcoming });
if (problems.length) {
  console.error(`Validation failed (${problems.length}):\n` + problems.slice(0, 50).join("\n"));
  process.exit(1);
}

const json = JSON.stringify(data);
for (const file of [OUT, ASSET]) { mkdirSync(dirname(file), { recursive: true }); writeFileSync(file, json); }
const legal = data.species.filter((s) => s.status === "legal").length;
console.log(`Wrote dataVersion ${data.dataVersion}: ${legal} legal, ${requiredUpcoming.length} upcoming, ` +
  `${data.moves.length} moves, ${data.abilities.length} abilities, ${data.items.length} items, ` +
  `${data.regulation}, maxSpTotal ${data.rules.maxSpTotal}, ${(json.length / 1024).toFixed(0)} KB`);
```

- [ ] **Step 9: Run the build**

Run: `cd "/c/Claude Projects/PokiHelp/data-pipeline" && npm run build-data`
The first run clones and builds Showdown, which takes a few minutes.
Expected: a final line like `Wrote dataVersion 2026121X0: ~371 legal, 5 upcoming, ... Reg M-D, maxSpTotal 66, ... KB`.

If it fails, fix `extract.ts` against the real Showdown objects. Inspect them with:
`node -e "const {Dex}=require('./.cache/pokemon-showdown/dist/sim');const d=Dex.mod('champions');console.log(d.species.get('garchompmega'), Dex.formats.all().filter(f=>f.mod==='champions').map(f=>f.name))"`
Keep the output contract unchanged. If `maxSpTotal` is not 66, update spec section 12 with the real value.

- [ ] **Step 10: Spot-check the output**

```bash
cd "/c/Claude Projects/PokiHelp"
node -e "const d=require('./data/champions.json');const g=d.species.find(s=>s.id==='garchomp');console.log(g.types,g.baseStats,g.abilities,g.learnset.length);console.log(d.species.filter(s=>s.status==='upcoming').map(s=>s.id));console.log(Object.keys(d.typeChart).length, d.typeChart.Ice.Dragon, d.typeChart.Electric.Ground)"
```
Expected:
- `[ 'Dragon', 'Ground' ]`
- `{ hp: 108, atk: 130, def: 95, spa: 80, spd: 85, spe: 102 }`
- `{ '0': 'sandveil', '1': null, H: 'roughskin' }`
- a learnset count above 50
- the 5 Future Megas
- `18 2 0`

- [ ] **Step 11: Commit**

```bash
git add data-pipeline/showdown-version.txt data-pipeline/upcoming-extra.json data-pipeline/src data-pipeline/test data/champions.json app/src/main/assets/champions.json
git commit -m "Extract Champions data from Showdown and generate champions.json"
```

---

### Task 3: Data refresh workflow

**Files:**
- Create: `.github/workflows/data.yml`

**Interfaces:**
- Consumes: `npm test` and `npm run build-data` from Tasks 1–2.
- Produces: weekly and manual job that commits regenerated data. Pass input `bump: true` to also re-pin Showdown to the latest master.

- [ ] **Step 1: Write `.github/workflows/data.yml`**

```yaml
name: Refresh data
on:
  workflow_dispatch:
    inputs:
      bump:
        description: "Re-pin Showdown to latest master first"
        type: boolean
        default: true
  schedule:
    - cron: "0 6 * * 1"
permissions:
  contents: write
jobs:
  refresh:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: data-pipeline
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: 22
      - run: npm ci
      - run: npm test
      - name: Re-pin Showdown
        if: github.event_name == 'schedule' || inputs.bump
        run: git ls-remote https://github.com/smogon/pokemon-showdown.git refs/heads/master | cut -f1 > showdown-version.txt
      - run: npm run build-data
      - name: Commit if changed
        run: |
          cd ..
          if [ -n "$(git status --porcelain data app/src/main/assets data-pipeline/showdown-version.txt)" ]; then
            git config user.name "github-actions[bot]"
            git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
            git add data app/src/main/assets data-pipeline/showdown-version.txt
            git commit -m "Refresh Champions data"
            git push
          else
            echo "No data changes."
          fi
```

- [ ] **Step 2: Lint the YAML locally**

Run: `node -e "require('fs').readFileSync('.github/workflows/data.yml','utf8').split('\n').forEach((l,i)=>{if(/\t/.test(l))throw new Error('tab on line '+(i+1))})" && echo ok`
Expected: `ok`. The real verification happens on the first GitHub run in Task 4.

- [ ] **Step 3: Commit**

```bash
git add .github/workflows/data.yml
git commit -m "Add weekly data refresh workflow"
```

---

### Task 4: Android project skeleton, CI, and GitHub repository

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradlew`, `gradlew.bat`, `gradle/wrapper/*`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/app/pokihelp/MainActivity.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/java/app/pokihelp/SmokeTest.kt`, `.github/workflows/app.yml`, `LICENSE`

**Interfaces:**
- Produces: `./gradlew testDebugUnitTest assembleDebug` succeeds. `BuildConfig.DATA_URL: String`. CI artifact `app-debug.apk`.

- [ ] **Step 1: Generate the Gradle wrapper**

```bash
S="<scratchpad-dir>"
curl -sL -o "$S/gradle.zip" https://services.gradle.org/distributions/gradle-9.9.4-bin.zip
unzip -q -o "$S/gradle.zip" -d "$S/gradle"
cd "/c/Claude Projects/PokiHelp"
printf 'rootProject.name = "PokiHelp"\n' > settings.gradle.kts
JAVA_HOME="C:/Java/jdk-17" "$S/gradle/gradle-9.9.4/bin/gradle" wrapper --gradle-version 9.9.4 --distribution-type bin
ls gradlew gradlew.bat gradle/wrapper/gradle-wrapper.jar gradle/wrapper/gradle-wrapper.properties
```
Expected: all four files are listed.

- [ ] **Step 2: Write `gradle/libs.versions.toml`**

```toml
[versions]
agp = "9.5.3"
kotlin = "2.5.0"
composeBom = "2026.12.00"
activityCompose = "1.13.0"
lifecycle = "2.11.1"
navigation = "2.10.2"
serialization = "1.13.0"
coroutines = "1.11.0"
okhttp = "5.5.1"
coil = "3.7.0"
datastore = "1.3.0"
junit = "4.13.2"
androidxJunit = "1.3.0"

[libraries]
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
compose-material3 = { group = "androidx.compose.material3", name = "material3" }
compose-ui = { group = "androidx.compose.ui", name = "ui" }
compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }
compose-ui-test-junit4 = { group = "androidx.compose.ui", name = "ui-test-junit4" }
activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigation" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "serialization" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
coil-compose = { group = "io.coil-kt.coil3", name = "coil-compose", version.ref = "coil" }
coil-network-okhttp = { group = "io.coil-kt.coil3", name = "coil-network-okhttp", version.ref = "coil" }
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxJunit" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

- [ ] **Step 3: Write the root Gradle files**

`settings.gradle.kts`:
```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "PokiHelp"
include(":app")
```

`build.gradle.kts`:
```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
```

`gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
```

- [ ] **Step 4: Write `app/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.pokihelp"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.pokihelp"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String", "DATA_URL",
            "\"https://raw.githubusercontent.com/cma-uplink/PokiHelp/main/data/champions.json\""
        )
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.datastore.preferences)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
}
```

`app/proguard-rules.pro`:
```
# kotlinx.serialization keeps generated serializers via its bundled rules; nothing extra needed yet.
```

- [ ] **Step 5: Write the manifest, strings, a minimal activity, and a smoke test**

`app/src/main/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <application
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`app/src/main/res/values/strings.xml`:
```xml
<resources>
    <string name="app_name">PokiHelp</string>
</resources>
```

`app/src/main/java/app/pokihelp/MainActivity.kt`:
```kotlin
package app.pokihelp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Text("PokiHelp") } }
    }
}
```

`app/src/test/java/app/pokihelp/SmokeTest.kt`:
```kotlin
package app.pokihelp

import org.junit.Assert.assertTrue
import org.junit.Test

class SmokeTest {
    @Test fun dataUrlPointsAtRawGithub() {
        assertTrue(BuildConfig.DATA_URL.startsWith("https://raw.githubusercontent.com/"))
    }
}
```

- [ ] **Step 6: Build and test locally**

Run: `cd "/c/Claude Projects/PokiHelp" && JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest assembleDebug`
Expected: `BUILD SUCCESSFUL`, and `app/build/outputs/apk/debug/app-debug.apk` exists.

If AGP rejects `compileSdk = 37`, set `compileSdk` and `targetSdk` to the value its error message names. Platforms `android-36` and `android-37.0` are installed. If AGP 9.5.3 changes a DSL name used above, apply the replacement its error message gives.

- [ ] **Step 7: Write `.github/workflows/app.yml`**

```yaml
name: App CI
on:
  push:
  pull_request:
jobs:
  pipeline-tests:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: data-pipeline
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: 22
      - run: npm ci
      - run: npm test
  android:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - uses: gradle/actions/setup-gradle@v4
      - run: ./gradlew testDebugUnitTest assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: app-debug.apk
          path: app/build/outputs/apk/debug/app-debug.apk
```

- [ ] **Step 8: Add `LICENSE` (MIT)**

```
MIT License

Copyright (c) 2026 PokiHelp contributors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

Pokémon game data derived from Pokémon Showdown (MIT License,
Copyright (c) 2011-2026 Guangcong Luo and other contributors).
PokiHelp is not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company.
```

- [ ] **Step 9: Commit**

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties gradle gradlew gradlew.bat app/build.gradle.kts app/proguard-rules.pro app/src/main/AndroidManifest.xml app/src/main/res app/src/main/java app/src/test .github/workflows/app.yml LICENSE
git commit -m "Add Android project skeleton, app CI workflow and MIT license"
```

- [ ] **Step 10: Create the GitHub repository (needs user approval)**

STOP and ask the user, in its own paragraph: "Want me to create a public GitHub repository named PokiHelp under the cma-uplink account and push this code to it?" The repository must be public, because the app downloads data from its raw URL.

Only after a yes:
```bash
gh repo create cma-uplink/PokiHelp --public --source . --remote origin --push
gh run watch --exit-status $(gh run list --workflow app.yml --limit 1 --json databaseId -q '.[0].databaseId')
```
Expected: the App CI run passes. If the user picks a different owner or name, update `DATA_URL` in `app/build.gradle.kts` and the Global Constraints line, then commit.

---

### Task 5: Data models and JSON parsing

**Files:**
- Create: `app/src/main/java/app/pokihelp/data/GameData.kt`, `app/src/main/java/app/pokihelp/domain/Types.kt`, `app/src/test/java/app/pokihelp/RealData.kt`, `app/src/test/java/app/pokihelp/data/GameDataTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class GameData(schemaVersion: Int, dataVersion: Long, generatedAt: String, showdownCommit: String, regulation: String, rules: Rules, species: List<Species>, moves: List<Move>, abilities: List<Ability>, items: List<Item>, typeChart: Map<String, Map<String, Double>>)`, with lazy lookup maps `speciesById`, `movesById`, `abilitiesById`, `itemsById`.
  - `Rules(level: Int, maxSpPerStat: Int, maxSpTotal: Int)`.
  - `Stats(hp, atk, def, spa, spd, spe: Int)` with `total: Int` and `get(stat: Stat): Int`.
  - `Abilities(slot0: String, slot1: String?, hidden: String?)`.
  - `Species(id, num, name, types, baseStats: Stats, abilities: Abilities, baseSpecies, forme: String?, megaItem: String?, status: String, learnset: List<String>, spriteId)` with `isMega: Boolean` and `isUpcoming: Boolean`.
  - `Move(id, name, type, category, power: Int, accuracy: Int?, pp, priority, target, desc)`, `Ability(id, name, desc)`, `Item(id, name, desc)`.
  - `val GameJson: Json`. `fun parseGameData(text: String): GameData`.
  - `val ALL_TYPES: List<String>` (18 names).
  - `enum class Stat { HP, ATK, DEF, SPA, SPD, SPE }` is defined in `domain/Stats.kt` (Task 6). Task 5 creates that file with only the enum.

- [ ] **Step 1: Write `RealData.kt` (test helper)**

```kotlin
package app.pokihelp

import app.pokihelp.data.GameData
import app.pokihelp.data.parseGameData
import java.io.File

/** The real generated data, read from the app assets (Gradle runs unit tests from the module dir). */
object RealData {
    val text: String by lazy { File("src/main/assets/champions.json").readText() }
    val data: GameData by lazy { parseGameData(text) }
}
```

- [ ] **Step 2: Write the failing test `data/GameDataTest.kt`**

```kotlin
package app.pokihelp.data

import app.pokihelp.RealData
import app.pokihelp.domain.ALL_TYPES
import app.pokihelp.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDataTest {
    private val d = RealData.data

    @Test fun parsesHeader() {
        assertEquals(1, d.schemaVersion)
        assertEquals(50, d.rules.level)
        assertEquals(32, d.rules.maxSpPerStat)
        assertTrue(d.dataVersion > 0)
    }

    @Test fun parsesGarchomp() {
        val g = d.speciesById.getValue("garchomp")
        assertEquals(listOf("Dragon", "Ground"), g.types)
        assertEquals(600, g.baseStats.total)
        assertEquals(102, g.baseStats[Stat.SPE])
        assertEquals("sandveil", g.abilities.slot0)
        assertEquals("roughskin", g.abilities.hidden)
        assertTrue(g.learnset.contains("earthquake"))
        assertTrue(!g.isMega && !g.isUpcoming)
    }

    @Test fun megasAndUpcomingAreFlagged() {
        assertTrue(d.species.any { it.isMega })
        assertTrue(d.speciesById.getValue("darkraimega").isUpcoming)
    }

    @Test fun cannotMissMovesHaveNullAccuracy() {
        assertNull(d.movesById.getValue("aerialace").accuracy)
        assertEquals(100, d.movesById.getValue("earthquake").accuracy)
    }

    @Test fun typeChartCoversAllTypes() {
        assertEquals(ALL_TYPES.toSet(), d.typeChart.keys)
    }
}
```

- [ ] **Step 3: Run it to verify it fails**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.data.GameDataTest"`
Expected: compilation FAILS with unresolved references `parseGameData`, `ALL_TYPES` and `Stat`.

- [ ] **Step 4: Write `domain/Types.kt`**

```kotlin
package app.pokihelp.domain

val ALL_TYPES: List<String> = listOf(
    "Normal", "Fire", "Water", "Electric", "Grass", "Ice", "Fighting", "Poison", "Ground",
    "Flying", "Psychic", "Bug", "Rock", "Ghost", "Dragon", "Dark", "Steel", "Fairy",
)
```

- [ ] **Step 5: Write `domain/Stats.kt` (enum only for now)**

```kotlin
package app.pokihelp.domain

enum class Stat { HP, ATK, DEF, SPA, SPD, SPE }
```

- [ ] **Step 6: Write `data/GameData.kt`**

```kotlin
package app.pokihelp.data

import app.pokihelp.domain.Stat
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

val GameJson = Json { ignoreUnknownKeys = true }

fun parseGameData(text: String): GameData = GameJson.decodeFromString(GameData.serializer(), text)

@Serializable
data class GameData(
    val schemaVersion: Int,
    val dataVersion: Long,
    val generatedAt: String,
    val showdownCommit: String,
    val regulation: String,
    val rules: Rules,
    val species: List<Species>,
    val moves: List<Move>,
    val abilities: List<Ability>,
    val items: List<Item>,
    val typeChart: Map<String, Map<String, Double>>,
) {
    @Transient val speciesById: Map<String, Species> = species.associateBy { it.id }
    @Transient val movesById: Map<String, Move> = moves.associateBy { it.id }
    @Transient val abilitiesById: Map<String, Ability> = abilities.associateBy { it.id }
    @Transient val itemsById: Map<String, Item> = items.associateBy { it.id }
}

@Serializable
data class Rules(val level: Int, val maxSpPerStat: Int, val maxSpTotal: Int)

@Serializable
data class Stats(val hp: Int, val atk: Int, val def: Int, val spa: Int, val spd: Int, val spe: Int) {
    val total: Int get() = hp + atk + def + spa + spd + spe
    operator fun get(stat: Stat): Int = when (stat) {
        Stat.HP -> hp; Stat.ATK -> atk; Stat.DEF -> def
        Stat.SPA -> spa; Stat.SPD -> spd; Stat.SPE -> spe
    }
    companion object { val ZERO = Stats(0, 0, 0, 0, 0, 0) }
}

@Serializable
data class Abilities(
    @SerialName("0") val slot0: String,
    @SerialName("1") val slot1: String? = null,
    @SerialName("H") val hidden: String? = null,
)

@Serializable
data class Species(
    val id: String,
    val num: Int,
    val name: String,
    val types: List<String>,
    val baseStats: Stats,
    val abilities: Abilities,
    val baseSpecies: String,
    val forme: String? = null,
    val megaItem: String? = null,
    val status: String,
    val learnset: List<String>,
    val spriteId: String,
) {
    val isMega: Boolean get() = forme?.startsWith("Mega") == true
    val isUpcoming: Boolean get() = status == "upcoming"
}

@Serializable
data class Move(
    val id: String,
    val name: String,
    val type: String,
    val category: String,
    val power: Int,
    val accuracy: Int? = null,
    val pp: Int,
    val priority: Int,
    val target: String,
    val desc: String,
)

@Serializable data class Ability(val id: String, val name: String, val desc: String)
@Serializable data class Item(val id: String, val name: String, val desc: String)
```

- [ ] **Step 7: Run tests to verify they pass**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.data.GameDataTest"`
Expected: 5 tests PASS. If `aerialace` is not in the Champions move list, swap in another can't-miss move present in the data, for example `swift` (check with `node -e "console.log(require('./data/champions.json').moves.filter(m=>m.accuracy===null&&m.power>0).map(m=>m.id).slice(0,5))"`).

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/data/GameData.kt app/src/main/java/app/pokihelp/domain app/src/test/java/app/pokihelp/RealData.kt app/src/test/java/app/pokihelp/data/GameDataTest.kt
git commit -m "Add game data models and JSON parsing"
```

---

### Task 6: Level-50 stat calculation and natures

**Files:**
- Modify: `app/src/main/java/app/pokihelp/domain/Stats.kt`
- Test: `app/src/test/java/app/pokihelp/domain/StatsTest.kt`

**Interfaces:**
- Consumes: `Stats`, `Stat` (Task 5).
- Produces:
  - `enum class Nature(val plus: Stat?, val minus: Stat?)` with all 25 natures. `Nature.label: String` (e.g. "Jolly (+Spe −SpA)", or "Hardy" for neutral natures).
  - `fun statsAt50(base: Stats, sp: Stats = Stats.ZERO, nature: Nature = Nature.HARDY, maxSpPerStat: Int = 32): Stats`. Throws `IllegalArgumentException` if any SP value is outside 0..maxSpPerStat.
  - `fun spTotal(sp: Stats): Int`.

- [ ] **Step 1: Write the failing test `domain/StatsTest.kt`**

```kotlin
package app.pokihelp.domain

import app.pokihelp.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private val garchomp = Stats(108, 130, 95, 80, 85, 102)

    @Test fun zeroSpNeutral() {
        assertEquals(Stats(183, 150, 115, 100, 105, 122), statsAt50(garchomp))
    }

    @Test fun jollyMaxSpeed() {
        // Spe: floor((102 + 32 + 20) * 1.1) = floor(169.4) = 169; SpA: floor(100 * 0.9) = 90
        val s = statsAt50(garchomp, Stats(0, 32, 0, 0, 0, 32), Nature.JOLLY)
        assertEquals(169, s.spe)
        assertEquals(182, s.atk)
        assertEquals(90, s.spa)
        assertEquals(183, s.hp)
    }

    @Test fun hpIgnoresNature() {
        assertEquals(215, statsAt50(garchomp, Stats(32, 0, 0, 0, 0, 0), Nature.BOLD).hp)
    }

    @Test fun natureDropTruncates() {
        // Def with Lonely: floor(115 * 0.9) = floor(103.5) = 103
        assertEquals(103, statsAt50(garchomp, nature = Nature.LONELY).def)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSpOverCap() {
        statsAt50(garchomp, Stats(33, 0, 0, 0, 0, 0))
    }

    @Test fun natureCountAndLabels() {
        assertEquals(25, Nature.entries.size)
        assertEquals("Jolly (+Spe −SpA)", Nature.JOLLY.label)
        assertEquals("Hardy", Nature.HARDY.label)
        assertEquals(64, spTotal(Stats(0, 32, 0, 0, 0, 32)))
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.domain.StatsTest"`
Expected: compilation FAILS with unresolved `statsAt50`, `Nature` and `spTotal`.

- [ ] **Step 3: Replace `domain/Stats.kt` with the implementation**

```kotlin
package app.pokihelp.domain

import app.pokihelp.data.Stats

enum class Stat(val short: String) {
    HP("HP"), ATK("Atk"), DEF("Def"), SPA("SpA"), SPD("SpD"), SPE("Spe")
}

enum class Nature(val plus: Stat?, val minus: Stat?) {
    HARDY(null, null), LONELY(Stat.ATK, Stat.DEF), BRAVE(Stat.ATK, Stat.SPE), ADAMANT(Stat.ATK, Stat.SPA),
    NAUGHTY(Stat.ATK, Stat.SPD), BOLD(Stat.DEF, Stat.ATK), DOCILE(null, null), RELAXED(Stat.DEF, Stat.SPE),
    IMPISH(Stat.DEF, Stat.SPA), LAX(Stat.DEF, Stat.SPD), TIMID(Stat.SPE, Stat.ATK), HASTY(Stat.SPE, Stat.DEF),
    SERIOUS(null, null), JOLLY(Stat.SPE, Stat.SPA), NAIVE(Stat.SPE, Stat.SPD), MODEST(Stat.SPA, Stat.ATK),
    MILD(Stat.SPA, Stat.DEF), QUIET(Stat.SPA, Stat.SPE), BASHFUL(null, null), RASH(Stat.SPA, Stat.SPD),
    CALM(Stat.SPD, Stat.ATK), GENTLE(Stat.SPD, Stat.DEF), SASSY(Stat.SPD, Stat.SPE), CAREFUL(Stat.SPD, Stat.SPA),
    QUIRKY(null, null);

    val displayName: String get() = name.lowercase().replaceFirstChar { it.uppercase() }
    val label: String get() = if (plus == null) displayName else "$displayName (+${plus.short} −${minus!!.short})"
}

fun spTotal(sp: Stats): Int = sp.total

/** Champions level-50 stats (Showdown champions/scripts.ts): IVs fixed, SP replaces EVs. */
fun statsAt50(base: Stats, sp: Stats = Stats.ZERO, nature: Nature = Nature.HARDY, maxSpPerStat: Int = 32): Stats {
    Stat.entries.forEach { require(sp[it] in 0..maxSpPerStat) { "SP for $it out of range: ${sp[it]}" } }
    fun other(stat: Stat): Int {
        val raw = base[stat] + sp[stat] + 20
        return when (stat) {
            nature.plus -> raw * 110 / 100
            nature.minus -> raw * 90 / 100
            else -> raw
        }
    }
    return Stats(
        hp = base.hp + sp.hp + 75,
        atk = other(Stat.ATK), def = other(Stat.DEF), spa = other(Stat.SPA),
        spd = other(Stat.SPD), spe = other(Stat.SPE),
    )
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.domain.*" --tests "app.pokihelp.data.*"`
Expected: StatsTest (6) and GameDataTest (5) PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/app/pokihelp/domain/Stats.kt app/src/test/java/app/pokihelp/domain/StatsTest.kt
git commit -m "Add Champions level-50 stat formula and natures"
```

---

### Task 7: Type matchups and coverage

**Files:**
- Create: `app/src/main/java/app/pokihelp/domain/Matchups.kt`
- Test: `app/src/test/java/app/pokihelp/domain/MatchupsTest.kt`

**Interfaces:**
- Consumes: `GameData.typeChart` and `ALL_TYPES` (Task 5).
- Produces:
  - `typealias TypeChart = Map<String, Map<String, Double>>`.
  - `fun multiplier(chart: TypeChart, attacking: String, defending: List<String>): Double`.
  - `fun defensiveMatchups(chart: TypeChart, types: List<String>): Map<String, Double>`, keyed by all 18 attacking types.
  - `fun weaknessGroups(matchups: Map<String, Double>): List<Pair<Double, List<String>>>`, non-neutral only, ordered 4, 2, 0.5, 0.25, 0. Types within a group follow `ALL_TYPES` order.
  - `fun dualTypeDefense(chart: TypeChart, type1: String, type2: String?): List<Pair<Double, List<String>>>`.
  - `data class CoverageResult(val best: Map<String, Double>, val notVeryEffective: List<String>)`.
  - `fun coverage(chart: TypeChart, moveTypes: List<String>): CoverageResult`. `best` is keyed by 18 defending types. `notVeryEffective` lists the defending types where best ≤ 1.0.

- [ ] **Step 1: Write the failing test `domain/MatchupsTest.kt`**

```kotlin
package app.pokihelp.domain

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchupsTest {
    private val chart = RealData.data.typeChart

    @Test fun singleTypeSpotChecks() {
        assertEquals(2.0, multiplier(chart, "Fire", listOf("Grass")), 0.0)
        assertEquals(0.5, multiplier(chart, "Fire", listOf("Water")), 0.0)
        assertEquals(0.0, multiplier(chart, "Normal", listOf("Ghost")), 0.0)
        assertEquals(0.0, multiplier(chart, "Dragon", listOf("Fairy")), 0.0)
        assertEquals(2.0, multiplier(chart, "Fairy", listOf("Dragon")), 0.0)
        assertEquals(0.0, multiplier(chart, "Ground", listOf("Flying")), 0.0)
        assertEquals(0.5, multiplier(chart, "Steel", listOf("Steel")), 0.0)
        assertEquals(1.0, multiplier(chart, "Normal", listOf("Normal")), 0.0)
    }

    @Test fun chartShape() {
        assertEquals(ALL_TYPES.toSet(), chart.keys)
        val values = chart.values.flatMap { it.values }.toSet()
        assertTrue(values.all { it in setOf(0.0, 0.5, 2.0) })
    }

    @Test fun garchompMatchups() {
        val m = defensiveMatchups(chart, listOf("Dragon", "Ground"))
        assertEquals(18, m.size)
        assertEquals(4.0, m.getValue("Ice"), 0.0)
        assertEquals(0.0, m.getValue("Electric"), 0.0)
        val groups = weaknessGroups(m)
        assertEquals(
            listOf(
                4.0 to listOf("Ice"),
                2.0 to listOf("Dragon", "Fairy"),
                0.5 to listOf("Fire", "Poison", "Rock"),
                0.0 to listOf("Electric"),
            ),
            groups,
        )
    }

    @Test fun quarterResist() {
        // Steel/Fairy takes Bug at 0.25: Steel resists Bug (0.5) and Fairy resists Bug (0.5).
        val groups = dualTypeDefense(chart, "Steel", "Fairy")
        assertTrue(groups.any { it.first == 0.25 && "Bug" in it.second })
    }

    @Test fun coverageFindsHoles() {
        val r = coverage(chart, listOf("Ice", "Ground"))
        assertEquals(2.0, r.best.getValue("Dragon"), 0.0)
        assertEquals(2.0, r.best.getValue("Electric"), 0.0)
        assertTrue("Water" in r.notVeryEffective)   // Ice 0.5, Ground 1 -> best 1
        assertTrue("Dragon" !in r.notVeryEffective)
    }

    @Test fun emptyCoverageIsAllNeutral() {
        val r = coverage(chart, emptyList())
        assertEquals(ALL_TYPES, r.notVeryEffective)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.domain.MatchupsTest"`
Expected: compilation FAILS with unresolved `multiplier` and the other new names.

- [ ] **Step 3: Write `domain/Matchups.kt`**

```kotlin
package app.pokihelp.domain

typealias TypeChart = Map<String, Map<String, Double>>

private val GROUP_ORDER = listOf(4.0, 2.0, 0.5, 0.25, 0.0)

fun multiplier(chart: TypeChart, attacking: String, defending: List<String>): Double =
    defending.fold(1.0) { acc, def -> acc * (chart[attacking]?.get(def) ?: 1.0) }

fun defensiveMatchups(chart: TypeChart, types: List<String>): Map<String, Double> =
    ALL_TYPES.associateWith { multiplier(chart, it, types) }

fun weaknessGroups(matchups: Map<String, Double>): List<Pair<Double, List<String>>> =
    GROUP_ORDER.mapNotNull { mult ->
        val types = ALL_TYPES.filter { matchups[it] == mult }
        if (types.isEmpty()) null else mult to types
    }

fun dualTypeDefense(chart: TypeChart, type1: String, type2: String?): List<Pair<Double, List<String>>> =
    weaknessGroups(defensiveMatchups(chart, listOfNotNull(type1, type2)))

data class CoverageResult(val best: Map<String, Double>, val notVeryEffective: List<String>)

fun coverage(chart: TypeChart, moveTypes: List<String>): CoverageResult {
    val best = ALL_TYPES.associateWith { def ->
        moveTypes.maxOfOrNull { multiplier(chart, it, listOf(def)) } ?: 1.0
    }
    return CoverageResult(best, ALL_TYPES.filter { best.getValue(it) <= 1.0 })
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.domain.MatchupsTest"`
Expected: 6 tests PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/app/pokihelp/domain/Matchups.kt app/src/test/java/app/pokihelp/domain/MatchupsTest.kt
git commit -m "Add type matchups, weakness groups and coverage"
```

---

### Task 8: Search, Dex filtering and sorting, sprite URLs

**Files:**
- Create: `app/src/main/java/app/pokihelp/domain/Search.kt`, `app/src/main/java/app/pokihelp/domain/DexQuery.kt`, `app/src/main/java/app/pokihelp/domain/Sprites.kt`, `app/src/test/java/app/pokihelp/TestData.kt`
- Test: `app/src/test/java/app/pokihelp/domain/SearchTest.kt`, `DexQueryTest.kt`, `SpritesTest.kt`

**Interfaces:**
- Consumes: the `GameData` models (Task 5).
- Produces:
  - `fun normalizeForSearch(s: String): String` lowercases, strips accents, and keeps only letters and digits.
  - `data class SearchResults(val species: List<Species>, val moves: List<Move>, val abilities: List<Ability>, val items: List<Item>)` with `isEmpty: Boolean`.
  - `fun search(query: String, data: GameData, limitPerGroup: Int = 20): SearchResults`. Ranking: exact match first, then prefix, then substring, then name.
  - `data class DexFilter(val query: String = "", val types: Set<String> = emptySet(), val megaOnly: Boolean = false, val upcomingOnly: Boolean = false, val favoritesOnly: Boolean = false)`.
  - `enum class DexSort { NUMBER, NAME, BST, SPEED }`.
  - `fun dexList(data: GameData, filter: DexFilter, sort: DexSort, favorites: Set<String> = emptySet()): List<Species>`. The type filter requires every selected type. BST and SPEED sort descending.
  - `object Sprites { const val BASE = "https://play.pokemonshowdown.com/sprites"; fun home(spriteId: String, shiny: Boolean): String; fun animated(spriteId: String, shiny: Boolean): String }`.

- [ ] **Step 1: Write `TestData.kt` (test helper)**

```kotlin
package app.pokihelp

import app.pokihelp.data.Abilities
import app.pokihelp.data.Ability
import app.pokihelp.data.GameData
import app.pokihelp.data.Item
import app.pokihelp.data.Move
import app.pokihelp.data.Rules
import app.pokihelp.data.Species
import app.pokihelp.data.Stats

object TestData {
    fun species(
        id: String, num: Int, name: String, types: List<String>, stats: Stats,
        forme: String? = null, status: String = "legal", learnset: List<String> = emptyList(),
        ability: String = "pressure",
    ) = Species(id, num, name, types, stats, Abilities(ability), id, forme, null, status, learnset, id)

    val garchomp = species("garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102), learnset = listOf("earthquake"))
    val garchompMega = species("garchompmega", 445, "Garchomp-Mega", listOf("Dragon", "Ground"), Stats(108, 170, 115, 120, 95, 92), forme = "Mega")
    val gardevoir = species("gardevoir", 282, "Gardevoir", listOf("Psychic", "Fairy"), Stats(68, 65, 65, 125, 115, 80))
    val flabebe = species("flabebe", 669, "Flabébé", listOf("Fairy"), Stats(44, 38, 39, 61, 79, 42))
    val darkraiMega = species("darkraimega", 491, "Darkrai-Mega", listOf("Dark"), Stats(70, 120, 130, 185, 130, 85), forme = "Mega", status = "upcoming")

    fun data(species: List<Species> = listOf(garchomp, garchompMega, gardevoir, flabebe, darkraiMega)) = GameData(
        schemaVersion = 1, dataVersion = 202612130, generatedAt = "", showdownCommit = "",
        regulation = "Reg M-D", rules = Rules(50, 32, 66),
        species = species,
        moves = listOf(
            Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", ""),
            Move("garchompslash", "Gar Slash", "Dragon", "Physical", 80, 100, 10, 0, "normal", ""),
        ),
        abilities = listOf(Ability("pressure", "Pressure", "")),
        items = listOf(Item("garchompite", "Garchompite", "")),
        typeChart = mapOf("Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0)),
    )
}
```

- [ ] **Step 2: Write the failing tests**

`domain/SearchTest.kt`:
```kotlin
package app.pokihelp.domain

import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val data = TestData.data()

    @Test fun normalizeStripsAccentsAndPunctuation() {
        assertEquals("flabebe", normalizeForSearch("Flabébé"))
        assertEquals("mrmime", normalizeForSearch("Mr. Mime"))
    }

    @Test fun accentInsensitive() {
        assertEquals(listOf("flabebe"), search("flabe", data).species.map { it.id })
    }

    @Test fun exactThenPrefixThenSubstring() {
        val ids = search("garchomp", data).species.map { it.id }
        assertEquals(listOf("garchomp", "garchompmega"), ids)
        assertEquals(listOf("garchompslash"), search("slash", data).moves.map { it.id })
    }

    @Test fun searchesAllGroups() {
        val r = search("garchomp", data)
        assertEquals(listOf("garchompite"), r.items.map { it.id })
        assertTrue(search("pressure", data).abilities.isNotEmpty())
    }

    @Test fun blankQueryIsEmpty() {
        assertTrue(search("  ", data).isEmpty)
    }
}
```

`domain/DexQueryTest.kt`:
```kotlin
package app.pokihelp.domain

import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Test

class DexQueryTest {
    private val data = TestData.data()
    private fun ids(f: DexFilter, s: DexSort = DexSort.NUMBER, fav: Set<String> = emptySet()) =
        dexList(data, f, s, fav).map { it.id }

    @Test fun numberSortPutsBaseFormFirst() {
        assertEquals(listOf("gardevoir", "garchomp", "garchompmega", "darkraimega", "flabebe"), ids(DexFilter()))
    }

    @Test fun typeFilterRequiresAllSelectedTypes() {
        assertEquals(listOf("gardevoir", "flabebe"), ids(DexFilter(types = setOf("Fairy"))))
        assertEquals(listOf("gardevoir"), ids(DexFilter(types = setOf("Fairy", "Psychic"))))
    }

    @Test fun megaUpcomingFavorites() {
        assertEquals(listOf("garchompmega", "darkraimega"), ids(DexFilter(megaOnly = true)))
        assertEquals(listOf("darkraimega"), ids(DexFilter(upcomingOnly = true)))
        assertEquals(listOf("flabebe"), ids(DexFilter(favoritesOnly = true), fav = setOf("flabebe")))
    }

    @Test fun queryFilters() {
        assertEquals(listOf("garchomp", "garchompmega"), ids(DexFilter(query = "chomp")))
    }

    @Test fun sorts() {
        assertEquals("darkraimega", ids(DexFilter(), DexSort.BST).first())
        assertEquals("garchomp", ids(DexFilter(), DexSort.SPEED).first())
        assertEquals(listOf("darkraimega", "flabebe", "garchomp", "garchompmega", "gardevoir"), ids(DexFilter(), DexSort.NAME))
    }
}
```

`domain/SpritesTest.kt`:
```kotlin
package app.pokihelp.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SpritesTest {
    @Test fun urls() {
        assertEquals("https://play.pokemonshowdown.com/sprites/home/garchomp.png", Sprites.home("garchomp", shiny = false))
        assertEquals("https://play.pokemonshowdown.com/sprites/home-shiny/garchomp.png", Sprites.home("garchomp", shiny = true))
        assertEquals("https://play.pokemonshowdown.com/sprites/ani-shiny/garchomp.gif", Sprites.animated("garchomp", shiny = true))
    }
}
```

- [ ] **Step 3: Run them to verify they fail**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.domain.*"`
Expected: compilation FAILS with unresolved `search`, `dexList` and `Sprites`.

- [ ] **Step 4: Write `domain/Search.kt`**

```kotlin
package app.pokihelp.domain

import app.pokihelp.data.Ability
import app.pokihelp.data.GameData
import app.pokihelp.data.Item
import app.pokihelp.data.Move
import app.pokihelp.data.Species
import java.text.Normalizer

private val MARKS = Regex("\\p{M}+")

fun normalizeForSearch(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase().filter { it.isLetterOrDigit() }

data class SearchResults(
    val species: List<Species>,
    val moves: List<Move>,
    val abilities: List<Ability>,
    val items: List<Item>,
) {
    val isEmpty: Boolean get() = species.isEmpty() && moves.isEmpty() && abilities.isEmpty() && items.isEmpty()
}

internal fun <T> rankByName(items: List<T>, q: String, limit: Int, name: (T) -> String): List<T> =
    items.mapNotNull { item ->
        val n = normalizeForSearch(name(item))
        val score = when {
            n == q -> 0
            n.startsWith(q) -> 1
            n.contains(q) -> 2
            else -> return@mapNotNull null
        }
        Triple(score, n, item)
    }.sortedWith(compareBy({ it.first }, { it.second })).take(limit).map { it.third }

fun search(query: String, data: GameData, limitPerGroup: Int = 20): SearchResults {
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList(), emptyList())
    return SearchResults(
        species = rankByName(data.species, q, limitPerGroup) { it.name },
        moves = rankByName(data.moves, q, limitPerGroup) { it.name },
        abilities = rankByName(data.abilities, q, limitPerGroup) { it.name },
        items = rankByName(data.items, q, limitPerGroup) { it.name },
    )
}
```

- [ ] **Step 5: Write `domain/DexQuery.kt`**

```kotlin
package app.pokihelp.domain

import app.pokihelp.data.GameData
import app.pokihelp.data.Species

data class DexFilter(
    val query: String = "",
    val types: Set<String> = emptySet(),
    val megaOnly: Boolean = false,
    val upcomingOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
)

enum class DexSort { NUMBER, NAME, BST, SPEED }

fun dexList(data: GameData, filter: DexFilter, sort: DexSort, favorites: Set<String> = emptySet()): List<Species> {
    val q = normalizeForSearch(filter.query)
    val filtered = data.species.filter { s ->
        (q.isEmpty() || normalizeForSearch(s.name).contains(q)) &&
            s.types.containsAll(filter.types) &&
            (!filter.megaOnly || s.isMega) &&
            (!filter.upcomingOnly || s.isUpcoming) &&
            (!filter.favoritesOnly || s.id in favorites)
    }
    val byNumber = compareBy<Species>({ it.num }, { it.forme != null }, { it.name })
    return filtered.sortedWith(
        when (sort) {
            DexSort.NUMBER -> byNumber
            DexSort.NAME -> compareBy { normalizeForSearch(it.name) }
            DexSort.BST -> compareByDescending<Species> { it.baseStats.total }.then(byNumber)
            DexSort.SPEED -> compareByDescending<Species> { it.baseStats.spe }.then(byNumber)
        }
    )
}
```

- [ ] **Step 6: Write `domain/Sprites.kt`**

```kotlin
package app.pokihelp.domain

/** Sprites are loaded at runtime and never bundled; change BASE to switch source. */
object Sprites {
    const val BASE = "https://play.pokemonshowdown.com/sprites"
    fun home(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "home-shiny" else "home"}/$spriteId.png"
    fun animated(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "ani-shiny" else "ani"}/$spriteId.gif"
}
```

- [ ] **Step 7: Run tests to verify they pass**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.domain.*"`
Expected: all domain tests PASS: Stats 6, Matchups 6, Search 5, DexQuery 5, Sprites 1.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/domain app/src/test/java/app/pokihelp/TestData.kt app/src/test/java/app/pokihelp/domain
git commit -m "Add search, Dex filtering and sorting, and sprite URLs"
```

---

### Task 9: In-app data validation and DataRepository with silent updates

**Files:**
- Create: `app/src/main/java/app/pokihelp/data/GameDataValidator.kt`, `app/src/main/java/app/pokihelp/data/DataRepository.kt`
- Test: `app/src/test/java/app/pokihelp/data/GameDataValidatorTest.kt`, `app/src/test/java/app/pokihelp/data/DataRepositoryTest.kt`

**Interfaces:**
- Consumes: `GameData`, `parseGameData`, `GameJson` and `ALL_TYPES` (Task 5); `TestData` (Task 8).
- Produces:
  - `object GameDataValidator { const val SUPPORTED_SCHEMA = 1; fun problems(d: GameData, minLegal: Int = 300, maxLegal: Int = 500): List<String> }`.
  - `fun interface Fetcher { suspend fun fetch(url: String): String? }`. Returns null on any failure.
  - `enum class UpdateResult { UPDATED, UP_TO_DATE, SKIPPED_RECENT, FAILED }`.
  - `class DataRepository(bundled: () -> String, dir: File, fetcher: Fetcher, url: String, now: () -> Long = System::currentTimeMillis, minLegal: Int = 300)`:
    - `val data: StateFlow<GameData?>`
    - `fun load(): GameData` is synchronous. It sets `data` and returns the newer valid of the downloaded and bundled copies.
    - `suspend fun checkForUpdate(force: Boolean = false): UpdateResult` throttles to once per 6 hours unless forced.
    - `companion object { const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L }`

- [ ] **Step 1: Write the failing test `data/GameDataValidatorTest.kt`**

```kotlin
package app.pokihelp.data

import app.pokihelp.RealData
import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDataValidatorTest {
    @Test fun realDataIsValid() {
        assertEquals(emptyList<String>(), GameDataValidator.problems(RealData.data))
    }

    @Test fun reportsBrokenReferences() {
        val g = TestData.garchomp.copy(learnset = listOf("fakemove"), types = listOf("Dragon", "Shadow"))
        val p = GameDataValidator.problems(TestData.data(listOf(g)), minLegal = 1)
        assertTrue("garchomp: unknown move fakemove" in p)
        assertTrue("garchomp: unknown type Shadow" in p)
    }

    @Test fun reportsUnsupportedSchemaAndCount() {
        val d = TestData.data().copy(schemaVersion = 2)
        val p = GameDataValidator.problems(d)
        assertTrue("unsupported schemaVersion 2" in p)
        assertTrue(p.any { it.startsWith("legal species count") })
    }
}
```

- [ ] **Step 2: Write the failing test `data/DataRepositoryTest.kt`**

```kotlin
package app.pokihelp.data

import app.pokihelp.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private var clock = 1_000_000_000L
    private var served: String? = null
    private var fetchCount = 0

    private fun json(version: Long) = GameJson.encodeToString(GameData.serializer(), TestData.data().copy(dataVersion = version))
    private val bundledV1 = json(100)

    private fun repo() = DataRepository(
        bundled = { bundledV1 }, dir = dir,
        fetcher = { fetchCount++; served }, url = "https://example.test/champions.json",
        now = { clock }, minLegal = 1,
    )

    @Before fun setUp() { dir = tmp.newFolder("data") }

    @Test fun loadsBundledWhenNothingDownloaded() {
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun newerUpdateIsAcceptedPersistedAndPublished() = runTest {
        val r = repo(); r.load()
        served = json(200)
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
        assertEquals(200L, r.data.value!!.dataVersion)
        assertEquals(200L, repo().load().dataVersion)   // survives restart
    }

    @Test fun olderOrSameVersionIsIgnored() = runTest {
        val r = repo(); r.load()
        served = json(100)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
        served = json(50)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate(force = true))
        assertEquals(100L, r.data.value!!.dataVersion)
    }

    @Test fun corruptOrInvalidUpdateFailsAndKeepsCurrent() = runTest {
        val r = repo(); r.load()
        served = "{not json"
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        served = GameJson.encodeToString(GameData.serializer(), TestData.data().copy(dataVersion = 300, schemaVersion = 9))
        assertEquals(UpdateResult.FAILED, r.checkForUpdate(force = true))
        assertEquals(100L, r.data.value!!.dataVersion)
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun networkFailureFails() = runTest {
        val r = repo(); r.load()
        served = null
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
    }

    @Test fun throttlesToSixHoursUnlessForced() = runTest {
        val r = repo(); r.load()
        served = json(100)
        r.checkForUpdate()
        assertEquals(UpdateResult.SKIPPED_RECENT, r.checkForUpdate())
        assertEquals(1, fetchCount)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate(force = true))
        clock += DataRepository.CHECK_INTERVAL_MS
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
        assertEquals(3, fetchCount)
    }

    @Test fun corruptDownloadedFileFallsBackToBundled() {
        File(dir, "champions.json").writeText("garbage")
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun bundledNewerThanDownloadedWins() {
        File(dir, "champions.json").writeText(json(50))
        assertEquals(100L, repo().load().dataVersion)
    }
}
```

- [ ] **Step 3: Run them to verify they fail**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.data.*"`
Expected: compilation FAILS with unresolved `GameDataValidator`, `DataRepository` and `UpdateResult`.

- [ ] **Step 4: Write `data/GameDataValidator.kt`**

```kotlin
package app.pokihelp.data

import app.pokihelp.domain.ALL_TYPES

/** Cheap mirror of the pipeline's integrity checks, run on downloaded data before use. */
object GameDataValidator {
    const val SUPPORTED_SCHEMA = 1

    fun problems(d: GameData, minLegal: Int = 300, maxLegal: Int = 500): List<String> {
        val p = mutableListOf<String>()
        if (d.schemaVersion != SUPPORTED_SCHEMA) p += "unsupported schemaVersion ${d.schemaVersion}"
        val types = ALL_TYPES.toSet()
        for (s in d.species) {
            s.types.filter { it !in types }.forEach { p += "${s.id}: unknown type $it" }
            s.learnset.filter { it !in d.movesById }.forEach { p += "${s.id}: unknown move $it" }
            listOfNotNull(s.abilities.slot0, s.abilities.slot1, s.abilities.hidden)
                .filter { it !in d.abilitiesById }.forEach { p += "${s.id}: unknown ability $it" }
            s.megaItem?.takeIf { it !in d.itemsById }?.let { p += "${s.id}: unknown item $it" }
        }
        val legal = d.species.count { !it.isUpcoming }
        if (legal !in minLegal..maxLegal) p += "legal species count $legal outside $minLegal-$maxLegal"
        return p
    }
}
```

- [ ] **Step 5: Write `data/DataRepository.kt`**

```kotlin
package app.pokihelp.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

fun interface Fetcher {
    /** Returns the response body, or null on any network or HTTP failure. */
    suspend fun fetch(url: String): String?
}

enum class UpdateResult { UPDATED, UP_TO_DATE, SKIPPED_RECENT, FAILED }

class DataRepository(
    private val bundled: () -> String,
    private val dir: File,
    private val fetcher: Fetcher,
    private val url: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val minLegal: Int = 300,
) {
    private val file = File(dir, "champions.json")
    private val lastCheckFile = File(dir, "last_check.txt")
    private val _data = MutableStateFlow<GameData?>(null)
    val data: StateFlow<GameData?> = _data.asStateFlow()

    private fun parseValid(text: String): GameData? = runCatching { parseGameData(text) }.getOrNull()
        ?.takeIf { GameDataValidator.problems(it, minLegal).isEmpty() }

    /** Picks the newest valid copy (downloaded vs bundled). The bundled copy is trusted. */
    fun load(): GameData {
        val bundledData = parseGameData(bundled())
        val downloaded = if (file.exists()) parseValid(file.readText()) else null
        val chosen = if (downloaded != null && downloaded.dataVersion > bundledData.dataVersion) downloaded else bundledData
        _data.value = chosen
        return chosen
    }

    suspend fun checkForUpdate(force: Boolean = false): UpdateResult {
        val last = lastCheckFile.takeIf { it.exists() }?.readText()?.toLongOrNull() ?: 0L
        if (!force && now() - last < CHECK_INTERVAL_MS) return UpdateResult.SKIPPED_RECENT
        dir.mkdirs()
        lastCheckFile.writeText(now().toString())

        val text = fetcher.fetch(url) ?: return UpdateResult.FAILED
        val fresh = parseValid(text) ?: return UpdateResult.FAILED
        val current = _data.value ?: load()
        if (fresh.dataVersion <= current.dataVersion) return UpdateResult.UP_TO_DATE

        // Write to a temp file then atomically replace, so a partial file is never loaded.
        val tmp = File(dir, "champions.json.tmp")
        tmp.writeText(text)
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        _data.value = fresh
        return UpdateResult.UPDATED
    }

    companion object {
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}
```

- [ ] **Step 6: Run tests to verify they pass**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest --tests "app.pokihelp.data.*"`
Expected: GameDataTest 5, GameDataValidatorTest 3 and DataRepositoryTest 8 PASS.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/app/pokihelp/data app/src/test/java/app/pokihelp/data
git commit -m "Add data validation and repository with silent, atomic updates"
```

---

### Task 10: App wiring and on-device verification

**Files:**
- Create: `app/src/main/java/app/pokihelp/data/OkHttpFetcher.kt`, `app/src/main/java/app/pokihelp/AppContainer.kt`, `app/src/main/java/app/pokihelp/PokiHelpApp.kt`
- Modify: `app/src/main/java/app/pokihelp/MainActivity.kt`, `app/src/main/AndroidManifest.xml`

**Interfaces:**
- Consumes: `DataRepository`, `Fetcher` and `UpdateResult` (Task 9); `BuildConfig.DATA_URL` (Task 4).
- Produces:
  - `class AppContainer(context: Context)` with `val http: OkHttpClient` and `val repository: DataRepository`.
  - `class PokiHelpApp : Application` with `lateinit var container: AppContainer`.
  - `MainActivity` shows a temporary status screen: Pokémon count, data version, regulation and last update result. Part 2 replaces this with the real UI.

- [ ] **Step 1: Write `data/OkHttpFetcher.kt`**

```kotlin
package app.pokihelp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class OkHttpFetcher(private val client: OkHttpClient) : Fetcher {
    override suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (r.isSuccessful) r.body.string() else null
            }
        }.getOrNull()
    }
}
```

- [ ] **Step 2: Write `AppContainer.kt` and `PokiHelpApp.kt`**

```kotlin
package app.pokihelp

import android.content.Context
import app.pokihelp.data.DataRepository
import app.pokihelp.data.OkHttpFetcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Manual dependency wiring for the whole app. */
class AppContainer(context: Context) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val repository = DataRepository(
        bundled = { context.assets.open("champions.json").bufferedReader().use { it.readText() } },
        dir = File(context.filesDir, "data"),
        fetcher = OkHttpFetcher(http),
        url = BuildConfig.DATA_URL,
    )
}
```

```kotlin
package app.pokihelp

import android.app.Application

class PokiHelpApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
```

- [ ] **Step 3: Register the Application class in the manifest**

In `app/src/main/AndroidManifest.xml`, change
`<application`
to
```xml
<application
        android:name=".PokiHelpApp"
```
Keep the other attributes unchanged.

- [ ] **Step 4: Replace `MainActivity.kt` with the status screen**

```kotlin
package app.pokihelp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Temporary status screen proving the data layer on device; replaced by the real UI in Part 2. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as PokiHelpApp).container.repository
        repo.load()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    val data by repo.data.collectAsStateWithLifecycle()
                    var update by remember { mutableStateOf("checking…") }
                    LaunchedEffect(Unit) { update = repo.checkForUpdate(force = true).name }
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("PokiHelp", style = MaterialTheme.typography.headlineMedium)
                        data?.let { d ->
                            Text("${d.species.count { !it.isUpcoming }} legal Pokémon, ${d.species.count { it.isUpcoming }} upcoming")
                            Text("${d.moves.size} moves · ${d.abilities.size} abilities · ${d.items.size} items")
                            Text("Data version ${d.dataVersion} · ${d.regulation}")
                        }
                        Text("Update check: $update")
                        Text(
                            "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 5: Run the full test suite and build**

Run: `JAVA_HOME="C:/Java/jdk-17" ./gradlew testDebugUnitTest assembleDebug`
Expected: `BUILD SUCCESSFUL`, with every unit test passing (about 40).

- [ ] **Step 6: Verify on a device or emulator**

Use whichever is available:
- Physical phone with USB debugging: `"$ANDROID_HOME/platform-tools/adb" devices` lists it.
- Emulator: `"$ANDROID_HOME/emulator/emulator" -list-avds`. If none exist, create one with `"$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd -n pokihelp -k "<an installed system image from $ANDROID_HOME/system-images>"`, then start it with `emulator -avd pokihelp &`.

Then run:
```bash
"$ANDROID_HOME/platform-tools/adb" install -r app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/platform-tools/adb" shell am start -n app.pokihelp/.MainActivity
```
Expected on screen:
- "~371 legal Pokémon, 5 upcoming"
- move, ability and item counts
- the data version and regulation
- "Update check: UP_TO_DATE", or UPDATED if GitHub has newer data, or FAILED if the repository isn't pushed yet or the device is offline

Capture a screenshot for the user with `adb exec-out screencap -p > "<scratchpad>/status.png"`.

- [ ] **Step 7: Commit and push**

```bash
git add app/src/main
git commit -m "Wire data repository into the app with a temporary status screen"
git push
```
Expected: the App CI run on GitHub passes and publishes the `app-debug.apk` artifact.

---

## Self-Review Notes

- **Spec coverage (Part 1):**
  - Spec 3 (game rules): Tasks 2 and 6.
  - Spec 4 (architecture and libraries): Task 4.
  - Spec 5 (pipeline): Tasks 1–3. The 5.3 rule "dataVersion greater than committed" is enforced by `nextDataVersion` in build.ts.
  - Spec 5.4 (sprites): Task 8.
  - Spec 6.1 (data layer): Task 9.
  - Spec 6.2 (domain): Tasks 6–8.
  - Spec 8 (error handling): Task 9 for data, plus the Part 2 placeholder for sprites.
  - Spec 9 (pipeline, domain and update tests): Tasks 1–2 and 5–9.
  - Spec 9 CI: Tasks 3–4.
  - Spec 10 items 1, 8 and 9: Task 10.
- **Deferred to Part 2 (UI plan):**
  - Spec 6.3–6.4 screens and navigation, spec 7 theme and components, spec 9 Compose UI tests.
  - Favorites and settings DataStore stores.
  - The manual "Check for update" snackbar.
  - Spec 10 items 2–7.
- **Deviation from spec:** the current data version is read from the loaded file itself, not stored separately in DataStore (spec 4.2), because that would duplicate it. The last-check timestamp is a small file next to the data.
