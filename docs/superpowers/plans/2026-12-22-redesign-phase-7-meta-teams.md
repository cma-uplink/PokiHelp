# Wardeko redesign, phase 7: Meta (Usage, Movers, Teams, Watchlist) and the Teams list — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Meta tab's four pages and the Teams list take the 06-meta-teams layouts of the Wardeko redesign, the Usage tab loads the live top 20's sets when it is opened (at most 20 requests a day per format), and nothing a screen shows today is lost.

**Architecture:**
- Phase 1 already restyled every shared piece. This phase changes **layouts** in `feature/meta`, the Teams list (`feature/teams/TeamsScreen.kt`, `TeamDataUi.kt`, `TeamPicker.kt`) and the design-system `TeamCard` (only the Teams list uses it), plus one wording change in `feature/pro/ProUi.kt` (live places read "▲ 4").
- New meta pieces are small files in `feature/meta`: `MetaSourceHeader.kt` (the two-line header and its info sheet), `MetaPieces.kt` (`MetaBox`, `TrendLine`, `NAME_MIN_SP`), `UsageRows.kt`, `MoverRows.kt`, `EventCard.kt`. Every fit decision is a pure `internal fun` beside its composable and has a JVM test. New pieces are added beside the old ones and wired in Task 7, so every task compiles and ships alone.
- Data: the Usage tab calls the existing `loadWhenRanked(meta, appScope, data, doubles, TOP_THREATS)` when it opens (Q89). Nothing new is fetched anywhere else; the repository's daily cache and in-process "already held" check keep it to 20 requests a day per format, pinned by a new test.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 06-meta-teams 50 (Usage), 51 (Movers), 52 (Teams), 53 (Watchlist), 30 (Teams list) and the Q99 event card of frame 133; conflicts M1–M15; questions Q89–Q100; and the general Q4, Q8, Q16, Q17, Q22, Q23, Q24. Phase 1 plan: `docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md`. The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`README.md`, `TOKENS.md`, `html/06-meta-teams/*.html`, `png/06-meta-teams/*.png`, `html/wardeko.css`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `meta/` = `app/src/main/java/app/pokihelp/feature/meta/`; `teams/` = `…/feature/teams/`; `pro/` = `…/feature/pro/`; `ds/` = `…/core/designsystem/`; `test/` = `app/src/test/java/app/pokihelp/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `0b120298` (phase 1 merged; set builder 3 tasks 1, 2 and 4 and set builder 1 task 1 merged). Line numbers are from that commit. Phase 1 names used here as built: `PixelCard(modifier, color, selected, onClick, kind: CardKind, band, chevron, content)` (fixed `Dense.cardPad` padding, so cards with the design's 2/4 dp vertical padding use `MetaBox` below), `PixelSurface(…, shape, color, border, depth, onClick, …)`, `LiveSourceBlock(lines: LiveSourceLines, modifier)` (`internal`, `ds/components/DataSourceLine.kt:62`: external-link glyph 16 dp, the credit and the "Doubles · updated 22 Dec 2026" line in caption, min 48 dp, the whole block opens `BATTLE_DATA_SITE`), `StatusBadge(text, icon, tone: StatusTone)`, `PixelIconButton(icon, contentDescription, onClick, modifier, selected, enabled, pressed, container, boxed)`, `PixelButton(text, onClick, modifier, style, icon, enabled, pressed, maxLines, shorter, spokenText, disabledReason, size)`, `SpriteSlot(spriteId, primaryType, size, modifier, shiny = false, contentDescription, …)`, `TypeIcon(type, modifier, size = Dense.glyph)`, `DeltaText(d, modifier)` ("▲ +5.8" success / "▼ −1.2" error), `PixelTabRow(tabs, selected, onSelect, modifier, scrollable = false)`, `ActionSheet(title, actions, onDismiss)`, `choiceAction(label, selected, onClick)`, `PixelBottomSheet(onDismissRequest, modifier, title, content)`, `EmptyState(pose, title, body, modifier, action)`, `appIconVector(meaning)`, `IconMeaning.BestSix`, `PixelIcons.info/chevronDown/chevronRight/plus/more/copy/warn/cross/sparkle/refresh/externalLink`, `MaterialTheme.pokiType.body/caption/cardTitle/eyebrow/numberDense/numberMid`, `MaterialTheme.pokiColors.success/warning/value/cardFill/raisedFill`, `LocalDenseTokens.current.listSprite/spriteRowMin`, `Dense.cardPad = 12.dp`, `Dense.glyph = 16.dp`, `MaxContentWidth = 840.dp`. Lint baseline: 0 errors, 17 warnings, 4 hints.

## Shared files

