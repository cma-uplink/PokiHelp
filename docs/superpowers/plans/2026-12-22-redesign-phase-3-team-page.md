# Wardeko redesign, phase 3: the Team page — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Team page takes the design of folder `02-team-page`: a one-row member strip that shrinks on scroll, six tabs in one row, the grade as the Summary's hero, grouped threats, two-column Defense cells, Offense step bars, the Speed and Damage reflow and the member editor's collapsing header. Nothing the page shows today is dropped.

**Architecture:**
- Everything lives in `feature/teams/page/*` and `feature/teams/brainui/*`, plus one small shared change in `feature/teams/TeamSheets.kt` (see "Shared files").
- Task 1 adds the small pieces every tab needs (Against value and source, hero band colour, the shrink rule, an inline expander) and moves the Against control from the page into each tab. Then the strip, each tab and the editor are separate tasks with no shared files, so they run in parallel.
- Phase 1 (being built now) supplies the look of every shared piece. This plan only uses its names (list under "Consumes from phase 1"); it does not restyle shared components.

**Tech Stack:** Kotlin, Jetpack Compose with the app's own pixel design system, JUnit4 unit tests on the JVM, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This phase covers frames `02-team-page` 31–41, conflicts TP1–TP19 and questions Q37–Q49, plus Q17, Q22, Q23, Q24. The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Team page", `html/02-team-page/*.html`, `png/02-team-page/*.png`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied below.

**Paths:** `page/` = `app/src/main/java/app/pokihelp/feature/teams/page/`; `brainui/` = `app/src/main/java/app/pokihelp/feature/teams/brainui/`; `test/page/` = `app/src/test/java/app/pokihelp/feature/teams/page/`; `test/brainui/` = `app/src/test/java/app/pokihelp/feature/teams/brainui/`.

## Shared files

Phases 2, 3 and 4 are built at the same time in separate worktrees. This phase touches one file outside `page/`, `brainui/` and their tests:

- `app/src/main/java/app/pokihelp/feature/teams/TeamSheets.kt` (Task 8 only). Add one parameter, default off, so no other caller changes:
  - `private fun PickerFrame(…, stacked: Boolean = false, value: …)`: when `stacked`, the label sits above the value (label in `pokiType.caption`, `onSurfaceVariant`; under it a row of `leading` and `value`); the chevron stays at the right, vertically centred; min height stays `Dense.rowMin`. When `false`, today's one-row layout is unchanged.
  - `ItemField(…, stacked: Boolean = false)` and `NatureField(…, stacked: Boolean = false)` pass it through. `PickerField` is not changed.
  - `ChromeCaseTest` reads this file: add no `.uppercase()`.

Not touched: `ui/PokiHelpAppUi.kt`, `core/designsystem/*`, `feature/calc/*`, `feature/home/*`, `feature/teams/TeamEditorScreen.kt` (the editor already passes its live source through `mostUsed`; it stays passive), `feature/teams/history/*`, `feature/pro/ProUi.kt` (only used).

## Consumes from phase 1

Use these as phase 1 defines them (its plan, Tasks 1–10): `StatusBadge(text, icon, tone, modifier)` (was `StatusTag`); `GuessTag()`; `SourceLine(label, source, url, …, format = LocalFormatName.current)` and `DataSourceLine`, which draw the live credit as the linked two-line block when the source starts with `"$BATTLE_DATA_CREDIT · updated "`; `AppIcon(meaning, contentDescription, modifier, size)` and `AppIconSize.header` (32 dp); `PixelCard(…, kind, band, chevron = false)` (Hero: c8, 5 dp band); `CardHeader(title, modifier, actions)` (40 dp); `PixelDivider()` (was `DashedDivider`); `ActionSheet`/`SheetAction` in `core/designsystem/components`; `MoveRow` (48 dp table row) and `MoveListHeader()`; `PixelIconButton(…, boxed = false)`; `PixelTabRow(tabs, selected, onSelect, modifier, scrollable)`; `PixelButtonSize.Compact`; `pokiType.numberMid`; `pokiColors.value`, `pokiColors.track`; `PokiMotion.tabFadeMs` (150); `Motion.glideMs` (200); `MaterialTheme.scales.ko`. If a name differs once phase 1 is merged, use phase 1's name; do not add a second one.

## Global Constraints

