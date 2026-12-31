# Wardeko redesign, phase 5: Dex list and the Pokémon page — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Dex list (Pokémon, Moves, Abilities, Items), the move sheet and the Pokémon page take the 04-dex layouts (and 105–107) of the Wardeko redesign, using the shared pieces phase 1 built, without dropping anything the screens show today.

**Architecture:**
- Phase 1 already restyled the shared pieces (tokens, slab, controls, badges, source line, sheets, icons, `MoveRow`, `StatBar`, the green owned check). This phase changes **layouts** in `feature/dex`, plus two opt-in parameters on the design-system `PokemonListRow` (defaults unchanged, so every other caller looks as it does today).
- Dex list: the control row (search, Sort, Filters) and an active-filter chip row become the first item of the scrolling grid; the tab row stays fixed above it; the column heads are the second item and pin as an overlay once scrolled past. Today's chip bar, sort bar and two-button fallback go; their sheets stay.
- Pokémon page: `DetailTab` drops to four tabs (Stats, Usage, Matchups, Moves): the Abilities card moves into Stats, the counter finder card into Matchups. The header is a flat type tint; a one-row collapsed header with the tabs fades in over the list once the full header leaves the top (a pure `headerCollapsed(…)` decides). Usage keeps every piece it shows today, restyled and reordered.
- One move sheet (Q78): a new `MoveSheetContent` that both the Dex list's `MoveSheet(m, learners, onOpen)` (also used by Home search and the `MOVE` route) and the Pokémon page's `MoveSheet(move, data, species, onDismiss)` call.
- Every layout decision that can be tested lives in a pure `internal fun` beside its composable.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 04-dex (10, 11, 12, 14, 15, 17, 18, 54, 55), 105 (move sheet), 106 and 107 (Pokémon page forms), conflicts D1–D21, questions Q61–Q79 and the general Q8, Q16, Q17, Q20, Q22, Q23, Q24. Phase 1 plan: `docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md`. The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Dex" sections, `TOKENS.md`, `html/04-dex/*.html`, `png/04-dex/*.png`, `html/105-*`, `html/106-*`, `html/107-*`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `dex/` = `app/src/main/java/app/pokihelp/feature/dex/`; `ds/` = `…/core/designsystem/`; `test/` = `app/src/test/java/app/pokihelp/`; `meta/` = `…/feature/meta/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `c409a8be` (phase 1 merged; set builder 3 Tasks 1 and 2 merged; set builder 3 Tasks 5–8 not yet). Phase 1 names as built: `PixelCard(modifier, color, selected, onClick, kind, band, chevron, content)`, `SectionCard(title, modifier, icon, trailing, hero, band, content)`, `PixelTabRow(tabs, selected, onSelect, modifier, scrollable)`, `PixelButton(text, onClick, modifier, style, icon, enabled, pressed, maxLines, shorter, spokenText, disabledReason, size)`, `PixelIconButton(icon, contentDescription, onClick, modifier, selected, enabled, pressed, container, boxed)`, `StatusBadge(text, icon, tone, modifier)`, `EmptyState(pose, title, body, modifier, action)`, `PixelBottomSheet(onDismissRequest, modifier, title, content)`, `ActionSheet(title, actions, onDismiss)` with `SheetAction(label, icon, detail, …)` and `SheetAction(label, meaning, detail, onClick)`, `AppIcon(meaning, contentDescription, modifier, size)`, `appIconVector(meaning)`, `MoveRow(name, type, category, power, accuracy, pp, modifier, onClick)` and `MoveListHeader(modifier)` (48 dp rows, 32 dp category tile, 36 dp columns), `MoveCategoryTile(category, modifier, size = 32.dp)`, `StatBar(base, value, modifier, max)` (teal, 12 dp), `SpriteSlot(spriteId, primaryType, size, modifier, shiny, contentDescription, containerColor, style, bobUp, uncropped)`, `spriteFrameFill(type, dark)`, `LocalPokiTypeColors.current[type]` → `TypeColor(chip, onChip, rim, tint, onTint, accent)`, `MaterialTheme.scales.multiplier[m]` → `ScaleStep(fill, ink, band)`, `weaknessLabel(m)` (`"×2" to "Weak"`), `multiplierSpoken(m)`, `PixelDivider()`, `Dense.*` and `Spacing.*` in `ds/Tokens.kt`, `rememberReducedMotion()` (`ds/ReducedMotion.kt`), `Motion.glideMs = 200`. `SourceLine`, `HonestyNote`, `TrendWord` live in `feature/pro/ProUi.kt`; `LADDER_NOTE`, `RANK_ONLY_NOTE`, `ShareLineRow` in `meta/`. Lint baseline 0 errors, 17 warnings, 4 hints. Line numbers below are from that commit.

## Shared files

- **`ds/components/PokemonListRow.kt`** (design system): Task 1 adds two opt-in parameters and one `RowSize` entry; defaults draw exactly today's row, so Home search, My Pokémon, Counters and every other caller are unchanged (D4). The owned check keeps its phase-1 place (top end of the sprite, offset 4, −4); the design's bottom-end place is not adopted because the badge is shared app-wide (named in the report).
- **`dex/SearchUi.kt`**: Task 4 rewrites `DEX_HELP` (line 145) only. Phase 4 Task 4 edits `SEARCH_TIPS`/`SearchTipChips` in the same file, in other hunks: whichever merges second keeps both.
- **`dex/DexScreen.kt`** `MoveSheet(m: Move, learners: List<Species>, onOpen: (String) -> Unit)` (line 447), `MovePage(data, moveId, onOpenPokemon)` and `legalLearners(data, moveId)` (`dex/DexListLogic.kt:106`) keep their signatures: phase 4's search page and the `MOVE` route call them (phase 4: "Dex rows get their column heads in phase 5; the move sheet's 105 look is phase 5"). `DexScreen(…)` and `DetailScreen(…)` keep their signatures (phase 4 Task 7 stops passing `focusRequests`; the default stays).
- `DetailTab.USAGE` is requested from `feature/home/HomeScreen.kt:279` and `meta/MetaScreen.kt:131`: it stays. No file outside `feature/dex` names `DetailTab.COUNTERS` or `DetailTab.ABILITIES`.
- Read-only: `meta/*` (notes, `ShareLineRow` stays for the Meta screen), `feature/pro/ProUi.kt`, `ui/SharedElements.kt` (`Modifier.sharedPokemon(key)`), `ui/PokiHelpAppUi.kt`.

### Parallel track: set builder plan 3, Tasks 7 and 8 (shiny in the Dex list and on the Pokémon page)

`docs/superpowers/plans/2026-12-22-set-builder-3-mega-shiny.md` runs on `redesign` at the same time. **Phase 5 keeps every addition of set builder 3 Tasks 5, 7 and 8.** Whichever track merges into `redesign` second rebases on the other. Overlap, file by file:

