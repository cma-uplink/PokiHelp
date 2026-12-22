# Wardeko redesign, phase 2: Calc (Damage, Reverse, Saved, Pro tools) and Stat tiers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Calc tab (Damage, Reverse, Saved, the Pro tools sheet) and the Stat tiers screen take the 01-calc layouts of the Wardeko redesign, using the shared pieces phase 1 built, without dropping anything the screens show today.

**Architecture:**
- Phase 1 already restyled every shared piece (tokens, slab, controls, badges, source line, sheets, icons). This phase changes only **layouts** in `feature/calc`, `feature/promode/ProCalc.kt` and `feature/speed`.
- New calc pieces are small files in `feature/calc`: `CalcTools.kt` (3-way control + Pro tools), `CalcHero.kt` (hero, merged speed row, credit), `PinnedVerdict.kt`, `SideSwitch.kt`, `SidePanel.kt`, `ItemSwaps.kt`, `CalcActionRow.kt`. Each layout decision that can be tested lives in a pure `internal fun` beside its composable.
- The sticky verdict and side switch are an overlay on the existing scrolling `Column`: the screen measures where the hero ends and where the switch starts, and a pure `pinState(…)` decides what to pin. No `LazyColumn` rewrite.
- Stat tiers keeps its `LazyColumn`; the "Compare Pokémon" control moves to a bottom bar local to `feature/speed`.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 01-calc (20–27), conflicts C1–C16 and ST1–ST4, questions Q26–Q36 and the general Q17, Q22, Q23, Q24. Phase 1 plan: `docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md` (its names and signatures are used below). The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Damage Calc", `html/01-calc/*.html`, `png/01-calc/*.png`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `calc/` = `app/src/main/java/app/pokihelp/feature/calc/`; `speed/` = `…/feature/speed/`; `promode/` = `…/feature/promode/`; `test/` = `app/src/test/java/app/pokihelp/`; `ds/` = `…/core/designsystem/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `1214e278` (phase 1 merged, its layout fixes at `7d9e28f7`). Phase 1 as built, where it differs from its plan: `ActionSheet.kt`, `StatusBadge.kt` (was `StatusTag`) and the new `GuessTag.kt` live in `ds/components`; the solid divider is `PixelDivider` (no `DashedDivider` is left, `DividerTest` guards it); the tool and header types name their `IconMeaning` `icon` (`HomeTool.icon`, `SearchTool.icon`, `LinkHeader(…, icon, …)`, `SectionHeader(…, icon)`, `SectionCard(…, icon)`; `AppIcon(meaning, …)`, `appIconVector(meaning)`, `SheetAction.meaning`, `ProTool.meaning` keep theirs), so this plan's new `ProToolRow` uses `icon` (phase 4 adopts `icon` too); `SheetAction` keeps a `meaning` constructor (`SheetAction(label, meaning, detail, onClick)`, theme-aware icon, no `opensList`); `appIconVector(meaning)` gives the registry icon in the current theme's colouring; lint baseline is 0 errors, 17 warnings, 4 hints. Line numbers below are from that commit.

## Shared files

**This phase edits no design-system or shell file.** Phases 3 and 4 can be built at the same time without merge order constraints from this plan. The calc files are shared with the set builder track (below).

Read-only dependencies (used, not changed):
- `ui/PokiHelpAppUi.kt`: `CalcScreen(…)` keeps its signature (`onSpeedTiers`, `onCounters`, `onOpenTool`, `onProGo` keep their meaning), so the call at lines 532–543 (`onSpeedTiers` 536, `onCounters` 537) needs no edit. `SpeedScreen(…)` (line 591) keeps its signature.
- `feature/teams/TeamSheets.kt`: `ItemField`, `NatureField`, `AbilityField`, `ItemSheet`, `NatureSheet` are used as they are; the calc only lays them out two per row through their `modifier`. Their "label above the value" look (design `.fld`, min 52 dp) is the team editor's (frame 40, phase 3). Until phase 3 merges, calc fields keep the phase-1 look of `PickerFrame`.
- `feature/teams/TeamPicker.kt` (`TeamPickerRow`, Stat tiers My team): unchanged here; the dropdown is phase 7 (Q97).
- `feature/meta/BestUsageUi.kt` (`BestSourceLine`), `feature/teams/page/FoesControl.kt` (`LIVE_GUESS_NOTE`), `feature/promode/ProSwitchBar.kt`, everything in `ds/`: unchanged.
- No ds `BottomActionBar` is added: Stat tiers' bar is private to `speed/`. If a later phase adds a ds bar, swapping it in is a follow-up.

### Parallel track: set builder plan 3, Task 4 ("Open calc" keeps the Mega, all 4 moves and shiny)

`docs/superpowers/plans/2026-12-22-set-builder-3-mega-shiny.md` runs on `redesign` at the same time and changes the calc hand-off. Whichever of the two merges into `redesign` second rebases on the other. **Phase 2 keeps every addition of set builder 3 Task 4.** Overlap, file by file:

| File | Set builder 3 Task 4 | Phase 2 | What the second to merge does |
|---|---|---|---|
| `calc/CalcLogic.kt` | `Side(…, shiny: Boolean = false, setMoves: List<String> = emptyList())` appended; `withSpecies` resets both | not edited | nothing |
| `calc/CalcSets.kt` | new `calcAttackerFromSlot(data, slot)`; `calcSideFromSlot` clears `shiny` and `setMoves` | not edited | nothing |
| `calc/CalcPickers.kt` | `MovePickerSheet(…, setMoves: List<String> = emptyList())` with a "This set" group; `movePickerGroups(…)` | not edited | nothing |
| `calc/CalcScreen.kt` | line 271 (`Picker.MOVE -> MovePickerSheet(…)`) passes `setMoves = state.inputs.attacker.setMoves` | Task 1 (tools row, sheet), Task 5 (rewrites `CalcContent`, the picker block included) | Task 5 keeps the `setMoves` argument in the `Picker.MOVE` call |
| `calc/CalcCards.kt` | line 192: `SpeciesRow` takes `shiny` and passes `shownShiny(side, s)` to `SpriteDisc`; `internal fun shownShiny(side: CalcSide, s: Side): Boolean` | Task 3 (helpers), Task 5 deletes `SpeciesRow` and the old cards | the shiny moves to the attacker tile of `SideSwitch` (Task 3): its `SpriteSlot(…, shiny = shownShiny(CalcSide.ATTACKER, state.inputs.attacker), …)`; the defender tile never passes shiny; `shownShiny` is kept (moved to `SideSwitch.kt` if it lived beside `SpeciesRow`) |
| `ui/PokiHelpAppUi.kt` | lines 158 and 559: `slotToCalcSide` → `calcAttackerFromSlot` | not edited | nothing |
| `test/feature/calc/CalcHandOffTest.kt` (new), `TeamToCalcTest`, `CalcViewModelTest` | added / changed there | not edited | stay green and unchanged |

If phase 2 merges first, set builder 3 Task 4's `CalcCards.kt:192` site no longer exists: its implementer passes shiny in `SideSwitch.kt` (attacker tile) instead, and finds the `MovePickerSheet` call in the new `CalcContent`. Neither track drops the other's tests.

## Global Constraints

