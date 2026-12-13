# PokiHelp v1 Design Spec

Date: 2026-12-13
Status: Draft, awaiting user review
Scope: v1 only (data foundation + Pokédex). Later versions get their own specs.

## 1. Product summary

PokiHelp is a free, native Android companion app for Pokémon Champions. The full product serves casual players and players aiming for competitive play. It will include a Pokédex, type tools, a damage calculator, Stat Point (SP) optimizers, tournament and ladder meta data, a team builder and analyzer, and battle-prep tools. It will be distributed on GitHub first, and on the Play Store later if a developer account is set up.

The user does not write code. Claude builds and maintains the app, so every design choice favors low maintenance.

### 1.1 Roadmap (context only; v1 is specified below)

| Version | Contents |
|---|---|
| v1 | Data pipeline, design system, Dex (Stats, Moves, Abilities, Matchups tabs), items, type tools, compare, shiny gallery, upcoming, favorites, global search, settings |
| v2 | Damage calc (full modifiers, doubles modifiers, item comparison, combo/chip), SP optimizers (survive, KO, speed creep, multi-benchmark), speed tools, Showdown paste import, plain-English calc results |
| v3 | Meta: usage pages, trends, tier list, tournaments, player search, archetypes, cores, regulation page, patch diffs; Dex Usage and Counters tabs; auto-fill meta sets |
| v4 | Teams: builder, folders, legality checker, analysis, suggestions, threat matrix, saved benchmarks, share image |
| v5 | Battle prep: matchup planner, game plan notes, win/loss tracker, team preview practice |
| v6 | Home dashboard, guides, glossary, daily quiz, starter teams, notifications, home screen widgets, cloud backup/sync |

Formats: Doubles (VGC) is the primary format. Singles is supported as a second mode from v2 onward, because v1 has nothing format-specific.

## 2. Key decisions

| Decision | Choice | Reason |
|---|---|---|
| Platform | Native Android: Kotlin + Jetpack Compose + Material 3 | User requires a premium, native feel ("no cheap feel"). |
| Game data source | Pokémon Showdown `data/mods/champions` (MIT license) | The only maintained machine-readable Champions dataset. Other community projects use it for app-store licensing reasons. |
| Data delivery | One JSON file bundled in the APK, plus a silent update from GitHub on launch | Works offline from first launch. New Pokémon or regulations ship without a reinstall. |
| Parsing location | All Showdown parsing happens in a build script, never in the app | When Showdown restructures, the build fails on GitHub and phones are unaffected. |
| Sprites | Loaded from public URLs at runtime and cached on the device; never bundled | Keeps Nintendo artwork out of the APK and the repository, which reduces takedown risk. |
| Visual style | "Dark pro tool": near-black surfaces, periwinkle accent, type colors as the main color source, plus a derived light theme | User choice from three mockups. |
| Screen designs | Produced by the user in Claude Design from `docs/claude-design-prompt.md` | User preference. See section 7 for how the output is used. |

## 3. Champions game rules the app must implement

- All battles are level 50 and IVs are fixed at 31.
- Champions replaces EVs with Stat Points (SP). The maximum is 32 SP per stat. The total cap is read from Showdown's format data by the pipeline (expected 66) and stored in the JSON, not hard-coded in the app.
- Stat formula from Showdown's `champions/scripts.ts`:
  - HP = base + SP + 75
  - Other stats = floor((base + SP + 20) × nature), where nature is 1.1, 1.0 or 0.9, applied with Showdown's truncation.
- Mega Evolutions are part of the roster and appear as forms of their base species.
- Legal roster: species in Showdown's `champions/formats-data.ts` that are not marked `isNonstandard: "Past"` (about 371 entries including forms).
- Upcoming roster: species marked `isNonstandard: "Future"` (currently Mega Darkrai, Mega Zygarde, Mega Magearna, Mega Magearna-Original and Mega Zeraora). The pipeline also accepts a hand-maintained `data-pipeline/upcoming-extra.json` for announced Pokémon that Showdown does not list yet.

## 4. Architecture

