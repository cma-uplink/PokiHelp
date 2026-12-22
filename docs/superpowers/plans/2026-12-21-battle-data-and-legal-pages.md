# Live Ladder Data and Legal Pages Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Meta screens show Regulation M-D usage within a day from Pokémon Champions Battle Data, with credit, and the app has Terms and Privacy pages.

**Architecture:** The phone fetches the championsbattledata.com JSON API itself, caches it beside the existing meta files, and maps it into the app's `UsageFormat` so no screen changes shape. The Smogon `usage.json` path stays as the fallback. The legal pages are Markdown files in `docs/legal/`, copied into assets and rendered by a small screen.

**Tech Stack:** Kotlin 2.5, Jetpack Compose, OkHttp through the existing `Fetcher`, kotlinx.serialization, JUnit4. No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-21-battle-data-and-legal-pages-design.md`

**Runs after:** the own-assets and licensing plan (`docs/superpowers/plans/2026-12-21-own-assets-and-licensing.md`). Branch from its finished branch. Task 2 builds on its `Notices.kt`.

## Global Constraints

- **Libraries:** no new libraries.
- **Attribution, verbatim:** `"Battle data provided by Pokémon Champions Battle Data"`, linking to `https://championsbattledata.com/`.
- **Never republish their data:** no copy in `data-pipeline`, on our data host or on GitHub. The phone fetches and caches only.
- **Load limits:** one rankings fetch per format per day, details per species cached for 24h, at most 4 requests at once, no retry within an hour of a failure, no background fetching.
- **Fallback:** Smogon data whenever live data is missing, older than 7 days, or fails validation.
- **Contact for questions and removal requests:** `https://github.com/cma-uplink/PokiHelp/issues/new`. No email address in either page.
- **Naming:** the app name never contains "Pokémon", "Poké" or "Poke".
- **Line endings:** keep each file's line endings (many are CRLF).
- **Commits:** `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Don't push.

## Review Focus

- **The API changes field names or returns HTML (a Cloudflare page) instead of JSON:** validation rejects it and Smogon data shows. Owned by Task 1 (`badResponseFallsBackToSmogon`, add an HTML-body case).
- **A brand-new Pokémon id the bundled game data doesn't know:** it is skipped, not crashed on, unless unknowns pass 20% of usage. Owned by Task 1.
- **The phone clock jumps backwards:** a cache "from the future" counts as stale. Owned by Task 1 (`futureTimestampIsStale`).
- **Offline on first launch:** Meta shows the bundled Smogon file with its own source line, never a blank screen. Owned by Task 1 and checked in Task 4.
- **The privacy page drifting from the code:** a new host added later without a policy update fails a test. Owned by Task 3 (`privacyNamesEveryHostTheAppCalls`).

---

### Task 1: Live ladder data from Pokémon Champions Battle Data

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/meta/BattleData.kt` (client, mapping and load limits)
- Create: `app/src/test/resources/battledata/` (real responses recorded from `/api/rankings` and `/api/battle/Doubles/garchomp`, plus one Singles response)
- Modify: `app/src/main/java/app/pokihelp/core/data/meta/MetaRepository.kt` (`usageFor(doubles)` prefers live data, falling back to the Smogon file)
- Modify: `app/src/main/java/app/pokihelp/AppContainer.kt` (wiring)
- Test: `app/src/test/java/app/pokihelp/core/data/meta/BattleDataTest.kt`

**Interfaces:**
- Consumes: `UsageFormat`, `UsageMon`, `Share`, `SpreadShare` (MetaFiles.kt), the existing `Fetcher`, and the atomic-write cache pattern in `MetaRepository`.
- Produces:
  - `class BattleDataSource(fetcher: Fetcher, store: File, clock: () -> Long)` with `suspend fun rankings(doubles: Boolean): UsageFormat?` and `suspend fun details(doubles: Boolean, speciesId: String): UsageMon?`;
  - `fun mapRankings(json: String, data: GameData): UsageFormat?`, which returns null when validation fails;
  - `const val BATTLE_DATA_BASE = "https://championsbattledata.com/api"`.

- [ ] **Step 1: Record fixtures.**
  - Read https://championsbattledata.com/api_guide.
  - Save one real response per endpoint into the fixtures folder.
  - Write the field mapping as a comment at the top of `BattleData.kt`.
- [ ] **Step 2: Write the failing tests** in `BattleDataTest`:
  - `rankingsMapToTheAppsUsageShape`: the fixture maps to a `UsageFormat`. `regulation` is "Reg M-D", species ids resolve through `GameData`, ranks run 1..n, and every share is within 0..1.
  - `badResponseFallsBackToSmogon`: malformed JSON, an HTML body, an empty list, or unknown species above 20% gives null, and `usageFor` returns the Smogon file's format.
  - `unknownSpeciesAreSkipped`: one unknown id under 20% of usage is dropped and the rest map.
  - `futureTimestampIsStale`: a cache stamped after the fake clock's now is not used.
  - `offlineFirstLaunchUsesBundledFile`: with no cache and a failing fetcher, `usageFor` returns the bundled Smogon format.
  - `staleLiveDataFallsBack`: a cache older than 7 days is not used.
  - `rankingsFetchedAtMostOncePerDay`: two calls within 24h on a fake clock make one fetch.
  - `detailsCachedForADay`: same rule, per species.
  - `noMoreThanFourAtOnce`: 10 parallel `details` calls on a fetcher that counts concurrency never go above 4.
  - `backsOffAfterFailure`: after a failure, another call within an hour makes no fetch.
