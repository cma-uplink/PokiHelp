# Wardeko redesign, phase 6: Battle tracker — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The battle tracker (resume card, live board, live calcs, turn ideas, log bar, set up and team preview) takes the 05-tracker layouts of the Wardeko redesign, using the shared pieces phase 1 built, without dropping anything the screens show today.

**Architecture:**
- Phase 1 already restyled every shared piece. This phase changes **layouts** in `feature/tracker` only.
- The log bar keeps its pure fit function: `logBarFit` now fits the tiles (Move, Switch, Item, Ability, Fainted, More, Undo) into the room left beside a separate gold Next button, so `LogAction.NEXT` is never a tile.
- The board: "Theirs" above "Yours", each with its eyebrow, tiles two by two (side by side on wide windows; today's list rows stay on small phones and large text). Live calcs become one full-width row per pair on every width: the matchup cells and the small-phone table go (Q82), and the "fits without scrolling" promise becomes "the turn and both sides fit; live calcs may scroll" (Q81).
- Turn ideas keep one line of the advisor note and move the full note behind an info button; the resume card becomes a hero with the turn as heading, their sprites and the mascot inside.
- Every layout decision that can be tested lives in a pure `internal fun` beside its composable.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests (`TrackerLayoutTest` measures with real fonts), Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 05-tracker (74, 76, 77), conflicts BT1–BT7, questions Q80–Q88 and the general Q16, Q17, Q20, Q22, Q23, Q24. Phase 1 plan: `docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md`. The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Battle tracker", `TOKENS.md`, `html/05-tracker/*.html`, `png/05-tracker/*.png`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `tracker/` = `app/src/main/java/app/pokihelp/feature/tracker/`; `ds/` = `…/core/designsystem/`; `test/` = `app/src/test/java/app/pokihelp/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `c409a8be` (phase 1 merged; set builder 3 Tasks 1 and 2 merged; set builder 3 Task 6 not yet). Phase 1 names as built: `PixelCard(modifier, color, selected, onClick, kind = CardKind.Hero, band, chevron, content)` (`CardKind { Flat, Tappable, Hero }`; Hero: 5 dp band, content 18 dp in), `SectionCard(title, modifier, icon, trailing, hero, band, content)`, `PixelButton(text, onClick, modifier, style, icon, enabled, pressed, maxLines, shorter, spokenText, disabledReason, size)`, `PixelIconButton(icon, contentDescription, onClick, modifier, selected, enabled, pressed, container, boxed)`, `PixelSurface(…)`, `StatusBadge(text, icon, tone: StatusTone, modifier)` (GOOD = `successContainer`, BAD = `errorContainer`, NEUTRAL = `surfaceContainerHigh`), `ConfidenceDots(c, modifier, showWord = false, word = c.word)` (the word is spoken; shown only with `showWord`), `SpriteSlot(…)`, `BittoImage(pose, targetDp, modifier)` (`ds/art/Bitto.kt`), `PixelBottomSheet(onDismissRequest, modifier, title, content)`, `pokiType.eyebrowNow(text)`, `PixelDivider()`, `LocalPokiTypeColors.current[type].tint`, `Dense.*`/`Spacing.*`/`Rhythm.*` tokens. `HonestyNote` lives in `feature/pro/ProUi.kt`, `BestSourceLine` in `feature/meta/BestUsageUi.kt`, `ProSwitchBar` in `feature/promode/ProSwitchBar.kt`. Lint baseline 0 errors, 17 warnings, 4 hints. Line numbers below are from that commit.

## Shared files

**This phase edits no design-system or shell file** and no file outside `feature/tracker` (and its tests). Phases 2–5 can be built at the same time without merge order constraints from this plan. Read-only dependencies: `TrackerViewModel`, `TrackerLogic`, `TrackerText.kt` helpers (`firstRead`, `koText`, `hitsText`, `damageText`, `hitSpoken`, `fieldSummary`, `topWord`, `hpText`), `ProSwitchBar`, `BestSourceLine`, `HonestyNote`, `MascotRow`, everything in `ds/`. `trackerHeader(…)` and `trackerSpotCue(…)` (`TrackerLayout.kt:88–105`) stay unchanged (`MascotScreensTest.trackerHeaderSkipsTheLiveBattleAndEmptyRows`); while the resume card shows, `trackerHeader` already returns no mascot (`read = load != null && !resume`), so the card's own mascot is the only one.

### Parallel track: set builder plan 3, Task 6 (shiny on the tracker's own-team sprites)

`docs/superpowers/plans/2026-12-22-set-builder-3-mega-shiny.md` Task 6 runs on `redesign` at the same time. **Phase 6 keeps every addition of set builder 3 Task 6.** Whichever track merges into `redesign` second rebases on the other. Overlap, file by file:

| File | Set builder 3 Task 6 | Phase 6 | What the second to merge does |
|---|---|---|---|
| `tracker/TrackerMons.kt:211` (`MonTile` sprite), `:281` (`MonRow` sprite) | pass `shiny = r.mine && st.session.slots.getOrNull(r.index)?.shiny == true` | Task 2 rewrites `MonTile`; `MonRow` unchanged | the new tile's `SpriteSlot` keeps the same `shiny` expression; theirs never |
| `tracker/TrackerMatchups.kt:176` (`PairSprites`, mine first) | pass shiny for the first sprite when its `MyMon` carries the slot index (else unchanged, named in its commit) | Task 3 replaces `PairSprites` with the calc row's sprite column | the upper (mine) sprite keeps whatever set builder passes; the lower (theirs) never |
| `tracker/TrackerScreen.kt:371`, `:441` (own `s.slots[i]` sprites in team preview) | pass `.shiny` | Task 5 restyles `PreviewContent`/`SuggestedRow` | keep `.shiny` on own sprites; `:328, :419, :497` and the resume card's sprites (theirs) never |
| `tracker/TrackerSheets.kt:104` | never | not edited | nothing |

The board and stage guards (Tasks 2 and 5) check `shiny =` in `TrackerMons.kt` and `TrackerScreen.kt` only once set builder 3 Task 6 is in `redesign` (flag: `".shiny" in File("src/main/java/app/pokihelp/feature/battle/PlannerScreen.kt").readText()`, a file only that task changes).

## Global Constraints

- **Start point:** the `redesign` tip with all of phase 1 merged. If a name below differs on the tip you start from (for example after a set builder merge), use the merged name and say so in the commit body.
- **Branch:** phase branch `redesign-p6` off `redesign`; each task on its own branch and git worktree off `redesign-p6`, merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only. The battle model, logging, guesses, calcs, ideas, storage and routes stay. Never drop information a screen shows today: undrawn pieces are kept and placed as the rules below say. The "everything still placed" guards (Tasks 2, 3 and 5) list them. TalkBack keeps every word a visible change drops (Q84: "yours"/"theirs" and the confidence word stay in `monSpoken` and `ConfidenceDots`' spoken word).
- **Live data:** every surface showing live data names its source and date. Under Live calcs, `SourceRow` (→ `BestSourceLine`) draws the credit verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, second line "Doubles · updated 22 Dec 2026" (no regulation, Q16); on fallback the Smogon line or the Sample tag in the same spot (Q17).
- **Colour meaning:** gold (`primaryContainer`) only for the one main action on a screen: Next (board), Resume (resume card), Start battle (preview), the current selection. End, End game, Show ideas and the log tiles are not gold. Status has a glyph and a word (who moves first, KO badges, Fainted, Updating).
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`), never fixed: log tiles and Next 56, the Field button 48 (BT7, was a 36 dp tile), live calc lines 28, item row 24 (inside the 48 dp tappable tile) (Q22). Everything works at 320 dp × 1.3, 360 dp, 1.3× text, light, dark, RTL, reduced motion, Singles (Q24: same layouts, one per side) and Pro mode (Q88: the quick-switch bar stays on top during a battle).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls: there it either does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children (as `MonGrid` does today), or give each child the same `heightIn(min = …)`. This applies to the log bar row and Next (Task 1), the tile rows and the Turn row (Task 2), the calc rows (Task 3) and the resume buttons (Task 4). The tracker page scrolls (`verticalScroll`), so nothing in its column uses `fillMaxHeight` without an `IntrinsicSize.Min` Row around it. JVM tests cannot see layout, so the emulator smoke check in Task 6 is part of the gate.
- **States (Q20, Q23):** loading, empty, error and stale states keep today's wording and restyle through phase-1 tokens (skeletons stay; `EmptyState` has no card of its own).
- **Tests:** a test that pins the old look is changed on purpose in the one task named for it. Never weaken or delete a test to make it pass. Guards that stay green and unchanged: `TrackerLogicTest`, `TrackerViewModelTest`, `MascotScreensTest`, `ProSwitchBarTest`, `LiveEverywhereTest`, `LiveUsageScreensTest`; the `TrackerLayoutTest` tests not named below (`leadReasonCountsOnlyWhenPlural`, `smallPhonesAndLargeTextGetLists`, `noTileEverBreaksAWord`, `noListRowEverBreaksAWord`, `previewColumnsHoldTheirWords`); phase 1's `ControlSizesTest`, `DividerTest`, `BadgesAndMenusTest`; once set builder 3 Task 6 is merged, its tests.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back).
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.tracker.TrackerLayoutTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p6-<task>" --console=plain`. Never a plain `gradlew --stop`. At most 3 builders at once across all work (RAM).
- **Commits:** at least one per task, message style `Tracker: log bar with a wide Next and quiet tiles`, a body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** the builder runs its targeted tests plus `app.pokihelp.feature.tracker.*` (owner speed ruling in the set builder ledger). After each merge into `redesign-p6`, the controller runs `.\gradlew.bat testDebugUnitTest assembleDebug` in a separate detached integration worktree, never in the worktree being merged into. Lint only in Task 6.

## Review Focus

- **320 dp × 1.3 and 2× text:** the log bar still shows Move, Switch (or "Swap"), Undo and a Next button with whole labels and air, everything else behind More; nothing is lost. Owned by Task 1 (`logTilesAreWholeWordsInOneRowOfEqualTiles`).
- **Long move names, wide ranges ("212-250%+") and both sides with a KO chance at 320 dp × 1.3:** the calc row never breaks a word or a number; the move takes its own line and range and hits go under it; both KO badges wrap on line 1. Owned by Task 3 (`liveCalcRowsNeverBreakAWordOrANumber`, `aLongLineStacks…`).
- **A log entered while numbers are being worked out (stale), the engine failing, or one side empty:** the dimmed rows keep the "Updating" badge; the error note and "Nothing to compare" keep their words. Owned by Task 3 (guard `everyPieceOfTheOldCalcsIsStillPlaced`), checked on the emulator in Task 6.
- **Singles, Best of 3 and a resumed team preview:** one tile per side (theirs beside yours), "Game 2 · Turn 3" or "Team preview" in the resume heading. Owned by Task 2 (`sidesSitBesideEachOtherOnlyWhenTheyFit`) and Task 4 (`resumeHeadingNamesGameTurnOrPreview`).
- **Pages that look fine in tests but not on a phone:** blank areas, the log bar or Next filling the screen, a tile squashed to a sliver. Owned by Task 6's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Log bar · 2 Board: sides, tiles, Field button · 3 Live calc rows | 1: `TrackerLayout.kt` (lines 27–80: `LOG_*`, `LogAction`, `KEEP`, `LogBarFit`, `logBarFit`), `TrackerLogBar.kt`; `TrackerLayoutTest` lines 85–121 · 2: `TrackerMons.kt` (`MonGrid`, `MonTile`, `TileItem`, `HpMeter`), `TrackerScreen.kt` (`BattleContent` turn row 529–537, `FieldBar` 557–575); new `TrackerBoardTest.kt`, `TrackerBoardPlacedTest.kt`; `TrackerLayoutTest` lines 212–239 · 3: `TrackerMatchups.kt`, new `TrackerCalcRows.kt`; new `TrackerCalcsPlacedTest.kt`; `TrackerLayoutTest` lines 56–60 (the `Screen.cell` helper) and 163–193 |
| B | 4 Turn ideas, End game, resume hero · 5 Set up, team preview, saved game, cleanup | 4: `TrackerCards.kt` (`IdeasCard`, new `ADVISOR_SHORT`), `TrackerScreen.kt` (`ResumeCard` 243–258, `BattleContent` 550–551); new `TrackerCardsTest.kt` · 5: `TrackerScreen.kt` (`SetupContent` … `GameSavedCard`, 268–516), `TrackerLayout.kt` (deletes `tableColumn`, `CELL_GAP`, `CELL_BETWEEN` if unused), `TrackerPreviews.kt`; new `TrackerStagesPlacedTest.kt` |
| C | 6 Full gate and pictures | none |

Merge a wave's branches into `redesign-p6` one at a time (integration suite after each merge) before the next wave. In wave A, the three tasks touch `TrackerLayoutTest.kt` in separate hunks (Task 3: 56–60 and 163–193; Task 1: 85–121; Task 2: 212–239) and only Task 1 touches `TrackerLayout.kt`. In wave B, Task 4's `TrackerScreen.kt` hunks (243–258, 550–551) and Task 5's (268–516) are at least 10 lines apart; merge Task 4 first. If set builder 3 Task 6 merges into `redesign` while phase 6 is under way, merge `redesign` into `redesign-p6` before the next wave starts and apply the "Parallel track" table (the wave that owns the file does it).

## Tests that pin the old look

- `TrackerLayoutTest.logTilesAreWholeWordsInOneRowOfEqualTiles`, `everyLogLabelHasAirInsideTheTileBorder`, `logBarPerWidth`: changed in Task 1 (BT1, Q80: Next leaves the tiles for its own gold button; the tiles get the room beside it).
- `TrackerLayoutTest.theWholeBattleShowsWithoutScrollingAt411`, `allFourAndTwoMatchupsShowAt320WithLargeText`: replaced in Task 2 (BT2, Q81: live calcs may scroll; the turn and both sides must fit).
- `TrackerLayoutTest.matchupCellsNeverBreakAWordOrANumber`, `theKoBadgeKeepsItsIconWhereThereIsRoom`: replaced in Task 3; `theTableHoldsEveryNumberOnSmallPhones`: deleted in Task 3 (BT3, Q82: no cells, no table, one row per pair everywhere).
- No other test pins the tracker look. Checked: `TrackerLogicTest`, `TrackerViewModelTest`, `MascotScreensTest` (`trackerHeader` unchanged), `ProSwitchBarTest`, `noTileEverBreaksAWord`, `noListRowEverBreaksAWord`, `smallPhonesAndLargeTextGetLists` (`battleAsList`, `tileColumns`, `rowFit` unchanged), `previewColumnsHoldTheirWords`.

---

### Task 1: Log bar with a wide Next and quiet tiles (frame 76 bottom bar; BT1, Q80, Q88)

**Files:**
- Modify: `tracker/TrackerLayout.kt` (`LOG_TILE_HEIGHT` 31, `LOG_GAP` 32, `LOG_PAD` 33, `LOG_PAD_NARROW` 34, `LogAction` 41, `KEEP` 48, `LogBarFit` 51, `logBarFit` 65), `tracker/TrackerLogBar.kt` (`LogBar` 59, `LogTile` 110)
- Test: `test/feature/tracker/TrackerLayoutTest.kt` (three tests and the `Screen.logFit` helper changed on purpose)

Today (code): one row of equal raised `PixelSurface` tiles, 48 dp; `logBarFit` picks the most tiles that fit with whole labels, `KEEP` order Move, Switch, Next, Undo, Item, Fainted, Ability, the rest behind More; `order` puts More before Next and Undo. 411 dp shows Move, Switch, Item, More, Next, Undo.

**Interfaces:**
- Produces:
  - `LOG_TILE_HEIGHT = 56.dp`, `LOG_GAP = 2.dp`, `LOG_PAD = 8.dp` (`LOG_PAD_NARROW` 4 and `LOG_PAD_V` 6 unchanged); `internal val NEXT_MIN = 96.dp`.
  - `internal fun nextButtonDp(labelDp: Float): Float` = `maxOf(NEXT_MIN.value, labelDp + 50f)` (20 dp icon + 6 dp gap + 2 × 12 dp padding).
  - `LogAction` unchanged (labels and shorts); `NEXT` is never a tile.
  - `KEEP = listOf(MOVE, SWITCH, UNDO, ITEM, FAINTED, ABILITY)` (tiles only, most needed first).
  - `data class LogBarFit(shown, shortened, style)`: `more = LogAction.entries - shown.toSet() - LogAction.NEXT`; `tiles = shown.size + (1 if more not empty)`; `order: List<LogAction?>` = `shown.filter { it != UNDO }` (enum order) + `null` (More) when `more` is not empty + `UNDO`; `label(a)` as today.
  - `internal fun logBarFit(barPx: Float, gapPx: Float, minTilePx: Float, insetPx: Float, styles: Int, nextPx: Float, labelPx: (String, Int) -> Float): LogBarFit`: the tiles get `barPx - nextPx - gapPx`; then today's search (from all six tiles down to 3, fewest short words, then the bigger size). Floor: `LogBarFit(listOf(MOVE, SWITCH, UNDO), all tile actions, styles - 1)`.

Look (html 76): the bar is a `Column` with a 1 dp `outline` line on top, `surfaceContainerLow` fill, padding 6 dp top, 8 dp sides (4 dp on narrow windows), 12 dp bottom plus the navigation-bar inset (as today). One `Row(Modifier.height(IntrinsicSize.Min))`, gap 2: the tiles in `fit.order`, each `weight(1f).heightIn(min = LOG_TILE_HEIGHT)`, flat (no slab, no shadow; a pressed state from the ripple), a column centred with gap 4: the 24 dp icon (`iconOf(a)`) over the label (`pokiType.label` at `LOG_LABEL_SP[fit.style]`), `onSurface`; a disabled Undo draws `onSurfaceVariant` at 60 % alpha, is not clickable and is spoken "Undo, nothing to undo"; then the Next button: `PixelButton("Next", vm::onNextTurn, Modifier.widthIn(min = nextButtonDp(…).dp).heightIn(min = LOG_TILE_HEIGHT), icon = iconOf(LogAction.NEXT), spokenText = "Next turn")` (Primary, gold). More opens today's `MoreSheet(fit.more, …)`; every sheet is unchanged. The Pro quick-switch bar stays above the page (Q88). On Expanded windows (800 dp) all six tiles show beside Next.

- [ ] **Step 1: Change the three pinned tests and the helper (failing)**

In `Screen` (line 58): `val next = nextButtonDp(pixel("Next", LOG_LABEL_SP[0]))` and `fun logFit() = logBarFit(logBar, LOG_GAP.value, 48f, LOG_TILE_INSET.value, LOG_LABEL_SP.size, next) { t, i -> pixel(t, LOG_LABEL_SP[i]) }`; tile width everywhere = `cellPx(logBar - next - LOG_GAP.value, fit.tiles, LOG_GAP.value)`; add `fun LogBarFit.labels() = order.map { it?.let(::label) ?: MORE }`.
```kotlin
@Test fun logTilesAreWholeWordsInOneRowOfEqualTiles() {
    for (w in 320..1280 step 8) for (s in listOf(1f, 1.15f, 1.3f, 2f)) {
        val screen = Screen(w.toFloat(), s); val fit = screen.logFit()
        val tile = cellPx(screen.logBar - screen.next - LOG_GAP.value, fit.tiles, LOG_GAP.value)
        assertTrue("$w/$s: tile $tile", tile >= 48f)
        fit.order.forEach { a -> val label = a?.let(fit::label) ?: MORE
            assertTrue("$w/$s: \"$label\" in $tile", screen.pixel(label, LOG_LABEL_SP[fit.style]) + LOG_TILE_INSET.value <= tile) }
        assertTrue("$w/$s", fit.shown.containsAll(listOf(LogAction.MOVE, LogAction.SWITCH, LogAction.UNDO)))
        assertFalse(LogAction.NEXT in fit.shown)
        assertEquals(LogAction.entries.toSet(), (fit.shown + fit.more + LogAction.NEXT).toSet()) // nothing is lost
        assertTrue(screen.pixel("Next", LOG_LABEL_SP[0]) + 50f <= screen.next)
    }
}
@Test fun logBarPerWidth() {
    assertEquals(listOf("Move", "Switch", "Item", "More", "Undo"), phone.logFit().labels()) // design 76
    assertEquals(listOf("Move", "Switch", "Item", "Ability", "Fainted", "Undo"), Screen(800f, 1f).logFit().labels()) // tablets keep Ability and Fainted
    for (s in listOf(small, mid)) s.logFit().labels().let { assertEquals("Move", it.first()); assertEquals("Undo", it.last()); assertTrue(MORE in it) }
}
```
`everyLogLabelHasAirInsideTheTileBorder`: same change of tile width (`logBar - next - LOG_GAP.value`), assertion unchanged (`+ 6f <= tile`).
The 411 dp list is the design's (frame 76). If the real-font measurement gives another list there, stop and report it to the controller; do not change the expectation to match.

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.tracker.TrackerLayoutTest"`: compile errors (`nextButtonDp`, the new `logBarFit` parameter).

- [ ] **Step 3: Implement** the constants, `KEEP`, `LogBarFit`, `logBarFit` and the new `LogBar`/`LogTile` (the act/sheet code is unchanged; `act(LogAction.NEXT)` is now only called by the Next button).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.tracker.*`, expect PASS**

- [ ] **Step 5: Commit** — `Tracker: log bar with a wide gold Next and flat tiles` (body: "Changed on purpose: TrackerLayoutTest.logTilesAreWholeWordsInOneRowOfEqualTiles, everyLogLabelHasAirInsideTheTileBorder, logBarPerWidth (BT1, Q80)").

---

### Task 2: Board — Theirs above Yours, two by two, and the Field button (frame 76; BT2, BT4, BT7, Q80, Q81, Q84)

**Files:**
- Modify: `tracker/TrackerMons.kt` (`MonGrid` 166, `MonTile` 201, `TileItem` 325, `HpMeter` 352), `tracker/TrackerScreen.kt` (`BattleContent` turn row 529–537, `FieldBar` 557–575)
- Test: create `test/feature/tracker/TrackerBoardTest.kt`, `test/feature/tracker/TrackerBoardPlacedTest.kt`; `TrackerLayoutTest.kt` (two tests replaced)

Today (code): `MonGrid` lays theirs then yours in `tileColumns` columns with no side labels (list rows on small phones keep "Theirs"/"Yours" eyebrows); each tile: 40 dp sprite, name beside or under it, "Yours · 202/202" / "Theirs · 100%" or Fainted, an 8 dp HP meter, the item (picture, name, guess % and dots, or note) or a skeleton, the status line. The Turn row is "Game N" over "Turn N" beside a 36 dp Field tile.

**Interfaces:**
- Produces:
  - `internal fun sidesBesideEachOther(columns: Int, perSide: Int): Boolean` = `columns >= 2 * perSide`
  - `HpMeter(fraction: Float, height: Dp = METER_HEIGHT)` (tiles pass 10 dp; list rows keep 8).
  - `MonGrid(data, st, width, asList, onOpen)` keeps its signature.

Look (html 76; main padding 4 16 0, gap 6):
- Turn row, `Row(Modifier.height(IntrinsicSize.Min))`, gap 10, centred: "Game N" (`body`, `onSurfaceVariant`, Best of 3 only) over "Turn N" (`cardTitle`, heading); then the Field button weight 1: a raised c4 slab `heightIn(min = 48.dp)`, padding 0 12, gap 12: "Field" (`body`, `onSurfaceVariant`), `fieldSummary(read)` (`body` Medium, weight 1), chevron-down glyph; spoken "Field: $text. Change it" (today's words).
- Sides: `eyebrowNow("THEIRS")` (spoken "Theirs", heading, `onSurfaceVariant`), then their tiles; `eyebrowNow("YOURS")`, then yours. Phones (Doubles): each side a `Row(Modifier.height(IntrinsicSize.Min))` of 2 tiles (gap 8), Theirs above Yours. When `sidesBesideEachOther(columns, positions)` (tablets with 4 columns; Singles on any phone with 2), the two side blocks sit side by side, each with its eyebrow. Empty place: today's card with "Your/Their side is open. Log a Switch.". Small phones and 1.3× text keep today's `MonList` rows (`battleAsList` unchanged, Q82).
- Tile (a tappable slab c4, padding 8 10, gap 6, `weight(1f).fillMaxHeight()` inside the `IntrinsicSize.Min` row): row gap 8: 40 dp `SpriteSlot` in a c4 slab filled with the first type's `tint`, then a column: name (`body` SemiBold, one line when it fits; `breakAfterHyphen` as today when it moves under the sprite) and the HP in `numberDense` Normal: "100%" (theirs) or "202/202" (yours) — no "Theirs · "/"Yours · " prefix (Q84, BT4) — or `FaintedWord()`; the 10 dp HP meter; item row `heightIn(min = 24.dp)`, gap 6: 24 dp item tile (c2, `tileFill`, 1 dp `outline` edge; today's `ItemIcon`) + item name (`body`); theirs with a guess: guess row gap 6: the percent (`numberDense` Normal `onSurfaceVariant`) + `ConfidenceDots(confidenceOf(sure), word = topWord(sure))` (dots only; the word stays spoken), else the note (`caption` `onSurfaceVariant`); the status line (glyph + words) as today; the skeleton while the item is unknown, as today. The whole tile is one button with `monSpoken(…)` (unchanged: it still says "yours"/"theirs").
- The misfit `StatusBadge`s, live calcs (Task 3) and the sheets stay where they are.

- [ ] **Step 1: Write the failing tests**

`TrackerBoardTest`:
```kotlin
@Test fun sidesSitBesideEachOtherOnlyWhenTheyFit() {
    assertFalse(sidesBesideEachOther(columns = 2, perSide = 2)) // phone, Doubles: Theirs above Yours
    assertTrue(sidesBesideEachOther(columns = 4, perSide = 2))  // tablet
    assertTrue(sidesBesideEachOther(columns = 2, perSide = 1))  // Singles
}
```
`TrackerLayoutTest` (Q81): replace `theWholeBattleShowsWithoutScrollingAt411` with
```kotlin
@Test fun theTurnAndBothSidesShowWithoutScrollingAt411() {
    val s = phone
    val eyebrow = type.eyebrow.lineHeight.value
    val tile = 2 * 8f + maxOf(40f, 2 * line) + 6f + 10f + 6f + maxOf(ITEM_ICON.value, line) + 6f + line // sprite row, meter, item, guess
    val total = 48f + Rhythm.block.value + 2 * (eyebrow + 6f + tile) + 6f
    assertTrue("$total in ${room(914f)}", total <= room(914f))
    assertTrue(total <= room(914f) - 48f) // Pro mode's 48 dp switch bar too
}
```
and update `room(height)` (line 215) to the new log bar: `height - 52f - 56f - 24f - (1f + 6f + 56f + 12f)` (literal 56: Task 1's tile height, merged in the same wave). Replace `allFourAndTwoMatchupsShowAt320WithLargeText` with `bothSidesShowAt320WithLargeText`: today's `list` sum (both eyebrows and four rows) plus the turn row fits `room(1867f / 2.625f)` (the `twoRows` calc term goes).

`TrackerBoardPlacedTest` (the phase-2/3 guard style: read `tracker/*.kt`, strip imports, comments and `fun` declaration lines):
```kotlin
@Test fun everyPieceOfTheOldBoardIsStillPlaced() {
    val pieces = listOf(
        "side is open. Log a Switch.", "monSpoken(", "\"yours\"", "\"theirs\"", "FaintedWord(", "HpMeter(", "ItemIcon(", "ConfidenceDots(",
        "topWord(", "StatusLine(", "SkeletonBlock(", "MonList(", "MonSheet(", "FieldSheet(", "fieldSummary(", "Change it", "MISFIT_TEXT",
        "s.gameNumber", "SubHeading(\"Turn", "ProSwitchBar(", "EndGameSheet(", "breakAfterHyphen(",
    ) + (if (shinyMerged) listOf("shiny =") else emptyList())
    assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
}
@Test fun tilesDropTheSidePrefix() = assertFalse(sources.any { "\"Yours · \"" in it || "\"Theirs · \"" in it })
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.tracker.TrackerBoardTest" --tests "app.pokihelp.feature.tracker.TrackerBoardPlacedTest" --tests "app.pokihelp.feature.tracker.TrackerLayoutTest"`

- [ ] **Step 3: Implement** `MonGrid`'s sides, the new `MonTile`/`TileItem`, `HpMeter(height)`, the Turn row and `FieldBar` (min 48, `PixelSurface` without the fixed `tileHeight`).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.tracker.*`, expect PASS**

- [ ] **Step 5: Commit** — `Tracker: Theirs above Yours, tiles two by two, 48 dp Field button` (body: "Changed on purpose: TrackerLayoutTest.theWholeBattleShowsWithoutScrollingAt411 → theTurnAndBothSidesShowWithoutScrollingAt411, allFourAndTwoMatchupsShowAt320WithLargeText → bothSidesShowAt320WithLargeText (BT2, Q81)").

---

### Task 3: Live calcs as full-width rows (frames 76, 77; BT3, Q82, Q83)

**Files:**
- Create: `tracker/TrackerCalcRows.kt` (`LiveCalcRow`, pure helpers)
- Modify: `tracker/TrackerMatchups.kt` (`LiveSection` 98: the table/cell branch; delete `PairSprites`, `outcomeWidth`, `Outcome`, `MatchupCell`, `TableHeader`, `TableRow`, `TABLE_HINT`, `YOU_HIT`/`FOE_HITS` if unused; keep `LiveCard`, `pairSpoken`, `pairForms`, `hpPercents`, `MatchupSheet`)
- Test: `TrackerLayoutTest.kt` (lines 56–60 `Screen.cell`, 163–193 changed on purpose), create `test/feature/tracker/TrackerCalcsPlacedTest.kt`

Today (code): a `SectionCard("Live calcs")` with a hide/show chevron, open by default; error note; no-usage note; status warnings; progress; "Nothing to compare: one side has no Pokémon out."; stale numbers at 45 % alpha with an "Updating" badge (clock, NEUTRAL) on top; on small phones with room a table, else cells in `tileColumns` columns: both sprites, "You first 92%" + dots, "You <move>" with range and outcome (KO badge: green + check for yours, red + warn for theirs; else hits; "charges first" under it), the same for "Foe". A tap opens `MatchupSheet`. `SourceRow` sits under the card.

**Interfaces:**
- Produces:
  - `internal fun firstBadge(theyFirst: Double): Pair<String, StatusTone>`: text `"${r.who} ${r.percent}"` of `firstRead(theyFirst)`; tone "You first" → GOOD, "Foe first" → BAD, "Even" → NEUTRAL. Drawn as `StatusBadge(text, icon, tone)` with `PixelIcons.check` / `PixelIcons.warn` / `PixelIcons.swap`.
  - `internal fun koBadgeText(ko: String, mine: Boolean): String` = `if (mine) ko else "Foe $ko"` (two badges can share line 1, so theirs says whose it is; colours and glyphs as today).
  - `internal fun liveLineStacks(roomDp: Float, labelDp: Float, moveDp: Float, rangeDp: Float, hitsDp: Float, gapDp: Float = 8f): Boolean` = `labelDp + gapDp + moveDp + gapDp + rangeDp + gapDp + hitsDp > roomDp` (`hitsDp` = 54 dp min column).
  - `@Composable internal fun LiveCalcRow(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, last: Boolean, onOpen: () -> Unit)`

Look (html 76/77): the card padding 0 12, header button row `heightIn(min = 40.dp)`: "LIVE CALCS" eyebrow + chevron (today's toggle and words "Hide live calcs"/"Show live calcs"), the same card on every width (the table's title-in-header form goes). Rows, padding 8 0, gap 10, top-aligned, a 1 dp `outlineVariant` line under each except the last, each one button (`onClickLabel` "Open the numbers", `clearAndSetSemantics { contentDescription = pairSpoken(…) }`):
- Sprite column, gap 4: two 32 dp `SpriteSlot`s in c2 slabs, yours over theirs (the forms from `pairForms`).
- Content column, gap 2: line 1 `FlowRow` (gap 4, wraps), `heightIn(min = 28.dp)`: the who-first badge (`firstBadge`), `ConfidenceDots(first.confidence)` when not null, then the KO badges for each side whose `koText(h) != null` (yours: `successContainer`, check, `koText`; theirs: `errorContainer`, warn, `koBadgeText(koText, false)`), pushed to the end when they fit on the line.
- Line 2 "You" / line 3 "Foe" (`body`, gap 8): the side word (`onSurfaceVariant`, 26 dp min) | the move name (`moveName(data, h.moveId)`, weight 1, whole words; "no known hit" when `h == null`) | the range `damageText(h)` (`numberDense`) | `hitsText(h)` (`body` `onSurfaceVariant`, 54 dp min, end-aligned) when that side has no KO badge. When `liveLineStacks(…)` the move takes the line and the range and hits go on the next line, aligned under the move. `CHARGES` ("charges first", `body`, `onSurfaceVariant`) under its line when `h.charges`.
- Kept as they are: the error note, no-usage note, status warnings, progress bar, "Nothing to compare…", stale dimming (0.45 alpha) with the centred "Updating" badge, `MatchupSheet` with every number, `SourceRow` under the card (the credit, Q16/Q17).

- [ ] **Step 1: Change the pinned tests (failing)**

In `Screen` replace `val cell = …` (line 60) with `val calcRoom = card - PAIR_SPRITE.value - 10f` (the calc row's content column at every width, lists and tiles alike).
Replace `matchupCellsNeverBreakAWordOrANumber` and `theKoBadgeKeepsItsIconWhereThereIsRoom`, delete `theTableHoldsEveryNumberOnSmallPhones` (Q82: no table):
```kotlin
@Test fun liveCalcRowsNeverBreakAWordOrANumber() {
    for (s in everyWidth) {
        val at = "${s.width}/${s.scale}"
        val label = maxOf(s.body("You"), s.body("Foe")) + 8f
        for (m in damaging) for (w in m.split(' ')) assertTrue("$w at $at", label + s.body(w) <= s.calcRoom)
        for (r in ranges) assertTrue("$r at $at", label + s.mono(r) + 8f + maxOf(54f, hits.maxOf(s::body)) <= s.calcRoom)
        for (w in firstWords) assertTrue("$w at $at", s.badge(w) <= s.calcRoom)
    }
}
@Test fun everyKoBadgeKeepsItsIcon() {
    for (s in everyWidth) for (b in badges) assertTrue("$b at ${s.width}/${s.scale}", s.badge(koBadgeText(b, mine = false)) <= s.calcRoom)
}
@Test fun aUsualLineHoldsMoveRangeAndHitsAt411() =
    assertFalse(liveLineStacks(phone.calcRoom, phone.body("Foe"), phone.body("Earthquake"), phone.mono("67-80%+"), maxOf(54f, phone.body("2-3 hits"))))
@Test fun aLongLineStacksAt320WithLargeText() =
    assertTrue(liveLineStacks(small.calcRoom, small.body("Foe"), small.body("Behemoth Blade"), small.mono("212-250%+"), maxOf(54f, small.body("5+ hits"))))
@Test fun whoMovesFirstIsABadgeWithGlyphAndWord() {
    assertEquals("You first 100%" to StatusTone.GOOD, firstBadge(0.0))
    assertEquals("Foe first 100%" to StatusTone.BAD, firstBadge(1.0))
    assertEquals("Even 50%" to StatusTone.NEUTRAL, firstBadge(0.5))
    assertEquals("KO 46%", koBadgeText("KO 46%", mine = true)); assertEquals("Foe KO 46%", koBadgeText("KO 46%", mine = false))
}
```
`TrackerCalcsPlacedTest` (guard style as Task 2):
```kotlin
@Test fun everyPieceOfTheOldCalcsIsStillPlaced() {
    val pieces = listOf(
        "ENGINE_ERROR", "NoUsageNote(", "StatusWarnings(", "PixelProgressBar(", "Nothing to compare: one side has no Pokémon out.",
        "\"Updating\"", "0.45f", "MatchupSheet(", "pairSpoken(", "firstRead(", "ConfidenceDots(", "koText(", "hitsText(", "damageText(",
        "CHARGES", "Hide live calcs", "Show live calcs", "SourceRow(", "moveName(", "no known hit", "pairForms(",
    )
    assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
}
@Test fun theTableAndCellsAreGone() = assertFalse(sources.any { "TableRow(" in it || "MatchupCell(" in it })
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.tracker.TrackerLayoutTest" --tests "app.pokihelp.feature.tracker.TrackerCalcsPlacedTest"`

- [ ] **Step 3: Implement** `TrackerCalcRows.kt` and the new `LiveSection` body (rows on every width; `asList` and `width` stay in `LiveCard`'s signature for the caller and may go unused inside — mark with a short comment). Leave `tableColumn`, `CELL_GAP`, `CELL_BETWEEN` in `TrackerLayout.kt` (Task 1 owns that file in this wave; Task 5 deletes them).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.tracker.*`, expect PASS**

- [ ] **Step 5: Commit** — `Tracker: live calcs as full-width rows with who-first and KO badges` (body: "Changed on purpose: TrackerLayoutTest.matchupCellsNeverBreakAWordOrANumber → liveCalcRowsNeverBreakAWordOrANumber, theKoBadgeKeepsItsIconWhereThereIsRoom → everyKoBadgeKeepsItsIcon, theTableHoldsEveryNumberOnSmallPhones deleted (BT3, Q82)").

---

### Task 4: Turn ideas, End game and the resume hero (frames 74, 77; BT5, BT6, Q85, Q86)

**Files:**
- Modify: `tracker/TrackerCards.kt` (`ADVISOR_NOTE` 36 stays, new `ADVISOR_SHORT`; `IdeasCard` 62), `tracker/TrackerScreen.kt` (`ResumeCard` 243–258; `BattleContent` 550–551: `IdeasCard` and "End game" order only)
- Test: create `test/feature/tracker/TrackerCardsTest.kt`

Today (code): `IdeasCard` is a `SectionCard("Turn ideas")` with the whole `ADVISOR_NOTE` as a `HonestyNote` always shown, then Show/Hide ideas, then (open) warnings, updating, failed, empty or the ideas (number + actions in `cardTitle`, `RiskTag`, "One of yours faints first: X%" + dots with word, `ReasonList`). "End game" is a full-width Secondary button after it. `ResumeCard` is a `SectionCard("Battle in progress")` with "team vs …", "Game N · Turn N" / "Team preview" and Resume / End.

**Interfaces:**
- Produces:
  - `const val ADVISOR_SHORT = "Ideas, not a simulator: a one-turn guess with a fixed foe model."`
  - `internal fun resumeHeading(s: TrackerSession): String` = `(if (s.bestOf3) "Game ${s.gameNumber} · " else "") + if (s.stage == TrackerStage.BATTLE) "Turn ${s.game.turns.size}" else "Team preview"` (today's text, now the heading).
  - `internal fun resumeLine(data: GameData, s: TrackerSession): String` = today's "teamName vs A, B, C, D" (blank parts dropped as today).

Look:
- **Turn ideas** (html 77): card padding 0 12 12: header row `heightIn(min = 40.dp)`: "TURN IDEAS" eyebrow (heading) + `PixelIconButton(PixelIcons.info, "How turn ideas work")` at the end; `ADVISOR_SHORT` (`body`, `onSurfaceVariant`); full-width Secondary "Show ideas"/"Hide ideas" (today's icon, `shorter`, spoken words). The info button opens `PixelBottomSheet(title = "How turn ideas work")` with the whole `ADVISOR_NOTE` (`body`) (Q85, BT5). Everything under "Show ideas" is unchanged, except the loss-chance dots keep `showWord = true` (they are the only words for it).
- Under the ideas card, unchanged: full-width Secondary "End game" (not gold), last on the page.
- **Resume hero** (html 74; Q86): `PixelCard(kind = CardKind.Hero, band = MaterialTheme.pokiColors.value)`, padding 12 12 12 18, gap 10: a row: column ("BATTLE IN PROGRESS" `eyebrowNow`, `onSurfaceVariant`; `resumeHeading(s)` in `pokiType.headline`, heading) weight 1 + `BittoImage(BittoPose.Thinking, 48.dp)` (still under reduced motion: it is an image); `resumeLine(…)` (`body`); a row (gap 8) of their known Pokémon (`s.oppPreview.filterNotNull()`), each a 40 dp c4 slab in its first type's `tint` holding a 34 dp sprite (spoken as part of the line above, so `contentDescription = null`; never shiny); then a `Row(Modifier.height(IntrinsicSize.Min))`, gap 8, 4 dp above: Primary "Resume" weight 1, Secondary "End" weight 1 (spoken "End this battle without saving").

- [ ] **Step 1: Write `TrackerCardsTest` (failing)** (`battle(…)`/`preview(…)` are small local builders over `TrackerSession`, reusing `TrackerLogicTest`'s fixtures where they exist)

```kotlin
@Test fun theShortNoteIsTheStartOfTheFullOne() {
    assertEquals("Ideas, not a simulator: a one-turn guess with a fixed foe model.", ADVISOR_SHORT)
    assertTrue(ADVISOR_NOTE.startsWith(ADVISOR_SHORT))
}
@Test fun resumeHeadingNamesGameTurnOrPreview() {
    assertEquals("Turn 3", resumeHeading(battle(turns = 3)))
    assertEquals("Game 2 · Turn 3", resumeHeading(battle(turns = 3, bestOf3 = true, game = 2)))
    assertEquals("Team preview", resumeHeading(preview()))
    assertEquals("Game 2 · Team preview", resumeHeading(preview(bestOf3 = true, game = 2)))
}
@Test fun resumeLineKeepsTeamAndFoes() = assertEquals("Rain Balance vs Sneasler, Rillaboom", resumeLine(data, preview(team = "Rain Balance", foes = listOf("sneasler", null, "rillaboom"))))
@Test fun ideasKeepTheirWords() {
    val src = File("src/main/java/app/pokihelp/feature/tracker/TrackerCards.kt").readText()
    for (p in listOf("How turn ideas work", "ADVISOR_NOTE", "ADVISOR_SHORT", "Show ideas", "Hide ideas", "One of yours faints first", "RiskTag(", "ReasonList(", "No ideas: none of yours is out.", "Turn ideas are unavailable right now.", "UPDATING"))
        assertTrue(p, p in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.tracker.TrackerCardsTest"`

- [ ] **Step 3: Implement** (`ADVISOR_NOTE` keeps its text; `HonestyNote(ADVISOR_NOTE)` leaves the card for the sheet).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.tracker.*` and `app.pokihelp.core.designsystem.mascot.*`, expect PASS**

- [ ] **Step 5: Commit** — `Tracker: resume hero with the turn as heading; turn ideas note behind an info button` (body: "No test changed on purpose").

---

### Task 5: Set up, team preview, saved game and cleanup (Q87; undrawn stages)

**Files:**
- Modify: `tracker/TrackerScreen.kt` (`SetupContent` 268, `OpponentTiles` 310, `OpponentTile` 321, `PreviewContent` 336, `PickHeader` 391, `PickBox` 399, `TheirRow` 413, `SuggestedRow` 431, `StartBar` 454, `EarlierGamesCard` 481, `GameSavedCard` 505), `tracker/TrackerLayout.kt` (delete `tableColumn` 131, `CELL_GAP` 22, `CELL_BETWEEN` 24 when nothing uses them after Task 3), `tracker/TrackerPreviews.kt`
- Test: create `test/feature/tracker/TrackerStagesPlacedTest.kt`

Today (code): Set up has "Your team" (Doubles/Singles, `TeamPickerRow` or "Make a team with at least N Pokémon in Teams first."), "Their team" with Clear, 56 dp opponent tiles, Paste team, the facts note, Best of 3 switch and set name, Start and its reasons; Team preview has earlier games, "Their team" with guesses ("Tap a name for every guess.", Lead column), source row, "Suggested N" with plan, progress, Sample tag, "Use these" and reasons, "Bring and lead" with 32 dp pick boxes, "Set up" back button, the guess sheet with "Open Dex"; the bottom Start bar; "Game N saved" with Next game / End set.

**Interfaces:**
- Consumes: Tasks 1–4 (merged before this task's merge: wave B starts after wave A; Task 4 merges first).
- Produces: no new names; layout only (Q87: "restyle with existing patterns").

Look (existing patterns, no new frames): section headings as `eyebrowNow` captions above `PixelCard`s (padding 6 12), like the board's "THEIRS"/"YOURS"; rows `heightIn(min = 48.dp)` with a 1 dp `outlineVariant` line under each except the last; opponent tiles as 40 dp c4 slabs in their type `tint` inside 56 dp targets (an empty slot: a `surfaceContainerHigh` c4 slab with the plus glyph, spoken as today); the guess rows like the board tiles' guess row (percent + dots, dots only, word spoken); the Start bar like the log bar's container (1 dp `outline` top, `surfaceContainerLow`, padding 6 8 12) with the gold "Start battle" (`disabledReason` kept); "Game N saved" as a Hero `PixelCard` (band `pokiColors.success`) with Next game (Primary) and End set (Secondary). Every text, button, sheet, note and order stays (the guard lists them). Previews: add resume hero (battle and preview), ideas with the info sheet open, stale live calcs, a foe KO row, Singles board, each at 320 dp × 1.3 and 360 dp dark (`Battle320`, `Battle360`, `Battle411` kept).

- [ ] **Step 1: Write `TrackerStagesPlacedTest` (failing on the cleanup assertion)** (guard style as Task 2)

```kotlin
@Test fun everyPieceOfTheOldStagesIsStillPlaced() {
    val pieces = listOf(
        "Battle in progress", "Team preview", "End this battle without saving", "\"Resume\"", "Your team", "Their team",
        "Make a team with at least", "Paste team", "Best of 3", "Start battle", "Tap a name for every guess.", "\"Lead\"", "Use these",
        "Bring and lead", "\"Set up\"", "Open Dex", "GuessTable(", "EarlierGamesCard(", "Next game", "End set", "saved", "SampleTag(",
        "SuggestedRow(", "pickLeadsText(", "BROKEN_LOG", "A saved battle couldn't be read.", "Couldn't read the saved battle.",
        "SETUP_HELP", "PREVIEW_HELP", "BATTLE_HELP", "End game", "TeamPickerRow(", "PasteSheet(", "SpeciesPickerSheet(",
    ) + (if (shinyMerged) listOf(".shiny") else emptyList())
    assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
}
@Test fun noTableHelpersAreLeft() = assertFalse(sources.any { "tableColumn(" in it || "CELL_BETWEEN" in it })
```

- [ ] **Step 2: Run, expect failure** — `--tests "app.pokihelp.feature.tracker.TrackerStagesPlacedTest"`: `noTableHelpersAreLeft` fails until the cleanup.

- [ ] **Step 3: Implement** the restyle and the cleanup (delete `CELL_GAP` only if nothing else reads it).

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.tracker.*`, expect PASS**

- [ ] **Step 5: Commit** — `Tracker: set up, team preview and saved game in the board's patterns` (body: "No test changed on purpose").

---

### Task 6: Full gate and the 05-tracker pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p6`).

- [ ] **Step 1: Run the full gate on `redesign-p6` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (list the added, replaced and the one deleted test); debug APK builds; lint 0 errors and no warning or hint beyond the baseline of 17 warnings and 4 hints (compare `app/build/reports/lint-results-debug.txt`; if other work merged into `redesign` meanwhile, its gate's counts are the baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows only the `TrackerLayoutTest` changes named in "Tests that pin the old look" and new test files. `git diff redesign --stat` lists no file outside `feature/tracker` and its tests. If set builder 3 Task 6 is in `redesign`: own tiles, list rows, the upper calc sprite and the team-preview own sprites pass shiny; theirs and the resume sprites never.

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`. Make sure a team of 6 exists; start a Doubles battle against Sneasler, Rillaboom, Kingambit, Whimsicott and log a few turns.
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — and once at 320 dp × 1.3 (`wm size 840x1867` and density 420, back with `reset`), capture to `<scratchpad>\p6\<state>-<setup>.png` (`adb exec-out screencap -p`):
   - `74-resume`: leave and reopen the tracker during the battle.
   - `76-board`: the live board, top.
   - `77-board-lower`: scrolled to Live calcs, the credit, Turn ideas and End game.
3. Undrawn states, 411 dp light and dark only (and 320 dp × 1.3 for the first three): Set up (empty and filled); Team preview with guesses and Suggested; the Start bar disabled with its reason; stale live calcs ("Updating", log a move and capture at once); a row with a foe KO badge and one with both KO badges; Turn ideas opened, and the "How turn ideas work" sheet; More sheet; Move, Switch and Field sheets; a Mon sheet; the Matchup sheet; End game sheet; "Game 1 saved" in a Best of 3 and the resume card at "Game 2 · Team preview"; Singles board; Pro mode (Settings → Pro mode) with the quick-switch bar; RTL (`adb shell settings put global debug.force_rtl 1`, back with `0`); a tablet-size window (`adb shell wm size 1280x800`, back with `reset`) with the sides side by side and all six tiles beside Next.
4. Reset every setting changed above; end the test battle.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p6` merges into `redesign`, open every picture from Step 3 and look for: a blank area where content should be (the log bar, Next or a tile row that took the whole screen); a control squashed to a thin bar or sliver (log tiles, Next, tiles, the Field button, resume buttons); text cut off or overlapping (move names, ranges, badges, the resume heading); a 48 dp target that drew smaller; the log bar covering the End game button at the end of the scroll. Scroll each stage to its end once at 320 dp × 1.3. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed, what differs from the frames and why (theirs' KO badge says "Foe KO …" so two badges never read the same; small phones and 1.3× keep list rows; Set up and Team preview have no frames and follow the board's patterns), the tests changed on purpose, test and lint counts, the smoke check's findings and fixes, how the set builder overlap was resolved (which merged first), and the pictures. Do not claim a setup was checked if its picture was not taken.