```
GitHub repository
  data-pipeline/ (TypeScript)
     fetch Showdown champions mod + base gen9 data at a pinned commit
     filter to legal + upcoming species
     normalize into the PokiHelp schema
     validate (schema + integrity checks)
     write data/champions.json
  data/champions.json  -> committed; served from raw.githubusercontent.com
  .github/workflows/
     data.yml   runs the pipeline on demand and weekly, and commits if data changed
     app.yml    runs tests and builds a debug APK on every push

Android app
  data layer    loads bundled JSON, checks GitHub for a newer version, validates, swaps
  domain layer  pure functions: stats, matchups, coverage, search
  ui layer      Compose screens + shared component library
```

### 4.1 Repository layout

```
PokiHelp/
  app/                    Android app module
  data-pipeline/          TypeScript build script and its tests
  data/champions.json     generated data file
  .github/workflows/      data.yml, app.yml
  docs/                   specs, design prompt, Claude Design exports
```

The app uses a single Gradle module. Packages inside it separate the layers (`data`, `domain`, `ui`). Splitting into more modules is not justified at this size.

### 4.2 Libraries

- Jetpack Compose, Material 3, Navigation Compose (type-safe routes)
- kotlinx.serialization (JSON)
- Coil 3 (sprite loading and disk cache)
- OkHttp (data update download; already a Coil dependency)
- DataStore Preferences (settings, favorites, current data version)
- Test: JUnit, Compose UI test

There is no database in v1. The dataset is a few hundred KB and is held in memory. There is no dependency-injection framework; dependencies are wired manually in one `AppContainer` class.

## 5. Data pipeline

### 5.1 Inputs
- `smogon/pokemon-showdown` at a pinned commit SHA recorded in `data-pipeline/showdown-version.txt`. Files used: `data/pokedex.ts`, `data/moves.ts`, `data/abilities.ts`, `data/items.ts`, `data/typechart.ts`, `data/text/*`, and `data/mods/champions/*`, with the mod's overrides applied on top of the base data.
- `data-pipeline/upcoming-extra.json` (hand-maintained, may be empty).

The pipeline uses Showdown's own `Dex` loader (`Dex.mod('champions')`) rather than parsing TypeScript text, so mod inheritance is resolved the same way Showdown resolves it.

### 5.2 Output schema: `data/champions.json`

```json
{
  "schemaVersion": 1,
  "dataVersion": 20261213,
  "generatedAt": "2026-12-13T00:00:00Z",
  "showdownCommit": "<sha>",
  "regulation": "Reg M-D",
  "rules": { "level": 50, "maxSpPerStat": 32, "maxSpTotal": 66 },
  "species": [{
    "id": "garchomp", "num": 445, "name": "Garchomp",
    "types": ["Dragon", "Ground"],
    "baseStats": { "hp": 108, "atk": 130, "def": 95, "spa": 80, "spd": 85, "spe": 102 },
    "abilities": { "0": "sandveil", "1": null, "H": "roughskin" },
    "baseSpecies": "garchomp", "forme": null, "megaItem": null,
    "status": "legal",
    "learnset": ["earthquake", "dragonclaw"],
    "spriteId": "garchomp"
  }],
  "moves": [{ "id": "earthquake", "name": "Earthquake", "type": "Ground", "category": "Physical",
              "power": 100, "accuracy": 100, "pp": 10, "priority": 0, "target": "allAdjacent",
              "desc": "Hits all adjacent Pokémon." }],
  "abilities": [{ "id": "roughskin", "name": "Rough Skin", "desc": "..." }],
  "items": [{ "id": "lifeorb", "name": "Life Orb", "desc": "..." }],
  "typeChart": { "Ice": { "Dragon": 2, "Ground": 2 } }
}
```

Species may also carry an optional `battleOnly` (string): the base forme name Showdown reports for battle-only formes (Aegislash-Blade, Mimikyu-Busted, ...); absent or null otherwise.

Notes:
- `status` is `"legal"` or `"upcoming"`.
- `abilities` values are ability IDs, in Showdown's slot order (slot 0, slot 1, hidden).
- `accuracy` is a number, or `null` for moves that cannot miss.
- `typeChart` lists only non-neutral multipliers (0, 0.5, 2). A missing entry means 1.
- `dataVersion` increases monotonically (date-based integer, with a suffix digit if published twice in one day).
- `items` includes only items that are legal in Champions.

