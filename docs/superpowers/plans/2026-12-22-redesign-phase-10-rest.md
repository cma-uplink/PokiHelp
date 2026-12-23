# Wardeko redesign, phase 10: the rest (folders 09, 10 and 11: dex pages, team-page sheets, battle, export, ranked, picker, tools and text) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every screen in the design's folders 09 (search and dex, 100–107), 10 (team pages, 110–137) and 11 (tools and text, 121–139) that no earlier phase covers takes the Wardeko redesign layout, using the shared pieces phase 1 built, without dropping anything the screens show today.

**Architecture:**
- Layout changes in the owning feature files, plus four small design-system additions that several screens need (listed in "Shared files"): a pinned `BottomActionBar`, an `EmptyState` without a body, a `SheetAction` constructor for a theme-aware icon that opens a list, and a "title was cut" callback on `PixelTopAppBar`.
- Every layout decision that can be tested is a pure `internal fun` beside its composable, with a JVM test. Each task adds an "everything still placed" source guard for its screen(s): it reads the file, drops `import` lines and lines starting with `//`, `*` or `/*`, and asserts that every listed piece is still in the code.
- Split texts (Q119): the screen draws the parts; the old whole string stays for TalkBack, and its existing tests stay; new tests pin the parts.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 102, 103, 110, 112, 113, 115, 116, 117, 118, 118b, 119, 120 (the full-name line only), 121–128, 130, 131, 135, 135b, 137, 137b, 138, 139; conflicts X1–X24; questions Q113–Q127 (blocking: Q113, Q114, Q115, Q117, Q118, Q126) and the general Q13, Q17, Q20, Q22, Q23, Q24, Q97, Q100. Earlier plans used here: phase 1 (`…-phase-1-foundations.md`), phase 3 (`…-phase-3-team-page.md`: `TeamBar` with back, title, Undo, More), phase 4 (`…-phase-4-home.md`: `SearchGroupHeader(label, count, modifier)`, `seasonGoalParts(text)`), phase 5 (`…-phase-5-dex.md` Task 1: `RowSize.Dex`, `PokemonListRow(…, numberColumn = true)`), phase 7 (`…-phase-7-meta-teams.md` Task 5: `TeamChoiceRow`/`TeamPickerRow` always a dropdown, signatures unchanged), phase 9 (`…-phase-9-tools.md`: `SetHeader` look, All tools rows, Counters start, the Optimizer main screen). The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Search and Dex", "Team pages", "Tools and text"; `html/09-*`, `html/10-*`, `html/11-*`; `png/` the same). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `main/` = `app/src/main/java/app/pokihelp/`; `feature/…` = `main/feature/…`; `page/` = `main/feature/teams/page/`; `ranked/` = `main/feature/ranked/`; `prep/` = `main/feature/prep/`; `test/` = `app/src/test/java/app/pokihelp/`; `ds/` = `main/core/designsystem/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `0b120298` and rechecked at `a53c24f6` (the later commits touch only brain, meta-source and weakness files; `theirBuildsLine` and `metaCheckIntro` keep their signatures). Line numbers are from that commit. Phases 2–9 merge before this phase starts; names they add (above) are taken from their plans. Where a merged name differs, use the merged name and say so in the commit body. Lint baseline: 0 errors, 17 warnings, 4 hints, or the last merged phase's gate counts if higher.

## What folders 09, 10 and 11 hold, and who owns each frame

| Frames | Screen | Owner |
|---|---|---|
| 100, 100b, 100c | Search page | **phase 4** (Tasks 2–7: `SearchScreen`, `Routes.SEARCH`; `HomeViewModelTest.filteredCountShowsHowManyWereCut` already moved to `SearchLogicTest` there). Not repeated here. |
| 101 | Dex Abilities rows | **phase 5** Task 3 (`TextRow` in `DexScreen.kt`, the same list pattern as Items). Not repeated here. |
| 105, 106, 107 | Move sheet, Pokémon page forms | **phase 5** Tasks 2 and 5–7. Not repeated here. |
| 102, 103 | Ability page, Item page | this phase, Task 1 |
| 110, 113 | Team menu, Tools sheet | phase 1 built the menu pattern; this phase, Task 2, sets the drawn icons and the folder chevron |
| 112 | Team history | Task 3 |
| 115, 116 | Battle plan, Meta check | Task 4 |
| 117 | Weakness detail sheet | Task 5 |
| 118, 118b | Team sheet | Task 6 |
| 119 | Match stats | Task 7 |
| 120 | Tournament team page | **phase 3** (CHANGE-NOTES: "Exactly your team page"); this phase adds only the full-name line (Q125), Task 5 |
| 121, 123 | Find by matchup, My Pokémon | Task 10 |
| 122 | Best 6 | Task 11 |
| 124, 124b | KO odds | Task 12 |
| 125 | Match log | Task 7 |
| 126 | Season goals | Task 8 |
| 127 | Drills and the daily quiz | Task 13 |
| 128 | "Team sheet for" picker | Task 2 |
| 130, 131 | Terms, Privacy | Task 1 |
| 133 | Meta Teams events with all rows open | **phase 7** Task 4 (`MetaEventCard`, Q99). Not repeated here. `meta/TournamentScreen.kt` has no frame (spec "App screens and states with no frame": Meta `TournamentScreen`); phase 7 leaves it to this phase. It already restyles through phase-1 tokens, so it gets no layout change; Task 16 photographs it. |
| 135, 135b | Counters results | Task 14 |
| 136 | Team page with empty slots | **phase 3** (Tasks 2 and 5). Not repeated here. |
| 137, 137b | Pokémon picker | Task 9 |
| 138, 138b | Add match | Task 8 |
| 139 | Optimizer Add goal sheet | Task 15 |

## Shared files

Design-system additions (each owned by one task, merged in wave A or B before any user):
- `ds/components/BottomActionBar.kt` (new, Task 6): `@Composable fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit)`. Users: Team sheet (Task 6), picker Best fit (Task 9), Add match (Task 8), Best 6 (Task 11).
- `ds/components/ActionSheet.kt` (Task 2): one more public `SheetAction` constructor `constructor(label: String, meaning: IconMeaning, detail: String?, opensList: Boolean, onClick: () -> Unit) : this(label, AppIcons.get(meaning, false), detail, null, opensList, false, onClick, meaning)` (the existing meaning constructor has no `opensList`; phase 2 noted it).
- `ds/components/EmptyState.kt` (Task 4): `body: String?` (was `String`); a null body draws no body line. Callers passing a string compile unchanged. Users of null: Battle plan (Task 4), Find by matchup (Task 10).
- `ds/components/PixelTopAppBar.kt` (Task 5): `PixelTopAppBar(…, onTitleCut: ((Boolean) -> Unit)? = null, actions: …)` — inserted just before `actions` so trailing-lambda calls keep working; the title `Text` reports `onTextLayout { onTitleCut?.invoke(it.hasVisualOverflow) }`.

Read-only dependencies: `feature/teams/TeamPicker.kt` (phase 7's dropdown), `feature/search/*` (phase 4's `SearchGroupHeader`), `feature/home/HomeLogic.kt` (phase 4's `seasonGoalParts`), `feature/meta/BestUsageUi.kt`, `feature/pro/ProUi.kt`, `feature/calc/CalcCards.kt` (`SwitchRow`, `Stepper`), `feature/teams/TeamSheets.kt` (`ItemField`, `NatureField`, `PickerField`, `ItemTile`, `NoteRow`), `feature/typechart/MultiplierBadge.kt`, `prep/PrepUi.kt` (phase 9's `SetHeader`), `ui/PokiHelpAppUi.kt` (routes and titles unchanged), the legal assets `src/main/assets/legal/*.md` and `docs/legal/*.md` (never edited).

## Global Constraints

