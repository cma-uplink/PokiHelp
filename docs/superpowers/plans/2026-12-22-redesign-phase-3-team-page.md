# Wardeko redesign, phase 3: the Team page and the set pickers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Team page takes the design of folder `02-team-page` (a one-row member strip that shrinks on scroll, six tabs in one row, the grade as the Summary's hero, grouped threats, two-column Defense cells, Offense step bars, the Speed and Damage reflow, the member editor's pinned header) and the editor gets the set builder's group F pickers (move sort, filters, row marks, description search, coverage strip; ability cards; item and nature pickers; duplicate moves blocked; Mega and shiny toggles in the pinned header). Nothing the page shows today, and nothing set builder plans 1–3 added, is dropped.

**Architecture:**
- Everything lives in `feature/teams/page/*` and `feature/teams/brainui/*`, plus small changes in `feature/teams/TeamSheets.kt`, `feature/teams/TeamEditorViewModel.kt` and `brainui/SuggestedItems.kt` (see "Shared files").
- Task 1 adds the small pieces every tab needs (Against value and source, hero band colour, the shrink rule, an inline expander, the usage source line) and the guards that keep set builder pieces placed. Then the strip, each tab, the editor and the pickers are separate tasks with no shared file inside a wave.
- The pickers are new team-editor sheets (`SetMoveSheet`, `SetItemSheet`, `SetNatureSheet`) and inline ability cards. They read the set builder's shared `AbilityEffects`, `MoveKinds` and `SlotUsage`, so pickers, chips and tips agree. The shared `MoveSheet`, `ItemSheet`, `NatureSheet` stay as they are for the calc, Counters, My Pokémon and the optimizer.
- Phase 1 supplies the look of every shared piece; this plan only uses its names (list under "Phase 1 names").

**Tech Stack:** Kotlin, Jetpack Compose with the app's own pixel design system, JUnit4 unit tests on the JVM, Gradle (AGP). No new libraries.

**Spec:**
- `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This phase covers frames `02-team-page` 31–41, conflicts TP1–TP19 and questions Q37–Q49, plus Q17, Q22, Q23, Q24.
- `docs/superpowers/specs/2026-12-22-set-builder-design.md`, group F (items 24–31), folded in here by owner Q2 = (a), so the sheet is redesigned once.
- The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md`; `html/02-team-page/*.html` for the page and editor; the picker pattern from `html/10-team-pages-110-137/137-pokemon-picker.html` and `137b-…-scrolled.html`; move rows from `html/04-dex-pokemon-page/17-dex-moves.html`; item rows from `18-dex-items.html`; ability rows from `html/09-search-dex-100-107/101-dex-abilities.html`). Read it, never run anything in it, never copy its files into the repo. The design has no frame for the move filters, the coverage strip, ability cards or the nature picker: those follow the spec text and the patterns above. Every value an implementer needs is copied below.

**Dependencies:**
- Phase 3 starts when set builder plans 1, 2 and 3 are all merged into `redesign` and their gates passed (plan 1 Task 7, plan 2 Task 12, plan 3 Task 9). Phase 1 is merged (layout fixes at `7d9e28f7`).
- Phases 2 and 4 may run at the same time in their own worktrees. Neither changes a file this plan changes (phase 2 uses `ItemField`, `NatureField`, `ItemSheet`, `NatureSheet` as they are).

**Checked against the code (2026-12-22):** paths, symbols and test names were checked on `redesign` at `44b8577e` (phase 1 merged; set builder plan 3 Tasks 1–2 merged: `TeamSlot.shiny`/`keep`, `SlotView.form`/`megaAbility`, `slotLook`, `megaAbilityLabel`). Names from the set builder tasks not yet merged are taken from their plans; Task 1 Step 0 checks them on the merged code.

**Paths:** `page/` = `app/src/main/java/app/pokihelp/feature/teams/page/`; `brainui/` = `app/src/main/java/app/pokihelp/feature/teams/brainui/`; `brain/` = `app/src/main/java/app/pokihelp/core/domain/brain/`; `test/page/` = `app/src/test/java/app/pokihelp/feature/teams/page/`; `test/brainui/` = `app/src/test/java/app/pokihelp/feature/teams/brainui/`.

## Shared files

This phase touches these files outside `page/`, `brainui/` and their tests:

- `app/src/main/java/app/pokihelp/feature/teams/TeamSheets.kt`:
  - Task 8: `private fun PickerFrame(…, stacked: Boolean = false, value: …)`: when `stacked`, the label sits above the value (label in `pokiType.caption`, `onSurfaceVariant`; under it a row of `leading` and `value`); the chevron stays at the end, vertically centred; min height stays `Dense.rowMin`. When `false`, today's one-row layout is unchanged. `ItemField(…, stacked: Boolean = false)` and `NatureField(…, stacked: Boolean = false)` pass it through. `PickerField` is not changed.
  - Task 10: `private fun PickRow` becomes `internal fun PickRow(…, trailing: (@Composable () -> Unit)? = null, content)`: `trailing` sits after the content column, vertically centred; null keeps today's row.
  - `ChromeCaseTest` reads this file: add no `.uppercase()`.
- `app/src/main/java/app/pokihelp/feature/teams/TeamEditorViewModel.kt` (Task 11 only): `onMove` refuses a move already in another place.
- `brainui/SuggestedItems.kt` (Task 11 only): `ColumnScope.SuggestedItems(data, state, index, skip: Set<String> = emptySet(), onPick)`; rows whose item is in `skip` are left out. Callers without `skip` are unchanged.

Not touched: `ui/PokiHelpAppUi.kt`, `core/designsystem/*`, `core/domain/*`, `feature/calc/*`, `feature/home/*`, `feature/teams/TeamEditorScreen.kt` (it still passes the sheet its per-species `mostUsed`; it stays passive), `feature/teams/history/*`, `feature/pro/ProUi.kt` (only used), `brainui/SlotTipsCard.kt` (placed, not changed).

## Phase 1 names (as built)

`StatusBadge(text, icon, tone, modifier)` and `GuessTag(modifier)` in `core/designsystem/components`; `SampleTag(modifier, label)` in `brainui/BrainUi.kt`; `SourceLine(label, source, url, modifier, dataRegulation, selectedRegulation, format = LocalFormatName.current)` in `feature/pro/ProUi.kt` and `DataSourceLine(source, dataRegulation, selectedRegulation, modifier, url, collapsed, details, label, format)`, which draw the live credit as the linked two-line block when the source starts with `"$BATTLE_DATA_CREDIT · updated "`; `AppIcon(meaning, contentDescription, modifier, size)`, `appIconVector(meaning)`, `AppIconSize.header` (32 dp); `PixelCard(modifier, color, selected, onClick, kind, band, chevron)` with `CardKind.Hero` (c8, 5 dp band); `CardHeader(title, modifier, actions)`; `PixelDivider()`; `ActionSheet(title, actions, onDismiss)`, `SheetAction`, `choiceAction(label, selected, icon, detail, onClick)`; `MoveRow(name, type, category, power, accuracy, pp, modifier, onClick)` (min 48 dp; 32 dp category tile, 12 dp gap, three 36 dp number columns) and `MoveListHeader(modifier)`; `PixelIconButton(icon, contentDescription, onClick, modifier, selected, enabled, pressed, container, boxed = true)`; `PixelFilterChip(label, selected, onClick, modifier, enabled, pressed, leading, opensList, role)`; `PixelSearchBar(query, onQueryChange, placeholder, …)`; `PixelBottomSheet(onDismissRequest, modifier, title, content)` (a `title` adds the title row with a close X); `TypePickerSheet(selected, max, onDone)`; `PixelTabRow(tabs, selected, onSelect, modifier, scrollable)`; `SectionHeader(text, modifier, icon, trailing)`; `PixelButtonSize.Compact`; `pokiType.numberMid`; `pokiColors.value`, `pokiColors.track`; `PokiMotion.tabFadeMs` (150); `Motion.glideMs` (200); `MaterialTheme.scales.ko` (`KoBand`); `Sprites.hero` (56 dp). If a name differs, use the code's name; never add a second one.

## Consumes from the set builder (plans 1–3, merged before this phase)

