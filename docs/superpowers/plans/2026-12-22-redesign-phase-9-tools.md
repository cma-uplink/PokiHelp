# Wardeko redesign, phase 9: Tools (type chart, Counters start, All tools, Replay review, Spread optimizer, Vs the meta) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The tool screens of folder 08-tools (type chart, Counters start, the All tools list, Replay review, the Spread optimizer and Vs the meta) take the Wardeko redesign layouts, using the shared pieces phase 1 built, without dropping anything the screens show today.

**Architecture:**
- Phase 1 restyled every shared piece (tokens, slab, controls, badges, source line, sheets, icons). This phase changes only **layouts** in `feature/typechart`, `feature/teams/CounterScreen.kt` (start state only), `feature/pro/ProHubScreen.kt` (the list only), `feature/replay/ReplayScreen.kt` and `feature/prep` (`PrepUi.kt`, `OptimizerScreen.kt` main screen, `MassCalcScreen.kt`).
- Every layout decision that can be tested is a pure `internal fun` (or public in `TypeChartLogic.kt`, which is public today) beside its composable, with a JVM test. Each task adds an "everything still placed" source guard for its screen.
- The Counters results, the Optimizer's Add goal sheet, KO odds and the "Team sheet for" picker are folder 11 frames (135, 139, 124, 128): phase 10 owns them. This phase only touches what frames 70–79c draw.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 08-tools 70 (type chart), 71 (Counters), 72/73 (All tools), 78 (Replay review), 79 (Spread optimizer), 79c (Vs the meta); conflicts T1–T10; questions Q105–Q112 and the general Q13, Q17, Q20, Q22, Q23, Q24. Phase 1 plan: `docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md`; phase 2 (`…-phase-2-calc.md`) moved Stat tiers and Counters into the calc's Pro tools sheet (`ProToolTarget`), which this phase does not change; phase 7 (`…-phase-7-meta-teams.md`, Task 5) makes `TeamChoiceRow`/`TeamPickerRow` a dropdown everywhere with unchanged signatures. The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Tools", `html/08-tools/*.html`, `png/08-tools/*.png`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `typechart/` = `app/src/main/java/app/pokihelp/feature/typechart/`; `teams/` = `…/feature/teams/`; `pro/` = `…/feature/pro/`; `replay/` = `…/feature/replay/`; `prep/` = `…/feature/prep/`; `test/` = `app/src/test/java/app/pokihelp/`; `ds/` = `…/core/designsystem/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `0b120298` (phase 1 and set builder 3 Task 4 merged) and rechecked at `a53c24f6` (the later commits touch only brain, meta-source and weakness files, none used here). Line numbers are from that commit. Phases 2–8 merge before this phase starts; where one of them renamed a symbol used here, use the merged name and say so in the commit body. Lint baseline: 0 errors, 17 warnings, 4 hints (phase 1), or the last merged phase's gate counts if higher.

## Shared files

**This phase edits no design-system or shell file** (`ds/`, `ui/PokiHelpAppUi.kt` untouched; routes and top-bar titles stay). Read-only dependencies:
- `feature/teams/TeamPicker.kt`: `TeamPickerRow(teams, selectedId, onSelect, modifier)` as phase 7 leaves it (a dropdown, Q97).
- `feature/teams/TeamDataUi.kt`: `PixelTextBox(value, onValueChange, label, placeholder, modifier, singleLine, keyboardOptions)`.
- `feature/meta/BestUsageUi.kt` (`BestSourceLine(b, modifier, selectedRegulation)`), `feature/pro/ProUi.kt` (`HonestyNote`, `SourceLine`), `feature/calc/CalcCards.kt` (`SwitchRow`, `Stepper`), `feature/meta/MetaLogic.kt` (`usageValueText` stays for the Meta screen), everything in `ds/`: unchanged.
- `prep/KoOddsScreen.kt` calls `SetHeader` (line 190): Task 6's new header look shows there too, which frame 124 wants; phase 10 restyles the rest of KO odds.

## Global Constraints

