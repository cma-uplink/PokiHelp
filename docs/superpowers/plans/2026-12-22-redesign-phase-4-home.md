# Wardeko redesign, phase 4: Home and the search page — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Home takes the layout of frames 03 (mascot line, one hero team card, tool tiles, ladder and tournament as two cards with their own sources, season card), and search leaves Home for its own full-screen page (frames 100, 100b, 100c) that every tab's search icon and the launcher's Search shortcut open.

**Architecture:**
- Search gets its own view model and screen in `feature/search` (next to `GlobalSearch.kt`, which already holds the tool and team matching). Home's inline search, its state in `HomeViewModel` and its result rows are removed; their tests move with them.
- The search page is a new route `Routes.SEARCH` with no top bar from the shell and no bottom bar. The shell change is small and listed first ("Shared files") so the coordinator can merge it after phases 2 and 3.
- Home keeps its view model and pager; the cards are redrawn in `HomeCards.kt`, with the few new decisions (glance source kind, tournament source, ladder value, season split, sprite sizes, tool columns) as small pure functions with tests.
- The mascot line is a Home composable built from the existing mascot pieces (`MascotSpot`, `MascotState`); `core/designsystem/mascot` is not edited.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 03-home (01, 02, 03 with dark, 360 dp, 1.3×) and 100/100b/100c, conflicts H1–H8, S1–S4, DS31, questions Q50–Q60 and Q17, Q22, Q23, Q24. The mascot rules are `docs/superpowers/specs/2026-12-21-living-mascot-design.md` (Home: greeting and new-data surprise; Quiet: no automatic bubbles; Off and Pro mode: no spot). The design is outside the repo and read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`CHANGE-NOTES.md` "Home" and "Search and Dex (100–107)", `html/03-home/*.html`, `html/09-search-dex-100-107/100*.html`, `png/03-home/`, `png/09-search-dex-100-107/100*`). Never run anything in it and never copy its files into the repo. Every value an implementer needs is copied here.

**Builds on phase 1** (`docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md`), merged into `redesign` (layout fixes at `7d9e28f7`). This plan uses its names as built, checked on `redesign` at `1214e278` (2026-12-22): `AppIcon(meaning, contentDescription, modifier, size)`, `AppIconSize.header/menu/tile/button` (32/28/24/20 dp, `ds/Tokens.kt`), `IconMeaning` (`ds/art/AppIcons.kt`), `PixelIconButton(…, boxed = false)`, `PixelDivider()` (the solid divider; no `DashedDivider` is left), `PixelCard(modifier, color, selected, onClick, kind, band, chevron, content)` (Hero: 5 dp band, content 18 dp in), `PixelBottomSheet(onDismissRequest, modifier, title = null, content)`, `PixelButton(…, size = PixelButtonSize.Compact)`, `LocalDenseTokens.current.chipTile` (40 dp; the static `Dense.chipTile` may not be read outside `Tokens.kt`/`ProDensity.kt`, `ControlSizesTest` guards it), `SourceLine(label, source, url, modifier, dataRegulation, selectedRegulation, format = LocalFormatName.current)` (in `main/feature/pro/ProUi.kt`; a `label` of `SAMPLE_LABEL` draws the Sample tag), `liveSourceLines(source, format)` (`main/core/data/meta/SourceAttribution.kt`), `LocalFormatName` (`ds/components/DataSourceLine.kt`), `pokiType.eyebrowNow(text)` (takes the caps text), the teal `PixelProgressBar`, the 48 dp `PokemonListRow(number, name, types, spriteId, modifier, trailingValue, trailingLabel, onClick, spriteModifier, owned, note, …)` with the green owned check, `ActionSheet`, `StatusBadge` and `GuessTag` in `ds/components`, and the top bar's `barActions(BarTab.Home) == ["search", "settings"]` whose search for now sends `searchRequests` and goes to Home. If a name differs on the tip you start from, use the merged one and say so in the commit body.

**Icon parameter name (decided: `icon`):** every type this plan touches already names its `IconMeaning` `icon` (`HomeTool.icon`, `SearchTool.icon: IconMeaning`, `LinkHeader(text, icon, openLabel, onOpen)`, `SectionHeader(…, icon)`, `SectionCard(…, icon)`). This plan adopts `icon` and renames nothing (it was written with `meaning`). Types it does not touch keep their names: `AppIcon(meaning, …)`, `appIconVector(meaning)`, `SheetAction.meaning`, `PixelNavItem.meaning`, `ProTool.meaning`, the shell's `Tab.meaning`.

**Paths:** `main/` = `app/src/main/java/app/pokihelp/`; `test/` = `app/src/test/java/app/pokihelp/`.

## Global Constraints