### 5.3 Validation (the pipeline fails and publishes nothing if any check fails)
- The output matches a JSON Schema in `data-pipeline/schema.json`.
- The legal species count is between 300 and 500.
- Every learnset move ID, ability ID and Mega item ID exists in its table.
- Every species has exactly 1 or 2 valid types and 6 base stats.
- Every upcoming species from Showdown is present.
- `dataVersion` is greater than the currently committed file's.

### 5.4 Sprites
- The app builds sprite URLs from `spriteId`:
  - Normal: `https://play.pokemonshowdown.com/sprites/home/{spriteId}.png`
  - Shiny: `https://play.pokemonshowdown.com/sprites/home-shiny/{spriteId}.png`
  - Animated (shiny gallery only): `https://play.pokemonshowdown.com/sprites/ani/{spriteId}.gif` and `ani-shiny`
- The base URL is a single constant, so the source can switch (for example to the PokeAPI sprites repository) without a code change elsewhere.
- The pipeline does not check that sprite URLs exist. The app shows a placeholder for missing sprites.

## 6. Android app

### 6.1 Data layer
- `DataRepository` exposes the current `GameData` (parsed from JSON) as a `StateFlow`.
- On startup it loads the newest valid file: the downloaded copy in internal storage if present and newer than the bundled copy, otherwise the bundled asset.
- After the first frame it fetches `https://raw.githubusercontent.com/<owner>/PokiHelp/main/data/champions.json` in the background. The repository owner is set at build time.
- An update is accepted only if all of these hold: it parses, `schemaVersion` is supported, `dataVersion` is greater than the current one, and an in-app integrity check passes (same reference checks as 5.3, done cheaply).
- An accepted file is written to a temp file and atomically renamed into place. The UI switches to it and shows a "Data updated" snackbar.
- The check runs at most once every 6 hours. Settings has a manual "Check for update" button that ignores this limit.

### 6.2 Domain layer (pure Kotlin, no Android dependencies)
- `statsAt50(baseStats, sp, nature): Stats`, per section 3.
- `defensiveMatchups(types): Map<Type, Double>`, plus grouping into ×4, ×2, ×½, ×¼ and ×0.
- `coverage(moveTypes): CoverageResult`: for each of the 18 defending types, the best multiplier, plus the list of types hit at ×1 or less by every selected type.
- `dualTypeDefense(type1, type2?)`, which reuses `defensiveMatchups`.
- `search(query, data): SearchResults`: case- and accent-insensitive prefix and substring match across species, moves, abilities and items, ranked with exact match first, then prefix, then substring.
- Filter and sort helpers for the Dex list.

Abilities that change matchups (for example Levitate) are not applied to the Matchups tab in v1. The tab shows type-only matchups and a note under the chart says so. Ability-aware matchups arrive with the calc in v2.

### 6.3 UI: navigation
- Bottom NavigationBar with five destinations: Home, Dex, Calc, Teams, Meta.
- v1 opens on Dex. Home, Calc, Teams and Meta show designed "coming soon" empty states naming the version that adds them.
- Top app bar: global search icon, regulation chip (from `regulation`), settings icon. The Doubles/Singles toggle is not shown in v1 and arrives in v2.

### 6.4 UI: v1 screens

1. **Dex list.** Search field; filter chips (type, Mega, Upcoming, Favorites); sort (number, name, BST, Speed); list/grid toggle. Row: sprite, number, name, type chips, BST.
2. **Pokémon detail.** Sprite header with Normal/Shiny toggle, favorite star, Legal or Upcoming badge, form switcher for Mega and other forms. Tabs:
   - Stats: level-50 stats at 0 SP with bars and BST. Interactive SP sliders (0–32 per stat, total capped by `maxSpTotal`) and a nature picker update the values live. This is a preview only and is not saved.
   - Moves: learnset with type, category icon, power, accuracy and PP. Filter by type and category; sort by name or power.
   - Abilities: each ability with its description; hidden ability marked.
   - Matchups: defensive groups ×4, ×2, ×½, ×¼, ×0.
