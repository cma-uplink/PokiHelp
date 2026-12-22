# Own Assets and Licensing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship the app with no bundled third-party fonts, a complete library notices list, a clear unofficial-fan-app disclaimer, and a new owner-chosen name, mascot and launcher icon.

**Architecture:**
- **Fonts:** body text moves to the phone's own fonts (`FontFamily.Default` and `FontFamily.Monospace`). Pixel text moves to our own font, built in the scratchpad and dropped into `res/font`.
- **Notices:** a JSON asset rendered on the Credits screen, plus a test that keeps it complete.
- **Name:** every user-visible mention goes through one `AppIdentity` object first, so the rename itself is a values change. The new mascot and icon art follow the owner's chosen concepts.

**Tech Stack:** Kotlin 2.5, Jetpack Compose, AGP 9.5.3, JUnit4 with JVM tests only (no Robolectric). kotlinx.serialization is already in the app.

**Spec:** `docs/superpowers/specs/2026-12-21-own-assets-and-licensing-design.md`, plus `docs/superpowers/specs/2026-12-21-battle-data-and-legal-pages-design.md` for Tasks 8–10

**Starts after:** the `foundations` branch is finished. Branch `own-assets` from it.

## Global Constraints

- No new runtime library. Test-only font files under `app/src/test/resources/fonts/` are allowed: they never ship and are only used for measuring.
- No bundled third-party font in the APK. `app/src/main/res/font/` contains only our own pixel font.
- Every label that fits today still fits. All existing `*FitTest`, `*LayoutTest` and `TopBarFitTest` pass, each measuring the font its style actually uses.
- Disclaimer copy, verbatim: `"{APP_NAME} is an unofficial fan app. Not affiliated with, endorsed or sponsored by Nintendo, Game Freak, Creatures or The Pokémon Company, or by Pokémon Showdown, Smogon, Limitless, Pokémon Champions Battle Data or any tournament organizer. Pokémon and its names are trademarks of their respective owners."`
- Battle data attribution, verbatim: `"Battle data provided by Pokémon Champions Battle Data"`, linking to `https://championsbattledata.com/`.
- Contact for questions and removal requests: `https://github.com/cma-uplink/PokiHelp/issues/new`. No personal email anywhere.
- Sprite credit, verbatim: `"Pokémon sprites are loaded from Pokémon Showdown."`
- No Poké Ball, official logo or the word "Pokémon" in the app name, the launcher icon or the splash.
- Formats that stay readable forever:
  - backup format id `pokihelp-teams-backup`;
  - existing shared QR and team codes;
  - the update check against `cma-uplink/PokiHelp` releases.

  These identifiers do not change with the rename.
- Code identifiers such as `BittoPose`, `Bitto` and the package `app.pokihelp` may stay. Only user-visible text and art change.
- The owner's choices live in `docs/superpowers/specs/2026-12-21-naming-decision.md`, with the keys `APP_NAME`, `MASCOT_NAME`, `MASCOT_CONCEPT` and `ICON_CONCEPT`. Tasks 5 and 6 report BLOCKED if that file is missing.
- Line endings: keep each file's existing CRLF or LF. Commit trailer: `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

- **Restoring an old backup and opening an old QR after the rename:** both still import. Owned by Task 4, test `oldFormatsStillOpen`.
- **Labels at 2.0× text in the new fonts:** no clipping in tab rows, chips or the header pill. Owned by Tasks 1–2; the fit tests measure the new fonts.
- **Share card and sheet images:** these use canvas fonts, not Compose. They render with the new fonts and no missing glyphs (`○ ● ✓`). Owned by Task 2, test `shareCardUsesThePixelFont`.
- **A library added later without a notice:** the test fails and names it. Owned by Task 3, test `everyShippedLibraryHasANotice`.
- **Themed icons (Android 13+) and round launchers:** the monochrome layer exists and the art stays inside the 66dp safe zone. Owned by Task 6, test `launcherArtStaysInTheSafeZone`.

---