- **Start point:** the `redesign` tip with all of phase 1 merged (names below already match `1214e278`). If a name below differs on the tip you start from (for example after a set builder merge), use the merged name and say so in the commit body.
- **Branch:** phase branch `redesign-p2` off `redesign`; each task on its own branch and git worktree off `redesign-p2`, merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only. Calculations, data, storage, routes and features stay. Never drop information a screen shows today: undrawn pieces are kept and placed as the rules below say.
- **Live data:** every surface showing live data names its source and date. The credit is verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, drawn by phase 1's `BestSourceLine`/`DataSourceLine` (second line "Doubles · updated 22 Dec 2026", no regulation, Q16). On fallback the same spot shows the Smogon line or the Sample tag (Q17). Smogon only as a whole fallback.
- **Guesses:** a live set with a typical nature and SP (`liveSetNote(…) == LIVE_GUESS_NOTE`) carries phase 1's `GuessTag()`.
- **Colour meaning:** gold (`primaryContainer`) only for the current selection or the one main action. Teal (`pokiColors.value`) for a set value. Status has a glyph and a word.
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`), never fixed: verdict 80, side tiles 60, rows 48/56/64, Stat tiers bar 72 (Q22). Everything works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Singles (Q24: same layouts, Doubles-only parts hidden as today) and Pro mode.
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls: there it either does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way, and side-by-side segments shrank to a thin bar). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. This applies to the side switch tiles (Task 3), the item swap rows (Task 4), the action row (Task 4), the pinned overlay (Task 5) and the Stat tiers bar (Task 7). JVM tests cannot see layout, so the emulator smoke check in Task 8 is part of the gate.
- **Pro mode (Q4, Q30):** Pro keeps its own cards (`ProResultCard` with the 16 rolls always shown, `ProStatsTable`, `ProItemTable`) restyled, gets the side switch, and has no pinned verdict. Compact controls come from `LocalDenseTokens`.
- **States (Q23):** loading, empty and error states keep today's wording and restyle through phase-1 tokens (skeletons stay, `EmptyState` has no card of its own).
- **Tests:** a test that pins the old look is changed on purpose in the one task named for it. Never weaken or delete a test to make it pass. Guards that stay green and unchanged: `LiveEverywhereTest`, `LiveUsageScreensTest.featuresWithSetsReadBestUsage` (CalcScreen.kt and SpeedScreen.kt must keep reading `bestUsageFlow`), `BigSlotsTest` (no `SpriteStyle.Smooth` in calc files), `SourceNamesTest` (`usageTag` stays), `ProCalcTest`, `ProSwitchBarTest`, `ReverseCalcTest`, `CalcPolishTest`, `SpeedPolishTest`, `TierLayoutTest`, `StatPickerTest`, `PercentSizeTest`, `CompareHeaderFitTest`, `ToolSourcesTest`; phase 1's guards `ControlSizesTest` (no static `Dense.chipTile`/`iconTile`/`buttonTile`/`segmentTrack` read outside `Tokens.kt` and `ProDensity.kt`: read `LocalDenseTokens.current`), `DividerTest` (no dashed divider), `BadgesAndMenusTest`, `NavColumnWidthsTest`; and, once set builder 3 Task 4 is merged, `CalcHandOffTest`, `TeamToCalcTest`, `CalcViewModelTest`.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back).
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.calc.CalcToolsTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p2-<task>" --console=plain`. Never a plain `gradlew --stop`. At most 3 builders at once (RAM).
- **Commits:** at least one per task, message style `Calc: three-way tools control and the Pro tools sheet`, a body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, then `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 8). Run integration tests in a separate detached worktree, never in the worktree being merged into (phase 1 ruling: a merge must not race a running Gradle).

## Review Focus

- **Rolls opened, Compare switched on, or text at 1.3× while scrolled:** the hero's height changes; the pinned verdict must appear exactly when the full hero has left the top and the switch must pin under it, never both missing or doubled. Owned by Task 5 (`pinStateFollowsTheMeasuredEdges`).
- **360 dp and 1.3× text:** "Pro tools" turns into its icon, field pairs stack one per row, the move shows its type symbol only, rolls drop to 4 columns; nothing clips. Owned by Task 1 (`toolsRowFits…`) and Task 3 (`pairFits…`, `moveChipSize…`), Task 2 (`rollColumns…`).
- **Smogon fallback, Sample, or no usage file:** the credit spot under the hero shows the Smogon line, the Sample tag or nothing; the speed row never says "· Ladder". Owned by Task 2 (`heroSourceNamesTheUsageItShows`, `speedRowSaysEachNumberOnce`).
- **A priority move or a speed tie:** the speed row's first line does not carry the attacker's Speed, so the second line adds it once. Owned by Task 2 (`speedRowSaysEachNumberOnce`).
- **Stat tiers in My team with no team, or with a pinned foe:** the bottom bar shows the right actions (none with no team). Owned by Task 7 (`barActionsFollowModeAndPin`).
- **A team's set opened in the calc (after set builder 3 Task 4):** the attacker tile shows the Mega and its shiny sprite, the defender tile never shows shiny, and the move picker still lists "This set" first. Owned by Task 3 (sprite) and Task 5 (picker call); checked on the emulator in Task 8.
- **Pages that look fine in tests but not on a phone:** blank areas, a control squashed to a sliver, a bar that fills the screen. Owned by Task 8's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Tools row and Pro tools · 6 Reverse and Saved · 7 Stat tiers | 1: `CalcTools.kt`, `CalcScreen.kt` · 6: `ReverseTab.kt`, `SavedTab.kt`, `SavedCalcs.kt`, `CalcExtrasUi.kt` (REVERSE_HELP only) · 7: `speed/*` |
| B | 2 Hero and pinned verdict · 3 Side switch and panel · 4 Item swaps, Spread, Field, action row | 2: `calc/CalcResultCard.kt` (not the ds file of the same name), `CalcHero.kt`, `PinnedVerdict.kt`, `CalcFormat.kt`, `CalcExtrasUi.kt` (line 340 only) · 3: `SideSwitch.kt`, `SidePanel.kt`, `CalcCards.kt` · 4: `ItemSwaps.kt`, `CalcActionRow.kt`, `FieldPanel.kt`, `FieldPresets.kt`, `CalcExtrasUi.kt` (the Doubles spread section, lines 260–312) |
| C | 5 Damage assembly, Pro calc, cleanup | `CalcScreen.kt`, `CalcCards.kt`, `CalcResultCard.kt`, `CalcExtrasUi.kt`, `promode/ProCalc.kt` |
| D | 8 Full gate and pictures | none |

Merge a wave's branches into `redesign-p2` one at a time (whole unit-test suite after each merge) before the next wave. In wave B, Tasks 2 and 4 both touch `CalcExtrasUi.kt` in hunks about 30 lines apart (Task 2: the `MetaSpeedSheet` visibility at line 340; Task 4: `SpreadCard` and `SpreadRow` at 268–312); they merge without conflict. Wave-B pieces are added beside the old ones and wired in Task 5, so each wave-B task compiles and ships alone. If set builder 3 Task 4 merges into `redesign` while phase 2 is under way, merge `redesign` into `redesign-p2` before the next wave starts and apply the "Parallel track" table above (the wave that owns the file does it: Task 3 for the shiny tile if it has not merged yet, else Task 5).

## Tests that pin the old look

- `test/feature/calc/CalcControlsTest.toolsAndReverseChoicesReadPlainly`: changed in Task 1 (CalcTool loses Stat tiers and Counters, C2/Q26).
- No other test pins the calc or Stat tiers look. Checked: `PercentSizeTest` (`pickPercentSize` unchanged), `CalcPolishTest` (`metaSpeedText`, `reverseQuestion` unchanged), `SourceNamesTest` (`usageTag` kept for Stat tiers), `StatPickerTest` (`statScrollTarget`, `hintFits` kept), `TierLayoutTest`/`SpeedPolishTest` (`tableSpec`, widths unchanged), `ProCalcTest`, `ProSwitchBarTest`, `CompareHeaderFitTest`, `BigSlotsTest`, `LiveUsageScreensTest`.

---

### Task 1: Three-way tools control and the Pro tools sheet (frames 20, 27; C1–C3, Q26, Q27, Q34)

**Files:**
- Create: `calc/CalcTools.kt`
- Modify: `calc/CalcScreen.kt` (move `CalcTool` (line 164), `ToolsRow` (168) out and delete `CalcProTools` (147); wire the sheet)
- Test: `test/feature/calc/CalcControlsTest.kt` (changed on purpose), create `test/feature/calc/CalcToolsTest.kt`

Today (code): `ToolsRow` is a sideways-scrolling row of five `PixelFilterChip`s (Damage, Reverse, Saved, Stat tiers, Counters) and calls `HelpInTopBar(helpFor(selected))`; `CalcProTools` is a separate row under it, shown only when `PREP_READY`: `PixelButton("Pro tools", …, icon = appIconVector(IconMeaning.AllTools), spokenText = "Pro tools: optimize, vs the meta, KO odds")` opening an `ActionSheet` of three `SheetAction(label, meaning, detail)` rows. `CalcContent` takes it as `proTools: (@Composable () -> Unit)?`.

**Interfaces:**
- Consumes (phase 1): `SegmentedControl(options, selected, onSelect, modifier, …, allowStack = false)` (48 dp row; labels step 14 → 13 → 12 sp before they ellipsize); `PixelButton(text, onClick, modifier, style, icon: ImageVector?, …, spokenText, …, size)` (registry icons draw at 20 dp, glyphs at 16 dp); `appIconVector(meaning): ImageVector` (current theme's colouring); `AppIcon(meaning, contentDescription, modifier, size)`, `AppIconSize.button = 20.dp`, `AppIconSize.tile = 24.dp`; `ActionSheet(title, actions, onDismiss)` and `SheetAction(label, icon: ImageVector, detail, selected, opensList = false, destructive = false, onClick)` in `ds/components/ActionSheet.kt`; `PixelSurface` raised secondary tile.
- Produces:
  - `enum class CalcTool(val label: String) { DAMAGE("Damage"), REVERSE("Reverse"), SAVED("Saved") }` (same package, so `helpFor` and callers compile).
  - `enum class ProToolTarget { STAT_TIERS, COUNTERS, OPTIMIZER, VS_META, KO_ODDS }`
  - `internal data class ProToolRow(val label: String, val detail: String, val icon: IconMeaning, val target: ProToolTarget)` (`icon`, the code's name for every `IconMeaning` parameter)
  - `internal fun proToolRows(prepReady: Boolean): List<ProToolRow>`
  - `internal fun toolsRowFits(availableDp: Float, segmentNeedDp: Float, proLabelDp: Float, gapDp: Float = 8f): Boolean` = `segmentNeedDp + gapDp + proLabelDp <= availableDp`
  - `@Composable internal fun ToolsRow(selected: CalcTool, onSelect: (CalcTool) -> Unit, onProTools: () -> Unit)`
  - `@Composable internal fun ProToolsSheet(prepReady: Boolean, onPick: (ProToolTarget) -> Unit, onDismiss: () -> Unit)`
  - `CalcContent(…)` loses `proTools`; gains `onOpenTool: (String) -> Unit = {}` and `prepReady: Boolean = PREP_READY`; keeps `onSpeedTiers`, `onCounters`, `onOpenOptimizer`.

Look (html 20-calc-top, 27-pro-tools-sheet):
- One row, 8 dp gap, `screenPadding()` sides: the segmented control (Damage, Reverse, Saved; weight 1, `allowStack = false`) then the Pro tools button: `PixelButton("Pro tools", onProTools, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.AllTools), spokenText = …)` (Regular size, so it keeps the 48 dp target; the design's "padding 0 10, gap 6" is `PixelButtonSize.Compact`, which is 40 dp tall); spoken "Pro tools: stat tiers, counters, optimize, vs the meta, KO odds" (prep words only when `prepReady`).
- Q34: measure the three segment labels and "Pro tools" in the label style at 14 sp (phase-1 `forLabel` rules apply). The segments are equal width, so `segmentNeedDp` = (widest label + 8 dp segment slack) × 3 + 8 dp track (1 dp border + 3 dp padding, each side), the same sum `segmentsFitSideBySide` uses; `proLabelDp` = label + 20 (icon) + 8 (gap) + 2 × 14 (padding; 2 × 10 on a narrow window, as `PixelButton` does). The test inputs below are the design's measured widths and stay as they are. When `toolsRowFits` is false the button is a 48×48 raised secondary tile holding `AppIcon(IconMeaning.AllTools, "Pro tools", size = AppIconSize.tile)` with the same spoken text. The three choices keep full words.
- `HelpInTopBar(helpFor(selected))` stays.
- Sheet (Q26, Q27): `ActionSheet("Pro tools", …)`, every row `opensList = true`, in this order, details verbatim: Stat tiers "Who outspeeds whom" (`IconMeaning.StatTiers`); Counters "Who beats a Pokémon" (`Counters`); Optimize SP "Stat Points that meet your goals" (`Optimizer`); Vs the meta "This attacker against the top threats" (`VsMeta`); KO odds "KO chances over two turns" (`KoOdds`). The last three only when `prepReady`. Each row is `SheetAction(row.label, appIconVector(row.icon), row.detail, selected = null, opensList = true) { onPick(row.target) }`: `appIconVector` picks the theme's colouring as `AppIcon` does. (The theme-aware `SheetAction(label, meaning, detail, onClick)` constructor that today's `CalcProTools` uses has no `opensList`, and `ds/` is not edited in this phase.)
- Routing keeps today's paths exactly (Q26 a): STAT_TIERS → `onSpeedTiers()` (CalcScreen already turns it into `onProGo(Routes.SPEED)` in Pro mode); COUNTERS → `onCounters()`; OPTIMIZER → `onOpenTool(Routes.optimizer())`; VS_META → `onOpenTool(Routes.massCalc())`; KO_ODDS → `onOpenTool(Routes.KO_ODDS)`. The button always shows (Q27 a).
- `CalcScreen` passes `onOpenTool` and stops building `proTools`; `onOpenOptimizer` keeps today's `if (PREP_READY) …` form (line 131).

- [ ] **Step 1: Change the pinned test and write `CalcToolsTest` (failing)**

In `CalcControlsTest.toolsAndReverseChoicesReadPlainly` replace the first assertion (line 135, today `listOf("Damage", "Reverse", "Saved", "Stat tiers", "Counters")`; Stat tiers and Counters moved to Pro tools, C2):
```kotlin
assertEquals(listOf("Damage", "Reverse", "Saved"), CalcTool.entries.map { it.label })
```
`CalcToolsTest`:
```kotlin
@Test fun proToolsAlwaysHoldStatTiersAndCounters() =
    assertEquals(listOf("Stat tiers", "Counters"), proToolRows(prepReady = false).map { it.label })
@Test fun prepToolsFollowInTheDesignOrder() {
    val rows = proToolRows(prepReady = true)
    assertEquals(listOf("Stat tiers", "Counters", "Optimize SP", "Vs the meta", "KO odds"), rows.map { it.label })
    assertEquals(listOf("Who outspeeds whom", "Who beats a Pokémon", "Stat Points that meet your goals", "This attacker against the top threats", "KO chances over two turns"), rows.map { it.detail })
    assertEquals(ProToolTarget.entries, rows.map { it.target })
    assertEquals(listOf(IconMeaning.StatTiers, IconMeaning.Counters, IconMeaning.Optimizer, IconMeaning.VsMeta, IconMeaning.KoOdds), rows.map { it.icon })
}
// Widths measured from html 20-calc-top: segment 225 dp, labelled button 127 dp; pixel labels grow to 1.15× at 1.3× text.
@Test fun toolsRowFitsAt411() = assertTrue(toolsRowFits(379f, 225f, 127f))
@Test fun proToolsIsAnIconAt360() = assertFalse(toolsRowFits(328f, 225f, 127f))
@Test fun proToolsIsAnIconAtLargeText() = assertFalse(toolsRowFits(379f, 249f, 139f))
```

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.calc.CalcToolsTest" --tests "app.pokihelp.feature.calc.CalcControlsTest" --console=plain`
Expected: compile errors (`proToolRows`, `toolsRowFits` unknown), then the label list fails.

- [ ] **Step 3: Implement `CalcTools.kt` and wire `CalcScreen.kt`** (CalcContent's `when (t)` loses the TIERS/COUNTERS branches; a `var proOpen by rememberSaveable` opens `ProToolsSheet`).

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `git add -- app/src/main/java/app/pokihelp/feature/calc app/src/test/java/app/pokihelp/feature/calc` then `git commit` with message `Calc: three-way tools control; Stat tiers and Counters in the Pro tools sheet` (body: "Changed on purpose: CalcControlsTest.toolsAndReverseChoicesReadPlainly").

---

### Task 2: Hero, merged speed row, credit and the pinned verdict pieces (frames 20, 21, opened; C4, C5, C15, Q17, Q32)

**Files:**
- Create: `calc/CalcHero.kt` (`HeroSpeedRow`, `HeroSource`, pure helpers), `calc/PinnedVerdict.kt`
- Modify: `calc/CalcResultCard.kt` (`ResultCard` 106, `headlinePercentSp` 173 and its KDoc, `BigPercent` 177, `HpRollBar` 199, `RollsList` 236, `countUp` 95; leave `ItemStrip` 249 for Task 5), `calc/CalcFormat.kt` (`PERCENT_COMPACT`, line 39, today 26), `calc/CalcExtrasUi.kt` (only `private fun MetaSpeedSheet` at line 340 → `internal`)
- Test: create `test/feature/calc/CalcHeroTest.kt`

**Interfaces:**
- Consumes (phase 1): `PixelCard(modifier, color, selected, onClick, kind = CardKind.Hero, band = …, chevron, content)` (c8, 5 dp band, content 18 dp in, `surfaceContainer` fill, `outline` edge); `PokiTypography.numberHero` (28/32, 600, −0.03 em), `numberMid` (20/24), `numberDense` (14/20, 500), `caption` (12/16, 500: set `FontWeight.Normal` where this plan says "caption 400"); `KoVerdictBadge(text, kind, modifier, compact, announceKo, hits)` flat/outlined; `Motion.glideMs = 200`; `BestSourceLine(b, modifier, selectedRegulation)` (`feature/meta/BestUsageUi.kt`; two-line live form, Smogon line, Sample tag); `PixelDivider()`. Today `BigPercent` draws `NumberStyle` Medium and `HpRollBar(r: MoveDamage, sitrus: Boolean)` has a fixed 12 dp bar with `body` labels.
- Produces:
  - `internal data class HeroSpeedLines(val first: String, val second: String?)`; `internal fun heroSpeedLines(state: CalcUiState): HeroSpeedLines`
  - `internal fun heroSourceUsage(state: CalcUiState): BestUsage?` = `state.usage?.takeIf { it.format != null }`
  - `internal fun rollColumns(availableDp: Float, cellDp: Float, gapDp: Float = 12f): Int` = 8 when `8 * cellDp + 7 * gapDp <= availableDp`, else 4
  - `internal fun pinnedVerdictSpoken(state: CalcUiState): String`
  - `@Composable internal fun HeroSpeedRow(state: CalcUiState)`, `@Composable internal fun HeroSource(state: CalcUiState, modifier: Modifier = Modifier)`
  - `@Composable internal fun PinnedVerdict(state: CalcUiState, onExpand: () -> Unit, modifier: Modifier = Modifier)`
  - `ResultCard(state, modifier)` keeps its name and signature.

Expanded hero (html 20-calc-top; Hero card padding 10 12 2 18, gap 6):
1. `MascotRow(calcCue(…))` with the headline "Garchomp Earthquake → Incineroar" (`pokiType.body` SemiBold) over the % (`BigPercent`), mascot 48 dp at the end, as today.
2. `BigPercent`: base style `pokiType.numberHero`; sizes: 32 sp on Medium+ windows, **28** on Compact (`PERCENT_COMPACT = 28`, the design's numberHero), 22 under 360 dp (`PERCENT_NARROW` unchanged), 18 sp fallback (`pickPercentSize` unchanged). At 1.3× the size scales with text and must stay on one line (the 18 sp fallback covers it).
3. `HpRollBar` 12 dp; under it "HP left after hit" / "Sitrus at 50%" in `caption` 400 (today `body`). Colours unchanged (spec: HP bar unchanged).
4. One wrapping row: `KoVerdictBadge(…)` left; the rolls toggle right ("94–112 of 202 HP" in `pokiType.numberDense` + chevron, 48 dp target, today's labels).
5. Opened: `RollsList` in an aligned grid of `rollColumns(…)` columns (cell width = measured "888" in `numberDense`), 12 dp gaps, each roll right-aligned in its cell, groups labelled as today; then `SPEED_FOOTNOTE` (`body`, `onSurfaceVariant`).
6. The sentence (`body` Medium), then `accuracyLine`, `applied` (both `body`, `onSurfaceVariant`), `setterNote`, the warning row (warn glyph + words): all kept in today's order (Q32 a).
7. `PixelDivider()`, then `HeroSpeedRow`: min 48 dp, bolt glyph, first line `HeroSpeedLines.first` (`body` Medium), second line `second` (`body`, `onSurfaceVariant`), chevron at the end only when `state.metaSpeed != null` (tap opens `MetaSpeedSheet`, today's list and its `BestSourceLine`). Spoken "Speed: <first>. <second>".
8. Under the card (outside it): `HeroSource(state)` = `BestSourceLine` of `heroSourceUsage(state)`, nothing when null. Live: the linked two-line credit; Smogon: the Smogon line; Sample: the Sample tag (Q17).

`heroSpeedLines`: `first = state.speedLine`; `second = state.metaSpeed?.let { metaSpeedText(it, state.inputs.trickRoom) + (" · ${state.attackerSpeed} Speed" when the number is not already a whole word in `speedLine`) }` (word match `Regex("\\b${state.attackerSpeed}\\b")`). No `usageTag`: the credit names the source (C5).

Pinned verdict (html 21-calc-mid): Hero card, padding 8 12 8 18, gap 6, `heightIn(min = 80.dp)`. Row 1: a warn glyph first when `state.warning != null` (Q32 a), the % range in `numberMid` (weight 1), the `KoVerdictBadge`, a chevron-down glyph. Row 2: `HpRollBar` at 10 dp with no labels (add a `labels: Boolean = true` and `height: Dp = 12.dp` parameter to `HpRollBar`). Row 3, `caption` 400, space-between: "94–112 of 202 HP" and `state.speedLine`; it wraps at 1.3×. The whole card is one button: `onClickLabel = "Show the full result"`, `contentDescription = pinnedVerdictSpoken(state)`. The band colour is the same KO band as the hero.

`pinnedVerdictSpoken` = `"${formatRange(min, max)} of HP, ${badgeText(ko)}, ${r.min}–${r.max} of ${r.defenderHp} HP, ${speedLine}."` plus `" Warning: $warning."` when set.

- [ ] **Step 1: Write `CalcHeroTest` (failing)** (build states with `buildState(defaultInputs(RealData.data), RealData.data, …)` as `CalcControlsTest` does)

```kotlin
@Test fun speedRowSaysEachNumberOnce() {
    val s = buildState(d, data, usage = usage.asBestPair()) // CalcPolishTest's fixtures
    val m = s.metaSpeed!!
    val lines = heroSpeedLines(s.copy(speedLine = "Garchomp first · 154 vs 80", attackerSpeed = 154))
    assertEquals("Garchomp first · 154 vs 80", lines.first)
    assertEquals(metaSpeedText(m), lines.second)
    assertFalse("Ladder" in lines.second!! || "Speed" in lines.second!!)
    val prio = heroSpeedLines(s.copy(speedLine = "Garchomp first · priority", attackerSpeed = 154))
    assertEquals(metaSpeedText(m) + " · 154 Speed", prio.second)
    // "80" inside "180" is not the number: whole words only.
    assertEquals(metaSpeedText(m) + " · 80 Speed", heroSpeedLines(s.copy(speedLine = "Incineroar first · 180 vs 79", attackerSpeed = 80)).second)
    assertNull(heroSpeedLines(s.copy(metaSpeed = null)).second)
}
@Test fun heroSourceNamesTheUsageItShows() {
    val s = buildState(defaultInputs(data), data)
    assertNull(heroSourceUsage(s.copy(usage = null)))
    assertNull(heroSourceUsage(s.copy(usage = BestUsage(null, null))))
    val smogon = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon") // MetaFixtures, as SourceNamesTest
    assertEquals(smogon, heroSourceUsage(s.copy(usage = smogon)))
    val sample = BestUsage(format(mon("garchomp", 1, 0.3)), "Sample")
    assertEquals(sample, heroSourceUsage(s.copy(usage = sample)))
}
@Test fun rollColumnsDropToFourWhenEightDoNotFit() { assertEquals(8, rollColumns(355f, 27f)); assertEquals(4, rollColumns(304f, 35f)) }
@Test fun pinnedVerdictSaysTheWarning() {
    val s = buildState(defaultInputs(data), data)
    assertFalse("Warning" in pinnedVerdictSpoken(s.copy(warning = null)))
    assertTrue(pinnedVerdictSpoken(s.copy(warning = "Champions lacks this ability")).endsWith("Warning: Champions lacks this ability."))
    assertTrue(s.speedLine in pinnedVerdictSpoken(s))
}
@Test fun compactPercentIsTheDesignsHeroSize() = assertEquals(28, PERCENT_COMPACT)
```
(`d`, `data`, `usage`: copy `CalcPolishTest`'s fixtures; `format`, `mon`: `app.pokihelp.core.data.meta.MetaFixtures`.)

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.calc.CalcHeroTest" --console=plain`

- [ ] **Step 3: Implement** (the old `MetaSpeedRow` stays in `CalcExtrasUi.kt` for now; Task 5 removes it). Today `ResultCard` draws the speed row and `MetaSpeedRow(state)` above the badge row; move them to the order above.

- [ ] **Step 4: Run Step 2 plus `PercentSizeTest`, `CalcPolishTest`, `SourceNamesTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Calc: compact hero, merged speed row, linked credit, pinned verdict`.

---

### Task 3: Side switch and the one-side panel (frames 21, 22, opened; C8, C9, C10, Q22 for 60 dp tiles)

**Files:**
- Create: `calc/SideSwitch.kt`, `calc/SidePanel.kt`
- Modify: `calc/CalcCards.kt` (shared helpers only: `MoveRow` (line 211) → move field look, a new `BoostStepper`, `AllSpSection` (278) and `MoreConditions` (342) take a `row: Boolean` header mode, `CalcSpSlider` (310) drops the 40 dp `COMPACT_SLIDER` height (the HP `PixelSlider` at 383 also reads it); keep `AttackerCard`, `DefenderCard`, `SwapButton`, `CardLabel`, `SpeciesRow` until Task 5). `MoveRow`, `AllSpSection`, `MoreConditions`, `CalcSpSlider` and `HitChips` are `private` today: make them `internal` so `SidePanel.kt` can call them (`Stepper`, `SwitchRow` are already `internal`; `SideTools` and `MetaSetNote` are `internal` in `CalcExtrasUi.kt`).
- Test: create `test/feature/calc/SidePanelTest.kt`

**Interfaces:**
- Consumes (phase 1): `PixelSurface(modifier, shape, color, contentColor, border, shadow, …, onClick, enabled, pressed, role, …)` (flat and raised; `internal fun disabledLook(c)` in `ds/Slab.kt` is the quiet disabled look), `PixelIconButton(icon, contentDescription, onClick, modifier, selected, enabled, pressed, container, boxed = false)`, `GuessTag(modifier)` (`ds/components/GuessTag.kt`), `PixelButton` secondary, `SpriteSlot(spriteId, primaryType, size, modifier, shiny = false, contentDescription, …)`, `TypeChip(type, modifier, size = ChipSize.Full | ChipSize.Symbol)`, teal `SpSlider(label, value, onValueChange, modifier, max, height = 48.dp)`, `PixelSwitch` 44×26. From set builder 3 Task 4 when merged: `shownShiny(side, s)`, `Side.shiny`.
- Produces:
  - `internal fun sideTileSpoken(side: CalcSide, name: String, item: String, nature: String, selected: Boolean): String`
  - `internal fun sideSpriteDp(tileWidthDp: Float): Float` = 40 when `tileWidthDp >= 150`, else 32
  - `internal fun pairFits(availableDp: Float, firstMinDp: Float, secondMinDp: Float, fontScale: Float, gapDp: Float = 8f): Boolean` = `fontScale <= 1.15f && firstMinDp + gapDp + secondMinDp <= availableDp`
  - `internal fun moveChipSize(availableDp: Float, fontScale: Float): ChipSize` = `Full` when `availableDp / fontScale >= 340`, else `Symbol`
  - `internal fun sideIsGuess(state: CalcUiState, side: CalcSide): Boolean` = that side's `meta?.attackerNote` / `defenderNote` `== LIVE_GUESS_NOTE`
  - `@Composable internal fun SideSwitch(state: CalcUiState, selected: CalcSide, onSelect: (CalcSide) -> Unit, onChangePokemon: (CalcSide) -> Unit, onSwap: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun SidePanel(state: CalcUiState, actions: CalcActions, side: CalcSide, onPickMove: () -> Unit, modifier: Modifier = Modifier)`

Side switch (html 21-calc-mid): a row, gap 2: tile, swap button, tile. The Row is `height(IntrinsicSize.Min)` so both tiles take the taller one's height with `fillMaxHeight()` (never `fillMaxHeight` in a Row that only has `heightIn`, see Global Constraints). Tile: weight 1, `heightIn(min = 60.dp)` (Pro: `min = LocalDenseTokens.current.rowMin`), c6, gap 8, padding 0 6 0 8; sprite in a 40 dp type-tinted `SpriteSlot` (`sideSpriteDp`, from the tile's measured width; it replaces today's `SpriteDisc` in `SpeciesRow`; the attacker tile passes `shiny = shownShiny(CalcSide.ATTACKER, state.inputs.attacker)` once set builder 3 Task 4 is merged, the defender tile never passes shiny), then eyebrow "ATTACKER"/"DEFENDER" (`eyebrow`, `onSurfaceVariant`, never gold) over the name (`body` SemiBold, `realName`, wraps at 1.3×), chevron-down on the selected tile only. Selected: flat surface, `outline` 1 dp border, `raisedFill`, a 5 dp `primaryContainer` bar inside the bottom border (content padded 5 dp at the bottom). Unselected: `background` fill, `outlineVariant` border, no bar. Tap the unselected tile → `onSelect(side)`; tap the selected tile → `onChangePokemon(side)` (opens today's species picker). Semantics: `Role.Tab`, `selected`, `contentDescription = sideTileSpoken(…)`, click label "Change Pokémon" on the selected tile, "Show the <side> panel" on the other. Swap: `PixelIconButton(PixelIcons.swap, "Swap attacker and defender", onSwap, enabled = state.canSwap, boxed = false)`: always drawn, disabled = phase-1 quiet look (C10).

`sideTileSpoken(ATTACKER, "Garchomp", "Life Orb", "Adamant", true)` = `"Attacker, Garchomp, Life Orb, Adamant, selected"` (the "item · nature" line under the name goes visually, C9, but stays spoken).

Panel (one `SectionCard(title = null)`, padding 12, gap 8; rows in this order, every piece of today's cards kept):

| Attacker | Defender |
|---|---|
| Spread row: `spSummary` (numberDense, muted) over the stat line ("Atk 200", Foul Play "Target Atk 135"), `GuessTag()` after the summary when `sideIsGuess`; at the end `SideTools` (Meta set secondary + Showdown copy, the copy now `PixelIconButton(PixelIcons.copy, …, boxed = false)` in `onSurface`). A FlowRow: the tools drop below when narrow. | Spread row: summary over "HP 202 · Def 156", same tools and tag |
| `MetaSetNote` (muted line), kept | `MetaSetNote`, kept |
| Move field: c4, `surfaceContainerHigh` fill, `outline` border, min 48, padding 0 12: name (`body` SemiBold), `TypeChip(move.type, size = moveChipSize(…))`, `moveLine(…)` muted, chevron; tap opens the move picker | HP SP slider |
| Hits: `HitChips` (2–5) or the Hits `Stepper`, kept | Def SP slider (the move's defence stat) |
| Atk SP slider (hidden for Foul Play, as today) | Atk SP slider for Foul Play, kept |
| Item + Ability pair (`pairFits(w, 140f, 140f, fontScale)`), "Megas hold their stone" under the item | Item + Ability pair |
| Nature + `BoostStepper` pair (`pairFits(w, 170f, 170f, fontScale)`); `GuessTag()` under Nature when `sideIsGuess` | Intimidate `SwitchRow` right under the pair (only with Intimidate) |
| | Nature, full width; `GuessTag()` under it when guessed |
| All SP ("0 SP left") and More conditions: one row, two halves, gap 20, when both are closed and `pairFits(w, 150f, 150f, fontScale)`; else each its own full-width row. Opened content goes full width under its row: six SP sliders; status chips + block reasons + HP slider + `attackerToggle` switch + counter stepper (attacker only) | same, without attacker extras |

`BoostStepper` (attacker boost, html 21): 170 dp wide (`widthIn(min = 170.dp)`), `PixelIconButton(PixelIcons.minus, "Lower $label")`, a centred column "Attack boost" (`caption` 400, muted) over the value (`numberDense` 600), `PixelIconButton(PixelIcons.plus, "Raise $label")`; label from `boostLabel(move)`; range −6..6; spoken as today ("Attack boost, +1"). `w` = the panel's inner width from `BoxWithConstraints`.

- [ ] **Step 1: Write `SidePanelTest` (failing)**

```kotlin
@Test fun sideTilesStillSayItemAndNature() {
    assertEquals("Attacker, Garchomp, Life Orb, Adamant, selected", sideTileSpoken(CalcSide.ATTACKER, "Garchomp", "Life Orb", "Adamant", true))
    assertEquals("Defender, Incineroar, Sitrus Berry, Impish", sideTileSpoken(CalcSide.DEFENDER, "Incineroar", "Sitrus Berry", "Impish", false))
}
// Inner panel widths: 411 dp → 355, 360 dp → 304 (screen − 2×16 page − 2×12 card).
@Test fun natureAndBoostPairOnlyWhenTheyFit() {
    assertTrue(pairFits(355f, 170f, 170f, 1f)); assertFalse(pairFits(304f, 170f, 170f, 1f))
    assertTrue(pairFits(304f, 140f, 140f, 1f)); assertFalse(pairFits(355f, 140f, 140f, 1.3f))
}
@Test fun moveShowsItsSymbolWhenNarrowOrLarge() {
    assertEquals(ChipSize.Full, moveChipSize(355f, 1f)); assertEquals(ChipSize.Symbol, moveChipSize(304f, 1f)); assertEquals(ChipSize.Symbol, moveChipSize(355f, 1.3f))
}
@Test fun sideSpritesShrinkOnNarrowTiles() { assertEquals(40f, sideSpriteDp(163f)); assertEquals(32f, sideSpriteDp(138f)) }
@Test fun onlyATypicalLiveSetIsAGuess() {
    val s = buildState(defaultInputs(data), data)
    assertFalse(sideIsGuess(s.copy(meta = null), CalcSide.ATTACKER))
    assertTrue(sideIsGuess(s.copy(meta = MetaSets("live", null, null, attackerNote = LIVE_GUESS_NOTE)), CalcSide.ATTACKER))
    assertFalse(sideIsGuess(s.copy(meta = MetaSets("live", null, null, attackerNote = LIVE_GUESS_NOTE)), CalcSide.DEFENDER))
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.calc.SidePanelTest"`

- [ ] **Step 3: Implement** (`MoreConditions` keeps `rememberSaveable(which)`; `AllSpSection` becomes keyed by side too, so switching sides keeps each side's open state).

- [ ] **Step 4: Run Step 2 plus `BigSlotsTest`, `CalcControlsTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Calc: attacker and defender switch with one paired panel`.

---

### Task 4: Item swaps table, Spread card, collapsed Field, action row (frames 21, 23, opened; C7, C11, C14, Q29, Q33)

**Files:**
- Create: `calc/ItemSwaps.kt`, `calc/CalcActionRow.kt`
- Modify: `calc/FieldPanel.kt` (`FieldPanel(inputs, actions, modifier, initiallyOpen)`, line 49), `calc/FieldPresets.kt` (`COLLAPSED_PRESETS`), `calc/CalcExtrasUi.kt` (`SpreadCard` only: the Doubles spread section, lines 260–312, `SpreadCard` at 268, `SpreadRow` at 291 unchanged)
- Test: create `test/feature/calc/CalcLowerCardsTest.kt`; add one test to `test/feature/calc/FieldPresetsTest.kt`

**Interfaces:**
- Consumes (phase 1): `CardHeader(title, modifier, actions)` (`ds/components/SectionCard.kt`; eyebrow, min 40), `buttonColors(style, enabled, scheme, ext)` and `data class ButtonColors(fill, ink, border)` (`ds/components/PixelButton.kt`), `PixelSurface`, `PixelIconButton`, `PokiExtendedColors.value` / `cardFill`; existing `ShareCalcButton(actions)` (`CalcExtrasUi.kt:191`), `isSaved(saved, inputs)` (`SavedCalcs.kt:50`).
- Produces:
  - `@Composable internal fun PickedRowFrame(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit)`: the design's `.pick` row: min 48, c4; selected = `surfaceContainerHigh` fill, `outline` border, a 6 dp `primaryContainer` bar then a 1 dp `outline` line on the start edge (mirrored in RTL); unselected = no frame. `Role.RadioButton`, `selected`. Task 5 reuses it for `ProItemTable`.
  - `internal fun itemSwapsCaption(side: CalcSide, attacker: String, move: String): String?` = null for ATTACKER, `"For $attacker's $move"` for DEFENDER
  - `@Composable internal fun ItemSwapTable(options: List<ItemOption>, selected: String?, caption: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier)`
  - `val COLLAPSED_PRESETS: List<FieldPreset>` = every preset except the four terrains
  - `internal fun compareLook(comparing: Boolean, scheme: ColorScheme, ext: PokiExtendedColors): ButtonColors`
  - `internal fun goldActions(comparing: Boolean, saved: Boolean): Set<String>` = `setOf("Save")` when `!saved`, else empty
  - `@Composable internal fun CalcActionRow(state: CalcUiState, actions: CalcActions, saved: List<SavedCalcRow>, modifier: Modifier = Modifier)`

Item swaps (html 21): a `SectionCard`-like card, padding 6 4 4, header `CardHeader("Item swaps")` (min 28, padding 0 16), then `itemSwapsCaption` as a muted `caption` line when non-null (Q29 a: always shown, so it says whose item it is when Defender is open); one `PickedRowFrame` per option, padding 0 8 0 16, gap 8: name (`body`, SemiBold when selected, weight 1), range (`pokiType.numberDense`, −0.02 em), verdict (`caption` 400, `widthIn(min = 100.dp)` scaled by font, end-aligned, no wrap at 1.0; wraps at 1.3×). Nothing when `options` is empty (a Mega). Tap selects the item, as `ItemStrip` does.

Spread card (html 22): unchanged content and order; "Add foe 2" and "Add ally" become one row of equal-width secondary buttons (`weight(1f)` each; one missing button stays at its own width). `SpreadRow` keeps change/remove.

Field (html 23, opened): header row as today ("Field" `titleMedium` + summary, chevron). Closed: `COLLAPSED_PRESETS` chips in a `FlowRow` (gap 8, wraps, no sideways scroll); terrains and Clear all are inside the open state, which keeps every group of today (Weather, Terrain, Screens, Attacker's ally, Defender's ally, On the field, Critical hit, Tailwind, Trick Room, Clear all). Chip icons stay (CHANGE-NOTES: "keep today's icons"). The summary still names an active terrain while closed, so nothing is hidden (C11).

Action row (html 23): one row, gap 8: Compare (weight 1), Save (weight 1), Share (48 dp icon tile, `ShareCalcButton`). Save: Primary gold with star when not saved; "Saved" Secondary with filled star when saved (today's rule). Compare (Q33 b): off = Secondary with the compare glyph; on = a teal "set value" tile from `compareLook(true, …)` = `ButtonColors(ext.value, ext.cardFill, scheme.outline)` with the check glyph, `selected = true` semantics. Build the Compare tile with `PixelSurface` the way `PixelButton` builds its tile (same shape, `tileHeight = LocalDenseTokens.current.buttonTile`, padding, label rules). So at most one gold button ever. Today (`CalcScreen.kt` 246–263) Compare on is a Primary gold button with the check glyph; that is what changes. If the three should share one height, the Row takes `height(IntrinsicSize.Min)`; no `fillMaxHeight` in a `heightIn`-only row.

- [ ] **Step 1: Write the tests (failing)**

`CalcLowerCardsTest`:
```kotlin
@Test fun itemSwapsSayWhoseItemWhenDefenderIsOpen() {
    assertNull(itemSwapsCaption(CalcSide.ATTACKER, "Garchomp", "Earthquake"))
    assertEquals("For Garchomp's Earthquake", itemSwapsCaption(CalcSide.DEFENDER, "Garchomp", "Earthquake"))
}
@Test fun onlySaveIsEverGold() {
    for (comparing in listOf(true, false)) for (saved in listOf(true, false)) {
        val gold = goldActions(comparing, saved)
        assertFalse("Compare" in gold); assertTrue(gold.size <= 1)
    }
    assertEquals(setOf("Save"), goldActions(comparing = true, saved = false))
}
@Test fun compareOnIsTealNotGold() {
    val on = compareLook(true, PokiLightColors, PokiLightExtended)
    assertEquals(PokiLightExtended.value, on.fill); assertEquals(PokiLightExtended.cardFill, on.ink)
    assertNotEquals(PokiLightColors.primaryContainer, on.fill)
    assertEquals(buttonColors(PixelButtonStyle.Secondary, true, PokiLightColors, PokiLightExtended), compareLook(false, PokiLightColors, PokiLightExtended))
    assertTrue(contrast(PokiDarkExtended.cardFill, PokiDarkExtended.value) >= 4.5)
}
```
(`contrast`: copy the private WCAG helper from `NavColorsTest` into the test class.)

`FieldPresetsTest.closedFieldShowsWeatherTailwindTrickRoomAndScreens`:
```kotlin
assertEquals(listOf(FieldPreset.SUN, FieldPreset.RAIN, FieldPreset.SAND, FieldPreset.SNOW, FieldPreset.TAILWIND, FieldPreset.TRICK_ROOM, FieldPreset.SCREENS), COLLAPSED_PRESETS)
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.calc.CalcLowerCardsTest" --tests "app.pokihelp.feature.calc.FieldPresetsTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `SpreadOneTargetTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Calc: item swaps table, wrapping field presets, one gold action`.

---

### Task 5: Damage assembly: order, pinned verdict and switch, Compare, Pro calc, cleanup (frames 20–23, opened; C6, C13, Q28, Q30)

**Files:**
- Modify: `calc/CalcScreen.kt` (`CalcContent`, line 188), `promode/ProCalc.kt` (`ProResultCard` 94, `ProStatsTable` 140, `ProItemTable` 189), `calc/CalcExtrasUi.kt` (`DAMAGE_HELP` line 78; delete `MetaSpeedRow` (323) with its `usageTag` comment and the `usageTag` import at line 67), `calc/CalcCards.kt` (delete `AttackerCard`, `DefenderCard`, `SwapButton`, `CardLabel`, `SpeciesRow`; keep `shownShiny` if set builder 3 Task 4 put it there), `calc/CalcResultCard.kt` (delete `ItemStrip`)
- Keep (set builder 3 Task 4, when merged): the `Picker.MOVE -> MovePickerSheet(…, setMoves = state.inputs.attacker.setMoves)` argument and `shownShiny`; see "Parallel track".
- Test: create `test/feature/calc/CalcLayoutTest.kt`

**Interfaces:**
- Consumes: Task 1 `ToolsRow`, `ProToolsSheet`; Task 2 `ResultCard`, `HeroSource`, `HeroSpeedRow`, `PinnedVerdict`; Task 3 `SideSwitch`, `SidePanel`; Task 4 `ItemSwapTable`, `itemSwapsCaption`, `PickedRowFrame`, `CalcActionRow`; existing `CompareCard`, `SpreadCard`, `FieldPanel`, `CalcFootnote`, pickers.
- Produces: `internal data class PinState(val verdict: Boolean, val switch: Boolean)`; `internal fun pinState(scrollPx: Int, heroBottomPx: Int, switchTopPx: Int, pinnedVerdictPx: Int, pro: Boolean): PinState` = `(false, false)` in Pro; else `verdict = scrollPx >= heroBottomPx`, `switch = verdict && scrollPx + pinnedVerdictPx >= switchTopPx`.

Today's order (`CalcContent`, lines 228–264): `CompareCard` → `ResultCard` (Pro: `ProResultCard` + `ProStatsTable`) → `SpreadCard` → `ItemStrip` (Pro: `ProItemTable`) → `AttackerCard`, `SwapButton`, `DefenderCard` → `FieldPanel` → Compare/Save/Share row → `CalcFootnote`, with `Spacing.md` gaps (Pro `Spacing.sm`).

Damage order (C6, Q28 a, Q29 a): tools row → hero (`ResultCard`, Pro: `ProResultCard` + `ProStatsTable`) → `HeroSource` → `SideSwitch` → `CompareCard` (under the switch; the result, and so the pinned verdict, shows the live B) → `SidePanel(selectedSide)` → `ItemSwapTable` (Pro: `ProItemTable`) → `SpreadCard` → `FieldPanel` → `CalcActionRow` → `CalcFootnote`. Gaps 8 dp (`Spacing.sm`) as the html's `main` gap; Pro keeps `Spacing.sm`. `var side by rememberSaveable { mutableStateOf(CalcSide.ATTACKER) }`; `onChangePokemon` opens `Picker.ATTACKER` / `Picker.DEFENDER`; swapping keeps the selected side.

Pinning (standard mode only): the scrolling `Column` sits in a `Box`. Record the hero's bottom and the switch's top in content coordinates (`onPlaced { positionInParent() }` on each, plus their heights) and the pinned verdict's measured height. `pinState(scroll.value, …)` drives an overlay at the top of the `Box`: `PinnedVerdict` (with `screenPadding()` sides, 4 dp top) when `verdict`, and a second `SideSwitch` under it when `switch`, both on an opaque `background` strip so content never shows through. The overlay is a top-aligned `Column` that wraps its content (`fillMaxWidth()` only, never `fillMaxSize`/`fillMaxHeight`, or it hides the page). The in-flow switch stays in place (the overlay covers it), so its focus order and the overlay's match. Tapping the pinned verdict scrolls to 0 (`animateScrollTo` with `Motion.glideMs`, plain `scrollTo` under reduced motion) so the full hero shows again. Pro (Q30 a): no overlay; the switch scrolls with the page.

Pro calc (`ProCalc.kt`, Q30 a): `ProResultCard` drops the speed item from its badge row and `MetaSpeedRow(state)`; it ends with `HeroSpeedRow(state)` (one speed row, no "· Ladder"); its other lines, the always-shown 16 rolls and order stay. `HeroSource` goes under it (from `CalcContent`). `ProItemTable` rows use `PickedRowFrame(selected = on, …)` and keep the check glyph and their name-over-verdict layout. `ProStatsTable` unchanged.

`DAMAGE_HELP` lines (title and example unchanged):
1. "Pick an attacker, its move and a defender. The card on top shows the damage as a share of the defender's HP. Scroll and a short version stays pinned; tap it to see it in full."
2. "Attacker and Defender switch the panel under them; tap the chosen one again to change the Pokémon. \"Meta set\" fills the most common real build. The Showdown button pastes a set in or copies one out."
3. "Open Field for weather, screens and ally effects. Every boost the calc used is listed on the Applied line. Stat tiers, Counters and the prep tools are under Pro tools."

- [ ] **Step 1: Write `CalcLayoutTest` (failing)**

```kotlin
// Hero ends at 600 px, switch starts at 700 px, pinned verdict is 160 px tall.
@Test fun pinStateFollowsTheMeasuredEdges() {
    assertEquals(PinState(false, false), pinState(0, 600, 700, 160, pro = false))
    assertEquals(PinState(false, false), pinState(599, 600, 700, 160, pro = false))
    assertEquals(PinState(true, true), pinState(600, 600, 700, 160, pro = false))
    assertEquals(PinState(true, false), pinState(600, 600, 900, 160, pro = false)) // switch still below the pinned verdict
    assertEquals(PinState(true, true), pinState(740, 600, 900, 160, pro = false))
}
@Test fun proNeverPins() = assertEquals(PinState(false, false), pinState(5000, 600, 700, 160, pro = true))
@Test fun oldCardsAreGoneAndNothingReadsTheLadderTag() {
    val calc = File("src/main/java/app/pokihelp/feature/calc")
    val all = calc.listFiles()!!.filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
    for (gone in listOf("fun AttackerCard(", "fun DefenderCard(", "fun SwapButton(", "fun ItemStrip(", "fun MetaSpeedRow(")) assertFalse(gone, gone in all)
    assertFalse("usageTag" in all)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.calc.CalcLayoutTest"`

- [ ] **Step 3: Implement the assembly, the Pro changes and the deletions** (the compiler lists every leftover use; previews in `CalcScreen.kt` keep compiling, and add one `CalcScrolledLight` preview with `initialSide = CalcSide.DEFENDER` if a parameter is needed for pictures).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.calc.*` (with set builder 3 merged this includes `CalcHandOffTest` and `CalcViewModelTest`, unchanged), `app.pokihelp.feature.promode.*`, `BigSlotsTest`, `LiveUsageScreensTest`, `SourceNamesTest`, `app.pokihelp.feature.teams.TeamToCalcTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Calc: pinned verdict and side switch, new order, Compare under the switch, Pro restyled` (body names the deleted composables).

---

### Task 6: Reverse and Saved (frames 24, 25; C12, Q31)

**Files:**
- Modify: `calc/ReverseTab.kt`, `calc/SavedTab.kt`, `calc/SavedCalcs.kt` (row sprite), `calc/CalcExtrasUi.kt` (`REVERSE_HELP` only, lines 88–96)
- Test: add tests to `test/feature/calc/ReverseCalcTest.kt` and `test/feature/calc/SavedCalcsTest.kt` (new tests only; existing ones unchanged)

**Interfaces:**
- Consumes (phase 1): `PixelCard(kind = Hero, band)`, `StatusBadge(text, icon, tone, modifier)` and `StatusTone` in `ds/components`, `SegmentedControl` 48 dp, `PixelButton` (Primary/Secondary, `size = PixelButtonSize.Compact`), `CardHeader`, `PixelDivider`, `MascotRow`, `AppIcon`, `SpriteSlot`.
- Produces:
  - `internal enum class ReverseBadge(val text: String, val tone: StatusTone) { SURVIVES("Survives", StatusTone.GOOD), KOS("KOs", StatusTone.GOOD), NOT_YET("Not yet", StatusTone.NEUTRAL), NOT_POSSIBLE("Not possible", StatusTone.BAD) }`
  - `internal fun reverseBadge(r: ReverseResult): ReverseBadge`: immune → SURVIVES for SURVIVE, NOT_POSSIBLE for KO; `stat == null` → NOT_POSSIBLE; `alreadyMet` → SURVIVES / KOS by goal; `plans.isEmpty()` → NOT_POSSIBLE; else NOT_YET
  - `internal fun planUseStyle(index: Int): PixelButtonStyle` = Primary for 0, else Secondary
  - `SavedCalcRow(id, title, subtitle, inputs, spriteId: String? = null, type: String = "normal")`; `savedRows` fills `spriteId` and `type` (first type) from the attacker species

Reverse (html 24): answer first, then the picker, then Open optimizer.
- Answer: Hero card, padding 12 12 14 18, gap 8; band = `scales.ko[SURVIVES].band` for GOOD, `colorScheme.outline` for NEUTRAL, `colorScheme.error` for BAD. Top row: `reverseQuestion(goal, hits, …)` as the heading (`cardTitle`, `heading()`), `MascotRow(calcCue(KoBand.SURVIVES when GOOD else KoBand.TWO_HKO, null, false), …)` at the end. Badge row: `StatusBadge(badge.text, glyph, badge.tone)` (glyphs: check, check, info, warn) + `reverseStatus(…)` (`body`, weight 1). `closest` line under it. For each plan (`index`): `PixelDivider()`, a row with the nature (`pokiType.title`) and Use (`planUseStyle(index)`, `widthIn(min = 88.dp)`, today's spoken text), then the stat table: header row of stat names, "SP" row, "Stat" row; numbers `numberDense` right-aligned; the searched columns (HP and the stat for SURVIVE, the stat for KO) SemiBold, others Normal; header and row labels muted. Keep today's sideways fallback when seven columns don't fit (`(7 * 28).dp * fontScale`).
- Loading: `SkeletonBlock(Modifier.fillMaxWidth().height(140.dp))` in the answer's place.
- Picker: `SectionCard("Reverse calc")`, gap 4: "Goal" (`body`, muted) over `SegmentedControl(listOf("Survive", "KO"), …)`, then "In how many hits" over `SegmentedControl(listOf("1 hit", "2 hits"), …)`, both full width, `allowStack = false`. Index → `ReverseGoal.entries[i]` and `hits = i + 1`; together they cover exactly `REVERSE_QUESTIONS` (kept).
- `Open optimizer` stays a Secondary button under the picker with `AppIcon(IconMeaning.Optimizer, …, AppIconSize.button)` and the spoken "Open Spread optimizer"; still hidden when `onOpenOptimizer == null`.
- `REVERSE_HELP` lines: "Turns the calc around: it finds the fewest Stat Points that meet a goal." / "Pick Survive or KO, then 1 hit or 2 hits. The card on top asks the full question and lists a nature and the SP for each stat, with the final stats." / "Tap Use to put that build into the calc. A second build with a nature that boosts the stat can follow it. If no build works, it says how close you can get." (example unchanged).

Saved (html 25): two cards, padding 4 4 4 12.
- "Saved": `CardHeader("Saved")`; rows min 64 dp (Pro: `LocalDenseTokens.current.spriteRowMin`), gap 10: `SpriteSlot(row.spriteId, row.type, 40.dp, contentDescription = null)`, title (`body` Medium, `realName`) over subtitle (`body`, muted); the row opens the calc (today's click label); delete = a 48 dp clickable box with the cross glyph tinted `colorScheme.error` (spoken "Delete saved calc <title>"). Undo stays in the snackbar. `PixelDivider()` between rows.
- "Recent": `CardHeader("Recent") { PixelButton("Clear recent", onClearHistory, style = Secondary, size = PixelButtonSize.Compact) }` only when history is not empty; same rows without delete.
- Empty: today's two hints, unchanged words (Q23).

- [ ] **Step 1: Add the tests (failing)**

`ReverseCalcTest`:
```kotlin
@Test fun reverseBadgesSayMetNotYetOrNotPossible() {
    val base = ReverseResult(ReverseGoal.SURVIVE, 1, Stat.DEF, emptyList(), alreadyMet = false, immune = false)
    assertEquals(ReverseBadge.SURVIVES, reverseBadge(base.copy(alreadyMet = true)))
    assertEquals(ReverseBadge.KOS, reverseBadge(base.copy(goal = ReverseGoal.KO, stat = Stat.ATK, alreadyMet = true)))
    assertEquals(ReverseBadge.NOT_YET, reverseBadge(base.copy(plans = listOf(SpPlan(Nature.IMPISH, Stats.ZERO)))))
    assertEquals(ReverseBadge.NOT_POSSIBLE, reverseBadge(base))
    assertEquals(ReverseBadge.SURVIVES, reverseBadge(base.copy(stat = null, immune = true)))
    assertEquals(ReverseBadge.NOT_POSSIBLE, reverseBadge(base.copy(goal = ReverseGoal.KO, stat = null, immune = true)))
    assertEquals(ReverseBadge.NOT_POSSIBLE, reverseBadge(base.copy(goal = ReverseGoal.KO, stat = null)))
    assertEquals(listOf("Survives", "KOs", "Not yet", "Not possible"), ReverseBadge.entries.map { it.text })
}
@Test fun onlyTheFirstPlanIsGold() { assertEquals(PixelButtonStyle.Primary, planUseStyle(0)); assertEquals(PixelButtonStyle.Secondary, planUseStyle(1)) }
```
`SavedCalcsTest.rowsCarryTheAttackerSprite`: a saved Garchomp-vs-Incineroar entry gives `spriteId == data.speciesById.getValue("garchomp").spriteId` and `type == "dragon"`.

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.calc.ReverseCalcTest" --tests "app.pokihelp.feature.calc.SavedCalcsTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `CalcPolishTest`, `CalcControlsTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Calc: Reverse answer first with two choices; Saved rows with sprites`.

---

### Task 7: Stat tiers (frame 26; ST1–ST4, Q35, Q36)

**Files:**
- Create: `speed/TierBar.kt` (bottom bar and the pure helpers below)
- Modify: `speed/SpeedScreen.kt` (`SPEED_HELP` 287, `SearchAndTypes` 322, `ModifiersButton` 337, `TierRow` 504, `PinnedHeader` 610, `TeamSpeedRowView` 676, `AdjustSheet` 705), `speed/StatPicker.kt` (`StatPicker` 42; `statScrollTarget` 34, `hintFits` 38, `WithHint` 65 kept)
- Test: create `test/feature/speed/TierControlsTest.kt`

**Interfaces:**
- Consumes (phase 1): `PixelSearchBar(query, onQueryChange, placeholder, modifier, onSearch, focusRequester, onClear, onFocusChange)` (48 dp minimum), `TypeFilterButton(selected, onClick, modifier)` (`ds/components/TypePickerSheet.kt`), `PixelFilterChip` (`LocalDenseTokens.current.chipTile`, 40 dp), `PixelButton` (Secondary), `BestSourceLine`, `SelectedEdge(shape)` (`internal fun BoxScope.SelectedEdge` in `ds/components/PixelButton.kt`, call it inside the slab's `Box`), `PixelDivider`.
- Produces:
  - `internal enum class TierFilter { TYPES, MODIFIERS, MY_TEAM }`; `internal fun tierFilters(kind: StatKind, teamMode: Boolean): List<TierFilter>` (TYPES unless `teamMode`; MODIFIERS only for `StatKind.SPE`; MY_TEAM always)
  - `internal fun tierBarActions(teamMode: Boolean, pinned: Boolean, hasTeam: Boolean): List<String>`: `teamMode && !hasTeam` → empty; `pinned` → `["Change", "Adjust", "Unpin"]`; else `["Pick opponent"]` in team mode, `["Compare Pokémon"]` otherwise
  - `internal fun tierCreditShown(meta: MetaSpeedShare?, usage: BestUsage?): Boolean` = `meta != null && usage?.format != null`
  - `internal fun statCellsFit(viewportDp: Float, count: Int): Boolean` = `viewportDp / count >= 48f`
  - `@Composable internal fun TiersBottomBar(state: SpeedUiState, onPick: () -> Unit, onAdjust: () -> Unit, onUnpin: () -> Unit, modifier: Modifier = Modifier)`

Look (html 26-stat-tiers):
- Stat tabs (`StatPicker`): row min 52 dp, padding 0 12, no track box. When `statCellsFit`, the seven cells share the width equally (min 48 each); otherwise today's 48 dp cells scroll (`statScrollTarget` kept). Unselected: pixel label in `onSurfaceVariant` on the page; selected: a 40 dp raised gold c4 slab with `SelectedEdge(PixelShapes.c4)` (Q5) and `onPrimaryContainer` label.
- Under it, padding 4 16 0, gap 8: the search bar full width (hidden in My team, as today), then one `FlowRow` (gap 8, wraps at 360 dp and 1.3×) of `tierFilters(…)`: `TypeFilterButton`; Modifiers chip (today's `ModifiersButton`, now min `LocalDenseTokens.current.chipTile`, c4, "Modifiers" pixel + summary in Inter + chevron, gold only when a modifier is on, weight 1 when it shares the line); `PixelFilterChip("My team", …)`. Today's stacked `SearchAndTypes` goes.
- Column header: min 40 dp (the sort toggle keeps its 48 dp target), padding 0 16, a 1 dp `outline` line under it (was `outlineVariant`); "#", "▾ Rank", "0 SP", "32 SP", "Max", "You" while pinned (today's columns and `tableSpec`).
- Rows (ST4): no zebra in `TierRow` and `TeamSpeedRowView`; a 1 dp `outlineVariant` line under each row; min 56 dp; Max value Bold (was SemiBold); 16 dp type symbols under the name (already).
- Sticky header (Q36 a): All Pokémon: the column header, then the pinned "You" row under it while pinned (today's `PinnedHeader` row without its Adjust button: the You cell stays empty). My team: the pinned "Foe" row only while pinned; nothing sticky otherwise.
- Bottom bar (`TiersBottomBar`): pinned to the bottom of the screen over the list; `surfaceContainerLow` fill, 1 dp `outline` line on top, padding 4 16 dp then 12 dp at the bottom, `heightIn(min = 72.dp)`, gap 12. Actions from `tierBarActions(…)`: one Secondary button with the plus glyph ("Compare Pokémon" / "Pick opponent", today's spoken words) followed, in All Pokémon only, by `WithHint` "or hold a row"; or, while pinned, three Secondary buttons of equal weight (`weight(1f)` each in a Row that wraps its height; the bar is `heightIn(min = 72.dp)` only, so nothing in it uses `fillMaxHeight`, the phase-1 bottom bar bug): Change (opens the picker, spoken "Change the compared Pokémon"), Adjust (opens `AdjustSheet`, spoken "Adjust <name>"), Unpin (spoken "Unpin <name>"). While pinned and `tierCreditShown(state.meta, state.usage)`, `BestSourceLine(state.usage)` sits under the buttons (Q35 a: the pinned row's "Outspeeds X% · Ladder" line comes from live or Smogon sets). The list gets bottom content padding equal to the bar's measured height plus `Spacing.lg`. No bar when `tierBarActions` is empty (My team with no team, where `EmptyState` keeps its New team button).
- `AdjustSheet` keeps its Change and Unpin buttons and its source line. `SPEED_HELP` keeps every line (`SpeedPolishTest` reads one); add one line after the second: "Compare Pokémon at the bottom picks one to compare; once one is pinned, the bar has Change, Adjust and Unpin."

- [ ] **Step 1: Write `TierControlsTest` (failing)**

```kotlin
@Test fun filtersFollowStatAndMode() {
    assertEquals(listOf(TierFilter.TYPES, TierFilter.MODIFIERS, TierFilter.MY_TEAM), tierFilters(StatKind.SPE, teamMode = false))
    assertEquals(listOf(TierFilter.TYPES, TierFilter.MY_TEAM), tierFilters(StatKind.ATK, teamMode = false))
    assertEquals(listOf(TierFilter.MODIFIERS, TierFilter.MY_TEAM), tierFilters(StatKind.SPE, teamMode = true))
}
@Test fun barActionsFollowModeAndPin() {
    assertEquals(listOf("Compare Pokémon"), tierBarActions(teamMode = false, pinned = false, hasTeam = false))
    assertEquals(listOf("Change", "Adjust", "Unpin"), tierBarActions(teamMode = false, pinned = true, hasTeam = false))
    assertEquals(listOf("Pick opponent"), tierBarActions(teamMode = true, pinned = false, hasTeam = true))
    assertEquals(listOf("Change", "Adjust", "Unpin"), tierBarActions(teamMode = true, pinned = true, hasTeam = true))
    assertEquals(emptyList<String>(), tierBarActions(teamMode = true, pinned = false, hasTeam = false))
}
@Test fun creditShowsWheneverThePinShowsUsage() {
    assertFalse(tierCreditShown(null, null)); assertFalse(tierCreditShown(m, BestUsage(null, null)))
    assertTrue(tierCreditShown(m, usageWithFormat))
}
@Test fun sevenStatsShareTheWidthAt411AndScrollAt320() { assertTrue(statCellsFit(387f, 7)); assertFalse(statCellsFit(296f, 7)) }
@Test fun helpNamesTheBottomBar() = assertTrue(SPEED_HELP.lines.any { "Change, Adjust and Unpin" in it })
```
(`m` = `buildSpeedState(data, garchomp, usage = usage.asBestPair()).meta!!` and `usageWithFormat` = `BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon")`, with `SpeedPolishTest`'s fixtures and `MetaFixtures`.)

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.speed.TierControlsTest"`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.speed.*`, `SourceNamesTest`, `LiveUsageScreensTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Stat tiers: one filter row, lines not stripes, compare bar at the bottom`.

---

### Task 8: Full gate and the 01-calc pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p2`).

- [ ] **Step 1: Run the full gate on `redesign-p2` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (the count rises by the tests added above; list them); debug APK builds; lint 0 errors and no warning or hint beyond the phase-1 baseline of 17 warnings and 4 hints (compare `app/build/reports/lint-results-debug.txt` with the phase-1 report; if set builder work merged into `redesign` meanwhile, its gate's counts are the baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows: `CalcControlsTest` (one assertion, Task 1), new test files and new tests only. The guards in Global Constraints are unchanged. `git diff redesign --stat` lists no file outside `feature/calc`, `feature/promode/ProCalc.kt`, `feature/speed` and their tests (the "no design-system or shell file" promise). If set builder 3 Task 4 is in `redesign`, check that `setMoves`, `Side.shiny`, `shownShiny` and `calcAttackerFromSlot` are still there and `CalcHandOffTest` is unchanged.

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`. Make sure one saved team and at least one saved calc exist.
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture to `<scratchpad>\p2\<state>-<setup>.png` (`adb exec-out screencap -p`):
   - `20-top`: Calc, Damage, unscrolled (Garchomp Earthquake → Incineroar).
   - `21-mid`: scrolled until the verdict and switch are pinned, Attacker open (`adb shell input swipe` up).
   - `22-lower`: same scroll, Defender open.
   - `23-bottom`: scrolled to the end.
   - `opened`: rolls, All SP, More conditions, Field and "What the calc doesn't count" open (two or three shots down the page).
   - `24-reverse`, `25-saved`, `26-stat-tiers` (from Pro tools), `27-pro-tools-sheet`.
3. Undrawn states, 411 dp light and dark only: Compare on (pinned verdict over the Compare card); Pro mode calc (Settings → Pro mode); Stat tiers with a pinned Pokémon (hold a row) showing the sticky You row, the three-button bar and the credit; Stat tiers My team; Reverse "Not possible" (KO, 1 hit, a weak attacker); Saved empty (after clearing); a Singles calc (format pill → Singles). With set builder 3 Task 4 merged: a shiny Mega team slot opened with "Open calc" (the attacker tile shows the shiny Mega; the move picker lists "This set" first).
4. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p2` merges into `redesign`, open every picture from Step 3 (light, dark, 360 dp, 1.3×) and look for: a blank area where content should be (a bar or overlay that took the whole screen); a control squashed to a thin bar or sliver (segments, side tiles, bar buttons); text cut off or overlapping; a 48 dp target that drew smaller. Scroll each screen to its end once at 360 dp × 1.3×. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed, what differs from the frames and why (field look until phase 3 merges; `TypeFilterButton` corners from phase 1; Compare-on teal, Q33; the HP bar colours kept), the one test changed on purpose, test and lint counts, the smoke check's findings and fixes, how the set builder overlap was resolved (which merged first), and the pictures. Do not claim a setup was checked if its picture was not taken.