| File | Set builder 3 | Phase 5 | What the second to merge does |
|---|---|---|---|
| `ds/components/PokemonListRow.kt` | Task 7: `shiny: Boolean = false`, passed to `SpriteSlot`, spoken ", shiny" after the name | Task 1: `numberColumn`, `RowSize.Dex` | keep both parameter sets; `shiny` still reaches the sprite in the number-column layout |
| `dex/DexScreen.kt` | Task 8: `:144` collects `container.preferences.shinySpecies`; rows `:304` and `:441` pass `shiny = s.id in shinySpecies` | Task 4 rewrites the list (`:304` becomes `DexPokemonRow`); Task 2 replaces the sheet list (`:441`) | Task 4's `DexPokemonRow(…, shiny)` gets `s.id in shinySpecies`; the move sheet's learner rows pass it too (Task 2's `MoveSheetContent(…, shinyIds)`) |
| `dex/DetailViewModel.kt`, `dex/DetailScreen.kt:137` | Task 8: `DetailViewModel(…, shinySpecies, setShiny)` and its wiring | not edited (VM) / Task 6 rewrites `Hero` only | nothing for the VM; Task 6 keeps the factory lines |
| `dex/DetailScreen.kt:296` (corner mark), `:336-338` (`ShinyToggle` leading icon) | Task 8: both use `AppIcon(IconMeaning.Shiny, …)` | Task 6 moves the toggle into the forms row and the mark onto the 64 dp sprite | keep `IconMeaning.Shiny` (from set builder 3 Task 5) in both places; before it exists, `PixelIcons.sparkle` as today |
| `test/feature/dex/DetailViewModelTest.kt` | Task 8: `shinyIsRememberedPerSpecies` | not edited | stays green and unchanged |

Phase 5's guard tests (Tasks 4 and 6) list `shinySpecies` and `onShiny` among the pieces that must stay; `shinySpecies` and `IconMeaning.Shiny` are checked only once set builder 3 Task 8 is in `redesign` (the guard reads a flag: `"shinySpecies" in File("…/core/data/Preferences.kt").readText()`).

## Global Constraints

- **Start point:** the `redesign` tip with all of phase 1 merged. If a name below differs on the tip you start from (for example after a set builder merge), use the merged name and say so in the commit body.
- **Branch:** phase branch `redesign-p5` off `redesign`; each task on its own branch and git worktree off `redesign-p5`, merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only. Data, filters, calculations, storage, routes and features stay. Never drop information a screen shows today: undrawn pieces are kept and placed as the rules below say. The "everything still placed" guards (Tasks 4 and 6) list them.
- **Live data:** every surface showing live data names its source and date. The credit is verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, drawn by `SourceLine` with phase 1's two-line form (second line "Doubles · updated 22 Dec 2026", no regulation, Q16). On fallback the same spot shows the Smogon line or the Sample tag (Q17). Smogon only as a whole fallback.
- **Colour meaning:** gold (`primaryContainer`) only for the current selection or the one main action ("Find counters", a set filter, the selected tab and segment). Teal (`pokiColors.value`) for a set value (stat bars). Status has a glyph and a word ("Champions legal", "Hidden", owned).
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`), never fixed: list rows 48, item rows 72, header rows 56, stat rows 28 (inside a 48 dp tappable area only where tappable), multiplier rows 48 (Q22). Everything works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Singles (Q24: same layouts, Doubles-only parts hidden as today) and on Expanded windows (Q8: the Dex grid keeps 2 columns).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls: there it either does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. This applies to the control row (Task 4), the pinned column heads (Task 4), the header rows and collapsed header (Task 6) and every row in Tasks 1, 2 and 5. JVM tests cannot see layout, so the emulator smoke check in Task 7 is part of the gate.
- **States (Q20, Q23):** loading, empty and error states keep today's wording (except where a task says otherwise) and restyle through phase-1 tokens (skeletons stay, `EmptyState` has no card of its own).
- **Tests:** a test that pins the old look is changed on purpose in the one task named for it ("Tests that pin the old look"). Never weaken or delete a test to make it pass. Guards that stay green and unchanged: `LiveUsageScreensTest` (all, `detailShowsSmogonUntilLiveSetsArrive` included), `DetailLogicTest` usage tests (`usageViewMapsTheRealFileToNames`, `usageViewNamesAnItemARegulationRemoved`, `usageViewSaysWhenThePokemonOrFormatHasNoNumbers`, `spreadWords`), `DetailViewModelTest`, `DexListLogicTest`, `SpriteViewerTest`, `RowPlacementTest`, `LiveEverywhereTest`, `SourceNamesTest`; phase 1's `ControlSizesTest` (no static `Dense.chipTile`/`iconTile`/`buttonTile`/`segmentTrack` read outside `Tokens.kt` and `ProDensity.kt`: read `LocalDenseTokens.current`), `DividerTest`, `BadgesAndMenusTest`, `NavColumnWidthsTest`; once set builder 3 Task 8 is merged, its tests.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back).
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.dex.DexRowsTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p5-<task>" --console=plain`. Never a plain `gradlew --stop`. At most 3 builders at once across all work (RAM).
- **Commits:** at least one per task, message style `Dex: one control row, pinned column heads`, a body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** the builder runs its targeted tests plus `app.pokihelp.feature.dex.*` (owner speed ruling in the set builder ledger). After each merge into `redesign-p5`, the controller runs `.\gradlew.bat testDebugUnitTest assembleDebug` in a separate detached integration worktree, never in the worktree being merged into (phase 1 ruling: a merge must not race a running Gradle). Lint only in Task 7.

## Review Focus

- **Long names, Megas X/Y and Tatsugiri forms at 360 dp and 1.3× text:** the title keeps the number when it fits, else drops to card-title size with the number on the legal line, else takes its own line; the form switch takes its own row and Shiny moves beside the sprite; nothing clips. Owned by Task 6 (`heroTitleStepsDownBeforeItClips`, `formsTakeTheirOwnRowWhenShinyDoesNotFit`).
- **Query filters typed in the search box plus picked types, Owned and Favourites:** the Filters count, the active chips and "Clear filters" agree, and removing a chip removes exactly that filter. Owned by Task 4 (`activeChipsMatchTheFilterCount`).
- **Live data loaded but this Pokémon unranked, ranked without sets, or Smogon fallback:** unranked says so under the live credit; ranked-without-sets still shows Smogon until sets arrive; the fallback shows the Smogon line. Owned by Task 3 (`unrankedWhileLiveSaysSoUnderTheLiveCredit`; `LiveUsageScreensTest.detailShowsSmogonUntilLiveSetsArrive` unchanged).
- **Scrolling with the controls, a 2-column Expanded grid, or a Pokémon page at 1.3×:** column heads pin exactly when their row has left the top; the collapsed header appears exactly when the full header has left, never both missing or doubled. Owned by Task 1 (`headsPinOnceTheirRowLeavesTheTop`) and Task 6 (`headerCollapsesOnceTheHeroLeaves`).
- **Pages that look fine in tests but not on a phone:** blank areas, a control squashed to a sliver, a header that fills the screen, the shared sprite not landing. Owned by Task 7's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Dex rows and column heads · 2 One move sheet · 3 Four tabs and usage rules | 1: `ds/components/PokemonListRow.kt`, `dex/DexRows.kt` (new) · 2: `dex/MoveSheetContent.kt` (new), `dex/DexScreen.kt` (lines 431–470 only: `SheetList`, `MoveSheet`, `MovePage`), `dex/DetailMoves.kt` (lines 340–418 only: sheet pieces) · 3: `dex/DetailLogic.kt`, `dex/DetailLayout.kt` (new), `dex/DetailScreen.kt` (the `when` block, lines 202–209, and previews 374–375), `dex/DetailTabs.kt` (`StatsTab`, `MatchupsTab`, `CountersTab` signatures) |
| B | 4 Dex list screen · 5 Pokémon page tabs | 4: `dex/DexScreen.kt` (lines 127–330), `dex/DexControls.kt` (new), `dex/SearchUi.kt` (`DEX_HELP`), `dex/MoveSheetContent.kt` (learner rows) · 5: `dex/DetailTabs.kt`, `dex/DetailUsage.kt` (new), `dex/DetailMoves.kt` (`movesTab`, filters, `AbilitiesTab`), `dex/DetailScreen.kt` (line 198 and the `MOVES` branch only) |
| C | 6 Pokémon page header and collapse | `dex/DetailScreen.kt` (`Hero`, `DetailContent` wrapper), `dex/DetailHeader.kt` (new), `dex/DexScreen.kt` (deletes `dexHeaderIsTight` only) |
| D | 7 Full gate and pictures | none |

Merge a wave's branches into `redesign-p5` one at a time (integration suite after each merge) before the next wave. Wave A: Task 2's `DexScreen.kt` hunk (431–470) and Task 4's (127–330, wave B) do not overlap. Task 6 is alone in wave C because it rewrites the `DetailContent` wrapper around the lines Task 5 edits. If set builder 3 Tasks 7 or 8 merge into `redesign` while phase 5 is under way, merge `redesign` into `redesign-p5` before the next wave starts and apply the "Parallel track" table (the wave that owns the file does it).

## Tests that pin the old look

- `test/feature/dex/DexHeaderScrollsTest` (3 tests on `dexHeaderScrolls`): deleted in Task 4 with the function; the header always scrolls with the list now (D2). Replaced by `DexControlsTest`.
- `test/feature/dex/DexSmallLayoutTest.buttonsReplaceTheBarsOnNarrowWindows`: deleted in Task 4 (D1: one control row everywhere, Q63); replaced by `DexControlsTest.controlRowFits…`. `filterCountAddsQueryTypesAndOwned` and `categoryButtonLabel` stay unchanged.
- `test/feature/dex/MovesLayoutTest` (5 tests on `moveRowsTwoLine`): deleted in Task 5 with `MoveCols` (Q77: the Pokémon page's moves list is the Dex moves list, ds `MoveRow`, which has its own tests).
- No other test pins the Dex or Pokémon page look. Checked: `DexListLogicTest` (`dexRows`, `shortDesc` unchanged), `DetailLogicTest` (usage, spreads, form groups unchanged; Task 3 adds tests), `DetailViewModelTest` (`opensOnTheRequestedTab` requests `USAGE`; line 116 uses `MOVES`), `RowPlacementTest` (defaults unchanged), `LiveUsageScreensTest`.

---

### Task 1: Dex rows with a number column, 40 dp sprites and column heads (frames 10, 11; D3, D4, D5, D6, Q66, Q67)

**Files:**
- Modify: `ds/components/PokemonListRow.kt` (`RowSize` line 64, `PokemonListRow` 72)
- Create: `dex/DexRows.kt`
- Test: create `test/feature/dex/DexRowsTest.kt`; `test/core/designsystem/components/RowPlacementTest.kt` stays unchanged

Today (code): `PokemonListRow(number, name, types, spriteId, modifier, trailingValue, trailingLabel, onClick, spriteModifier, owned, note, trailingIcon, size = RowSize.Row)` draws a 32 dp sprite in a 48 dp row, the number inside the name line, the value stacked or inline (`valueStacks`). `enum class RowSize(height, sprite) { Row(48.dp, Sprites.inline), Sprite(56.dp, Sprites.row) }`.

**Interfaces:**
- Produces:
  - `RowSize.Dex(48.dp, Sprites.row)` (48 dp row, 40 dp sprite; added last so `Row` and `Sprite` keep their ordinals).
  - `PokemonListRow(…, numberColumn: Boolean = false)`: when true, the number leaves the name line and sits in its own cell between sprite and name: width 34 dp, right-aligned, `pokiType.numberDense` with `FontWeight.Normal`, `onSurfaceVariant`, text `num.toString().padStart(4, '0')`; name (`pokiType.body` SemiBold, one line, ellipsis) and the 16 dp type symbols (gap 4) share one line; gap 8 dp between cells; the value cell is inline (never stacked) in `numberDense`. Spoken row unchanged ("Number 445, Garchomp, Dragon, Ground, BST 600, owned").
  - `enum class DexHead { POKEMON, MOVES }`
  - `internal fun dexValueHead(sort: DexSort): String` = `"Spe"` for `DexSort.SPEED`, else `"BST"` (D3; the row's `trailingLabel` stays `"SPE"`/`"BST"` for TalkBack).
  - `internal fun dexHeadsPinned(firstVisibleIndex: Int, firstVisibleOffsetPx: Int, headsIndex: Int): Boolean` = `firstVisibleIndex > headsIndex || (firstVisibleIndex == headsIndex && firstVisibleOffsetPx > 0)`
  - `@Composable internal fun DexColumnHeads(kind: DexHead, valueHead: String, modifier: Modifier = Modifier)`
  - `@Composable internal fun DexPokemonRow(s: Species, valueText: String?, valueLabel: String?, owned: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, spriteModifier: Modifier = Modifier, shiny: Boolean = false, note: (@Composable () -> Unit)? = null)` = `PokemonListRow(s.num, displayName(s), s.types, s.spriteId, …, size = RowSize.Dex, numberColumn = true)` then a 1 dp `outlineVariant` `PixelDivider()` (pass `shiny` only once set builder 3 Task 7 is merged; until then the parameter is accepted and unused).

Column heads (html 10): row `heightIn(min = 24.dp)`, `pokiType.caption` with `FontWeight.Normal`, `onSurfaceVariant`, a 1 dp `outline` line under it, page background (opaque, it pins over rows). POKEMON: "No." in a 82 dp cell (40 sprite + 8 gap + 34 number) right-aligned, "Name" weight 1 with 8 dp start padding, the value head right-aligned. MOVES: phase 1's `MoveListHeader()` (its BP/Acc/PP columns line up with `MoveRow`). Heads are `clearAndSetSemantics {}` (rows speak their own values).

- [ ] **Step 1: Write `DexRowsTest` (failing)**

```kotlin
@Test fun speedSortNamesItsColumnSpe() {
    assertEquals("Spe", dexValueHead(DexSort.SPEED))
    for (s in DexSort.entries - DexSort.SPEED) assertEquals("BST", dexValueHead(s))
}
@Test fun headsPinOnceTheirRowLeavesTheTop() {
    assertFalse(dexHeadsPinned(0, 0, headsIndex = 1)) // controls on top
    assertFalse(dexHeadsPinned(0, 300, headsIndex = 1)) // controls half gone, heads still in the list
    assertFalse(dexHeadsPinned(1, 0, headsIndex = 1)) // heads exactly at the top
    assertTrue(dexHeadsPinned(1, 1, headsIndex = 1))
    assertTrue(dexHeadsPinned(7, 0, headsIndex = 1))
}
@Test fun theDexRowIs48WithA40Sprite() {
    assertEquals(48.dp, RowSize.Dex.height); assertEquals(40.dp, RowSize.Dex.sprite)
    assertEquals(listOf(RowSize.Row, RowSize.Sprite, RowSize.Dex), RowSize.entries.toList())
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.dex.DexRowsTest"`: compile errors (`dexValueHead`, `dexHeadsPinned`, `RowSize.Dex` unknown).

- [ ] **Step 3: Implement** the `RowSize` entry and `numberColumn` branch in `PokemonListRow.kt` (the default branch is untouched), then `DexRows.kt`. Add one `@Preview` per theme of a `DexColumnHeads` over three `DexPokemonRow`s (one owned, one with a long name "Tatsugiri-Stretchy-Mega").

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.core.designsystem.components.RowPlacementTest` and `app.pokihelp.feature.dex.*`, expect PASS**

- [ ] **Step 5: Commit** — `git add -- app/src/main/java/app/pokihelp/core/designsystem/components/PokemonListRow.kt app/src/main/java/app/pokihelp/feature/dex/DexRows.kt app/src/test/java/app/pokihelp/feature/dex/DexRowsTest.kt`, message `Dex: rows with a number column and 40 dp sprites, column heads` (body: "No test changed on purpose; PokemonListRow defaults unchanged").

---

### Task 2: One move sheet (frame 105; D11, Q78)

**Files:**
- Create: `dex/MoveSheetContent.kt`
- Modify: `dex/DexScreen.kt` (`SheetList` 431, `MoveSheet` 447, `MovePage` 461, preview 485), `dex/DetailMoves.kt` (`Fact` 346, `SpeciesLine` 367, `MoveSheet` 383, `MoveSheetBody` 391, previews 468–471; `CountHeading`, `Description`, `InfoCallout` only if they become unused by this change)
- Test: create `test/feature/dex/MoveSheetTest.kt`

Today (code): two sheets. Dex `MoveSheet(m, learners, onOpen)`: title, `TypeChip` + `MoveCategoryTile`, one line "Power 90 · Acc 100 · PP 10", description or "No additional effect.", "Learned by N", tappable `PokemonListRow`s of `legalLearners`. Pokémon page `MoveSheet(move, data, species, onDismiss)` → `MoveSheetBody(move, notes, learners)`: kicker "MOVE", headline, `TypeChip` + `CategoryChip`, facts Power/Accuracy/PP/Priority/Target, `Description` (fallback "No description in the game data yet."), notes (`spreadNote(target)`, `calcSupportNote(data, species, move)`) as `InfoCallout`s, "Learned by · N", untappable `SpeciesLine`s of `moveLearners`.

**Interfaces:**
- Consumes: nothing from other tasks (Task 1 runs in the same wave, so the learner rows here use today's default `PokemonListRow`; Task 4 switches them to `DexPokemonRow`). `priorityText(priority)`, `targetLabel(target)`, `spreadNote(target)`, `calcSupportNote(data, species, move)` (`dex/MoveText.kt`); `powerText(move)`, `accuracyText(move)` (`DetailMoves.kt`).
- Produces:
  - `internal data class MoveFacts(val power: String, val accuracy: String, val pp: String, val spoken: String)`; `internal fun moveFacts(m: Move): MoveFacts`: power `m.power.toString()` or "—" when 0; accuracy `"${m.accuracy}"` or "—" when null; spoken "Power 90, accuracy 100, 10 PP" ("Power none", "accuracy never misses" as today).
  - `internal fun moveSmallLines(m: Move): List<String>` = `listOf("Priority ${priorityText(m.priority)}", "Target: ${targetLabel(m.target)}")` (Q78: Priority and Target as small lines).
  - `@Composable internal fun MoveSheetContent(m: Move, learners: List<Species>, onOpen: ((String) -> Unit)?, notes: List<String> = emptyList(), onClose: (() -> Unit)? = null, shinyIds: Set<String> = emptySet())`
  - Dex `MoveSheet(m, learners, onOpen)` keeps its signature and calls `MoveSheetContent(m, learners, onOpen, notes = listOfNotNull(spreadNote(m.target)))`. `MovePage` unchanged.
  - Pokémon page `MoveSheet(move, data, species, onDismiss)` keeps its signature: `PixelBottomSheet(onDismiss) { MoveSheetContent(move, moveLearners(data, move.id), onOpen = null, notes = listOfNotNull(spreadNote(move.target), calcSupportNote(data, species, move)), onClose = onDismiss) }` (its learners stay untappable and keep today's list, Megas excluded as `moveLearners` does).
  - `MoveSheetBody` and `SheetList` are deleted (no other callers; previews move to `MoveSheetContent`).

Look (html 105): one `LazyColumn`, `surfaceContainerLow` sheet, padding 8 16 34 (bottom adds the navigation-bar inset).
1. Title row `heightIn(min = 48.dp)`: `m.name` in `pokiType.title` (heading) weight 1; a close `PixelIconButton(PixelIcons.cross, "Close")` only when `onClose != null`.
2. Row, gap 12, centred: `TypeChip(m.type, size = ChipSize.Full)`, `MoveCategoryTile(m.category, size = 28.dp)`, the category word ("Physical") in `pokiType.body`.
3. Row, gap 24, vertical margin 10: three columns (Power, Accuracy, PP), each a `pokiType.caption` `onSurfaceVariant` label over the value in `pokiType.numberMid`; the row is one semantics node with `moveFacts(m).spoken`.
4. `moveSmallLines(m)` in `pokiType.caption` `onSurfaceVariant`, one per line.
5. Description in `pokiType.bodyLarge`: `m.desc`, or "No description in the game data yet." when blank (the Pokémon page's wording; the Dex's "No additional effect." goes, D11).
6. Notes: each as today's `InfoCallout` (info glyph + body text).
7. "Learned by" in `pokiType.eyebrow` + the count in `numberDense` `onSurfaceVariant`, a row `heightIn(min = 36.dp)` with a 1 dp `outline` line under it (heading semantics: "Learned by 42 Pokémon"). Empty list: "No legal Pokémon." (body) as today.
8. Learner rows: `PokemonListRow(s.num, displayName(s), s.types, s.spriteId, onClick = onOpen?.let { { it(s.id) } })` + `PixelDivider()` (pass `shiny = s.id in shinyIds` once set builder 3 Task 7 is merged). Task 4 replaces each with `DexPokemonRow` (number column, 40 dp sprite).

- [ ] **Step 1: Write `MoveSheetTest` (failing)**

```kotlin
private val eq = RealData.data.movesById.getValue("earthquake")
@Test fun factsAreBigNumbersWithLabels() {
    val f = moveFacts(eq)
    assertEquals(listOf("${eq.power}", "${eq.accuracy}", "${eq.pp}"), listOf(f.power, f.accuracy, f.pp))
    assertEquals("Power ${eq.power}, accuracy ${eq.accuracy}, ${eq.pp} PP", f.spoken)
    val protect = moveFacts(RealData.data.movesById.getValue("protect"))
    assertEquals("—", protect.power); assertEquals("—", protect.accuracy)
    assertTrue("Power none" in protect.spoken && "never misses" in protect.spoken)
}
@Test fun priorityAndTargetAreSmallLines() {
    assertEquals(listOf("Priority 0", "Target: ${targetLabel(eq.target)}"), moveSmallLines(eq))
    val quick = RealData.data.movesById.values.first { it.priority > 0 }
    assertEquals("Priority +${quick.priority}", moveSmallLines(quick)[0])
}
@Test fun bothSheetsDrawTheSameContent() {
    fun read(f: String) = File("src/main/java/app/pokihelp/feature/dex/$f").readText()
    assertTrue("MoveSheetContent(" in read("DexScreen.kt")); assertTrue("MoveSheetContent(" in read("DetailMoves.kt"))
    val all = File("src/main/java/app/pokihelp/feature/dex").listFiles()!!.filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
    assertFalse("MoveSheetBody" in all); assertFalse("No additional effect." in all)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.dex.MoveSheetTest"`

- [ ] **Step 3: Implement** `MoveSheetContent.kt`; point both `MoveSheet`s at it; delete `MoveSheetBody`, `SheetList`, `Fact`, `SpeciesLine` and any helper left unused; move the previews (light and dark, `heightDp = 800`, Earthquake with a spread note, and one with `onClose`).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.dex.*`, expect PASS** (phase 4's search page, if merged, still compiles: `MoveSheet(m, learners, onOpen)` is unchanged)

- [ ] **Step 5: Commit** — `Dex: one move sheet with big Power, Accuracy and PP` (body: "No test changed on purpose").

---

### Task 3: Four tabs, Abilities into Stats, Counters into Matchups, usage rules (D9, D18–D21, Q68, Q70–Q73)

**Files:**
- Modify: `dex/DetailLogic.kt` (`DetailTab` 34, `UsageView` 37, `usageView` 278), `dex/DetailTabs.kt` (signatures of `StatsTab`, `MatchupsTab`, `CountersTab` only), `dex/DetailScreen.kt` (`when` block 202–209; previews 374–375), `dex/DetailPreviewData.kt` (if it builds `DetailTab.COUNTERS`/`ABILITIES` states)
- Create: `dex/DetailLayout.kt` (the usage card rules)
- Test: `test/feature/dex/DetailLogicTest.kt` (new tests only), create `test/feature/dex/DetailLayoutTest.kt`

**Interfaces:**
- Produces:
  - `enum class DetailTab(val label: String) { STATS("Stats"), USAGE("Usage"), MATCHUPS("Matchups"), MOVES("Moves") }` (labels as today's).
  - `UsageView(…, rankOnly: Boolean = false, notInLiveList: Boolean = false)`.
  - `usageView(meta, species, data)`: a new branch between the two that exist: when `meta.shown?.live == true` and `meta.shown.format != null` and `liveRanked(meta, species) == null`, return the live view (`label = BATTLE_DATA_NAME`, `source = sourceLabel(live = true, updated = dateText(shown.updated.orEmpty()))`, `url = BATTLE_DATA_SITE`, `regulationNote` from the live format, `entry = null`, `tour` as today, `rankOnly = format.rankOnly`, `notInLiveList = true`) (Q73, D21). Ranked without sets keeps falling through to Smogon (`detailShowsSmogonUntilLiveSetsArrive`).
  - `internal const val LIVE_SHARES_NOTE = "Ladder rank only, no usage %. Shares below are each set's share."` (Q72; replaces `RANK_ONLY_NOTE` on the Pokémon page only; `meta/` keeps its constant).
  - `internal const val NOT_IN_LIVE_LIST = "Not in the live top list."`
  - `internal enum class UsageCard { ITEMS, ABILITIES, MOVES, TREND, SPREADS, TEAMMATES }`
  - `internal fun usageCardOrder(): List<UsageCard>` = the enum order (Q70: everything kept, Items, Abilities, Moves first).
  - `internal fun usageCap(card: UsageCard): Int?` = ITEMS 6 (then an "Other items" row), SPREADS 5 (then "Other spreads"), TEAMMATES 8, ABILITIES/MOVES null = all (Q71: "Moves list in full, no Show all"); TREND null.
  - `StatsTab(state: DetailUiState, actions: DetailActions, onOpenAbility: (String) -> Unit)`: draws today's Stats content, then today's `AbilitiesTab(state.abilities, state.megaNotes, onOpenAbility)` under it (Task 5 restyles both).
  - `MatchupsTab(groups, name, onOpenCounters: () -> Unit)`: draws today's content, then today's counters card under it. `CountersTab` becomes `private` and loses its "See matchups" button (it pointed at the tab it now sits in).
  - `DetailScreen.kt` `when`: `STATS -> item { SideInsets { StatsTab(state, actions) { id -> onOpenAbility?.invoke(id) ?: run { abilitySheet = id } } } }`; `USAGE` unchanged; `MATCHUPS -> item { SideInsets { MatchupsTab(state.matchups, state.name, onOpenCounters) } }`; `MOVES` unchanged. The Counters previews become a Matchups preview at `heightDp = 1400`.

- [ ] **Step 1: Write the failing tests**

`DetailLogicTest` (fixtures: `LiveUsageScreensTest`'s `smogon`, `live` and `ShownUsage`, or the `MetaFixtures` builders):
```kotlin
@Test fun theDetailPageHasFourTabs() =
    assertEquals(listOf("Stats", "Usage", "Matchups", "Moves"), DetailTab.entries.map { it.label })
@Test fun unrankedWhileLiveSaysSoUnderTheLiveCredit() {
    val meta = DetailMeta(true, smogon, null, null, ShownUsage(live.format, live = true, updated = "2026-12-22"))
    val v = usageView(meta, sp("gardevoir"), data)!! // any species the live fixture does not list
    assertEquals(BATTLE_DATA_NAME, v.label); assertEquals(BATTLE_DATA_SITE, v.url)
    assertNull(v.entry); assertTrue(v.notInLiveList)
}
@Test fun smogonStillShowsWhenNothingIsLive() {
    val v = usageView(DetailMeta(true, smogon, null, null, null), sp("garchomp"), data)!!
    assertFalse(v.notInLiveList); assertEquals("Smogon", v.label)
}
```
`DetailLayoutTest`:
```kotlin
@Test fun usageKeepsEveryPieceItemsFirst() = assertEquals(
    listOf(UsageCard.ITEMS, UsageCard.ABILITIES, UsageCard.MOVES, UsageCard.TREND, UsageCard.SPREADS, UsageCard.TEAMMATES), usageCardOrder())
@Test fun onlyItemsSpreadsAndTeammatesAreCut() {
    assertEquals(6, usageCap(UsageCard.ITEMS)); assertEquals(5, usageCap(UsageCard.SPREADS)); assertEquals(8, usageCap(UsageCard.TEAMMATES))
    assertNull(usageCap(UsageCard.ABILITIES)); assertNull(usageCap(UsageCard.MOVES))
}
@Test fun liveNotesReadAsDecided() {
    assertEquals("Ladder rank only, no usage %. Shares below are each set's share.", LIVE_SHARES_NOTE)
    assertEquals("Not in the live top list.", NOT_IN_LIVE_LIST)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.dex.DetailLogicTest" --tests "app.pokihelp.feature.dex.DetailLayoutTest"`

- [ ] **Step 3: Implement** the enum, the `usageView` branch, `DetailLayout.kt`, the three signatures and the `when` block. `UsageTab` keeps drawing today's pieces for now, except: rank-only live views show `LIVE_SHARES_NOTE` where `RANK_ONLY_NOTE` was, and a `notInLiveList` view shows today's "No usage data yet" card with `NOT_IN_LIVE_LIST` as its body (Task 5 restyles it). Abilities and Moves stop being cut at 3 and 10 (`take(3)`/`take(10)` in `UsageTab` use `usageCap`).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.dex.*` and `app.pokihelp.feature.meta.LiveUsageScreensTest`, expect PASS** (`DetailViewModelTest.opensOnTheRequestedTab` requests `USAGE` and stays green)

- [ ] **Step 5: Commit** — `Dex: four tabs on the Pokémon page; unranked live Pokémon say so` (body: "No test changed on purpose. D21: an unranked Pokémon shows the live credit and 'Not in the live top list.' instead of the Smogon file").

---

### Task 4: Dex list screen (frames 10, 11, 17, 18; D1, D2, D7, D8, Q61–Q65, Q8)

**Files:**
- Create: `dex/DexControls.kt`
- Modify: `dex/DexScreen.kt` (`DexContent` 155–325: header lambda, grid, rows, `TextRow` 418; `dexHeaderScrolls` and its call deleted; `FilterKind` gains `MOVE_FILTERS`), `dex/SearchUi.kt` (`DEX_HELP` only), `dex/MoveSheetContent.kt` (the learner rows become `DexPokemonRow(s, valueText = null, valueLabel = null, owned = false, onClick = onOpen?.let { { it(s.id) } })`, no value column as today)
- Test: delete `test/feature/dex/DexHeaderScrollsTest.kt`; `DexSmallLayoutTest.kt` (delete one test); create `test/feature/dex/DexControlsTest.kt`, `test/feature/dex/DexListPlacedTest.kt`

Today (code): see `DexContent`: header with `AppIcon` + `PixelSearchBar`, `RecentSearches` while typing, `SearchFilterChips`, the "No Pokémon fits both … filters" warning, on tight windows a Sort/Filters `ButtonPair` (Moves: Types/Category), else a sort `SegmentedControl` and a sideways chip bar (Type, + Stat, + Move, + Ability, Owned, Favourites, By matchup; Moves: Type, Physical, Special, Status), "Has all selected types"; the header is fixed above the grid unless the window is short or Compact. Sheets: `FilterKind` SORT, CATEGORY, ALL ("Filter Pokémon" `ActionSheet`), TYPE, STAT, MOVE, ABILITY.

**Interfaces:**
- Consumes: Task 1 (`DexColumnHeads`, `DexHead`, `dexValueHead`, `dexHeadsPinned`, `DexPokemonRow`); `dexFilterCount(filters, f)` and `categoryLabel(picked)` (kept); `SearchFilterChips(filters, onRemove, modifier)`; today's sheets.
- Produces:
  - `internal fun dexControlsFit(availableDp: Float, sortDp: Float, filtersDp: Float, minSearchDp: Float = 120f, gapDp: Float = 8f): Boolean` = `minSearchDp + gapDp + sortDp + gapDp + filtersDp <= availableDp`. `filtersDp` is always measured with the widest label "Filters: 9" so setting a filter never flips the layout.
  - `internal enum class DexControl { SORT, FILTERS }`; `internal fun dexControls(tab: DexTab): List<DexControl>` = POKEMON [SORT, FILTERS], MOVES [FILTERS], ABILITIES and ITEMS [] (Q64).
  - `internal data class ActiveChip(val label: String, val spoken: String, val remove: () -> Unit)`; `internal fun activeChips(f: DexFilters, filters: List<QueryFilter>, onTypes: (Set<String>) -> Unit, onOwnedOnly: () -> Unit, onFavouritesOnly: () -> Unit, onCategory: (String) -> Unit): List<ActiveChip>`: Pokémon tab: one per picked type ("Fire"), "Owned" when `ownedOnly`, "Favourites" when `favouritesOnly` (query filters keep their own `SearchFilterChips`, drawn in the same row first); Moves tab: one per move type and per category. `activeChips(…).size + filters.size == dexFilterCount(filters, f)` on the Pokémon tab.
  - `@Composable internal fun DexControlRow(f: DexFilters, filterCount: Int, onQuery: (String) -> Unit, onSearchUsed: (String) -> Unit, focus: FocusRequester, onFocusChange: (Boolean) -> Unit, onSort: () -> Unit, onFilters: () -> Unit)`
  - `SearchUi.kt` `DEX_HELP`: title "Dex filters" kept; lines (Q65, Pokémon tab only, as today): "Sort changes the order: number, name, base stat total or Speed." / "Filters adds a type, a stat, a move or an ability, or shows only your Pokémon or favourites. What is on shows as chips under the search box; tap a chip to remove it." / "You can type filters too, like spe>100 or move:trick room." Keep today's `example` value.

Look:
- Fixed above the list: `PixelTabRow(DexTab.entries.map { it.label }, …, scrollable = false)` (four equal tabs, 48 dp, phase 1's gold 4 dp underline).
- First grid item (spans every column; scrolls away, D2): the control row, padding 8 16, gap 8, `Row(Modifier.height(IntrinsicSize.Min))`: `PixelSearchBar` weight 1 (placeholder "Search Pokémon"/"Search moves"/…, as today: "Search ${tab.label.lowercase()}"; the `AppIcon(Dex)` beside it goes, the tab bar shows it); then, per `dexControls(tab)`: Sort = `PixelButton` Secondary with the words "Sort" (`pokiType.body`, `onSurfaceVariant`) and the current short label ("No.", "Name", "BST", "Speed" from `SORTS`), spoken "Sort by Number. Change" (`SORT_SPOKEN`); Filters = today's Filters button (`PixelIcons.plus`, "Filters" / "Filters: n", Primary when n > 0, spoken "Add a filter" / "Filters, n on"); Moves' Filters counts move types + categories. When `!dexControlsFit(…)` (measured at the current font scale with `pokiType.label`/`body`, plus 2 × 14 dp padding and 20 dp icon as `PixelButton` draws them), Sort and Filters move under the search field as today's `ButtonPair` (equal halves).
- Under it, same item: `RecentSearches` while typing (as today); one wrapping `FlowRow` (gap 8, padding 0 16 8) of `SearchFilterChips` (query) then `activeChips` as removable `PixelFilterChip(label, selected = true, …)` with a cross glyph, spoken "<label> filter. Remove" (Q62); the empty-stat-range warning; "Has all selected types" (check glyph + body) when two types are picked.
- Second grid item (spans): `DexColumnHeads(POKEMON, dexValueHead(f.sort))` on the Pokémon tab, `DexColumnHeads(MOVES, "")` on Moves; none on Abilities and Items.
- Pinned heads: an overlay at the top of the grid's box, drawn when `dexHeadsPinned(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset, headsIndex = 1)`, `heightIn(min = 24.dp)`, page background, full grid width (on Expanded, one heads row per column, each under its column: `columns` copies side by side with the grid's 16 dp gap).
- Rows: Pokémon `DexPokemonRow(s, value, "SPE"/"BST", owned = ownedKey(s) in owned, onClick = { openFromList(s.id) })`; Moves `MoveRow(…)` + `PixelDivider()` as today; Abilities `TextRow` with `heightIn(min = 48.dp)`; Items `TextRow` with `heightIn(min = 72.dp)` and the 40 dp `ItemTile` (`chipTile` from `LocalDenseTokens.current`), rows gap 12, padding 8 0. `TextRow` name in `pokiType.body` SemiBold, description `pokiType.body` `onSurfaceVariant` in full (no `maxLines`, D7); `NotInChampionsTag()` kept; no card around rows.
- Sheets: Sort → today's `PickSheet("Sort by", …)`; Pokémon Filters → today's `ActionSheet("Filter Pokémon", …)` with all seven rows (Q61); Moves Filters → new `ActionSheet("Filter moves", listOf(SheetAction("Type", PixelIcons.plus, f.moveTypes.joinToString().ifEmpty { null }) { sheet = TYPE }, SheetAction("Category", PixelIcons.plus, categoryLabel(cats).takeIf { cats.isNotEmpty() }) { sheet = CATEGORY }))`. TYPE, STAT, MOVE, ABILITY, CATEGORY sheets unchanged.
- Kept as they are: `HelpInTopBar(DEX_HELP)` on the Pokémon tab only, the search shortcut focus loop (`focusRequests`; with the control row in the list, `grid.scrollToItem(0)` first, as today), keyboard and focus handling, every empty state with its words and button, `GridCells.Fixed(columns)` with 2 columns on Expanded, "By matchup" (`WEAKNESS_READY`) and Owned (`COLLECTION_READY`) in the Filters sheet, the move sheet (Task 2), recent search bookkeeping.

- [ ] **Step 1: Write the failing tests**

`DexControlsTest` (inputs are the button widths in dp as `PixelButton` draws them, measured from html 10 with "Sort No." and "Filters: 9": 84/116 at 411, 80/112 at 360 and 320 (narrow padding), 96/132 at 1.3× text; search min 120):
```kotlin
@Test fun controlRowFitsAt411And360() { assertTrue(dexControlsFit(379f, 84f, 116f)); assertTrue(dexControlsFit(328f, 80f, 112f)) }
@Test fun buttonsDropUnderSearchAtLargeTextAnd320() { assertFalse(dexControlsFit(328f, 96f, 132f)); assertFalse(dexControlsFit(296f, 80f, 112f)) }
@Test fun eachTabGetsItsControls() {
    assertEquals(listOf(DexControl.SORT, DexControl.FILTERS), dexControls(DexTab.POKEMON))
    assertEquals(listOf(DexControl.FILTERS), dexControls(DexTab.MOVES))
    assertEquals(emptyList<DexControl>(), dexControls(DexTab.ABILITIES)); assertEquals(emptyList<DexControl>(), dexControls(DexTab.ITEMS))
}
@Test fun activeChipsMatchTheFilterCount() {
    val parsed = parseQuery("spe>100 move:earthquake", data)
    val f = DexFilters(query = "spe>100 move:earthquake", pokemonTypes = listOf("Fire", "Water"), ownedOnly = true, favouritesOnly = true)
    var removed = ""
    val chips = activeChips(f, parsed.filters, { removed = "types=$it" }, { removed = "owned" }, { removed = "fav" }, {})
    assertEquals(listOf("Fire", "Water", "Owned", "Favourites"), chips.map { it.label })
    assertEquals(dexFilterCount(parsed.filters, f), chips.size + parsed.filters.size)
    chips[0].remove(); assertEquals("types=[Water]", removed)
    chips[2].remove(); assertEquals("owned", removed)
}
@Test fun movesChipsAreTypesAndCategories() = assertEquals(listOf("Ground", "Physical"),
    activeChips(DexFilters(tab = DexTab.MOVES, moveTypes = setOf("Ground"), categories = setOf("Physical")), emptyList(), {}, {}, {}, {}).map { it.label })
@Test fun helpDescribesTheNewControls() {
    assertTrue(DEX_HELP.lines.any { "Sort" in it }); assertTrue(DEX_HELP.lines.any { "chips under the search box" in it })
    assertFalse(DEX_HELP.lines.any { "chip bar" in it })
}
```
`DexListPlacedTest` (the phase-2/3 guard style: read `dex/Dex*.kt` and `dex/SearchUi.kt`, strip imports, comments and `fun` declaration lines, then):
```kotlin
@Test fun everyPieceOfTheOldDexListIsStillPlaced() {
    val pieces = listOf(
        "RecentSearches(", "SearchFilterChips(", "emptyStatRange(", "No Pokémon fits both", "Has all selected types",
        "No Pokémon marked", "No favourites yet", "Nothing found", "Clear filters", "Show all",
        "\"Filter Pokémon\"", "Owned only", "Favourites only", "By matchup", "TypePickerSheet(", "StatFilterSheet(",
        "\"Learns a move\"", "\"Has an ability\"", "PickSheet(\"Sort by\"", "\"Move category\"", "NotInChampionsTag(", "ItemTile(",
        "GridCells.Fixed(columns)", "HelpInTopBar(DEX_HELP)", "focusRequests", "onOpenMatchFinder", "onOpenCollection",
        "onSearchUsed(", "MoveSheet(m, legalLearners(", "ownedKey(s) in owned",
    ) + (if (shinyMerged) listOf("shinySpecies") else emptyList())
    assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
}
@Test fun theOldBarsAreGone() {
    assertFalse(sources.any { "dexHeaderScrolls" in it })
    assertFalse(sources.any { "LazyRow(" in it && "TypeFilterButton" in it })
}
```
(`shinyMerged` = `"shinySpecies" in File("src/main/java/app/pokihelp/core/data/Preferences.kt").readText()`.)

In `DexSmallLayoutTest` delete `buttonsReplaceTheBarsOnNarrowWindows` (D1; replaced by `controlRowFits…`). Delete `DexHeaderScrollsTest.kt` (D2).

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.dex.DexControlsTest" --tests "app.pokihelp.feature.dex.DexListPlacedTest" --tests "app.pokihelp.feature.dex.DexSmallLayoutTest"`

- [ ] **Step 3: Implement** `DexControls.kt` and the new `DexContent` body; delete `dexHeaderScrolls`, the sort `SegmentedControl`, the chip `LazyRow`s and `AddChip` (the Filters sheet covers them; `filterChipLabel` stays if `SearchUi.kt` uses it). Keep `dexHeaderIsTight` (Task 5's `DetailMoves.kt` still reads it until wave B merges; Task 6 deletes it). Update the six `@Preview`s (320 dp × 1.3 included) and add one with two filters on.

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.dex.*`, expect PASS**

- [ ] **Step 5: Commit** — `Dex: one control row, active filter chips, pinned column heads` (body: "Changed on purpose: DexHeaderScrollsTest deleted (D2), DexSmallLayoutTest.buttonsReplaceTheBarsOnNarrowWindows deleted (D1, Q63)").

---

### Task 5: Pokémon page tabs — Stats, Usage, Matchups, Moves (frames 12, 14, 15, 54, 55; Q69, Q70–Q72, Q77, Q79)

**Files:**
- Modify: `dex/DetailTabs.kt` (`StatsTab`, `UsageTab` → moved, `MatchupsTab`, `CountersTab`), `dex/DetailMoves.kt` (`movesTab`, `MoveFilters`, `MoveFilterButtons`, `MoveFilterChips`, `MoveCols`, `moveRowsTwoLine`, `moveLongWords`, `rememberMoveCols`, `MoveHeader`, `MoveListRow`, `InlineStat`, `NumCell`, `CategoryDisc`, `AbilitiesTab`, `HiddenChip`), `dex/DetailScreen.kt` (line 198 `moveCols` deleted; the `MOVES` branch becomes `movesTab(state, actions) { moveSheet = it }`)
- Create: `dex/DetailUsage.kt` (`UsageTab` and its pieces move here)
- Test: delete `test/feature/dex/MovesLayoutTest.kt`; create `test/feature/dex/DetailTabsTest.kt`, `test/feature/dex/PokemonPagePlacedTest.kt`

**Interfaces:**
- Consumes: Task 3 (`DetailTab`, `UsageView.notInLiveList`, `LIVE_SHARES_NOTE`, `NOT_IN_LIVE_LIST`, `usageCardOrder()`, `usageCap(card)`, the `StatsTab`/`MatchupsTab` signatures); phase 1 `StatBar`, `MoveRow`, `MoveListHeader`, `SegmentedControl`, `SourceLine`, `HonestyNote`, `EmptyState`.
- Produces:
  - `internal fun multiplierWord(m: Double): String` = `weaknessLabel(m).second` ("Weak", "Resists", "Immune").
  - `internal data class ShareRowStyle(val minHeight: Dp, val bar: Dp, val bold: Boolean)`; `internal fun shareRowStyle(top: Boolean): ShareRowStyle` = top `(48.dp, 12.dp, true)`, else `(36.dp, 8.dp, false)`.
  - `internal fun moveFilterCount(state: DetailUiState): Int` = `(if (state.inputs.moveType != null) 1 else 0) + state.inputs.categories.size`.
  - `LazyListScope.movesTab(state: DetailUiState, actions: DetailActions, onOpen: (String) -> Unit)` (loses `cols`).

Look:
- **Stats** (html 12/106; padding 12 16 0, gap 10): caption row "Level 50 · Champions" … "Base" (`pokiType.caption`, `onSurfaceVariant`). Stat rows `heightIn(min = 28.dp)`, gap 10: label `pokiType.body` 32 dp; value `numberDense` Bold 30 dp right-aligned (`tertiary` when raised, as today); `StatBar` weight 1; base `numberDense` Normal `onSurfaceVariant` 30 dp right-aligned. BST row `heightIn(min = 36.dp)` with a 1 dp `outlineVariant` line on top: "Base stat total" `body` SemiBold + the number in `numberDense` Bold. **Stat Points** card (`PixelCard`, padding 6 12 4, gap 4): header row `heightIn(min = 32.dp)`: "Stat Points" in `pokiType.eyebrow` + today's `spHeader` text ("Atk 110 → 110") in `numberDense` at the end; the 6-stat `SegmentedControl` (today's `contentDescriptions`); the SP row `heightIn(min = 48.dp)`, gap 10: "SP" (`body`, 44 dp × font scale), today's `SpSlider` weight 1, value box c4 36 dp × font scale; "Natures never change HP." when HP is picked (as today); nature `SegmentedControl` "−10%/Neutral/+10%"; footer `heightIn(min = 32.dp)`: today's `spCaption` ("66 of 66 SP left", `body`, `onSurfaceVariant`) weight 1 + the info `PixelIconButton(PixelIcons.info, "About Stat Points" / "Hide what SP means")` moved here from the header; today's `spInfo` text opens under the footer. **Abilities** card (padding 6 12): "Abilities" eyebrow header `heightIn(min = 28.dp)`; rows `heightIn(min = 48.dp)`, padding 6 0, `PixelDivider()` between, each one button (`Role.Button`, spoken "<name>, <slot>. Open"): name `body` SemiBold; for the hidden slot, the eye-off glyph + "Hidden" (Q79, `PixelIcons.eyeOff` 16 dp + `caption`), slot words "Ability 1/2" stay spoken only; the description `body` `onSurfaceVariant`; a chevron at the end (Q69). `megaNotes` under the rows as `InfoCallout`s.
- **Usage** (html 54; Q70–Q72; Smogon views keep today's percentages): loading → today's skeleton; `usage == null` → today's `EmptyState` ("No usage stats yet" / "Meta data hasn't loaded. Open the Meta tab and tap Check now."). Usage empty (`entry == null`, html 14): centred `EmptyState(BittoPose.Thinking, "No usage data yet", body)` with no card, body = `NOT_IN_LIVE_LIST` when `notInLiveList`, else today's "$name isn't in the $formatName numbers. It may be new in this regulation or rarely used."; then 8 dp, `PixelDivider()`, the `SourceLine` and the honesty note in one small block (`caption`). With an entry, in this order: (1) headline: rank-only live "#${rank}" in `pokiType.headline` + " on the $formatName ladder" `body` `onSurfaceVariant`; Smogon today's "Used on …" line, `usageSummary(e)` and `TrendWord` in the same spot; (2) Ladder/Tournament `SegmentedControl` (when a tournament presence exists, as today); (3) `SourceLine(label, source, url)`; (4) `HonestyNote`: rank-only `LIVE_SHARES_NOTE` + regulation note; else `LADDER_NOTE` + regulation note + "Updated …" (today's text); (5) the cards in `usageCardOrder()`, each `PixelCard` padding 6 12, eyebrow header `heightIn(min = 32.dp)` ("Items", "Abilities", "Moves", "Usage trend", "Spreads", "Teammates"), cut by `usageCap` with "Other items"/"Other spreads" rows as today. Share rows (`UsageShareRow(label, percent, top)`): label 132 dp one line (ellipsis, full name spoken), bar weight 1 at `shareRowStyle(top).bar` (`pokiColors.value` fill on `track`), percent `numberDense` 46 dp right-aligned (Bold on top); the first row of each card uses `cardTitle` for its label. Teammates stay sprites (8). Tournament segment: today's `TournamentUse` with its words.
- **Matchups** (html 15): card padding 0 12: "Damage taken by $name" in `cardTitle`, line height 36. Rows for every group of `matchupGroups` (all five, empty included), `heightIn(min = 48.dp)`, gap 12, padding 8 0, a 1 dp `outlineVariant` line under each: badge c2 min 40 dp wide in `MaterialTheme.scales.multiplier[m]` fill/ink with `weaknessLabel(m).first`; word `multiplierWord(m)` `body` `onSurfaceVariant` 52 dp; the types as a wrapping row (gap 6) of `TypeChip`s, symbols when `groupsShowSymbols(…)` says so (today's rule), or "None" (`body`, `onSurfaceVariant`) for an empty group; each row spoken "Weak, ${multiplierSpoken(m)}: Fire, Ice" or "…: none". Note (`body`, `onSurfaceVariant`, padding 8 0): "Neutral (×1) from the other $neutral types. $ABILITY_RULE_NOTE". Second card padding 12, gap 10: row of the mascot `BittoImage(BittoPose.Thinking, 56.dp)` (`ds/art/Bitto.kt`) + "Who beats $name?" (`cardTitle`) and "The counter finder runs $name against your team, counting abilities, items and Speed." (`body`, `onSurfaceVariant`); full-width Primary (gold) `PixelButton("Find counters", onOpenCounters, icon = appIconVector(IconMeaning.Counters), spokenText = "Open counter finder")`.
- **Moves** (Q77, html 17/55): today's empty states and words ("Moves not announced yet", "No moves in the data", "No moves match" / "Clear a filter to see more moves."); a control row (padding 8 16): Filters button ("Filters"/"Filters: n" with `moveFilterCount`, Primary when n > 0) opening `ActionSheet("Filter moves", Type → a single-choice `PickSheet` of `state.moveTypes` plus "All types", Category → `PickSheet` of `MOVE_CATEGORIES`)`, then active chips (type, categories) in a wrapping row, each removable (`actions.onMoveType(null)`, `actions.onMoveCategory(c)`); `MoveListHeader()`; ds `MoveRow(…)` + `PixelDivider()` per move, in full (no "Show all"). Delete `MoveCols` and everything listed under Files that only it used.

- [ ] **Step 1: Write the failing tests**

`DetailTabsTest`:
```kotlin
@Test fun multiplierWordsKeepNumberWordAndColour() {
    assertEquals(listOf("Weak", "Weak", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map(::multiplierWord))
}
@Test fun theTopShareRowIsBigger() {
    assertEquals(ShareRowStyle(48.dp, 12.dp, true), shareRowStyle(top = true))
    assertEquals(ShareRowStyle(36.dp, 8.dp, false), shareRowStyle(top = false))
}
@Test fun moveFiltersCountTypeAndCategories() {
    val s = previewDetailState(DetailTab.MOVES)
    assertEquals(0, moveFilterCount(s))
    assertEquals(3, moveFilterCount(s.copy(inputs = s.inputs.copy(moveType = "Ground", categories = setOf("Physical", "Special")))))
}
```
`PokemonPagePlacedTest` (guard style as Task 4; sources = `dex/Detail*.kt`, `dex/MoveSheetContent.kt`):
```kotlin
@Test fun everyPieceOfTheOldTabsIsStillPlaced() {
    val pieces = listOf(
        "Level 50 · Champions", "Base stat total", "Stat Points", "Natures never change HP.", "SpSlider(", "spInfo", "spCaption",
        "\"−10%\"", "Neutral", "+10%", "megaNotes", "Hidden", "onOpenAbility",
        "No usage stats yet", "No usage data yet", "isn't in the", " ladder", "usageSummary(", "TrendWord(",
        "SourceLine(", "LADDER_NOTE", "LIVE_SHARES_NOTE", "TournamentUse(", "No tournament numbers here", "UsageTrend(",
        "Other items", "Other spreads", "Teammates", "\"Ladder\"", "\"Tournament\"",
        "Damage taken by", "Neutral (×1) from the other", "ABILITY_RULE_NOTE", "Who beats", "Find counters", "Open counter finder",
        "Moves not announced yet", "No moves in the data", "No moves match", "Clear a filter to see more moves.", "MoveListHeader(",
        "No description in the game data yet.", "spreadNote(", "calcSupportNote(", "Learned by", "Hidden for ", "NotInChampionsTag(",
    )
    assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
}
```
Delete `MovesLayoutTest.kt` (Q77).

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.dex.DetailTabsTest" --tests "app.pokihelp.feature.dex.PokemonPagePlacedTest"`

- [ ] **Step 3: Implement** the four tabs and `DetailUsage.kt`; `MoveFilters` no longer reads `dexHeaderIsTight`. Previews: each tab light and dark (Usage: live rank-only, Smogon, empty, `notInLiveList`).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.dex.*` and `app.pokihelp.feature.meta.LiveUsageScreensTest`, expect PASS**

- [ ] **Step 5: Commit** — `Dex: Pokémon page tabs restyled; abilities in Stats, counters in Matchups, all moves` (body: "Changed on purpose: MovesLayoutTest deleted with MoveCols (Q77)").

---

### Task 6: Pokémon page header and the collapsed header (frames 12, 106, 107, 55, 54; D12–D15, D17, Q74–Q76)

**Files:**
- Create: `dex/DetailHeader.kt` (`HeroHeader`, `CollapsedHeader`, pure helpers)
- Modify: `dex/DetailScreen.kt` (`DetailContent` 177–219, `Hero` 240–350, `HeroTags`, `ShinyToggle`, `FormControl`, previews), `dex/DexScreen.kt` (delete `dexHeaderIsTight` only, now unused)
- Test: create `test/feature/dex/DetailHeaderTest.kt`; `test/feature/dex/PokemonPagePlacedTest.kt` (add one test)

Today (code): `Hero` draws two-type `heroBands`, a back button, `OwnedToggleButton` (when `COLLECTION_READY`), the favourite star (`toggleFeedback`), compare, calc (alpha 0.38 when it can't open; snackbar "${name} can't be used in the Damage Calc yet."), an 80 dp `SpriteDisc` with `sharedPokemon("sprite-${openedId}")`, bob, shiny sparkle corner mark, tap opens `SpriteViewer`; the number `dexNumber`, `HeroName` with `sharedPokemon("name-${openedId}")` placed by `pickNamePlacement`; `HeroTags` (`TypeChip` Full, `StatusBadge` "Upcoming"/"Champions legal", `NotInChampionsNote`, `ShinyToggle` chip); `FormControl` segmented when the form group has 2 or more. The status-bar scrim is the first type's `tint`.

**Interfaces:**
- Consumes: Task 3 `DetailTab`; Task 5 tab composables (unchanged calls); `SpriteSlot`, `spriteFrameFill(type, dark)`, `SegmentedControl` (stacks when it must, `segmentColumns`), `PixelIconButton`, `TypeChip`, `rememberReducedMotion()`, `Motion.glideMs`.
- Produces:
  - `internal enum class TitleStyle { TITLE, CARD_TITLE }`; `internal data class HeroTitleFit(val style: TitleStyle, val numberInTitle: Boolean, val ownLine: Boolean)`
  - `internal fun heroTitleFit(roomDp: Float, titleDp: Float, cardTitleDp: Float, numberDp: Float, gapDp: Float = 8f): HeroTitleFit`: `titleDp + gapDp + numberDp <= roomDp` → `(TITLE, true, false)`; else `cardTitleDp <= roomDp` → `(CARD_TITLE, false, false)` (D13, html 107: letter spacing −0.02 em, number moves to the legal line); else `(TITLE, false, true)` (the name takes its own line under the icon row, hyphen breaks as `HyphenBreaks` does today; number on the legal line).
  - `internal fun formsBesideShiny(roomDp: Float, segmentNeedDp: Float, shinyDp: Float, gapDp: Float = 8f): Boolean` = `segmentNeedDp + gapDp + shinyDp <= roomDp` (`segmentNeedDp` = (widest form label + 8) × count + 8, the sum `segmentsFitSideBySide` uses).
  - `internal fun headerCollapsed(firstVisibleIndex: Int, firstVisibleOffsetPx: Int, heroHeightPx: Int, collapsedHeightPx: Int): Boolean` = `firstVisibleIndex > 0 || firstVisibleOffsetPx >= heroHeightPx - collapsedHeightPx`
  - `@Composable internal fun HeroHeader(state, actions, onBack, onOpenInCalc, onCompare, onMessage, onViewer)`; `@Composable internal fun CollapsedHeader(state, actions, onBack, onOpenInCalc, onCompare, onMessage)`.

Look (header background flat `LocalPokiTypeColors.current[types.first()].tint`, content `onTint`, drawn behind the status bar; D14, Q76; dark uses the dark tint, sprite frames `spriteFrameFill(type, dark = true)`):
- Row 1 `heightIn(min = 56.dp)`, padding 0 4: back `PixelIconButton`; the title (weight 1): `state.name` in `pokiType.title` (or `cardTitle` with −0.02 em per `heroTitleFit`), keeping `sharedPokemon("name-${openedId}")`, then the number `dexNumber(num)` in `numberDense` Normal `onTint` at 70 % alpha when `numberInTitle`; then, in this order, `OwnedToggleButton` (when `COLLECTION_READY`), favourite ("Favourite"/"Unfavourite", `toggleFeedback`), compare ("Compare"), calc ("Open in calc"; alpha 0.38 and the snackbar when it can't open). `roomDp` for `heroTitleFit` = row width − 4 × 2 − 48 × (number of buttons incl. back).
- Row 2, gap 12, padding 0 16 8: 64 dp `SpriteSlot` in a c4 slab filled `spriteFrameFill(first type, dark)`, keeping `sharedPokemon("sprite-${openedId}")`, the bob, the shiny corner mark (`IconMeaning.Shiny` once set builder 3 Task 5 is in, else `PixelIcons.sparkle`) and the tap that opens `SpriteViewer`; a column (gap 6): the type chips (`TypeChip(type, size = ChipSize.Full)`, gap 6), then the legal line (`body`, gap 6): the number first when not in the title, then a check glyph in `pokiColors.success` + "Champions legal", or a clock glyph + "Upcoming" (D15: glyph and word, no chip); `NotInChampionsNote` under it when today shows it. With one form (html 54) the Shiny toggle sits at the end of this row.
- Row 3 (only with 2 or more forms), padding 0 16 10, gap 8: the form `SegmentedControl` (labels `formLabel`, Base / Mega or Base / Mega X / Mega Y, Tatsugiri's forms) weight 1 and the Shiny toggle. When `!formsBesideShiny(…)` the switch takes the whole row (stacking per `SegmentedControl`'s own rule, Q74) and the Shiny toggle moves to the end of row 2. The Shiny toggle stays today's `PixelFilterChip("Shiny", selected = state.inputs.shiny, onClick = { actions.onShiny(!state.inputs.shiny) })` (gold when on: it is a selection) with its leading icon.
- Switching to a Mega X changes picture, types, stats and abilities in place (already from `buildDetail`); the header tint keeps the opened species' first type (html 107) — use `state.group.first().types.first()` for the tint and scrim.
- The tabs: `PixelTabRow(DetailTab.entries.map { it.label }, …, scrollable = false)` (four equal tabs).
- Collapse (D12, Q75): the `LazyColumn` gets a `rememberLazyListState()`; the hero is item 0, the tabs item 1. When `headerCollapsed(…)` an overlay at the top draws, over the list: `CollapsedHeader` (the tint, status-bar inset, one row `heightIn(min = 56.dp)`: back, a 32 dp `SpriteSlot` in a c2 slab without a shared-element key, the name + number in `cardTitle` −0.02 em one line with ellipsis (full name spoken), the four action buttons) and the tab row under it. It fades in and out over `Motion.glideMs`; with `rememberReducedMotion()` it snaps. The hero keeps the only shared-element keys, so the push from the Dex list lands on the hero (the list opens at the top). The status-bar scrim stays.
- Expanded windows: header rows capped by `SideInsets`/`MaxContentWidth` as today.

- [ ] **Step 1: Write the failing tests**

`DetailHeaderTest` (widths in dp from html 12/107: room 163 dp at 411 = 403 − 5 × 48 for back and four actions, 112 dp at 360; "Beedrill" title 72, "#0015" 44; "Charizard-Mega-X" title 150, card title 121):
```kotlin
@Test fun heroTitleStepsDownBeforeItClips() {
    assertEquals(HeroTitleFit(TitleStyle.TITLE, true, false), heroTitleFit(163f, 72f, 58f, 44f))
    assertEquals(HeroTitleFit(TitleStyle.CARD_TITLE, false, false), heroTitleFit(163f, 150f, 121f, 44f))
    assertEquals(HeroTitleFit(TitleStyle.TITLE, false, true), heroTitleFit(112f, 190f, 154f, 44f)) // 360 dp, Tatsugiri-Stretchy-Mega
}
@Test fun formsTakeTheirOwnRowWhenShinyDoesNotFit() {
    assertTrue(formsBesideShiny(379f, 2 * (52f + 8f) + 8f, 96f)) // Base / Mega at 411
    assertTrue(formsBesideShiny(379f, 3 * (60f + 8f) + 8f, 96f)) // Base / Mega X / Mega Y
    assertFalse(formsBesideShiny(328f, 4 * (64f + 8f) + 8f, 96f)) // Tatsugiri's four at 360
}
@Test fun headerCollapsesOnceTheHeroLeaves() {
    assertFalse(headerCollapsed(0, 0, heroHeightPx = 600, collapsedHeightPx = 200))
    assertFalse(headerCollapsed(0, 399, 600, 200))
    assertTrue(headerCollapsed(0, 400, 600, 200))
    assertTrue(headerCollapsed(3, 0, 600, 200))
}
```
`PokemonPagePlacedTest`, add:
```kotlin
@Test fun everyPieceOfTheOldHeaderIsStillPlaced() {
    val pieces = listOf(
        "OwnedToggleButton(", "toggleFeedback", "can't be used in the Damage Calc yet", "sharedPokemon(\"sprite-", "sharedPokemon(\"name-",
        "SpriteViewer(", "dexNumber(", "NotInChampionsNote(", "Upcoming", "Champions legal", "onShiny(", "\"Shiny\"", "formLabel(",
        "onCompare", "onOpenInCalc", "windowInsetsTopHeight(WindowInsets.safeDrawing)",
    ) + (if (shinyMerged) listOf("IconMeaning.Shiny") else emptyList())
    assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
}
@Test fun theHeaderIsAFlatTint() = assertFalse(sources.any { "heroBands(" in it })
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.dex.DetailHeaderTest" --tests "app.pokihelp.feature.dex.PokemonPagePlacedTest"`

- [ ] **Step 3: Implement** `DetailHeader.kt` and the new `DetailContent` wrapper; delete `dexHeaderIsTight` (no caller left after Task 5). `ds/HeroBands.kt` stays (public ds API; no other caller is added or removed). Previews: single form (Beedrill), Base/Mega, Mega X/Y with a long name, Tatsugiri forms at 360 dp × 1.3, collapsed state, each light and dark.

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.dex.*` and `SpriteViewerTest`, expect PASS**

- [ ] **Step 5: Commit** — `Dex: flat-tint Pokémon header, form switch beside Shiny, collapsed header` (body: "No test changed on purpose").

---

### Task 7: Full gate and the 04-dex pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p5`).

- [ ] **Step 1: Run the full gate on `redesign-p5` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (the count rises by the tests added above and falls by the 9 deleted ones: 3 in `DexHeaderScrollsTest`, 1 in `DexSmallLayoutTest`, 5 in `MovesLayoutTest`; list them); debug APK builds; lint 0 errors and no warning or hint beyond the baseline of 17 warnings and 4 hints (compare `app/build/reports/lint-results-debug.txt`; if set builder work merged into `redesign` meanwhile, its gate's counts are the baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows only: the three deletions above, new test files and new tests. `git diff redesign --stat` lists no file outside `feature/dex`, `ds/components/PokemonListRow.kt` and their tests. If set builder 3 Tasks 7 and 8 are in `redesign`: `shinySpecies` is collected in `DexScreen`, Dex rows and learner rows pass `shiny`, the hero mark and Shiny chip use `IconMeaning.Shiny`, and `shinyIsRememberedPerSpecies` is unchanged.

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`. Make sure one Pokémon is marked owned and one favourited.
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture to `<scratchpad>\p5\<state>-<setup>.png` (`adb exec-out screencap -p`):
   - `10-dex`: Dex, Pokémon tab, top.
   - `11-dex-scrolled`: scrolled down (controls gone, tabs and column heads pinned).
   - `10-filters-on`: two types and Owned set (chips row, "Filters: 3"), and the Filters sheet open.
   - `17-moves`, `17-moves-scrolled`, `18-items`, `abilities`.
   - `105-move-sheet`: Earthquake from the Moves tab; the same move from a Pokémon's Moves tab.
   - `12-stats` (Beedrill), `106-mega` (Garchomp, Mega selected), `107-mega-xy` (Charizard, Mega X selected), `55-collapsed` (Moves tab scrolled), `14-usage-empty`, `54-usage-live` (a top live Pokémon), `15-matchups`.
3. Undrawn states, 411 dp light and dark only: Usage on Smogon fallback (with percentages and Spreads/Teammates); Usage live but unranked ("Not in the live top list."); Usage loading skeleton; Tournament segment; Tatsugiri forms at 360 dp × 1.3; Dex 2 columns on a tablet-size window (`adb shell wm size 1280x800`, back with `reset`) with heads pinned; Singles (format pill → Singles); RTL (`adb shell settings put global debug.force_rtl 1`, back with `0`) Dex and Pokémon page; Owned empty and Favourites empty states; a shiny toggle on, left and reopened (once set builder 3 Task 8 is merged: the Dex row shows the shiny sprite).
4. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p5` merges into `redesign`, open every picture from Step 3 (light, dark, 360 dp, 1.3×) and look for: a blank area where content should be (an overlay or header that took the whole screen); a control squashed to a thin bar or sliver (the control row's buttons, segments, the Shiny chip); text cut off or overlapping (titles, share labels, multiplier words); a 48 dp target that drew smaller; pinned heads or the collapsed header doubled, missing or misaligned with the rows. Open a Pokémon from the Dex list and go back once per setup: the sprite and name must fly into the hero and back. Scroll each screen to its end once at 360 dp × 1.3×. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed, what differs from the frames and why (the owned check keeps phase 1's place; `MoveRow` keeps phase 1's 36 dp columns; the Shiny control stays a chip so it can be gold when on; "See matchups" dropped because counters now sit on Matchups), the tests changed on purpose, test and lint counts, the smoke check's findings and fixes, how the set builder overlap was resolved (which merged first), and the pictures. Do not claim a setup was checked if its picture was not taken.