### Task 1: Phone fonts replace Inter and JetBrains Mono

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Type.kt` (the `Inter` and `JetBrainsMono` families, the number styles)
- Modify: `app/src/main/java/app/pokihelp/feature/export/SheetRenderer.kt:31` (`R.font.inter` becomes `Typeface.DEFAULT`)
- Delete: `app/src/main/res/font/inter.ttf`, `app/src/main/res/font/jetbrains_mono.ttf`, `licenses/OFL-Inter.txt`, `licenses/OFL-JetBrainsMono.txt`
- Create: `app/src/test/resources/fonts/` holding the Roboto static TTFs (Regular, Medium, SemiBold, Bold) and DroidSansMono.ttf, plus their license texts. Download them from the official Google Fonts and AOSP repositories. They are test-only.
- Modify: `app/src/test/java/app/pokihelp/core/designsystem/AppFonts.kt` (measures `roboto(...)` and `mono(...)` from the test resources)
- Replace: `app/src/test/java/app/pokihelp/core/designsystem/InterTnumTest.kt` with `NumberStyleTest.kt`

**Interfaces:**
- Produces:
  - `AppFont.Body: FontFamily = FontFamily.Default`
  - `AppFont.Numbers: FontFamily = FontFamily.Monospace`
  - `AppFonts.roboto(text, sp, scale)` and `AppFonts.mono(text, sp, scale)` for tests
  - Rename the old `Inter`/`JetBrainsMono` vals in `Type.kt` to these names and update their users.

- [ ] **Step 1: Write the failing test** `NumberStyleTest`:
  - `numberDenseAndHeroUseTabularDigits`: assert that `pokiType.numberDense.fontFeatureSettings` and `numberHero.fontFeatureSettings` contain `"tnum"`.
  - `noBundledThirdPartyFonts`: assert that `File("src/main/res/font").list()` contains no `inter`, `jetbrains` or `departure` file. This test stays red until Task 2 removes Departure. Mark it `@Ignore("Task 2")` here and un-ignore it in Task 2.
- [ ] **Step 2: Run it.** `testDebugUnitTest --tests "*NumberStyleTest*"` fails on the tnum assertion.
- [ ] **Step 3: Implement.**
  - Swap the families and keep weights 400–700.
  - Monospace has only regular on most phones, so 600 is synthesized.
  - Point every `AppFonts.inter(...)` and `AppFonts.jetBrains(...)` caller at `roboto`/`mono`.
  - **Builder's call:** if DroidSansMono measures wider than JetBrains Mono at the same size and that breaks a fit test, set `AppFont.Numbers = FontFamily.Default` with `tnum` instead, and say so in the report.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected PASS: every fit test is green on the new measurements.
- [ ] **Step 5: Commit.** `Fonts: body and numbers use the phone's own fonts`

### Task 2: Our own pixel font replaces Departure Mono