3. **Move detail** (bottom sheet): all move fields, the description, and a list of Pokémon that learn it.
4. **Ability detail** (bottom sheet): description and Pokémon that have it.
5. **Items list and item detail.**
6. **Type tools.** Reached from Dex. Three modes: 18×18 chart (tap-a-type on phones), coverage checker (up to 4 move types), dual-type defense lookup.
7. **Compare.** Two Pokémon side by side: stats, types, abilities, and movepool overlap with shared moves listed.
8. **Shiny gallery.** Grid of normal and shiny pairs; tap for the animated version where available.
9. **Upcoming.** List of species with `status: "upcoming"`.
10. **Global search.** Results grouped by Pokémon, moves, abilities and items.
11. **Settings.** Theme (system/light/dark), dynamic color on or off, data version and "Check for update", credits and licenses (Showdown MIT notice), and the disclaimer "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."
12. **First-launch onboarding.** Two screens: what the app does, and theme choice. Format choice moves to v2, when formats exist.

Favorites (Pokémon, moves, abilities, items) are stored in DataStore as ID sets.

## 7. Visual design

- Source of truth: the screens and component sheet the user produces in Claude Design from `docs/claude-design-prompt.md`. Exports are saved under `design/`.
- The Compose theme (`ui/theme/`) implements the tokens from the component sheet: color scheme, the 18 type colors, typography, spacing, shapes and motion.
- Shared components live in `ui/components/`: TypeChip, StatBar, SpSlider, PokemonRow, PokemonGridCell, MoveRow, WeaknessGroup, SectionCard, EmptyState, SkeletonRow and SpriteImage (with placeholder).
- If the Claude Design output is not ready when implementation starts, data-pipeline and domain work proceeds first. UI work waits for the designs, rather than inventing a look that is thrown away.
- Accessibility: WCAG AA contrast; minimum body text 14sp; touch targets of 48dp; type is never shown by color alone (chips always carry the type name); TalkBack labels on sprites and icon buttons.
- Dynamic color: when enabled, Material You colors replace the brand surfaces and primary. Type colors stay fixed.

## 8. Error handling

| Failure | Behavior |
|---|---|
| No internet on launch | Use the bundled or last-downloaded data. No message. |
| Downloaded file corrupt, unsupported schema, older version, or failing integrity check | Discard it, keep the current data, log the reason locally. No message. |
| Download interrupted | Temp file plus atomic rename means a partial file is never loaded. |
| Sprite fails to load or is not cached offline | Silhouette placeholder; retried the next time it is viewed. |
| Showdown changes format | The pipeline fails in GitHub Actions; nothing is published; the user gets a GitHub failure email; phones keep the last good data. |
| Manual "Check for update" fails | Snackbar: "Couldn't check for updates. You're on data version X." |
| App crash | No crash reporting in v1. Revisit before a Play Store release. |

## 9. Testing

- **Domain unit tests (JUnit):**
  - The stat formula against known values. Garchomp at 0 SP with a neutral nature gives 183/150/115/100/105/122. Add cases for nature boost and drop, and 32 SP.
  - The full 18×18 type chart against Showdown's chart.
  - Dual-type matchups, including Garchomp's Ice ×4 and Electric ×0.
  - Coverage results, search ranking, and filter/sort.
- **Update logic tests:** newer valid file accepted; corrupt, older and unsupported-schema files rejected; atomic swap leaves the old file intact on failure.
- **Pipeline tests:** schema validation, roster count range, referential integrity, upcoming species present.
- **Compose UI tests:** open Dex, search "garch", open Garchomp, toggle shiny, switch to Matchups and see Ice ×4.
- **Visual check:** screens compared by eye against the Claude Design exports.
- **CI:** `app.yml` runs all tests and builds a debug APK artifact on every push. `data.yml` runs pipeline tests before publishing.

## 10. Done criteria for v1

1. The debug APK from GitHub Actions installs and runs on the user's Android phone.
2. All legal Champions species and forms browse, search, filter and sort correctly.
3. Detail pages show correct stats, learnsets, abilities and matchups, and the SP/nature preview updates live.
4. The shiny toggle and shiny gallery work.
5. Type chart, coverage checker and dual-type lookup work.
6. Compare, Upcoming, Favorites, global search and Settings work.
7. After the first launch with internet (for sprites), the app works offline.
8. Publishing a new `champions.json` to GitHub reaches the phone on next launch without a reinstall.
9. All tests pass in CI.

## 11. Out of scope for v1

Damage calc, SP optimizers, speed tools, usage and meta data, tournaments, team builder, battle prep, Home dashboard, guides, quiz, notifications, widgets, cloud sync, Singles/Doubles toggle, ability-aware matchups, Play Store release, iOS.