- **Start point:** the `redesign` tip with phases 1–8 merged.
- **Branch:** phase branch `redesign-p9` off `redesign`; each task on its own branch and git worktree off `redesign-p9`, merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only. Calculations, data, storage, routes and features stay. Never drop information a screen shows today: undrawn pieces are kept and placed as the rules below say, and each task's "still placed" test lists them.
- **Live data:** every surface showing live data names its source and date. The credit is verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, drawn by phase 1's `BestSourceLine`/`DataSourceLine` (second line "Doubles · updated 22 Dec 2026", no regulation, Q16). On fallback the same spot shows the Smogon line or the Sample tag (Q17). Smogon only as a whole fallback. The fan-app disclaimer (`disclaimer(appName)` in `feature/settings/Notices.kt`) is not touched.
- **No official marks:** no official logos, no Poké Ball shapes; the mascot is the app's own (Q13: the app's `BittoPose` set, not the design's file names).
- **Guesses:** a live set with a typical nature and SP (`liveSetNote(…) == LIVE_GUESS_NOTE`) carries phase 1's `GuessTag()`.
- **Colour meaning:** gold (`primaryContainer`) only for the current selection or the one main action (one gold action per screen state, Q108). Teal (`pokiColors.value`) for a set value. Status has a glyph and a word.
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`), never fixed (Q22): picker tiles 48, tool rows 56, result rows 72, readout 40. Type-chart matrix cells are the one accepted exception (17–20 dp, Q106); its rows keep a row-wide "Trace this row" action and the quick lookup keeps 48 dp targets. Everything works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Singles (Q24: same layouts) and Pro mode (compact sizes from `LocalDenseTokens.current`; never read static `Dense.chipTile`/`iconTile`/`buttonTile`/`segmentTrack`, `ControlSizesTest`).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` in a parent whose height is only `heightIn(min = …)` or that scrolls (a `LazyColumn` item, a `verticalScroll` column): there it does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way, and side-by-side segments shrank to a thin bar). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. This applies to the picker tile rows (Task 1), the matrix rows (Task 2), the leftover chips (Task 6) and the Vs the meta rows (Task 7). JVM tests cannot see layout, so Task 8's emulator smoke check is part of the gate.
- **States (Q23):** loading, empty and error states keep today's wording and restyle through phase-1 tokens (skeletons stay; `EmptyState` has no card of its own, Q20).
- **Tests:** a test that pins the old look is changed on purpose only in the task named for it. Never weaken or delete a test to make it pass. Guards that stay green and unchanged: `NoticesTest`, `LegalPagesTest`, `ToolSourcesTest` (`BestSourceLine(` in ReplayScreen, OptimizerScreen and MassCalcScreen; `liveSetNote(` in OptimizerScreen; `massThreatsNote(` in MassCalcScreen), `LiveEverywhereTest`, `LiveUsageScreensTest.featuresWithSetsReadBestUsage`, `ProHubTest`, `CounterScreenTest`, `ReplayViewModelTest`, `PrepLogicTest`, `AppIconsTest`, `RoutesTest`, `SourceLineTest`, `MetaLogicTest`; phase 1's `ControlSizesTest`, `DividerTest`, `BadgesAndMenusTest`; whole-tree scans `NoAmpersandPixelLabelsTest`, `PixelFontTest`, `DroppedNamesTest`, `AppIdentityTest`, `NoMaterialDrawablesTest`.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back).
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.typechart.TypeChartLogicTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p9-<task>" --console=plain` (one registry folder per worktree). Never a plain `gradlew --stop`. At most 3 builders at once (RAM).
- **Commits:** at least one per task, message style `Tools: type picker in four columns, results first`, a body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, then `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 8). Run integration tests in a separate detached worktree, never in the worktree being merged into (phase 1 ruling: a merge must not race a running Gradle).

## Review Focus

- **360 dp and 1.3× text on the type picker:** a type name is never cut; four columns become three, and below 360 dp × 1.3× the symbol goes above the name. Owned by Task 1 (`pickerColumnsNeverCutAName`).
- **The full chart on a 360 dp phone at 1.3×:** no sideways scroll, a cell's numeral fits, the row grows instead of clipping, and tracing a row or column still works by row. Owned by Task 2 (`matrixFitsTheWidth`, `noSidewaysScrollIsLeft`) and Task 8's pictures.
- **Smogon fallback, Sample or no usage file in Vs the meta:** the credit spot shows the Smogon line, the Sample tag or nothing; a Smogon row keeps its share ("#1 · 41.4%"), a live row shows the rank only. Owned by Task 7 (`smogonKeepsItsShareLiveShowsTheRank`).
- **The Optimizer with no goals, a full goal list, or a search running:** exactly one gold action, and "Find spread" says why it is off only when no goal exists. Owned by Task 6 (`oneGoldActionAtATime`, `findSpreadSaysWhatIsMissing`).
- **Replay with a blank field, while reading, or after a problem:** Read is off with "Paste a link first" only when the field is blank. Owned by Task 5 (`readSaysWhyItIsOff`).
- **Pages that look fine in tests but not on a phone:** blank areas, a control squashed to a sliver, a matrix wider than the screen. Owned by Task 8's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Type picker and results · 3 All tools list · 6 Optimizer and the Pokémon header | 1: `typechart/TypeChartLogic.kt`, `typechart/TypeChartScreen.kt` (TypeGrid, TypeTile, ResultsCard, the lookup item) · 3: `pro/ProHubScreen.kt` · 6: `prep/PrepUi.kt`, `prep/OptimizerScreen.kt` (main screen), `prep/OptimizerLayout.kt` (new) |
| B | 2 Full chart · 4 Counters start · 7 Vs the meta | 2: `typechart/TypeChartScreen.kt` (matrix), `typechart/TypeChartLogic.kt` (one function added) · 4: `teams/CounterScreen.kt` (lines 436–495) · 7: `prep/MassCalcScreen.kt` |
| C | 5 Replay review | `replay/ReplayScreen.kt` |
| D | 8 Full gate and the 08-tools pictures | none |

Merge a wave's branches into `redesign-p9` one at a time (whole unit-test suite after each merge) before the next wave. Task 2 follows Task 1 in the same file (wave B after A). Task 7 uses Task 6's `SetHeader` look (wave B after A).

## Tests that pin the old look

- `test/feature/typechart/TypeChartLogicTest.pickerColumnsNeverCutAName`: rewritten in Task 1 (`gridColumns` becomes `typePickerLayout`, Q105).
- No other test pins these screens' look. Checked: `ProHubTest` (sections, flags, routes: unchanged), `CounterScreenTest`, `ReplayViewModelTest`, `PrepLogicTest`, `ToolSourcesTest` (source substrings kept), `AppIconsTest`, `TeamLabelTest` (phase 7's change; not touched here). `typeAbbr` stops being drawn (spec "Become unused") but keeps its function and its test.

---

### Task 1: Type picker in four columns, results first (frame 70; T2, Q105, Q107)

**Files:**
- Modify: `typechart/TypeChartLogic.kt` (`gridColumns`, line 55, replaced), `typechart/TypeChartScreen.kt` (`TypeGrid` 184, `TypeTile` 210, `ResultsCard` 231, the "lookup" item 153, `TILE_H` 109)
- Test: `test/feature/typechart/TypeChartLogicTest.kt` (changed on purpose), create `test/feature/typechart/TypeChartStillPlacedTest.kt`

Today (code): the picker measures the widest UPPERCASE name in the pixel label and picks 9, 6, 5, 4 or 3 columns (`gridColumns`); each `TypeTile` is a 40 dp c2 `PixelSurface` with a 14 dp symbol over the uppercase name; on Compact the picker comes before the results card.

**Interfaces:**
- Consumes (phase 1): `PixelSurface(…, shape, color, contentColor, border, shadow, pressed, onClick, role, tileHeight, toggleState, feedback)`; `internal fun BoxScope.SelectedEdge(shape: PixelCornerShape)` (`ds/components/PixelButton.kt:76`, call inside the slab's box); `internal fun BoxScope.CheckBadge()` (`ds/components/TypePickerSheet.kt:123`); `TypeIcon(type, modifier, size)`; `PixelCard(modifier, …, kind = CardKind.Hero, band = …, content)`; `LocalPokiTypeColors.current[type]` (`tint`, `chip`, `onTint`, `onChip`, as today).
- Produces:
  - `data class PickerLayout(val columns: Int, val stacked: Boolean)`
  - `fun typePickerLayout(availableDp: Float, nameDp: Float, gapDp: Float = 4f): PickerLayout` — side-by-side need `row = nameDp + 33f` (6 + 16 symbol + 5 gap + 6); stacked need `stack = maxOf(nameDp, 16f) + 12f`. `(4, false)` when `4 * row + 3 * gapDp <= availableDp`; else `(3, false)` when `3 * row + 2 * gapDp <= availableDp`; else `(3, true)` when `3 * stack + 2 * gapDp <= availableDp`; else `(2, true)`.
  - `gridColumns` is deleted (its only caller is `TypeGrid`).

Look (html 70-type-chart; Q105 b, Q107 a):
- Screen order on Compact: segmented control (Defending, Attacking), results card, picker, then the full chart (Task 2). Medium and wider keep today's side-by-side Row of picker and results. Gap 6 dp between these items.
- Results card: `PixelCard(kind = CardKind.Hero, band = MaterialTheme.colorScheme.outlineVariant)` (frame: padding 8 12 8 18). Heading row as today ("Damage taken by" / "Damage dealt by" in `pokiType.cardTitle` plus a `TypeChip` per picked type); empty texts unchanged ("Pick one or two types to see what hurts them." / "Pick a type to see what it hits hard." — the design's shorter sentence is not copied); result rows unchanged (`MultiplierBadge`, word · count, chips). Live region polite as today.
- Picker: the hint line stays above the grid ("Pick up to 2 defending types" / "Pick the attacking type", `pokiType.body`, `onSurfaceVariant`). Measure `nameDp` as the widest of `ALL_TYPES` in `pokiType.body` with `FontWeight.Medium` and `letterSpacing = (-0.02).em` (mixed case, as drawn), then `typePickerLayout(maxWidth.value, nameDp)`. Grid gaps 4 dp both ways; spacers fill the last row.
- Tile: `heightIn(min = 48.dp)` (design 44, Q22 rule), shape `PixelShapes.c4`, fill `tc.tint` (picked: `tc.chip`), content `tc.onTint`/`tc.onChip`, `outline` border; content padding 0 6 dp. Side by side: `TypeIcon(type, size = 16.dp)`, 5 dp gap, the name in the style above, one line, no ellipsis. Stacked: the symbol over the name, centred. Picked: `SelectedEdge(PixelShapes.c4)` and `CheckBadge()`. Roles, toggle states and `Feedback.Select` unchanged; the name's spoken text stays the type name.

- [ ] **Step 1: Rewrite the pinned test and write the guard (failing)**

Replace the body of `TypeChartLogicTest.pickerColumnsNeverCutAName` (lines 57–62):
```kotlin
// "Fighting" in body Medium: 56 dp at 1×, 73 dp at 1.3×.
assertEquals(PickerLayout(4, false), typePickerLayout(379f, 56f)) // 411 dp phone: 4 × 89 + 3 × 4 = 368
assertEquals(PickerLayout(3, false), typePickerLayout(328f, 56f)) // 360 dp
assertEquals(PickerLayout(3, false), typePickerLayout(379f, 73f)) // 411 dp at 1.3×: 3 × 106 + 8 = 326
assertEquals(PickerLayout(3, true), typePickerLayout(288f, 73f))  // 320 dp at 1.3×: the symbol goes above the name
assertEquals(PickerLayout(2, true), typePickerLayout(200f, 73f))
assertEquals(PickerLayout(4, false), typePickerLayout(1000f, 56f)) // wide: still four (Q105)
```
`TypeChartStillPlacedTest` (read the file, drop `import` lines and lines starting with `//`, `*` or `/*`, join):
```kotlin
@Test fun everythingTheLookupShowedIsStillPlaced() {
    for (piece in listOf("HelpInTopBar(TypeChartHelp)", "SegmentedControl(", "Damage taken by", "Damage dealt by",
        "Pick one or two types to see what hurts them.", "Pick a type to see what it hits hard.", "Pick up to 2 defending types",
        "Pick the attacking type", "CheckBadge()", "SelectedEdge(", "MultiplierBadge(", "groupsShowSymbols("))
        assertTrue("TypeChartScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.typechart.*"`; compile error (`typePickerLayout` unknown).