**Files:**
- Create: `app/src/main/res/font/app_pixel.ttf`, copied from the scratchpad `font/bitto_pixel.ttf`. The file name is neutral so it survives the rename.
- Create: `font-src/` at the repo root, holding `glyphs.txt`, `build_font.py`, `verify.py`, `LICENSE.txt` and `REPORT.md` copied from the scratchpad `font/`, so the font can be rebuilt.
- Modify: `Type.kt` (`DepartureMono` becomes `AppFont.Pixel = FontFamily(Font(R.font.app_pixel))`)
- Modify: `feature/export/SheetRenderer.kt:32`, `feature/teams/share/ShareCardRenderer.kt:67` (`R.font.departure_mono` becomes `R.font.app_pixel`)
- Delete: `app/src/main/res/font/departure_mono.otf`, `licenses/OFL-DepartureMono.txt`
- Modify: `AppFonts.kt` (`departure(...)` becomes `pixel(...)`, loading `app_pixel.ttf`)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/PixelFontTest.kt`

**Interfaces:**
- Consumes: `AppFont` from Task 1.
- Produces: `AppFont.Pixel`, `AppFonts.pixel(text, sp, scale)`, and `R.font.app_pixel`.

- [ ] **Step 1: Write the failing tests** in `PixelFontTest`:
  - `pixelFontCoversEveryUiCharacter`: scan `src/main/java/**/*.kt` string literals, skipping comments, for non-ASCII characters. Assert each one is in the font's cmap, except U+200B, U+2060 and emoji. Read the cmap with `java.awt.Font.canDisplay`.
  - `pixelFontIsMonospacedAtDepartureMetrics`: `AppFonts.pixel("W", 14f, 1f) == AppFonts.pixel("i", 14f, 1f)`, and the width of 10 characters at 14sp equals `10 * 14 * 350 / 550` dp ± 0.01.
  - `shareCardUsesThePixelFont`: the source of `ShareCardRenderer.kt` and `SheetRenderer.kt` contains `R.font.app_pixel` and no `departure_mono`.
  - Un-ignore `noBundledThirdPartyFonts` from Task 1.
- [ ] **Step 2: Run them.** They fail because `app_pixel.ttf` is missing.
- [ ] **Step 3: Implement.**
  - Copy the font and its source, then swap the family and renderers.
  - If the coverage test finds a character the font lacks, add it to `font-src/glyphs.txt`, rebuild with `python font-src/build_font.py`, and copy the result again.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected PASS.
- [ ] **Step 5: Commit.** `Fonts: our own pixel font replaces Departure Mono`

### Task 3: Notices list, disclaimer first, sprite credit

**Files:**
- Create: `app/src/main/assets/licenses/notices.json`, `app/src/main/assets/licenses/apache-2.0.txt`, `app/src/main/assets/licenses/mit.txt`
- Create: `app/src/main/java/app/pokihelp/feature/settings/Notices.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt:175-195` (the Credits section)
- Modify: `README.md` (the Credits section)
- Test: `app/src/test/java/app/pokihelp/feature/settings/NoticesTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class Notice(val name: String, val artifacts: List<String>, val license: String, val url: String)`
  - `fun parseNotices(json: String): List<Notice>`
  - `fun noticesByLicense(n: List<Notice>): Map<String, List<Notice>>`
  - `const val SPRITE_CREDIT`
  - `fun disclaimer(appName: String): String`, which returns the Global Constraints copy.

- [ ] **Step 1: Write the failing tests** in `NoticesTest`:
  - `everyShippedLibraryHasANotice`:
    1. Read `app/build.gradle.kts` and collect every `implementation(libs.X)` alias. Skip `platform(...)` and `debugImplementation`.
    2. Resolve each alias through `gradle/libs.versions.toml` `[libraries]` to `group:name`.
    3. Assert that each one is in some notice's `artifacts`.
    4. The failure message lists the missing `group:name`.
  - `noticesHaveKnownLicenses`: every `license` is one of `Apache-2.0` or `MIT`, and its text file exists under `assets/licenses/`.
  - `disclaimerNamesTheApp`: `disclaimer("X").startsWith("X is an unofficial fan app.")`, and the text contains `"The Pokémon Company"`.
  - `noFontCreditsLeft`: `SettingsScreen.kt` and `README.md` contain no `"SIL OFL"`, `"Departure"`, `"Inter,"` or `"JetBrains"`.
- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.**
  - **notices.json:** list the libraries currently in `app/build.gradle.kts`:
    - Compose Material3 and UI, Activity Compose, Lifecycle (two artifacts), Navigation Compose and DataStore: AndroidX, Apache-2.0.
    - kotlinx serialization and coroutines: Apache-2.0.
    - OkHttp: Apache-2.0.
    - Coil compose and Coil network: Apache-2.0.
    - Play Services code scanner: Apache-2.0. Use the URL of its Android SDK license page and note it in the report.
    - Pokémon Showdown data: MIT. Its `artifacts` is empty.
  - **Credits section, top to bottom:**
    1. the disclaimer card (it already exists lower down; move it to the top and use `disclaimer(AppIdentity.APP_NAME)`);
    2. `SPRITE_CREDIT`;
    3. one row per license group (`"Apache 2.0 · 11 libraries"`) that opens a sheet with the library names and the full license text;
    4. "Pokémon Showdown data (MIT)".
  - Use the existing `section`, `PixelButton` and sheet components.
  - **README:** replace the font line with "Fonts: the phone's own fonts and our own pixel font". Add the disclaimer and the sprite credit.
- [ ] **Step 4: Run the full suite plus `assembleDebug lintDebug`.** Expected PASS, lint 0 errors.
- [ ] **Step 5: Commit.** `Credits: a notices list for every library, the disclaimer first, the sprite source named`

### Task 4: One place for the app's name

**Files:**
- Create: `app/src/main/java/app/pokihelp/AppIdentity.kt`
- Modify: every user-visible literal containing "Bitto". Find them with `grep -rn '"[^"]*Bitto[^"]*"' app/src/main --include=*.kt --include=*.xml`. Known hits:
  - `BulkAddScreen.kt:86`, `CollectionScreen.kt:115`, `OwnedBuildScreen.kt:83`
  - `SheetLayout.kt:51`, `ShareCardLayout.kt:68`
  - `HomeCards.kt:143`, `HomeScreen.kt:215`
  - `SeasonsScreen.kt:106`
  - `SettingsScreen.kt:282,298,324`
  - `IncomingTeam.kt:39`, `TeamPage.kt:129`, `TeamShareUi.kt:165`, `TeamBackup.kt:27`
  - the backup file name in `TeamDataUi.kt:198`
  - `res/values/strings.xml` `app_name`
- Test: `app/src/test/java/app/pokihelp/AppIdentityTest.kt`

**Interfaces:**
- Produces: `object AppIdentity { const val APP_NAME = "Bitto"; const val MASCOT_NAME = "Bitto"; const val BACKUP_FILE_PREFIX = "bitto-backup" }`. The values change in Task 5.

- [ ] **Step 1: Write the failing tests** in `AppIdentityTest`:
  - `noHardcodedAppName`: scan `src/main/java/**/*.kt` string literals. No literal contains `"Bitto"`, except in `AppIdentity.kt`. `strings.xml` `app_name` equals `AppIdentity.APP_NAME`; assert by reading both files.
  - `oldFormatsStillOpen`:
    - a backup whose JSON has `"format":"pokihelp-teams-backup"` parses through the existing backup reader;
    - an existing QR/team code fixture from the current tests still decodes;
    - `BACKUP_FORMAT == "pokihelp-teams-backup"`.
- [ ] **Step 2: Run them.** `noHardcodedAppName` fails and lists the hits.
- [ ] **Step 3: Implement.** Route each literal through `AppIdentity` with string templates. Keep each sentence's wording the same.
- [ ] **Step 4: Run the full suite.** Expected PASS. Update tests that pinned a full sentence so they build it from `AppIdentity`.
- [ ] **Step 5: Commit.** `App name: every mention reads from one place`

### Task 5: The rename

**Requires:** `docs/superpowers/specs/2026-12-21-naming-decision.md`. If it is missing, report BLOCKED.

**Files:**
- Modify: `AppIdentity.kt` (values from the decision file)
- Modify: `res/values/strings.xml` `app_name`
- Modify: `README.md` title and copy, plus a new `CHANGELOG.md` entry under Unreleased. The entry reads: "Bitto is now called {APP_NAME}. Same app: your teams, settings and backups stay, and old backups and shared team codes still open."
- Modify: `font-src/build_font.py` (family name `"{APP_NAME} Pixel"`). Rebuild it and copy the result to `res/font/app_pixel.ttf`.

- [ ] **Step 1: Write the failing test.** `appNameIsTheChosenOne` reads the decision file's `APP_NAME` and `MASCOT_NAME` and asserts that `AppIdentity` matches. Fail on the old values.
- [ ] **Step 2: Run it.** It fails.
- [ ] **Step 3: Implement.** Set the values, rebuild the font, and update the README and CHANGELOG.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected PASS. Re-run `font-src/verify.py` and confirm the metrics still match.
- [ ] **Step 5: Commit.** `Rename: Bitto is now {APP_NAME}`

### Task 6: New mascot art and launcher icon

**Requires:** the decision file's `MASCOT_CONCEPT` and `ICON_CONCEPT`, which name concepts in the scratchpad `brand/src/mascots.txt` and `brand/src/icons.txt`.

**Files:**
- Modify: the mascot's drawing source in the test sources (`BittoStances`, which draws the poses from parts) and the generated `core/designsystem/art/BittoFrames.kt`
- Modify: `app/src/main/res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml` and `splash_bitto.xml`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/art/BrandArtTest.kt`