## 12. Risks and open items

- **Nintendo/TPC IP.** Names and data are a commonly tolerated fan-use gray area. Sprites are not bundled. The Play Store may still reject or remove the app. GitHub distribution is the baseline.
- **Showdown sprite hotlinking.** Fine at the scale of a small fan app. The sprite base URL is one constant, so the source can switch if Showdown objects.
- **Limitless API terms** (v3 dependency). Not yet reviewed. Must be checked before the v3 spec.
- **Total SP cap.** Expected to be 66. Read from Showdown during the pipeline (section 3) and verified by a pipeline test against Showdown's validator.
- **Local build tooling.** Claude needs a JDK and the Android SDK to build locally. GitHub Actions builds work regardless. Installed tooling is checked in the implementation plan.

## 13. Amendments for Part 2 (2026-12-13)

These amendments override earlier sections where they conflict.

### 13.1 Design source and build order
- The binding visual source is the Claude Design handoff in `design/HANDOFF.md` plus the reference PNGs in `design/` (`design/README.md` says which pass wins per screen). It replaces sections 6.3, 6.4 and 7 where they differ.
- Build order follows the handoff: design system and app shell, then Home, then Damage Calc, then SP Optimizer, then Team analysis, then Pokémon detail, Dex, Type tools, Upcoming, Settings, onboarding and states. The user sees each screen before the next one starts.
- The app opens on Home (not Dex). The Doubles/Singles toggle ships with the shell and is stored in DataStore.
- Packages follow the handoff: `core/designsystem`, `core/data`, `core/domain`, `feature/<name>`. No Hilt: `AppContainer` wires dependencies by hand and ViewModels are built with `viewModelFactory`. Room arrives only with saved teams.
- No new library dependencies. Roboto Flex and Roboto Mono ship as bundled font files under `res/font` (SIL OFL 1.1, license text kept in `licenses/`). Material Symbols Rounded icons ship as vector drawables (Apache 2.0).
- Sample data the handoff provides (usage numbers, sample team) lives in `core/data/sample/*.json` and loads through repositories. The handoff's placeholders (regulation end date, latest tournament) are shown as clearly marked empty states.

### 13.2 One APK, in-app updates
- **Content over the air:** game data already updates without a reinstall (section 6.1). Future content (meta stats, tournaments, notices) uses the same pattern: a JSON file in this repo, validated, swapped atomically.
- **App code updates:**
  - A GitHub Release is published when the version is bumped. The workflow `.github/workflows/release.yml` triggers on a pushed tag `v<major>.<minor>.<patch>`, checks the tag equals `versionName`, builds a release APK signed with the permanent key from repository secrets (`SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`), and attaches `PokiHelp-<version>.apk` to the release. The release notes are the changelog.
  - `versionCode = major*10000 + minor*100 + patch`.
  - The app checks `https://api.github.com/repos/cma-uplink/PokiHelp/releases/latest` at launch, at most once every 6 hours, plus a manual check in Settings. If the release's version is newer than the installed one, Home shows an "Update available" card with the version and changelog.
  - When the user taps Update, the app downloads the APK to cache. If the release asset has a `sha256:` digest, the app verifies it. It then installs through `PackageInstaller` with `setRequireUserAction(USER_ACTION_NOT_REQUIRED)` on Android 12+. The manifest declares `REQUEST_INSTALL_PACKAGES` and `UPDATE_PACKAGES_WITHOUT_USER_ACTION`. The first time, Android asks the user once to allow installs from PokiHelp. Later updates are one tap, and can need no tap at all once PokiHelp is the installer of record. Android itself rejects APKs signed with a different key.
  - Failures (offline, download error, bad digest, install refused) never crash. They show an error state with Retry on the update card.
  - The updater runs only in `release` builds (`BuildConfig.UPDATER_ENABLED`). Debug builds are signed with a throwaway key and cannot update a release install.
  - A future Play Store build must leave the updater out entirely. Google Play policy forbids self-updating apps, and Play delivers the updates there.
- **Signing key:** the keystore lives outside the repo (`C:\Claude Projects\PokiHelp-signing\`) and in GitHub secrets. The user keeps a backup. If it is lost, existing installs cannot be updated and must be reinstalled.