- **Branch:** phase 4 runs on its own branch off `redesign` in its own worktree, built at the same time as phases 2 and 3. Inside phase 4, tasks run in wave order (see "Waves"). No push, merge to `main`, tag, release or version change. The coordinator commits and merges.
- **Files:** only `main/feature/home/*`, `main/feature/search/*`, `main/feature/dex/SearchUi.kt` and their tests, plus the shared files listed below (Task 7 only). Dex screens (`DexScreen.kt`, `Detail*`, `AbilityPage.kt`, `ItemPage.kt`) are phase 5: not changed. `feature/meta` and `feature/ranked` code is read, never changed.
- **Libraries:** none added.
- **Never drop information:** Recent searches stay (Q57); every search group stays: Tools, Teams, Pokémon with "Open in Dex", Moves, Abilities with "Pokémon with X · n", Items, the filter chips, the no-results state, and the cut count "20 of 64" (Q59). Home keeps every card and state it has today (update card, no-team card, teams error, loading skeleton, partial team, 6+ teams page, every pick-up kind, Smogon movers, live movers, other-regulation warning, Sample tag, winner-only card, no meta card, season without goal).
- **Sources:** live data names source and date. The credit stays verbatim, `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/` (phase 1's two-line live `SourceLine`). Smogon is only a whole fallback and is labelled: when Home's glance or Meta now uses Smogon, the Smogon source line sits in the same spot as the live credit would (Q17, Q53); Sample shows the Sample tag. The tournament card names its own source (Limitless or Sample), never the ladder's. Guesses stay labelled.
- **Legal:** the fan-app disclaimer stays word for word (no screen here changes it).
- **Colour:** gold only for the one main action (Home: "Open team"; no team: "New team") or a selection. Teal (`value`) for set values (season bar). Status always glyph + word.
- **Touch and text:** every target ≥ 48 dp (Q52: the attention lines stay 48 dp, not the html's 44). Every height is a minimum (`heightIn(min = …)`), never fixed (Q22); the mascot line grows when its bubble wraps (Q51). Works at 320–411 dp, 1.3× and 2× text, light, dark, RTL, reduced motion, Pro mode.
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls (`LazyColumn` items, the search page's list, Home's page): there it does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way). Siblings that must share the tallest height sit in a Row with `height(IntrinsicSize.Min)` and then take `fillMaxHeight()` (Task 3's tool tiles), or each take the same `heightIn(min = …)`. JVM tests cannot see layout, so the emulator smoke check in Task 8 is part of the gate.
- **Pixel font:** only short labels; the tool tiles use the body face (Inter, `body` 14/20 weight 600, tracking −0.01 em) with full labels (Q54).
- **Singles (Q24):** same layouts; the glance line reads "Top 6 · Singles · updated …"; the tournament card stays hidden in Singles as today.
- **Loading, error, empty (Q23):** today's states are kept and restyled with the new cards and tokens; the skeleton stays.
- **Tests:** a test that pins the old look is changed on purpose in the one task listed for it. Never weaken or delete a test to make it pass; a test whose code moves goes with it, unchanged except its package. These guards stay green and unchanged: `NoticesTest`, `LegalPagesTest`, `ToolSourcesTest`, `LiveEverywhereTest`, `LiveThreatsTest`, `TeamPartsTest`, `ProHubTest`, `HomeLogicTest.everyOldHomeDestinationIsStillReachable`, `HomeLogicTest.theMoversSayWhatTheyAreAndWhenTheUsageIsAnotherRegulation`, `MascotHomeTest`, `TeamPagerHeightTest`, `GlobalSearchTest`; phase 1's guards `ControlSizesTest`, `DividerTest`, `BadgesAndMenusTest`, `NavColumnWidthsTest`, `TopBarFitTest`.
- **Line endings:** files are CRLF; keep each file's endings (a scripted edit reads with `newline=''` and writes CRLF).
- **Comments:** keep existing comments unless the code they describe changes or moves (a moved comment moves with its code).
- **Gradle** (PowerShell, worktree root): one class `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.search.SearchViewModelTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p4" --console=plain`. Never a plain `gradlew --stop`. At most 3 builders at once across all phases (RAM).
- **Commits:** at least one per task, style `Home: ladder and tournament as two cards, each with its own source`, a body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug`. Run integration tests in a separate detached worktree, never in the worktree being merged into (phase 1 ruling).

## Shared files (Task 7 only; the coordinator sequences this merge after phases 2 and 3)

Exact, minimal changes. Nothing else in these files changes in phase 4.

1. `main/ui/PokiHelpAppUi.kt`
   (Line numbers from `1214e278`.)
   - `object Routes`: add `const val SEARCH = "search"` (after `MOVE`, line 289).
   - Delete the `searchRequests` channel (line 360, `Channel<Unit>(Channel.CONFLATED)`, "Buffered so a tap made before Home is composed …") and the `dexSearchRequests` channel (line 372, "A launcher shortcut's Search focuses the Dex search field …"). `dexSearches` (line 368) stays.
   - Shortcut collector (line 398, today `if (s == Shortcut.SEARCH) dexSearchRequests.trySend(Unit); goTop(s.route)`) becomes: `shortcuts.collect { s -> if (s == Shortcut.SEARCH) nav.navigate(Routes.SEARCH) { launchSingleTop = true } else goTop(s.route) }`.
   - `MainTopBar(…, onSearch = …)` (line 438, today `{ searchRequests.trySend(Unit); goTop(Routes.HOME) }`, one lambda for every tab): `onSearch = { nav.navigate(Routes.SEARCH) { launchSingleTop = true } }`. Phase 1 left no `showSearch` parameter.
   - `topBar`: the sub-screen branch (line 444) becomes `else if (route != Routes.POKEMON && route != Routes.TEAM && route != Routes.SEARCH) {` (the search page draws its own back and field; the bottom bar already shows only on tabs).
   - `composable(Routes.HOME)` (lines 506–516): `HomeScreen(it, snackbar, onOpen = { r -> if (tabs.any { t -> t.route == r }) goTop(r) else open(entry, r) })` (no `searchRequests`, no `onOpenDexSearch`).
   - `composable(Routes.DEX)` (lines 517–529): drop the `focusRequests = remember(dexSearchRequests) { … }` argument (line 523; DexScreen keeps its default; Dex code is not touched).
   - New destination after `composable(Routes.HOME)`:
     ```kotlin
     composable(Routes.SEARCH) { entry -> Dissolving {
         CompositionLocalProvider(LocalNavAnimatedScope provides this) {
             data?.let {
                 SearchScreen(
                     it, onOpen = { r -> if (tabs.any { t -> t.route == r }) goTop(r) else open(entry, r) },
                     onOpenDexSearch = { q -> dexSearches.trySend(q); goTop(Routes.DEX) },
                     onBack = dropUnlessResumed { nav.popBackStack() },
                 )
             } ?: LoadingSkeleton()
         }
     } }
     ```
     and `import app.pokihelp.feature.search.SearchScreen`.
2. `main/ui/Shortcuts.kt` (line 7, today `Routes.DEX`): `SEARCH("app.pokihelp.action.SEARCH", Routes.SEARCH),` (Q56).
3. `app/src/main/res/values/strings.xml` (line 4): `shortcut_search_long` "Search the Dex" → "Search Pokémon and tools" (the shortcut no longer opens the Dex; 24 characters, under the launcher's 25). `shortcut_search_short` (line 3) stays "Search".
4. `test/ui/ShortcutsTest.kt` (pins the old target, changed on purpose): in `actionsMapToTheirTabs` replace `assertEquals(Routes.DEX, Shortcut.SEARCH.route)` (line 13) with `assertEquals(Routes.SEARCH, Shortcut.SEARCH.route)`.

Merge notes for the coordinator: phase 3 may also edit `PokiHelpAppUi.kt` (routes, `NavHost` destinations); phase 2 does not. Set builder plan 3 Task 4 edits it too (line 158 import and line 559: `slotToCalcSide` → `calcAttackerFromSlot`), a different hunk. The hunks above are self-contained; apply them on top of whatever merged first. `TopBarFitTest` is not changed here (phase 1 already gives Home its search icon).

### Parallel track: set builder plan 3 (Mega and shiny)

`docs/superpowers/plans/2026-12-22-set-builder-3-mega-shiny.md` runs on `redesign` at the same time. Whichever merges second rebases on the other and keeps the other's additions. Overlap with this plan:
- Task 6 there edits `main/feature/home/HomeCards.kt:278` (the team card's six `SpriteSlot`s pass `TeamMember.shiny`; `TeamMember` in `ds/components/TeamCard.kt` gains `shiny: Boolean = false`, filled by `teamListItems`). This plan's Task 5 redraws that sprite row (`teamSpriteDp`): it keeps `shiny = it.shiny` on each team sprite. The All teams page, winner, ladder, pick-up and Recent Pokémon sprites never pass shiny (set builder 3 inventory: "Everything else — never").
- Task 7 there adds `PokemonListRow(…, shiny: Boolean = false)`. The search page's Pokémon rows (Task 4 here) leave it at its default: search results are not the user's own Pokémon (today's Home search sprite, `HomeScreen.kt:371`, is listed "never" there).
- Task 4 there edits `PokiHelpAppUi.kt` (see merge notes above).

## Review Focus

- **A tip chip that does nothing useful:** tapping "speed>100" (or any tip) must give a parsed filter, not an unknown filter or a half-typed query that keeps old results. Owned by Task 4 (`everyTipIsAKnownFilter`).
- **A broken or empty teams store:** search must still find tools and Pokémon; Home showing its teams error must not empty the search. Owned by Task 1 (`aBrokenTeamsStoreStillSearchesTheRest`).
- **Glance threats from Smogon or Sample:** the line under the team card names Smogon (or shows the Sample tag) in the live credit's place, never the live credit. Owned by Task 2 (`glanceNamesWhereItsThreatsComeFrom`).
- **Long season goals:** "Win rate 55.0% of 60% (needs 10 matches, 4 played)" split into label and value loses no word, and TalkBack still hears the old sentence. Owned by Task 2 (`seasonGoalSplitLosesNoWords`).
- **Tool tiles on the smallest phone at 1.3×:** two columns, each label whole on one line at 320 dp. Owned by Task 3 (`threeColumnsOnlyWhenEveryLabelFitsOneLine`).
- **Pages that look fine in tests but not on a phone:** blank areas, a control squashed to a sliver, a row that fills the screen. Owned by Task 8's smoke check.

## Waves (what can run in parallel)

| Wave | Tasks (parallel inside a wave, separate worktrees if builders allow) | Needs |
|---|---|---|
| A | 1 Search state · 2 Home data · 3 Tool tiles | phase 1 merged |
| B | 4 Search page · 5 Home cards · 6 Mascot line | 4 after 1; 5 after 2 and 3; 6 none |
| C | 7 Search route, shared files, Home without its search | everything before |
| D | 8 Full gate and pictures | 7 |

Overlaps: Tasks 3 and 5 both edit `HomeCards.kt` (3: `HomeTool`, `HOME_TOOLS`, `HomeTools` only; 5: every other card), so 5 starts from 3's merge. Task 5 edits only `home()` in `HomeScreen.kt`; Task 7 edits the rest of it. With the 3-builder cap shared by phases 2–4, the coordinator may run phase 4's tasks one at a time in the table's order.

## Tests that pin the old look (each changed in exactly one task)

| Test | Task | Change |
|---|---|---|
| `HomeViewModelTest.filteredCountShowsHowManyWereCut` | 1 | removed from `HomeViewModelTest`; rewritten as `SearchLogicTest.groupCountShowsHowManyWereCut` ("20 of N", "1"; eyebrow holds "Pokémon") |
| `HomeViewModelTest.emptyQueryClearsResultsAtOnce`, `toolsArriveWithTheOtherGroups`, `halfTypedFilterKeepsTheLastResults`, `recentsKeepOrderAndDropUnknownIds` | 1 (copied), 7 (deleted from Home) | moved to `SearchViewModelTest`, same assertions on `SearchViewModel` |
| `HomeToolsTest.twoRowsOfThreeThatOpenDifferentScreens`, `aWholeWordFitsEveryTile` | 3 | "Tracker" label, spoken names, Inter column rule |
| `ShelfColumnsTest` (4 tests) | 7 | moved to `test/feature/search/` with `RecentPokemon`, package line only |
| `ShortcutsTest.actionsMapToTheirTabs` | 7 | Search opens `Routes.SEARCH` |

`HomeViewModelTest.cachedLiveThreatsReplaceTheSmogonOnesOnHome` and `theSmogonGlanceNamesItsSourceToo` keep their assertions (the glance's `source` string, read by TalkBack, does not change).

---

### Task 1: Search state in its own view model

**Files:**
- Create: `main/feature/search/SearchLogic.kt`, `main/feature/search/SearchViewModel.kt`
- Not modified: `main/feature/search/GlobalSearch.kt` (phase 1 already made it `SearchTool(name, line, route, icon: IconMeaning, words)`; this plan keeps the name `icon`)
- Test: create `test/feature/search/SearchViewModelTest.kt`, `test/feature/search/SearchLogicTest.kt`; modify `test/feature/home/HomeViewModelTest.kt` (delete `filteredCountShowsHowManyWereCut` only, line 123)

**Interfaces:**
- Consumes: `search(query, data, limitPerGroup = 20)` (`main/core/domain/Search.kt`), `matchTools(query, tools, limit)`, `matchTeams(query, teams, limit)`, `searchTools()` (`GlobalSearch.kt`), `teamListItems(teams, data)` (`main/feature/teams/TeamsScreen.kt:81`), `TeamsState(teams, unreadable, error)`, `Team`.
- Produces:
  - `data class SearchUiState(val query: String = "", val results: SearchResults? = null, val foundTools: List<SearchTool> = emptyList(), val foundTeams: List<TeamListItem> = emptyList(), val recent: List<Species> = emptyList())`
  - `class SearchSources(val teams: Flow<TeamsState>, val pending: Flow<Map<String, Team>> = flowOf(emptyMap()), val recent: Flow<List<String>> = flowOf(emptyList()))`
  - `class SearchViewModel(data: GameData, from: SearchSources, work: CoroutineDispatcher = Dispatchers.Default) : ViewModel()` with `val state: StateFlow<SearchUiState>` and `fun onQuery(q: String)`.
  - `internal fun speciesCountText(r: SearchResults): String` ("20 of 64" when cut, else the size); `internal fun groupSpoken(label: String, count: String): String` ("Pokémon, 20 of 64"); `internal val SEARCH_HINTS = listOf("Search Pokémon, moves, abilities, items", "Search Pokémon, moves, items", "Search")`.
  - `SearchTool.icon: IconMeaning` as it is (drawn with `AppIcon` in Task 4).

The view model does what `HomeViewModel` does today (HomeViewModel.kt:230-257: `queries`, `tools`, the recent collector at 235, the pipeline at 237, `onQuery` at 254): 150 ms debounce, `mapLatest` on `work`, a half-typed filter (`incomplete`) keeps the last results, an empty query clears every group at once. Teams to match come from the store itself, not from Home's page: the latest `TeamsState` with unsaved editor copies laid over it as Home does (`pending[it.id]?.copy(folder = it.folder) ?: it`), mapped by `teamListItems`; an error state or a failing flow gives no teams. `recent` maps ids through `data.speciesById`, dropping unknown ones, in order.

- [ ] **Step 1: Write the failing tests**

`SearchViewModelTest`: copy `emptyQueryClearsResultsAtOnce`, `toolsArriveWithTheOtherGroups`, `halfTypedFilterKeepsTheLastResults` and `recentsKeepOrderAndDropUnknownIds` from `HomeViewModelTest` unchanged except the subject: `SearchViewModel(RealData.data, SearchSources(teams, recent = recent), work = dispatcher)` (same `StandardTestDispatcher`, `setMain`/`releaseMain`, same polling loop). Add:
```kotlin
@Test fun teamsAreFoundFromTheStoreWithoutHome() = runTest(dispatcher) {
    val vm = vm(teams = flowOf(TeamsState(listOf(Team("a", "Rain Balance"), Team("b", "Sun")))))
    vm.onQuery("rain"); settle(vm)
    assertEquals(listOf("Rain Balance"), vm.state.value.foundTeams.map { it.name })
}
@Test fun anUnsavedRenameIsFoundByItsNewName() = runTest(dispatcher) {
    val vm = vm(teams = flowOf(TeamsState(listOf(Team("a", "Old")))), pending = flowOf(mapOf("a" to Team("a", "Rain Balance"))))
    vm.onQuery("rain"); settle(vm)
    assertEquals(listOf("a"), vm.state.value.foundTeams.map { it.id })
}
@Test fun aBrokenTeamsStoreStillSearchesTheRest() = runTest(dispatcher) {
    for (teams in listOf(flowOf(TeamsState(emptyList(), error = true)), flow<TeamsState> { throw IllegalStateException("boom") })) {
        val vm = vm(teams = teams); vm.onQuery("calc"); settle(vm)
        assertEquals(Routes.CALC, vm.state.value.foundTools.first().route)
        assertEquals(emptyList<TeamListItem>(), vm.state.value.foundTeams)
    }
}
```
(`settle` = the existing `advanceTimeBy(1000)` + polling loop, as a private helper.)

`SearchLogicTest`:
```kotlin
@Test fun groupCountShowsHowManyWereCut() {
    val r = search("type:fire", RealData.data)
    assertEquals("20 of ${r.speciesTotal}", speciesCountText(r))
    assertEquals("1", speciesCountText(search("garchomp", RealData.data).let { it.copy(species = it.species.take(1), speciesTotal = 1) }))
    // Only an unknown filter: no Pokémon, but the chip is still there to explain.
    val unknown = search("move:zzzzz", RealData.data)
    assertEquals(true, unknown.isEmpty); assertEquals(1, unknown.filters.size)
}
@Test fun groupHeaderSpeaksLabelAndCount() = assertEquals("Pokémon, 20 of 64", groupSpoken("Pokémon", "20 of 64"))
@Test fun hintsGoLongestFirstAndEndOnSearch() { assertEquals("Search", SEARCH_HINTS.last()); assertEquals(SEARCH_HINTS.sortedByDescending { it.length }, SEARCH_HINTS) }
```
Delete `HomeViewModelTest.filteredCountShowsHowManyWereCut` (its assertions now live in `groupCountShowsHowManyWereCut` with the new label form). `speciesCountLabel` in `HomeScreen.kt` stays until Task 7 deletes Home's search.

- [ ] **Step 2: Run, expect compile failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.search.*" --console=plain`

- [ ] **Step 3: Implement `SearchLogic.kt` and `SearchViewModel.kt`** (`GlobalSearch.kt` and `GlobalSearchTest` stay unchanged).

- [ ] **Step 4: Run the Step 2 command, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Search: its own view model, teams from the store` (body: `filteredCountShowsHowManyWereCut` → `SearchLogicTest.groupCountShowsHowManyWereCut`; four search tests copied to `SearchViewModelTest`).

---

### Task 2: Home data for the new cards

**Files:**
- Modify: `main/feature/home/HomeLogic.kt`
- Test: `test/feature/home/HomeLogicTest.kt` (new tests only)

**Interfaces:**
- Consumes: `sourceLabel(live, updated)`, `dateText(date: String)` (`feature/meta/MetaLogic.kt`; `feature/ranked/Seasons.kt` has a two-argument `dateText` too, so pass a lambda if `::dateText` is ambiguous), `liveSourceLines(source, format)` (phase 1), `UsageRow(mon, species, name, mover, rankOnly)`, `MoverRow(mon, kind, delta, places)`, `percentText` (`feature/pro/ProUi.kt`; `ds/Scales.kt` has another, use the ProUi one), `TournamentFile.source/sourceUrl/label`. Today `TeamGlance(grade, attention, fine, source, sourceUrl)` and `teamGlance(team, data, doubles, brain, threatIds, checkCancel, usage, label, updated)` (`HomeLogic.kt` 83, 111); `MetaNow(movers, label, source, sourceUrl, winner, winnerLabel, moversTitle, regulationNote, top)` (160).
- Produces:
  - `TeamGlance(…, val top: Int = 0, val liveDate: String? = null, val usageLabel: String? = null)`: `teamGlance` sets `top = threats.size`, `liveDate = updated?.let(::dateText)` ("22 Dec 2026"), `usageLabel = label` (null for the sample order). `source` and `sourceUrl` keep today's values.
  - `enum class GlanceSourceKind { LIVE, SMOGON, SAMPLE }`; `fun glanceSourceKind(g: TeamGlance): GlanceSourceKind?` — null when `g.source == null`; `LIVE` when `liveDate != null`; `SAMPLE` when `usageLabel == null`; else `SMOGON`.
  - `fun glanceFormatPrefix(top: Int, format: String?): String` = `"Top $top · $format"`, or `"Top $top"` without a format. Passed as phase 1's `format` argument, so the live line's second row reads "Top 6 · Doubles · updated 22 Dec 2026" (Q16: no regulation).
  - `MetaNow(…, val winnerSource: String? = null, val winnerUrl: String? = null)`: set from `tournaments.source` / `tournaments.sourceUrl` whenever `winner != null`, in every branch of `metaNow` (H2).
  - `sealed interface LadderValue { data class Rank(val rank: Int) : LadderValue; data class Places(val mover: MoverRow) : LadderValue; data class Usage(val percent: String, val mover: MoverRow?) : LadderValue }`; `fun ladderValue(row: UsageRow): LadderValue` — `row.rankOnly` with a `places` mover → `Places`; `row.rankOnly` otherwise → `Rank(row.mon.rank)`; not rank-only (Smogon) → `Usage(percentText(row.mon.usage), row.mover)` (Q53: percent and trend, no bar).
  - `fun seasonGoalParts(text: String): Pair<String, String>` — label = the first of `"Win rate"`, `"Matches"`, `"Rating"`, `"Wins"`, `"Rank"` that `text` starts with (followed by a space), value = the rest after that space; no match → `text to ""` (Q119: split in the UI, the old string stays for TalkBack).

- [ ] **Step 1: Write the failing tests** (in `HomeLogicTest`)

```kotlin
@Test fun liveGlanceKnowsItsTopAndDate() {
    val g = teamGlance(team("garchomp"), data, true, brain, listOf("garchomp", "incineroar"), label = BATTLE_DATA_NAME, updated = "2026-12-22")
    assertEquals(2, g.top); assertEquals("22 Dec 2026", g.liveDate); assertEquals(GlanceSourceKind.LIVE, glanceSourceKind(g))
}
@Test fun glanceNamesWhereItsThreatsComeFrom() {
    assertEquals(GlanceSourceKind.SMOGON, glanceSourceKind(teamGlance(team("garchomp"), data, true, brain, listOf("garchomp"), label = "Smogon")))
    assertEquals(GlanceSourceKind.SAMPLE, glanceSourceKind(teamGlance(team("garchomp"), data, true, brain, listOf("garchomp"))))
    assertNull(glanceSourceKind(teamGlance(team("garchomp"), data, true, brain, emptyList()))) // nothing checked, nothing to name
}
@Test fun liveGlanceLineNamesTopFormatAndDate() {
    val credit = sourceLabel(live = true, updated = "22 Dec 2026")
    assertEquals("Top 6 · Doubles · updated 22 Dec 2026", liveSourceLines(credit, glanceFormatPrefix(6, "Doubles"))!!.detail)
    assertEquals("Top 6 · Singles · updated 22 Dec 2026", liveSourceLines(credit, glanceFormatPrefix(6, "Singles"))!!.detail)
    assertEquals("Top 6 · updated 22 Dec 2026", liveSourceLines(credit, glanceFormatPrefix(6, null))!!.detail)
}
@Test fun theWinnerNamesItsOwnSource() {
    val tours = MetaFixtures.tournamentFile(tournaments = listOf(MetaFixtures.tournament("t", 64, teams = listOf(MetaFixtures.team(1, "garchomp")))))
    for (m in listOf(metaNow(data, usage, tours, true)!!, metaNow(data, null, tours, true)!!)) {
        assertEquals(tours.source, m.winnerSource); assertEquals(tours.sourceUrl, m.winnerUrl)
    }
    assertNull(metaNow(data, usage, null, true)!!.winnerSource) // no winner, no winner source
}
@Test fun ladderRowsShowRankPlacesOrUsage() {
    val mon = MetaFixtures.mon("garchomp", 1, 0.30, 0.28)
    assertEquals(LadderValue.Rank(1), ladderValue(UsageRow(mon, chomp, "Garchomp", null, rankOnly = true)))
    val up = MoverRow(mon, Mover.RISING, 6.0, places = true)
    assertEquals(LadderValue.Places(up), ladderValue(UsageRow(mon, chomp, "Garchomp", up, rankOnly = true)))
    val smogon = metaNow(data, usage, null, true)!!.rows.first() // Incineroar, 25% now, down from 35%
    assertEquals(LadderValue.Usage("25.0%", smogon.mover), ladderValue(smogon))
}
@Test fun seasonGoalSplitsLabelAndValue() {
    assertEquals("Wins" to "1 of 20", seasonGoalParts("Wins 1 of 20"))
    assertEquals("Matches" to "2 of 4", seasonGoalParts("Matches 2 of 4"))
    assertEquals("Rating" to "not logged of 1,800", seasonGoalParts("Rating not logged of 1,800"))
    assertEquals("Rank" to "Master Ball", seasonGoalParts("Rank Master Ball"))
    assertEquals("Win rate" to "55.0% of 60% (needs 10 matches, 4 played)", seasonGoalParts("Win rate 55.0% of 60% (needs 10 matches, 4 played)"))
    assertEquals("Something" to "", seasonGoalParts("Something"))
}
@Test fun seasonGoalSplitLosesNoWords() {
    // Every goal kind as goalProgress writes it: label + " " + value is the sentence TalkBack keeps hearing.
    val played = listOf(match("2026-12-02", MatchResult.WIN), match("2026-12-03", MatchResult.LOSS))
    for (kind in GoalKind.entries) {
        val text = goalProgress(Goal("g", kind, 10, label = "Master Ball"), season, played).text
        val (label, value) = seasonGoalParts(text)
        assertEquals(text, "$label $value"); assertTrue(text, value.isNotEmpty())
    }
}
```
(`Goal(id, kind, target, label, done)` is today's model; `RANK` writes its `label`.)

- [ ] **Step 2: Run, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.home.HomeLogicTest" --console=plain`

- [ ] **Step 3: Implement the fields and functions in `HomeLogic.kt`**

- [ ] **Step 4: Run Step 2, expect PASS (the 20 existing `HomeLogicTest` tests unchanged); then `HomeViewModelTest`, the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Home: glance, ladder, winner and season data for the new cards`

---

### Task 3: Tool tiles with full labels, three or two columns

**Files:**
- Modify: `main/feature/home/HomeCards.kt` (`HomeTool` line 402, `HOME_TOOLS` 405, `HomeTools` 421, the `TOOLS_PER_ROW`/`TOOL_SIDE`/`TOOL_AIR` constants 413–417 only)
- Test: `test/feature/home/HomeToolsTest.kt`

Today (code): `class HomeTool(val label: String, val short: String, val spoken: String, val icon: IconMeaning, val route: String)`; labels "Calc", "Stat tiers", "Type chart", "Battle tracker", "Counters", "All tools" with shorts ("Tiers", "Types", "Tracker"); each tile is a raised `PixelSurface` with the 24 dp icon above a pixel-font label, full label or short, stepped 14 → 12 → 11 sp.

**Interfaces:**
- Consumes: `AppIcon`, `AppIconSize.tile` (24 dp), `IconMeaning`.
- Produces: `class HomeTool(val label: String, val spoken: String, val icon: IconMeaning, val route: String)` (no `short`; `icon` keeps its name); `internal fun homeToolColumns(rowDp: Float, widestLabelDp: Float): Int` = 3 when `widestLabelDp <= (rowDp - 2 * TOOL_GAP_DP) / 3 - TOOL_CHROME_DP`, else 2; `internal const val TOOL_GAP_DP = 8f`; `internal const val TOOL_CHROME_DP = 48f` (1 dp border + 8 dp padding on each side, 24 dp icon, 6 dp gap).

`HOME_TOOLS` (labels, spoken, icon, route): Calc / "Damage calc" / `Calc` / `Routes.CALC`; Stat tiers / "Stat tiers" / `StatTiers` / `Routes.SPEED`; Type chart / "Type chart" / `TypeChart` / `Routes.TYPE_CHART`; Tracker / "Battle tracker" / `Tracker` / `Routes.tracker()`; Counters / "Counters" / `Counters` / `Routes.counters()`; All tools / "All tools" / `AllTools` / `Routes.PRO`.

Tile (html 01-home-top grid): raised slab, c4, min height 48 dp, padding 0 8 dp, a Row with `AppIcon(tool.icon, null, size = AppIconSize.tile)`, 6 dp gap, the label in `body` weight 600 with −0.01 em tracking, wrapping (no `maxLines`); 8 dp between tiles both ways; tiles in a row share the tallest height: each tile row is `Row(Modifier.height(IntrinsicSize.Min))` and each tile `fillMaxHeight()` (the only `fillMaxHeight` this plan allows: its parent has a bounded height; never put it in a `heightIn`-only row). TalkBack hears `spoken`. `HomeTools` measures the widest label with `rememberTextMeasurer` at the current font scale and calls `homeToolColumns(maxWidth.value, widest)`; three columns at 411 dp, two at 360 dp and at 1.3× (CHANGE-NOTES 01-home-top).

- [ ] **Step 1: Change the pinned tests**

Replace `twoRowsOfThreeThatOpenDifferentScreens` (line 14) and `aWholeWordFitsEveryTile` (line 19, reads `HOME_TOOLS.map { it.short }`) (`navLabelStepPicksFirstFitOrSmallest` stays unchanged; the `room`/`widest` helpers go if nothing else uses them):
```kotlin
@Test fun sixToolsWithShortLabelsAndFullSpokenNames() {
    assertEquals(listOf("Calc", "Stat tiers", "Type chart", "Tracker", "Counters", "All tools"), HOME_TOOLS.map { it.label })
    assertEquals(listOf("Damage calc", "Stat tiers", "Type chart", "Battle tracker", "Counters", "All tools"), HOME_TOOLS.map { it.spoken })
    assertEquals(6, HOME_TOOLS.map { it.route }.toSet().size)
}
@Test fun threeColumnsOnlyWhenEveryLabelFitsOneLine() {
    fun widest(scale: Float) = HOME_TOOLS.maxOf { AppFonts.roboto(it.label, 14f, scale) }
    assertEquals(3, homeToolColumns(411f - 32f, widest(1f)))   // measured ~70 of 73 dp: the design's three columns
    assertEquals(2, homeToolColumns(360f - 32f, widest(1f)))
    assertEquals(2, homeToolColumns(411f - 32f, widest(1.3f)))
    // Two columns on the smallest phone at 1.3x still hold every whole label on one line.
    assertTrue(widest(1.3f) <= (320f - 20f - TOOL_GAP_DP) / 2 - TOOL_CHROME_DP)
}
```

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.home.HomeToolsTest" --console=plain`

- [ ] **Step 3: Implement the tiles** (`HomeLogicTest.everyOldHomeDestinationIsStillReachable` stays green: routes unchanged)

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Home: tool tiles with full labels, three or two columns` (body: `HomeToolsTest.twoRowsOfThreeThatOpenDifferentScreens` → `sixToolsWithShortLabelsAndFullSpokenNames`, `aWholeWordFitsEveryTile` → `threeColumnsOnlyWhenEveryLabelFitsOneLine`)

---

### Task 4: The search page

**Files:**
- Create: `main/feature/search/SearchScreen.kt` (`SearchScreen`, `SearchContent`, the header, the move sheet, previews), `main/feature/search/SearchRows.kt` (group header and rows)
- Modify: `main/feature/dex/SearchUi.kt` (tips only)
- Test: `test/feature/search/SearchLogicTest.kt` (add tip tests)

**Interfaces:**
- Consumes: Task 1 (`SearchViewModel`, `SearchSources`, `SearchUiState`, `speciesCountText`, `groupSpoken`, `SEARCH_HINTS`, `SearchTool.icon`); `RecentPokemon(list, onOpenPokemon, pad)` from `app.pokihelp.feature.home` (`HomeCards.kt:533`; Task 7 moves it into this package); `RecentSearches(recents, onPick, onClearAll, modifier, showHint = false)`, `rememberRecentSearches()`, `SearchFilterChips(filters, onRemove, modifier)` (`feature/dex/SearchUi.kt`); `abilityShortcut(query, abilities, data)`, `abilityQuery(ability)` (`GlobalSearch.kt`); `MoveSheet(m, learners, onOpen)` (internal, `feature/dex/DexScreen.kt:447`; not the `MoveSheet(move, data, species, onDismiss)` in `DetailMoves.kt`) and `legalLearners(data, moveId)` (`feature/dex/DexListLogic.kt:106`) — used as they are, not edited; `PokemonListRow`; `MoveCategoryTile(category, modifier, size = 32.dp)` (`ds/components/MoveRow.kt`); `TypeChip(type, size = ChipSize.Symbol)`; `NotInChampionsNote(colour, modifier, text)` (internal, `feature/teams/TeamSheets.kt:181`); `ownedKey(species)` (`core/data/Owned.kt`); `Modifier.sharedPokemon(key)` (`ui/SharedElements.kt`); `QueryFilter.Unknown` (`core/domain/SmartSearch.kt`).
- Produces:
  - `@Composable fun SearchScreen(data: GameData, onOpen: (String) -> Unit, onOpenDexSearch: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun SearchContent(data: GameData, state: SearchUiState, onQuery: (String) -> Unit, onOpen: (String) -> Unit, onOpenDexSearch: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier, recentSearches: List<String> = emptyList(), onSearchUsed: (String) -> Unit = {}, onClearRecentSearches: () -> Unit = {}, owned: Set<String> = emptySet(), focus: FocusRequester = remember { FocusRequester() })`
  - In `SearchUi.kt`: `val SEARCH_TIPS = listOf("type:fire", "speed>100", "move:protect", "ability:intimidate")`; `SEARCH_HINT` (today `const val`, line 96) becomes `val SEARCH_HINT = "Try: " + SEARCH_TIPS.joinToString(" ")` (same text as today; a non-const `val` because it is built); `@Composable fun SearchTipChips(onPick: (String) -> Unit, modifier: Modifier = Modifier)`.
  - In `SearchRows.kt`: `SearchGroupHeader(label: String, count: String, modifier)`, `LinkRow(title: String, line: String?, onClick: () -> Unit, modifier, leading: (@Composable () -> Unit)? = null)`, `SearchMoveRow(move: Move, onClick: () -> Unit, modifier)`.

`SearchScreen` builds the view model (`key = "search-${data.dataVersion}"`, `SearchSources(container.teams.teams, container.teamSaver.pending, container.preferences.recentSpecies)`), reads `rememberRecentSearches()` and the owned ids (`container.collection.state.map { it.ids }`, as `DexScreen` does), and asks for focus and the keyboard once per visit (a `rememberSaveable` flag), so coming back from a result keeps the keyboard down. It holds the open move id (`rememberSaveable`) and shows `PixelBottomSheet({ moveId = null }) { MoveSheet(m, legalLearners(data, m.id)) { id -> moveId = null; onOpen(Routes.pokemon(id)) } }` (Q60: the Dex sheet over search; back stays in search; `Routes.MOVE` stays for its other callers).

Layout (html 100, 100b, 100c):
- **Header:** a Row, min height 56 dp, padding start 4 dp end 16 dp, 4 dp gap: `PixelIconButton(PixelIcons.back, "Back", onBack, boxed = false)`, then `PixelSearchBar` filling the rest, with the longest of `SEARCH_HINTS` that fits one line (the measuring from today's `HomeScreen.SearchBar`), `onSearch = { onSearchUsed(query) }`, a clear button. Back and the system back both leave the page.
- **List:** a `LazyColumn` under the header, `imePadding`, screen padding on the sides, 4 dp top, 24 dp bottom, 12 dp between groups.
- **Empty query (100b):** `RecentPokemon` ("Recent Pokémon"); then `RecentSearches(recentSearches, onQuery, onClearRecentSearches, showHint = false)` when there are some (Q57: kept, under Recent Pokémon); then "Try" in `cardTitle` (heading) and `SearchTipChips(onPick = onQuery)`.
- **Results:** the filter chips (`SearchFilterChips`), then the no-results state (`EmptyState(BittoPose.NoResults, "No results for “q”", "Check the spelling or try a shorter name.")`, unchanged text), else the groups in today's order: Tools, Teams, Pokémon, Moves, Abilities, Items. Each group: `SearchGroupHeader(label, count)` then its rows with a `PixelDivider()` between rows.
  - Tools: `LinkRow(t.name, t.line, leading = { AppIcon(t.icon, null, size = AppIconSize.header) })`.
  - Teams: `LinkRow(breakAfterHyphen(t.name), null, leading = { AppIcon(IconMeaning.Teams, null, size = AppIconSize.header) })`.
  - Pokémon (Q58, the Dex row): `PokemonListRow(s.num, displayName(s), s.types, s.spriteId, trailingValue = s.baseStats.total.toString(), trailingLabel = "BST", onClick, spriteModifier = Modifier.sharedPokemon("sprite-${s.id}"), owned = ownedKey(s) in owned, note = NotInChampionsNote for upcoming forms)`; count `speciesCountText(r)`; then, when a known filter is set, `LinkRow("Open in Dex", null, leading = { AppIcon(IconMeaning.Dex, null, size = AppIconSize.header) })` → `onOpenDexSearch(query)`.
  - Moves: `SearchMoveRow` → opens the move sheet.
  - Abilities: `LinkRow(a.name, a.desc)` → `Routes.ability(id)`; then the `abilityShortcut` row `LinkRow("Pokémon with ${a.name} · $n", null)` → `onQuery(abilityQuery(a))`.
  - Items: `LinkRow(i.name, i.desc)` → `Routes.item(id)`.
  - Opening any result first calls `onSearchUsed(query)` (today's `used`).
- **`SearchGroupHeader`:** min height 36 dp, 8 dp gap, the label in the eyebrow style in caps (`label.uppercase().let { caps -> PixelText(caps, style = MaterialTheme.pokiType.eyebrowNow(caps), maxLines = Int.MAX_VALUE, spokenText = label) }`, as `SectionHeader` does, so it turns Inter above 1.15×), the count in `numberDense` weight 400 `onSurfaceVariant`, a 1 dp `outline` rule under the row; one TalkBack heading reading `groupSpoken(label, count)`.
- **`LinkRow`:** min height 56 dp, 12 dp gap, a 32 dp leading column when `leading` is set, title `body` weight 600 (wraps), `line` in `body` `onSurfaceVariant` (at most 2 lines, as today), trailing `PixelIcons.chevronRight` in `onSurfaceVariant`; one merged button.
- **`SearchMoveRow`:** min height 48 dp, 10 dp gap: `MoveCategoryTile(category, size = 28.dp)`, name `body` weight 600, the 16 dp type symbol, a spacer, the category word in `body` `onSurfaceVariant` ("Status"); spoken "Baby-Doll Eyes, Fairy, Status".
- **`SearchTipChips`:** a `FlowRow` with 8 dp gaps; each tip a raised c4 slab, min height `LocalDenseTokens.current.chipTile` (40 dp; pass it as `PixelSurface(tileHeight = …)` the way `PixelFilterChip` does; a static `Dense.chipTile` read fails `ControlSizesTest`), padding 0 10 dp, text in `numberDense` at 14 sp weight 500; Role.Button, spoken "Search for type:fire".

Previews: results for "char" at 411 light and dark, 360, and 320 at 1.3×; the empty page with recent Pokémon and two recent searches; "by" (one tool, one Pokémon, one move); "intimidate" (ability group with the shortcut row); "type:fire" (filter chip, "20 of N", Open in Dex).

- [ ] **Step 1: Write the failing tests** (in `SearchLogicTest`)

```kotlin
@Test fun tipsAreTheHintsWords() = assertEquals("Try: type:fire speed>100 move:protect ability:intimidate", SEARCH_HINT)
@Test fun everyTipIsAKnownFilter() = SEARCH_TIPS.forEach { tip ->
    val r = search(tip, RealData.data)
    assertFalse(tip, r.incomplete); assertTrue(tip, r.filters.isNotEmpty()); assertTrue(tip, r.filters.none { it is QueryFilter.Unknown }); assertFalse(tip, r.isEmpty)
}
```

- [ ] **Step 2: Run, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.search.SearchLogicTest" --console=plain`

- [ ] **Step 3: Implement the tips, the rows and the screen** (the page is not reachable yet; Task 7 adds the route)

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`; open each preview in Android Studio's preview or with the project's preview test and check nothing clips at 320 dp × 1.3×**

- [ ] **Step 5: Commit** — `Search: its own page, groups with eyebrow headers, tips as buttons`

---

### Task 5: Home cards: hero team card, glance source outside, ladder and tournament cards, season card

**Files:**
- Modify: `main/feature/home/HomeCards.kt` (everything except Task 3's tools), `main/feature/home/HomeScreen.kt` (`home()` only)
- Test: create `test/feature/home/HomeCardsTest.kt`

**Interfaces:**
- Consumes: Task 2 (`TeamGlance.top/liveDate/usageLabel`, `glanceSourceKind`, `glanceFormatPrefix`, `MetaNow.winnerSource/winnerUrl`, `ladderValue`, `LadderValue`, `seasonGoalParts`); phase 1 (`PixelCard(kind = CardKind.Hero, band)`, `SourceLine(…, format)`, `LocalFormatName`, `AppIcon`, `PixelDivider`, `PixelIconButton(boxed = false)`, `PixelButtonSize`); `MaterialTheme.scales.ko`; `TrendWord`, `HonestyNote`, `SampleTag`; `ordinal`, `recordText`, `copySpoken`, `teamSpecies`, `teamSpoken` (feature/meta, read only).
- Produces: `internal fun gradeBandOf(tone: StatusTone): KoBand?` (GOOD → `SURVIVES`, WARN → `TWO_HKO`, BAD → `OHKO`, NEUTRAL → null; `GradeView.tone` is a `StatusTone`); `internal fun teamSpriteDp(rowDp: Float): Float` = `min(46f, floor((rowDp - 5 * 6f) / 6))`; `internal fun winnerSpriteDp(rowDp: Float): Float` = `floor((rowDp - 5 * 6f) / 6).coerceIn(28f, 40f)`; `@Composable fun LadderCard(meta: MetaNow, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier)`; `@Composable fun WinnerCard(t: Tournament, team: TourTeam, data: GameData, copying: Boolean, onOpenTournament: (String) -> Unit, onCopy: (Tournament, TourTeam) -> Unit, modifier: Modifier = Modifier)`. `MetaNowCard` (line 465) goes. `LinkHeader(text: String, icon: IconMeaning, openLabel: String, onOpen: () -> Unit)` already exists (line 459, built by phase 1 on `SectionHeader`) and keeps its signature.

Today (code, `HomeCards.kt`): `TeamPage` (252) draws the card with the six sprites in a `Row(height(slot))` (278) and the glance source inside; `YourTeamCard` (300), `AllTeamsCard` (329), `GradeTile` (339), `FirstTeamCard` (355), `PickUpRow` (373, a 28 dp `AppIcon`), `UpdateCard` (137, a Material card), `SeasonCard` (493, the goal as one `body` line).

Look (html 01-home-top, 02-home-mid, 03-home-bottom; values are minimums):
- **Team page (pager page):** a Column of the hero card (`TeamPage`, card only) and then `GlanceSource(glance)` under it (H4: outside the card; the pager measures both). `@Composable private fun GlanceSource(g: TeamGlance)` draws the line below.
  - Hero card: `PixelCard(kind = CardKind.Hero, band = gradeBandOf(tone)?.let { MaterialTheme.scales.ko.getValue(it).band } ?: outlineVariant)`; no grade yet (skeleton) or All teams page: `outlineVariant`.
  - Top row, 12 dp gap: the 48 dp grade tile (flat c4, 1 dp `outline` border, tone container fill and ink as today; one character in `headline`, "4/6" in `label`); name `cardTitle` (2 lines max, as today) over the subline `body` `onSurfaceVariant`; the pips at the end: 8 dp squares, 5 dp apart, current filled `onSurface`, others a 1 dp `onSurfaceVariant` border (H7: not gold); their 48 dp target and paging actions as today.
  - Sprites: six `SpriteSlot`s of `teamSpriteDp(rowWidth)` (46 dp at 411), spread edge to edge, 4 dp above. Once set builder 3 Task 6 is merged each passes `shiny = it.shiny` (`TeamMember.shiny`); keep that argument (see "Parallel track").
  - Attention lines: each min 48 dp (Q52), `PixelIcons.warn` tinted `pokiColors.warning`, 10 dp gap, `body` text, chevron; a `PixelDivider()` between the two lines, none after the last. The fine line (check glyph) and the skeleton lines stay.
  - Buttons: "Open team" primary (the only gold), "Best 6" secondary with its 20 dp icon, sharing the row.
  - Glance source (`glanceSourceKind`): `LIVE` → `SourceLine(BATTLE_DATA_NAME, sourceLabel(live = true, updated = g.liveDate!!), BATTLE_DATA_SITE, format = glanceFormatPrefix(g.top, LocalFormatName.current))`; `SMOGON` → `SourceLine(g.usageLabel!!, g.source!!, null)`; `SAMPLE` → `SampleTag(label = SAMPLE_LABEL)`; null → nothing.
  - All teams page: the same hero card, `AppIcon(IconMeaning.Teams, null, size = AppIconSize.header)` centred in the 48 dp tile, its team lines, "All teams" primary.
- **First team card (no teams):** flat `PixelCard`, today's mascot art (hidden in Pro), "New team" primary (gold), "Paste" and "Best 6" secondary; text unchanged.
- **Update card:** flat `PixelCard` instead of the Material `Card`: `AppIcon(IconMeaning.App, null, size = AppIconSize.header)`, the title, a `PixelIconButton(PixelIcons.cross, "Dismiss", onDismiss, boxed = false)`; notes (3 lines until "What's new"); "What's new"/"Show less" as a compact secondary `PixelButton`; "Open download page" as a secondary `PixelButton` (gold stays with "Open team"); `UPDATE_HOW_TO` unchanged.
- **Pick-up row:** raised c4 slab, min 52 dp, padding 0 12 dp, 12 dp gap: `AppIcon(IconMeaning.Tracker / Calc, null, size = AppIconSize.tile)` or the Pokémon's sprite, the fitted wording in `body` weight 600, chevron. Wordings and spoken text unchanged.
- **Section headers ("Meta now", "My season"):** `LinkHeader` as phase 1 left it: min 48 dp, `AppIcon(icon, null, size = AppIconSize.tile)`, the eyebrow, chevron at the end; one button that opens the screen. No change needed beyond its call sites.
- **Ladder card:** flat card, padding 4 dp 12 dp; the title (`meta.moversTitle`: "Top of the ladder", "Biggest movers since 15 Dec 2026", "Biggest movers since last month") in `cardTitle` with a 32 dp line; `regulationNote` as `HonestyNote` under it when set; then up to three rows, a `PixelDivider()` between rows. Row: min 48 dp, 8 dp gap, 40 dp `SpriteSlot`, name `body` weight 600 (wraps), the 16 dp type symbols, a spacer, then by `ladderValue`: `Rank` → "#1" in `numberDense`; `Places` → `TrendWord(kind, delta, places = true)`; `Usage` → the percent in `numberDense` over `TrendWord(kind, delta)` when there is a mover, end-aligned. A row opens the Pokémon's Usage tab (as today); TalkBack hears `row.spoken`. Under the card: `SourceLine(meta.label, meta.source, meta.sourceUrl)`.
- **Winner card:** flat card, padding 12 dp: the tournament name in `cardTitle` (wraps; tapping it opens the tournament, as today); a min 28 dp row with `ordinal(placing)` in `body` weight 600 and `recordText` in `numberDense` `onSurfaceVariant`; a row of six `SpriteSlot`s of `winnerSpriteDp(rowWidth - 48 - 8)`, 6 dp apart (one TalkBack node: `teamSpoken`), a spacer and `PixelIconButton(PixelIcons.copy, copySpoken(t, team), { onCopy(t, team) }, enabled = !copying, boxed = false)`. Under the card: `SourceLine(meta.winnerLabel, meta.winnerSource!!, meta.winnerUrl)` (Sample → the tag; it replaces today's separate `SampleTag` line).
- **`home()` meta block:** `LinkHeader("Meta now", icon = IconMeaning.Meta, openLabel = "Open Meta", …)`; when `meta.rows` is not empty, the ladder card and its source; when `meta.winner` is set, the winner card and its source. With no rows, `meta.source` is the tournament's own, so it is not drawn twice.
- **Season card:** tappable `PixelCard(onClick)` without chevron: name `cardTitle`, `headerText(record)` (`feature/ranked/MatchStats.kt`) `body` `onSurfaceVariant`, then for the goal a `FlowRow` (not a Row with `fillMaxHeight` children) with `seasonGoalParts(g.text).first` in `body` and the value in `numberDense`, end-aligned, wrapping under the label when long; then `PixelProgressBar(g.fraction)` (teal, 12 dp). The goal block is one TalkBack node reading `g.text`.
- **Spacing:** 8 dp between Home's blocks (html `main` gap), section headers 4 dp more above them; the page ends after the season card.

- [ ] **Step 1: Write `HomeCardsTest` (failing)**

```kotlin
@Test fun gradeBandFollowsTone() {
    assertEquals(KoBand.SURVIVES, gradeBandOf(StatusTone.GOOD)); assertEquals(KoBand.TWO_HKO, gradeBandOf(StatusTone.WARN))
    assertEquals(KoBand.OHKO, gradeBandOf(StatusTone.BAD)); assertNull(gradeBandOf(StatusTone.NEUTRAL))
}
@Test fun teamSpritesCapAt46() { assertEquals(46f, teamSpriteDp(400f), 0f); assertEquals(41f, teamSpriteDp(280f), 0f) } // (280 - 5 gaps of 6) / 6, floored
@Test fun winnerSpritesShrinkToOneRowThenStopAt28() {
    assertEquals(40f, winnerSpriteDp(400f), 0f)
    assertEquals(36f, winnerSpriteDp(248f), 0f) // 360 dp: 328 - 24 card padding - 48 copy - 8 gap
    assertEquals(28f, winnerSpriteDp(150f), 0f)
}
@Test fun theGlanceSourceSitsOutsideTheCard() {
    // Source check: TeamPage (the card) never draws the glance source; the pager page draws GlanceSource after it.
    val src = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
    val card = src.substringAfter("private fun TeamPage(").substringBefore("\n}\n")
    assertFalse("SourceLine" in card || "GlanceSource" in card || "SampleTag" in card)
    assertTrue("GlanceSource(" in src)
}
```

- [ ] **Step 2: Run, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.home.HomeCardsTest" --console=plain`

- [ ] **Step 3: Implement the cards and the `home()` order; update the Home previews (411 light, dark with the update card, 360, 320 × 1.3, no team) to show the new cards**

- [ ] **Step 4: Run Step 2 plus `app.pokihelp.feature.home.*`, expect PASS (`TeamPagerHeightTest`, `HomeLogicTest`, `HomeViewModelTest` unchanged); then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Home: hero team card, sources under each card, ladder and tournament cards, teal season bar`

---

### Task 6: The mascot line

**Files:**
- Create: `main/feature/home/HomeMascotLine.kt`, `test/feature/home/MascotLineTest.kt`

**Interfaces:**
- Consumes: `MascotSpot(cue, state)`, `MascotState.bubble`, `MascotState.close()` (internal, same module), `mascotSpoken`, `LocalMascotSetting`, `MascotSetting`, `LocalProMode`, `MascotSpotSize`, `rememberReducedMotion`.
- Produces: `internal val MASCOT_LINE_MIN: Dp = 48.dp`; `internal fun mascotLineShown(setting: MascotSetting, pro: Boolean): Boolean` = `setting != MascotSetting.OFF && !pro`; `@Composable fun MascotLine(cue: MascotCue, state: MascotState, modifier: Modifier = Modifier, onSpotShown: ((MascotCue) -> Unit)? = null)`.

Look and rules (html 01-home-top, Q50, Q51, living-mascot spec):
- Not drawn at all under Off or in Pro mode (`mascotLineShown(LocalMascotSetting.current, LocalProMode.current)` false): the team card moves up (Q51).
- Otherwise a Row, `heightIn(min = MASCOT_LINE_MIN)`, vertically centred: `MascotSpot(cue, state)` (48 dp, taps, long press, its 4 s bubble timer); `onSpotShown` hears each cue once it is shown (`LaunchedEffect(cue)`).
- While `state.bubble` is set: a tail pointing at the mascot (8 × 10 dp stepped triangle in `outlineVariant`, 6 dp after the spot; drawn from the leading edge so RTL mirrors it) and the bubble: c4, 1 dp `outline` border, `surfaceContainer` fill, min height 36 dp, padding 12 dp × 8 dp, text `body` `onSurface`, wrapping so the row grows past 48 dp at 1.3× (Q51); it takes the rest of the row (`weight(1f, fill = false)`); a tap on it closes it (`state.close()`). One polite live region reads `mascotSpoken(state.bubble)`, as `BubbleLine` does; the spot stays decorative.
- No bubble (Idle, Quiet, after it closes): the mascot alone, the rest of the line empty, height unchanged (Q50).
- No animation on open or close (nothing to snap under reduced motion); the spot's own reduced-motion rules apply.

- [ ] **Step 1: Write `MascotLineTest` (failing)**

```kotlin
@Test fun lineIsGoneUnderOffAndInPro() {
    assertFalse(mascotLineShown(MascotSetting.OFF, pro = false)); assertFalse(mascotLineShown(MascotSetting.LIVELY, pro = true))
    assertFalse(mascotLineShown(MascotSetting.QUIET, pro = true))
}
@Test fun quietKeepsTheLineWithTheMascotAlone() { assertTrue(mascotLineShown(MascotSetting.QUIET, pro = false)); assertTrue(mascotLineShown(MascotSetting.LIVELY, pro = false)) }
@Test fun lineIsAtLeastTheSpot() = assertEquals(MascotSpotSize, MASCOT_LINE_MIN)
@Test fun lineHeightIsAMinimum() {
    val src = File("src/main/java/app/pokihelp/feature/home/HomeMascotLine.kt").readText()
    assertTrue("heightIn(min = MASCOT_LINE_MIN)" in src); assertFalse(".height(MASCOT_LINE_MIN)" in src)
}
```

- [ ] **Step 2: Run, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.home.MascotLineTest" --console=plain`

- [ ] **Step 3: Implement `MascotLine` with a preview: Idle, a short line, a long line at 360 dp × 1.3×, dark** (not placed on Home until Task 7)

- [ ] **Step 4: Run Step 2 plus `MascotHomeTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Home: a 48 dp mascot line with the bubble beside Wardeko`

---

### Task 7: Search route, shared files, Home without its inline search

**Files:**
- Shared (exactly as in "Shared files"): `main/ui/PokiHelpAppUi.kt`, `main/ui/Shortcuts.kt`, `app/src/main/res/values/strings.xml`, `test/ui/ShortcutsTest.kt`
- Modify: `main/feature/home/HomeScreen.kt`, `main/feature/home/HomeViewModel.kt`, `main/feature/home/HomeCards.kt` (remove `RecentPokemon` and the shelf helpers), `main/feature/search/SearchScreen.kt` (drop the `feature.home.RecentPokemon` import)
- Move: `RecentPokemon`, `SHELF_ITEM_WIDTH`, `shelfColumns`, `shelfNameFit`, `shelfWidest` → create `main/feature/search/RecentPokemon.kt`; `test/feature/home/ShelfColumnsTest.kt` → `test/feature/search/ShelfColumnsTest.kt` (package line only)
- Test: `test/feature/home/HomeViewModelTest.kt` (delete the four moved search tests)

**Interfaces:**
- Consumes: Task 4 `SearchScreen`; Task 6 `MascotLine`.
- Produces: `HomeScreen(data: GameData, snackbar: SnackbarHostState, onOpen: (String) -> Unit, modifier: Modifier = Modifier)`; `HomeContent(data: GameData, state: HomeUiState, page: HomePage?, onOpen: (String) -> Unit, modifier: Modifier = Modifier, writing: Boolean = false, onDismissUpdate: () -> Unit = {}, onNewTeam: () -> Unit = {}, onPaste: () -> Unit = {}, onCopy: (Tournament, TourTeam) -> Unit = { _, _ -> }, mascot: MascotCue? = null, onMascotShown: (MascotCue) -> Unit = {})`; `data class HomeUiState(val update: UpdateState = UpdateState.Idle)`; `Routes.SEARCH`.

Home after this task: no search field, no `searchRequests`, no `BackHandler`, no `searching`, no `focus`. The first `LazyColumn` item (key `"mascot"`) is `MascotLine(mascot, mascotState, h, onSpotShown = onMascotShown)` when `mascot != null`, so it scrolls away with the page (frame 02); `rememberMascotState(MascotScreen.HOME)` stays in `HomeContent`, so scrolling back never replays a reaction. Then the update card, the skeleton or `home()`. `HomeViewModel` loses `queries`, `tools`, the query pipeline, the recent-species collector and `onQuery`; `HomeSources.recent` stays (pick-up). Deleted from `HomeScreen.kt`: `search()`, `SearchBar`, `speciesCountLabel`, `searchGroups`, `ResultRow`, `NamedDescRow`, `NamedDesc` and their imports. `RecentPokemon` restyles while it moves (html 100b): "Recent Pokémon" in `cardTitle` with a 32 dp line; 48 dp sprite tiles; names centred under the sprite, `body` weight 500, else `caption` weight 500 when a word does not fit (the existing `shelfNameFit` choice), never cut; the whole-tile shelf and snapping unchanged.

- [ ] **Step 1: Change the pinned and moved tests**

`ShortcutsTest.actionsMapToTheirTabs`: `assertEquals(Routes.SEARCH, Shortcut.SEARCH.route)`. Move `ShelfColumnsTest` to `test/feature/search/` (package line `app.pokihelp.feature.search`, body unchanged). Delete `emptyQueryClearsResultsAtOnce`, `toolsArriveWithTheOtherGroups`, `halfTypedFilterKeepsTheLastResults`, `recentsKeepOrderAndDropUnknownIds` from `HomeViewModelTest` (Task 1's copies in `SearchViewModelTest` keep them).

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.ui.ShortcutsTest" --tests "app.pokihelp.feature.search.ShelfColumnsTest" --console=plain` (compile error: `Routes.SEARCH`, `feature.search.shelfColumns`)

- [ ] **Step 3: Apply the shared-file changes, move `RecentPokemon`, remove Home's search, place the mascot line; update Home previews to the new `HomeContent` signature**

- [ ] **Step 4: Run Step 2, then `app.pokihelp.ui.*`, `app.pokihelp.feature.home.*`, `app.pokihelp.feature.search.*`, expect PASS (`TopBarFitTest`, `DissolveRoutesTest`, `RoutesTest`, `MascotHomeTest` unchanged); then the whole suite and `assembleDebug`. On the emulator: the search icon on Home, Dex, Calc, Teams and Meta opens the page without the bottom bar; back returns to the tab; a result's back returns to the page with the query; the launcher's Search shortcut opens the page.**

- [ ] **Step 5: Commit** — `Search: a full-screen route from every tab and the launcher; Home drops its inline search` (body: `ShortcutsTest.actionsMapToTheirTabs` changed on purpose; `ShelfColumnsTest` moved; four `HomeViewModelTest` search tests deleted, kept in `SearchViewModelTest`; shared files touched: `PokiHelpAppUi.kt`, `Shortcuts.kt`, `strings.xml`, `ShortcutsTest.kt`)

---

### Task 8: Full gate and the phase-4 pictures

**Files:** none changed unless the gate finds a problem (fix it in the file's owning task, as a new commit).

- [ ] **Step 1: Run the full gate on the phase-4 branch**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (report the count and the tests added, moved and deleted above); the debug APK builds; lint 0 errors and no new warning or hint against the phase-1 baseline of 17 warnings, 4 hints (if phase 2, phase 3 or set builder work merged into `redesign` first, their gate's counts are the baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff redesign -- app/src/test` shows no change to the guard tests in Global Constraints; each test in "Tests that pin the old look" appears in exactly one task's commit body; `git diff redesign --stat` lists no file outside Global Constraints' file list and the four shared files.

- [ ] **Step 3: Take the pictures on the emulator**

1. Install `app\build\outputs\apk\debug\app-debug.apk` with `adb install -r`, start `app.pokihelp/.MainActivity`. Have two saved teams (paste a sample team on Teams if needed), one logged battle in progress (for "Continue battle"), one season with a goal and a match, and a few Pokémon opened (for Recent Pokémon) and two searches made (for Recent searches).
2. Setups: 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`).
3. In every setup capture with `adb exec-out screencap -p > <scratchpad>\p4\<frame>-<setup>.png`:
   - `01-home-top` (Home at rest, mascot line with the greeting if it shows), `02-home-mid` (scrolled to Meta now: ladder and tournament cards with both sources), `03-home-bottom` (scrolled to the end: season card);
   - `100-global-search` (Home's search icon, type `char`), `100b-search-empty-tips` (the page with an empty field, keyboard closed), `100c-search-results-matchup` (type `by`).
4. Undrawn states, 411 light only: Home with no team; Home with the update card (if no release is pending, use the preview `Home411Dark` render instead and say so); the 6+ teams page; mascot setting Quiet (mascot alone) and Off (no line); Pro mode; the search page with no results (`zzzz`), with `type:fire` (filter chip, "20 of N", Open in Dex), with `intimidate` (Abilities group and "Pokémon with Intimidate · n"), with Recent searches; a move opened from search (the sheet over the page). Smogon movers and the Smogon glance line: capture only if the build lets Settings switch the meta source; otherwise say they were checked in previews only.
5. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before the phase-4 branch merges into `redesign`, open every picture from Step 3 (411 light, 411 dark, 360 dp, 1.3×) and look for: a blank area where content should be (a bar, header or overlay that took the whole screen); a control squashed to a thin bar or sliver (tool tiles, tip chips, the search header, the mascot line, pips); text cut off or overlapping; a 48 dp target that drew smaller. Scroll Home and the search results to their end once at 360 dp × 1.3×. With set builder 3 Task 6 merged, a shiny team slot shows shiny on Home's team card and nowhere else on Home. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again).

- [ ] **Step 5: Report** to the coordinator: what changed, what still looks old and why (Dex rows get their column heads in phase 5; the move sheet's 105 look is phase 5; search restyles further in phase 10), the tests changed on purpose (per task), test and lint counts, the smoke check's findings and fixes, the shared-file hunks for merging (and how they sat with phase 3 and set builder 3 if those merged first), and the pictures. Do not claim a setup was checked if its picture was not taken.