- **Branch:** each task runs on its own branch off `redesign` after phase 1 is merged (one git worktree per parallel task) and is merged back in wave order. No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Never drop information.** Left to do stays (Q39); Damage keeps both attack lists, the speed sentence, setters, assumed notes, Open calc, the damage note and Undo changes (Q47); Speed keeps the member stat cards (Q45); Threats keeps a Handled group with answer counts and the only-answer and assumed lines (Q43); Defense keeps the ability note and the Open rule (Q42); Offense keeps the Guess row (Q44); the editor keeps Stat Points, the Level card and Slot tips after Moves (Q49).
- **Guards stay green and unchanged:** `TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced`, `TeamPageLogicTest.everythingTheOldEditorHeldIsInAMenu`, `LiveEverywhereTest`, `LiveThreatsTest`, `TeamPartsTest`, `MostUsedTest`, `SummaryPartTest`, `DefensePartTest`, `EditorBrainLogicTest.gradeViewForFullAndPartialTeams`. Keep every string the first guard looks for in `page/` (`HitPips(`, `Attacks(`, `StatGrid(`, `SlotTipsCard(`, `GradeCard(`, `Fixes(`, `SuggestPokemonButton(`, `UndoButton(`, …).
- **Live data:** names source and date; the credit stays verbatim, `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/` (phase 1's `SourceLine` draws it). Smogon only as a whole fallback: where the live credit sits, the fallback shows the Smogon line, and sample numbers the Sample tag (Q17). Pickers read "Top 20" (Q17); `foesLabel` stays as it is (tests and Home use it).
- **The editor stays passive:** no fetch, no `rememberBestUsage(…, fetch = …)` in `TeamEditorScreen.kt` (`LiveEverywhereTest`).
- **Guesses are labelled:** `GuessTag` or the word "Guess"; dashes mean a guess only.
- **Gold** only for the current selection or the one main action. **Status** always glyph + word (the strip's to-do mark is the one exception, Q38: the word is in TalkBack, the count in the grade).
- **Touch and text:** targets ≥ 48 dp; every height from the design is a minimum (`heightIn(min = …)`), never fixed (Q22). Works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Pro mode (sizes from `LocalDenseTokens`).
- **States without frames (Q23):** loading skeletons, the failed-tab card, "Updating…", save failed and empty states keep their logic and take the new tokens only.
- **Singles (Q24):** same layouts; Doubles-only parts stay hidden as today (Helping Hand, partner jobs); the credit's second line says "Singles" through `LocalFormatName`.
- **Wide screens (Q8):** layouts stay usable; the strip is capped at 560 dp wide and centred; Defense takes up to 4 columns.
- **Line endings:** files are CRLF. A scripted edit reads with `newline=''` and writes CRLF back.
- **Comments:** keep existing comments unless the code they describe changes.
- **Gradle** (PowerShell, worktree root): one class `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.page.PagePiecesTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p3-<task>" --console=plain`. At most 3 builders at once. Never a plain `gradlew --stop`.
- **Commits:** at least one per task, style `Team page: one-row strip that shrinks on scroll`, body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch.

## Review Focus

- **A short tab (empty team, Damage with no foe):** the strip must not flicker between full and shrunk when shrinking would end the scroll. Owned by Task 1 (`compactHeader` test `noShrinkWhenThePageCannotScrollPastIt`); used by Tasks 2 and 8.
- **Drag in RTL:** dragging a member towards the start of the row in RTL moves it to a lower slot number on screen order, not the reverse. Owned by Task 2 (`aMemberDropsOnTheColumnUnderIt`, RTL lines).
- **Foes = a tournament, saved or pasted team:** Against shows the team's name, no credit line is drawn, and the Summary still says what it was checked against. Owned by Task 1 (`aTeamHasNoSourceLine`) and Task 3 (`summaryNamesWhatItCheckedAgainst`).
- **Smogon fallback or Sample:** the credit spot shows the Smogon line or the Sample tag, never nothing. Owned by Task 1 (`smogonAndSampleFillTheCreditSpot`) and Task 8 (`theEditorNamesSmogonOrSample`).
- **A move break that names no single move:** a duplicate move's break goes under its second copy; a break naming no move is listed after the moves, never lost. Owned by Task 8 (`breaksSitUnderTheirMove`).

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Needs |
|---|---|---|
| A | 1 Page pieces and Against in each tab | phase 1 merged into `redesign` |
| B1 | 2 Strip, tabs, header · 3 Summary · 8 Member editor | 1 |
| B2 | 4 Threats · 5 Defense and Offense · 6 Speed | 1 (B1 merged first, to keep 3 builders) |
| B3 | 7 Damage | 1 |
| C | 9 Full gate and pictures | everything |

No two tasks in a wave share a file. Merge a wave's branches one at a time into `redesign`, running the whole unit-test suite after each merge.

## Tests changed on purpose (each in exactly one task)

| Test | Task | Why |
|---|---|---|
| `TeamPageLogicTest.tabsAreTwoRowsOfThreeOnPhonesAndOneRowOnWideScreens` → `theTabsAreOneRowInTabOrder` | 2 | TP1: one row of six |
| `TeamPageLogicTest.aCardDropsOnTheCellUnderIt` → `aMemberDropsOnTheColumnUnderIt` | 2 | TP3, Q37: six columns |
| `TeamPageLogicTest.theStripMarksUnfinishedPokemonAndTabsStayBelowIt` → deleted with `stripShown` | 2 | TP1: strip and tabs are one pinned header; the shrink rule is tested in Task 1 |
| `TeamPageLogicTest.cardNamesStepDownToFontSizeOneAndNoFurther` → deleted with `nameScales`, replaced by `namesShowOnlyWhenTheLongestFits` | 2 | 360 dp and 1.3× frames: sprites only, no shrinking names |
| `TypeTilesTest.threeTilesARowOnPhonesTwoWhenSmallWithLargeText` → `defenseCellsTwoARowOnPhones` | 5 | TP8: two columns of 48 dp cells |

`DefensePartTest.openTypesComeFirstAndTheRestKeepsTypeOrder` stays unchanged: Q41 took (b), cells keep type order.

---

### Task 1: Page pieces, and the Against control inside each tab

**Files:**
- Create: `page/PagePieces.kt`, `test/page/PagePiecesTest.kt`
- Modify: `page/FoesControl.kt`, `page/TeamPage.kt` (`OpenTab` only), `page/ThreatsTab.kt`, `page/SpeedTab.kt`, `page/DamageTab.kt` (signature and one call each), `brainui/EditorBrainParts.kt` (`ExpandHeader`)

**Interfaces:**
- Produces:
  - `internal fun foesShort(foes: Foes): String` — `"Top ${ids.size}"` for `Foes.Top`, the team's name for `Foes.Team`.
  - `internal data class SourceParts(val label: String, val source: String, val url: String?)` and `internal fun foesSource(foes: Foes): SourceParts?` — live top list (`updated != null`): `SourceParts(BATTLE_DATA_NAME, sourceLabel(live = true, updated = dateText(updated)), BATTLE_DATA_SITE)`; Smogon (`label != null && usage != null`): `SourceParts(label, usageSourceText(label, usage), null)`; sample (`label == null`): `SourceParts(SAMPLE_LABEL, SAMPLE_LABEL, null)`; a label without usage: `SourceParts(label, label, null)`; `Foes.Team`: null.
  - `@Composable internal fun FoesSource(foes: Foes, modifier: Modifier = Modifier)` — `SourceLine(p.label, p.source, p.url, modifier)` for `foesSource(foes)`, nothing for null (`SourceLine` turns the Sample label into the Sample tag).
  - `internal fun toneBand(tone: StatusTone): KoBand?` — GOOD → `SURVIVES`, WARN → `TWO_HKO`, BAD → `OHKO`, NEUTRAL → null; and `@Composable internal fun bandFor(tone: StatusTone): Color` = that band's `MaterialTheme.scales.ko.getValue(it).band`, else `colorScheme.outlineVariant`. (Frames: grade B → 2HKO band, "No answer" headline → OHKO band, "Wins" → Safe band.)
  - `internal fun compactHeader(scroll: Int, maxScroll: Int, wasCompact: Boolean, startPx: Int, savedPx: Int): Boolean` — compact stays until the page is back at the top (`scroll > 0`); a full header turns compact only when `scroll >= startPx` and `maxScroll >= startPx + savedPx` (`savedPx`: how much shorter the compact header is), so shrinking can never end the scroll and bounce back.
  - `ExpandHeader(title, summary, open, inline: Boolean = false, onToggle)` — `inline = true`: one row of the title in `pokiType.cardTitle`, then `summary` in `body` `onSurfaceVariant` taking the rest, then the chevron (frame 38 "Conditions  Rain ⌃"); `false` keeps today's look (Slot tips uses it).
  - `ThreatsTab(part, updating, against: @Composable () -> Unit, onOpen)`, `SpeedTab(…, against: @Composable () -> Unit, onEdit)`, `DamageTab(…, against: @Composable () -> Unit)`: each draws `against()` first for now; Tasks 4, 6 and 7 move it to its place.
- `FoesControl` draws `PickerField("Against", foesShort(foes), …)` then `FoesSource(foes)`; its sheets do not change. `OpenTab` no longer draws `FoesControl` above the tab; it passes `{ FoesControl(data, foes, metaTeams, choices) }` as `against` (nothing when `data` is null).

- [ ] **Step 1: Write `PagePiecesTest` (failing)**

```kotlin
private val ids = listOf("garchomp", "incineroar")
private val smogon = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).doubles!!
@Test fun againstReadsTopNOrTheTeamsName() {
    assertEquals("Top 2", foesShort(Foes.Top(ids, BATTLE_DATA_NAME, null, updated = "2026-12-22")))
    assertEquals("Top 2", foesShort(Foes.Top(ids, "Smogon", smogon)))
    assertEquals("Rain Balance", foesShort(Foes.Team("Rain Balance", emptyList())))
}
@Test fun liveFoesCarryTheCreditAndTheLink() = assertEquals(
    SourceParts("Pokémon Champions Battle Data", "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026", "https://championsbattledata.com/"),
    foesSource(Foes.Top(ids, BATTLE_DATA_NAME, null, updated = "2026-12-22")))
@Test fun smogonAndSampleFillTheCreditSpot() {
    assertEquals(SourceParts("Smogon", usageSourceText("Smogon", smogon), null), foesSource(Foes.Top(ids, "Smogon", smogon)))
    assertEquals(SourceParts("Sample", "Sample", null), foesSource(Foes.Top(ids)))
}
@Test fun aTeamHasNoSourceLine() = assertNull(foesSource(Foes.Team("Rain Balance", emptyList())))
@Test fun bandsFollowTheTone() {
    assertEquals(KoBand.SURVIVES, toneBand(StatusTone.GOOD)); assertEquals(KoBand.TWO_HKO, toneBand(StatusTone.WARN))
    assertEquals(KoBand.OHKO, toneBand(StatusTone.BAD)); assertNull(toneBand(StatusTone.NEUTRAL))
}
@Test fun theHeaderShrinksOnScrollAndGrowsAtTheTop() {
    assertFalse(compactHeader(scroll = 0, maxScroll = 2000, wasCompact = false, startPx = 24, savedPx = 100))
    assertTrue(compactHeader(30, 2000, false, 24, 100))
    assertTrue(compactHeader(10, 2000, true, 24, 100)) // stays shrunk until the top
    assertFalse(compactHeader(0, 2000, true, 24, 100))
}
@Test fun noShrinkWhenThePageCannotScrollPastIt() = assertFalse(compactHeader(30, 110, false, 24, 100))
```

- [ ] **Step 2: Run it, expect compile failures** — `--tests "app.pokihelp.feature.teams.page.PagePiecesTest"`.
- [ ] **Step 3: Implement the Interfaces above.** `foesLabel`, `topSetNote` and the `FoesControl` sheets stay as they are.
- [ ] **Step 4: Run `PagePiecesTest`, `LiveThreatsTest`, `TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Against reads Top 20 with its source line, inside each tab`.

---

### Task 2: One-row strip that shrinks, six tabs in one row, pinned header (frames 31, 32, 31 at 360 dp and 1.3×)

**Files:**
- Modify: `page/TeamCards.kt` (the 3×2 grid, `SlotCard`, `cardNameStyle`, `nameScales`, `stripShown`, `COLUMNS` go; `TeamStrip` is rebuilt), `page/TeamTabs.kt`, `page/TeamPage.kt` (layout and `TeamBar`)
- Test: `test/page/TeamPageLogicTest.kt`

**Interfaces:**
- Consumes: `compactHeader` (Task 1).
- Produces:
  - `internal fun dropTarget(index: Int, dx: Float, cellW: Float, rtl: Boolean = false): Int` — `(index + round(dx / cellW) * (if (rtl) -1 else 1)).coerceIn(0, TEAM_SIZE - 1)`.
  - `internal fun stripShowsNames(widestNamePx: Float, cellPx: Float, gapPx: Float): Boolean` = `widestNamePx <= cellPx + gapPx`.
  - `internal fun teamTabLabels(): List<String>` = `TeamTab.entries.map { it.label }`.
  - `@Composable internal fun TeamStrip(slots: List<SlotView>, rules: Rules, megaTypes: Map<String, List<String>>, compact: Boolean, onOpen: (Int) -> Unit, onSwap: (Int, Int) -> Unit, modifier: Modifier = Modifier)`.
  - `@Composable internal fun TeamTabs(open: TeamTab, onOpen: (TeamTab) -> Unit, modifier: Modifier = Modifier)` = `PixelTabRow(teamTabLabels(), open.ordinal, { onOpen(TeamTab.entries[it]) }, modifier, scrollable = true)` (it fits six equal tabs when they fit and scrolls otherwise, frames 31 vs 360 dp/1.3×).
- Keeps: `isUnfinished`, `cardWords`, `withSlotsSwapped`, `followed`.

Look (html 31/32): strip row padding 4 dp top, 16 dp sides, 4 dp bottom (8 dp when compact), gap 6 dp, six equal cells, `colorScheme.background`, capped at 560 dp and centred. Cell: a column, centred, gap 4 dp, min height 48 dp, whole cell is the tap target. Sprite: `SpriteSlot` 48 dp (compact 40 dp). Item badge (full only): `ItemTile(id, megaTypes, size = 20.dp)` at the sprite's bottom-end, offset 5 dp out and 3 dp down. To-do mark (both states): 18 dp c2 box, `warningContainer` fill, 1 dp `outline` border, `PixelIcons.warn` in `onWarningContainer`, at the sprite's top-start, offset 4 dp out (mirrors in RTL). Name (full only, when `stripShowsNames` for the widest of the six at the cell width): `pokiType.caption`, weight 500, letter spacing −0.03 em, one line, no ellipsis; otherwise no names at all (360 dp, 1.3×). Empty slot: `PixelIcons.plus` on a 48 dp (40) raised tile, name "Add" when names show. TalkBack: `cardWords` as today, click label "Edit"/"Pick a Pokémon", custom actions "Move to slot N" kept. Hold and drag moves the sprite along the row (`detectDragGesturesAfterLongPress`, horizontal offset only, haptic on start), drops with `dropTarget(i, dx, cellWidth + gap, rtl)`.

Page layout (`TeamPage`): `TeamBar` (back, title, Undo, More; Back and More with `boxed = false`), the save-failed note, then the pinned header (strip, then `TeamTabs`), then the scrolling tab content. `compact = compactHeader(scroll.value, scroll.maxValue, compact, 24.dp, fullHeight − compactHeight)` (measure both heights with `onSizeChanged`); the height change animates with `animateContentSize(tween(Motion.glideMs))`, snaps under reduced motion. A tab change scrolls the content to the top. The open tab fades in over `PokiMotion.tabFadeMs` (`Crossfade` keyed on `tab`, no animation under reduced motion); keep `speedSwitches` hoisted above the `Crossfade` so a visit to another tab keeps them.

- [ ] **Step 1: Change the pinned tests in `TeamPageLogicTest`**

```kotlin
@Test fun theTabsAreOneRowInTabOrder() =
    assertEquals(listOf("Summary", "Defense", "Offense", "Threats", "Speed", "Damage"), teamTabLabels())
@Test fun aMemberDropsOnTheColumnUnderIt() {
    assertEquals(0, dropTarget(0, 20f, 60f))   // hardly moved
    assertEquals(1, dropTarget(0, 31f, 60f))
    assertEquals(3, dropTarget(0, 200f, 60f))
    assertEquals(3, dropTarget(5, -130f, 60f))
    assertEquals(0, dropTarget(0, -50f, 60f))  // past the edge: the nearest
    assertEquals(5, dropTarget(0, 900f, 60f))
    assertEquals(1, dropTarget(2, 60f, 60f, rtl = true)) // right is towards slot 1 in RTL
    assertEquals(4, dropTarget(2, -120f, 60f, rtl = true))
}
@Test fun namesShowOnlyWhenTheLongestFits() {
    assertTrue(stripShowsNames(widestNamePx = 57f, cellPx = 55f, gapPx = 6f))   // 411 dp
    assertFalse(stripShowsNames(57f, 49f, 6f))                                  // 360 dp
    assertFalse(stripShowsNames(75f, 55f, 6f))                                  // 1.3x
}
```
Delete `tabsAreTwoRowsOfThreeOnPhonesAndOneRowOnWideScreens`, `aCardDropsOnTheCellUnderIt`, `theStripMarksUnfinishedPokemonAndTabsStayBelowIt`, `cardNamesStepDownToFontSizeOneAndNoFurther`. The two guards stay byte for byte.

- [ ] **Step 2: Run `TeamPageLogicTest`, expect compile failures.**
- [ ] **Step 3: Implement the strip, the tabs and the page layout.** Update the previews in `TeamPage.kt` to the new header.
- [ ] **Step 4: Run `TeamPageLogicTest` (both guards included), expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: one-row strip that shrinks on scroll, six tabs in one row` (body: the four tests above).

---

### Task 3: Summary: grade hero first, checks, credit, jobs, Left to do, Score details (frames 31, 32)

**Files:**
- Modify: `page/SummaryTab.kt`, `brainui/EditorBrainOverview.kt`, `brainui/EditorBrainLogic.kt`
- Test: `test/brainui/EditorBrainLogicTest.kt` (add only), `test/page/SummaryLayoutTest.kt` (create)

**Interfaces:**
- Consumes: `bandFor`, `foesShort`, `FoesSource`, `ExpandHeader(inline)` (Task 1); `teamNames`, `teamLabel` (existing).
- Produces:
  - `fun gradeTitle(view: GradeView): Pair<String, String?>` — a graded view's `"Grade B · 72 of 100"` → `"72 of 100" to "Grade B"`; any other headline → `headline to null`.
  - `fun gradedAgainstLine(sample: Boolean, teams: Int): String` — `"Tournament: graded against 12 tournament teams"`, or `"Sample: graded against sample teams"`. `gradedAgainst` stays.
  - `GradeCard(score, left, pending, bigWeakness = false, settled = true, teams: List<Pair<String, String>> = emptyList())` — `teams`: each tournament team's name and its Pokémon in words.
  - `@Composable fun ScoreDetailsCard(score: TeamScore)` (today's private `ScoreDetails` in its own flat card, `ExpandHeader("Score details", null, open, inline = true)`).
  - `internal fun headlineIcon(tab: TeamTab): IconMeaning` — DEFENSE → `Counters`, OFFENSE → `TypeChart`, else `Meta` (the design's shield, type grid and bars).

Order (Q40: the grade first; with `EDITOR_BRAIN_READY` off the checks come first): "Updating…" → `GradeCard` → checks card → what it was checked against → jobs card → Left to do card (Q39) → Score details card (only with a score).

- **Grade card** (`PixelCard(kind = Hero, band = bandFor(gradeView(score).tone))`, padding 12/12/4/18, gap 8): row of the 56 dp grade box (c4, tone container fill, 1 dp `outline`, letter in `pokiType.display`; "4/6" in `numberDense` for a partial team), a column of `gradeTitle().first` in `pokiType.headline` and `.second` in `body` `onSurfaceVariant`, and the mascot at the end (keep today's `rememberMascotState`/`MascotRow` cue logic). Then the Strongest/Weakest lines (`ReasonList` of `partHighlights` + `weakestWhy`), then "Not final: 8 things are left to do." in `body` weight 500, then a 1 dp `outlineVariant` line, then the teams row: `gradedAgainstLine(sample, LocalMetaSource.current.teams)` (with `SampleTag` when sample), min 48 dp; when `teams` is not empty it is an `ExpandHeader(inline = true)` whose open state lists each team (name in `cardTitle`, Pokémon in `body` `onSurfaceVariant`), else plain text. Loading and unavailable keep `BrainLoading`/`BrainUnavailable` in the card's place (Q40). `GradeBlock` and `GradeSquare` stay for Best 6.
- **Checks card** (flat, padding 0 12): three rows, min 60 dp, padding 8 0, gap 10, `PixelDivider` between: `AppIcon(headlineIcon(tab), null, size = AppIconSize.header)`, a column of the tab name (`body` 600) and the sentence (`body` `onSurfaceVariant`), `StatusBadge(word, toneIcon, tone)`, `PixelIcons.chevronRight`. Row tap opens the tab as today. `Headline.source` is no longer drawn in the row.
- **Checked against** (only when `analysis.threats != null`): `body` `onSurfaceVariant` "Against ${foesShort(foes)}", then `FoesSource(foes)` (live credit, Smogon line, Sample tag, or nothing for a team).
- **Jobs card** (flat, padding 6 12): title "What your team brings" in `cardTitle` (heading, min 32 dp). Each job a row, min 48 dp, padding 6 0, line between: a column of the job (`body` 600), its `who` lines (muted "how: " + names) and note; at the right the status as glyph + word in `body` coloured by tone (Done `success` + check; Partly `warning` + minus; Missing `error` or `onSurfaceVariant` + minus/warn as `jobTone` says; Not yet `onSurfaceVariant`). "Find fixes" stays under a job that has fixes; `Fixes(…)` stays.
- **Left to do card**: the same frame as Jobs; title "Left to do" with the count (`numberDense`) or `StatusBadge("Ready", check, GOOD)` at the right; `BrainMessage`, broken-rule rows, per-slot rows and `SuggestPokemonButton` as today, with `PixelDivider`.

- [ ] **Step 1: Write the failing tests**

`EditorBrainLogicTest` (add):
```kotlin
@Test fun theGradeTitleSplitsScoreAndLetter() {
    assertEquals("68 of 100" to "Grade B", gradeTitle(gradeView(TeamScore(68.4, emptyList(), Grade.B, 6))))
    val partial = gradeView(TeamScore(40.0, emptyList(), null, 4))
    assertEquals(partial.headline to null, gradeTitle(partial))
}
@Test fun theTeamsLineNamesItsSource() {
    assertEquals("Tournament: graded against 12 tournament teams", gradedAgainstLine(false, 12))
    assertEquals("Sample: graded against sample teams", gradedAgainstLine(true, 12))
}
```
`SummaryLayoutTest` (create):
```kotlin
@Test fun eachCheckHasItsOwnIcon() = assertEquals(listOf(IconMeaning.Counters, IconMeaning.TypeChart, IconMeaning.Meta),
    listOf(TeamTab.DEFENSE, TeamTab.OFFENSE, TeamTab.THREATS).map(::headlineIcon))
@Test fun summaryNamesWhatItCheckedAgainst() {
    assertEquals("Top 20", foesShort(Foes.Top(List(20) { "garchomp" })))
    assertEquals("Rain Balance", foesShort(Foes.Team("Rain Balance", emptyList())))
}
/** Q39 and Q40: Left to do stays, the grade leads, Score details is last. Source order of the calls in SummaryTab. */
@Test fun theSummaryKeepsEveryCardInTheDesignOrder() {
    val src = File("src/main/java/app/pokihelp/feature/teams/page/SummaryTab.kt").readText()
    val at = listOf("GradeCard(", "headlines(analysis)", "FoesSource(", "JobsCard(", "TodoCard(", "ScoreDetailsCard(").map { src.indexOf(it) }
    assertTrue(at.toString(), at.all { it >= 0 } && at == at.sorted())
}
```

- [ ] **Step 2: Run both classes, expect compile failures.**
- [ ] **Step 3: Implement.** `SummaryTab` stays the first function in its file (the order test reads the first occurrence of each call). In `SummaryTab` build `teams` from `analysis.input.brain?.context?.metaTeams` as `teamLabel(name) to teamNames(data, slots)` (empty without `data`).
- [ ] **Step 4: Run both classes plus `TeamPageLogicTest`, `SummaryPartTest`, `LiveThreatsTest`, `MascotScreensTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: the grade leads the Summary; Left to do and Score details kept`.

---

### Task 4: Threats: headline hero, Against, groups by answers (frames 34, 35)

**Files:**
- Modify: `page/ThreatsTab.kt`, `page/ThreatsPart.kt`
- Test: `test/page/ThreatGroupsTest.kt` (create)

**Interfaces:**
- Consumes: `against` slot, `bandFor` (Task 1).
- Produces: `internal fun threatGroups(rows: List<ThreatRow>): List<Pair<ThreatLevel, List<ThreatRow>>>` — No answer, One answer, Handled, in that order, rows in their given order, empty groups left out.

Order: headline hero → `against()` → one card per group (Q46: Against sits right under the tab's headline).
- **Headline hero** (`PixelCard(kind = Hero, band = bandFor(threatsHeadline(part, false).tone))`, padding 10/12/10/18, gap 2): `threatHeadline(part)` in `cardTitle` (heading) with `UpdatingText`, then `onlyAnswer(part)` in `body`, each `part.assumed` line in `body` `onSurfaceVariant`, then `ANSWER_RULE` in `body` `onSurfaceVariant` (Q43: the lines sit under the headline).
- **Group card** (flat, padding 4 12): header min 40 dp, gap 8: `StatusBadge(level.label, icon, tone)` (No answer: warn, BAD; One answer: shield, WARN; Handled: check, GOOD) and "N Pokémon" in `body` `onSurfaceVariant`.
- **Row** (padding 8 0, gap 10, top-aligned, line between rows): 40 dp `SpriteSlot`; a column: name row (name `body` 600, weight 1; Handled rows add "N answers" in `body` `onSurfaceVariant`; `chevronRight`), then the two `HitLine`s ("You"/"Foe" in a 26 dp muted column; text weight 1; range in `numberDense` at the right), then the needs line and the turn-1 line in `body` `onSurfaceVariant`. The row's tap and `threatSpoken` stay as they are.
- Empty states keep their words in a flat card; `against()` still shows when the team has Pokémon but there is nobody to check against.

- [ ] **Step 1: Write `ThreatGroupsTest` (failing)**: build rows with a copy of `PairDuelTest`'s private `row(answers, …)` helper; `threatGroups` of rows with answers `[0, 1, 0, 3, 1]` → levels `[DANGER, WATCH, HANDLED]` with sizes `[2, 2, 1]` and each group's rows in input order; all handled → one group; no rows → empty list.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `ThreatGroupsTest`, `PairDuelTest`, `TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: threats grouped by answers under one headline; Handled kept`.

---

### Task 5: Defense cells in two columns; Offense step bars (frames 36, 37)

**Files:**
- Modify: `page/DefenseTab.kt`, `page/OffenseTab.kt`, `page/TypeTiles.kt` (`TileGrid`, `TypeTile`, `tileColumns`, `TileSection` and their constants go; `TypeSheet`, `MemberRow`, `Muted` stay)
- Test: `test/page/TypeTilesTest.kt`

**Interfaces:**
- Produces:
  - `internal fun defenseColumns(width: Float, need: Float, gap: Float): Int` = `listOf(4, 3, 2).firstOrNull { (width - gap * (it - 1)) / it >= need } ?: 1`; `need` is measured: 16 dp padding + 24 dp type symbol + 3 gaps of 6 dp + the widest type name (`body` 500) + the three counts (`numberDense`, each 12 dp glyph + 3 dp + two digits).
  - `internal enum class Step { Hit, Guess, None }` and `internal fun hitSteps(tile: OffenseTile): List<Step>` — always `TEAM_SIZE` long (Q44): `hard − guesses` Hit, then `guesses` Guess, then None.

Defense (html 36): heading row "Open to" (`cardTitle`) with the legend at the right (`caption` `onSurfaceVariant`, gap 16: warn "Weak", half "Neutral", shield "Resists"); a grid of `defenseColumns` columns, gap 6 dp; then "Other types" (top margin 8 dp) and its grid. With nothing open: one heading "No shared weak spot" and all 18. Cell: row, min height 48 dp, padding 0 8, gap 6, c4, fill = the type's `tint` (`LocalPokiTypeColors`), 1 dp border `error` when open else `outlineVariant`, not raised: `TypeIcon` 24 dp, name `body` 500 (letter spacing −0.01 em, weight 1, one line), then three counts with a 12 dp glyph and 3 dp gap: weak in `error` 700 when > 0, neutral `onSurfaceVariant` 400, resists `success` 700 when > 0; a zero is `onSurfaceVariant` 400. Order stays `part.open` then the rest in type order (Q41 b). Under the grids (Q42): the no-ability note and "Open: two or more are weak and fewer resist. Abilities and held items count." in `body` `onSurfaceVariant`. Tap and TalkBack words (`"${type}: ${defenseCounts(tile)}" + ". Open"`) and the `TypeSheet` stay. `CountCells` goes.

Offense (html 37): the intro line; the Guess row (`GuessTag` + today's sentence) when any member is a guess; card "Nothing super effective" (header min 44 dp: warn glyph in `error` + `cardTitle`), its rows, then "Find moves" (secondary, full width, search glyph) inside the same card; card "Hit hard" (check glyph in `success`); or one card "Every type is hit hard". Row: min 48 dp, gap 10, line between: `TypeChip(type)` in a 104 dp column, `HitPips(tile)` (weight 1), the count in `numberDense`, 20 dp right-aligned, `error` 700 for a gap. `HitPips` keeps its name (guard) and draws `hitSteps(tile)` as six 12 dp steps, gap 3 dp, each 1 dp `outline` border: Hit = `value` fill; Guess = `track` fill with a 1 dp dashed `value` inner border (2 dp dash, 2 dp gap); None = `track`. Row tap opens the `TypeSheet` as today; `offenseWords` stays the row's TalkBack.

- [ ] **Step 1: Change the pinned test and add one**

```kotlin
@Test fun defenseCellsTwoARowOnPhones() {
    assertEquals(2, defenseColumns(411f - 32, 180f, 6f))
    assertEquals(1, defenseColumns(360f - 32, 200f, 6f)) // 1.3x at 360 dp: one cell a row
    assertEquals(4, defenseColumns(800f, 180f, 6f))
}
@Test fun stepsAreAlwaysSix() {
    val dragon = offensePart(pageInput(listOf(TeamSlot("garchomp"), handTeam[2]))).types.single { it.type == "Dragon" }
    assertEquals(listOf(Step.Hit, Step.Guess, Step.None, Step.None, Step.None, Step.None), hitSteps(dragon))
}
```
Delete `threeTilesARowOnPhonesTwoWhenSmallWithLargeText` with `tileColumns`. `movesOpenAtTheOneThatIsWrong` and `offenseWordsSayGuesses` stay.

- [ ] **Step 2: Run `TypeTilesTest`, expect compile failures.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `TypeTilesTest`, `DefensePartTest`, `OffensePartTest`, `TeamPageLogicTest`, `ChromeCaseTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Defense in two columns of 48 dp cells, Offense as six-step bars` (body: `TypeTilesTest.threeTilesARow…` replaced).

---

### Task 6: Speed: Against, closable conditions, speed order, member cards (frame 38)

**Files:**
- Modify: `page/SpeedTab.kt`
- Test: `test/page/SpeedPartTest.kt` (add one test)

**Interfaces:**
- Consumes: `against` slot, `ExpandHeader(inline)` (Task 1).
- Produces: `internal fun speedRowWho(r: SpeedRow): String` — `(listOf(if (r.line.slot != null) "Yours" else "Foe") + r.details).joinToString(", ")`, with today's non-breaking space before "SP".

Order: `against()` (Q46: no headline here, so it comes first) → Conditions card → Speed order card → "Level N" header and the member cards (Q45).
- **Conditions card** (flat, padding 0 12 12, gap 8): `ExpandHeader("Conditions", summary ?: "None on", open, inline = true)` (open at first where there is room, as today), the turn-1 line and notes, then the switch rows: muted label column 52 dp (grows with font scale), chips `FlowRow` gap 6; the Scarf note.
- **Speed order card** (flat, padding 0 12): "Speed order" `cardTitle` (min 36 dp) with `UpdatingText`; the sentence + `foesNote` in `body` `onSurfaceVariant`; rows min 56 dp, gap 10, `PixelDivider` between, no row fill: 40 dp sprite, a column of name (`body` 600) and `speedRowWho(r)` (`body` `onSurfaceVariant`; yours keep `PixelIcons.user` before it), the speed in `pokiType.numberMid` and the Tie mark (compare glyph + "Tie") under it. Your rows stay tappable. The `StatusTag(foesLabel(…))` beside the title goes (the Against value and its source line say it, TP11).
- **Member cards**: `PixelCard(onClick = { onEdit(slot) }, chevron = true)` each, content as today (sprite, name, "N of 66 Stat Points", `StatGrid`, `NatureLine`, moves-before line).

- [ ] **Step 1: Write `speedRowWhoSaysYoursOrFoe` (failing)** in `SpeedPartTest`: take the first row of `speedOrder(p.lines, SpeedSwitches(), p.turnOne)` for `p = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Top(listOf("sneasler"))))`; the row whose `line.slot != null` starts with `"Yours"`; the Sneasler row starts with `"Foe"`; `speedRowWho(r.copy(line = r.line.copy(slot = null), details = emptyList())) == "Foe"`.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `SpeedPartTest`, `TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Speed conditions close to one line; member cards kept`.

---

### Task 7: Damage: side pickers, verdict hero, Against, foe set, conditions, both attack lists (frame 39)

**Files:**
- Modify: `page/DamageTab.kt`
- Test: `test/page/PairDuelTest.kt` (add one test)

**Interfaces:**
- Consumes: `against` slot, `bandFor` (Task 1).
- Produces: `internal fun verdictTone(matchup: Matchup, draw: Boolean): StatusTone` — draw → NEUTRAL, WINS → GOOD, SPEED_TIE → WARN, LOSES → BAD (today's inline `when`, with the same glyphs: minus, check, compare, cross).

Order (Q47 a, Q46 a): side pickers → verdict hero → `against()` → Foe set card → Conditions picker → "X hits" list → "Y hits" list → Open calc → the damage note.
- **Side pickers** (html 39): a row, gap 8, two equal raised c6 tiles, min height 60 dp, padding 0 8, gap 8: 40 dp `SpriteSlot`, a column of the eyebrow ("Yours"/"Foe", `pokiType.eyebrow` `onSurfaceVariant`) and the name (`body` 600, wraps), `chevronDown`; tap opens today's sheets; TalkBack "Yours, Incineroar, change". With no member or no foe: today's sentence in that tile's place.
- **Verdict hero** (`PixelCard(kind = Hero, band = bandFor(verdictTone(…)))`, padding 12/12/12/18, gap 8): `StatusBadge(verdictWord(duel), icon, tone)` with `UpdatingText`, `duelSentence` in `cardTitle`, then `speedSentence` in `body`, setters in `body` `onSurfaceVariant`, `part.assumed` as `NoteRow`s.
- **Foe set card** (flat, padding 6 12 12): eyebrow "Foe set" (min 28 dp), `setLine` in `body` 500, `setNote` in `body` `onSurfaceVariant`, then a row (top margin 8): "Change set" (secondary, swap glyph, weight 1) and, when the set was edited, "Undo changes" (secondary, refresh glyph, weight 1) beside it.
- **Conditions**: `PickerField("Conditions", conditionWords(field), …)`, full width.
- **Attack lists, Open calc, `DAMAGE_NOTE`**: as today, with `PixelDivider`; `Attacks(` keeps its name (guard).

- [ ] **Step 1: Write `theVerdictToneFollowsTheMatchup` (failing)** in `PairDuelTest`: `verdictTone(Matchup.WINS, false) == GOOD`, `SPEED_TIE → WARN`, `LOSES → BAD`, `verdictTone(Matchup.WINS, draw = true) == NEUTRAL`.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `PairDuelTest`, `TeamPartsTest`, `TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Damage leads with the pair and the verdict; attack lists and Undo kept`.

---

### Task 8: Member editor: collapsing header, Autofill in words, credit, move table with errors under their move (frames 40, 41)

**Files:**
- Modify: `page/PokemonSheet.kt`, `page/LeftToDo.kt`, `app/src/main/java/app/pokihelp/feature/teams/TeamSheets.kt` (shared, see top)
- Test: `test/page/MoveBreaksTest.kt` (create)

**Interfaces:**
- Consumes: `compactHeader`, `SourceParts` (Task 1); `ItemField(…, stacked)`, `NatureField(…, stacked)` (this task).
- Produces:
  - `data class MoveBreaks(val byMove: Map<Int, List<String>>, val rest: List<String>)` and `internal fun placeMoveBreaks(data: GameData, slot: TeamSlot, breaks: List<String>): MoveBreaks` — a break goes under the move whose name it contains (the longest name that matches; for the same move twice, its last index); "a move that is not in the game data" goes under the first move id missing from `data.movesById`; anything else goes to `rest`. Input comes from `breaksIn(…, SheetField.MOVES)` (unchanged).
  - `internal fun usedSource(live: Boolean, source: String): SourceParts` — live: `SourceParts(BATTLE_DATA_NAME, source, BATTLE_DATA_SITE)`; else `SourceParts(source.substringBefore(", "), source, null)` ("Sample" stays "Sample", so `SourceLine` shows the Sample tag).
  - `PokemonSheetContent(…, own = true, scroll: ScrollState = rememberScrollState())` now lays out its own pinned header above a scrolling body; `PokemonSheet` gives it the full height. The preview in `TeamPage.kt` compiles unchanged.

Layout:
- **Header, pinned** (html 40/41): sprite `Sprites.hero` (56 dp), a column of the name (`pokiType.title`) and the type chips, then `UndoButton` and More (`PixelIconButton(PixelIcons.more, …, boxed = false)`), both only when `own`. Compact (`compactHeader(scroll.value, scroll.maxValue, …)`): one row, min 48 dp: 32 dp sprite, name, Undo, More; type chips hidden; animate with `Motion.glideMs`, snap under reduced motion. Undo leaves the button row (TP18).
- **Body**: a row of "Change" (own only) and "Open calc", each weight 1, secondary. Autofill (Q48 a): the button (sparkle, full width) while `filledFromMostUsed(…) != slot`; otherwise "Autofill: nothing left to fill" in `body` `onSurfaceVariant`. Then the credit: `usedSource(used.first.live, used.second)` through `SourceLine` (live: the linked two-line credit; Smogon: its line; Sample: its tag), replacing "Most used: …" (Q17). Then the message line.
- **Ability card**: "Ability" label, the chips with shares, the "Pick an ability" note and the not-in-Champions note; `ItemField(…, stacked = true)` with its Most used chips under it; `NatureField(…, stacked = true)` with its Most used chips.
- **Moves card**: `CardHeader("Moves") { MoveListHeader() }`; per move `MoveRow(…)` (or "Move N / Add a move" for an empty one), its breaks under it (warn glyph in `warning`, `body`, indented to the name column), `PixelDivider` between moves; `rest` breaks after the list; the moves' Most used chips.
- **Then, unchanged in order (Q49):** Stat Points card, Level card (`StatGrid`), `SlotTipsCard`; the pickers and menus at the bottom as today.
- A foe's set (`own = false`): no Change, no Undo, no More.

- [ ] **Step 1: Write `MoveBreaksTest` (failing)**

```kotlin
private val data = RealData.data
private val ids = pageInput().rosterIds
private fun placed(moves: List<String?>): MoveBreaks {
    val team = handTeamWith(1) { it.copy(moves = moves) }
    return placeMoveBreaks(data, team[1], breaksIn(data, ids, team, 1, SheetField.MOVES))
}
@Test fun breaksSitUnderTheirMove() {
    assertEquals(MoveBreaks(mapOf(2 to listOf("Incineroar can't learn Knock Off.")), emptyList()), placed(listOf("fakeout", "flareblitz", "knockoff", "partingshot")))
    assertEquals(MoveBreaks(mapOf(1 to listOf("Incineroar has Fake Out twice.")), emptyList()), placed(listOf("fakeout", "fakeout", "flareblitz", "partingshot")))
    assertEquals(setOf(0), placed(listOf("notamove", "fakeout", "flareblitz", "partingshot")).byMove.keys)
    assertEquals(MoveBreaks(emptyMap(), listOf("Something else.")), placeMoveBreaks(data, handTeam[1], listOf("Something else.")))
}
@Test fun theEditorNamesSmogonOrSample() {
    assertEquals(SourceParts("Smogon", "Smogon, Nov 2026", null), usedSource(false, "Smogon, Nov 2026"))
    assertEquals(SourceParts("Sample", "Sample", null), usedSource(false, "Sample"))
    val live = sourceLabel(live = true, updated = "22 Dec 2026")
    assertEquals(SourceParts("Pokémon Champions Battle Data", live, "https://championsbattledata.com/"), usedSource(true, live))
}
```

- [ ] **Step 2: Run, expect compile failures.**
- [ ] **Step 3: Implement**, including the `TeamSheets.kt` change exactly as "Shared files" says.
- [ ] **Step 4: Run `MoveBreaksTest`, `SummaryPartTest`, `MostUsedTest`, `TeamPageLogicTest`, `LiveEverywhereTest`, `ChromeCaseTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: the editor header shrinks to one row; move errors sit under their move`.

---

### Task 9: Full gate and the phase-3 pictures

**Files:** none changed unless the gate finds a problem (fix it in the file's own task branch, as a new commit).

- [ ] **Step 1: Run the full gate on `redesign` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (report the count and the tests added and deleted above); the debug APK builds; lint 0 errors and no warning beyond phase 1's baseline (18 warnings, 4 hints before the redesign; a new warning is fixed, not suppressed).

- [ ] **Step 2: Check the guards and the pinned list**

`git diff <redesign before phase 3> -- app/src/test` shows no change to the guards in Global Constraints, and each test in "Tests changed on purpose" appears in exactly one task's commit body. `git diff --stat` touches no file outside `page/`, `brainui/`, their tests and `TeamSheets.kt`.

- [ ] **Step 3: Pictures on the emulator**

1. Install `app\build\outputs\apk\debug\app-debug.apk` with `adb install -r`; start `app.pokihelp/.MainActivity`.
2. Paste one team of six on Teams with at least one unfinished member, items on most, and Incineroar with Knock Off (the move error of frame 40), for example Incineroar @ Sitrus Berry (Fake Out, Flare Blitz, Knock Off, Parting Shot), Garchomp @ Choice Scarf, Kingambit @ Black Glasses, Talonflame, Pelipper @ Damp Rock, Archaludon @ Assault Vest. Live data on, Against = Top 20.
3. The ten states: 31 Summary at the top; 32 Summary scrolled to the jobs (strip shrunk); 34 Threats; 35 Threats scrolled; 36 Defense; 37 Offense; 38 Speed; 39 Damage; 40 the editor of Incineroar (tap its sprite); 41 the editor scrolled to the moves. Scroll with `adb shell input swipe 540 1600 540 900`.
4. Capture all ten at 411 dp light and dark (`adb shell cmd uimode night yes`/`no`), and all ten at 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `reset`) and at 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`), light: 40 pictures, `adb exec-out screencap -p > <scratchpad>\p3\<frame>-<setup>.png`.
5. Also one picture each of: a drag in progress in the strip, the Handled threats group, the Speed member cards, the Damage attack lists, the Left to do card, Pro mode Summary. Reset every setting changed above.