- [ ] **Step 3: Implement** `typePickerLayout`, the tile and the Compact order.

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `git add -- app/src/main/java/app/pokihelp/feature/typechart app/src/test/java/app/pokihelp/feature/typechart`, message `Tools: type picker in four columns, results first` (body: "Changed on purpose: TypeChartLogicTest.pickerColumnsNeverCutAName (gridColumns → typePickerLayout, Q105)").

---

### Task 2: The full chart fits the width (frame 70; T1, Q106)

**Files:**
- Modify: `typechart/TypeChartScreen.kt` (`MatrixHead` 272, `MatrixRow` 305, `AxisTile` 329, `Cell` 347, constants `CELL`/`AXIS_W`/`AXIS_H`/`READOUT_H`/`LABEL_STEP` 101–107, the shared `pan` `ScrollState`, the "matrix-title" item), `typechart/TypeChartLogic.kt` (add one function)
- Test: `test/feature/typechart/TypeChartLogicTest.kt` (one test added), `test/feature/typechart/TypeChartStillPlacedTest.kt` (one test added)

Today (code): 40 dp cells and a 48 dp axis column; the axis header and all 18 rows share one `horizontalScroll(pan)`; the readout row is a fixed `.height(READOUT_H)`; axis tiles carry `typeAbbr` text.