- [ ] **Step 1: Write the failing tests** in `BrandArtTest`:
  - `everyPoseIsDrawn`: every `BittoPose` has frames at `SMALL` and `FULL`, and for each blinking pose also a shut-eye frame.
  - `launcherArtStaysInTheSafeZone`: parse the three launcher vectors' path data and assert that every coordinate in the foreground and monochrome layers lies within 21..87 of the 108 viewport.
  - `framesChangedFromBitto`: a hash of `BittoFrames.data` differs from the recorded old hash. Record the old hash in the test before regenerating.
- [ ] **Step 2: Run them.** `framesChangedFromBitto` fails.
- [ ] **Step 3: Implement.**
  - Redraw the ten poses (`Idle`, `Happy`, `Thinking`, `Sleeping`, `Error`, `Celebrating`, `Searching`, `NoResults`, `Offline`, `NoTeams`) in the chosen concept's style and palette. The concept file has idle, happy and error; derive the other seven in the same style.
  - Regenerate `BittoFrames` with the existing generator.
  - Draw the launcher layers and splash from the chosen icon concept.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected PASS.
- [ ] **Step 5: Commit.** `Art: {MASCOT_NAME} and the new app icon`

### Task 7: Check it on the emulator

- [ ] **Step 1:** Run `.\scripts\update-emulator.ps1 -Shot <name>` for each of these, in light theme, dark theme and at 1.3× text:
  - Home, Dex, Calc, Teams, Meta;
  - Settings → Credits, with a license sheet open;
  - one empty state (Collection with nothing marked);
  - the share card image;
  - plus at 2.0× text: Home and Calc.

  Save them to `redesign/shots-own-assets/` in the scratchpad.