- Plan 1: `AbilityEffects.powerMultiplier(abilityId, move, user)`, `.boostLabel(abilityId, move)` (`"Mega Launcher ×1.5"` or null; null for Adaptability), `.typeAfterAbility(abilityId, move)`; `MoveKind`, `MoveKinds.of(move)`; `BrainThreats(slots, short, line, isSample, fromTeams, liveUpdated)`, `gradedAgainst(t: BrainThreats)`, `brainThreatsLabel(t: BrainThreats)`, `SummaryPart.threats`, `GradeCard(…, threats: BrainThreats? = null)`; the tips Guess row and sources footer; `useAll(current, changes, keep)`.
- Plan 2: `SlotUsage(moves, abilities, items, natures, spreads, live, source, pairingGuessed)`; `SlotRole`, `roleOf(moves, species, usage, doubles)`; `POPULAR_SHARE` (0.30); `NO_USAGE_TEXT` (`"No usage data for this Pokémon yet"`); `LoadSheetSets(slot, data)` called by `PokemonSheetContent` (the Team page's one on-open fetcher); per-species `mostUsedFor`; `TeamEditorActions.onKeep(slot, place, on)` and the `PixelFilterChip("Keep", …)` after each filled move row; `SuggestedItems` usage rows; the tips card (`SlotTipsCard`) with "Popular set", "Your set vs popular", the tournament block (`tournamentHeadline`, `tournamentMoveLine`), "Why players use it", "Show 3 options", "Rebuild from scratch", `tipsSources(…)`.
- Plan 3: `TeamSlot.shiny`, `TeamSlot.keep`; `SlotView.form`, `.megaAbility`, `.stones` (own stones), `.stoneNote`; `SlotLook`, `slotLook(view, own)`; `megaAbilityLabel(ability)` and the locked Mega chip with "Before it Mega Evolves"; `LocalSlotShiny`; `TeamEditorActions.onShiny(slot, on)`; `IconMeaning.Shiny`; `itemsForSlot(items, stones, own, held)`; `megaInfo(data, slots)` / `MEGA_INFO`; `MemberRow(…, shiny)`; `DamageTab.Choice(label, species, shiny, onClick)`; `battleAbility(slot, form)` (existing, `brain/MemberFacts.kt`).

## Global Constraints

- **Branch:** each task runs on its own branch off `redesign` (one git worktree per parallel task) and is merged back in wave order. No push, merge to `main`, tag, release or version change.
- **Libraries and data:** none added; no new data source.
- **Never drop information.** Left to do stays (Q39); Damage keeps both attack lists, the speed sentence, setters, assumed notes, Open calc, the damage note and Undo changes (Q47); Speed keeps the member stat cards (Q45); Threats keeps a Handled group with answer counts and the only-answer and assumed lines (Q43); Defense keeps the ability note and the Open rule (Q42); Offense keeps the Guess row (Q44); the editor keeps Stat Points, the Level card and the tips card after Moves (Q49).
- **Set builder pieces stay placed:** the Mega form header (`slotLook`), the locked Mega ability chip, the shiny toggle and `LocalSlotShiny`, the Keep chips, the tips card with every part, the on-open fetch (`LoadSheetSets(` in `PokemonSheet.kt`), the stone note, the 2+ Megas info line. Task 1's `SetBuilderPiecesTest` pins them; every later task keeps it green.
- **Guards stay green and unchanged:** `TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced`, `TeamPageLogicTest.everythingTheOldEditorHeldIsInAMenu`, `LiveEverywhereTest` (as plan 2 left it), `LiveThreatsTest`, `TeamPartsTest`, `MostUsedTest`, `SummaryPartTest`, `DefensePartTest`, `EditorBrainLogicTest.gradeViewForFullAndPartialTeams`, `SlotLookTest`, `KeepLocksTest`, `TipsCardLogicTest`, `SheetLiveFetchTest`, `SlotUsageSourceTest`, `PickerLogicTest`, `CalcHandOffTest`, `SetAdviceTest`. Keep every string the first guard looks for in `page/` (`HitPips(`, `Attacks(`, `StatGrid(`, `SlotTipsCard(`, `GradeCard(`, `Fixes(`, `SuggestPokemonButton(`, `UndoButton(`, `ItemSheet(`, `NatureSheet(`, `MoveSheet(`, `SuggestedItems(`, …): the new pickers' names contain the old ones, so the unchanged guard still sees each picker placed.
- **The page stays passive:** no fetch outside plan 2's `LoadSheetSets`; no `rememberBestUsage(…, fetch = …)` in `TeamEditorScreen.kt`. No new file in `page/` contains the text `loadLiveSets` or `loadWhenRanked`, not even in a comment (`LiveEverywhereTest` lists the files that do).
- **Live data:** names source and date; the credit stays verbatim, `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/` (`SourceLine` draws it). Smogon only as a whole fallback: where the live credit sits, the fallback shows the Smogon line, and sample numbers the Sample tag (Q17). Pickers read "Top 20" (Q17); `foesLabel` stays as it is (tests and Home use it).
- **One source per card:** a picker shows only the numbers of the sheet's own usage row (`pickerUsage(used)`, the row the "Most used" chips show), never a second source. A list with usage numbers shows that source and date.
- **Guesses are labelled:** `GuessTag` or the word "Guess"; dashes mean a guess only.
- **Gold** only for the current selection or the one main action. **Status** always glyph + word (the strip's to-do mark is the one exception, Q38: the word is in TalkBack, the count in the grade).
- **Shiny only for the user's own Pokémon:** a foe's set (`own = false`), threats and foe tiles never draw shiny (set builder spec 23).
- **Touch and text:** targets ≥ 48 dp; every height from the design is a minimum (`heightIn(min = …)`), never fixed (Q22). The pixel font only for short labels (≤ 2 words, ≤ 14 characters). Works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Pro mode (sizes from `LocalDenseTokens`).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls: there it either does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. A `fillMaxHeight()` whose parent is bounded by other means (the sheet's root under `ModalBottomSheet`) carries an end-of-line comment `// bounded: <why>`. Task 1's `SetBuilderPiecesTest.fillMaxHeightOnlyUnderABoundedParent` checks `page/` and `brainui/`. JVM tests cannot see layout, so Task 12's emulator smoke check is part of the gate.
- **States without frames (Q23):** loading skeletons, the failed-tab card, "Updating…", save failed and empty states keep their logic and take the new tokens only.
- **Singles (Q24):** same layouts; Doubles-only parts stay hidden as today (Helping Hand, partner jobs, the Spread filter's partner mark); the credit's second line says "Singles" through `LocalFormatName`.
- **Wide screens (Q8):** layouts stay usable; the strip is capped at 560 dp wide and centred; Defense takes up to 4 columns.
- **Line endings:** files are CRLF in the working tree, LF in the index. New files are CRLF. A scripted edit reads with `newline=''` and writes CRLF back, never `\r\r\n`.
- **Comments:** keep existing comments unless the code they describe changes.
- **Gradle** (PowerShell, worktree root): one class `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.page.PagePiecesTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p3-<task>" --console=plain`. At most 3 builders at once. Never a plain `gradlew --stop`. Run integration tests in a separate detached worktree, never in the worktree being merged into (phase 1 ruling).
- **Commits:** at least one per task, style `Team page: one-row strip that shrinks on scroll`, body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch.

## Review Focus

- **A short tab (empty team, Damage with no foe):** the strip must not flicker between full and shrunk when shrinking would end the scroll. Owned by Task 1 (`noShrinkWhenThePageCannotScrollPastIt`); used by Tasks 2 and 8.
- **A Mega holder in the pickers:** STAB, the ability boost and the weaker-stat mark use the Mega's types, ability and stats, never the base's. Owned by Task 9 (`aMegaIsMarkedByItsOwnTypesAndAbility`).
- **A species with no usage (Clawitzer is not in the Smogon file):** the move list sorts by name, Popular is not offered, the item picker has no Top section, recommended natures come from the role alone, and the sheet says why. Owned by Task 9 (`noUsageHidesPopularAndSortsByName`), Task 10 (`noUsageHasNoTopSection`, `recommendedNaturesFollowUsageThenRole`) and Task 8 (`noUsageSaysWhy`).
- **Smogon fallback or Sample:** the credit spot shows the Smogon line or the Sample tag, never nothing. Owned by Task 1 (`smogonAndSampleFillTheCreditSpot`, `theEditorNamesSmogonOrSample`).
- **Duplicate moves:** a move already in another place can't be picked again (picker and view model); an imported duplicate's break goes under its second copy, and a break naming no move is listed after the moves, never lost. Owned by Task 9 (`aMoveIsInOnePlaceAndTeammatesAreNamed`), Task 11 (`aMoveCanBeInOnePlaceOnly`) and Task 8 (`breaksSitUnderTheirMove`).

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Needs |
|---|---|---|
| A | 1 Page pieces, Against in each tab, set builder guards · 9 Picker frame and move picker | set builder plans 1–3 merged |
| B1 | 2 Strip, tabs, header · 3 Summary · 8 Member editor layout | 1 |
| B2 | 4 Threats · 5 Defense and Offense · 10 Item and nature pickers | 1; 10 also 9 |
| B3 | 6 Speed · 7 Damage · 11 Ability cards, pickers wired in, duplicates blocked | 1; 11 also 8, 9, 10 |
| C | 12 Full gate, emulator smoke check, pictures | everything |

No two tasks in a wave share a file. Merge a wave's branches one at a time into `redesign`, running the whole unit-test suite after each merge (in a detached worktree). `PokemonSheet.kt` is changed by Task 1 (one comment), then Task 8, then Task 11; `TeamSheets.kt` by Task 8, then Task 10; `TeamPage.kt` by Task 1, then Task 2, then Task 11 (one call).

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

### Task 1: Page pieces, the Against control inside each tab, set builder guards

**Files:**
- Create: `page/PagePieces.kt`, `test/page/PagePiecesTest.kt`, `test/page/SetBuilderPiecesTest.kt`
- Modify: `page/FoesControl.kt`, `page/TeamPage.kt` (`OpenTab` only), `page/ThreatsTab.kt`, `page/SpeedTab.kt`, `page/DamageTab.kt` (signature and one call each), `brainui/EditorBrainParts.kt` (`ExpandHeader`), `page/PokemonSheet.kt` (one `// bounded:` comment on the root `fillMaxHeight()`)

**Interfaces:**
- Produces:
  - `internal fun foesShort(foes: Foes): String` — `"Top ${ids.size}"` for `Foes.Top`, the team's name for `Foes.Team`.
  - `internal data class SourceParts(val label: String, val source: String, val url: String?)` and `internal fun foesSource(foes: Foes): SourceParts?` — live top list (`updated != null`): `SourceParts(BATTLE_DATA_NAME, sourceLabel(live = true, updated = dateText(updated)), BATTLE_DATA_SITE)`; Smogon (`label != null && usage != null`): `SourceParts(label, usageSourceText(label, usage), null)`; sample (`label == null`): `SourceParts(SAMPLE_LABEL, SAMPLE_LABEL, null)`; a label without usage: `SourceParts(label, label, null)`; `Foes.Team`: null.
  - `@Composable internal fun FoesSource(foes: Foes, modifier: Modifier = Modifier)` — `SourceLine(p.label, p.source, p.url, modifier)` for `foesSource(foes)`, nothing for null.
  - `internal fun usedSource(live: Boolean, source: String): SourceParts` — live: `SourceParts(BATTLE_DATA_NAME, source, BATTLE_DATA_SITE)`; else `SourceParts(source.substringBefore(", ").substringBefore(" · "), source, null)` ("Sample" stays "Sample", so `SourceLine` shows the Sample tag). `@Composable internal fun UsageSourceLine(live: Boolean, source: String, modifier: Modifier = Modifier)` draws it through `SourceLine`.
  - `internal fun toneBand(tone: StatusTone): KoBand?` — GOOD → `SURVIVES`, WARN → `TWO_HKO`, BAD → `OHKO`, NEUTRAL → null; `@Composable internal fun bandFor(tone: StatusTone): Color` = that band's `MaterialTheme.scales.ko.getValue(it).band`, else `colorScheme.outlineVariant`.
  - `internal fun compactHeader(scroll: Int, maxScroll: Int, wasCompact: Boolean, startPx: Int, savedPx: Int): Boolean` — compact stays until the page is back at the top (`scroll > 0`); a full header turns compact only when `scroll >= startPx` and `maxScroll >= startPx + savedPx`.
  - `ExpandHeader(title, summary, open, inline: Boolean = false, onToggle)` — `inline = true`: one row of the title in `pokiType.cardTitle`, then `summary` in `body` `onSurfaceVariant` taking the rest, then the chevron (frame 38 "Conditions  Rain ⌃"); `false` keeps today's look (the tips card uses it).
  - `ThreatsTab(part, updating, against: @Composable () -> Unit, onOpen)`, `SpeedTab(…, against: @Composable () -> Unit, onEdit)`, `DamageTab(…, against: @Composable () -> Unit)`: each draws `against()` first for now; Tasks 4, 6 and 7 move it to its place.
- `FoesControl` draws `PickerField("Against", foesShort(foes), …)` then `FoesSource(foes)`; its sheets do not change. `OpenTab` passes `{ FoesControl(data, foes, metaTeams, choices) }` as `against` (nothing when `data` is null).

- [ ] **Step 0: Check the set builder names on the merged code.** `grep` each name under "Consumes from the set builder" in `app/src/main`. A name that differs: use the code's name in every task of this plan and list it in the commit body. A piece that is missing stops the phase: report it, do not build around it.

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
@Test fun theEditorNamesSmogonOrSample() {
    assertEquals(SourceParts("Smogon", "Smogon, Nov 2026", null), usedSource(false, "Smogon, Nov 2026"))
    assertEquals(SourceParts("Smogon", "Smogon · Reg M-C · Nov 2026", null), usedSource(false, "Smogon · Reg M-C · Nov 2026"))
    assertEquals(SourceParts("Sample", "Sample", null), usedSource(false, "Sample"))
    val live = sourceLabel(live = true, updated = "22 Dec 2026")
    assertEquals(SourceParts("Pokémon Champions Battle Data", live, "https://championsbattledata.com/"), usedSource(true, live))
}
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

- [ ] **Step 2: Write `SetBuilderPiecesTest` (it passes on the merged set builder code; it guards every later task)**

```kotlin
/** The same scan as TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced: placed lines, not definitions, imports or comments. */
private fun placed(dir: String) = File(dir).listFiles()!!.filter { it.extension == "kt" }.flatMap { f -> f.readLines().map { it.trim() } }
    .filterNot { it.startsWith("import ") || it.startsWith("*") || it.startsWith("/") || "fun " in it.substringBefore("(") }
private val page = "src/main/java/app/pokihelp/feature/teams/page"
private val brainui = "src/main/java/app/pokihelp/feature/teams/brainui"
@Test fun everySetBuilderPieceIsStillPlaced() {
    val lines = placed(page)
    val pieces = listOf(
        "slotLook(", "megaAbilityLabel(", "Before it Mega Evolves", "onShiny(", "LocalSlotShiny provides", "LocalSlotShiny.current(", // Mega and shiny
        "onKeep(", "\"Keep\"", "stoneNote", "itemsForSlot(", "megaInfo(", "SlotTipsCard(", // locks, stones, 2+ Megas, tips
    )
    assertEquals(emptyList<String>(), pieces.filter { p -> lines.none { p in it } })
    assertTrue("LoadSheetSets(" in File("$page/PokemonSheet.kt").readText()) // the on-open fetch stays in the sheet
}
@Test fun theTipsCardKeepsEveryPart() {
    val text = File(brainui).listFiles()!!.filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
    val parts = listOf("Popular set", "Your set vs popular", "tournamentHeadline(", "tournamentMoveLine(", "Why players use it", "GuessTag(",
        "Tips are the app's reading of this team.", "tipsSources(", "DataSourceLine(", "NO_USAGE_TEXT", "Show 3 options", "Rebuild from scratch", "useAll(")
    assertEquals(emptyList<String>(), parts.filter { it !in text })
}
/** Global Constraints, layout: fillMaxHeight only where the parent's height is bounded (phase 1 regression). */
@Test fun fillMaxHeightOnlyUnderABoundedParent() {
    val bad = listOf(page, brainui).flatMap { d -> File(d).listFiles()!!.filter { it.extension == "kt" } }.flatMap { f ->
        val src = f.readText()
        f.readLines().filter { ".fillMaxHeight()" in it && "// bounded:" !in it && "IntrinsicSize" !in src }.map { "${f.name}: ${it.trim()}" }
    }
    assertEquals(emptyList<String>(), bad)
}
```
If Step 0 found a string that differs (for example a tips-card heading), use the merged code's string here and name it in the commit body.

- [ ] **Step 3: Run both classes, expect compile failures in `PagePiecesTest` and a failure of `fillMaxHeightOnlyUnderABoundedParent` (the sheet root has no comment yet).**
- [ ] **Step 4: Implement the Interfaces above.** `foesLabel`, `topSetNote` and the `FoesControl` sheets stay as they are. The `PokemonSheet` root gets `// bounded: the sheet's max height is the screen`.
- [ ] **Step 5: Run `PagePiecesTest`, `SetBuilderPiecesTest`, `LiveThreatsTest`, `TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 6: Commit** `Team page: Against reads Top 20 with its source line, inside each tab; set builder pieces guarded`.

---

### Task 2: One-row strip that shrinks, six tabs in one row, pinned header (frames 31, 32, 31 at 360 dp and 1.3×)

**Files:**
- Modify: `page/TeamCards.kt` (the 3×2 grid, `SlotCard`, `cardNameStyle`, `nameScales`, `stripShown`, `COLUMNS` go; `TeamStrip` is rebuilt), `page/TeamTabs.kt`, `page/TeamPage.kt` (layout and `TeamBar`)
- Test: `test/page/TeamPageLogicTest.kt`

**Interfaces:**
- Consumes: `compactHeader` (Task 1); `slotLook(v)`, `LocalSlotShiny` (plan 3).
- Produces:
  - `internal fun dropTarget(index: Int, dx: Float, cellW: Float, rtl: Boolean = false): Int` — `(index + round(dx / cellW) * (if (rtl) -1 else 1)).coerceIn(0, TEAM_SIZE - 1)`.
  - `internal fun stripShowsNames(widestNamePx: Float, cellPx: Float, gapPx: Float): Boolean` = `widestNamePx <= cellPx + gapPx`.
  - `internal fun teamTabLabels(): List<String>` = `TeamTab.entries.map { it.label }`.
  - `@Composable internal fun TeamStrip(slots: List<SlotView>, rules: Rules, megaTypes: Map<String, List<String>>, compact: Boolean, onOpen: (Int) -> Unit, onSwap: (Int, Int) -> Unit, modifier: Modifier = Modifier)`.
  - `@Composable internal fun TeamTabs(open: TeamTab, onOpen: (TeamTab) -> Unit, modifier: Modifier = Modifier)` = `PixelTabRow(teamTabLabels(), open.ordinal, { onOpen(TeamTab.entries[it]) }, modifier, scrollable = true)`.
- Keeps: `isUnfinished`, `cardWords`, `Team.withSlotsSwapped`, `followed`; the `CompositionLocalProvider(LocalSlotShiny provides …)` around the tab content.

Look (html 31/32): strip row padding 4 dp top, 16 dp sides, 4 dp bottom (8 dp when compact), gap 6 dp, six equal cells, `colorScheme.background`, capped at 560 dp and centred. Cell: a column, centred, gap 4 dp, min height 48 dp, whole cell is the tap target. Sprite: `SpriteSlot` 48 dp (compact 40 dp) with sprite id, primary type and `shiny` from `slotLook(v)` (the Mega its stone makes; shiny for a shiny slot). Item badge (full only): `ItemTile(id, megaTypes, size = 20.dp)` at the sprite's bottom-end, offset 5 dp out and 3 dp down. To-do mark (both states): 18 dp c2 box, `warningContainer` fill, 1 dp `outline` border, `PixelIcons.warn` in `onWarningContainer`, at the sprite's top-start, offset 4 dp out (mirrors in RTL). Name (full only, when `stripShowsNames` for the widest of the six at the cell width): `displayName(species)`, `pokiType.caption`, weight 500, letter spacing −0.03 em, one line, no ellipsis; otherwise no names (360 dp, 1.3×). Empty slot: `PixelIcons.plus` on a 48 dp (40) raised tile, name "Add" when names show. TalkBack: `cardWords` as today, click label "Edit"/"Pick a Pokémon", custom actions "Move to slot N" kept. Hold and drag moves the sprite along the row (`detectDragGesturesAfterLongPress`, horizontal offset only, haptic on start), drops with `dropTarget(i, dx, cellWidth + gap, rtl)`. Cells share height with `heightIn(min = 48.dp)` each, never `fillMaxHeight` in the strip row.

Page layout (`TeamPage`): `TeamBar` (back, title, Undo, More; Back and More with `boxed = false`), the save-failed note, then the pinned header (strip, then `TeamTabs`), then the scrolling tab content inside the `LocalSlotShiny` provider. `compact = compactHeader(scroll.value, scroll.maxValue, compact, 24.dp, fullHeight − compactHeight)` (measure both heights with `onSizeChanged`); the height change animates with `animateContentSize(tween(Motion.glideMs))`, snaps under reduced motion. A tab change scrolls the content to the top. The open tab fades in over `PokiMotion.tabFadeMs` (`Crossfade` keyed on `tab`, no animation under reduced motion); keep `speedSwitches` hoisted above the `Crossfade`.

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
- [ ] **Step 4: Run `TeamPageLogicTest`, `SlotLookTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: one-row strip that shrinks on scroll, six tabs in one row` (body: the four tests above).

---

### Task 3: Summary: grade hero first, checks, credit, jobs, 2+ Megas line, Left to do, Score details (frames 31, 32)

**Files:**
- Modify: `page/SummaryTab.kt`, `brainui/EditorBrainOverview.kt`, `brainui/EditorBrainLogic.kt`
- Test: `test/brainui/EditorBrainLogicTest.kt` (add only), `test/page/SummaryLayoutTest.kt` (create)

**Interfaces:**
- Consumes: `bandFor`, `foesShort`, `FoesSource`, `ExpandHeader(inline)` (Task 1); `teamNames`, `teamLabel` (existing); `BrainThreats`, `gradedAgainst(t)`, `brainThreatsLabel(t)`, `SummaryPart.threats` (plan 1); `megaInfo`, `slotLook` (plan 3).
- Produces:
  - `fun gradeTitle(view: GradeView): Pair<String, String?>` — a graded view's `"Grade B · 72 of 100"` → `"72 of 100" to "Grade B"`; any other headline → `headline to null`.
  - `fun teamsRowOpens(threats: BrainThreats?, teams: Int): Boolean` = `threats?.fromTeams == true && teams > 0`.
  - `GradeCard(score, left, pending, bigWeakness = false, settled = true, threats: BrainThreats? = null, teams: List<Pair<String, String>> = emptyList())` — `threats` as plan 1 left it; `teams`: each graded team's name and its Pokémon in words.
  - `@Composable fun ScoreDetailsCard(score: TeamScore, threats: BrainThreats?)` (today's private `ScoreDetails` in its own flat card, `ExpandHeader("Score details", null, open, inline = true)`; parts named with `brainThreatsLabel(threats)` when non-null, as plan 1 does).
  - `internal fun headlineIcon(tab: TeamTab): IconMeaning` — DEFENSE → `Counters`, OFFENSE → `TypeChart`, else `Meta`.

Order (Q40: the grade first; with `EDITOR_BRAIN_READY` off the checks come first): "Updating…" → `GradeCard` → checks card → what it was checked against → jobs card → the 2+ Megas info line (`megaInfo(…)` as plan 3 placed it, its own row, only when non-null) → Left to do card (Q39) → Score details card (only with a score).

- **Grade card** (`PixelCard(kind = CardKind.Hero, band = bandFor(gradeView(score).tone))`, padding 12/12/4/18, gap 8): row of the 56 dp grade box (`GradeSquare`), a column of `gradeTitle().first` in `pokiType.headline` and `.second` in `body` `onSurfaceVariant`, and the mascot at the end (keep today's `rememberMascotState`/cue logic). Then the Strongest/Weakest lines (`ReasonList` of `partHighlights` + `weakestWhy`), then "Not final: 8 things are left to do." in `body` weight 500, then a 1 dp `outlineVariant` line, then the teams row, min 48 dp: `gradedAgainst(threats)` when `threats != null` (plan 1's "Graded against Limitless top 8, 2–21 Dec."), else today's `gradedAgainst(isSample, teams)`; `SampleTag` beside it only when `threats?.isSample ?: LocalMetaSource.current.isSample`. When `teamsRowOpens(threats, teams.size)` it is an `ExpandHeader(inline = true)` whose open state lists each team (name in `cardTitle`, Pokémon in `body` `onSurfaceVariant`); else plain text. Loading and unavailable keep `BrainLoading`/`BrainUnavailable` in the card's place (Q40). `GradeBlock` and `GradeSquare` stay for Best 6.
- **Checks card** (flat, padding 0 12): three rows, min 60 dp, padding 8 0, gap 10, `PixelDivider` between: `AppIcon(headlineIcon(tab), null, size = AppIconSize.header)`, a column of the tab name (`body` 600) and the sentence (`body` `onSurfaceVariant`), `StatusBadge(word, toneIcon, tone)`, `PixelIcons.chevronRight`. Row tap opens the tab as today. `Headline.source` is no longer drawn in the row.
- **Checked against** (only when `analysis.threats != null`): `body` `onSurfaceVariant` "Against ${foesShort(foes)}", then `FoesSource(foes)`.
- **Jobs card** (flat, padding 6 12): title "What your team brings" in `cardTitle` (heading, min 32 dp). Each job a row, min 48 dp, padding 6 0, line between: a column of the job (`body` 600), its `who` lines (muted "how: " + names) and note; at the end the status as glyph + word in `body` coloured by tone (Done `success` + check; Partly `warning` + minus; Missing `error` or `onSurfaceVariant` + minus/warn as `jobTone` says; Not yet `onSurfaceVariant`). "Find fixes" stays under a job that has fixes; `Fixes(…)` stays.
- **Left to do card**: the same frame as Jobs; title "Left to do" with the count (`numberDense`) or `StatusBadge("Ready", check, GOOD)` at the end; `BrainMessage`, broken-rule rows, per-slot rows (sprite from `slotLook`, shiny from it) and `SuggestPokemonButton` as today, with `PixelDivider`.

- [ ] **Step 1: Write the failing tests**

`EditorBrainLogicTest` (add):
```kotlin
@Test fun theGradeTitleSplitsScoreAndLetter() {
    assertEquals("68 of 100" to "Grade B", gradeTitle(gradeView(TeamScore(68.4, emptyList(), Grade.B, 6))))
    val partial = gradeView(TeamScore(40.0, emptyList(), null, 4))
    assertEquals(partial.headline to null, gradeTitle(partial))
}
@Test fun theTeamsRowOpensOnlyForGradedTeams() {
    assertTrue(teamsRowOpens(BrainThreats(emptyList(), "Limitless top 8", "Limitless top 8, 2–21 Dec", false, fromTeams = true), 12))
    assertFalse(teamsRowOpens(BrainThreats(emptyList(), "Battle Data top 12", "Battle Data · Doubles · updated 22 Dec 2026", false), 12))
    assertFalse(teamsRowOpens(null, 12)); assertFalse(teamsRowOpens(BrainThreats(emptyList(), "Sample", "Sample teams, not real usage", true, fromTeams = true), 0))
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
/** Q39 and Q40, plus set builder 3: Left to do stays, the grade leads, the 2+ Megas line sits right before Left to do, Score details is last. */
@Test fun theSummaryKeepsEveryCardInTheDesignOrder() {
    val src = File("src/main/java/app/pokihelp/feature/teams/page/SummaryTab.kt").readText()
    val at = listOf("GradeCard(", "headlines(analysis)", "FoesSource(", "JobsCard(", "megaInfo(", "TodoCard(", "ScoreDetailsCard(").map { src.indexOf(it) }
    assertTrue(at.toString(), at.all { it >= 0 } && at == at.sorted())
}
```

- [ ] **Step 2: Run both classes, expect compile failures.**
- [ ] **Step 3: Implement.** `SummaryTab` stays the first function in its file (the order test reads the first occurrence of each call). In `SummaryTab` build `teams` from `analysis.input.brain?.context?.metaTeams` as `teamLabel(name) to teamNames(data, slots)` (empty without `data`), and pass `threats = part.threats`.
- [ ] **Step 4: Run both classes plus `TeamPageLogicTest`, `SummaryPartTest`, `LiveThreatsTest`, `MascotScreensTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: the grade leads the Summary; Left to do, the Megas line and Score details kept`.

---

### Task 4: Threats: headline hero, Against, groups by answers (frames 34, 35)

**Files:**
- Modify: `page/ThreatsTab.kt`, `page/ThreatsPart.kt`
- Test: `test/page/ThreatGroupsTest.kt` (create)

**Interfaces:**
- Consumes: `against` slot, `bandFor` (Task 1).
- Produces: `internal fun threatGroups(rows: List<ThreatRow>): List<Pair<ThreatLevel, List<ThreatRow>>>` — No answer, One answer, Handled (`DANGER`, `WATCH`, `HANDLED`), in that order, rows in their given order, empty groups left out.

Order: headline hero → `against()` → one card per group (Q46).
- **Headline hero** (`PixelCard(kind = CardKind.Hero, band = bandFor(threatsHeadline(part, false).tone))`, padding 10/12/10/18, gap 2): `threatHeadline(part)` in `cardTitle` (heading) with `UpdatingText`, then `onlyAnswer(part)` in `body`, each `part.assumed` line in `body` `onSurfaceVariant`, then `ANSWER_RULE` in `body` `onSurfaceVariant` (Q43).
- **Group card** (flat, padding 4 12): header min 40 dp, gap 8: `StatusBadge(level.label, icon, tone)` (No answer: warn, BAD; One answer: shield, WARN; Handled: check, GOOD) and "N Pokémon" in `body` `onSurfaceVariant`.
- **Row** (padding 8 0, gap 10, top-aligned, line between rows): 40 dp `SpriteSlot` (never shiny: a threat); a column: name row (name `body` 600, weight 1; Handled rows add "N answers" in `body` `onSurfaceVariant`; `chevronRight`), then the two `HitLine`s ("You"/"Foe" in a 26 dp muted column; text weight 1; range in `numberDense` at the end), then the needs line and the turn-1 line in `body` `onSurfaceVariant`. The row's tap and `threatSpoken` stay.
- Empty states keep their words in a flat card; `against()` still shows when the team has Pokémon but there is nobody to check against.

- [ ] **Step 1: Write `ThreatGroupsTest` (failing)**: build rows with a copy of `PairDuelTest`'s local `row(answers, slot, id)` helper; `threatGroups` of rows with answers `[0, 1, 0, 3, 1]` → levels `[DANGER, WATCH, HANDLED]` with sizes `[2, 2, 1]` and each group's rows in input order; all handled → one group; no rows → empty list.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `ThreatGroupsTest`, `PairDuelTest`, `TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: threats grouped by answers under one headline; Handled kept`.

---

### Task 5: Defense cells in two columns; Offense step bars (frames 36, 37)

**Files:**
- Modify: `page/DefenseTab.kt`, `page/OffenseTab.kt`, `page/TypeTiles.kt` (`TileGrid`, `TypeTile`, `tileColumns`, `TileSection` and their constants go; `TypeSheet`, `MemberRow` (with plan 3's `shiny`), `Muted` stay)
- Test: `test/page/TypeTilesTest.kt`

**Interfaces:**
- Produces:
  - `internal fun defenseColumns(width: Float, need: Float, gap: Float): Int` = `listOf(4, 3, 2).firstOrNull { (width - gap * (it - 1)) / it >= need } ?: 1`; `need` is measured: 16 dp padding + 24 dp type symbol + 3 gaps of 6 dp + the widest type name (`body` 500) + the three counts (`numberDense`, each 12 dp glyph + 3 dp + two digits).
  - `internal enum class Step { Hit, Guess, None }` and `internal fun hitSteps(tile: OffenseTile): List<Step>` — always `TEAM_SIZE` long (Q44): `hard − guesses` Hit, then `guesses` Guess, then None.
- Keeps: `MemberRow(…, shiny = LocalSlotShiny.current(slot))` at every member row of the `TypeSheet` (plan 3).

Defense (html 36): heading row "Open to" (`cardTitle`) with the legend at the end (`caption` `onSurfaceVariant`, gap 16: warn "Weak", half "Neutral", shield "Resists"); a grid of `defenseColumns` columns, gap 6 dp; then "Other types" (top margin 8 dp) and its grid. With nothing open: one heading "No shared weak spot" and all 18. Cell: row, min height 48 dp, padding 0 8, gap 6, c4, fill = the type's `tint` (`LocalPokiTypeColors`), 1 dp border `error` when open else `outlineVariant`, not raised: `TypeIcon` 24 dp, name `body` 500 (letter spacing −0.01 em, weight 1, one line), then three counts with a 12 dp glyph and 3 dp gap: weak in `error` 700 when > 0, neutral `onSurfaceVariant` 400, resists `success` 700 when > 0; a zero is `onSurfaceVariant` 400. Cells in a grid row each take `heightIn(min = 48.dp)` (no `fillMaxHeight`). Order stays `part.open` then the rest in type order (Q41 b). Under the grids (Q42): the no-ability note and "Open: two or more are weak and fewer resist. Abilities and held items count." in `body` `onSurfaceVariant`. Tap and TalkBack words (`"${type}: ${defenseCounts(tile)}" + ". Open"`) and the `TypeSheet` stay. `CountCells` goes.

Offense (html 37): the intro line; the Guess row (`GuessTag` + today's sentence) when any member is a guess; card "Nothing super effective" (header min 44 dp: warn glyph in `error` + `cardTitle`), its rows, then "Find moves" (secondary, full width, search glyph) inside the same card; card "Hit hard" (check glyph in `success`); or one card "Every type is hit hard". Row: min 48 dp, gap 10, line between: `TypeChip(type)` in a 104 dp column, `HitPips(tile)` (weight 1), the count in `numberDense`, 20 dp end-aligned, `error` 700 for a gap. `HitPips` keeps its name (guard) and draws `hitSteps(tile)` as six 12 dp steps, gap 3 dp, each 1 dp `outline` border: Hit = `value` fill; Guess = `track` fill with a 1 dp dashed `value` inner border (2 dp dash, 2 dp gap); None = `track`. Row tap opens the `TypeSheet` as today; `offenseWords` stays the row's TalkBack.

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
- [ ] **Step 4: Run `TypeTilesTest`, `DefensePartTest`, `OffensePartTest`, `TeamPageLogicTest`, `ChromeCaseTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Defense in two columns of 48 dp cells, Offense as six-step bars` (body: `TypeTilesTest.threeTilesARow…` replaced).

---

### Task 6: Speed: Against, closable conditions, speed order, member cards (frame 38)

**Files:**
- Modify: `page/SpeedTab.kt`
- Test: `test/page/SpeedPartTest.kt` (add one test)

**Interfaces:**
- Consumes: `against` slot, `ExpandHeader(inline)` (Task 1).
- Produces: `internal fun speedRowWho(r: SpeedRow): String` — `(listOf(if (r.line.slot != null) "Yours" else "Foe") + r.details).joinToString(", ")`, with today's non-breaking space before "SP".
- Keeps: every own sprite passes `LocalSlotShiny.current(slot)` (member cards and your speed rows); foe rows pass null, so never shiny (plan 3).

Order: `against()` (Q46: no headline here, so it comes first) → Conditions card → Speed order card → "Level N" header and the member cards (Q45).
- **Conditions card** (flat, padding 0 12 12, gap 8): `ExpandHeader("Conditions", summary ?: "None on", open, inline = true)` (open at first where there is room, as today), the turn-1 line and notes, then the switch rows: muted label column 52 dp (grows with font scale), chips `FlowRow` gap 6; the Scarf note.
- **Speed order card** (flat, padding 0 12): "Speed order" `cardTitle` (min 36 dp) with `UpdatingText`; the sentence + `part.foesNote` in `body` `onSurfaceVariant`; rows min 56 dp, gap 10, `PixelDivider` between, no row fill: 40 dp sprite, a column of name (`body` 600) and `speedRowWho(r)` (`body` `onSurfaceVariant`; yours keep `PixelIcons.user` before it), the speed in `pokiType.numberMid` and the Tie mark (compare glyph + "Tie") under it. Your rows stay tappable. The `StatusBadge(foesLabel(part.foes), …)` beside the title goes (the Against value and its source line say it, TP11).
- **Member cards**: `PixelCard(onClick = { onEdit(slot) }, chevron = true)` each, content as today (sprite, name, "N of 66 Stat Points", `StatGrid`, `NatureLine`, moves-before line).

- [ ] **Step 1: Write `speedRowWhoSaysYoursOrFoe` (failing)** in `SpeedPartTest`: take the rows of `speedOrder(p.lines, SpeedSwitches(), p.turnOne)` for `p = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Top(listOf("sneasler"))))`; the row whose `line.slot != null` starts with `"Yours"`; the Sneasler row starts with `"Foe"`; `speedRowWho(r.copy(line = r.line.copy(slot = null), details = emptyList())) == "Foe"`.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `SpeedPartTest`, `TeamPageLogicTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Speed conditions close to one line; member cards kept`.

---

### Task 7: Damage: side pickers, verdict hero, Against, foe set, conditions, both attack lists (frame 39)

**Files:**
- Modify: `page/DamageTab.kt`
- Test: `test/page/PairDuelTest.kt` (add one test)

**Interfaces:**
- Consumes: `against` slot, `bandFor` (Task 1).
- Produces: `internal fun verdictTone(matchup: Matchup, draw: Boolean): StatusTone` — draw → NEUTRAL, WINS → GOOD, SPEED_TIE → WARN, LOSES → BAD (today's inline `when`, with the same glyphs: minus, check, compare, cross).
- Keeps: plan 3's `shiny` on the "Yours" tile (`LocalSlotShiny.current(mine.slot)`); the "Foe" tile is never shiny.

Order (Q47 a, Q46 a): side pickers → verdict hero → `against()` → Foe set card → Conditions picker → "X hits" list → "Y hits" list → Open calc → the damage note.
- **Side pickers** (html 39): a row, gap 8, `height(IntrinsicSize.Min)`, two equal raised c6 tiles (`weight(1f).fillMaxHeight()`, each `heightIn(min = 60.dp)`), padding 0 8, gap 8: 40 dp `SpriteSlot`, a column of the eyebrow ("Yours"/"Foe", `pokiType.eyebrow` `onSurfaceVariant`) and the name (`body` 600, wraps), `chevronDown`; tap opens today's sheets; TalkBack "Yours, Incineroar, change". With no member or no foe: today's sentence in that tile's place. The tiles replace `Choice`; its `shiny` rule moves with them.
- **Verdict hero** (`PixelCard(kind = CardKind.Hero, band = bandFor(verdictTone(…)))`, padding 12/12/12/18, gap 8): `StatusBadge(verdictWord(duel), icon, tone)` with `UpdatingText`, `duelSentence` in `cardTitle`, then `speedSentence` in `body`, setters in `body` `onSurfaceVariant`, `part.assumed` as `NoteRow`s.
- **Foe set card** (flat, padding 6 12 12): eyebrow "Foe set" (min 28 dp), `setLine` in `body` 500, `part.setNote` in `body` `onSurfaceVariant`, then a row (top margin 8): "Change set" (secondary, swap glyph, weight 1) and, when the set was edited, "Undo changes" (secondary, refresh glyph, weight 1) beside it.
- **Conditions**: `PickerField("Conditions", conditionWords(field), …)`, full width.
- **Attack lists, Open calc, `DAMAGE_NOTE`**: as today, with `PixelDivider`; `Attacks(` keeps its name (guard).

- [ ] **Step 1: Write `theVerdictToneFollowsTheMatchup` (failing)** in `PairDuelTest`: `verdictTone(Matchup.WINS, false) == GOOD`, `SPEED_TIE → WARN`, `LOSES → BAD`, `verdictTone(Matchup.WINS, draw = true) == NEUTRAL`.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `PairDuelTest`, `TeamPartsTest`, `TeamPageLogicTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: Damage leads with the pair and the verdict; attack lists and Undo kept`.

---

### Task 8: Member editor layout: pinned header with sprite and Mega/shiny toggles, Autofill in words, credit or no-usage note, move table with errors under their move (frames 40, 41; set builder 31)

**Files:**
- Create: `page/SheetHeader.kt`, `test/page/SheetHeaderTest.kt`, `test/page/MoveBreaksTest.kt`
- Modify: `page/PokemonSheet.kt`, `page/LeftToDo.kt` (`placeMoveBreaks`), `app/src/main/java/app/pokihelp/feature/teams/TeamSheets.kt` (shared, see top)

**Interfaces:**
- Consumes: `compactHeader`, `UsageSourceLine` (Task 1); `slotLook`, `SlotView.form`/`stones`/`stoneNote`/`megaAbility`, `megaAbilityLabel`, `onShiny`, `IconMeaning.Shiny`, `itemsForSlot` (plan 3); `LoadSheetSets`, `onKeep`, `NO_USAGE_TEXT` (plan 2); `ItemField(…, stacked)`, `NatureField(…, stacked)` (this task).
- Produces:
  - `data class MoveBreaks(val byMove: Map<Int, List<String>>, val rest: List<String>)` and `internal fun placeMoveBreaks(data: GameData, slot: TeamSlot, breaks: List<String>): MoveBreaks` — a break goes under the move whose name it contains (the longest name that matches; for the same move twice, its last index); "a move that is not in the game data" goes under the first move id missing from `data.movesById`; anything else goes to `rest`. Input comes from `breaksIn(…, SheetField.MOVES)` (unchanged).
  - `data class MegaToggle(val on: Boolean, val stones: List<String>)` and `internal fun megaToggle(view: SlotView): MegaToggle?` — null when `view.stones` is empty; `stones` sorted by id; `on = view.form?.isMega == true`.
  - `internal fun noUsageWhy(format: String): String` = `"Neither the live ladder nor Smogon lists it in $format yet. The lists sort by name and the tips use the app's own scoring."`
  - `@Composable internal fun SheetHeader(view: SlotView, look: SlotLook, compact: Boolean, own: Boolean, megaTypes: Map<String, List<String>>, canUndo: Boolean, onUndo: () -> Unit, onMega: (String?) -> Unit, onShiny: (Boolean) -> Unit, onMore: () -> Unit)` — `onMega(stone)` gives the stone, `onMega(null)` removes it.
  - `PokemonSheetContent(…, own = true, scroll: ScrollState = rememberScrollState())` lays out the pinned `SheetHeader` above a scrolling body; `PokemonSheet` gives it the full height (`Column(Modifier.fillMaxHeight()) // bounded: the sheet's max height is the screen`, header, then `Column(Modifier.weight(1f).verticalScroll(scroll))`). The preview in `TeamPage.kt` compiles unchanged.

Layout:
- **Header, pinned** (html 40/41, set builder 31):
  - Full: row 1 = `SpriteSlot(look.spriteId, look.types.first(), Sprites.hero, shiny = look.shiny)` (56 dp), a column (weight 1, gap 6) of `look.name` in `pokiType.title` and the type chips of `look.types`, then `UndoButton` and More (`PixelIconButton(PixelIcons.more, "More for <base name>", …, boxed = false)`), both only when `own`. Row 2, only when `own` (min 48 dp, gap 8): the Mega chip when `megaToggle(view) != null` — `PixelFilterChip("Mega", on, …, leading = { ItemTile(stone, megaTypes[stone], size = 20.dp) }, role = Role.Checkbox)`, spoken "Mega Evolve, holds <Stone>" / "Mega Evolve, give <Stone>"; then the shiny chip `PixelFilterChip("Shiny", view.slot.shiny, …, leading = { AppIcon(IconMeaning.Shiny, null, size = 20.dp) }, role = Role.Checkbox)`.
  - Compact (`compactHeader(scroll.value, scroll.maxValue, …)`): one row, min 48 dp: 32 dp sprite (shiny), name (`cardTitle`, weight 1, wraps), the Mega toggle as a 48 dp box with a 24 dp `ItemTile` (selected: `primaryContainer` c4 fill and `SelectedEdge`, as `PixelIconButton(boxed = false)` draws selected; same spoken label, `Role.Checkbox`), the shiny toggle `PixelIconButton(appIconVector(IconMeaning.Shiny), "Shiny", …, selected = view.slot.shiny, boxed = false)`, Undo, More; type chips hidden. Animate with `Motion.glideMs`, snap under reduced motion. The toggles are own-only in both states.
  - Mega toggle: off with one stone → `onMega(stone)`; off with two (Charizard X/Y, Garchomp/Garchomp-Z) → `ActionSheet("Which Mega?", stones.map { SheetAction("Mega ${form name}", …) { onMega(it) } })`; on → `onMega(null)`. `PokemonSheet` maps `onMega` to `actions.onItem(index, it)` (an edit, so Undo brings the old item back). Shiny maps to `actions.onShiny(index, it)`.
  - Undo leaves the button row (TP18).
- **Body**: `if (own && data != null) LoadSheetSets(slot, data)` stays at the top of `PokemonSheetContent` (plan 2). A row of "Change" (own only) and "Open calc", each weight 1, secondary. Autofill (Q48 a): the button (sparkle, full width) while `filledFromMostUsed(…) != slot`; otherwise "Autofill: nothing left to fill" in `body` `onSurfaceVariant`. Then the credit: `UsageSourceLine(used.first.live, used.second)` (live: the linked two-line credit; Smogon: its line; Sample: its tag), replacing "Most used: …" (Q17). With `used == null` (own sets only): `ReasonLine(Reason("usage:none", NO_USAGE_TEXT, tone = Tone.INFO))` and under it `noUsageWhy(LocalFormatName.current ?: "Doubles")` in `body` `onSurfaceVariant`, where Autofill and the credit would be. Then the message line.
- **Ability card**: as plan 3 left it (the locked Mega chip `megaAbilityLabel(…)` and "Before it Mega Evolves" first, then the base chips with shares), the "Pick an ability" note and the not-in-Champions note (Task 11 turns the chips into cards). `ItemField(…, stacked = true)`, then `view.stoneNote?.let { NoteRow(it) }` right under it, then its Most used chips; `NatureField(…, stacked = true)` with its Most used chips.
- **Moves card**: `CardHeader("Moves") { MoveListHeader() }`; per move a row of `MoveRow(…, Modifier.weight(1f))` and, for a filled place in an own set, plan 2's `PixelFilterChip("Keep", place in slot.keep, { actions.onKeep(index, place, !on) }, role = Role.Checkbox)` at its end (the row grows when the name wraps; "Move N / Add a move" for an empty place, no Keep). Its breaks under it (warn glyph in `warning`, `body`, indented 44 dp to the name column), `PixelDivider` between moves; `rest` breaks after the list; the moves' Most used chips.
- **Then, unchanged in order (Q49):** Stat Points card, Level card (`StatGrid(view.stats, …)`, the Mega's stats), `SlotTipsCard`; the pickers and menus at the bottom as today (Task 11 swaps the pickers).
- A foe's set (`own = false`): no Change, no Undo, no More, no toggles, no Keep, never shiny (`slotLook(view, own = false)`).

- [ ] **Step 1: Write the failing tests**

`MoveBreaksTest`:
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
```
Check the two break texts against `validateTeam`'s real wording first (`TeamLogicTest` pins "Garchomp has Earthquake twice."); use the real wording.

`SheetHeaderTest`:
```kotlin
private val data = RealData.data
private fun view(slot: TeamSlot) = buildEditorState(Team("t", "T", listOf(slot) + List(5) { TeamSlot() }), data).slots[0]
@Test fun theMegaToggleOffersTheOwnStones() {
    assertEquals(MegaToggle(on = false, stones = listOf("golurkite")), megaToggle(view(TeamSlot("golurk", "ironfist"))))
    assertEquals(MegaToggle(on = true, stones = listOf("golurkite")), megaToggle(view(TeamSlot("golurk", "ironfist", "golurkite"))))
    assertEquals(listOf("charizarditex", "charizarditey"), megaToggle(view(TeamSlot("charizard", "blaze")))!!.stones)
    assertEquals(listOf("garchompite", "garchompitez"), megaToggle(view(TeamSlot("garchomp", "roughskin")))!!.stones)
    assertNull(megaToggle(view(TeamSlot("incineroar", "intimidate"))))
}
@Test fun noUsageSaysWhy() {
    assertEquals("No usage data for this Pokémon yet", NO_USAGE_TEXT)
    assertEquals("Neither the live ladder nor Smogon lists it in Doubles yet. The lists sort by name and the tips use the app's own scoring.", noUsageWhy("Doubles"))
}
```

- [ ] **Step 2: Run both classes, expect compile failures.**
- [ ] **Step 3: Implement**, including the `TeamSheets.kt` `stacked` change exactly as "Shared files" says.
- [ ] **Step 4: Run `MoveBreaksTest`, `SheetHeaderTest`, `SummaryPartTest`, `MostUsedTest`, `TeamPageLogicTest`, `LiveEverywhereTest`, `SlotLookTest`, `KeepLocksTest`, `SetBuilderPiecesTest`, `ChromeCaseTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: the editor header stays pinned with Mega and shiny toggles; move errors sit under their move`.

---

### Task 9: Picker frame and the move picker (set builder 24–27)

**Files:**
- Create: `page/PickerSheet.kt` (the frame), `page/MovePicker.kt` (`SetMoveSheet`, its rows, the filter sheet, the coverage strip), `page/MovePickerLogic.kt`, `test/page/MovePickerLogicTest.kt`

**Interfaces:**
- Consumes: `AbilityEffects`, `MoveKinds`, `MoveKind.PRIORITY` (plan 1); `SlotUsage`, `POPULAR_SHARE` (plan 2); `filterByName` (`TeamSheets.kt`), `normalizeForSearch`, `multiplier`, `ALL_TYPES`, `DEF_AS_ATTACK`, `TARGET_ATTACK` (existing).
- Produces:
  - `internal class PickerControls(val query: String, val onQuery: (String) -> Unit, val hint: String, val filters: Int? = null, val onFilters: () -> Unit = {}, val order: String? = null, val onOrder: () -> Unit = {}, val columns: (@Composable () -> Unit)? = null)` — `filters` null: no Filters button; `order` null: no Order row.
  - `@Composable internal fun <T> SetPickerSheet(title: String, controls: PickerControls, sections: List<Pair<String?, List<T>>>, key: (T) -> String, empty: String, onDismiss: () -> Unit, clear: Pair<String, () -> Unit>? = null, onClearFilters: (() -> Unit)? = null, top: @Composable ColumnScope.() -> Unit = {}, row: @Composable (T) -> Unit)`.
  - `internal fun noMatchText(what: String, filtered: Boolean): String` — `"No $what matches these filters"` / `"No $what matches"`.
  - `internal data class MovePickContext(val form: Species, val abilityId: String?, val atk: Int, val spa: Int, val current: List<Move?>, val place: Int, val teammates: List<Pair<String, List<String?>>>, val usage: SlotUsage?, val chart: TypeChart)` — `form` is the battle form, `abilityId` its battle ability, `atk`/`spa` the set's level-50 stats (base stats when there are none), `teammates` each other filled slot's name and moves.
  - `internal data class MoveMarks(val usage: Double?, val stab: Boolean, val boost: String?, val weakerStat: Boolean, val inPlace: Int?, val teammates: List<String>, val adds: List<String>)` and `internal fun moveMarks(move: Move, ctx: MovePickContext): MoveMarks`:
    - `usage`: the move's share in `ctx.usage.moves`, else null.
    - `stab`: `category != "Status"` and `AbilityEffects.typeAfterAbility(abilityId, move)` is one of `form.types`.
    - `boost`: `AbilityEffects.boostLabel(abilityId, move)`.
    - `weakerStat`: Physical with `atk < spa`, or Special with `spa < atk`; never for Status, `DEF_AS_ATTACK` or `TARGET_ATTACK` moves.
    - `inPlace`: the index of the same move in `current` other than `place`, else null.
    - `teammates`: names of teammates whose moves contain it, in team order.
    - `adds`: `superEffective(move, …)` minus `coveredTypes(ctx)`, in `ALL_TYPES` order.
  - `internal fun markWords(m: MoveMarks): List<String>` — in this order: `"In move ${inPlace + 1}"`, `"${pct}%"`, `"STAB"`, the boost label, `"Adds ${adds.joinToString(", ")}"`, `"On ${teammates.joinToString(", ")}"`, `"Weaker attack stat"`; each only when it applies.
  - `internal fun superEffective(move: Move, abilityId: String?, chart: TypeChart): List<String>` — the types in `ALL_TYPES` order that the move's type after the ability hits for more than ×1 (single-type defender); empty for Status. `internal fun coveredTypes(ctx: MovePickContext): Set<String>` — the union over `current` except `place`.
  - `internal enum class MoveMark(val label: String) { STAB("STAB"), BOOSTED("Ability boost"), POPULAR("Popular"), SPREAD("Spread"), PRIORITY("Priority") }`; `internal val MOVE_FLAGS = listOf("contact", "pulse", "punch", "sound", "bite")` (chips "Contact", "Pulse", "Punch", "Sound", "Bite").
  - `internal data class MoveFilters(val categories: Set<String> = emptySet(), val types: Set<String> = emptySet(), val marks: Set<MoveMark> = emptySet(), val flags: Set<String> = emptySet()) { val count: Int get() = categories.size + types.size + marks.size + flags.size }`.
  - `internal fun availableMarks(moves: List<Move>, ctx: MovePickContext): List<MoveMark>` — STAB, SPREAD, PRIORITY always; BOOSTED when some move has `powerMultiplier > 1.0`; POPULAR when `ctx.usage?.moves` is not empty. Enum order.
  - `internal fun filterMoves(moves: List<Move>, f: MoveFilters, ctx: MovePickContext): List<Move>` — categories, types and flags each match any of their picks; groups and marks all must hold. STAB as in `moveMarks`; BOOSTED: `AbilityEffects.powerMultiplier(abilityId, move, form) > 1.0`; POPULAR: share ≥ `POPULAR_SHARE`; SPREAD: `target` in `allAdjacentFoes`, `allAdjacent`; PRIORITY: `MoveKind.PRIORITY in MoveKinds.of(move)`; types by the move's own type.
  - `internal fun searchMoves(moves: List<Move>, query: String): List<Move>` — `filterByName(moves, query) { it.name }` first, then the moves whose `normalizeForSearch(desc)` contains the normalised query, in input order, no repeats; blank query: all.
  - `internal enum class MoveSort(val label: String) { USAGE("Usage"), POWER("Power"), ACCURACY("Accuracy"), NAME("Name") }`; `internal fun defaultMoveSort(usage: SlotUsage?): MoveSort` = USAGE when `usage?.moves` is not empty, else NAME; `internal fun sortMoves(moves: List<Move>, sort: MoveSort, usage: SlotUsage?): List<Move>` — USAGE: share high to low, unlisted after by name; POWER: power high to low (status last), then name; ACCURACY: `accuracy ?: 101` high to low, then power, then name; NAME: A–Z.
  - `@Composable internal fun SetMoveSheet(moves: List<Move>, ctx: MovePickContext, hasMove: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit)`.

Frame look (html 137, 137b): `PixelBottomSheet(onDismiss, title = title)` (its title row and close X). Under it, padding 0 16, gap 8: the control row (`PixelSearchBar(query, onQuery, hint, Modifier.weight(1f))`, then when `filters != null` the Filters button exactly as the Dex has it: `PixelButton(if (n == 0) "Filters" else "Filters: $n", onFilters, style = if (n == 0) Secondary else Primary, icon = PixelIcons.plus, spokenText = if (n == 0) "Add a filter" else "Filters, $n on")`); then, when `order != null`, the Order row (min 40 dp, gap 8): "Order" in `body` `onSurfaceVariant`, a 48 dp-target button of `order` in `body` 600 + `chevronDown` that calls `onOrder`, a spacer, `columns()`. The Order row hides while the list is scrolled (`firstVisibleItemIndex > 0`) and comes back at the top; the search row stays (137b); `Motion.glideMs`, snap under reduced motion. Then `clear` as a secondary button with the cross glyph. Then a `LazyColumn(Modifier.fillMaxWidth())` (no `fillMaxHeight`) with a 1 dp `outline` line on top, `top()` first while the query is blank, sections under `SectionHeader`, a `PixelDivider` after each row, 24 dp bottom padding. No row: `empty` in `body` `onSurfaceVariant` and, when `onClearFilters != null`, a secondary "Clear filters" button.

Move picker (html 17 rows; spec 24–27):
- Title "Choose move"; hint `"Search ${moves.size} moves"` (names and effects); `clear = "Remove move"` when `hasMove`.
- Order: `sort.label`; tap opens `ActionSheet("Order", …)` of `choiceAction(label, selected)` for each `MoveSort` (USAGE only with usage). `columns` = `MoveListHeader(Modifier.padding(end = 52.dp))`, so the heads sit over the numbers left of the details button.
- Filters: `MoveFilterSheet(filters, availableMarks(…), onChange, onDismiss)` = `PixelBottomSheet(title = "Filters")`, padding 0 16, gap 12: "Category" + chips Physical, Special, Status; "Type" + one `PixelFilterChip(if (types.isEmpty()) "All types" else "${types.size} types", types.isNotEmpty(), …, opensList = true)` that opens `TypePickerSheet(types, max = 18)`; "Marks" + a chip per available mark (BOOSTED spoken "Boosted by <ability name>"); "Kind" + the five flag chips; a bottom row: "Clear all" (secondary, enabled when `count > 0`) and "Show N moves" (primary, weight 1). Section labels in `body` `onSurfaceVariant`; chips in a `FlowRow`, gap 8.
- `top`: the coverage strip, when any other place holds a damaging move: `"Your other moves hit ${n} of 18 types super-effectively"` in `caption` `onSurfaceVariant`, then 18 `TypeIcon`s (20 dp, gap 4, `FlowRow`, `ALL_TYPES` order): covered at full strength, the rest at 0.3 alpha; one TalkBack sentence "Your other moves hit hard: Fire, Rock …. Not yet: …".
- Rows: `sortMoves(filterMoves(searchMoves(moves, query), …), …)` in one section. Each row: `Row { MoveRow(…, Modifier.weight(1f), onClick = { onPick(m.id) }.takeIf { marks.inPlace == null }); PixelIconButton(if (open) chevronUp else chevronDown, "Details for ${m.name}", { open = !open }, boxed = false) }`. Under it, indented 44 dp, a `FlowRow` (gap 8) of `markWords`: the share in `numberDense` `pokiColors.value`, "STAB", the boost label and "Adds …" in `caption` `onSurface`, "In move N" (check glyph), "On …" and "Weaker attack stat" in `caption` `onSurfaceVariant`; the marks line is merged into the row's TalkBack. A move already in another place cannot be picked (no click, name stays readable). Open: `m.desc` in `body` `onSurfaceVariant`, then one `caption` line of what it is: its kinds (`MoveKinds.of`: "Protect", "Speed control", "Trick Room", "Tailwind", "Redirect", "Fake Out", "Helping Hand", "Lowers stats", "Status", "Terrain", "Weather", "Pivot", "Priority", "Setup", "Recovery", "Imprison"), its reach ("Hits both foes" for `allAdjacentFoes`; "Hits both foes and your partner" for `allAdjacent`, Doubles only) and its flags from `MOVE_FLAGS`, joined " · ".
- Query, sort, filters and open rows survive rotation (`rememberSaveable`; a `listSaver` for `MoveFilters`).

- [ ] **Step 1: Write `MovePickerLogicTest` (failing)**

```kotlin
private val data = RealData.data
private fun sp(id: String) = data.speciesById.getValue(id)
private fun m(id: String) = data.movesById.getValue(id)
private fun ctx(form: Species, ability: String?, current: List<String?>, place: Int, teammates: List<Pair<String, List<String?>>> = emptyList(), usage: SlotUsage? = null) =
    MovePickContext(form, ability, form.baseStats.atk, form.baseStats.spa, current.map { it?.let(::m) }, place, teammates, usage, data.typeChart)
private val claw = sp("clawitzer")
private fun usage(vararg moves: Pair<String, Double>) = SlotUsage(moves.map { m(it.first) to it.second }, emptyList(), emptyList(), emptyList(), emptyList(), false, "Smogon · Reg M-C · Nov 2026", false)

@Test fun megaLauncherBoostsEveryPulseAttackAndMarksIt() {
    val c = ctx(claw, "megalauncher", listOf("waterpulse", "darkpulse", null, "protect"), 2)
    assertEquals(setOf("aurasphere", "terrainpulse", "waterpulse", "darkpulse", "dragonpulse"), // Heal Pulse is a status move
        filterMoves(learnableMoves(data, claw), MoveFilters(marks = setOf(MoveMark.BOOSTED)), c).map { it.id }.toSet())
    val dragon = moveMarks(m("dragonpulse"), c)
    assertEquals("Mega Launcher ×1.5", dragon.boost); assertFalse(dragon.stab)
    assertTrue(moveMarks(m("waterpulse"), c).stab)
}
@Test fun weakerStatIsMarkedButNotForBodyPressOrStatus() {
    val c = ctx(claw, "megalauncher", List(4) { null }, 0)
    assertTrue(moveMarks(m("crabhammer"), c).weakerStat); assertFalse(moveMarks(m("waterpulse"), c).weakerStat)
    assertFalse(moveMarks(m("protect"), c).weakerStat); assertFalse(moveMarks(m("bodypress"), c).weakerStat)
}
@Test fun aMegaIsMarkedByItsOwnTypesAndAbility() {
    val x = sp("charizardmegax")
    val c = ctx(x, battleAbility(TeamSlot("charizard", "blaze", "charizarditex"), x), List(4) { null }, 0)
    val dc = moveMarks(m("dragonclaw"), c)
    assertTrue(dc.stab); assertEquals("Tough Claws ×1.3", dc.boost)
}
@Test fun aMoveIsInOnePlaceAndTeammatesAreNamed() {
    val c = ctx(sp("incineroar"), "intimidate", listOf("fakeout", "flareblitz", null, "partingshot"), 2, listOf("Garchomp" to listOf("protect", "earthquake", null, null)))
    assertEquals(0, moveMarks(m("fakeout"), c).inPlace)
    assertNull(moveMarks(m("fakeout"), c.copy(place = 0)).inPlace) // its own place
    assertEquals(listOf("Garchomp"), moveMarks(m("protect"), c).teammates)
    assertEquals(listOf("In move 1"), markWords(moveMarks(m("fakeout"), c)).take(1))
}
@Test fun coverageShowsWhatTheOtherMovesHitAndWhatANewOneAdds() {
    val c = ctx(sp("garchomp"), "roughskin", listOf("earthquake", "dragonclaw", null, "protect"), 2)
    assertEquals(setOf("Fire", "Electric", "Poison", "Rock", "Steel", "Dragon"), coveredTypes(c))
    assertEquals(listOf("Ice", "Flying", "Bug"), moveMarks(m("rockslide"), c).adds)
    assertEquals(emptyList<String>(), superEffective(m("protect"), "roughskin", data.typeChart))
}
@Test fun searchFindsNamesFirstThenEffects() {
    val moves = learnableMoves(data, sp("incineroar"))
    assertEquals("fakeout", searchMoves(moves, "fake out").first().id)
    assertTrue("fakeout" in searchMoves(moves, "flinch").map { it.id }) // its desc: "Hits first. First turn out only. 100% flinch chance."
}
@Test fun sortsByUsagePowerAccuracyAndName() {
    val moves = listOf(m("protect"), m("flareblitz"), m("fakeout"), m("knockoff"))
    val u = usage("fakeout" to 0.98, "flareblitz" to 0.95)
    assertEquals(listOf("fakeout", "flareblitz", "knockoff", "protect"), sortMoves(moves, MoveSort.USAGE, u).map { it.id })
    assertEquals(listOf("flareblitz", "knockoff", "fakeout", "protect"), sortMoves(moves, MoveSort.POWER, u).map { it.id })
    assertEquals(listOf("fakeout", "flareblitz", "knockoff", "protect"), sortMoves(moves, MoveSort.NAME, null).map { it.id })
}
@Test fun aFilterCanEmptyTheList() {
    val c = ctx(sp("incineroar"), "intimidate", List(4) { null }, 0)
    assertTrue(filterMoves(learnableMoves(data, sp("incineroar")), MoveFilters(categories = setOf("Status"), flags = setOf("punch")), c).isEmpty())
    assertEquals("No move matches these filters", noMatchText("move", filtered = true))
}
@Test fun noUsageHidesPopularAndSortsByName() {
    val c = ctx(claw, "megalauncher", List(4) { null }, 0)
    assertEquals(MoveSort.NAME, defaultMoveSort(null)); assertEquals(MoveSort.USAGE, defaultMoveSort(usage("waterpulse" to 0.5)))
    assertFalse(MoveMark.POPULAR in availableMarks(learnableMoves(data, claw), c))
    assertTrue(MoveMark.BOOSTED in availableMarks(learnableMoves(data, claw), c))
    assertFalse(MoveMark.BOOSTED in availableMarks(learnableMoves(data, sp("incineroar")), ctx(sp("incineroar"), "intimidate", List(4) { null }, 0)))
}
```
If a learnset or desc fact above differs from the data, pick another move of the same kind and name the swap in the commit body.

- [ ] **Step 2: Run `MovePickerLogicTest`, expect compile failures.**
- [ ] **Step 3: Implement the logic, then `SetPickerSheet`, `SetMoveSheet`, `MoveFilterSheet` and the coverage strip.** Add `@Preview`s of `SetMoveSheet` content at 360 dp and 1.3× (light and dark) with Clawitzer and Incineroar; check by eye that nothing is cut and every row is at least 48 dp. The sheet is not placed yet (Task 11 wires it).
- [ ] **Step 4: Run `MovePickerLogicTest`, `TeamPageLogicTest`, `LiveEverywhereTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: move picker with sort, filters, row marks, effect search and a coverage strip`.

---

### Task 10: Item and nature pickers (set builder 29, 30)

**Files:**
- Create: `page/ItemPicker.kt`, `page/NaturePicker.kt`, `page/SetPickerLogic.kt`, `test/page/ItemNaturePickerTest.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/teams/TeamSheets.kt` (`PickRow` internal with `trailing`, see top)

**Interfaces:**
- Consumes: `SetPickerSheet`, `PickerControls`, `noMatchText` (Task 9); `UsageSourceLine` (Task 1); `SlotUsage`, `SlotRole`, `roleOf` (plan 2); `MoveKind.TRICK_ROOM`, `MoveKinds` (plan 1); `SLOW_BASE_SPEED`, `statsAt50`, `legalSp`, `natureGroups`, `natureHint`, `StatChangeLine`, `ItemTile`, `megaStones`, `ItemIcons.BOOSTER_IDS` (existing).
- Produces:
  - `internal enum class ItemGroup(val label: String) { CHOICE("Choice"), BERRIES("Berries"), BOOSTS("Boosts"), STONES("Stones"), DEFENSIVE("Defensive"), UTILITY("Utility") }`.
  - `internal val BOOST_ITEMS: Set<String> = ItemIcons.BOOSTER_IDS + setOf("lifeorb", "expertbelt", "muscleband", "wiseglasses", "normalgem", "metronome", "scopelens", "widelens", "zoomlens", "lightball", "leek", "weaknesspolicy", "kingsrock")` and `internal val DEFENSIVE_ITEMS = setOf("assaultvest", "focussash", "focusband", "rockyhelmet", "leftovers", "airballoon", "brightpowder", "electricseed", "grassyseed", "mistyseed", "psychicseed", "shellbell")`.
  - `internal fun itemGroup(item: Item, stones: Set<String>): ItemGroup` — id starts with `"choice"` → CHOICE; ends with `"berry"` → BERRIES; in `stones` → STONES; in `BOOST_ITEMS` → BOOSTS; in `DEFENSIVE_ITEMS` → DEFENSIVE; else UTILITY.
  - `internal const val TOP_ITEMS = "Top for this Pokémon"`, `internal const val NOT_IN_CHAMPIONS = "Not in Champions yet"`.
  - `internal fun itemSectionsFor(items: List<Item>, top: List<Pair<Item, Double>>, stones: Set<String>, notInChampions: Set<String>): List<Pair<String, List<Item>>>` — `TOP_ITEMS` (top items that are in `items` and in Champions, usage order), then each `ItemGroup` in enum order (items order, without the top ones and without `notInChampions`), then `NOT_IN_CHAMPIONS`; empty sections left out.
  - `internal fun heldBy(itemId: String, slots: List<TeamSlot>, index: Int, data: GameData): String?` — the display name of the first other slot holding it.
  - `internal fun searchItems(items: List<Item>, query: String): List<Item>` — names first, then descriptions, as `searchMoves`.
  - `internal fun natureOrder(usage: SlotUsage?, roles: Set<SlotRole>, trMember: Boolean): List<Nature>` — at most 4, no repeats: usage natures by share; then the attacker natures; then the bulky ones. Attacker: with `trMember`, PHYSICAL → BRAVE, SPECIAL → QUIET; else PHYSICAL → ADAMANT, JOLLY and SPECIAL → MODEST, TIMID, leaving out every +Speed nature when `TRICK_ROOM_SETTER in roles`; MIXED adds none. Bulky (any of SUPPORT, TRICK_ROOM_SETTER, TAILWIND_SETTER, REDIRECT): with `trMember` RELAXED, SASSY; else IMPISH, CAREFUL when PHYSICAL is in `roles`, else BOLD, CALM.
  - `internal fun trickRoomMember(slots: List<TeamSlot>, form: Species, data: GameData): Boolean` — some slot's move has `MoveKind.TRICK_ROOM` and `form.baseStats.spe <= SLOW_BASE_SPEED` (plan 2's rule).
  - `internal data class StatDelta(val stat: Stat, val from: Int, val to: Int)`, `internal fun natureDeltas(base: Stats, sp: Stats, current: Nature, candidate: Nature, maxSpPerStat: Int): List<StatDelta>` (the stats whose level-50 value changes, `Stat` order) and `internal fun deltaText(d: StatDelta): String` = `"${d.stat.short} ${d.from} → ${d.to}"`.
  - `internal const val RECOMMENDED = "Recommended for this Pokémon"`.
  - `@Composable internal fun SetItemSheet(items: List<Item>, current: String?, megaTypes: Map<String, List<String>>, usage: SlotUsage?, held: (String) -> String?, notInChampions: Set<String>, stones: Set<String>, onPick: (String?) -> Unit, onDismiss: () -> Unit, suggested: @Composable ColumnScope.() -> Unit = {})`.
  - `@Composable internal fun SetNatureSheet(current: Nature, recommended: List<Nature>, usage: SlotUsage?, deltas: (Nature) -> List<StatDelta>, onPick: (Nature) -> Unit, onDismiss: () -> Unit)`.

Item picker (html 18 rows, spec 29): `SetPickerSheet` with title "Choose item", hint `"Search ${items.size} items"`, no Filters, no Order, `clear = "No item"` when `current != null`, `empty = noMatchText("item", false)`. `top` (blank query only): `suggested()`. Sections from `itemSectionsFor(items, usage?.items.orEmpty(), stones, notInChampions)` while the query is blank, else one section of `searchItems`. Under the `TOP_ITEMS` header: `UsageSourceLine(usage.live, usage.source)`. Row: `PickRow(selected = id == current, …, leading = { ItemTile(id, megaTypes[id]) }, trailing = share?.let { { Text("${pct}%", style = numberMid, color = pokiColors.value) } })`, min 72 dp: name `body` 600, `desc` `body` `onSurfaceVariant` (wraps, never cut), and when `held(id) != null` a line: warn glyph in `warning` + `"Held by $name · Item Clause"` in `body` (still pickable). Not-in-Champions items greyed with `NotInChampionsNote`, not pickable (as today). The item list given is plan 3's `itemsForSlot(…)`, so only this Pokémon's own stones show.

Nature picker (spec 30): title "Choose nature", search hint `"Search 25 natures"`, no Filters, no Order. Sections: `RECOMMENDED` (the `recommended` list, under it `UsageSourceLine` when any is in `usage.natures`), then `natureGroups()` without the recommended ones. Row: `PickRow(selected, …, trailing = usage share as "${pct}%" in `numberMid` `value`, with a "+" after it when `!usage.live` (Smogon shares are a lower bound, as the chips show))`: name `body` 600, `StatChangeLine(n, …)`, the deltas `deltas(n).joinToString(" · ", transform = ::deltaText)` in `numberDense` (none for the current nature), `natureHint(n)` in `body` `onSurfaceVariant`.

- [ ] **Step 1: Write `ItemNaturePickerTest` (failing)**

```kotlin
private val data = RealData.data
private fun i(id: String) = data.itemsById.getValue(id)
private val stones = megaStones(data)
private fun usage(items: List<Pair<String, Double>> = emptyList(), natures: List<Pair<Nature, Double>> = emptyList()) =
    SlotUsage(emptyList(), emptyList(), items.map { i(it.first) to it.second }, natures, emptyList(), false, "Smogon · Reg M-C · Nov 2026", false)
@Test fun itemsFallInTheirGroup() = assertEquals(
    listOf(ItemGroup.CHOICE, ItemGroup.BERRIES, ItemGroup.STONES, ItemGroup.BOOSTS, ItemGroup.BOOSTS, ItemGroup.DEFENSIVE, ItemGroup.DEFENSIVE, ItemGroup.UTILITY, ItemGroup.UTILITY),
    listOf("choicescarf", "sitrusberry", "golurkite", "lifeorb", "charcoal", "assaultvest", "focussash", "damprock", "mentalherb").map { itemGroup(i(it), stones) })
@Test fun topForThisPokemonComesFirstAndOnce() {
    val s = itemSectionsFor(data.items, usage(listOf("sitrusberry" to 0.63, "chopleberry" to 0.11)).items, stones, emptySet())
    assertEquals(TOP_ITEMS to listOf(i("sitrusberry"), i("chopleberry")), s.first())
    assertTrue(s.drop(1).none { (_, l) -> i("sitrusberry") in l })
    assertEquals(listOf(TOP_ITEMS, "Choice", "Berries", "Boosts", "Stones", "Defensive", "Utility"), s.map { it.first })
}
@Test fun noUsageHasNoTopSection() = assertFalse(itemSectionsFor(data.items, emptyList(), stones, emptySet()).any { it.first == TOP_ITEMS })
@Test fun notInChampionsComeLast() { val s = itemSectionsFor(data.items, emptyList(), stones, setOf("lifeorb"))
    assertEquals(NOT_IN_CHAMPIONS to listOf(i("lifeorb")), s.last()) }
@Test fun teammateItemsAreMarked() {
    assertEquals("Incineroar", heldBy("sitrusberry", handTeam, 0, data)); assertNull(heldBy("sitrusberry", handTeam, 1, data))
}
@Test fun itemSearchReadsDescriptions() = assertTrue("airballoon" in searchItems(data.items, "immune to Ground").map { it.id })
@Test fun recommendedNaturesFollowUsageThenRole() {
    assertEquals(listOf(Nature.CAREFUL, Nature.IMPISH, Nature.ADAMANT, Nature.JOLLY),
        natureOrder(usage(natures = listOf(Nature.CAREFUL to 0.4, Nature.IMPISH to 0.2)), setOf(SlotRole.PHYSICAL, SlotRole.FAKE_OUT), trMember = false))
    assertEquals(listOf(Nature.QUIET, Nature.RELAXED, Nature.SASSY), natureOrder(null, setOf(SlotRole.TRICK_ROOM_SETTER, SlotRole.SUPPORT, SlotRole.SPECIAL), trMember = true))
    assertEquals(listOf(Nature.MODEST, Nature.BOLD, Nature.CALM), natureOrder(null, setOf(SlotRole.TRICK_ROOM_SETTER, SlotRole.SPECIAL), trMember = false)) // never +Speed on a setter
}
@Test fun theRealStatChangeIsShown() {
    val base = data.speciesById.getValue("incineroar").baseStats; val sp = Stats(32, 2, 0, 0, 32, 0)
    val from = statsAt50(base, sp, Nature.CAREFUL, 32); val to = statsAt50(base, sp, Nature.ADAMANT, 32)
    assertEquals(listOf(StatDelta(Stat.ATK, from.atk, to.atk), StatDelta(Stat.SPD, from.spd, to.spd)), natureDeltas(base, sp, Nature.CAREFUL, Nature.ADAMANT, 32))
    assertEquals("Atk ${from.atk} → ${to.atk}", deltaText(StatDelta(Stat.ATK, from.atk, to.atk)))
}
@Test fun aSlowPokemonOnATrickRoomTeamIsAMember() {
    val tr = listOf(TeamSlot("farigiraf", moves = listOf("trickroom", null, null, null)))
    assertTrue(trickRoomMember(tr, data.speciesById.getValue("farigiraf"), data)); assertFalse(trickRoomMember(handTeam, data.speciesById.getValue("farigiraf"), data))
    assertFalse(trickRoomMember(tr, data.speciesById.getValue("garchomp"), data))
}
```
The `"Not in Champions yet"` and Item Clause texts are pinned here; check `handTeam` holds Sitrus Berry on Incineroar (slot 1) before relying on it.

- [ ] **Step 2: Run, expect compile failures.**
- [ ] **Step 3: Implement the logic, `PickRow`'s `trailing`, `SetItemSheet` and `SetNatureSheet`.** Previews at 360 dp and 1.3×, light and dark. Not placed yet (Task 11).
- [ ] **Step 4: Run `ItemNaturePickerTest`, `PickerLogicTest`, `NotInChampionsItemsTest`, `ChromeCaseTest`, `LiveEverywhereTest`, `SetBuilderPiecesTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: item picker with this Pokemon's top items and groups; nature picker with a recommended order and real stat changes`.

---

### Task 11: Ability cards, the pickers wired into the sheet, duplicate moves blocked (set builder 28, 31)

**Files:**
- Create: `page/AbilityCards.kt`, `test/page/AbilityCardsTest.kt`
- Modify: `page/PokemonSheet.kt`, `page/TeamPage.kt` (the `PokemonSheet(` call passes `doubles = picker.doubles`), `app/src/main/java/app/pokihelp/feature/teams/TeamEditorViewModel.kt` (`onMove`), `brainui/SuggestedItems.kt` (`skip`), `test/page/SetBuilderPiecesTest.kt` (add one test), `test/feature/teams/TeamEditorViewModelTest.kt` (add one test)

**Interfaces:**
- Consumes: Tasks 8, 9, 10; `AbilityEffects`, `SlotUsage`, `roleOf`, `battleAbility`, `itemsForSlot` (set builder).
- Produces:
  - `internal fun pickerUsage(used: Pair<MostUsed, String>?): SlotUsage?` = `SlotUsage(m.moves, m.abilities, m.items, m.natures, m.spreads, m.live, used.second, pairingGuessed = false)` — the very row the "Most used" chips show, so a picker never shows another source's numbers. Pickers never show spreads.
  - `internal fun boostWord(abilityId: String, form: Species, data: GameData): String?` — over every damaging move in `data.moves` with `AbilityEffects.powerMultiplier(abilityId, move, form) > 1.0`: the first of `pulse`, `punch`, `bite`, `slicing`, `sound` that every one of them has as a flag, else `"recoil"` when all have `recoil`, else `"contact"` when all have it, else their one shared type; null when they share none or there are none. Cached per ability id and form.
  - `internal fun abilitySynergy(abilityId: String?, moves: List<Move>, form: Species, data: GameData): String?` — null with no moves or when the ability boosts no move in the game. `n` = the moves with `powerMultiplier > 1.0`: `n > 0` → `"${name} boosts $n of your ${moves.size} moves"`; `n == 0` → `"${name} but no ${boostWord} moves"`, or `"${name} boosts none of your moves"` when `boostWord` is null. `name` = the ability's display name from `data.abilitiesById`.
  - `internal fun recommendedAbility(abilities: List<Ability>, usage: SlotUsage?, moves: List<Move>, form: Species): String?` — the listed ability with the highest usage share when `usage` lists any of them; else the one that boosts the most of `moves` (at least one; a tie gives null); else null.
  - `@Composable internal fun AbilityCards(view: SlotView, form: Species, usage: SlotUsage?, moves: List<Move>, data: GameData, own: Boolean, onPick: (String) -> Unit)`.
  - `TeamEditorViewModel.onMove`: a move id already in another place of that slot leaves the slot unchanged (the same place is fine; clearing is fine). Plan 2's `keepAfterMove` stays.
  - `PokemonSheet(…, doubles: Boolean = true)` and `PokemonSheetContent(…, doubles: Boolean = true)`.

Ability cards (spec 28; html 101 text rows): inside the Ability card, replacing the base chips. First, as plan 3 placed it, the locked Mega chip (`megaAbilityLabel(it)`, disabled, selected) and "Before it Mega Evolves" when `view.megaAbility != null`. Then one `PickRow` per base ability (`selected = slot.ability == a.id`, min 56 dp; `Role.RadioButton` semantics): name `body` 600, then `StatusBadge("Recommended", PixelIcons.check, StatusTone.GOOD)` on the recommended one, `a.desc` in `body` `onSurfaceVariant` (wraps), the not-in-Champions note as today, the share as `trailing` (`"${pct}%"`, `numberMid`, `value`). Under the list: `ReasonLine(Reason("ability:synergy", text, tone = if ("boosts none" in text || " but no " in text) Tone.WARN else Tone.GOOD))` for `abilitySynergy(battleAbility(slot, form), moves, form, data)` — the Mega's ability while the stone is held. "Pick an ability." stays when none is chosen. Foe sets (`own = false`) show the cards without the tap.

Wiring in `PokemonSheetContent`: `val usage = remember(used) { pickerUsage(used) }`, `val form = view.form ?: species`, `val moves = view.moves.filterNotNull()`.
- `Picker.MOVE -> SetMoveSheet(view.learnable, MovePickContext(form, battleAbility(slot, form), view.stats?.atk ?: form.baseStats.atk, view.stats?.spa ?: form.baseStats.spa, view.moves, moveIndex, teammates, usage, data.typeChart), slot.moves.getOrNull(moveIndex) != null, { actions.onMove(index, moveIndex, it); close() }, close)` where `teammates` = the other filled slots as `displayName(species) to slot.moves`.
- `Picker.ITEM -> SetItemSheet(itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item), slot.item, state.megaTypes, usage, { heldBy(it, state.team.slots, index, data) }, state.notInChampionsItems, state.megaTypes.keys, …, suggested = { if (EDITOR_BRAIN_READY) SuggestedItems(data, state, index, skip = usage?.items.orEmpty().mapTo(HashSet()) { it.first.id }) { actions.onItem(index, it); close() } })`.
- `Picker.NATURE -> SetNatureSheet(slot.nature, natureOrder(usage, roleOf(moves, form, usage, doubles), trickRoomMember(state.team.slots, form, data)), usage, { natureDeltas(form.baseStats, legalSp(data, slot.sp), slot.nature, it, state.rules.maxSpPerStat) }, …)`.
- With `data == null` (previews) the pickers fall back to today's shared sheets. The Replace and More sheets stay as they are.

- [ ] **Step 1: Write the failing tests**

`AbilityCardsTest`:
```kotlin
private val data = RealData.data
private fun sp(id: String) = data.speciesById.getValue(id)
private fun mv(vararg ids: String) = ids.map { data.movesById.getValue(it) }
private val claw = sp("clawitzer")
@Test fun synergyCountsTheBoostedMoves() {
    assertEquals("Mega Launcher boosts 3 of your 4 moves", abilitySynergy("megalauncher", mv("waterpulse", "darkpulse", "dragonpulse", "protect"), claw, data))
    assertEquals("Mega Launcher but no pulse moves", abilitySynergy("megalauncher", mv("icebeam", "muddywater", "flashcannon", "protect"), claw, data))
    assertEquals("Iron Fist but no punch moves", abilitySynergy("ironfist", mv("highhorsepower", "protect"), sp("golurk"), data))
    assertNull(abilitySynergy("intimidate", mv("fakeout"), sp("incineroar"), data))
    assertNull(abilitySynergy("megalauncher", emptyList(), claw, data))
}
@Test fun recommendedIsTheMostUsedElseTheBestBooster() {
    val inc = sp("incineroar"); val abil = listOf("blaze", "intimidate").map { data.abilitiesById.getValue(it) }
    val u = SlotUsage(emptyList(), listOf(abil[1] to 1.0, abil[0] to 0.0), emptyList(), emptyList(), emptyList(), false, "Smogon · Reg M-C · Nov 2026", false)
    assertEquals("intimidate", recommendedAbility(abil, u, mv("fakeout"), inc))
    val golurk = sp("golurk"); val g = listOf("ironfist", "klutz", "noguard").map { data.abilitiesById.getValue(it) }
    assertEquals("ironfist", recommendedAbility(g, null, mv("drainpunch", "shadowpunch", "highhorsepower"), golurk))
    assertNull(recommendedAbility(g, null, mv("highhorsepower", "protect"), golurk))
}
@Test fun pickersReadTheChipsOwnRow() {
    val used = mostUsedFor(TeamSlot("incineroar"), parseUsageFile(File("src/main/assets/meta/usage.json").readText()), true, data)!!
    val u = pickerUsage(used)!!
    assertEquals(used.first.moves, u.moves); assertEquals(used.first.items, u.items); assertEquals(used.second, u.source); assertFalse(u.pairingGuessed)
    assertNull(pickerUsage(null))
}
```
`TeamEditorViewModelTest` (its existing store fixture):
```kotlin
@Test fun aMoveCanBeInOnePlaceOnly() = runBlocking {
    // slot 0 holds garchomp with earthquake at place 0: onMove(0, 2, "earthquake") leaves the saved slot unchanged;
    // onMove(0, 0, "earthquake") and onMove(0, 2, "rockslide") work; onMove(0, 0, null) clears place 0
}
```
`SetBuilderPiecesTest` (add):
```kotlin
@Test fun everyPickerIsPlaced() {
    val src = File("$page/PokemonSheet.kt").readText()
    assertEquals(emptyList<String>(), listOf("SetMoveSheet(", "SetItemSheet(", "SetNatureSheet(", "AbilityCards(", "pickerUsage(", "SuggestedItems(").filter { it !in src })
}
```

- [ ] **Step 2: Run the three classes, expect failures.**
- [ ] **Step 3: Implement the cards, `pickerUsage`, the wiring, `SuggestedItems(skip)` and `onMove`.**
- [ ] **Step 4: Run `AbilityCardsTest`, `TeamEditorViewModelTest`, `SetBuilderPiecesTest`, `TeamPageLogicTest`, `MostUsedTest`, `KeepLocksTest`, `UsageItemsTest`, `LiveEverywhereTest`, `ChromeCaseTest`, expect PASS; then the whole suite and `assembleDebug`.**
- [ ] **Step 5: Commit** `Team page: ability cards with usage, effect and synergy; the new pickers in the sheet; a move fits one place`.

---

### Task 12: Full gate, emulator smoke check, phase-3 pictures

**Files:** none changed unless the gate finds a problem (fix it in the owning task's branch, as a new commit).

- [ ] **Step 1: Run the full gate on `redesign` after all merges (in a detached worktree)**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (report the count and the tests added and deleted above); the debug APK builds; lint 0 errors and no warning or hint beyond the baseline: phase 1's 0 errors, 17 warnings, 4 hints, or the set builder gate's counts if they differ (compare `app/build/reports/lint-results-debug.txt`). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff <redesign before phase 3> -- app/src/test` shows no change to the guards in Global Constraints, and each test in "Tests changed on purpose" appears in exactly one task's commit body. `git diff --stat` touches no file outside `page/`, `brainui/`, their tests and the "Shared files".

- [ ] **Step 3: Emulator smoke check (gate; JVM tests cannot see layout)**

1. Install `app\build\outputs\apk\debug\app-debug.apk` with `adb install -r`; start `app.pokihelp/.MainActivity`.
2. Paste team A: Incineroar @ Sitrus Berry (Fake Out, Flare Blitz, Knock Off, Parting Shot), Garchomp @ Choice Scarf, Kingambit @ Black Glasses, Talonflame, Pelipper @ Damp Rock, Archaludon @ Assault Vest, with one unfinished member. Paste team B: Clawitzer @ Life Orb (Water Pulse, Dark Pulse, Ice Beam, Protect; Mega Launcher), Charizard (Blaze). Live data on, Against = Top 20.
3. In each setup, light, dark, 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `reset`) and 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`), open: the Team page, each of the six tabs at the top and scrolled to the end; the member sheet of Incineroar, full header and scrolled (compact header); its move picker (scroll to the end, open the Order sheet, the Filters sheet and its type list, expand one row), item picker, nature picker; the ability cards; Charizard's Mega toggle ("Which Mega?" sheet) and the shiny toggle; Clawitzer's sheet (no usage note, ability synergy line).
4. Look for: a blank area where content should be (a bar, header or sheet that took the whole screen); a control squashed to a thin bar or sliver (strip cells, side tiles, toggles, chips); text cut off or overlapping; a 48 dp target drawn smaller; a list that cannot reach its end; a sheet that does not close with Back and with its X. A finding is fixed in the task that owns the file (new commit, with a source guard test where the cause is a layout rule, like `NavColumnWidthsTest.barKeysThatFillTheHeightSitInARowCappedAtItsContent`), then Step 1 and this step run again. Reset every setting changed above.

- [ ] **Step 4: Pictures on the emulator**

1. The ten page states: 31 Summary at the top; 32 Summary scrolled to the jobs (strip shrunk); 34 Threats; 35 Threats scrolled; 36 Defense; 37 Offense; 38 Speed; 39 Damage; 40 the editor of Incineroar (tap its sprite); 41 the editor scrolled to the moves. Scroll with `adb shell input swipe 540 1600 540 900`.
2. Capture all ten at 411 dp light and dark (`adb shell cmd uimode night yes`/`no`), and all ten at 360 dp and at 1.3× text, light: 40 pictures, `adb exec-out screencap -p > <scratchpad>\p3\<frame>-<setup>.png`.
3. The pickers at 411 dp light and dark, and at 360 dp × 1.3×: the move picker (coverage strip and marks), its Filters sheet with two filters on, the item picker (Top for this Pokémon and a "Held by" mark), the nature picker (Recommended with stat changes), Clawitzer's ability cards with the synergy line, the pinned header with the Mega and shiny toggles, the compact header, the "Which Mega?" sheet.
4. Also one picture each of: a drag in progress in the strip, the Handled threats group, the Speed member cards, the Damage attack lists, the Left to do card, Pro mode Summary, a shiny Mega in the strip. Reset every setting changed above.

- [ ] **Step 5: Report** what changed, what still differs from the frames and why (see "Decisions"), the tests changed on purpose, test and lint counts, the smoke check's findings and fixes, and the pictures. Do not claim a setup was checked if its picture was not taken.

---

## Decisions where the spec left room

- **Against's place (Q46 a, one place):** directly under the tab's headline card: Threats after the headline hero, Damage after the verdict hero; Speed has no headline, so Against comes first. The frames put it lower on Speed and Damage.
- **"Top 20" on the Summary:** the credit's second line is phase 1's "Doubles · updated …" (Q16), so the Summary adds one muted line "Against Top 20" above the credit; the frames carried "Top 20" in the credit.
- **The grade's teams row:** it shows plan 1's `gradedAgainst(threats)` line with the Sample tag only for sample threats, and opens the list of graded teams only when the threats come from teams; Score details is its own card at the bottom.
- **Hero band colours:** by tone, from the KO scale bands: good → Safe, warn → 2HKO, bad → OHKO, neutral → `outlineVariant`.
- **Strip names:** shown only when the longest of the six fits its cell plus the gap; otherwise no names (360 dp, 1.3×). No name step-down. The strip draws the Mega a stone makes and a shiny slot shiny.
- **Shrink rule:** the strip and the editor header shrink after 24 dp of scroll and only when the page can still scroll past the saved height; they grow back at the top. A tab change scrolls to the top.
- **Offense guess steps:** a dashed `value` border on the track colour (dashes = guesses).
- **Editor Item and Nature fields:** label above the value, through a `stacked` option on the shared field (default off, so Counters, My Pokémon and the calc keep theirs).
- **Pickers are team-editor sheets in `page/`:** `SetMoveSheet`, `SetItemSheet`, `SetNatureSheet`; the shared sheets stay for the calc, Counters, My Pokémon and the optimizer. Their names contain the old ones, so the unchanged guard still finds each picker placed.
- **One usage row on the sheet:** pickers read `pickerUsage(used)`, the row the chips show, so a picker and the chips can never disagree; spreads are not shown in pickers.
- **Picker frame:** the Pokémon picker's pattern (137): search and Filters on one row, the Order row under it that hides on scroll, the filters in their own sheet, column heads at the end of the Order row.
- **Move rows:** a tap picks; a trailing chevron opens the effect text, so the row keeps one action. The weaker-stat mark is a muted word, not a dimmed row (dimming would fail contrast).
- **Move filters:** within category, type and kind any pick matches; marks and groups must all hold. "Popular" means at least `POPULAR_SHARE` (30%) of sets; it is offered only with usage. "Ability boost" is offered only when the ability boosts some move.
- **Coverage strip:** what the moves in the other places hit super-effectively; each row says what it adds. The move being replaced does not count.
- **Ability cards replace the ability chips** (spec 28 over frame 40's chips): one row per ability with share, effect and a Recommended badge, the synergy line under them. The synergy word ("pulse", "punch", a type) is read from `AbilityEffects` itself, so it cannot drift from the scoring.
- **Recommended ability:** the most used; with no usage, the one that boosts most of the current moves; else none.
- **Item groups:** the six groups with the exact id lists above; top items show once (in Top, not again in their group); a teammate's item is marked "Held by X · Item Clause" and stays pickable (it is one fact: Item Clause is always on). The brain's `SuggestedItems` stay under Top and skip what Top lists.
- **Recommended natures:** usage first, then the role rule (no +Speed on a Trick Room setter, −Speed only for a Trick Room member), at most four; stat changes are shown against the current nature.
- **Pinned header toggles:** words in the full header ("Mega", "Shiny" chips), icons in the compact one, same spoken labels. The Mega toggle gives or removes this Pokémon's own stone (two stones ask which); Undo brings the old item back. Shiny moves from plan 3's header icon to this row.
- **Duplicate moves:** the picker row shows "In move N" and cannot be picked; the view model refuses the same move in a second place. Old imports with a duplicate still show the break under its second copy.
- **No usage note:** `NO_USAGE_TEXT` and one plain line of why, in the credit's place; the tips card keeps its own note.
- **Not done here, on purpose:** name chips in Inter ("Choice Scarf" stays in the pixel face by the chip's own length rule; a per-chip font option belongs to the design system); the Undo button keeps its own tile (its file, `history/HistoryBar.kt`, is phase 10's); phase 1's parked design-system minors stay parked (this phase does not touch `core/designsystem`).