- **Design system:** only `ds/components/TeamCard.kt` changes (Task 6). Its only caller is `teams/TeamsScreen.kt`. `TeamCardNameTest` (`shortenKeepingTail`) stays green and unchanged.
- **`teams/TeamPicker.kt` (Task 5):** `TeamChoiceRow` and `TeamPickerRow` keep their signatures; only the look changes (always a dropdown, Q97). Their callers belong to other phases and need no edit: `battle/PlannerScreen`, `speed/SpeedScreen` (phase 2 left it for this phase), `teams/CounterScreen`, `replay/ReplayScreen`, `tracker/*`, `ranked/MatchLogScreen.kt:274, :468`, `meta/WatchlistUi.kt:95`.
- **`pro/ProUi.kt` (Task 2):** `trendText(kind, delta, places = true)` reads "▲ 4" / "▼ 4" instead of "Up 4" / "Down 4" (Q91). Spoken text is unchanged. Callers that show it: the Meta rows, `WatchlistUi.kt:143`, and the Pokémon page's Usage tab (`dex/DetailTabs.kt:184`), which then shows the same arrow form. No other phase edits `ProUi.kt` (phase 3 and phase 4 only read it).
- **`feature/home/HomeCards.kt` is not edited.** It imports `TourTeamRow`, `UsageRowItem`, `UsageRowPlan`, `usageRowStyle` (lines 114–117, used at 475–483). Phase 4 replaces those uses with its own rows. Task 7 deletes an old meta piece only when no caller is left outside its own file; otherwise it stays, and the commit body says so.
- **Set builder 3 Task 6** (`docs/superpowers/plans/2026-12-22-set-builder-3-mega-shiny.md`, not merged at `0b120298`) adds `shiny: Boolean = false` to `TeamMember`, fills it in `teamListItems` (`TeamsScreen.kt:83`) and passes it at `TeamCard.kt:77`. **Phase 7 keeps it.** If it merged first, Task 6 passes `shiny = it.shiny` to each filled slot's `SpriteSlot` in the new sprite row. If phase 7 merges first, that task's implementer adds the same argument in the new row. Meta usage, mover, event and watchlist sprites never show shiny (that plan's "never" list: `MetaUi.kt:160, :197, :307`, `WatchlistUi.kt:138`; the new rows inherit it).
- **Not touched:** `pro/ProHubScreen.kt` (its "+" tiles, frame 128 in M13, are phase 9's; Q100's rule applies there too), `meta/TournamentScreen.kt` (folder 11, phase 10), `meta/MetaViewModel.kt`, `meta/Watchlist.kt`, `meta/BestUsageUi.kt`, `core/data/meta/*`, `ui/PokiHelpAppUi.kt`.

## Global Constraints

- **Start point:** the `redesign` tip. If a name below differs on the tip you start from (for example after a set builder or phase 4 merge), use the merged name and say so in the commit body.
- **Branch:** phase branch `redesign-p7` off `redesign`; each task on its own branch and git worktree off `redesign-p7`, merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only, plus the Usage tab's set request (Q89). Data, storage, routes and features stay. **Never drop information a screen shows today:** each undrawn piece is placed as this plan says, and Task 7's guard test lists them.
- **Live data:** live Champions data drives the usage features; Smogon is a whole fallback only, never mixed into one list. Every live surface names its source and date. The credit is verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, drawn by `LiveSourceBlock` from `BATTLE_DATA_*` constants; its second line is "Doubles · updated 22 Dec 2026" with no regulation (Q16). On fallback the same spot shows the Smogon lines or the Sample badge (Q17). Limitless and "Sample" labels stay. Guesses are labelled with `GuessTag()`.
- **Requests:** only the Usage and Watchlist tabs ask for live sets, and only while open. Never `appScope.launch { loadWhenRanked` (LiveEverywhereTest forbids it). Home, Search and the Pokémon picker never call `loadLiveSets` or `loadWhenRanked`.
- **Colour meaning:** gold (`primaryContainer`) only for the current selection or the one main action ("Open" on an event card, "New team"). Teal (`pokiColors.value`) for set values and trend lines. Status has a glyph and a word. Dashed edges mean a guess, so the "+" tiles are solid.
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`), never fixed: usage rows 64, mover rows 56, event team rows 48, watchlist rows 72, folder header 40/36 (Q22). Everything works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Singles (Q24: same layouts, Doubles-only parts hidden as today), Expanded width (Q8: the existing two-column grids stay) and Pro mode (Q4: rows read `LocalDenseTokens.current`).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls: there it does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way, and side-by-side segments shrank to a thin bar). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. This applies to the event card's two buttons (Task 4), the Teams list action row (Task 6), the usage and mover value columns (Tasks 2, 3) and the dropdown (Task 5). JVM tests cannot see layout, so Task 8's emulator smoke check is part of the gate.
- **States (Q23):** loading, empty, problem and Singles states keep today's wording and restyle through phase-1 tokens (skeletons stay; `EmptyState` has no card of its own).
- **Tests:** a test that pins the old look is changed on purpose in the one task named for it (see "Tests that pin the old look"). Never weaken or delete a test to make it pass. Guards that stay green and unchanged: `LiveEverywhereTest`, `LiveThreatsTest`, `NoticesTest`, `LegalPagesTest`, `OfflineStatusTest`, `LiveUsageScreensTest` (all but `liveCreditAndDateFitASmallPhone`, changed in Task 1; `featuresWithSetsReadBestUsage` needs `MetaScreen.kt` to keep `watchUsage = { d -> container.meta.bestUsageFlow(` and `shown = container.meta::shownUsage`), `MetaLogicTest`, `MetaWritesTest`, `WatchlistTest`, `ProHubTest`, `TeamsMenuTest`, `TeamsViewModelTest`, `TeamFoldersTest`, `TeamCardNameTest`, `HomeLogicTest`, `TopBarFitTest`; phase 1's `ControlSizesTest` (read `LocalDenseTokens.current`, never static `Dense.chipTile`/`iconTile`/`buttonTile`/`segmentTrack`), `DividerTest`, `BadgesAndMenusTest`.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back). New files are CRLF; never write `\r\r\n`.
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.meta.MetaHeaderTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p7-<task>" --console=plain`. Never a plain `gradlew --stop`. At most 3 builders at once across all running work (RAM), phase 8 included.
- **Commits:** at least one per task, message style `Meta: two-line source header and the About this data sheet`, a body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, then `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 8). Run integration tests in a separate detached worktree, never in the worktree being merged into (a merge must not race a running Gradle).

## Review Focus

- **Live ranks shown, sets still loading or offline:** a row with no sets shows its name line only (no "0%", no "Sets not loaded", Q90); its set line appears when the sets arrive; leaving and reopening the tab, or a restart the same day, asks for nothing new. Owned by Task 2 (`rowWithoutSetsHasNoSetLine`, `usageTabAsksForTheTop20OncePerDay`).
- **360 dp and 1.3× text:** usage rows stack the value under the name, mover rows drop the trend line and then move the numbers under the name, event sprites shrink to 28 dp and then wrap, the live credit takes two lines beside the info button; no name word breaks. Owned by Task 1 (`liveCreditAndDateFitASmallPhone`), Task 2 (`usageRowFitPerScreen`, `everyNameWordFitsTheUsageRow`), Task 3 (`moverRowFitPerScreen`, `everyNameWordFitsTheMoverRow`), Task 4 (`eventSpritesShrinkThenWrap`).
- **Movers with no riser, only one riser, or a one-place live move:** no riser means no hero; the hero is never repeated in the list; an emptied Rising card is not shown; "1 place" is singular. Owned by Task 3 (`heroIsTheTopRiserTakenFromTheList`, `noRiserNoHero`, `liveHeroLineSaysPlaces`).
- **Sample, Smogon, no monthly file, Singles:** the header shows the Sample badge or the Smogon lines in the same spot, the sheet keeps every note today's header opens (battles, rating note, ladder note, regulation gap, updated date, Source link), Singles Teams shows "Show Doubles". Owned by Task 1 (`usageInfoKeepsEveryNote`, `tournamentInfoKeepsTheSpNote`) and Task 7 (`MetaEverythingPlacedTest`).
- **A team with fewer than six Pokémon, an empty slot, a long name, folders:** the card always shows six tiles ("+" for each empty or missing one, decorative, the card tap opens the team), long names keep the placing tail, folder groups keep their count and menu. Owned by Task 6 (`cardSlotsPadToSix`, `TeamsEverythingPlacedTest`).
- **Pages that look fine in tests but not on a phone:** blank areas, a control squashed to a sliver, a hero or button row that fills the screen. Owned by Task 8's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Source header and sheet · 6 Teams list | 1: `meta/MetaSourceHeader.kt`, `meta/MetaPieces.kt` (new), `meta/MetaScreen.kt` (header functions only, lines 173–193 and 323–329), `meta/MetaUi.kt` (delete `MetaHeader`, `LiveSourceHeader`), `meta/WatchlistUi.kt` (line 84 only) · 6: `teams/TeamsScreen.kt`, `teams/TeamDataUi.kt` (`FolderHeader` only), `ds/components/TeamCard.kt` |
| B | 2 Usage rows and the top-20 request · 3 Mover rows and hero · 4 Event card | 2: `meta/UsageRows.kt` (new), `pro/ProUi.kt` · 3: `meta/MoverRows.kt` (new) · 4: `meta/EventCard.kt` (new) |
| C | 5 Watchlist and team dropdown · 7 Meta assembly | 5: `meta/WatchlistUi.kt` (lines 86–157), `teams/TeamPicker.kt` · 7: `meta/MetaScreen.kt`, `meta/MetaUi.kt`, `meta/MetaLogic.kt` (deletions only) |
| D | 8 Full gate and pictures | none |

Wave A uses two builders; phase 8's Task 1 can take the third slot (phase 8 shares no file with phase 7). Merge a wave's branches into `redesign-p7` one at a time (whole unit-test suite after each merge) before the next wave. In wave C merge Task 5 before Task 7 (Task 7's guard reads `WatchlistUi.kt`). Task 1 and Task 5 both touch `WatchlistUi.kt`, in different waves.

## Tests that pin the old look

- `test/feature/meta/LiveUsageScreensTest.liveCreditAndDateFitASmallPhone`: changed in Task 1 (the credit shares its row with the 48 dp info button, Q95).
- `test/feature/teams/TeamLabelTest.chipsOnlyWhenOneRowHoldsThem`: deleted in Task 5 with `teamsFitAsChips` (the chips are gone, Q97). `teamLabelPutsThePlacingFirst` and the other `teamLabel` assertions stay.
- `test/feature/meta/UsageRowFitTest.stylePerScreen` and `noNameBreaksAWord`: they test `usageRowStyle`, which Home still uses. Task 2 adds the new row's tests beside them. Task 7 deletes them only together with `usageRowStyle`/`usageRowSpark` when no caller is left (after phase 4); else they stay. `theSourceLineTakesTheLongestThatFits` stays (`pickSource` is used by the new header).
- Checked, not pinning: `MetaLogicTest` (`trendText` without places, "Up 5.8"), `ProHubTest` ("Up 3.1", "Down 1.2", "New"), `WatchlistTest` (`answerText` words), `TeamsMenuTest`, `TeamCardNameTest`, `HomeLogicTest` (`teamListItems`).

---

### Task 1: Two-line source header, the About this data sheet, `MetaBox` (frames 50–53 headers; M4, M8, Q95, Q96 rule, Q16, Q17)

**Files:**
- Create: `meta/MetaSourceHeader.kt`, `meta/MetaPieces.kt`
- Modify: `meta/MetaScreen.kt` (`UsageHeader` 176, `LiveHeader` 187, `LiveRanksHeader` 191, `TournamentHeader` 325: same names, new bodies), `meta/MetaUi.kt` (delete `MetaHeader` 213 and `LiveSourceHeader` 263, both only called from those four), `meta/WatchlistUi.kt` (line 84: pass `WATCH_RULE` as a note)
- Test: create `test/feature/meta/MetaHeaderTest.kt`; change `test/feature/meta/LiveUsageScreensTest.kt` (`liveCreditAndDateFitASmallPhone` only)

Today (code): Smogon and Limitless tabs draw `MetaHeader` (one line: info glyph or Sample badge, the longest short source that fits, a chevron; tapping opens the full source, notes, "Updated X", Check now and Source, then a divider). Live tabs draw `LiveSourceHeader` (the `LiveSourceBlock`, then an "About this data" toggle row that opens `RANK_ONLY_NOTE` and Check now, then a divider). The Watchlist shows `WATCH_RULE` as a visible note at the end.

**Interfaces:**
- Produces:
  - `internal data class SourceInfo(val full: String?, val notes: List<String>, val updated: String?, val url: String?, val label: String)`
  - `internal fun usageInfo(s: MetaState, extra: List<String> = emptyList()): SourceInfo?` (null when `s.format` or `s.file` is null): `full = usageSourceText(file.label, f)`, `notes = listOfNotNull(sourceNote(full), LADDER_NOTE, s.regulationNote) + extra`, `updated = dateText(file.generatedAt)`, `url = file.sourceUrl`, `label = file.label`.
  - `internal fun liveInfo(extra: List<String> = emptyList()): SourceInfo` = `SourceInfo(null, listOf(RANK_ONLY_NOTE) + extra, null, null, BATTLE_DATA_NAME)` (the date is on the header's second line and the credit block is the link).
  - `internal fun tournamentInfo(file: TournamentFile, events: Int): SourceInfo` = full `"${file.source} · ${file.regulation} · $events tournaments · top 8 teams"`, notes `listOf(SP_NOTE)`, updated `dateText(file.generatedAt)`, url `file.sourceUrl`, label `file.label`.
  - `@Composable internal fun LiveMetaHeader(lines: LiveSourceLines, info: SourceInfo, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun FileMetaHeader(label: String, shorts: List<String>, second: String?, info: SourceInfo, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun SourceInfoSheet(info: SourceInfo, checking: Boolean, onCheck: () -> Unit, onDismiss: () -> Unit)`
  - In `meta/MetaPieces.kt` (shared by Tasks 2–5, so it ships in wave A):
    - `@Composable internal fun MetaBox(modifier: Modifier = Modifier, vertical: Dp = 4.dp, content: @Composable ColumnScope.() -> Unit)`: the design's flat `.box` card (c8, `pokiColors.cardFill`, 1 dp `outlineVariant` edge, `PixelSurface` with no depth), content padded `Dense.cardPad` (12 dp) left and right and [vertical] top and bottom.
    - `@Composable internal fun TrendLine(trend: List<Double?>, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 22.dp)`: `pokiColors.value`, 2 dp stroke, square joins, no baseline (the design's sparkline; today's `Sparkline` is primary with a grid baseline); draws nothing when `trendPoints(trend)` is null.
    - `internal const val NAME_MIN_SP = 102f`: the room a row keeps for its name, in sp (the widest one-word name). If a word-fit test in Task 2 or 3 fails, raise it to the measured widest and say so in that commit body.
  - `UsageHeader(s: MetaState, checking: Boolean, onCheck: () -> Unit, second: String? = s.file?.let { "Updated ${dateText(it.generatedAt)}" }, notes: List<String> = emptyList())`; `LiveRanksHeader(updated: String, doubles: Boolean, checking: Boolean, onCheck: () -> Unit, notes: List<String> = emptyList())`. Existing calls compile unchanged.

Look (html 50-usage, 51-movers, 52-teams, 53-watchlist; Q95: one form on every Meta header):
- Live: one Row, gap 8, min 48: `LiveSourceBlock(lines, Modifier.weight(1f))` (unchanged: glyph, credit underlined, "Doubles · updated …"; it wraps the credit to two lines) then an unboxed `PixelIconButton(PixelIcons.info, "About this data", { open = true })`. The design's −4 dp outer margin is not copied (it would put the 48 dp target off the content edge).
- File (Smogon, Limitless): Row, gap 8, min 48: a Column (weight 1) of two caption lines in `onSurfaceVariant`, `FontWeight.Normal` (design "caption 400"): line 1 = `pickSource(shorts, …)` measured in caption as today (spoken `shorts.first()`); line 2 = [second], or "Checking…" while [checking] (spoken "Checking for new meta data"); then the same info button. The Sample label shows `StatusBadge(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)` in line 1's place. Frame 51's leading info glyph and frame 52's chevron move into the one info button (M8: frames disagree; Q95 takes one form).
- While [checking] on a live header, a caption line "Checking…" (same spoken text) shows under the row, since the credit cannot be replaced.
- No divider under any header (the next element's gap separates it).
- Second lines: Smogon Usage "Updated 1 Dec 2026"; Smogon Movers `compareMonth(f) ?: "Only one month of numbers so far."` (Task 7 passes it); Limitless Teams "Updated <date>"; Watchlist on Smogon the Usage form.
- `SourceInfoSheet`: `PixelBottomSheet(onDismiss, title = "About this data")`, a scrolling Column (padding 16 start/end, 24 bottom, gap 8): [full] in body `onSurfaceVariant` (if not null), each note in body `onSurfaceVariant`, "Updated $updated" (if not null), then a Row gap 8: `PixelButton(if (checking) "Checking" else "Check now", onCheck, style = Secondary, icon = PixelIcons.refresh, enabled = !checking, spokenText = if (checking) "Checking for new meta data" else "Check for new meta data")` and, when `safeLink(info.url)` is not null, `PixelButton("Source", …, style = Secondary, spokenText = "Open the source: ${info.label}")`.
- `WatchlistUi.kt:84` becomes `liveDay?.let { LiveRanksHeader(it, s.doubles, checking, vm::onCheck, notes = listOf(WATCH_RULE)) } ?: UsageHeader(s, checking, vm::onCheck, notes = listOf(WATCH_RULE))` (Q96: the rule moves into the sheet; Task 5 removes the visible copy).

- [ ] **Step 1: Write `MetaHeaderTest` and change the pinned test (failing)**

`MetaHeaderTest` (fixtures as in `LiveUsageScreensTest`: `MetaFixtures.usageFile`, `format`, `mon`, `RealData.data`):
```kotlin
@Test fun usageInfoKeepsEveryNote() {
    val s = buildMetaState(data, smogon, null, doubles = true)
    val i = usageInfo(s)!!
    assertEquals(usageSourceText(s.file!!.label, s.format!!), i.full)
    assertEquals(listOfNotNull(sourceNote(i.full!!), LADDER_NOTE, s.regulationNote), i.notes)
    assertEquals(dateText(s.file!!.generatedAt), i.updated)
    assertEquals(listOf(WATCH_RULE), usageInfo(s, listOf(WATCH_RULE))!!.notes.takeLast(1))
}
@Test fun usageInfoIsNullWithoutAFile() = assertNull(usageInfo(buildMetaState(data, null, null, doubles = true)))
@Test fun liveInfoCarriesTheRankNote() {
    assertEquals(listOf(RANK_ONLY_NOTE, WATCH_RULE), liveInfo(listOf(WATCH_RULE)).notes)
    assertNull(liveInfo().url) // the credit block is the link
}
@Test fun tournamentInfoKeepsTheSpNote() {
    val i = tournamentInfo(tournamentFile, 18)
    assertEquals("${tournamentFile.source} · ${tournamentFile.regulation} · 18 tournaments · top 8 teams", i.full)
    assertEquals(listOf(SP_NOTE), i.notes)
}
```
(`tournamentFile` = `MetaFixtures.tournamentFile()`.)

In `LiveUsageScreensTest.liveCreditAndDateFitASmallPhone` replace the comment and the four assertions:
```kotlin
// 360dp: 328dp content less the 48dp info button and 8dp gap, less the 16dp glyph and its 8dp gap = 248dp; 411dp gives 299dp
assertTrue(lines(l.credit, 248f, 1.3f) <= 2)
assertTrue(lines(l.credit, 248f, 1f) <= 2)
assertEquals(1, lines(l.detail, 248f, 1.3f))
assertTrue(lines(l.credit, 299f, 1.3f) <= 2)
```
(Measured with the test's Roboto Medium: "Battle data provided by Pokémon" is 235.9 dp at 1.3×, "Champions Battle Data" 163.6 dp, "Doubles · updated 22 Dec 2026" 222.7 dp.)

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.meta.MetaHeaderTest" --tests "app.pokihelp.feature.meta.LiveUsageScreensTest" --console=plain`
Expected: compile errors (`usageInfo`, `liveInfo`, `tournamentInfo` unknown). The changed fit test already passes (the text fits); it pins the new room.

- [ ] **Step 3: Implement `MetaSourceHeader.kt` and `MetaPieces.kt`, rewire the four header functions and line 84, delete `MetaHeader` and `LiveSourceHeader`.** `TournamentHeader` keeps today's shorts `listOf("${file.label} · ${file.regulation.removePrefix("Reg ")} · $events events", "${file.label} · $events events")` and passes `"Updated ${dateText(file.generatedAt)}"` as [second]. The sheet's open flag is `rememberSaveable` keyed on `info.label`.

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Meta: two-line source header with an About this data sheet` (body: "Changed on purpose: LiveUsageScreensTest.liveCreditAndDateFitASmallPhone (the credit shares its row with the info button)").

---

### Task 2: Usage rows, the value column and the top-20 request (frame 50; M1, M2, M3, Q89, Q90, Q91)

**Files:**
- Create: `meta/UsageRows.kt`
- Modify: `pro/ProUi.kt` (`trendText`, places branch only, line 52)
- Test: create `test/feature/meta/UsageRowsTest.kt`, `test/feature/meta/MetaTopSetsDailyTest.kt`, `test/feature/pro/PlacesTrendTest.kt`; add tests to `test/feature/meta/UsageRowFitTest.kt` (existing tests unchanged)

Today (code): `UsageRowItem` (`MetaUi.kt:138`) shows rank, sprite, name, a share bar, the percent and a trend word, with a sparkline when wide; no item or move. The Usage tab never asks for live sets.

**Interfaces:**
- Consumes: Task 1's `TrendLine`, `NAME_MIN_SP`; `UsageRow(mon, species, name, mover, rankOnly)` and `row.spoken`; `percentText(p)`; `TrendWord(kind, delta, modifier, places)`; `glueShortTail(name)` (`MetaUi.kt:178`); `breakAfterHyphen`, `Modifier.realName`; `loadWhenRanked(meta, scope, data, doubles, n, ids)` (`BestUsageUi.kt:71`); `TOP_THREATS = 20`; `LocalAppContainer.current.meta`, `.appScope`; `data.itemsById`, `data.movesById`.
- Produces:
  - `internal fun usageSetLine(m: UsageMon, data: GameData): String?`: top item's name, a space and `percentText(share)`, then " · " and the top move's name ("Sitrus Berry 50.0% · Fake Out"); item only "Sitrus Berry 50.0%"; move only "Fake Out"; neither: null. Unknown ids fall back to the id, as `setLine` does.
  - `internal fun stackedValueText(row: UsageRow): String` = `"#${row.mon.rank}"` plus `" · " + percentText(row.mon.usage)` unless `row.rankOnly` ("#12 · 41.4%", live "#12").
  - `internal enum class UsageLayout { COLUMNS, STACKED }`; `internal data class UsageRowFit(val layout: UsageLayout, val spark: Boolean)`
  - `internal fun usageRowFit(contentDp: Float, fontScale: Float): UsageRowFit`: COLUMNS iff `contentDp >= 96 + (85 + NAME_MIN_SP) * fontScale` (96 = sprite 40 + chevron 16 + four 10 dp gaps; 85 = rank 26 + value 59, in sp); `spark` iff COLUMNS and `contentDp >= 162 + (85 + NAME_MIN_SP) * fontScale` (the line is 56 wide plus a gap).
  - `internal fun usageNameRoom(contentDp: Float, fontScale: Float): Float`: COLUMNS `contentDp - 96 - 85 * fontScale - (if (spark) 66 else 0)`; STACKED `contentDp - 50`.
  - `@Composable internal fun MetaUsageRow(row: UsageRow, setLine: String?, fit: UsageRowFit, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun AskForTopSets(data: GameData, doubles: Boolean)`: `LaunchedEffect(container, data, doubles) { loadWhenRanked(container.meta, container.appScope, data, doubles, TOP_THREATS) }`.
  - `trendText(kind, delta, places = true)`: `"▲ ${n}"` rising, `"▼ ${n}"` falling (`n` = rounded places, as today). Non-places text and `trendSpoken` unchanged.

Look (html 50-usage; Q91 adds the value column, Q90 the no-set row):
- Row: `heightIn(min = 64.dp)` (Pro: `LocalDenseTokens.current.spriteRowMin`), gap 10, vertical centre, whole row clickable (`onClickLabel = "Open ${row.name}"`), `clearAndSetSemantics { contentDescription = row.spoken + (setLine?.let { ", $it" } ?: "") }`.
- COLUMNS: rank `"${row.mon.rank}"` in body `FontWeight.Bold`, width 26 sp (`with(LocalDensity) { 26.sp.toDp() }`), end-aligned · sprite `SpriteSlot(species.spriteId, types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)` (40 dp, type-tinted, never shiny) · name column (weight 1, gap 2): a FlowRow of the name (body `SemiBold`, `breakAfterHyphen(glueShortTail(name))`, `realName`) and the species' `TypeIcon`s (16 dp, gap 6), then [setLine] in body `onSurfaceVariant`, one line, ellipsis (absent when null: Q90 a) · `TrendLine(row.mon.trend)` (56×22) when `fit.spark` · value column, width 59 sp, end-aligned: Smogon `PercentText(row.mon.usage)` over `TrendWord(…)` when `row.mover != null`; live (`rankOnly`) only `TrendWord(…, places = true)` when it has a mover (the rank column already says the rank) · `PixelIcon(PixelIcons.chevronRight, null)` 16 dp in `onSurfaceVariant`, mirrored in RTL.
- STACKED: no rank column, no chevron: sprite, then the name column whose last line is `stackedValueText(row)` in `numberDense` `onSurfaceVariant` followed (gap 6) by the `TrendWord` when there is a mover.
- Value text never wraps (`maxLines = 1, softWrap = false`).

- [ ] **Step 1: Write the failing tests**

`UsageRowsTest`:
```kotlin
@Test fun setLineNamesTheTopItemItsShareAndTheTopMove() =
    assertEquals("Sitrus Berry 50.0% · Fake Out", usageSetLine(mon("incineroar", 1, 0.4, items = listOf(Share("sitrusberry", 0.5)), moves = listOf(Share("fakeout", 0.9))), data))
@Test fun setLineWithOnlyAnItemOrOnlyAMove() {
    assertEquals("Life Orb 20.0%", usageSetLine(mon("garchomp", 2, 0.3, items = listOf(Share("lifeorb", 0.2))), data))
    assertEquals("Earthquake", usageSetLine(mon("garchomp", 2, 0.3, moves = listOf(Share("earthquake", 0.9))), data))
}
@Test fun rowWithoutSetsHasNoSetLine() = assertNull(usageSetLine(mon("garchomp", 4, 0.0, null), data))
@Test fun stackedValueSaysRankThenShare() {
    val rows = usageRows(format(mon("garchomp", 12, 0.414, 0.40)), data)
    assertEquals("#12 · 41.4%", stackedValueText(rows.single()))
    assertEquals("#1", stackedValueText(usageRows(liveFormat, data).first())) // liveFormat: format(...).copy(rankOnly = true)
}
```
`PlacesTrendTest`:
```kotlin
@Test fun livePlacesReadAsArrows() {
    assertEquals("▲ 4", trendText(Mover.RISING, 4.0, places = true))
    assertEquals("▼ 1", trendText(Mover.FALLING, -1.0, places = true))
    assertEquals("up 4 places", trendSpoken(Mover.RISING, 4.0, places = true))
    assertEquals("down 1 place", trendSpoken(Mover.FALLING, -1.0, places = true))
    assertEquals("Up 3.1", trendText(Mover.RISING, 0.031)) // share points keep their words
}
```
`UsageRowFitTest` additions (reuse its `dp(text, scale)` and word list):
```kotlin
@Test fun usageRowFitPerScreen() {
    assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = true), usageRowFit(379f, 1f))   // 411dp phone
    assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = false), usageRowFit(328f, 1f))  // 360dp phone
    assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = false), usageRowFit(379f, 1.3f))
    assertEquals(UsageRowFit(UsageLayout.STACKED, spark = false), usageRowFit(328f, 1.3f))
    assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = false), usageRowFit(379f, 1.5f))
    assertEquals(UsageRowFit(UsageLayout.STACKED, spark = false), usageRowFit(300f, 2f))
}
@Test fun everyNameWordFitsTheUsageRow() {
    val words = RealData.data.species.flatMap { nameWords(glueShortTail(displayName(it))) }.distinct()
    for ((content, scale) in listOf(379f to 1f, 328f to 1f, 379f to 1.3f, 328f to 1.3f, 300f to 1.3f, 379f to 1.5f, 300f to 2f)) {
        val room = usageNameRoom(content, scale)
        for (w in words) assertTrue("$w is ${dp(w, scale)}dp of ${room}dp at $content x$scale", dp(w, scale) <= room)
    }
}
```
`MetaTopSetsDailyTest` (Q89's once-a-day test): copy `LiveEverywhereTest`'s fixture block (its lines 74–118: `builtAt`, `clock`, `fixture`, `garchomp`, `ladder` of 60 ids, `rankings`, `fetched`, `online`, `fetcher`, `battleRequests()`, `smogonFormat`, `smogon`, `repo()`); do not edit `LiveEverywhereTest`.
```kotlin
@Test fun usageTabAsksForTheTop20OncePerDay() = runBlocking {
    val r = repo(); r.refreshLive(true)
    repeat(3) { coroutineScope { loadWhenRanked(r, this, data, true, TOP_THREATS) } } // the tab opened three times
    assertEquals(20, battleRequests())
    val again = repo(); again.refreshLive(true) // a restart the same day: the disk cache answers
    coroutineScope { loadWhenRanked(again, this, data, true, TOP_THREATS) }
    assertEquals(20, battleRequests())
    clock += 24 * 3_600_000L + 1 // next day, still inside the 7-day window
    val tomorrow = repo(); tomorrow.refreshLive(true)
    coroutineScope { loadWhenRanked(tomorrow, this, data, true, TOP_THREATS) }
    assertEquals(40, battleRequests())
}
```

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.meta.UsageRowsTest" --tests "app.pokihelp.feature.meta.UsageRowFitTest" --tests "app.pokihelp.feature.meta.MetaTopSetsDailyTest" --tests "app.pokihelp.feature.pro.PlacesTrendTest" --console=plain`
Expected: compile errors for the new names; `livePlacesReadAsArrows` fails on "Up 4". `usageTabAsksForTheTop20OncePerDay` may already pass (it pins today's repository behaviour, which the new call relies on); say so in the commit if it does.

- [ ] **Step 3: Implement `UsageRows.kt` and the `trendText` places branch**

- [ ] **Step 4: Run Step 2, expect PASS; then `LiveUsageScreensTest`, `LiveEverywhereTest`, `MetaLogicTest`, `ProHubTest` (unchanged), the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Meta: usage rows with the top item and move, value column, top-20 request` (body: "No test changed on purpose. Live places now read ▲ 4 on the Pokémon page's Usage tab too.").

---

### Task 3: Mover rows, the top riser hero and the trend line (frame 51; M6, M7, Q92, Q93, Q94)

**Files:**
- Create: `meta/MoverRows.kt`
- Test: create `test/feature/meta/MoverRowsTest.kt`

Today (code): `moverCard` (`MetaScreen.kt:285`) puts `UsageRowItem`s in a `SectionCard` per section (Rising, Falling, New), with "None this month." / "None since then." when empty; the 48×24 `Sparkline` (primary colour, grid baseline) shows when wide.

**Interfaces:**
- Consumes: `UsageRow`, `MoverSections(rising, falling, new)` and `.isEmpty`, `MoverRow(mon, kind, delta, places)`, `trendPoints(trend)`, `percentText`, `usageValueText(m, rankOnly)`, `DeltaText`, `TrendWord`, and Task 1's `MetaBox`, `TrendLine`, `NAME_MIN_SP` (102, written as `102` in the formulas below).
- Produces:
  - `internal enum class MoverLayout { COLUMNS, END, UNDER }`; `internal data class MoverRowFit(val layout: MoverLayout, val spark: Boolean)`
  - `internal fun moverRowFit(contentDp: Float, fontScale: Float, showRank: Boolean): MoverRowFit` with `r = if (showRank) 10 + 26 * fontScale else 0f`: COLUMNS iff `contentDp >= 70 + r + (102 + 102) * fontScale` (70 = sprite 40 + three 10 dp gaps; percent 46 + change 56 sp); spark iff COLUMNS and `contentDp >= 136 + r + 204 * fontScale`; END iff `contentDp >= 60 + r + (56 + 102) * fontScale`; else UNDER. [contentDp] is inside the card (content − 24).
  - `internal fun moverNameRoom(contentDp: Float, fontScale: Float, showRank: Boolean): Float`: COLUMNS `contentDp - 70 - r - 102 * fontScale - (if (spark) 66 else 0)`; END `contentDp - 60 - r - 56 * fontScale`; UNDER `contentDp - 50 - r`.
  - `internal data class MoverHero(val row: UsageRow, val rest: MoverSections)`; `internal fun heroOf(sections: MoverSections): MoverHero?` = the first riser, with `rest = sections.copy(rising = sections.rising.drop(1))`; null when there is no riser (Q94 a).
  - `internal fun liveHeroLine(row: UsageRow): String` = `"#${row.mon.rank} · ▲ $n ${if (n == 1L) "place" else "places"}"` (`n` = rounded `row.mover!!.delta`; Q92 a). Spoken: `"Rank ${row.mon.rank}, " + trendSpoken(kind, delta, places = true)`.
  - `internal fun heroSparkFits(innerDp: Float, fontScale: Float): Boolean` = `innerDp >= 176 + 172 * fontScale` (sprite 56, trend line 84, three 12 dp gaps; name column 112 + big percent 60 sp).
  - `@Composable internal fun MoverRowItem(row: UsageRow, fit: MoverRowFit, showRank: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun TopRiserHero(row: UsageRow, live: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `internal fun LazyListScope.moverSection(key: String, title: String, rows: List<UsageRow>, live: Boolean, showRank: Boolean, none: String?, contentDp: Float, fontScale: Float, onOpen: (String) -> Unit)`: `none == null` and no rows emits nothing (Task 7 passes null for a Rising card emptied by the hero).

Look (html 51-movers):
- Hero: `PixelCard(kind = CardKind.Hero, band = pokiColors.success, onClick = …)` (5 dp band, content 18 dp in), Row gap 12: sprite 56 dp · Column (weight 1): eyebrow "Top riser" `onSurfaceVariant`, cardTitle name, then Smogon `DeltaText(row.mover!!.delta * 100)` ("▲ +6.8", success, 600) or live `liveHeroLine(row)` in `numberDense` `SemiBold` `pokiColors.success` · Smogon only: `TrendLine(row.mon.trend, width = 84.dp, height = 36.dp)` when `heroSparkFits(inner, fontScale)`, then `percentText(row.mon.usage)` in `numberMid` ("33.5%"). Live shows no line and no percent (Q92 a: the phone has only rank snapshots).
- Section card: `MetaBox(vertical = 2.dp)`: header Row min 32: eyebrow title (weight 1), and in COLUMNS layout caption `onSurfaceVariant` labels over the two number columns, gap 22: "Usage" and "Change" (live: "Rank" and "Change"). Rows: min 56 (Pro `spriteRowMin`), gap 10, a 1 dp `outlineVariant` line above each row (`PixelDivider`).
- COLUMNS row: [rank as in Task 2 when showRank] · sprite 40 (`listSprite`, never shiny) · name body `SemiBold` (weight 1, `realName`, `breakAfterHyphen(glueShortTail(…))`) · `TrendLine` 56×22 when `fit.spark` · number 46 sp end: Smogon `percentText(usage)`, live `usageValueText(mon, rankOnly = true)` ("#12") · change 56 sp end: `TrendWord(kind, delta, places = row.mover.places)` (Smogon "▲ +5.8" via `DeltaText`, live "▲ 4" after Task 2; New shows its mark and "New").
- END: number goes under the name (`numberDense` `onSurfaceVariant`), change stays at the end. UNDER: both under the name, gap 6. Spoken: `row.spoken`.
- Empty sections keep today's words: Smogon "None this month.", live "None since then.".

- [ ] **Step 1: Write the failing tests**
```kotlin
@Test fun moverRowFitPerScreen() {
    assertEquals(MoverRowFit(MoverLayout.COLUMNS, true), moverRowFit(355f, 1f, showRank = false))   // 411dp, in a card
    assertEquals(MoverRowFit(MoverLayout.COLUMNS, false), moverRowFit(304f, 1f, showRank = false))  // 360dp
    assertEquals(MoverRowFit(MoverLayout.COLUMNS, false), moverRowFit(355f, 1.3f, showRank = false))
    assertEquals(MoverRowFit(MoverLayout.END, false), moverRowFit(304f, 1.3f, showRank = false))
    assertEquals(MoverRowFit(MoverLayout.UNDER, false), moverRowFit(284f, 1.5f, showRank = false))
    assertEquals(MoverRowFit(MoverLayout.END, false), moverRowFit(304f, 1f, showRank = true))
}
@Test fun everyNameWordFitsTheMoverRow() { /* as Task 2's word test over moverNameRoom, for (355,1),(304,1),(355,1.3),(304,1.3),(284,1.5),(304,2) × showRank true/false */ }
@Test fun heroIsTheTopRiserTakenFromTheList() {
    val m = moverSections(usageRows(f, data), f) // f: three risers and one faller
    val h = heroOf(m)!!
    assertEquals(m.rising.first().id, h.row.id)
    assertEquals(m.rising.drop(1).map { it.id }, h.rest.rising.map { it.id })
    assertEquals(m.falling, h.rest.falling)
}
@Test fun noRiserNoHero() = assertNull(heroOf(MoverSections(emptyList(), fallers, emptyList())))
@Test fun liveHeroLineSaysPlaces() {
    assertEquals("#4 · ▲ 6 places", liveHeroLine(liveRow(rank = 4, places = 6.0)))
    assertEquals("#9 · ▲ 1 place", liveHeroLine(liveRow(rank = 9, places = 1.0)))
}
@Test fun heroLineOnlyWhenItFits() {
    assertTrue(heroSparkFits(349f, 1f))   // 411dp: 379 less 18 + 12 padding
    assertFalse(heroSparkFits(298f, 1f))  // 360dp
    assertFalse(heroSparkFits(349f, 1.3f))
}
```
(`liveRow`: a `UsageRow` with `MoverRow(mon, Mover.RISING, places, places = true)` and `rankOnly = true`; build it inline.)

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.meta.MoverRowsTest" --console=plain`; compile errors.

- [ ] **Step 3: Implement `MoverRows.kt`**

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Meta: mover rows and the top riser hero` (body: "No test changed on purpose.").

---

### Task 4: Event card (frames 52, 133; M9, M15, Q98, Q99)

**Files:**
- Create: `meta/EventCard.kt`
- Test: create `test/feature/meta/EventCardTest.kt`

Today (code): private `EventCard` (`MetaScreen.kt:335`): `PixelCard`, name (cardTitle, 2 lines), `tournamentLine(t)`, the top 4 (or all) `TourTeamRow`s (placing in cardTitle, record, a FlowRow of 32 dp sprites, a 48 dp copy button), `hiddenTeamsNote`, then "Show top 4" / "Show all N" (shorter "Top 4" / "All N", Secondary) and "Open" (spoken "Open <name>"), end-aligned.

**Interfaces:**
- Consumes: `Tournament`, `TourTeam`, `shownTeams(t, data)`, `teamSpecies(team, data)`, `recordText(team)`, `ordinal(placing)`, `copySpoken(t, team)`, `teamSpoken(team, data)`, `tournamentLine(t)`, `hiddenTeamsNote(hidden)`, `MetaBox` (Task 1).
- Produces:
  - `internal data class TourSprites(val size: Int, val gap: Int, val wrap: Boolean)`
  - `internal fun tourSpriteRoom(innerDp: Float, fontScale: Float): Float` = `innerDp - 72 * fontScale - 48` (placing 28 + record 44 sp; three 4 dp gaps and the copy button's 36 dp after it reaches 12 dp into the card padding)
  - `internal fun tourSprites(roomDp: Float): TourSprites`: `TourSprites(34, 5, false)` when `roomDp >= 229` (6×34 + 5×5); `TourSprites(28, 3, false)` when `roomDp >= 183`; else `TourSprites(28, 3, true)` (Q98 a).
  - `@Composable internal fun TourTeamLine(t: Tournament, team: TourTeam, data: GameData, sprites: TourSprites, onOpen: () -> Unit, onCopy: () -> Unit, copyEnabled: Boolean)`
  - `@Composable internal fun MetaEventCard(t: Tournament, data: GameData, writing: Boolean, onCopy: (TourTeam) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier)`; `internal const val TOP_ROWS = 4` (Task 7 deletes the private one in `MetaScreen.kt`).

Look (html 52-teams; Q99 a):
- `MetaBox(modifier, vertical = 4.dp)`: name cardTitle (2 lines, ellipsis, `realName`) with 6 dp top padding; `tournamentLine(t)` body `onSurfaceVariant` ("21 Dec 2026 · 157 players · Best of 3").
- Team line: min 48, gap 4, vertical centre, a 1 dp `outlineVariant` line under every line but the last: `ordinal(placing)` body `SemiBold`, width 28 sp · `recordText(team)` `numberDense` `FontWeight.Normal` `onSurfaceVariant`, width 44 sp · the sprites (a Row, or a FlowRow when `wrap`, of `SpriteSlot(…, sprites.size.dp, contentDescription = null)` with `sprites.gap.dp` between, weight 1), one tap target opening the tournament: `clickable(role = Button, onClickLabel = "Open ${t.name}", onClick = onOpen)`, spoken `teamSpoken(team, data)` · copy: unboxed `PixelIconButton(PixelIcons.copy, copySpoken(t, team), onCopy, Modifier.offset(x = 12.dp), enabled = copyEnabled)` (48 dp target; `offset` mirrors in RTL).
- `hiddenTeamsNote(…)` body `onSurfaceVariant` when not null.
- Buttons row: gap 8, vertical padding 6, `height(IntrinsicSize.Min)`: when more than `TOP_ROWS` teams, `PixelButton(if (all) "Show top 4" else "Show all ${teams.size}", …, Modifier.weight(1f).fillMaxHeight(), style = Secondary, shorter = listOf(if (all) "Top 4" else "All ${teams.size}"))`; then `PixelButton("Open", onOpen, Modifier.weight(1f).fillMaxHeight(), style = Primary, spokenText = "Open ${t.name}")` (gold: the card's one main action). With 4 teams or fewer "Open" is alone and takes the row.
- `all` is `rememberSaveable(t.id)` as today.

- [ ] **Step 1: Write the failing tests**
```kotlin
@Test fun eventSpritesShrinkThenWrap() {
    assertEquals(TourSprites(34, 5, false), tourSprites(tourSpriteRoom(355f, 1f)))  // 411dp: card inner 355
    assertEquals(TourSprites(28, 3, false), tourSprites(tourSpriteRoom(304f, 1f)))  // 360dp: inner 304
    assertEquals(TourSprites(28, 3, true), tourSprites(tourSpriteRoom(304f, 1.3f)))
}
@Test fun sixSpritesFillTheirRoomExactly() {
    assertEquals(229f, 6 * 34f + 5 * 5f); assertTrue(tourSprites(228f).size == 28)
    assertEquals(183f, 6 * 28f + 5 * 3f); assertTrue(tourSprites(182f).wrap)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.meta.EventCardTest"`; compile errors.

- [ ] **Step 3: Implement `EventCard.kt`**

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Meta: event card with Open as the main action and sprites that fit 360dp` (body: "No test changed on purpose.").

---

### Task 5: Watchlist rows and the team dropdown everywhere (frame 53; M10, M11, M12, Q96, Q97)

**Files:**
- Modify: `meta/WatchlistUi.kt` (lines 86–157: the picker, note, rows, rule item, `WatchCard`), `teams/TeamPicker.kt` (`TeamChoiceRow`; delete `teamsFitAsChips` and `CHIP_GAP`)
- Test: `test/feature/teams/TeamLabelTest.kt` (delete `chipsOnlyWhenOneRowHoldsThem` and its `fits` helper only); create `test/feature/meta/WatchRowsTest.kt`

Today (code): `TeamChoiceRow` shows a chip per team when they fit one row, else `PickerField("Team", …)` opening `ActionSheet("Choose a team", …)`. The Watchlist shows `TeamPickerRow`, `HonestyNote(WATCH_NOTE)`, one `PixelCard` per threat (`WatchCard`: sprite, cardTitle name, percent or "#n", `TrendWord`, "New on list" badge, answer `StatusBadge` with cross for BAD and warn otherwise, "Find fixes" shorter "Fixes" spoken "Fixes for X"), two per row on Expanded, then `HonestyNote(WATCH_RULE)`.

**Interfaces:**
- Consumes: `answerText(answers): Pair<String, StatusTone>` (`Watchlist.kt:116`), `WatchRow`, `MoverRow`, `usageValueText`, `percentText`, `TrendWord`, `MetaBox` (Task 1), `Body(text, modifier)`, `teamLabel`.
- Produces:
  - `internal fun watchValueText(m: UsageMon, rankOnly: Boolean): String` = `"#${m.rank}"` plus `" · " + percentText(m.usage)` unless rankOnly (Q96 b keeps rank and share).
  - `@Composable private fun WatchRowItem(row: WatchRow, data: GameData, trend: MoverRow?, isNew: Boolean, rankOnly: Boolean, onOpen: () -> Unit, onFixes: () -> Unit, modifier: Modifier)` (replaces `WatchCard`).
  - `TeamChoiceRow(names, selected, onSelect, modifier)` and `TeamPickerRow(…)`: signatures unchanged; always the dropdown.

Look (html 53-watchlist; Q97 a: the dropdown on every screen):
- Dropdown: `PixelSurface` c4, raised slab (`outline` edge, `pokiColors.raisedFill`), `onClick` opens the sheet, Row min 48, padding 0 12, gap 12: "Team" body `onSurfaceVariant` · the selected name (or "Choose a team") body `FontWeight.Medium` (weight 1, 1 line, ellipsis) · `PixelIcons.chevronDown` 16 dp. Spoken "Team: <name>"; `onClickLabel` "Choose a team". The sheet is today's `ActionSheet("Choose a team", names.mapIndexed { i, n -> choiceAction(n, i == selected) { onSelect(i) } })`.
- Watchlist order after the header: dropdown, `Body(WATCH_NOTE, Capped)`, then the rows, all inside one `MetaBox(Capped, vertical = 0.dp)`; Expanded puts two rows side by side per line (chunked by 2, gap 12).
- Row: min 72 (Pro `spriteRowMin`), gap 10, a 1 dp `outlineVariant` line between rows; the row (not the button) is clickable `onClickLabel = "Open ${threat.label}"`: sprite 40 (`listSprite`, never shiny) · Column (weight 1, gap 2): a FlowRow (gap 6, centre) of the name (body `SemiBold`, `breakAfterHyphen`, `realName`), `watchValueText(…)` in `numberDense` `FontWeight.Normal` `onSurfaceVariant`, the `TrendWord` when there is one, and `StatusBadge("New on list", PixelIcons.sparkle, StatusTone.NEUTRAL)` when new; then a Row gap 6: `PixelIcon(if (tone == StatusTone.BAD) PixelIcons.cross else PixelIcons.warn, null, size = 14.dp, tint = if (tone == StatusTone.BAD) colorScheme.error else pokiColors.warning)` and the answer text (body `FontWeight.Medium` `onSurface`; "No answer" stays, M12) · `PixelButton("Find fixes", onFixes, style = Secondary, shorter = listOf("Fixes"), spokenText = "Fixes for ${threat.label}")`.
- Delete the visible `item(key = "rule") { HonestyNote(WATCH_RULE, …) }` (Task 1 put the rule in the sheet). `WATCH_RULE` stays declared.
- States (Loading skeleton, No teams "No teams yet" / "Make a team to see its watchlist." with "New team", NoUsage, Problem, empty team "Add Pokémon to … to see its watchlist.", "No gaps found" with `WATCH_EMPTY`) and `FixesSheet` keep their words and code.

- [ ] **Step 1: Write the failing tests; delete the chip test**

Delete `TeamLabelTest.chipsOnlyWhenOneRowHoldsThem` and the private `fits` helper (imports it alone used go too). `WatchRowsTest`:
```kotlin
@Test fun smogonRowsKeepRankAndShare() = assertEquals("#1 · 41.4%", watchValueText(mon("garchomp", 1, 0.414), rankOnly = false))
@Test fun liveRowsShowRankOnly() = assertEquals("#3", watchValueText(mon("garchomp", 3, 0.0), rankOnly = true))
@Test fun theRuleMovedIntoTheSheet() {
    val src = File("src/main/java/app/pokihelp/feature/meta/WatchlistUi.kt").readText()
    assertEquals(2, Regex("notes = listOf\\(WATCH_RULE\\)").findAll(src).count())
    assertFalse("HonestyNote(WATCH_RULE" in src)
    for (s in listOf("New on list", "Find fixes", "\"Fixes\"", "Fixes for ", "WATCH_NOTE", "WATCH_EMPTY", "No gaps found", "Make a team to see its watchlist.", "to see its watchlist.", "Its usual set: ", "Find counters"))
        assertTrue(s, s in src)
}
@Test fun teamChoiceIsAlwaysADropdown() {
    val src = File("src/main/java/app/pokihelp/feature/teams/TeamPicker.kt").readText()
    assertFalse("PixelFilterChip" in src || "teamsFitAsChips" in src)
    assertTrue("Choose a team" in src)
}
```

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.feature.meta.WatchRowsTest" --tests "app.pokihelp.feature.teams.TeamLabelTest"`.

- [ ] **Step 3: Implement the dropdown and the Watchlist rows**

- [ ] **Step 4: Run Step 2, expect PASS; then `WatchlistTest`, `LiveUsageScreensTest` (unchanged), the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Meta: one-card watchlist rows; the team choice is a dropdown everywhere` (body: "Deleted on purpose: TeamLabelTest.chipsOnlyWhenOneRowHoldsThem (the chips are gone, Q97). The dropdown also changes Stat tiers, Counters, Replay, the tracker, the planner and the match log.").

---

### Task 6: Teams list (frame 30; M13, M14, Q100)

**Files:**
- Modify: `teams/TeamsScreen.kt` (`teamListItems` 81, the actions row 206–213, the group header 254–255, the `TeamCard` call 258–261), `teams/TeamDataUi.kt` (`FolderHeader` 126 only), `ds/components/TeamCard.kt`
- Test: create `test/core/designsystem/components/TeamCardSlotsTest.kt`, `test/feature/teams/TeamsEverythingPlacedTest.kt`

Today (code): actions row = "New team" (Primary, plus, shorter "New") and "Best 6" (Secondary, sparkle), or "Paste" (spoken "Paste team") when there is no team; the header's More (phase 1, `MoreInTopBar`) opens the menu. Groups: `FolderHeader` (eyebrow `SectionHeader` + "N teams" + more button) or `SectionHeader("My teams")`. `TeamCard`: c6 raised slab, cardTitle name (2 lines, `shortenKeepingTail`), the more button, six slots `floor((w − 30) / 6)` ≤ 48 dp, gap 6; empty slots are silhouettes.

**Interfaces:**
- Produces:
  - `internal const val EMPTY_SLOT_NAME = "Empty slot"` (`TeamCard.kt`; `teamListItems` uses it)
  - `internal fun teamSlotDp(innerDp: Float): Int` = `minOf(44, floor((innerDp - 40) / 6).toInt())` (five 8 dp gaps)
  - `internal fun cardSlots(members: List<TeamMember>): List<TeamMember?>`: exactly 6; null for a member named `EMPTY_SLOT_NAME` with no sprite and for each missing slot
  - `@Composable internal fun TeamsGroupHeader(title: String, count: Int?, onOptions: (() -> Unit)?, optionsLabel: String?, modifier: Modifier = Modifier)` in `TeamDataUi.kt`; `FolderHeader(folder, count, onOptions)` keeps its signature and calls it.
  - `TeamCard(name, score, members, modifier, onClick, trailing)`: signature unchanged.

Look (html 30-teams-list; M14, Q100 a):
- Actions row (ACTIONS_MAX 420 stays), gap 8, `height(IntrinsicSize.Min)`, both buttons `Modifier.weight(1f).fillMaxHeight()`: `PixelButton("New team", onNew, icon = PixelIcons.plus, shorter = listOf("New"))` (Primary, gold) and `PixelButton("Best 6", best, style = Secondary, icon = appIconVector(IconMeaning.BestSix))` (the crown, M14), or with no team `PixelButton("Paste", onImport, style = Secondary, icon = PixelIcons.copy, spokenText = "Paste team")`. The frame's third button (a boxed More in the row) is **not** added: the header's More stays (phase 1, `TopBarFitTest`), opening the same sheet.
- Group header: Row min 40 (No folder: 36), top padding as today, vertical centre: title body `SemiBold` (Inter, not the pixel eyebrow, M14; weight 1, `semantics { heading() }`) · `"1 team"` / `"$count teams"` body `onSurfaceVariant` · when `onOptions` an unboxed `PixelIconButton(ShareIcons.more, optionsLabel, onOptions, Modifier.offset(x = 12.dp))`. "My teams" (no folders) uses the same header without count or button. "No folder" has no button, as today.
- Card: raised slab, `PixelShapes.c8`, `pokiColors.raisedFill`, outline edge, padding 12 start/end, 8 top, 12 bottom, gap 6. Title row gap 4: name as today (cardTitle, 2 lines, `shortenKeepingTail`), score as today, then [trailing]. The Teams list passes an unboxed `PixelIconButton(ShareIcons.more, "Options for ${t.name}", …, Modifier.offset(x = 12.dp))` (the title row is as tall as the 48 dp button; no negative vertical margin).
- Sprite row: gap 8, `teamSlotDp(inner)` (355 → 44 at 411 dp, 304 → 44 at 360 dp), one tile per `cardSlots(members)` entry: a filled one is `SpriteSlot(spriteId, primaryType, slot.dp, shiny = it.shiny /* once set builder 3 Task 6 is in */, contentDescription = null)`; null is a "+" tile: a `slot.dp` box, c4, `colorScheme.background` fill, 1 dp `outlineVariant` solid edge, `PixelIcons.plus` 12 dp in `onSurfaceVariant` centred. The tile is decorative: no click and no semantics of its own; the card's tap opens the team and the card still speaks every member's name (today's `contentDescription`).
- Unreadable note, empty state, error state, the sheets (team: Rename, Duplicate, Move to folder, Delete "You can undo it right after."; folder: Rename folder, Delete folder "Its teams move to No folder. You can undo it right after.") and the Expanded two-column grid keep their words and code.

- [ ] **Step 1: Write the failing tests**

`TeamCardSlotsTest`:
```kotlin
@Test fun slotsAre44UntilTheCardIsNarrow() {
    assertEquals(44, teamSlotDp(355f)); assertEquals(44, teamSlotDp(304f))
    assertEquals(43, teamSlotDp(302f)); assertEquals(36, teamSlotDp(256f))
}
@Test fun cardSlotsPadToSix() {
    val a = TeamMember("garchomp", "dragon", "Garchomp"); val e = TeamMember(null, "normal", EMPTY_SLOT_NAME)
    assertEquals(listOf(a, null, a, null, null, null), cardSlots(listOf(a, e, a)))
    assertEquals(6, cardSlots(List(7) { a }).size)
}
```
`TeamsEverythingPlacedTest`: read `TeamsScreen.kt`, `TeamDataUi.kt`, `TeamCard.kt` as one text and assert each of these is in it: `"New team"`, `"New"`, `"Best 6"`, `"Paste"`, `"Paste team"`, `"More: "`, `"Rename"`, `"Duplicate"`, `"Move to folder"`, `"Delete"`, `"You can undo it right after."`, `"Rename folder"`, `"Delete folder"`, `"Its teams move to No folder. You can undo it right after."`, `"couldn't be read. They are kept and not changed."`, `"No teams yet"`, `"Build a team of six, or paste one from Showdown, and see its weak spots."`, `"My teams"`, `"No folder"`, `"1 team"`, `" teams"`, `"Options for "`, `"Options for folder "`, `"Untitled team"`, `"Teams couldn't be read"`, `"shortenKeepingTail("`, `"IconMeaning.BestSix"`, `"EMPTY_SLOT_NAME"`; and that `TeamCard.kt` has no `PixelShapes.c6`.

- [ ] **Step 2: Run, expect failures** — `--tests "app.pokihelp.core.designsystem.components.TeamCardSlotsTest" --tests "app.pokihelp.feature.teams.TeamsEverythingPlacedTest"`.

- [ ] **Step 3: Implement the card, header and actions row**

- [ ] **Step 4: Run Step 2, expect PASS; then `TeamCardNameTest`, `TeamsMenuTest`, `TeamFoldersTest`, `HomeLogicTest`, `TopBarFitTest` (unchanged), the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Teams: list cards with 44dp sprites and decorative + tiles; crown Best 6; Inter folder headers` (body: "No test changed on purpose." and, if set builder 3 Task 6 was in, "Keeps TeamMember.shiny on the new sprite row.").

---

### Task 7: Meta assembly, fixed tabs, cleanup and the everything-placed guard (frames 50–53; M5)

**Files:**
- Modify: `meta/MetaScreen.kt` (tab row 139, the width block 142–147, `UsageTab`, `MoversTab`, `LiveMoversTab`, `TeamsTab`; delete `moverCard`, private `EventCard`, `TOP_ROWS`), `meta/MetaUi.kt` and `meta/MetaLogic.kt` (deletions only, see Step 3)
- Test: create `test/feature/meta/MetaEverythingPlacedTest.kt`; `test/feature/meta/UsageRowFitTest.kt` only if Step 3 deletes `usageRowStyle`

**Interfaces:**
- Consumes: Task 1 (`UsageHeader(…, second, notes)`, `LiveRanksHeader`, `TournamentHeader`), Task 2 (`usageRowFit`, `MetaUsageRow`, `usageSetLine`, `AskForTopSets`), Task 3 (`heroOf`, `TopRiserHero`, `moverSection`), Task 4 (`MetaEventCard`).

Assembly:
- `PixelTabRow(META_TABS, tab, { tab = it })` (fixed, M5; phase 1 squeezes before it scrolls).
- Width block: `content = minOf(maxWidth, MaxContentWidth) - screenPadding() * 2`; pass `content.value` and `fontScale` down; usage rows use `usageRowFit(content, fontScale)`, mover cards `content - 2 * Dense.cardPad`.
- `UsageTab(s, data, …)`: `AskForTopSets(data, s.doubles)` first (only this tab asks, Q89; Watchlist keeps its own call); header `s.live?.let { LiveRanksHeader(it.updated, s.doubles, checking, onCheck) } ?: UsageHeader(s, checking, onCheck)`; today's search bar ("Search ${rows.size} Pokémon", clear) and "No Pokémon match \"…\"."; rows `MetaUsageRow(r, usageSetLine(r.mon, data), fit, { onOpen(r.id) })` with a `PixelDivider` above every row but the first, each `Capped`.
- `MoversTab` (Smogon): `UsageHeader(s, checking, onCheck, second = compareMonth(f) ?: "Only one month of numbers so far.")`; `compareNote(f)?.let { Body(it, Capped) }`; empty: "No big changes since last month."; else `heroOf(m)` → `TopRiserHero(hero.row, live = false, …)`, then `moverSection("rising", "Rising", rest.rising, …, showRank = false, none = if (hero != null) null else "None this month.")`, `"falling"` (`"None this month."`), `"new"` (`showRank = true`, `"None this month."`).
- `LiveMoversTab`: `LiveRanksHeader(m.updated, doubles, …)`; `Body(liveCompareText(m.since), Capped)`; empty "No big changes on the ladder since then."; hero with `live = true`; sections with `LIVE_NONE` ("None since then.") as above.
- `TeamsTab`: unchanged states; `TournamentHeader(file, events.size, checking, onCheck)`; cards `MetaEventCard(t, data, writing, { team -> onCopy(t, team) }, { onOpen(t.id) }, Modifier.weight(1f))`, two per row on Expanded.
- Keep `shown = container.meta::shownUsage` and `watchUsage = { d -> container.meta.bestUsageFlow(data, TOP_THREATS).map { it.of(d) } }` exactly (LiveUsageScreensTest).

- [ ] **Step 1: Write `MetaEverythingPlacedTest` (failing until wired)**

Read `MetaScreen.kt`, `MetaSourceHeader.kt`, `UsageRows.kt`, `MoverRows.kt`, `EventCard.kt`, `WatchlistUi.kt`, `MetaUi.kt` as one text `src`. Assert each is in `src`: `"Search ${'$'}{rows.size} Pokémon"`, `"No Pokémon match"`, `"No big changes since last month."`, `"No big changes on the ladder since then."`, `"None this month."`, `"None since then."`, `"Only one month of numbers so far."`, `"Top riser"`, `"Rising"`, `"Falling"`, `"New"`, `"Usage"`, `"Change"`, `"Show Doubles"`, `"Show top 4"`, `"Show all "`, `"Top 4"`, `"All "`, `"Open "`, `"About this data"`, `"Check now"`, `"Checking"`, `"Checking…"`, `"Updated "`, `"Source"`, `"Open the source: "`, `"LiveSourceBlock("`, `"AskForTopSets("`, `"usageSetLine("`, `"compareNote("`, `"compareMonth("`, `"liveCompareText("`, `"tournamentLine("`, `"hiddenTeamsNote("`, `"copySpoken("`, `"teamSpoken("`, `"recordText("`, `"answerText("`, `"safeLink("`, `"SAMPLE_LABEL"`, `"meta::shownUsage"`, `"bestUsageFlow("`. For each of `LADDER_NOTE`, `RANK_ONLY_NOTE`, `SP_NOTE`, `WATCH_NOTE`, `WATCH_RULE`, `WATCH_EMPTY`, `LOAD_TITLE`, `LOAD_BODY`, `NO_MONTHLY_TITLE`, `NO_MONTHLY_BODY`, `DOUBLES_ONLY`, `SINGLES_TEAMS_BODY`, `LIVE_NONE`: `Regex("\\b$name\\b").findAll(src).count() >= 2` (declared and used). Assert `"scrollable = true"` is not in `MetaScreen.kt` and `"PixelTabRow(META_TABS"` is.

- [ ] **Step 2: Run** — `--tests "app.pokihelp.feature.meta.MetaEverythingPlacedTest"`; expect FAIL (`AskForTopSets(`, `"scrollable = true"`).

- [ ] **Step 3: Wire the tabs, then delete what has no caller left.** For each of `UsageRowItem`, `UsageRowPlan`, `usageRowPlan`, `Sparkline`, `ShareBar`, `TourTeamRow` (`MetaUi.kt`) and `UsageRowStyle`, `usageRowStyle`, `usageRowSpark` (`MetaLogic.kt`): run `git grep -n "<name>" -- app/src/main`; delete it only when nothing outside its own file uses it (Home still does until phase 4 merges; `ShareLineRow`, `glueShortTail` and `pickSource` stay, they are used). If `usageRowStyle` goes, delete `UsageRowFitTest.stylePerScreen` and `noNameBreaksAWord` with it (Task 2's tests cover the new row) and name them in the commit body.

- [ ] **Step 4: Run Step 2 plus `LiveUsageScreensTest`, `LiveEverywhereTest`, `LiveThreatsTest`, `UsageRowFitTest`, `MetaLogicTest`; expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Meta: fixed tabs; Usage, Movers and Teams use the new rows, hero and event cards` (body names every deleted piece, every piece kept for Home, and any test deleted with deleted code).

---

### Task 8: Full gate and the 06-meta-teams pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p7`).

- [ ] **Step 1: Run the full gate on `redesign-p7` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (list the tests added above); the debug APK builds; lint 0 errors and no warning or hint beyond the baseline of 17 warnings and 4 hints (compare `app/build/reports/lint-results-debug.txt` with the last gate's report; if another phase or set builder work merged into `redesign` meanwhile, its gate's counts are the baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows only: `LiveUsageScreensTest.liveCreditAndDateFitASmallPhone` (Task 1), `TeamLabelTest` (one test and its helper deleted, Task 5), `UsageRowFitTest` (tests added; two deleted only if Task 7 deleted `usageRowStyle`), and new test files. The guards in Global Constraints are unchanged. `git diff redesign --stat` lists no file outside `feature/meta`, `feature/teams/{TeamsScreen,TeamDataUi,TeamPicker}.kt`, `ds/components/TeamCard.kt`, `feature/pro/ProUi.kt` and their tests. If set builder 3 Task 6 is in `redesign`, `TeamMember.shiny` is still passed in the new sprite row.

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`. Make sure at least two saved teams exist (one with fewer than six Pokémon, one in a folder) and live ranks are shown (online).
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture to `<scratchpad>\p7\<frame>-<setup>.png` (`adb exec-out screencap -p`):
   - `50-usage` (live; wait for the set lines), `51-movers` (hero and the Rising card), `52-teams`, `53-watchlist`, `30-teams-list`.
   - `source-sheet`: the About this data sheet from the Usage header.
3. Undrawn states, 411 dp light and dark only: Usage on Smogon (airplane mode with live data older than 7 days, or after clearing app data offline) and on Sample if reachable; Usage while sets load (name lines only); Usage search with no match; Movers with Falling and New, live movers if 7 days of snapshots exist (else say not reachable); Meta loading and "Meta data couldn't load"; "No monthly numbers for this format"; Teams tab in Singles ("Show Doubles"); an event card with "Show all" opened; Watchlist states (no teams, empty team, no gaps, a row with "No answer"), the Fixes sheet, the team dropdown's sheet; Teams list empty, with folders, the team and folder sheets, Expanded width (`adb shell wm size 1280x800` and back with `wm size reset`), Pro mode Usage and Teams list (Settings → Pro mode).
4. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p7` merges into `redesign`, open every picture from Step 3 (light, dark, 360 dp, 1.3×) and look for: a blank area where content should be (a card, hero or row that took the whole screen); a control squashed to a thin bar or sliver (the event buttons, the dropdown, the actions row, the value column); text cut off or overlapping (the live credit beside the info button, names next to the value column); a 48 dp target that drew smaller (copy, info, more buttons); a "+" tile that looks like a button. Scroll each Meta tab and the Teams list to its end once at 360 dp × 1.3×. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed; what differs from the frames and why (one header form with an info button on every tab, Q95/M8; the frame's in-row More kept in the header, phase 1; no −4 dp header margin; Smogon value column and live "▲ 4" added, Q91; live hero without percent or line, Q92; the rule in the sheet, Q96; set builder overlap); the tests changed or deleted on purpose; which old meta pieces were kept for Home; test and lint counts; the request count check (Q89); the smoke check's findings and fixes; the pictures. Do not claim a setup was checked if its picture was not taken.