- [ ] **Step 4: Report** what changed, what still differs from the frames and why (see "Decisions"), the tests changed on purpose, test and lint counts, and the pictures. Do not claim a setup was checked if its picture was not taken.

---

## Decisions where the spec left room

- **Against's place (Q46 a, one place):** directly under the tab's headline card: Threats after the headline hero, Damage after the verdict hero; Speed has no headline, so Against comes first. The frames put it lower on Speed and Damage.
- **"Top 20" on the Summary:** the credit's second line is phase 1's "Doubles · updated …" (Q16), so the Summary adds one muted line "Against Top 20" above the credit; the frames carried "Top 20" in the credit.
- **The grade's teams row:** it always shows "Tournament: graded against N tournament teams" (today only for samples) and opens the list of those teams with their Pokémon; Score details is its own card at the bottom.
- **Hero band colours:** by tone, from the KO scale bands: good → Safe, warn → 2HKO, bad → OHKO, neutral → `outlineVariant`.
- **Strip names:** shown only when the longest of the six fits its cell plus the gap; otherwise no names (360 dp, 1.3×). No name step-down.
- **Shrink rule:** the strip (and the editor header) shrink after 24 dp of scroll and only when the page can still scroll past the saved height; they grow back at the top. A tab change scrolls to the top.
- **Offense guess steps:** a dashed `value` border on the track colour (dashes = guesses).
- **Editor Item and Nature fields:** label above the value, through a `stacked` option on the shared field (default off, so Counters, My Pokémon and the calc keep theirs).
- **Not done here, on purpose:** name chips in Inter ("Choice Scarf" stays in the pixel face by the chip's own length rule; a per-chip font option belongs to the design system, not this phase); the Undo button keeps its own tile (its file, `history/HistoryBar.kt`, is phase 10's).