- **Start point:** the `redesign` tip with phases 1–9 merged.
- **Branch:** phase branch `redesign-p10` off `redesign`; each task on its own branch and git worktree off `redesign-p10`, merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only. Calculations, data, storage, routes and features stay. Never drop information a screen shows today: undrawn pieces are kept and placed as the rules below say, and each task's "still placed" test lists them.
- **Live data:** every surface showing live data names its source and date. The credit is verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, drawn by phase 1's `BestSourceLine`/`DataSourceLine`/`SourceLine` (second line "Doubles · updated 22 Dec 2026", no regulation, Q16). On fallback the same spot shows the Smogon line or the Sample tag (Q17). Smogon only as a whole fallback. A live set is never called "Most used set" (Q114).
- **Legal text:** the fan-app disclaimer is word for word (`disclaimer(appName)` in `feature/settings/Notices.kt`, never edited); the legal pages' assets are unchanged (Q120): only their on-screen style changes.
- **No official marks:** no official logos, no Poké Ball shapes; the mascot is the app's own (Q13: `BittoPose`, not the design's file names). "+" empty-slot tiles are decorative (Q100).
- **Guesses:** a live set with a typical nature and SP (`setNote == LIVE_GUESS_NOTE`) carries phase 1's `GuessTag()`.
- **Colour meaning:** gold (`primaryContainer`) only for the current selection or the one main action (one gold action per screen state). Teal (`pokiColors.value`) for a set value (bars, the picker's points). Status has a glyph and a word, never colour alone (Q118, 116b).
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`), never fixed (Q22): rows 48/56/64/72/76, tiles 52, answer tiles 56, bottom bar 88. Everything works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Singles (Q24) and Pro mode (compact sizes from `LocalDenseTokens.current`; never read static `Dense.chipTile`/`iconTile`/`buttonTile`/`segmentTrack`, `ControlSizesTest`). The team choice is phase 7's dropdown everywhere (Q97).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` in a parent whose height is only `heightIn(min = …)` or that scrolls (a `LazyColumn` item, a `verticalScroll` column, the bottom bar): there it does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way, and side-by-side segments shrank to a thin bar). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. This applies to every `BottomActionBar` (its buttons use `weight(1f)` only), the meta-check strip (Task 4), the exposure rows (Task 5), the quiz grid (Task 13), the threat grid (Task 15) and the picker rows (Task 9). Screens with a bottom bar pad their scrolling content by the bar's measured height plus `Spacing.lg`. JVM tests cannot see layout, so Task 16's emulator smoke check is part of the gate.
- **States (Q23):** loading, empty and error states keep today's wording (unless a Q answer says otherwise) and restyle through phase-1 tokens (skeletons stay; `EmptyState` has no card of its own, Q20).
- **Tests:** a test that pins the old look is changed on purpose only in the task named for it (here: only additions, see "Tests that pin the old look"). Never weaken or delete a test to make it pass. Guards that stay green and unchanged: `NoticesTest`, `LegalPagesTest`, `ToolSourcesTest`, `LiveEverywhereTest` (incl. `passiveSurfacesDoNotFetch`: the picker never fetches), `LiveThreatsTest`, `TeamPartsTest`, `LiveUsageScreensTest.featuresWithSetsReadBestUsage`, `BattleLogicTest`, `BattleViewModelTest`, `TeamPageLogicTest.everythingTheOldEditorHeldIsInAMenu` and `everyPieceOfTheOldEditorIsStillPlaced`, `BadgesAndMenusTest`, `PickerSortsTest`, `QuizTest`, `CounterScreenTest`, `DefensePartTest`, `MatchStatsTest`, `MatchEditTest`, `MatchRowTextTest`, `DrillScoreStoreTest`, `DrillRunSourceTest`, `DexPagesTest`, `ProHubTest`, `CheatSheetTest`, `SheetLayoutTest`, `OfflineStatusTest`; phase 1's `ControlSizesTest`, `DividerTest`; whole-tree scans `NoAmpersandPixelLabelsTest`, `PixelFontTest`, `DroppedNamesTest`, `AppIdentityTest`, `NoMaterialDrawablesTest`.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back).
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.history.TeamDiffTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p10-<task>" --console=plain` (one registry folder per worktree). Never a plain `gradlew --stop`. At most 3 builders at once (RAM).
- **Commits:** at least one per task, message style `Team pages: one history card per day, what changed first` (prefix by area: `Dex:`, `Team pages:`, `Battle:`, `Export:`, `Ranked:`, `Tools:`, `Text pages:`, `Design system:`), a body naming every test changed on purpose and every design-system file touched, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, then `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 16). Run integration tests in a separate detached worktree, never in the worktree being merged into (phase 1 ruling: a merge must not race a running Gradle).

## Review Focus

- **Counters with a live set, a guessed live set, a Smogon set, the Sample, an edited build or no usage at all:** the closed set line never says "Most used set" for live data, a guess carries the Guess tag, and the source line shows while the set is closed. Owned by Task 14 (`theClosedSetSaysWhereItCameFrom`).
- **The picker with no usage file, in Singles, with a tournament order that failed, or scrolled down:** the short source line says the right thing or nothing, and Best fit shows only under today's four conditions. Owned by Task 9 (`bestFitOnlyWhenANewOrderWaits`, `eachOrderNamesItsColumn`).
- **KO odds on a short window or at 1.3× text:** the pinned result never takes the screen; below the height rule it scrolls with the page. Owned by Task 12 (`theResultPinsOnlyWhereThereIsRoom`).
- **A dual-type quiz (six answers) at 360 dp × 1.3×, and an answer tapped:** six tiles in a 2 × 3 grid; right and wrong differ by edge, glyph and word, not colour alone; the explanation stays. Owned by Task 13 (`oneWordPairAndTwoColumns`).
- **History across midnight, in another year, in 12-hour time or another time zone:** the day heading and the row's clock always agree with today's `timeLabel`. Owned by Task 3 (`dayAndClockSplitTheTimeLabel`).
- **Pages that look fine in tests but not on a phone:** a bottom bar that fills the screen, a strip squashed to a sliver, text cut off. Owned by Task 16's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Text pages · 2 Menus and the team-sheet picker · 6 Team sheet and the bottom bar | 1: `feature/dex/AbilityPage.kt`, `feature/dex/ItemPage.kt`, `feature/settings/LegalScreen.kt` · 2: `page/TeamMenu.kt`, `feature/pro/ProHubScreen.kt`, `ds/components/ActionSheet.kt` · 6: `feature/export/TeamSheetScreen.kt`, `ds/components/BottomActionBar.kt` (new) |
| B | 3 History · 4 Battle plan and Meta check · 5 Weakness sheet and full-name line | 3: `feature/teams/history/HistoryScreen.kt`, `TeamDiff.kt` · 4: `feature/battle/PlannerScreen.kt`, `PlannerViewModel.kt`, `MetaCheckScreen.kt`, `BattleLogic.kt`, `ds/components/EmptyState.kt` · 5: `page/DefenseTab.kt`, `page/TypeTiles.kt`, `page/TeamPage.kt`, `ds/components/PixelTopAppBar.kt` |
| C | 7 Match log and Match stats · 9 Pokémon picker · 10 Find by matchup and My Pokémon | 7: `ranked/MatchLogScreen.kt` (`MatchLogContent` 222–281), `ranked/MatchStatsScreen.kt`, `ranked/MatchStats.kt`, `ranked/RankedRows.kt` (new) · 9: `page/PokemonPicker.kt`, `page/PickerFilters.kt` (new) · 10: `feature/teams/weakness/MatchFinderScreen.kt`, `feature/collection/CollectionScreen.kt` |
| D | 8 Add match and Season goals · 11 Best 6 · 12 KO odds | 8: `ranked/MatchLogScreen.kt` (`MatchEditContent` 404 on), `ranked/SeasonsScreen.kt`, `ranked/Seasons.kt` · 11: `feature/teams/brainui/BestSixScreen.kt` · 12: `prep/KoOddsScreen.kt`, `prep/PrepLogic.kt` |
| E | 13 Drills · 14 Counters results · 15 Add goal sheet | 13: `feature/drills/DrillsScreen.kt`, `feature/drills/QuizCard.kt` · 14: `feature/teams/CounterScreen.kt` · 15: `prep/OptimizerScreen.kt` (`AddGoalSheet` 284 on) |
| F | 16 Full gate and the pictures | none |

Merge a wave's branches into `redesign-p10` one at a time (whole unit-test suite after each merge) before the next wave. Wave order carries the dependencies: `BottomActionBar` (A) before Tasks 8, 9, 11; `EmptyState(body = null)` (B) before Task 10; Task 7's `RankedRows.kt` and its half of `MatchLogScreen.kt` (C) before Task 8.

## Tests that pin the old look

- Changed on purpose, additions only (Q119: split in the UI, old strings for TalkBack, tests added): `test/feature/teams/history/TeamDiffTest` (Task 3), `test/feature/ranked/SeasonsTest` (Task 8), `test/feature/prep/PrepLogicTest` (Task 12). Their existing assertions stay as they are.
- `HomeViewModelTest.filteredCountShowsHowManyWereCut` (spec's phase-10 list) was handled by phase 4 (moved to `SearchLogicTest.groupCountShowsHowManyWereCut`).
- No other test pins these screens' look. Checked: `BattleViewModelTest` reads `PICK_THEIRS` by name (its new value passes), `BadgesAndMenusTest` (one destructive row, Tools `opensList`: both kept), `TeamPageLogicTest` (menu labels and order kept), `LegalPagesTest` (parse output unchanged; only the screen skips the H1), `TypographyTest` ("Holders · 12" is a label-fit sample, not this screen), `QuizTest` (options stay 4 or 6).

---

### Task 1: Text pages — Ability, Item, Terms, Privacy (frames 102, 103, 130, 131; X7, Q120)

**Files:**
- Modify: `feature/dex/AbilityPage.kt`, `feature/dex/ItemPage.kt` (`ItemContent` 104), `feature/settings/LegalScreen.kt` (`LegalContent` 73)
- Test: create `test/feature/dex/DexPagesStillPlacedTest.kt`, `test/feature/settings/LegalLayoutTest.kt`

Today (code): Ability page: name (`title`), tag, description, `SectionHeader("Holders · N")`, `PokemonListRow`s with "Hidden" + eye-off icon. Item page: `ItemTile(hero)` + name, tag, description, `SectionHeader("Top users[ · N]")`, `BestSourceLine`, "No top users yet." or rows with the share and "SETS". Legal: every block drawn, the `# Terms`/`# Privacy` H1 as a `titleLarge` heading.

**Interfaces:**
- Consumes: phase 4 `SearchGroupHeader(label: String, count: Int, modifier: Modifier = Modifier)` (eyebrow label, count in `numberDense` muted, 36 dp, 1 dp `outline` under it); phase 5 `PokemonListRow(…, size = RowSize.Dex, numberColumn = true)`; `ItemTile(id, megaTypes, modifier, size)`; `BestSourceLine`; `NotInChampionsTag()`; phase 1 type styles `headline`, `bodyLarge`, `textBody` (16/24), `textHeading` (18/24).
- Produces:
  - `internal fun shownLegalBlocks(blocks: List<LegalBlock>): List<LegalBlock>` = `blocks.filterNot { it is LegalBlock.Heading && it.level == 1 }` (the top bar already says Terms or Privacy)
  - `internal fun isEffectiveLine(text: String): Boolean` = `text.startsWith("Effective ")`

Look:
- Ability page (html 102): the name in `pokiType.headline` (heading); `NotInChampionsTag()` when not in Champions; the description in `pokiType.bodyLarge` with `lineHeight = 24.sp` (or "No description yet."); `SearchGroupHeader("Holders", holders.size)`; "No Champions Pokémon can have it yet." (`body`, `onSurfaceVariant`, `heightIn(min = 48.dp)`) when empty; else one `PokemonListRow(num, name, types, sprite, size = RowSize.Dex, numberColumn = true, trailingValue = "Hidden"/null, trailingIcon = PixelIcons.eyeOff/null, onClick)` per holder with `PixelDivider()` (the eye icon and the word stay, Q79).
- Item page (html 103): a Row (gap 12): a 56 dp box (c4, `pokiColors.raisedFill` fill, 1 dp `outline`) holding `ItemTile(id, megaTypes, size = 44.dp)`, then the name in `headline`; tag; description in `bodyLarge` line 24. With real usage: `SearchGroupHeader("Top users", users.size)`; "No top users yet." (`body` muted, `heightIn(min = 48.dp)`) or the rows (`PokemonListRow(…, size = RowSize.Dex, numberColumn = true, trailingValue = shareText(share), trailingLabel = "SETS")` + divider); then `BestSourceLine(best, selectedRegulation = data.regulation)` **under** the list ("the credit under it"). `HelpInTopBar(ITEM_USAGE_HELP)` as today.
- Legal (html 130/131, Q120 a): `LazyColumn` with 4 dp top, `screenPadding()` sides, 6 dp gap, over `shownLegalBlocks(blocks)`: a paragraph with `isEffectiveLine` in `pokiType.body` `onSurfaceVariant`; other paragraphs and bullets in `pokiType.textBody` (16/24); level-2+ headings in `pokiType.textHeading` (18/24) with 12 dp extra top space, heading semantics; bullets with a square `"▪"` marker and 18 dp indent. `LegalText` (the first link underlined, the line clickable, min 48) unchanged. No cards.

- [ ] **Step 1: Write the failing tests**