- [ ] **Step 2: Check:**
  - no clipped label;
  - no tofu boxes;
  - the pixel font renders `○ ● ✓ ▾ ·`;
  - the launcher shows the new icon, round and themed (Settings → Wallpaper → Themed icons);
  - the new mascot on the splash and in empty states.
- [ ] **Step 3: Run the full gate** `testDebugUnitTest assembleDebug lintDebug`. Expected: PASS, with lint at 0 errors and no new warnings.
- [ ] **Step 4:** Write `redesign/shots-own-assets/compare.md` with before and after pairs, and commit any fixes it needed.


### Task 8: Live ladder data from Pokémon Champions Battle Data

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
  - `badResponseFallsBackToSmogon`: malformed JSON, an empty list, or unknown species above 20% gives null, and `usageFor` returns the Smogon file's format.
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

### Task 9: Attribution and the wider disclaimer

**Files:**
- Modify: `DataSourceLine` callers on the meta screens (Meta usage, Home Meta Now, Pokémon usage tab, threat lists)
- Modify: `feature/settings/Notices.kt` (`disclaimer(...)` copy) and the Credits section
- Test: extend `NoticesTest`, and add `app/src/test/java/app/pokihelp/core/data/meta/SourceAttributionTest.kt`

**Interfaces:**
- Consumes: `BattleDataSource` (Task 8) and `disclaimer`/`SPRITE_CREDIT` (Task 3).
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

### Task 10: Terms and Privacy pages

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

Task 7 (the emulator check) runs last, after Tasks 8–10: add the Meta screen with live data and both legal pages to its shot list.