- [ ] **Step 3: Run them.** They fail.
- [ ] **Step 4: Implement.**
  - Use a `Semaphore(4)` for concurrency.
  - Persist cache timestamps beside the cached JSON.
  - Fetch only when a screen asks; never on app start beyond rankings for the selected format.
  - Fields the API lacks stay empty or null.
- [ ] **Step 5: Run the full suite plus `assembleDebug`.** Expected PASS.
- [ ] **Step 6: Commit.** `Meta: live ladder data from Pokémon Champions Battle Data, Smogon as fallback`

### Task 2: Attribution and the wider disclaimer

**Files:**
- Modify: `DataSourceLine` callers on the meta screens (Meta usage, Home Meta Now, Pokémon usage tab, threat lists)
- Modify: `feature/settings/Notices.kt` (`disclaimer(...)` copy) and the Credits section
- Test: extend `NoticesTest`, and add `app/src/test/java/app/pokihelp/core/data/meta/SourceAttributionTest.kt`

**Interfaces:**
- Consumes: `BattleDataSource` (Task 1) and `disclaimer`/`SPRITE_CREDIT` (own-assets plan Task 3).
- Produces: `const val BATTLE_DATA_CREDIT = "Battle data provided by Pokémon Champions Battle Data"`, plus `fun sourceLabel(live: Boolean, updated: String): String`.

- [ ] **Step 1: Write the failing tests:**
  - `liveDataNamesItsSource`: `sourceLabel(live = true, updated = "Dec 21")` contains `BATTLE_DATA_CREDIT` and "Dec 21".
  - `fallbackNamesSmogon`: `sourceLabel(live = false, …)` names Smogon.
  - `disclaimerNamesCommunitySites`: `disclaimer("X")` contains "Pokémon Showdown", "Smogon", "Limitless" and "Pokémon Champions Battle Data".
  - `creditsListBattleData`: the Credits source contains `BATTLE_DATA_CREDIT` and `https://championsbattledata.com/`.
- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.** Live data shows "Battle data provided by Pokémon Champions Battle Data · updated <date>", with its link on the source line.
- [ ] **Step 4: Run the full suite.** Expected PASS.
- [ ] **Step 5: Commit.** `Credits: live data names its source; the disclaimer names the community sites too`

### Task 3: Terms and Privacy pages

**Files:**
- Create: `docs/legal/TERMS.md`, `docs/legal/PRIVACY.md`. Their content is exactly what the battle-data spec's "must say" lists require, in plain language, with an "Effective" date.
- Create: `app/src/main/assets/legal/terms.md` and `app/src/main/assets/legal/privacy.md`. These are copies; a test keeps them identical to `docs/legal/`.
- Create: `app/src/main/java/app/pokihelp/feature/settings/LegalScreen.kt` (renders the headings, paragraphs and bullets of these files with existing text styles)
- Modify: Settings → About gets two rows, "Terms" and "Privacy", plus the navigation routes.
- Test: `app/src/test/java/app/pokihelp/feature/settings/LegalPagesTest.kt`

**Interfaces:**
- Produces: `fun parseLegal(md: String): List<LegalBlock>`, where `sealed interface LegalBlock { Heading, Paragraph, Bullet }`.

- [ ] **Step 1: Write the failing tests:**
  - `assetsMatchDocs`: the bytes of `assets/legal/*.md` match `docs/legal/*.md`, ignoring line endings.
  - `privacyNamesEveryHostTheAppCalls`: collect every `https://<host>` string literal in `src/main/java` (excluding comments). Each host appears in `PRIVACY.md`, apart from links the user only opens in a browser, which go on an allowlist in the test with the reason.
  - `pagesCarryAnEffectiveDate` and `pagesNameTheContact`: both files contain "Effective" and the issues URL, and neither contains "@".
  - `parseLegalHandlesHeadingsAndBullets`.
- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.** Write the two documents from the spec's lists, then build the screen and the routes.
- [ ] **Step 4: Run the full suite plus `assembleDebug lintDebug`.** Expected PASS.
- [ ] **Step 5: Commit.** `Settings: Terms and Privacy pages`

### Task 4: Check on the emulator

- [ ] **Step 1:** Install with `scripts/update-emulator.ps1 -Tab Meta -Shot meta-live`. Meta shows "Battle data provided by Pokémon Champions Battle Data · updated <date>" with Reg M-D numbers.
- [ ] **Step 2:** Turn on airplane mode, clear app data, and relaunch. Meta falls back to the Smogon file with its own source line, and nothing crashes.
- [ ] **Step 3:** Open Settings → About → Terms, then Privacy, in light and dark at 1.3× text. Both read cleanly, show the Effective date, and link the issues page.
- [ ] **Step 4:** Run the full gate, `testDebugUnitTest assembleDebug lintDebug`. Expected: all tests pass, BUILD SUCCESSFUL, lint 0 errors.