```kotlin
// LegalLayoutTest
@Test fun theScreenSkipsOnlyTheTitle() {
    val blocks = parseLegal("# Terms\n\nEffective 21 December 2026\n\n## Not affiliated\n\n- one\n")
    assertEquals(listOf(LegalBlock.Paragraph("Effective 21 December 2026"), LegalBlock.Heading(2, "Not affiliated"), LegalBlock.Bullet("one")), shownLegalBlocks(blocks))
}
@Test fun theDateLineIsQuiet() { assertTrue(isEffectiveLine("Effective 21 December 2026")); assertFalse(isEffectiveLine("Wardeko is free and unofficial.")) }
// DexPagesStillPlacedTest
@Test fun abilityPageKeepsEveryPart() {
    for (piece in listOf("Ability not found", "It may have left the game data.", "NotInChampionsTag()", "No description yet.", "\"Holders\"",
        "No Champions Pokémon can have it yet.", "PixelIcons.eyeOff", "\"Hidden\"", "legalHolders(")) assertTrue("AbilityPage lost $piece", piece in ability)
}
@Test fun itemPageKeepsEveryPart() {
    for (piece in listOf("Item not found", "HelpInTopBar(ITEM_USAGE_HELP)", "NotInChampionsTag()", "No description yet.", "\"Top users\"",
        "No top users yet.", "shareText(", "\"SETS\"", "BestSourceLine(", "rememberBestUsage(")) assertTrue("ItemPage lost $piece", piece in item)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.settings.LegalLayoutTest" --tests "app.pokihelp.feature.dex.DexPagesStillPlacedTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `LegalPagesTest`, `NoticesTest`, `DexPagesTest`, `DexListLogicTest`, `LiveUsageScreensTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Text pages: ability and item pages as description pages; legal text without the repeated title`.

---

### Task 2: Menus and the "Team sheet for" picker (frames 110, 113, 128; Q100)

**Files:**
- Modify: `ds/components/ActionSheet.kt` (one constructor, see "Shared files"), `page/TeamMenu.kt` (`teamMenu` 18, `toolsMenu` 34), `feature/pro/ProHubScreen.kt` (the sheet at 145–149; `ProHubContent` gains `data`)
- Test: create `test/feature/teams/page/TeamMenuIconsTest.kt`, `test/feature/pro/TeamSheetPickerTest.kt`

Today (code): `teamMenu` rows use glyphs (Tools `PixelIcons.bolt`, Print `PixelIcons.card`) and "Move to folder" has no chevron; `toolsMenu` "Meta check" uses `PixelIcons.meta`. "Team sheet for" is an `ActionSheet` of team-name rows with the teams glyph.

**Interfaces:**
- Consumes: phase 1 `ActionSheet`, `PixelBottomSheet(onDismissRequest, modifier, title, content)`, `SpriteSlot`, `Sprites.inline` (32 dp), `PixelDivider`, `breakAfterHyphen`.
- Produces:
  - `SheetAction(label, meaning: IconMeaning, detail: String?, opensList: Boolean, onClick)` (ds).
  - `internal fun teamSheetRowSpoken(name: String, members: List<String>): String` = `"$name: ${members.joinToString(", ")}"`, or `"$name: no Pokémon yet"` when `members` is empty.
  - `ProHubContent(sections, teams, onOpen, modifier, data: GameData? = null)` (sprites only when `data` is set; previews pass none).

Look:
- Team menu (html 110; labels, details, order and flags otherwise unchanged): Tools → `SheetAction("Tools", IconMeaning.AllTools, "Battle plan, Meta check, Team sheet, Track a battle", opensList = true)`; "Move to folder" gets `opensList = true` (a second list opens); Print → `SheetAction("Print", IconMeaning.TeamSheet, "The team sheet or a cheat sheet")`. Delete stays red, last, with the cross.
- Tools sheet (html 113): "Meta check" → `SheetAction("Meta check", IconMeaning.Meta, "This team against top teams", onMetaCheck)`; the others unchanged.
- "Team sheet for" (html 128): a `PixelBottomSheet(title = "Team sheet for")` of team rows instead of the `ActionSheet`. Row: whole-row button (`heightIn(min = 56.dp)`, padding 8 dp top / 4 dp bottom, contentDescription `teamSheetRowSpoken(name, member names)`): `breakAfterHyphen(t.name)` in `pokiType.body` SemiBold, then a `FlowRow` (gap 4) of the six slots — `SpriteSlot(…, Sprites.inline)` in a c2 slab for each filled slot, a 32 dp `background`-filled c4 tile with the plus glyph for each empty slot (decorative, Q100, no semantics of its own); `PixelDivider()` between rows. Tap → `onOpen(Routes.teamSheet(t.id))`. No teams: one row "Make a team first" with the plus glyph and "Team sheets print a saved team." → `onOpen(Routes.TEAMS)`. `ProHubScreen` passes `data`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// TeamMenuIconsTest
@Test fun theMenusUseTheDrawnIconsAndChevrons() {
    val menu = teamMenu(canRedo = false, note = "", folder = null) {}
    val tools = menu.first { it.label == "Tools" }
    assertEquals(IconMeaning.AllTools, tools.meaning); assertTrue(tools.opensList)
    assertTrue(menu.first { it.label == "Move to folder" }.opensList)
    assertEquals(IconMeaning.TeamSheet, menu.first { it.label == "Print" }.meaning)
    assertEquals(IconMeaning.Meta, toolsMenu("t1", {}, {}, {}).first { it.label == "Meta check" }.meaning)
}
// TeamSheetPickerTest
@Test fun eachTeamRowNamesItsPokemon() {
    assertEquals("Rain Balance: Pelipper, Archaludon", teamSheetRowSpoken("Rain Balance", listOf("Pelipper", "Archaludon")))
    assertEquals("Team 1: no Pokémon yet", teamSheetRowSpoken("Team 1", emptyList()))
}
@Test fun thePickerKeepsItsChoices() {
    for (piece in listOf("Team sheet for", "Make a team first", "Team sheets print a saved team.", "Routes.teamSheet(", "Routes.TEAMS", "breakAfterHyphen("))
        assertTrue("ProHubScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.page.TeamMenuIconsTest" --tests "app.pokihelp.feature.pro.TeamSheetPickerTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `BadgesAndMenusTest`, `TeamPageLogicTest`, `ProHubTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Team pages: drawn menu icons, folder chevron; team sheet picker with sprites` (body: "Design system: SheetAction gains a meaning + opensList constructor.").

---

### Task 3: History, one card per day (frame 112; X10, Q119, Q121)

**Files:**
- Modify: `feature/teams/history/TeamDiff.kt` (beside `timeLabel` 92), `feature/teams/history/HistoryScreen.kt` (`HistoryContent` 113, `VersionRow` 163, `rememberTimeLabel` 105)
- Test: `test/feature/teams/history/TeamDiffTest.kt` (tests added), create `test/feature/teams/history/HistoryStillPlacedTest.kt`

Today (code): one `PixelCard` per version: the time (`cardTitle`) and a tag badge (star + name, or clock + kind word), the first change, "+ N more changes" or "The oldest saved version", and a more button.

**Interfaces:**
- Produces (`TeamDiff.kt`, pure):
  - `fun dayLabel(at: Long, now: Long, zone: ZoneId): String` — "Today", "Yesterday", "12 Dec", or "30 Dec 2025" in another year (the day part of `timeLabel`).
  - `fun clockLabel(at: Long, zone: ZoneId, is24h: Boolean): String` — "14:32" or "2:32 PM" (the clock part).
  - `fun versionTitle(changes: List<String>, isOldest: Boolean, kind: String): String` = `changes.firstOrNull() ?: if (isOldest) "The oldest saved version" else kindWord(kind)`.
  - `fun versionLine(clock: String, tag: String, moreChanges: Int): String` = `"$clock · $tag"` plus `" · + $moreChanges more change"` (or `"changes"` when more than 1) when `moreChanges > 0`.
  - `fun versionDays(versions: List<TeamVersion>, now: Long, zone: ZoneId): List<Pair<String, List<TeamVersion>>>` — consecutive groups by `dayLabel`, keeping the newest-first order.
  - `timeLabel` unchanged (TalkBack, the menu title, the restore snackbar keep it).
- `HistoryContent(…, label, day: (Long) -> String = rememberDayLabel(), clock: (Long) -> String = rememberClockLabel())`.

Look (html 112-team-history; Q119 a, Q121 a):
- Per day: the day heading (`pokiType.cardTitle`, line 32 dp, heading semantics), then one `PixelCard` holding that day's rows with `PixelDivider()` between them.
- Row: `heightIn(min = 64.dp)`, 8 dp vertical padding, gap 10: a 20 dp leading glyph in `onSurfaceVariant` (`PixelIcons.starFilled` for a named version, `appIconVector(IconMeaning.Restore)` for "restore"/"before-restore" kinds, `PixelIcons.clock` otherwise); a Column (weight 1): `versionTitle(…)` in `pokiType.body` SemiBold (spoken through `spokenArrows`), then `versionLine(clock(v.at), v.label ?: kindWord(v.kind), changes.size - 1)` in `body` `onSurfaceVariant`; then today's trailing control ("Pick" while comparing, else the more button, now labelled "Actions for <time>" with `label(v.at)`). The merged row reads `"${label(v.at)}, ${tag}, ${title}"`.
- The compare banner, the error line, the empty state, the menu sheet and the name sheet are unchanged.

- [ ] **Step 1: Write the failing tests** (in `TeamDiffTest`, same fixtures as `timeLabels`: Europe/London, now 2026-12-14 18:00)

```kotlin
@Test fun dayAndClockSplitTheTimeLabel() {
    assertEquals("Today", dayLabel(at("2026-12-14T14:32"), now, london)); assertEquals("14:32", clockLabel(at("2026-12-14T14:32"), london, true))
    assertEquals("2:32 PM", clockLabel(at("2026-12-14T14:32"), london, false))
    assertEquals("Yesterday", dayLabel(at("2026-12-13T09:10"), now, london))
    assertEquals("12 Dec", dayLabel(at("2026-12-12T14:32"), now, london)); assertEquals("30 Dec 2025", dayLabel(at("2025-12-30T08:05"), now, london))
    assertEquals("Today", dayLabel(at("2026-12-14T15:30"), now, ZoneId.of("Asia/Tokyo")))
    for (t in listOf("2026-12-14T14:32", "2026-12-13T09:10", "2026-12-12T14:32")) {
        val sep = if (dayLabel(at(t), now, london) in setOf("Today", "Yesterday")) " " else ", "
        assertEquals(timeLabel(at(t), now, london, true), dayLabel(at(t), now, london) + sep + clockLabel(at(t), london, true))
    }
}
@Test fun aRowSaysWhatChangedThenWhen() {
    assertEquals("Garchomp: item Life Orb → Choice Scarf", versionTitle(listOf("Garchomp: item Life Orb → Choice Scarf", "x"), false, "edit"))
    assertEquals("The oldest saved version", versionTitle(emptyList(), true, "opened"))
    assertEquals("Restored", versionTitle(emptyList(), false, "restore"))
    assertEquals("6:51 PM · Edited · + 3 more changes", versionLine("6:51 PM", "Edited", 3))
    assertEquals("5:39 PM · Opened", versionLine("5:39 PM", "Opened", 0))
    assertEquals("9:00 · Before the Rain swap · + 1 more change", versionLine("9:00", "Before the Rain swap", 1))
}
```
(Use the existing test's helpers for `at`, `now` and the zone, or add them in the same style.) Plus `versionDays` with three versions on two days gives two groups in newest-first order. `HistoryStillPlacedTest`: `HistoryScreen.kt` keeps "Pick a version to compare with, or compare with now", "Compare now", "Some earlier versions couldn't be read.", "No versions yet", "Teams couldn't be read", "Team not found", "starFilled", "IconMeaning.Restore", "Make this the current team.", "Give this version a name so it is easy to find.", "Name this version", "Remove name", "spokenArrows(".

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.history.*"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 (with `HistoryViewModelTest`), expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Team pages: one history card per day, what changed first` (body: "Changed on purpose (added): TeamDiffTest.dayAndClockSplitTheTimeLabel, aRowSaysWhatChangedThenWhen, versionDays test (Q119).").

---

### Task 4: Battle plan and Meta check (frames 115, 116, 116b; X19, X20, Q127)