**Interfaces:**
- Consumes: Task 1's screen; phase 1 `multiplierColors(m)`, `TypeIcon`, `SectionHeader`, `PixelNumber` (or `Text`) for the numeral.
- Produces: `fun matrixCellDp(availableDp: Float): Float = minOf(availableDp / 19f, 40f)` (19 = axis column + 18 types; capped at today's 40 dp on wide windows, where the table is centred).

Look (html 70, "Full chart"; T1, Q106 a):
- Title item: `SectionHeader("Full chart")` (eyebrow) and today's caption kept word for word: "Rows attack, columns defend. Tap a cell, row or column to trace it." (`pokiType.caption`, `onSurfaceVariant`).
- `TypeChartContent` wraps its `LazyColumn` in `BoxWithConstraints`; the cell size is `matrixCellDp(maxWidth − 2 × screenPadding())`, passed down as a `Dp`. No `horizontalScroll` is left in the file.
- Sticky header (`stickyHeader("matrix-head")`, kept): the readout row, now `heightIn(min = 40.dp)` (was fixed; content, semantics and live region unchanged), then the column-head row: `heightIn(min = 24.dp)`, a blank corner cell one cell wide, then 18 head cells, each a type-colour fill with `TypeIcon(type, size = 14.dp)` centred, clickable as today's defending `AxisTile` (contentDescription "<Type> defending", trace that column).
- Rows (`items(18)`, kept): `Row(Modifier.height(IntrinsicSize.Min))` (so one tall cell at 1.3× makes the whole row tall; children may use `fillMaxHeight()` only inside this Row); the axis cell is the type-colour fill with `TypeIcon(14.dp)` ("<Type> attacking"); then 18 cells `Modifier.width(cell).heightIn(min = 21.dp).fillMaxHeight()`. Row semantics unchanged (`rowSpoken`, `onClick("Trace this row")`).
- Cell: multiplier colours as today; numeral centred in `pokiType.numberDense.copy(fontSize = 12.sp, lineHeight = 14.sp)`, blank for ×1 (`cellText` unchanged); a 1 dp `outlineVariant` line on its end and bottom edges (drawn with `drawBehind`, mirrored in RTL); the 0.6 dim scrim and the 2 dp `primary` border on the picked cell unchanged.
- Table edge: 1 dp `outline` around the whole table (top on the head row, sides on every row, bottom on the last row).
- Legend item unchanged, after the table. `typeAbbr` is no longer drawn; the function and its test stay.

- [ ] **Step 1: Write the failing tests**

```kotlin
// TypeChartLogicTest
@Test fun matrixFitsTheWidth() {
    assertEquals(19.95f, matrixCellDp(379f), 0.01f) // 411 dp phone
    assertEquals(17.26f, matrixCellDp(328f), 0.01f) // 360 dp phone
    assertEquals(40f, matrixCellDp(1000f), 0f)      // wide: today's cells, centred
}
// TypeChartStillPlacedTest
@Test fun noSidewaysScrollIsLeftAndTheChartKeepsItsParts() {
    assertFalse("horizontalScroll(" in src)
    for (piece in listOf("Full chart", "Rows attack, columns defend. Tap a cell, row or column to trace it.", "stickyHeader(", "traceText(",
        "rowSpoken(", "Trace this row", "Legend(", "Super effective", "Not very effective", "No effect", "Neutral (blank)"))
        assertTrue("TypeChartScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.typechart.*"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: the whole type chart fits the width`.

---

### Task 3: All tools as one list of 56 dp rows (frames 72, 73)

**Files:**
- Modify: `pro/ProHubScreen.kt` (`ProHubContent` 126, `ProToolRow` 154)
- Test: create `test/feature/pro/ProHubStillPlacedTest.kt` (`ProHubTest` stays unchanged)

Today (code): per section a `SectionHeader` and one `PixelCard` of `ProToolRow`s (24 dp icon, `cardTitle` title, rows at `rowMin`, no dividers); `Rhythm.section` between sections.

**Interfaces:**
- Consumes (phase 1): `AppIcon(meaning, contentDescription, modifier, size)`, `AppIconSize.header = 32.dp`, `AppIconSize.tile = 24.dp`; `SectionHeader(text, modifier, icon, trailing)` (eyebrow group header); `PixelDivider()`; `LocalDenseTokens.current.spriteRowMin` (56 dp; Pro's own value in Pro mode); `LocalProMode.current`.
- Produces: `ProToolRow(icon, title, line, modifier, onClick)` keeps its signature.

Look (html 72-all-tools, 73-all-tools-scrolled):
- Column padding 4 dp top, `screenPadding()` sides; 8 dp between sections (Pro mode keeps `Spacing.md`). Sections and their order are `proHubSections()` as today (Basics, Battle, Prep, Ranked, Practice).
- Each section: `SectionHeader(s.title)`, then one `PixelCard` holding the rows with `PixelDivider()` between rows (none after the last).
- `ProToolRow`: `heightIn(min = LocalDenseTokens.current.spriteRowMin)`, 8 dp vertical padding, gap 12; a 32 dp icon column holding `AppIcon(icon, null, size = if (LocalProMode.current) AppIconSize.tile else AppIconSize.header)`; the title in `pokiType.body` SemiBold (was `cardTitle`); the line in `pokiType.body`, `onSurfaceVariant`, wrapping by words; the chevron at the end. Whole row one button, merged semantics, as today.
- The "Team sheet for" sheet is unchanged here (frame 128 is phase 10).

- [ ] **Step 1: Write the guard (failing only if a piece is missing; it passes today, so add one assertion that fails first):**

```kotlin
@Test fun everyToolRowAndTheTeamPickerAreStillPlaced() {
    for (piece in listOf("proHubSections()", "SectionHeader(", "ProToolRow(", "tool.line", "ActionSheet(\"Team sheet for\"",
        "Make a team first", "Team sheets print a saved team.", "breakAfterHyphen(", "PixelDivider()", "AppIconSize.header"))
        assertTrue("ProHubScreen lost $piece", piece in src)
}
```
(`PixelDivider()` and `AppIconSize.header` fail today. `ActionSheet(\"Team sheet for\"` is the Kotlin escape of the source text `ActionSheet("Team sheet for"`.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.pro.*"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 (with `ProHubTest`), expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: All tools as one list of 56 dp rows`.

---

### Task 4: Counters start state (frame 71; T10)

**Files:**
- Modify: `teams/CounterScreen.kt` (start state, lines 441–445; the team area 481–495 keeps its content)
- Test: create `test/feature/teams/CounterStartTest.kt`

Today (code): `SectionCard("Threat")` with "Pick the Pokémon you worry about. It gets its most used real set, and you can change any part." and a full-width `PixelButton("Pick threat", spokenText = "Pick a threat")`; then the team area: `EmptyState(NoTeams, "No teams yet", …)` with "Quick team" / "New team", or `TeamPickerRow` plus the quick-team text and buttons.

**Interfaces:**
- Consumes (phase 1): `EmptyState(pose, title, body, modifier, action)` (no card; art hidden in Pro); `PixelButton(…)`; `BittoPose.Thinking`.
- Produces: nothing new for other tasks.

Look (html 71-counters):
- With no threat: `EmptyState(BittoPose.Thinking, "Pick the Pokémon you worry about", "It gets its most used real set, and you can change any part.", action = { PixelButton("Pick threat", { sheet = CounterSheet.THREAT }, Modifier.fillMaxWidth(), spokenText = "Pick a threat") })` — the same words as today, split into title and body. Gold "Pick threat" is the screen's one main action.
- Then an 8 dp spacer and the team area as today: `TeamPickerRow` (phase 7's dropdown: label "Team" muted, value, chevron, min 48), the quick-team text and buttons.
- No teams: the "No teams yet" block keeps its title, body and both buttons but is drawn without its own mascot (one mascot per screen): a centred column of the title (`pokiType.cardTitle`, heading), the body (`pokiType.body`, `onSurfaceVariant`) and the two buttons, gap 8.
- The picked-threat part, the source line, the rows and the sheets are frame 135, phase 10: unchanged here.

- [ ] **Step 1: Write the guard (failing)**

```kotlin
@Test fun theStartStillHoldsEveryChoice() {
    for (piece in listOf("Pick the Pokémon you worry about", "It gets its most used real set, and you can change any part.", "Pick threat",
        "Pick a threat", "BittoPose.Thinking", "No teams yet", "Build a quick team here to test it now, or make a full team in Teams.",
        "Quick team", "Build a quick team", "New team", "Create a team", "TeamPickerRow(", "Each Pokémon in the quick team uses its most used real set.",
        "Clear the quick team", "HelpInTopBar(COUNTERS_HELP)"))
        assertTrue("CounterScreen lost $piece", piece in src)
}
```
(`BittoPose.Thinking` fails today.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.teams.CounterStartTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `CounterScreenTest`, `LiveEverywhereTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Counters starts with one clear step`.

---

### Task 5: Replay review (frame 78; T9, Q112)

**Files:**
- Modify: `replay/ReplayScreen.kt` (`InputCard` 176, the Idle and Problem items, `Header` 200, `SideCard` 211, `TheirSetCard` 278)
- Test: create `test/feature/replay/ReplayScreenTest.kt` (`ReplayViewModelTest` unchanged)

Today (code): the input card has the text box, then a Row of "Read" (weight 1) and "Paste"; Idle shows nothing; Problem is a card with a "Problem" badge, the message and "Try again"; Ready shows Header, SideCard, the tab row, tab rows, the "Likely" note with `BestSourceLine` on tab 2, and "Save match".

**Interfaces:**
- Consumes (phase 1): `PixelButton(…, enabled, disabledReason: String?)` (the reason shows as a caption under the button and is spoken after the label; a disabled button is a quiet tile); `MascotSpot(cue, state, modifier)` (draws nothing under the Off setting or in Pro mode); `MascotCue(mood, moment)`; `rememberMascotState(MascotScreen.EMPTY)`; `PixelCard(kind = CardKind.Hero, band = …)`.
- Produces: `internal fun readBlockedReason(text: String, loading: Boolean): String?` = `"Paste a link first"` when `!loading && text.isBlank()`, else null.

Look (html 78-replay-review; T9, Q112 a):
- Input card: `PixelCard`, gap 10: "Showdown replay link" (`cardTitle`, heading); a Row (gap 8, centred vertically) of the `PixelTextBox` (weight 1, today's label and placeholder "Paste a replay link") and `PixelButton("Paste", style = Secondary, spokenText = "Paste a link")`; then `PixelButton("Read", Modifier.fillMaxWidth(), enabled = state !is Loading && text.isNotBlank(), spokenText = "Read the replay", disabledReason = readBlockedReason(text, state is Loading))`.
- Idle: one centred item, 40 dp top padding: `MascotSpot(MascotCue(BittoPose.Thinking, null), rememberMascotState(MascotScreen.EMPTY))` (the spot's own size; the frame's 96 dp is the empty-state art, which needs a title; nothing in Off or Pro).
- Loading: today's two skeletons. Problem (Q112): same card, badge, message and "Try again"; gap 8.
- Ready: `Header` becomes `PixelCard(kind = CardKind.Hero, band = outlineVariant)` with today's lines and badges; `SideCard` and `TheirSetCard` keep their content ("Seen" and "Likely rest" in `pokiType.eyebrow`); the tab row, notes, `BestSourceLine(it)` and "Save match" stay where they are.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun readSaysWhyItIsOff() {
    assertEquals("Paste a link first", readBlockedReason("", loading = false))
    assertEquals("Paste a link first", readBlockedReason("   ", loading = false))
    assertNull(readBlockedReason("https://replay.pokemonshowdown.com/x", loading = false))
    assertNull(readBlockedReason("", loading = true))
}
@Test fun everythingTheReplayShowedIsStillPlaced() {
    for (piece in listOf("Showdown replay link", "Paste a replay link", "Read the replay", "Paste a link", "Problem", "Try again", "You were:",
        "Pick your side to see their sets and save the match.", "Link my team (optional)", "TeamPickerRow(",
        "A linked team adds speed reads against your own builds to their sets.", "PixelTabRow(", "No key moments in this replay.",
        "Pick your side above to see their sets.", "lines are guesses from usage stats", "BestSourceLine(", "Only moves of the same priority",
        "No clear speed reads in this replay.", "Not brought", "From open team sheet", "Nothing revealed.", "Likely rest", "Save match",
        "Open team sheets", "MascotSpot("))
        assertTrue("ReplayScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.replay.ReplayScreenTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `ReplayViewModelTest`, `ToolSourcesTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Replay review says why Read is off; idle mascot`.

---

### Task 6: Spread optimizer and the shared Pokémon header (frame 79; T3, T4, T5, Q108)

**Files:**
- Create: `prep/OptimizerLayout.kt` (pure helpers)
- Modify: `prep/PrepUi.kt` (`SetHeader` 61), `prep/OptimizerScreen.kt` (main screen 154–249 only; `AddGoalSheet` 284 and below untouched, phase 10)
- Test: create `test/feature/prep/OptimizerLayoutTest.kt` (`ToolSourcesTest`, `PrepLogicTest` unchanged)

Today (code): `SetHeader` is a sprite + name title, "Nature · Item" and the source on two body lines, and an `ActionRow("Change")`; Goals has a secondary "Add goal"; "Leftover to" is a `FlowRow` of six `PixelFilterChip`s; "Find spread" is the gold button, disabled with no reason when there is no goal.

**Interfaces:**
- Consumes (phase 1): `SpriteSlot`, `Sprites.row` (40 dp), `PixelButton(…, style, enabled, disabledReason)`, `PixelFilterChip(label, selected, onClick, modifier, enabled, pressed, leading, opensList, role)`, `SectionCard(title, modifier, icon, trailing, hero, band, content)`; `MAX_GOALS = 6` (`core/domain/pro/prep/SpreadOptimizer.kt:38`); `Stat` and `Stat.short`.
- Produces (`OptimizerLayout.kt`):
  - `internal fun setHeaderLine(nature: String, item: String, source: String): String` = `"$nature · $item · $source"`
  - `internal enum class OptimizerGold { ADD_GOAL, FIND_SPREAD }`; `internal fun optimizerGold(goalCount: Int): OptimizerGold` = `ADD_GOAL` when `goalCount == 0`, else `FIND_SPREAD`
  - `internal fun findSpreadReason(goalCount: Int, running: Boolean): String?` = `"Add a goal first"` when `goalCount == 0 && !running`, else null
  - `internal fun goalCountText(count: Int): String` = `"$count of $MAX_GOALS"`
  - `internal fun leftoverColumns(availableDp: Float, chipNeedDp: Float, gapDp: Float = 6f): Int` = 6 when `6 * chipNeedDp + 5 * gapDp <= availableDp`, else 3
  - `internal fun leftoverNumber(order: List<Stat>, stat: Stat): Int?` = `order.indexOf(stat) + 1`, or null when absent
  - `SetHeader(data, side, source, onChange)` keeps its signature.

Look (html 79-spread-optimizer):
- `SetHeader`: a Row, gap 10, centred: `SpriteSlot(…, Sprites.row)`; a Column (weight 1): the name (`pokiType.cardTitle`), then `setHeaderLine(natureName, itemText, source)` (`pokiType.body`, `onSurfaceVariant`; today's nature and item texts; wraps at 1.3×, never cut); then, when `onChange != null`, `PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, spokenText = "Change <name>")` (Regular, 48 dp). Optimizer, Vs the meta (no Change) and KO odds all show it.
- Order (T3): "Your Pokémon" → "Goals" → `BestSourceLine` outside the cards (today's condition, line 200) → "Leftover to" → "Find spread" → progress, error, plans → the closing `HonestyNote`, as today.
- Goals: `SectionCard("Goals", trailing = { Text(goalCountText(goals.size), style = pokiType.numberDense, color = onSurfaceVariant) })`; the notice, the empty text ("Add up to 6 goals: survive a hit, KO a Pokémon, or outspeed one."), goal rows and the cap text as today; "Add goal" is full width with the plus glyph, `Primary` when `optimizerGold(n) == ADD_GOAL`, else `Secondary` (Q108 a).
- Leftover to: inside `BoxWithConstraints`, `leftoverColumns(maxWidth.value, widestChipNeed)` chips per row (widest chip = widest `Stat.short` label + a one-digit number + 6 gap + 2 × 10 padding), gap 6; each chip `Modifier.weight(1f).heightIn(min = 48.dp)` (T5) with `leading = { Text(n.toString(), style = pokiType.numberDense) }` when `leftoverNumber(order, stat)` is not null. The text under it stays ("Leftover SP stay unspent." / "In this order: HP, SpD, Def").
- Find spread: full width, `Primary` when `optimizerGold(n) == FIND_SPREAD`, else `Secondary`; `enabled = goals.isNotEmpty() && !running`; `disabledReason = findSpreadReason(goals.size, running)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun theHeaderLineSaysNatureItemAndSource() = assertEquals("Adamant · Life Orb · From the calc", setHeaderLine("Adamant", "Life Orb", "From the calc"))
@Test fun oneGoldActionAtATime() {
    assertEquals(OptimizerGold.ADD_GOAL, optimizerGold(0))
    assertEquals(OptimizerGold.FIND_SPREAD, optimizerGold(1))
    assertEquals(OptimizerGold.FIND_SPREAD, optimizerGold(MAX_GOALS))
}
@Test fun findSpreadSaysWhatIsMissing() {
    assertEquals("Add a goal first", findSpreadReason(0, running = false))
    assertNull(findSpreadReason(2, running = false)); assertNull(findSpreadReason(2, running = true))
}
@Test fun goalsCountUpToSix() { assertEquals("0 of 6", goalCountText(0)); assertEquals("6 of 6", goalCountText(6)) }
@Test fun sixChipsShareARowUntilTheyDoNotFit() {
    assertEquals(6, leftoverColumns(355f, 52f)) // 411 dp card: 6 × 52 + 30 = 342
    assertEquals(3, leftoverColumns(304f, 52f)) // 360 dp card
}
@Test fun chosenStatsAreNumberedInOrder() {
    val order = listOf(Stat.HP, Stat.SPD, Stat.DEF)
    assertEquals(1, leftoverNumber(order, Stat.HP)); assertEquals(3, leftoverNumber(order, Stat.DEF)); assertNull(leftoverNumber(order, Stat.ATK))
}
@Test fun everythingTheOptimizerShowedIsStillPlaced() {
    for (piece in listOf("BestSourceLine(", "liveSetNote(", "goals: survive a hit, KO a Pokémon, or outspeed one.", "Remove a goal to add another.",
        "Leftover SP stay unspent.", "In this order: ", "HonestyNote(PREP_ERROR)", "No spread meets every Must goal.", "Use spread", "To calc",
        "Sent to the calc", "That team is gone", "holds a different Pokémon now", "Exact for these goals", "AddGoalSheet("))
        assertTrue("OptimizerScreen lost $piece", piece in optimizerSrc)
}
```
(Use the `Stat` constant names as they are in the code.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.prep.OptimizerLayoutTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.prep.*`, `LiveUsageScreensTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Optimizer goals second, one gold action, numbered leftover order`.

---

### Task 7: Vs the meta (frame 79c; T6, T7, T8, Q109, Q110, Q111)

**Files:**
- Modify: `prep/MassCalcScreen.kt` (the `LazyColumn` items 100–147, `MassRowCard` 160)
- Test: create `test/feature/prep/VsMetaTest.kt`

Today (code): "Your Pokémon" card and `BestSourceLine`; one untitled card with Top 10/20/30, My/Their hits and two switches; status notes; one `PixelCard` per threat (sprite 32, label, "#N" or "%" from `usageValueText`, move line, range, KO badge, speed badge); `HonestyNote(massThreatsNote(…))` last.

**Interfaces:**
- Consumes: Task 6's `SetHeader`; phase 1 `KoVerdictBadge(text, kind, modifier, compact, announceKo, hits)`, `StatusBadge`, `SegmentedControl`, `PixelDivider`; `percentText(p)` (`pro/ProUi.kt`); `UsageMon` (`rank`, `usage`).
- Produces:
  - `internal fun vsMetaRankText(m: UsageMon, rankOnly: Boolean): String` = `"#${m.rank}"` when `rankOnly` (live), else `"#${m.rank} · ${percentText(m.usage)}"` (Smogon, Q110 b)
  - `internal fun vsMetaMoveLine(move: String?): String` = `move ?: "No damaging move"`

Look (html 79c-vs-the-meta):
- Items in order: "Your Pokémon" card (`SetHeader` without Change, `movesLine`, `skippedMovesLine`) and `BestSourceLine` under it (unchanged condition); `SegmentedControl(listOf("My hits", "Their hits"))` full width; the results; `SectionCard("Compare with")` holding `SegmentedControl(listOf("Top 10", "Top 20", "Top 30"))`, `SwitchRow("Use their top 3 spreads")`, `SwitchRow("Count Intimidate")`; then `HonestyNote(massThreatsNote(…))` (Q111 a).
- Results spot: the status notes and progress bars exactly as today; otherwise one `PixelCard` holding every row, `PixelDivider()` between rows; on Expanded two rows per line (today's `perRow`), 12 dp apart.
- Row: the whole row is one button (`clickable(role = Role.Button, onClickLabel = "Open in the calc")`, merged semantics, today's spoken text); `heightIn(min = 72.dp)`, 8 dp vertical padding, gap 10: `SpriteSlot(…, Sprites.row)`; a Column (weight 1, gap 4):
  1. the name (`pokiType.body` SemiBold, `breakAfterHyphen`) followed by `vsMetaRankText(…)` (`pokiType.numberDense`, `FontWeight.Normal`, `onSurfaceVariant`), then at the end the range (`pokiType.numberDense` SemiBold); the name line wraps, the range never moves under it;
  2. `vsMetaMoveLine(move)` (`pokiType.body`, `onSurfaceVariant`; the move with its catch, e.g. "Solar Beam, charges first", Q109 a);
  3. the KO badge at the start and the speed badge at the end (`Arrangement.SpaceBetween`); when they cannot share the line (today's `maxWidth >= 290.dp × min(fontScale, ChromeMaxFontScale)` rule, T8) the speed numbers go under the word as today.

- [ ] **Step 1: Write the failing tests** (`mon` from `app.pokihelp.core.data.meta.MetaFixtures`)

```kotlin
@Test fun smogonKeepsItsShareLiveShowsTheRank() {
    val m = mon("garchomp", 1, 0.414)
    assertEquals("#1 · 41.4%", vsMetaRankText(m, rankOnly = false))
    assertEquals("#1", vsMetaRankText(m, rankOnly = true))
}
@Test fun aRowWithoutAMoveSaysSo() {
    assertEquals("No damaging move", vsMetaMoveLine(null))
    assertEquals("Solar Beam, charges first", vsMetaMoveLine("Solar Beam, charges first"))
}
@Test fun everythingVsTheMetaShowedIsStillPlaced() {
    for (piece in listOf("SetHeader(", "skippedMovesLine(", "BestSourceLine(", "My hits", "Their hits", "Compare with", "Top 10", "Use their top 3 spreads",
        "Count Intimidate", "No usage data yet.", "HonestyNote(PREP_ERROR)", "Nothing to show:", "KoVerdictBadge(", "speedWord(", "Opens in the calc.",
        "massThreatsNote("))
        assertTrue("MassCalcScreen lost $piece", piece in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.prep.VsMetaTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `ToolSourcesTest`, `LiveUsageScreensTest`, `MetaLogicTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Tools: Vs the meta rows with damage, KO and Speed together; compare settings below`.

---

### Task 8: Full gate and the 08-tools pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p9`).

- [ ] **Step 1: Run the full gate on `redesign-p9` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (the count rises by the tests added above; list them); debug APK builds; lint 0 errors and no warning or hint beyond the baseline (17 warnings, 4 hints, or the last merged phase's counts; compare `app/build/reports/lint-results-debug.txt`). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows: `TypeChartLogicTest.pickerColumnsNeverCutAName` (Task 1), one added test in `TypeChartLogicTest` (Task 2), new test files and nothing else. The guards in Global Constraints are unchanged. `git diff redesign --stat` lists no file outside `feature/typechart`, `feature/teams/CounterScreen.kt`, `feature/pro/ProHubScreen.kt`, `feature/replay/ReplayScreen.kt`, `feature/prep/{PrepUi,OptimizerScreen,OptimizerLayout,MassCalcScreen}.kt` and their tests (the "no design-system or shell file" promise).

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`. Make sure one saved team exists.
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture to `<scratchpad>\p9\<state>-<setup>.png` (`adb exec-out screencap -p`):
   - `70-type-chart`: Defending, nothing picked; `70-picked`: Dragon + Ground picked; `70-matrix`: scrolled to the full chart with one cell traced.
   - `71-counters`: Counters with no threat.
   - `72-all-tools`, `73-all-tools-scrolled`.
   - `78-replay`: idle; `78-blank`: the field empty (Read off with "Paste a link first").
   - `79-optimizer`: no goals; `79-goal`: one goal added (Find spread gold, Add goal secondary, numbered leftover chips).
   - `79c-vs-the-meta`: opened from a team slot, scrolled to the results and once to the Compare card.
3. Undrawn states, 411 dp light and dark only: type chart Attacking with Fire picked; Replay problem (airplane mode, then Read) and Replay ready on all four tabs; Counters with no saved teams; the Optimizer while searching and with plans; Vs the meta with no usage file (if reachable) and with Their hits; Pro mode All tools; KO odds' header (Task 6's `SetHeader`); a wide window (`adb shell wm size 1280x800`, back with `reset`) for the type chart side by side and Vs the meta two rows per line.
4. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p9` merges into `redesign`, open every picture from Step 3 (light, dark, 360 dp, 1.3×) and look for: a blank area where content should be (a bar or card that took the whole screen); a control squashed to a thin bar or sliver (segments, picker tiles, leftover chips, matrix rows); text cut off or overlapping (type names, matrix numerals, Vs the meta ranges); the matrix wider than the screen; a 48 dp target that drew smaller (other than matrix cells). Scroll each screen to its end once at 360 dp × 1.3×. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed, what differs from the frames and why (the picker's stacked fallback below 360 dp × 1.3×; today's empty and caption texts kept over the design's shorter ones; the Replay idle mascot at the spot size; the Counters no-teams block without its own mascot; the matrix cells under 48 dp by Q106), the one test changed on purpose, test and lint counts, the smoke check's findings and fixes, and the pictures. Do not claim a setup was checked if its picture was not taken.