**Files:**
- Modify: `ds/components/EmptyState.kt` (nullable body), `feature/battle/PlannerViewModel.kt` (`PICK_THEIRS` 53), `feature/battle/PlannerScreen.kt` (`PlannerContent` 103, `OpponentTile` 170), `feature/battle/MetaCheckScreen.kt` (`MetaCheckContent` 73, `MatchupCard` 100), `feature/battle/BattleLogic.kt` (one function added)
- Test: create `test/feature/battle/BattleScreensTest.kt` (`BattleLogicTest`, `BattleViewModelTest` unchanged)

**Interfaces:**
- Produces:
  - `const val PICK_THEIRS = "Choose at least one of their Pokémon"` (Q127 a: the design's text, one shared constant; `BattleViewModelTest` reads it by name).
  - `fun metaCheckTone(good: Int, bad: Int): StatusTone?` = `BAD` when `bad > good`, `GOOD` when `good > bad`, else null.
  - `EmptyState(pose, title, body: String?, modifier, action)` (ds).

Look:
- Battle plan (html 115): the team dropdown (`TeamPickerRow`, no card); `SectionCard("Their team")` (Clear button as today) holding the six opponent tiles, now `heightIn(min = 52.dp)` and spread with `Arrangement.SpaceBetween` on one row when `TILE_MIN_ONE_ROW` fits (today's rule, else two rows of three); under the card the "Meta team" `PickerField` (value "Load one" or the name, opening today's sheet) and `theirBuildsLine(source)` (`body` muted). When `state.message == PICK_THEIRS`: `EmptyState(BittoPose.Thinking, PICK_THEIRS, body = null)` where the plan will appear; other messages keep their `ReasonLine`. The Bring, Matchups and Other options cards are unchanged.
- Meta check (html 116): a hero `PixelCard(kind = CardKind.Hero, band = …)` with band `errorContainer` for `BAD`, `pokiColors.successContainer` for `GOOD`, `outlineVariant` for null (frame padding 10 12 12 18, gap 6): `teamLabel(name)` (`body` muted); the summary (`metaSummary`, e.g. "1 good, 8 even, 3 bad") in `pokiType.headline`; a strip of one mark per matchup in card order (`sortedMatchups`: Bad, Even, Good; X20): a Row of `Modifier.weight(1f).heightIn(min = 20.dp)` boxes, gap 2, filled `errorContainer`/`warningContainer`/`successContainer` with the warn/minus/check glyph, 1 dp `outline`, `clearAndSetSemantics {}` (the headline speaks); then `metaCheckIntro` (`body` muted), `SampleTag` when sample, and the message line when present.
- Matchup card: `PixelCard`, padding 10 12: a Row (gap 12): a Column (weight 1, gap 6) of the verdict `StatusBadge` (Good check / Even minus / Bad warn, as today) and the team name (`cardTitle`, wraps); then `PixelButton("Plan", style = Secondary, spokenText = "Plan this battle against <name>, <label>")` (a normal button, not gold). Under it six 36 dp c2 slab sprites (gap 6, 8 dp vertical padding), `SampleTag` when sample, `ReasonList(max = 2)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun theHintIsTheDesignsShortText() = assertEquals("Choose at least one of their Pokémon", PICK_THEIRS)
@Test fun theHeroLeansToTheBiggerSide() {
    assertEquals(StatusTone.BAD, metaCheckTone(good = 1, bad = 3)); assertEquals(StatusTone.GOOD, metaCheckTone(good = 3, bad = 1))
    assertNull(metaCheckTone(2, 2)); assertNull(metaCheckTone(0, 0))
}
@Test fun battleScreensKeepEveryPart() {
    for (piece in listOf("TeamPickerRow(", "Their team", "Clear their team", "Meta team", "Load one", "theirBuildsLine(", "EmptyState(BittoPose.Thinking, PICK_THEIRS",
        "No teams yet", "Bring ", "Lead with", "In the back", "Leave at home", "Matchups", "Other options", "SpeciesPickerSheet(")) assertTrue("PlannerScreen lost $piece", piece in planner)
    for (piece in listOf("metaCheckIntro(", "SampleTag(", "Plan this battle against", "ReasonList(", "sortedMatchups(", "metaSummary(")) assertTrue("MetaCheckScreen lost $piece", piece in metaCheck)
}
```
(If the screen reads the summary through `state.summary` rather than calling `metaSummary(` itself, guard `state.summary` instead and say so.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.battle.*"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 (with `BattleLogicTest`, `BattleViewModelTest`), expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Battle: plan hint as an empty state; meta check score with a strip of marks` (body: "Design system: EmptyState body may be null.").

---

### Task 5: Weakness sheet and the full-name line (frames 117, 120; X11, X23, Q122, Q125)

**Files:**
- Modify: `ds/components/PixelTopAppBar.kt` (`onTitleCut`, see "Shared files"), `page/TypeTiles.kt` (add `ExposureRow`; `MemberRow` stays for the offense sheet), `page/DefenseTab.kt` (the sheet, lines 73–86), `page/TeamPage.kt` (`TeamBar` 198, the page column)
- Test: create `test/feature/teams/page/TeamSheetsLayoutTest.kt`

**Interfaces:**
- Consumes: `MultiplierBadge(m, modifier, small)` (`feature/typechart`), `TypeSheet(type, title, onDismiss, content)`, `defenseCounts`, `coveredBy`, `Exposure` (`multiplier`, `note`), `exposureTone`.
- Produces:
  - `internal fun exposureWord(m: Double): String` = "Weak" (> 1), "Neutral" (= 1), "Resists" (> 0), "Immune" (0) — today's inline rule, moved.
  - `@Composable internal fun ExposureRow(form: Species, note: String?, multiplier: Double, tone: StatusTone, spoken: String)`
  - `internal fun fullNameLine(name: String, titleCut: Boolean): String?` = `teamTitle(name)` when `titleCut`, else null (in `TeamPage.kt`, beside the private `teamTitle`).
  - `TeamBar(name, onBack, onTitleCut: (Boolean) -> Unit = {}, actions)`.

Look:
- Weakness sheet (html 117; Q122 a): header as today (`TypeIcon` 32 + "<Type> attacks"); the note line `"${defenseCounts(tile)}. ${coveredBy(tile)}"` in `pokiType.bodyLarge` (kept); one `ExposureRow` per member in today's order (weakest first): `heightIn(min = 56.dp)`, gap 12: `SpriteSlot(…, Sprites.row)`; a Column (weight 1): the name (`body` SemiBold) and the note (`body` muted) when set; `MultiplierBadge(multiplier)`; a 76 dp column with the tone glyph (warn / status / shield / `PixelIcons.immune`) and `exposureWord(multiplier)` (`body`); `PixelDivider()` after each. Spoken as today ("name, N times damage, word, note"). "Find fixes" stays at the bottom (Secondary, full width, 12 dp above).
- Full-name line (html 120; Q125 b: whenever the title is cut, not only for tournament copies): `TeamBar` passes `onTitleCut` to `PixelTopAppBar`; `TeamPage` keeps `var titleCut by remember { mutableStateOf(false) }` and, when `fullNameLine(name, titleCut)` is not null, draws it as the first line under the bar (`pokiType.cardTitle`, `screenPadding()` sides, wraps, `clearAndSetSemantics {}`: the bar's title already speaks the full name).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun theWordFollowsTheMultiplier() {
    assertEquals(listOf("Weak", "Weak", "Neutral", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 1.0, 0.5, 0.25, 0.0).map(::exposureWord))
}
@Test fun theFullNameShowsOnlyWhenTheBarCutsIt() {
    assertEquals("Charity Christmas M-D VGC Tournament ($100 Prize) · 2nd", fullNameLine("Charity Christmas M-D VGC Tournament (\$100 Prize) · 2nd", true))
    assertNull(fullNameLine("Rain Balance", false)); assertEquals("Untitled team", fullNameLine("  ", true))
}
@Test fun theSheetKeepsItsParts() {
    for (piece in listOf("defenseCounts(", "coveredBy(", "ExposureRow(", "Find fixes", "Fixes for ", "onOpenWeakness(")) assertTrue("DefenseTab lost $piece", piece in defense)
}
```
(The first expected string in Kotlin needs `\$` too: write both as `"…(\$100 Prize) · 2nd"`.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.page.TeamSheetsLayoutTest"`

- [ ] **Step 3: Implement** (`TeamBar` keeps phase 3's back, Undo and More)

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.teams.page.*` (`DefensePartTest`, `TypeTilesTest`, `TeamPageLogicTest`), `TopBarFitTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Team pages: weakness rows with multiplier and word columns; full name when the bar cuts it` (body: "Design system: PixelTopAppBar reports a cut title.").

---

### Task 6: Team sheet and the bottom action bar (frames 118, 118b, 118 dark; X8)

**Files:**
- Create: `ds/components/BottomActionBar.kt`
- Modify: `feature/export/TeamSheetScreen.kt` (`TeamSheetScreen` content 133–255, `SheetOptions` 260, `Preview` 277)
- Test: create `test/feature/export/TeamSheetStillPlacedTest.kt`

**Interfaces:**
- Produces: `@Composable fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit)` — a full-width Row, `pokiColors`/`colorScheme.surfaceContainerLow` fill, a 1 dp `outline` line along its top edge, `heightIn(min = 88.dp)`, padding start 16, top 8, end 16, bottom 24 dp, gap 8, children aligned to the top. Children size with `weight(1f)` only (never `fillMaxHeight`). The caller places it at the bottom of a `Box` over its scrolling content and pads that content by the bar's measured height (`onSizeChanged`) plus `Spacing.lg`.

Look (html 118, 118b; 118 dark):
- Options without a card: `SegmentedControl(listOf("Open sheet", "Full sheet"))`; the description line (`body` muted); `SwitchRow("Add cheat sheet page", "Speed tiers and key calcs against the most used Pokémon.")`; when on, the Sample tag and the notes as today; `PixelTextBox(player, "Name on sheet", "Name on sheet (optional)")`; "Printed on the sheet only. It isn't saved." (`body` muted).
- Preview: today's image, aspect 595/842 (A4, X8 is only the drawing), `widthIn(max = 560.dp)`, inside a 1 dp `outline` frame whose fill is `Color.White` in light and dark ("the paper stays white: it shows what comes out of the printer"); the skeleton while building; the "Couldn't make the sheet" note on failure; then "The cheat sheet pages come after this one in the PDF." when the cheat page is on.
- `BottomActionBar { PixelButton("Save PDF", …, Modifier.weight(1f), icon = download, enabled = ready); PixelButton("Image", …, Modifier.weight(1f), style = Secondary, icon = ShareIcons.image, spokenText = "Image of page 1") }` pinned at the bottom; the snackbar host sits above the bar. The image sheet and the messages are unchanged.

- [ ] **Step 1: Write the guard (failing)**

```kotlin
@Test fun theSheetScreenKeepsEveryPart() {
    for (piece in listOf("Open sheet", "Full sheet", "Adds nature and Stat Points to each Pokémon.", "Species, item, ability and moves: what an open team sheet shows.",
        "Add cheat sheet page", "Speed tiers and key calcs against the most used Pokémon.", "SampleTag(", "No meta data yet, so the speed tiers list your team only.",
        "calcNote(", "Name on sheet (optional)", "Printed on the sheet only. It isn't saved.", "Couldn't make the sheet. Go back and try again.",
        "The cheat sheet pages come after this one in the PDF.", "Save PDF", "Image of page 1", "Save image", "Share image", "SAVE_FAILED",
        "This phone has no file picker.", "No Pokémon yet", "BottomActionBar(", "Color.White"))
        assertTrue("TeamSheetScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.export.TeamSheetStillPlacedTest"`

- [ ] **Step 3: Implement** the bar, then the screen.

- [ ] **Step 4: Run Step 2 plus `CheatSheetTest`, `SheetLayoutTest`, `ControlSizesTest`, `LiveUsageScreensTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Export: team sheet options without a card, white paper, pinned Save PDF and Image` (body: "Design system: new BottomActionBar.").

---

### Task 7: Match log and Match stats (frames 125, 119)

**Files:**
- Create: `ranked/RankedRows.kt` (`ToolLinkRow`, shared with Task 8)
- Modify: `ranked/MatchLogScreen.kt` (`MatchLogContent` 222–272 only), `ranked/MatchStatsScreen.kt` (`MatchStatsContent` 112, the "Overall" card and the empty state), `ranked/MatchStats.kt` (helpers below)
- Test: create `test/feature/ranked/RankedHeadersTest.kt`

**Interfaces:**
- Produces:
  - `const val NO_MATCHES_TITLE = "No matches yet"`; `const val NO_MATCHES_BODY = "Log a match after you play, or use the battle tracker."` (`MatchStats.kt`; both screens use them, "the empty state is shared").
  - `fun statsContext(format: BattleFormat, allFormats: Boolean, teamName: String?): String` = `"Overall · ${if (allFormats) "All formats" else formatWord(format)} · ${teamName ?: "All teams"}"`.
  - `@Composable internal fun ToolLinkRow(icon: IconMeaning, title: String, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier)` — `heightIn(min = 48.dp)`, gap 12, a 32 dp icon column with `AppIcon(icon, null, size = AppIconSize.header)`, the title in `body` SemiBold (weight 1), the chevron; one button.

Look:
- Match log (html 125): `SegmentedControl(listOf(formatWord(format), "All formats"))` full width (replaces the two chips); a hero `PixelCard(kind = Hero, band = outlineVariant)` (padding 10 12 12 18, gap 8) with `headerText(winLoss)` in `pokiType.headline`, today's near-cap, error (+ start fresh) and unreadable badges, `MatchTeamRow` (phase 7's dropdown), and full-width gold "Add match" (plus, shorter "Add"); then one `PixelCard` of `ToolLinkRow`s with `PixelDivider()` between: "Stats" (`IconMeaning.MatchStats`), "Season goals" (`IconMeaning.Seasons`), "Track battle" (`IconMeaning.Tracker`, spoken "Track a battle", only when `TRACKER_READY`). Empty: `EmptyState(BittoPose.Happy, NO_MATCHES_TITLE, NO_MATCHES_BODY)`. Match rows unchanged.
- Match stats (html 119): the hero `PixelCard(kind = Hero, band = outlineVariant)` (padding 10 12 10 18): `headerText(…)` in `headline`; `statsContext(format, allFormats, team name)` (`body` muted); `SegmentedControl(listOf(formatWord(format), "All formats"))`; `MatchTeamRow` under today's condition. Empty: `EmptyState(BittoPose.Happy, NO_MATCHES_TITLE, NO_MATCHES_BODY)`. The other cards, `HelpInTopBar(StatsHelp)` and the honesty notes are unchanged.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun theStatsHeaderSaysWhatIsCounted() {
    assertEquals("Overall · Doubles · Rain Balance", statsContext(BattleFormat.DOUBLES, false, "Rain Balance"))
    assertEquals("Overall · All formats · All teams", statsContext(BattleFormat.DOUBLES, true, null))
    assertEquals("Overall · Singles · All teams", statsContext(BattleFormat.SINGLES, false, null))
}
@Test fun bothScreensShareTheEmptyState() {
    assertEquals("No matches yet", NO_MATCHES_TITLE); assertEquals("Log a match after you play, or use the battle tracker.", NO_MATCHES_BODY)
    assertTrue("NO_MATCHES_BODY" in log && "NO_MATCHES_BODY" in stats)
}
@Test fun theLogAndStatsKeepEveryPart() {
    for (piece in listOf("All formats", "headerText(", "nearCapText(", "Couldn't read the log. Nothing was changed.", "unreadable, kept as they are", "MatchTeamRow(",
        "Add match", "Season goals", "Track a battle", "TRACKER_READY", "matchTeamLine(")) assertTrue("MatchLogScreen lost $piece", piece in log)
    for (piece in listOf("HelpInTopBar(StatsHelp)", "By team", "By team version", "Worst matchups", "Their Pokémon", "My leads", "Their leads", "Small sample",
        "Shows once you have met a Pokémon at team preview 5 or more times.", "Versions come from the team's history.")) assertTrue("MatchStatsScreen lost $piece", piece in stats)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.ranked.RankedHeadersTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.ranked.*`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Ranked: record as the heading; one gold Add match; links as rows`.

---

### Task 8: Add match and Season goals (frames 138, 138b, 126; X14, X16, Q119)

**Files:**
- Modify: `ranked/MatchLogScreen.kt` (`MatchEditContent` 404 on), `ranked/SeasonsScreen.kt` (`SeasonsContent` 197), `ranked/Seasons.kt` (one function added)
- Test: `test/feature/ranked/SeasonsTest.kt` (tests added), create `test/feature/ranked/MatchEditStillPlacedTest.kt`

**Interfaces:**
- Consumes: Task 6 `BottomActionBar`; Task 7 `ToolLinkRow`; phase 4 `seasonGoalParts(text): Pair<String, String>`; `GoalProgress(text, fraction, done, toGo)`.
- Produces: `fun goalValueParts(value: String): Pair<String, String>` — when `value` starts with a digit: the first word and the rest after its space ("1 of 20" → "1" / "of 20"; "58.1% of 60% (needs 20 matches, 31 played)" → "58.1%" / "of 60% (needs 20 matches, 31 played)"); otherwise `"" to value` ("not logged of 1,700").

Look:
- Add match (html 138/138b; X16 "choices first, typing last, under one Optional line"): `SegmentedControl` of the result labels (Win, Loss, Tie); a Row of the date and time buttons (Secondary, weight 1 each, today's glyphs and spoken text); `SegmentedControl(listOf("Doubles", "Singles"))`; "Your team" dropdown (`TeamChoiceRow`, today's names incl. "(deleted)"); your Brought and Leads chip rows (labels "Brought (up to N)", "Leads (up to N)", muted); "Their six at team preview" (`body`), six tiles `heightIn(min = 52.dp)` spread `SpaceBetween` (today's spoken labels); their Brought and Leads rows; `PixelDivider()`; "Optional. Kept on this phone and in backups you make." (`body` muted); the fields with their labels above: rating (today's label, placeholder and number keyboard), "Opponent name", "Note" (multiline, `heightIn(min = 96.dp)`). `BottomActionBar { PixelButton("Save", weight 1, icon = check); if (existing) PixelButton("Delete", weight 1, style = Secondary, spokenText = "Delete this match") }`. Sheets, back handling and messages unchanged.
- Season goals (html 126; Q119 a): a hero `PixelCard(kind = Hero, band = pokiColors.value)` (padding 8 12 12 18, gap 8): a Row of a Column (weight 1) with the season name (`pokiType.title`) and `"${daysLeftText} · $start to $end"` (`body` muted, was `numberDense`) and the "More for <name>" icon button; per goal a clickable Column (min 48): a Row (space-between, baseline) of the label (`body` SemiBold) and the value — `goalValueParts(rest)` as the number in `pokiType.numberMid` then the rest in `body` muted — where `(label, rest) = seasonGoalParts(p.text)`; the "Done" badge when done; the bar (`PixelProgressBar(fraction)`). The goal's merged semantics read `p.text` (plus "Done"). Then the "Log rating" gold / "Add goal" secondary row. The reminder is its own `SectionCard(null)` (switch, notifications-off badge and button). "Match log" is a `ToolLinkRow(IconMeaning.MatchLog, "Match log", …)` in a card. No-season card, Other seasons and every sheet unchanged.

- [ ] **Step 1: Write the failing tests**

```kotlin
// SeasonsTest (added)
@Test fun aGoalSplitsIntoLabelNumberAndRest() {
    assertEquals("1" to "of 20", goalValueParts("1 of 20"))
    assertEquals("58.1%" to "of 60% (needs 20 matches, 31 played)", goalValueParts("58.1% of 60% (needs 20 matches, 31 played)"))
    assertEquals("" to "not logged of 1,700", goalValueParts("not logged of 1,700"))
    assertEquals("1,540" to "of 1,700", goalValueParts("1,540 of 1,700"))
    val (label, rest) = seasonGoalParts("Wins 18 of 30")
    assertEquals("Wins", label); assertEquals("18" to "of 30", goalValueParts(rest))
}
// MatchEditStillPlacedTest
@Test fun addMatchKeepsEveryField() {
    for (piece in listOf("Their six at team preview", "Add their Pokémon", "Brought (up to", "Leads (up to", "Optional. Kept on this phone and in backups you make.",
        "Rating after the battle (optional)", "Opponent name", "Note: what won or lost it", "Delete this match", "The log is full", "Discard your changes to this match?",
        "BottomActionBar(")) assertTrue("MatchLogScreen lost $piece", piece in log)
    for (piece in listOf("No season running", "Log rating", "Add goal", "Weekly reminder", "Sundays at 18:00 with what is left to do.", "NOTIFICATIONS_OFF",
        "Open notification settings", "Other seasons", "seasonGoalParts(", "goalValueParts(", "Match log")) assertTrue("SeasonsScreen lost $piece", piece in seasons)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.ranked.*"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 (with `MatchEditTest`), expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Ranked: Add match choices first and Save pinned; season goals as label, number and bar` (body: "Changed on purpose (added): SeasonsTest.aGoalSplitsIntoLabelNumberAndRest (Q119).").

---

### Task 9: Pokémon picker (frames 137, 137b; X4, X5, X6, Q115, Q116, Q117)

**Files:**
- Create: `page/PickerFilters.kt` (the Filters sheet and the pure helpers)
- Modify: `page/PokemonPicker.kt` (`PokemonPicker` 119 layout; `AddFilterChip` 249 deleted; `FitsInfo` 275 moves behind the info button)
- Test: create `test/feature/teams/page/PickerLayoutTest.kt` (`PickerSortsTest`, `LiveEverywhereTest` unchanged)

Today (code): title; search bar; a conditional "Best fit" button; then in the list: the Order `PickerField`, a chip row (My Pokémon, Type, Move, Ability), removable search chips, the narrowed count, the info column per order; rows are `PokemonListRow` with the points and up to two `ReasonLine`s.

**Interfaces:**
- Consumes: Task 6 `BottomActionBar`; `PickSort` (`FITS`, `USED`, `WITH_THESE`, `WIN_RATE`, labels and details in `PickerSorts.kt`); `gainText`; `SourceNote`, `TypePickerSheet`, `NameFilterSheet`, `SearchFilterChips`, `ReasonLine` as today; `PixelIcons.settings` (the one-colour sliders glyph) for Filters.
- Produces:
  - `internal fun pickerValueHead(order: PickSort): String` = FITS "Points it adds", USED "Share", WITH_THESE "Teams", WIN_RATE "Win rate".
  - `internal fun bestFitShown(fitsOrder: Boolean, ready: Boolean, shownIsReady: Boolean, scrolled: Boolean): Boolean` = `fitsOrder && ready && !shownIsReady && scrolled` (today's four conditions, Q116 a).
  - `internal fun pickerFilterCount(mine: Boolean, types: Int, queryFilters: Int): Int` = `(if (mine) 1 else 0) + types + queryFilters`.
  - `@Composable internal fun PickerFiltersSheet(order: PickSort, onOrder: (PickSort) -> Unit, mine: Boolean, onMine: (Boolean) -> Unit, typesLabel: String, onTypes: () -> Unit, moveLabel: String, onMove: () -> Unit, abilityLabel: String, onAbility: () -> Unit, onClear: (() -> Unit)?, onDismiss: () -> Unit)`

Look (html 137, 137b):
- Header row (min 48): "Choose Pokémon" (`title`, heading), `PixelIconButton(PixelIcons.info, "How points work")` (opens a `PixelBottomSheet(title = "How points work")` holding today's `FitsInfo` texts), and the sheet's close.
- A Row (gap 8): `PixelSearchBar` (weight 1, "Search N Pokémon") and `PixelButton("Filters", style = Secondary, icon = PixelIcons.settings, spokenText = "Filters, N on")` (`pickerFilterCount`). Under it, when any filter is on, a `FlowRow` of the active filters as removable chips ("My Pokémon", the types, today's `SearchFilterChips(removable)`), then the narrowed count and "Show all" as today.
- Order row (min 40, hidden while the list is scrolled — `!list.canScrollBackward` — with no animation under reduced motion): "Order" (`body` muted), the current order label + chevron as a 48 dp text button opening today's Order `ActionSheet`, and at the end `pickerValueHead(order)` (`caption` 400 muted), with a 1 dp `outline` line under it.
- Short source line (Q115 a), one line under the order row: USED: today's `UsedInfo` (the "Share of … ladder teams. <label>, <month>." line, the Sample tag, or the no-numbers line); WITH_THESE / WIN_RATE: today's `o.basis`, "Few teams" badge and `SourceNote(tournamentSource(teams), TEAM_LIST_SOURCE_NOTE)` (short line, details on tap), or today's state lines; FITS: the loading and failed lines only (the ready explanation is behind "How points work").
- Rows (a private `PickerRow`): `heightIn(min = 76.dp)`, 6 dp vertical padding, gap 10, top-aligned: `SpriteSlot(…, Sprites.row)` with, when owned, a 14 dp `success` badge holding the check glyph at its bottom-end corner (1 dp `outline`); a Column (weight 1): the name (`body` SemiBold) and the number (`numberDense` 400 muted) on one line, then up to two `ReasonLine`s (tick for a met need, warning for a cost, as today), or `missingNote`; at the end the value (`gainText`, percent or tournament %) in `pokiType.numberMid` coloured `pokiColors.value`; `PixelDivider()` after. Spoken as today's row (", owned" kept).
- Filters sheet (Q117 a): `PixelBottomSheet(title = "Filters")`: eyebrow "Order" and one choice row per `PickSort` (label, detail, check on the current one); `SwitchRow("My Pokémon", null, mine)`; `PickerField("Type", typesLabel)` → today's `TypePickerSheet` (max 2); `PickerField("Move", moveLabel)` → `NameFilterSheet("Learns a move", "Move name", …)`; `PickerField("Ability", abilityLabel)` → `NameFilterSheet("Has an ability", "Ability name", …)`; "Clear all" (Secondary) when any filter is on. Labels read "Any" when unset.
- Best fit (Q116 a): `BottomActionBar { PixelButton("Best fit", …, Modifier.weight(1f), icon = PixelIcons.sparkle, spokenText = "Sort by best fit") }` inside the sheet, only when `bestFitShown(…)`.
- The picker never fetches (`passiveSurfacesDoNotFetch`).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun eachOrderNamesItsColumn() =
    assertEquals(listOf("Points it adds", "Share", "Teams", "Win rate"), listOf(PickSort.FITS, PickSort.USED, PickSort.WITH_THESE, PickSort.WIN_RATE).map(::pickerValueHead))
@Test fun bestFitOnlyWhenANewOrderWaits() {
    assertTrue(bestFitShown(fitsOrder = true, ready = true, shownIsReady = false, scrolled = true))
    assertFalse(bestFitShown(true, true, false, scrolled = false)); assertFalse(bestFitShown(true, true, shownIsReady = true, scrolled = true))
    assertFalse(bestFitShown(true, ready = false, shownIsReady = false, scrolled = true)); assertFalse(bestFitShown(fitsOrder = false, ready = true, shownIsReady = false, scrolled = true))
}
@Test fun theFiltersButtonCountsWhatIsOn() { assertEquals(0, pickerFilterCount(false, 0, 0)); assertEquals(4, pickerFilterCount(true, 2, 1)) }
@Test fun thePickerKeepsEveryPart() {
    for (piece in listOf("Choose Pokémon", "How points work", "Filters", "My Pokémon", "Learns a move", "Has an ability", "TypePickerSheet(", "SearchFilterChips(",
        "Show all", "missingNote(", "SourceNote(", "TEAM_LIST_SOURCE_NOTE", "Few teams", "SampleTag(", "There are no usage numbers for", "Counting tournament teams.",
        "Working out who fits your team.", "Suggestions are unavailable right now. Sorted by number.", "Points it adds to your team", "Species Clause",
        "You haven't marked any Pokémon in My Pokémon yet.", "Check the spelling, or show all to clear the filters.", "too few teams or matches for a win rate",
        "Best fit", "Sort by best fit", "gainText(", "ReasonLine(")) assertTrue("PokemonPicker lost $piece", piece in (picker + filters))
    assertFalse("AddFilterChip(" in picker)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.page.PickerLayoutTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `PickerSortsTest`, `LiveEverywhereTest`, `app.pokihelp.feature.teams.page.*`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Team pages: picker rows with points and reasons; one Filters sheet; Best fit pinned when it waits`.

---

### Task 10: Find by matchup and My Pokémon (frames 121, 123)

**Files:**
- Modify: `feature/teams/weakness/MatchFinderScreen.kt` (`Blank` 237, the "ask" and "summary" items), `feature/collection/CollectionScreen.kt` (the Pokémon tab head and rows, 140–175)
- Test: create `test/feature/collection/CollectionRowsTest.kt`, `test/feature/teams/weakness/MatchFinderStillPlacedTest.kt`

**Interfaces:**
- Consumes: Task 4 `EmptyState(body = null)`; phase 5 `PokemonListRow(…, size = RowSize.Dex, numberColumn = true)`.
- Produces: `internal fun buildsTrailing(n: Int): String` = "No build" for 0, else today's `buildsCount(n)` ("1 build", "N builds").

Look:
- Find by matchup (html 121): the sentence stays ("Show Pokémon that" in `bodyLarge`); each blank becomes a white dropdown: `PixelSurface` with `pokiColors.raisedFill`, c4, `heightIn(min = 48.dp)`, padding 0 12, gap 8, the value in `bodyLarge` SemiBold and the down chevron (was the gold `primaryContainer` blank; spoken text unchanged). "Owned first" and "Count abilities" are `PixelFilterChip`s, gold with a tick (`leading` check glyph) when on. No types: `EmptyState(BittoPose.Thinking, "Pick one or more types to see matches", body = null)` (today's sentence without its full stop). The "Your team is weak to" chips, the no-match state, the summary line, sticky group headers and rows are unchanged.
- My Pokémon (html 123): a Row (gap 8) of gold "Add Pokémon" (plus, shorter "Add") and secondary "Add from my teams" (teams, today's shorter forms), weight 1 each; the search bar; a Row (space-between) of `pokemonCount(n)` and `buildsCount(m)` (both `body` muted; today's one line split); rows `PokemonListRow(…, size = RowSize.Dex, numberColumn = true, owned = false, trailingValue = buildsTrailing(n), trailingLabel = null)` + divider ("the owned tick is gone here: you own everything in this list"). The Progress tab, the entry sheet and the empty states are unchanged.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun eachRowSaysItsBuilds() = assertEquals(listOf("No build", "1 build", "2 builds"), listOf(0, 1, 2).map(::buildsTrailing))
@Test fun myPokemonKeepsEveryPart() {
    for (piece in listOf("Add Pokémon", "Add from my teams", "Search ", "pokemonCount(", "buildsCount(", "No Pokémon yet", "Nothing found", "Progress",
        "Usable Megas", "Missing picks", "Unmarked", "By type", "New build", "Open page", "Remove from My Pokémon")) assertTrue("CollectionScreen lost $piece", piece in collection)
}
// MatchFinderStillPlacedTest
@Test fun theFinderKeepsEveryPart() {
    for (piece in listOf("HelpInTopBar(MatchFinderHelp)", "typesPhrase(", "Your team is weak to", "Owned first", "Count abilities",
        "Pick one or more types to see matches", "No matches", "best matches first", "stickyHeader(", "finderReason(", "Show Pokémon that"))
        assertTrue("MatchFinderScreen lost $piece", piece in finder)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.collection.CollectionRowsTest" --tests "app.pokihelp.feature.teams.weakness.MatchFinderStillPlacedTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `MatchFinderLogicTest`, `app.pokihelp.feature.collection.*`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: matchup finder with white dropdowns; My Pokémon as Dex rows with builds`.

---

### Task 11: Best 6 (frame 122; X21, Q123)

**Files:**
- Modify: `feature/teams/brainui/BestSixScreen.kt` (`BestSixScreen` 70, `OwnedOnlyRow` 125, `Result` 140)
- Test: create `test/feature/teams/brainui/BestSixLayoutTest.kt` (`BestSixViewModelTest` unchanged)

**Interfaces:**
- Consumes: Task 6 `BottomActionBar`.
- Produces: `internal enum class BestSixPhase { IDLE, RUNNING, DONE, FAILED }` (mapped from the view model's state) and `internal fun bestSixBar(phase: BestSixPhase): List<String>` = IDLE/FAILED `["Build team"]`, RUNNING `[]`, DONE `["Save team", "Build again"]`.

Look (html 122; Q123 a):
- Idle and Failed: `EmptyState(BittoPose.Idle, "Build the strongest team you can", "Builds the strongest team from the Pokémon you have, and says why.")` (the body is today's line); Running and Done: today's line as plain `body` muted text at the top.
- `SectionCard(null)` with the "Only my Pokémon" switch row ("Off lets all Pokémon in.", min 48). The owned-count notes, the progress block with Cancel, `BrainUnavailable()` and the result card with member cards are unchanged; "Try without…" and "Keep…" (Secondary) stay under the result; "Couldn't save the team. Try again." stays.
- `BottomActionBar` from `bestSixBar(phase)`: "Build team" gold (sparkle, spoken "Build my team"); or "Save team" gold (plus, shorter "Save", spoken "Save as new team") and "Build again" secondary (sparkle); no bar while running. Each button `weight(1f)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun oneGoldActionPerPhase() {
    assertEquals(listOf("Build team"), bestSixBar(BestSixPhase.IDLE)); assertEquals(listOf("Build team"), bestSixBar(BestSixPhase.FAILED))
    assertEquals(emptyList<String>(), bestSixBar(BestSixPhase.RUNNING)); assertEquals(listOf("Save team", "Build again"), bestSixBar(BestSixPhase.DONE))
}
@Test fun bestSixKeepsEveryPart() {
    for (piece in listOf("Builds the strongest team from the Pokémon you have, and says why.", "Only my Pokémon", "Off lets all Pokémon in.", "Mark the Pokémon you have first.",
        "The rest are filled from all Pokémon and marked Not owned.", "Checking teams…", "Cancel", "BrainUnavailable()", "GradeBlock(", "are not owned.",
        "Timed out: best found in", "Checked ", "Try without…", "Keep…", "Couldn't save the team. Try again.", "Pick the Pokémon to leave out.", "BottomActionBar("))
        assertTrue("BestSixScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.brainui.BestSixLayoutTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `BestSixViewModelTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Best 6 with one pinned gold action`.

---

### Task 12: KO odds, result first (frames 124, 124b; X15, Q119, Q126)

**Files:**
- Modify: `prep/KoOddsScreen.kt` (`KoOddsScreen` 154–262, `TurnCard` 273, `TurnHits` 278), `prep/PrepLogic.kt` (beside `turnLine` 190)
- Test: `test/feature/prep/PrepLogicTest.kt` (tests added), create `test/feature/prep/KoOddsLayoutTest.kt`

Today (code): Target, Turn 1, Turn 2 ("Same as turn 1" switch), Conditions, then Result last (turn lines in `cardTitle` with a bar, odds notes, the rules note).

**Interfaces:**
- Produces:
  - `fun turnLabel(turn: Int): String` = `"KO by end of turn ${turn + 1}"`; `turnLine(turn, p)` stays and equals `"${turnLabel(turn)}: ${chanceText(p)}"`.
  - `internal fun koResultPinned(windowHeightDp: Float, fontScale: Float): Boolean` = `windowHeightDp / fontScale >= 560f`.

Look (html 124, 124b; Q126 a):
- The result is a hero `PixelCard(kind = Hero, band = outlineVariant)` (padding 10 12 12 18, gap 6) at the top: per turn a Row (space-between) of `turnLabel(t)` (`body`) and `chanceText(p)` (`pokiType.numberMid`), then `PixelProgressBar(p)` (teal, 12 dp, outline border) — the pair merged and spoken as `turnLine(t, p)`; then the odds notes (`body` muted). Its other states keep their texts there ("Pick a damaging move: add an attack to turn 1.", `PREP_ERROR`, the progress bar). When `koResultPinned(screen height, fontScale)` the hero sits above the scrolling column and stays while the rest scrolls; otherwise it is the column's first item.
- Then `SectionCard("Target")` with `SetHeader` (phase 9's look: "Impish · Sitrus Berry · From the calc" and Change).
- One attack card `SectionCard("Turn 1")`: each hit as today (name `body` SemiBold, "100% accuracy · crit 1/24" muted, the move as a Secondary button with the down chevron, the remove button when more than one); full-width secondary "Add attack"; `PixelDivider()`; `SwitchRow("Turn 2: same as turn 1", null, sameTurn2)` (today's switch and behaviour); when off, an eyebrow "Turn 2" and its `TurnHits` under the switch, in the same card.
- `SectionCard("Conditions")` unchanged in content and order (both count switches, the spread-only switch when `hasSpreadHit`, the Intimidate and Start HP steppers, "End of each turn" and its chips, the sand line).
- The rules `HonestyNote` ("Uses the calc's damage rules: …") moves to the end of the page, in full.

- [ ] **Step 1: Write the failing tests**

```kotlin
// PrepLogicTest (added)
@Test fun aTurnLineSplitsIntoLabelAndChance() {
    assertEquals("KO by end of turn 2", turnLabel(1))
    assertEquals("${turnLabel(1)}: 87.9%", turnLine(1, 0.879))
}
// KoOddsLayoutTest
@Test fun theResultPinsOnlyWhereThereIsRoom() {
    assertTrue(koResultPinned(800f, 1f)); assertTrue(koResultPinned(800f, 1.3f))
    assertFalse(koResultPinned(640f, 1.3f)); assertFalse(koResultPinned(500f, 1f))
}
@Test fun koOddsKeepsEveryPart() {
    for (piece in listOf("Target", "From the calc", "Turn 1", "No attacks this turn.", "accuracy · ", "Add attack", "Add partner attack", "Turn 2: same as turn 1",
        "Count crits", "Count accuracy", "Spread moves hit one target", "Full damage: the other target fainted, protects or is immune", "Intimidate", "Start HP %",
        "End of each turn", "Leftovers", "Grassy Terrain", "Sand", "doesn't hurt", "Pick a damaging move: add an attack to turn 1.", "HonestyNote(PREP_ERROR)",
        "oddsNotes(", "turnLine(", "Uses the calc's damage rules")) assertTrue("KoOddsScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.prep.PrepLogicTest" --tests "app.pokihelp.feature.prep.KoOddsLayoutTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `KoOddsTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: KO odds result first and pinned; Turn 2 as one switch` (body: "Changed on purpose (added): PrepLogicTest.aTurnLineSplitsIntoLabelAndChance (Q119).").

---

### Task 13: Drills and the daily quiz (frame 127; X13, X17, X18, Q118)

**Files:**
- Modify: `feature/drills/QuizCard.kt` (`QuizCard` 46, `optionLabel` 42), `feature/drills/DrillsScreen.kt` (`DailyQuiz` 243, `DrillsContent` 254, `DataLabel` 297, `StartCard` 320, `QuestionCard` 354, `AnsweredOption` 395)
- Test: create `test/feature/drills/QuizLayoutTest.kt` (`QuizTest`, `DrillScoreStoreTest`, `DrillRunSourceTest` unchanged)

**Interfaces:**
- Produces (`QuizCard.kt`): `const val RIGHT_WORD = "Right"`; `const val WRONG_WORD = "Wrong"`; `internal fun answerWord(right: Boolean): String`; `internal fun quizColumns(count: Int, compact: Boolean): Int` = 2 when `compact`, else `count` (today's rule, kept: Compact gives 2 × 2 for single types and 2 × 3 for dual types).

Look (html 127; Q118 a: one word pair everywhere):
- Daily quiz: a hero `PixelCard(kind = Hero, band = pokiColors.value)` (padding 10 12 14 18, gap 10): a Row (space-between) of eyebrow "Daily quiz" and "N-day streak" (`body` muted); a Row (gap 10) of `TypeIcon(attackType, size = 32.dp)` and today's question in `pokiType.cardTitle`; the answers in `quizColumns(options.size, compact)` columns, gap 8, each a c4 slab tile `heightIn(min = 56.dp)` with the option in `pokiType.numberMid`. After an answer: the right option gets a 2 dp `success` edge and a tick before its number; a wrong pick a 2 dp `error` edge and a ✕ (fills stay quiet: not a whole-card fill); then the result line (tick or ✕ glyph + `answerWord(right)`) and `quiz.explanation`. Spoken: "Right answer: X" / "Your answer, wrong: X".
- Drills: eyebrow "Drills"; one `SegmentedControl` of the three `DrillMode` labels (`allowStack = true` so it stacks when the labels do not fit) replacing the chips; one card `SectionCard(mode.label)`: the intro, "Best: …" / "Today: …", the Lead "Practice as" field, the row of gold "Daily drill" and secondary "Practice", `DAILY_NOTE` (`body` muted); then the credit (`DataLabel`: source line, Lead note, Sample, OHKO note) **under** the card that uses it (X13). Question, end and empty-run states keep their content; the right/wrong badge reads `answerWord(…)` (was "Right" / "Not quite").

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun oneWordPairAndTwoColumns() {
    assertEquals("Right", answerWord(true)); assertEquals("Wrong", answerWord(false))
    assertEquals(2, quizColumns(4, compact = true)); assertEquals(2, quizColumns(6, compact = true)); assertEquals(6, quizColumns(6, compact = false))
}
@Test fun theOldWordsAreGone() {
    assertFalse("Not quite" in quiz || "Not quite" in drills); assertFalse("\"Correct\"" in quiz)
}
@Test fun drillsKeepEveryPart() {
    for (piece in listOf("Daily quiz", "-day streak", "quiz.explanation", "Drills", "DAILY_NOTE", "Daily drill", "Practice", "Practice as", "A tournament team",
        "No full teams yet", "SourceLine(", "LEAD_NOTE", "No usage data: default builds.", "Sturdy or a Focus Sash", "Lead drills need tournament teams of six.",
        "Not enough usage data for this drill yet.", "Answer: ", "Your pick: ", "See score", "Again", "HelpInTopBar(DRILL_HELP)")) assertTrue("DrillsScreen lost $piece", piece in drills)
}
```
(`\"Correct\"` matches the old literal `"Correct"` in the source.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.drills.QuizLayoutTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `QuizTest`, `app.pokihelp.feature.drills.*`, `LiveEverywhereTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: quiz tiles with edges, glyphs and one word pair; drills under one switch`.

---

### Task 14: Counters results (frames 135, 135b; X2, X3, X22, Q114, Q124)

**Files:**
- Modify: `feature/teams/CounterScreen.kt` (the picked-threat card 447–480, `BuildSource` 582, `ThreatAbility` 599, `CounterRowCard` 669, `Verdicts` 704, `VerdictLine` 715)
- Test: create `test/feature/teams/CounterResultsTest.kt` (`CounterScreenTest`, `LiveEverywhereTest`, `LiveThreatsTest`, `TeamPartsTest` unchanged)

Today (code): the Threat card is always open (sprite, name, types, Change; the build note; Top set/Reset build and Showdown; notes; item; the "Compare 2 items" chip and item B; ability; nature; Stat Points; moves); the source line sits under it when the set came from usage and is not edited.

**Interfaces:**
- Produces:
  - `internal fun closedSetLabel(edited: Boolean, fromUsage: Boolean, setNote: String?): String` = "Your build" when edited; else `setNote ?: MOST_USED_SET` when `fromUsage`; else "Default build".
  - `internal fun closedSetLine(label: String, item: String, ability: String, nature: String): String` = `"$label: $item, $ability, $nature"`.
  - `internal fun natureAndSpShareRow(widthDp: Float, fontScale: Float): Boolean` = `widthDp / fontScale >= 300f`.

Look (html 135, 135b; Q114 a, Q124 b):
- Threat card (`PixelCard`, padding 10 12 4): a Row (gap 10) of `SpriteSlot(…, Sprites.row)`, a Column (weight 1, gap 4) of the name (`cardTitle`) and its type chips, and "Change" (Secondary, swap glyph, spoken "Change the threat").
- Closed (the default; `rememberSaveable`): a toggle row (min 48, a 1 dp `outlineVariant` line above, 6 dp gap): `closedSetLine(closedSetLabel(…), item name or "No item", ability name, nature name)` (`body`) with `GuessTag()` after it when `setNote == LIVE_GUESS_NOTE`; the move names joined by ", " (`body` muted); the chevron; click label "Show the set" / "Hide the set" and a state description.
- Open: a Row (min 48) of `closedSetLabel(…)` (`body` muted, weight 1, `GuessTag()` when guessed), "Top set"/"Reset build" when edited (refresh) and "Showdown" (copy) — today's buttons; the full note when it is not already the label (edited: "Your build. The verdicts below use it."; no usage: `DEFAULT_BUILD_NOTE`); paste notes; `ItemField`; Compare 2 items (Q124 b): off → full-width Secondary `PixelButton("Compare 2 items")`; on → a Row of the item-B `ItemField` (weight 1) and `PixelIconButton(PixelIcons.cross, "Stop comparing items")`; the ability row (min 52, "Ability" muted label, today's Mega line and "Without the stone: …", or today's share chips); `NatureField` and `PickerField("Stat Points", spSummary)` side by side (weight 1 each) when `natureAndSpShareRow(maxWidth, fontScale)`, else stacked; eyebrow "Moves", phase 1's `MoveListHeader()`, a `MoveRow` per move or the "Move N" / "Add a move" fields; the no-damaging-move `NoteRow`.
- The `SourceLine` stays under the card with today's condition, so it shows while the set is closed (Q114).
- Team dropdown, quick-team text and buttons, "This team has no Pokémon yet." unchanged.
- Row cards: `PixelCard` (padding 10 12 12, gap 6): a Row of `SpriteSlot(…, Sprites.row)`, the name (`cardTitle`, weight 1) and `MatchupTag`; then three lines, always in this order — their hit (`takenVerdict`), your hit (`dealtVerdict`), Speed (`speedLine`) — each an 18 dp glyph column (20 dp tall, the tone's colour) and the text in `body`. Compare mode keeps today's two columns at ≥ 320 dp × fontScale. `SPEED_NOTE` after the rows.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun theClosedSetSaysWhereItCameFrom() {
    assertEquals(LIVE_SET_NOTE, closedSetLabel(edited = false, fromUsage = true, setNote = LIVE_SET_NOTE))
    assertEquals(LIVE_GUESS_NOTE, closedSetLabel(false, true, LIVE_GUESS_NOTE))
    assertEquals("Most used set", closedSetLabel(false, true, MOST_USED_SET))
    assertEquals("Your build", closedSetLabel(edited = true, fromUsage = true, setNote = LIVE_SET_NOTE))
    assertEquals("Default build", closedSetLabel(false, false, null))
    assertEquals("Most used set: Charizardite Y, Drought, Modest", closedSetLine("Most used set", "Charizardite Y", "Drought", "Modest"))
}
@Test fun natureAndStatPointsShareARowWhenTheyFit() {
    assertTrue(natureAndSpShareRow(355f, 1f)); assertTrue(natureAndSpShareRow(304f, 1f)); assertFalse(natureAndSpShareRow(304f, 1.3f))
}
@Test fun theResultsKeepEveryPart() {
    for (piece in listOf("Change the threat", "Your build. The verdicts below use it.", "DEFAULT_BUILD_NOTE", "Top set", "Reset build", "Showdown", "Copy or paste a Showdown set",
        "Compare 2 items", "Stop comparing items", "Without the stone: ", "Stat Points", "Add a move", "Give it a damaging move to see what it does to your team.",
        "SourceLine(", "GuessTag(", "This team has no Pokémon yet.", "SPEED_NOTE", "Open full calc", "No result", "Top items", "Sample items", "Copy this set",
        "Paste a set", "No Pokémon found in the text.", "takenVerdict(", "dealtVerdict(", "speedLine(", "MoveListHeader("))
        assertTrue("CounterScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.CounterResultsTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `CounterScreenTest`, `LiveEverywhereTest`, `LiveThreatsTest`, `TeamPartsTest`, `ReviewFixesTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Counters set closed to two lines with its source; three verdict lines per Pokémon`.

---

### Task 15: Optimizer Add goal sheet (frame 139; X1, X12, Q113)

**Files:**
- Modify: `prep/OptimizerScreen.kt` (`AddGoalSheet` 284, `ThreatSource` 399, `ThreatChips` 408 replaced by `ThreatGrid`)
- Test: create `test/feature/prep/AddGoalLayoutTest.kt` (`ToolSourcesTest` unchanged: `liveSetNote(` and `BestSourceLine(` stay in this file)

**Interfaces:**
- Produces:
  - `internal fun threatGridColumns(availableDp: Float, longestWordDp: Float, gapDp: Float = 6f): Int` — tile need `longestWordDp + 50f` (6 + 32 sprite + 6 + 6); 3 when `3 * need + 2 * gapDp <= availableDp`, else 2.
  - `internal fun twoChoicesShareRow(widthDp: Float, fontScale: Float): Boolean` = `widthDp / fontScale >= 300f`.
  - `@Composable private fun ThreatGrid(threats: List<ThreatSet>, selected: String?, speed: ((ThreatSet) -> Int?)?, onPick: (String) -> Unit)`.

Look (html 139; Q113 a):
- Title "Add goal" and the kind control as today.
- Top threats: `ThreatGrid` instead of the chips: `threatGridColumns(maxWidth, longest single word of the labels in the tile style)` columns, gap 6; each tile a c4 slab `PixelSurface`, `heightIn(min = 48.dp)`, padding 0 6, gap 6, role RadioButton: `SpriteSlot(…, 32.dp)` in a c2 slab, then the label in `pokiType.caption` at 13/15 sp SemiBold, letter spacing −0.02 em, weight 1, wrapping at spaces; in Outspeed a second line with the threat's Speed (`numberDense` muted, X12). Picked: gold with `SelectedEdge(PixelShapes.c4)`.
- Under the grid: `ThreatSource` — the set note (`liveSetNote` text) and `BestSourceLine(usage, selectedRegulation = data.regulation)` (Q113: kept).
- Custom, their move / my move, presets, Outspeed's other modes, the Tailwind/Scarf/Trick Room chips and the Trick Room line: unchanged.
- The hits and roll controls share one Row (gap 8): "1 hit / 2 hits" (weight 1) and "Always / 15 of 16 rolls" or "Guaranteed / 50% or more" (weight 1.35), when `twoChoicesShareRow(maxWidth, fontScale)`; otherwise stacked.
- "Must" switch, the goal preview and full-width "Add" (a quiet tile while no goal is set) unchanged.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun threeThreatsARowUntilALongNameNeedsTwo() {
    assertEquals(3, threatGridColumns(328f, 50f)) // 360 dp sheet: 3 × 100 + 12 = 312
    assertEquals(2, threatGridColumns(328f, 80f)) // 1.3× text
    assertEquals(3, threatGridColumns(379f, 60f))
}
@Test fun theTwoSmallChoicesShareARowWhenTheyFit() { assertTrue(twoChoicesShareRow(379f, 1f)); assertFalse(twoChoicesShareRow(328f, 1.3f)) }
@Test fun theSheetKeepsEveryPart() {
    for (piece in listOf("Add goal", "Survive a hit", "KO a Pokémon", "Outspeed", "Top threats", "Custom", "ThreatGrid(", "liveSetNote(", "BestSourceLine(", "Choose Pokémon",
        "Max Atk", "Max SpA", "Bulky", "No SP", "Item: ", "Their move: ", "My move: ", "1 hit", "2 hits", "Always", "15 of 16 rolls", "Guaranteed", "50% or more",
        "Max speed", "Target Speed", "Tailwind", "Scarf", "Trick Room", "Trick Room: the goal is to be slower.", "Must", "Every plan meets it, or there is no plan.",
        "goalLabel(")) assertTrue("OptimizerScreen lost $piece", piece in src)
    assertFalse("ThreatChips(" in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.prep.AddGoalLayoutTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `ToolSourcesTest`, `LiveSetNotesTest`, `app.pokihelp.feature.prep.*`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Add goal threats as a sprite grid; set note and credit under it`.

---

### Task 16: Full gate and the folder 09/10/11 pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p10`).

- [ ] **Step 1: Run the full gate on `redesign-p10` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (the count rises by the tests added above; list them); debug APK builds; lint 0 errors and no warning or hint beyond the baseline (17 warnings, 4 hints, or the last merged phase's counts; compare `app/build/reports/lint-results-debug.txt`). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows only new test files and added tests in `TeamDiffTest`, `SeasonsTest` and `PrepLogicTest`; no existing assertion changed. The guards in Global Constraints are unchanged. `git diff redesign --stat` lists no design-system or shell file other than `ds/components/{BottomActionBar,ActionSheet,EmptyState,PixelTopAppBar}.kt`, and no legal asset (`src/main/assets/legal/*`, `docs/legal/*`).

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`. Make sure at least two saved teams exist (one with a long tournament name copied from Meta → Teams, one with fewer than six Pokémon), a few versions in a team's history, one logged match, a season with a goal, and some marked Pokémon.
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture to `<scratchpad>\p10\<frame>-<setup>.png` (`adb exec-out screencap -p`):
   - `102-ability-page`, `103-item-page` (an item with no top users, and one with users), `110-team-menu`, `112-team-history`, `113-team-tools-sheet`, `115-battle-plan`, `116-meta-check`, `117-weakness-detail`, `118-team-sheet` (and scrolled to the footer), `119-match-stats`, `120-tournament-team-page` (the long-named team: the full-name line shows), `121-find-by-matchup`, `122-best-six`, `123-my-pokemon`, `124-ko-odds` (and scrolled: the result stays), `125-match-log`, `126-season-goals`, `127-drills` (quiz unanswered and answered right and wrong on later days if reachable), `128-team-sheet-picker` (the short team shows "+" tiles), `130-terms`, `131-privacy`, `135-counters-results` (closed and opened), `137-pokemon-picker` (and scrolled: the order row hides, Best fit appears when a new order waits), `138-add-match`, `139-optimizer-add-goal`.
3. Undrawn states, 411 dp light and dark only: picker Filters sheet and "How points work"; picker in Singles and with Most used / Win rate orders; Counters with Compare 2 items on, with an edited build, and with a Smogon fallback (airplane mode with stale live data); Best 6 running and done; KO odds with Turn 2 off; a dual-type daily quiz; meta check in Sample; history while comparing; Pro mode for the team menu, picker and Counters; `TournamentScreen` (from a Meta event's Open; no layout change expected); a short window (landscape) for KO odds (the result scrolls with the page).
4. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p10` merges into `redesign`, open every picture from Step 3 (light, dark, 360 dp, 1.3×) and look for: a blank area where content should be (a bottom bar or pinned result that took the whole screen); a control squashed to a thin bar or sliver (the meta-check strip, segments, bar buttons, quiz tiles, threat tiles); text cut off or overlapping (picker reasons, history titles, the full-name line, Counters' closed set line); white paper missing in dark; a 48 dp target that drew smaller. Scroll each screen to its end once at 360 dp × 1.3×. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed, what differs from the frames and why (today's texts kept where the design shortened them, e.g. the rating label; "Default build" for a threat without usage; the team dropdown's own "Team" label; neutral bands on KO odds; `TournamentScreen` unchanged), the four design-system additions, the tests added on purpose (TeamDiffTest, SeasonsTest, PrepLogicTest), test and lint counts, the smoke check's findings and fixes, and the pictures. Do not claim a setup was checked if its picture was not taken.
