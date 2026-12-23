# Set builder, plan 2: usage-driven tips — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Team page's "Tips for this slot" card reads like advice from a good player: what players run on this Pokémon first (one source, named with its date), why they run it, the tournament sets apart, then at most 2 swaps that clearly help, each with its gain, with Keep locks respected and "Rebuild from scratch" kept as its own button.

**Architecture:**
- `SlotUsage` (one species, one format, one source) is built by the same code as the sheet's "Most used" chips, now truly per species: live Battle Data when that species has live sets, else its Smogon row (owner Q1 = a).
- The brain gets usage through `BrainContext.usageFor`. `SlotRole` reads the job from the set and usage. Usage adds weight to move scores, picks natures, spreads and items first, and the tips edit the current set instead of rebuilding it.
- Opening a member's sheet asks for that one species' live sets (owner decision). It is the only fetcher on the Team page.
- The tips card shows the popular set, "why players use it" (labelled Guess), the tournament list, swaps with their gain, top 3 per move place, and a footer naming each source.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 unit tests on the JVM, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-set-builder-design.md` (binding). This plan covers items B 6–14, `SlotUsage`, `SlotRole`, the on-open fetch, per-species `mostUsedFor` and the Keep toggles UI. Background reviews, read-only: `C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\redesign\setreview-tips.md` and `setreview-editor.md`.

**Paths:** `brain/` = `app/src/main/java/app/pokihelp/core/domain/brain/`; `teams/` = `app/src/main/java/app/pokihelp/feature/teams/`; `meta/` = `app/src/main/java/app/pokihelp/core/data/meta/`; `test/` = `app/src/test/java/app/pokihelp/`.

**Dependencies:**
- Plan 2 starts after plan 1 Task 1 (`AbilityEffects` + `MoveKinds`) and plan 3 Task 1 (`TeamSlot.shiny` + `keep`) are merged into `redesign`.
- Task 3 also needs plan 1 Task 4 (it reuses `tournamentRange`).
- Every task that touches `BuildAdvisor.kt`, `ItemAdvisor.kt`, `BrainApi.kt`, `BrainHub.kt`, `SlotTipsCard.kt` or `EditorBrainLogic.kt` (plan 2 Tasks 5–11) starts after plan 1 Task 3 is merged. Plan 1 Task 3 itself needs plan 1 Tasks 2 and 4, so those are in too.
- `DefaultTeamBrain.kt` is also touched by plan 1 Task 6 (`soloValue`/`highlights`). The hunks differ, so rebase on whichever merges first.
- `PokemonSheet.kt` and `TeamEditorViewModel.kt` are also touched by plan 3 Tasks 2, 3 and 5 (header, item field, `onShiny`). Plan 2 changes the moves card, adds the `LoadSheetSets(` call and adds `onKeep`. Rebase on whichever merges first.

**Consumes (plan 1 and plan 3 own these; exact names from their plans):**
- Plan 1 Task 1:
  - `object AbilityEffects { fun powerMultiplier(abilityId: String?, move: Move, user: Species): Double; fun boostLabel(abilityId: String?, move: Move): String?; fun typeAfterAbility(abilityId: String?, move: Move): String; fun partnerImmuneTo(abilityId: String?, moveType: String): Boolean }` in `brain/AbilityEffects.kt`. `boostLabel` returns `"Mega Launcher ×1.5"` or null.
  - `enum class MoveKind { PROTECT, SPEED_CONTROL, TRICK_ROOM, TAILWIND, REDIRECT, FAKE_OUT, HELPING_HAND, STAT_DROP, STATUS, TERRAIN, WEATHER, PIVOT, PRIORITY, SETUP, RECOVERY, IMPRISON }` and `object MoveKinds { fun of(move: Move): Set<MoveKind>; fun isRoleMove(move: Move, doubles: Boolean): Boolean }` in `brain/MoveKinds.kt`.
- Plan 1 Task 3:
  - `TeamBrain.buildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int> = emptySet()): BuildAdvice` (interface default; the overrides take `keep` without a default) and `DefaultTeamBrain.adviseBuild(slots, index, keep: Set<Int> = emptySet())`.
  - `BuildAdvisor.replaceIndices(slot, incoming, keep: Set<String>, needs, locked: Set<Int> = emptySet())`, `swapGain(slot, incoming: Move, place: Int, needs): Double`, `roleClash(move, needs): String?`, and `completeBuild(slot, moves: List<Move>, needs): Proposal` (ability, nature and SP for exactly these moves; `propose` = `pickMoves` + `completeBuild`).
  - `pickMoves(…, current: Set<String> = emptySet())` and `const val SWAP_MIN_GAIN = 10.0`. Plan 2 owns its value from here on and keeps that name.
  - `fun useAll(current: List<String?>, changes: List<MoveSuggestion>, keep: Set<Int> = emptySet()): List<String?>` in `EditorBrainLogic.kt`, which replaces `movesWith`.
  - `BuildAdvice.moves` is still the proposal in pick order; `changes` holds only accepted swaps; ability, nature and SP are for the final set. Plan 1's Trick Room rule: `trMember = (needs.trSetter || "trickroom" in final move ids) && base Speed ≤ SLOW_BASE_SPEED`. "N left over" is plan 1's.
- Plan 1 Task 4:
  - `BrainContext(data, doubles, owned, metaTeams, val threats: BrainThreats? = null)` (5th parameter) and `BrainContext.threatSource(): BrainThreats`.
  - `BrainHub(owned, format, metaTeams, threats: (GameData, Boolean) -> Flow<BrainThreats?> = { _, _ -> flowOf(null) })`.
  - `BuildAdvisor(data, doubles, threats, threatTag: String = "Sample")`.
  - `BuildAdvice.sources: List<String>` (`"Threats: ${t.line}"`, e.g. `"Threats: Limitless top 8, 2–21 Dec"`).
  - `fun tournamentRange(dates: List<String>): String` (`"2–21 Dec"`, `"28 Nov–21 Dec"`, `"21 Dec"`).
  - On the tips card, the Guess row (`GuessTag()` + "Tips are the app's reading of this team.") and the sources footer (caption lines; when threats are live, one `DataSourceLine` with the verbatim credit link).
- Plan 3 Task 1: `data class TeamSlot(speciesId, ability, item, nature, sp, moves, val shiny: Boolean = false, val keep: Set<Int> = emptySet())`. `keep` is cleaned to `0 until MOVES_PER_SLOT` on load; Change resets both fields. Plan 3 Task 5: `TeamEditorActions.onShiny`.

**Produces (exact signatures from the spec; plan 2 owns them):**
- `data class SlotUsage(val moves: List<Pair<Move, Double>>, val abilities: List<Pair<Ability, Double>>, val items: List<Pair<Item, Double>>, val natures: List<Pair<Nature, Double>>, val spreads: List<Pair<Nature, Stats>>, val live: Boolean, val source: String, val pairingGuessed: Boolean)` in `brain/SlotUsage.kt` (Task 1).
- `BrainContext.usageFor: (speciesId: String) -> SlotUsage?` as the 6th parameter, after plan 1's `threats`; null means no usage (Task 5).
- `enum class SlotRole { TRICK_ROOM_SETTER, TAILWIND_SETTER, FAKE_OUT, REDIRECT, SUPPORT, SETUP, PHYSICAL, SPECIAL, MIXED }` and `fun roleOf(moves: List<Move>, species: Species, usage: SlotUsage?, doubles: Boolean): Set<SlotRole>` in `brain/SlotRole.kt` (Task 4). `moves` are the slot's moves; `species` is the battle form.

## Global Constraints

- **Branch:** work on `redesign`. Each task runs on its own branch off `redesign` (one git worktree per parallel task) and is merged back in wave order. No push, merge to `main`, tag, release or version change. Everything ships with the single redesign release (owner Q2 = a); there is no 0.15.1.
- **Libraries:** no new libraries, no new data source.
- **Data source** (data-source-policy): live Champions Battle Data drives usage; Smogon is only a fallback. The credit stays verbatim: `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/` (`BATTLE_DATA_CREDIT`, `BATTLE_DATA_SITE`).
- **Per-card source (owner Q1 = a):** a tips card uses live Battle Data for that species when it has any, else that species' Smogon row. One card is one source, named with its date. Live numbers and Smogon numbers are never mixed inside a card or a list. Team-wide lists (threats, top 12) keep the whole-list rule.
- **Tournament sets** (Limitless) are always their own list, labelled with event count and dates. Doubles only. "Limitless" and "Sample" labels stay where true.
- **Honesty:** usage facts (numbers from a source) carry no Guess tag. App reasoning sits under plan 1's one Guess row ("Tips are the app's reading of this team."), which Task 11 moves below the usage facts. Inferences inside the facts carry their own `GuessTag` ("? Guess"): the live nature + SP pairing, and an item that is the app's pick. No surface shows usage numbers without its source and date. A tip never contradicts the "Most used" chips on the same sheet without saying why.
- **Locks:** "Use all" and every tip leave a kept move place (`TeamSlot.keep`) unchanged.
- **On-open fetch (owner decision):** only a member's sheet fetches on the Team page. It asks for that one species, through `MetaRepository.loadLiveSetsOf`, only while the sheet is open. The repository's daily cache and back-off apply. Offline or failed: the card falls back silently. Everything else on the Team page stays passive.
- **Legal:** the fan-app disclaimer stays word for word. Sprites only from the existing source.
- **Copy:** plain words, short. The pixel font is for short labels only (≤ 2 words, ≤ 14 characters, `fitsPixelLabel`); longer headings use Inter (`body`/`cardTitle`). Exact strings this plan fixes: `"No usage data for this Pokémon yet"`, `"Popular set"`, `"Keep"`, `"Rebuild from scratch"`.
- **Touch and text:** touch targets ≥ 48 dp; every new height is a minimum (`heightIn(min = …)`). Everything works at 360 dp, 1.3× text, light, dark, RTL and Pro mode.
- **Performance:** the brain runs on the team page. New scoring must not make tips noticeably slower. Task 10 measures it before and after.
- **Tests:** never weaken or delete a test to make it pass. A test that pins old behaviour is changed on purpose, in the one task listed for it, and named in that commit body. These guards stay green and unchanged: `TeamPageLogicTest` (keep every string it looks for in `page/`, such as `SlotTipsCard(`), `LiveThreatsTest`, `LiveEverywhereTest` except `passiveSurfacesDoNotFetch` (changed on purpose in Task 2 only), `MostUsedTest`, `NoticesTest`, `LegalPagesTest`, `ToolSourcesTest`, `TeamPartsTest`, `EditorBrainLogicTest.gradeViewForFullAndPartialTeams`, `BrainHubTest` (existing tests), `TeamBrainTest.bestSixWithEveryPokemonOwnedFinishesInBudget`, `BrainPropertyTest.performanceTargets`, `AdvisorTest.duelAgreesWithTheCounterFinder`, `AdvisorTest.trickRoomMemberGetsABraveOrQuietNatureAndNoSpeed`, and `TeamBrainTest.theBrainHasNoUsageInput` except where Task 5 changes it on purpose. Plan 1's `SetAdviceTest` (Clawitzer keeps its pulse moves; Farigiraf keeps Trick Room and Imprison, gets no "outspeeds" and no +Speed nature; no Trick Room Speed rule without a setter; `useAll` and locks) must stay green after every plan 2 merge.
- **Line endings:** files are CRLF in the working tree and LF in the index. Keep each file's endings. A scripted edit reads with `newline=''` and writes CRLF back, never `\r\r\n`.
- **Comments:** keep existing comments unless the code they describe changes. New comments are short and say why. Every score weight and threshold this plan leaves to the builder gets a one-line comment with its value and why.
- **Gradle** (PowerShell, repo or worktree root):
  - one class: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.SlotRoleTest" --console=plain`
  - in a worktree, add `"-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-<task>"` so parallel builds don't share a daemon. Never run a plain `gradlew --stop`.
  - at most 3 builders at once across all set-builder plans (RAM).
- **Commits:** at least one per task. Message style `Set builder: per-species usage for the chips and the tips`, then a short body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 12).

## Review Focus

- **A Mega holder:** Golurk holding Golurkite reads the Golurk-Mega usage row first, and the base row only when the Mega has none. It never mixes the two rows. Owned by Task 1 (test `megaReadsItsOwnRowFirst`).
- **Singles:** the tournament block is hidden. Usage comes from the Singles rows. A species with no Singles row (Farigiraf) shows "No usage data for this Pokémon yet", even though it has Doubles numbers. Owned by Tasks 3 and 7 (tests `singlesHasNoTournamentBlock`, `singlesNeverBorrowsDoublesUsage`).
- **Old imports with a move the data lacks or the species can't learn:** the popular-set compare, the edit and the options don't crash. That place counts as replaceable unless it is kept. Owned by Task 10 (test `unknownMoveIsReplaceableNotACrash`).
- **A swap that drops a popular move (≥ 30%):** it needs twice `SWAP_MIN_GAIN`, and its reason names the share ("Psychic is on 61% of sets"), so the tip never silently contradicts the chips. Owned by Task 10 (test `popularMovesNeedAReasonToGo`).
- **Keep on an empty place, or a kept move cleared:** an empty place can't be kept, and clearing a kept move drops its lock. Owned by Task 6 (test `emptyPlacesCantBeKept`).

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Needs |
|---|---|---|
| A | 1 Per-species usage · 2 Sheet on-open fetch · 3 Tournament sets | `redesign` with plan 1 T1 and plan 3 T1 merged; 3 also plan 1 T4 |
| B | 4 Slot roles · 5 Usage in the brain · 6 Keep locks | 4 after 1; 5 after 1 and plan 1 T3; 6 after plan 1 T3 |
| C | 7 Popular set and why · 8 Nature and SP by role · 9 Items from usage | 7 after 5; 8 after 4 and 5; 9 after 5 |
| D | 10 At most 2 swaps with gains; top 3 per place; rebuild | 4, 5, 8 |
| E | 11 The tips card | 3, 6, 7, 9, 10 |
| F | 12 Full gate and pictures | everything before, and plan 1 T7 |

Merge a wave's branches into `redesign` one at a time, and run the whole unit-test suite after each merge, before starting the next wave. Overlaps inside a wave are small and in different hunks:
- `PokemonSheet.kt`: 2 adds one `LoadSheetSets(` call; 6 changes the move rows.
- `BrainApi.kt`: 7 adds `popularFor`; 9 adds `ItemSuggestion.usage`.
- `BuildAdvisor.kt`: 8 changes `pickMoves`' support line and `completeBuild`/`chooseNature`/`chooseSp`; 5 (an earlier wave) changes `utility`.
- `DefaultTeamBrain.kt`: 7 changes `popularFor`; 9 changes `itemsFor`.
- `SlotTipsCard.kt`: 6 adds `keep = slot.keep` to the "Use all" call; 11 (a later wave) restructures the card.

## Out of scope here

- Group F pickers (items 24–31): redesign phase 3.
- Plan 1: ability-aware power, spread targets, special moves, role-move keeping, the keep API, `useAll`, swap only for `SWAP_MIN_GAIN`, final-set nature and SP, the own-Trick-Room fix, honest threat labels with the tips footer and Guess row, "N left over", format-aware threats, abilities and Trick Room in duels. Plan 1's spec tests stay plan 1's; plan 2 doesn't duplicate them.
- Plan 3: Mega form in the editor, stone sanity, shiny.

---

### Task 1: Per-species usage for the chips and the tips (`SlotUsage`)

**Files:**
- Create: `brain/SlotUsage.kt` (the data class only), `teams/SlotUsageSource.kt`
- Modify: `teams/TeamEditorScreen.kt` (`mostUsedFor` and its caller)
- Test: create `test/feature/teams/SlotUsageSourceTest.kt`. `test/feature/teams/page/MostUsedTest.kt` stays unchanged.

**Interfaces:**
- Produces:
  - `SlotUsage` (spec signature above). `source` is the full label with its date: live `liveHeaderText(updated)` (`"Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026"`; the source line splits it into the credit and "Doubles · updated …"); Smogon `shortSource(usageSourceText(label, format))` (`"Smogon · Reg M-C · Nov 2026"`); the sample file `"Sample"`.
  - `internal data class UsageRow(val mon: UsageMon, val live: Boolean, val updated: String?, val label: String, val format: UsageFormat)` and `internal fun usageRow(ids: List<String>, live: LiveRankings?, usage: UsageFile?, doubles: Boolean): UsageRow?`. Order: the first id with live sets (`hasSets`) in `live.format`, then the first id in the Smogon format for `doubles`, else null. Live beats Smogon, then form order. `live` is `MetaRepository.liveNow(doubles)`, so it is already null when stale.
  - `fun slotUsageOf(speciesId: String, live: LiveRankings?, usage: UsageFile?, doubles: Boolean, data: GameData): SlotUsage?`. It looks up exactly that id's row and builds through `mostUsed(row.mon, data, legality, live = row.live)`. `legality` is the team form: `data.speciesById[megaTeamForm(data, s)]` for a Mega, else the species itself. Spreads: Smogon gives `MostUsed.spreads` with `pairingGuessed = false`. Live gives the ladder's own pairing, `liveSetMon(mon, null, data).spreads` parsed, only when `liveSpreadPaired(mon, data)`; then `pairingGuessed = true`. Otherwise live spreads are empty and `pairingGuessed = false`. A live card never takes a Smogon spread or the app's default spread.
  - `internal fun mostUsedFor(slot: TeamSlot, live: LiveRankings?, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>?` (new overload). It uses `usageRow(listOfNotNull(battleSpecies(data, slot)?.id, species.id), …)`. The second value is today's text: `liveHeaderText(updated)` when live, else `bestShortSource(usage.asBest(doubles))`.
  - The existing `mostUsedFor(slot, best: BestUsage?, usage, doubles, data)` becomes a wrapper: it passes `best?.takeIf { it.live }?.let { LiveRankings(it.format!!, it.updated!!, 0L) }` to the new overload. The 4-argument overload is unchanged. No caller passes a bare `null` as the second argument (it would be ambiguous). Name the argument if one ever needs to.
  - `TeamEditorScreen`: `val live by remember(container, format) { container.meta.liveChanges.map { container.meta.liveNow(format == BattleFormat.DOUBLES) } }.collectAsStateWithLifecycle(null)`. The `mostUsed` lambda calls the new overload with `live`. Keep the `rememberBestUsage(data, …, fetch = false)` call: it loads cached sets into `liveNow` and fetches nothing.

- [ ] **Step 1: Write `SlotUsageSourceTest` (failing)**

Fixtures: the real `src/main/assets/meta/usage.json` (`parseUsageFile`), and a `LiveRankings(format, "2026-12-22", 0L)` built with `MetaFixtures.format(...).copy(rankOnly = true)`. In it, 30 ladder ids have no sets, and `"farigiraf"` has sets: moves `trickroom 0.91`, `helpinghand 0.55`, `protect 0.48`; abilities `armortail 0.99`; items `sitrusberry 0.70`; no nature rows, no SP rows.
```kotlin
private val credit = "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026"
@Test fun perSpeciesLiveWhenOnlyThatSpeciesHasSets() {
    val f = slotUsageOf("farigiraf", live, smogon, true, data)!!
    assertTrue(f.live); assertEquals(credit, f.source)
    assertEquals(listOf("trickroom" to 0.91, "helpinghand" to 0.55, "protect" to 0.48), f.moves.map { it.first.id to it.second })
    val inc = slotUsageOf("incineroar", live, smogon, true, data)!! // ranked, no live sets: its Smogon row
    assertFalse(inc.live); assertEquals("Smogon · Reg M-C · Nov 2026", inc.source)
    assertEquals(credit, mostUsedFor(TeamSlot("farigiraf"), live, smogon, true, data)!!.second) // the chips agree
}
@Test fun aCardNeverMixesSourcesAndNamesItsSourceAndDate() {
    val f = slotUsageOf("farigiraf", live, smogon, true, data)!!
    // Smogon has natures and paired spreads for Farigiraf; the live card has none and must not borrow them.
    assertTrue(f.natures.isEmpty()); assertTrue(f.spreads.isEmpty()); assertFalse(f.pairingGuessed)
    val liveMon = live.format.pokemon.single { it.id == "farigiraf" }
    assertTrue(f.moves.all { (m, p) -> liveMon.moves.any { it.id == m.id && it.p == p } })
    assertTrue(f.items.all { (i, p) -> liveMon.items.any { it.id == i.id && it.p == p } })
    assertTrue(f.abilities.all { (a, p) -> liveMon.abilities.any { it.id == a.id && it.p == p } })
    for (u in listOf(f, slotUsageOf("incineroar", live, smogon, true, data)!!)) {
        val named = listOf(BATTLE_DATA_CREDIT, "Smogon", SAMPLE_LABEL).filter { it in u.source }
        assertEquals(u.source, 1, named.size) // exactly one source
        assertTrue(u.source, Regex("""(updated \d{1,2} [A-Z][a-z]{2} \d{4}|[A-Z][a-z]{2} \d{4})$""").containsMatchIn(u.source)) // and its date
    }
}
@Test fun livePairingIsLabelledAGuess() { /* live farigiraf with natures [calm 0.4] and statPoints [[32,0,20,0,14,0] 0.3]: spreads == [CALM to Stats(32,0,20,0,14,0)], pairingGuessed == true */ }
@Test fun absentSpeciesHasNoUsage() { assertNull(slotUsageOf("clawitzer", null, smogon, true, data)); assertNull(slotUsageOf("farigiraf", null, smogon, false, data)) }
@Test fun megaReadsItsOwnRowFirst() {
    // A Smogon format with "golurkmega" (moves A) and "golurk" (moves B): the stone holder gets A, the plain Golurk gets B; never a mix.
    assertEquals(movesA, mostUsedFor(TeamSlot("golurk", item = "golurkite"), null, file, true, data)!!.first.moves.map { it.first.id })
    assertEquals(movesB, mostUsedFor(TeamSlot("golurk"), null, file, true, data)!!.first.moves.map { it.first.id })
}
```
Use learnable move ids for `movesA` and `movesB` (check `data.speciesById.getValue("golurk").learnset`).

- [ ] **Step 2: Run it, expect compile failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.SlotUsageSourceTest" --tests "app.pokihelp.feature.teams.page.MostUsedTest" --console=plain`

- [ ] **Step 3: Implement** `SlotUsage`, `usageRow`, `slotUsageOf`, the new `mostUsedFor` overload and the wrapper, and the `TeamEditorScreen` wiring, as in Interfaces.

- [ ] **Step 4: Run the Step 2 command, expect PASS (`MostUsedTest` unchanged); then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain/SlotUsage.kt app/src/main/java/app/pokihelp/feature/teams app/src/test/java/app/pokihelp/feature/teams/SlotUsageSourceTest.kt
git commit -m "Set builder: per-species usage for the chips and the tips"
```

---

### Task 2: The member sheet fetches its own live sets when it opens

**Files:**
- Create: `teams/page/SheetLiveSets.kt`, `test/feature/teams/page/SheetLiveFetchTest.kt`
- Modify: `teams/page/PokemonSheet.kt` (one call), `test/core/data/meta/LiveEverywhereTest.kt` (`passiveSurfacesDoNotFetch` only)

**Interfaces:**
- Consumes: `MetaRepository.loadLiveSetsOf(doubles, ids)`, `liveNow`, `liveChanges`; `battleSpecies(data, slot)`.
- Produces:
  - `fun sheetSetIds(data: GameData, slot: TeamSlot): List<String>` = `listOfNotNull(battleSpecies(data, slot)?.id, slot.speciesId).distinct()`.
  - `fun sheetSetLoader(meta: MetaRepository, appScope: CoroutineScope): suspend (doubles: Boolean, ids: List<String>) -> Unit`. It waits in the caller's scope until `meta.liveNow(doubles) != null` (`meta.liveChanges.map { … }.distinctUntilChanged().filter { it }.first()`, as `loadWhenRanked` does). Then it runs `appScope.launch { meta.loadLiveSetsOf(doubles, ids) }`, catching every failure but cancellation. A half-done load survives the sheet closing; a wait never outlives the sheet.
  - `@Composable internal fun LoadSheetSets(slot: TeamSlot, data: GameData)`: it reads `LocalAppContainer`, collects `preferences.format` (initial null), and runs `LaunchedEffect(ids, doubles) { sheetSetLoader(container.meta, container.appScope)(doubles, ids) }`.
  - `PokemonSheetContent` calls `if (own && data != null) LoadSheetSets(slot, data)` near its top. Foe sheets and the preview (`data = null`) never fetch.

- [ ] **Step 1: Write `SheetLiveFetchTest` (failing)**

Copy `LiveEverywhereTest`'s fetcher, clock, 60-id ladder and `repo()` set-up (private helpers, not shared). The app scope is `CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)`, cancelled in `@After`.
```kotlin
@Test fun openingASheetAsksForThatSpeciesOnlyOncePerDay() = runBlocking {
    val r = repo(); r.refreshLive(true); fetched.clear()
    val load = sheetSetLoader(r, app)
    load(true, listOf("garchomp")); load(true, listOf("garchomp")) // opened, closed, opened again
    assertEquals(listOf("garchomp"), fetched.filter { "/battle/" in it }.map { it.substringAfterLast('/') })
    val again = repo(); again.refreshLive(true); sheetSetLoader(again, app)(true, listOf("garchomp")) // restart, same day
    assertEquals(1, battleRequests())
    assertEquals(credit, mostUsedFor(TeamSlot("garchomp"), again.liveNow(true), smogon, true, data)!!.second)
}
@Test fun aSpeciesOffTheLadderAsksNothingAndUsesSmogon() = runBlocking {
    val off = data.species.first { !it.isMega && it.id !in ladder }.id
    // This test's own Smogon fixture adds mon(off, 4, 0.1, moves = listOf(Share(<a move off can learn>, 0.5))), so the fallback has a row.
    val r = repo(); r.refreshLive(true); fetched.clear()
    sheetSetLoader(r, app)(true, listOf(off))
    assertEquals(0, battleRequests())
    assertFalse(mostUsedFor(TeamSlot(off), r.liveNow(true), smogon, true, data)!!.first.live)
}
@Test fun offlineFallsBackSilently() = runBlocking { /* refreshLive, then online = false: the loader returns without throwing; mostUsedFor gives the Smogon label "Smogon, Nov 2026" */ }
@Test fun aClosedSheetStopsWaiting() = runBlocking {
    val r = repo() // no ranks yet
    val job = launch(Dispatchers.Unconfined) { sheetSetLoader(r, app)(true, listOf("garchomp")) }
    job.cancel() // the sheet closed before ranks came
    r.refreshLive(true)
    assertEquals(0, battleRequests())
}
@Test fun idsAreTheBattleFormThenTheTeamForm() {
    assertEquals(listOf("golurkmega", "golurk"), sheetSetIds(data, TeamSlot("golurk", item = "golurkite")))
    assertEquals(listOf("golurk"), sheetSetIds(data, TeamSlot("golurk")))
    assertEquals(emptyList<String>(), sheetSetIds(data, TeamSlot()))
}
```

- [ ] **Step 2: Change `passiveSurfacesDoNotFetch` on purpose (the one intended change)**

Keep every line. After the `fetches` loop, add:
```kotlin
// The one Team page fetcher (set builder plan 2, owner decision): a member's sheet asks for its own species' sets when it opens.
val page = File("src/main/java/app/pokihelp/feature/teams/page").listFiles()!!.filter { it.extension == "kt" }
assertEquals(listOf("SheetLiveSets.kt"), page.filter { Regex("""loadLiveSets|loadWhenRanked""").containsMatchIn(it.readText()) }.map { it.name })
assertTrue("LoadSheetSets(" in src("feature/teams/page/PokemonSheet.kt"))
assertFalse(Regex("""loadLiveSetsOf|loadWhenRanked""").containsMatchIn(src("feature/teams/TeamEditorScreen.kt")))
```
The list in the first `for` loop stays: `PokemonPicker.kt` still never fetches.

- [ ] **Step 3: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.page.SheetLiveFetchTest" --tests "app.pokihelp.core.data.meta.LiveEverywhereTest" --console=plain`

- [ ] **Step 4: Implement** `SheetLiveSets.kt` and the `PokemonSheetContent` call.

- [ ] **Step 5: Run the Step 3 command, expect PASS; then `TeamPageLogicTest`, the whole suite and `assembleDebug`**

- [ ] **Step 6: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/feature/teams/page app/src/test/java/app/pokihelp/feature/teams/page/SheetLiveFetchTest.kt app/src/test/java/app/pokihelp/core/data/meta/LiveEverywhereTest.kt
git commit -m "Set builder: a member's sheet asks for its own live sets when it opens"
```
The body says: `LiveEverywhereTest.passiveSurfacesDoNotFetch changed on purpose: the member sheet (page/SheetLiveSets.kt) is the Team page's one on-open fetcher; the rest of the Team page stays passive.`

---

### Task 3: Tournament sets as their own list

**Files:**
- Create: `teams/brainui/TournamentSets.kt`, `test/feature/teams/brainui/TournamentSetsTest.kt`

**Interfaces:**
- Produces:
  - `data class TournamentSets(val label: String, val events: Int, val sets: Int, val from: String, val to: String, val moves: List<Pair<String, Int>>)`. `label` is the file's own label ("Limitless", or "Sample" for the sample file). `events` counts the events where the species is in a top-8 team. `from` and `to` are the dates of the earliest and latest of those events (`yyyy-MM-dd`). `moves` holds each move id with the number of sets that run it, most first, ties by move display name A–Z.
  - `fun tournamentSets(speciesId: String, file: TournamentFile?, doubles: Boolean, data: GameData): TournamentSets?`. It is null in Singles, with no file, or when the species has no set. It matches `TourTeam.slots[].speciesId == speciesId` (the team form id: a Mega is listed as its base plus the stone).
  - `fun tournamentHeadline(t: TournamentSets): String` = `"Top 8 at ${t.events} ${t.label} events (${tournamentRange(listOf(t.from, t.to))})"`. `tournamentRange` is plan 1 Task 4's.
  - `fun tournamentMoveLine(t: TournamentSets, data: GameData, max: Int = 4): String` = `"Trick Room 17/17, Psychic 13/17, …"`, with `"…"` appended only when more moves exist.

- [ ] **Step 1: Write `TournamentSetsTest` (failing)** — real `src/main/assets/meta/tournaments.json`:
```kotlin
@Test fun farigirafTopEightSets() {
    val t = tournamentSets("farigiraf", tours, true, data)!!
    assertEquals(TournamentSets("Limitless", 12, 17, "2026-12-02", "2026-12-18", t.moves), t)
    assertEquals("Top 8 at 12 Limitless events (2–18 Dec)", tournamentHeadline(t))
    assertEquals("Trick Room 17/17, Psychic 13/17, Helping Hand 12/17, Protect 12/17, …", tournamentMoveLine(t, data))
}
@Test fun noSetsNoBlock() { assertNull(tournamentSets("clawitzer", tours, true, data)); assertNull(tournamentSets("farigiraf", null, true, data)) }
@Test fun singlesHasNoTournamentBlock() = assertNull(tournamentSets("farigiraf", tours, false, data))
@Test fun sampleFileSaysSample() = assertEquals("Sample", tournamentSets(id, tours.copy(label = SAMPLE_LABEL), true, data)!!.label)
```
The counts above were measured on the bundled file (18 events, 2–21 Dec). If the file changes before this task runs, measure again and say so in the commit body.

- [ ] **Step 2: Run it, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.brainui.TournamentSetsTest" --console=plain`
- [ ] **Step 3: Implement** (dates through plan 1's `tournamentRange`; no second date formatter).
- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/feature/teams/brainui/TournamentSets.kt app/src/test/java/app/pokihelp/feature/teams/brainui/TournamentSetsTest.kt
git commit -m "Set builder: tournament sets as their own list with event count and dates"
```

---

### Task 4: Slot roles from the set and usage (`SlotRole`)

**Files:**
- Create: `brain/SlotRole.kt`, `test/core/domain/brain/SlotRoleTest.kt`

**Interfaces:**
- Consumes: `MoveKinds.of` (plan 1); `SlotUsage` (Task 1); `DEF_AS_ATTACK`, `TARGET_ATTACK` (`core/domain/damage/SpecialMoves.kt`).
- Produces: `SlotRole` and `roleOf(moves, species, usage, doubles)` (spec signature). Rules:
  - The moves considered are `moves` (distinct). When there are fewer than 4, add usage moves with share ≥ `ROLE_USAGE_SHARE` (0.5) that are not already in, in usage order, up to 4.
  - `TRICK_ROOM_SETTER` comes from a `TRICK_ROOM` kind; `TAILWIND_SETTER` from `TAILWIND`; `FAKE_OUT`, `REDIRECT` and `SETUP` from their kinds.
  - The attacks are the damaging moves (`category != "Status"`, without the `FAKE_OUT` kind). The physical count leaves out `DEF_AS_ATTACK` and `TARGET_ATTACK` (Body Press and Foul Play don't use the user's Attack).
  - `SUPPORT` when a `HELPING_HAND` kind is present, or when at least 3 moves are considered and at most 1 is an attack.
  - `MIXED` when there are 2 or more physical and 2 or more special attacks. Otherwise `PHYSICAL` if physical > special, and `SPECIAL` if special > physical. On a tie with any attacks, take the better base attack stat. With nothing considered, take the better base attack stat alone. With only Body Press or Foul Play as attacks, give no attacker role.
  - Base Atk and SpA values never make a support (the "< 90" test is gone).

- [ ] **Step 1: Write `SlotRoleTest` (failing)**
```kotlin
private fun moves(vararg ids: String) = ids.map { data.movesById.getValue(it) }
private fun sp(id: String) = data.speciesById.getValue(id)
@Test fun farigirafWithTrickRoomIsASetterAndSpecial() {
    val r = roleOf(moves("trickroom", "psychic", "foulplay", "protect"), sp("farigiraf"), null, true)
    assertTrue(SlotRole.TRICK_ROOM_SETTER in r); assertTrue(SlotRole.SPECIAL in r); assertFalse(SlotRole.PHYSICAL in r)
}
@Test fun usageFillsAnEmptySet() {
    val u = slotUsageOf("farigiraf", null, smogon, true, data) // real usage.json: Trick Room 97.5%, Helping Hand 62%, Psychic 61%, Protect 54%
    assertEquals(setOf(SlotRole.TRICK_ROOM_SETTER, SlotRole.SUPPORT, SlotRole.SPECIAL), roleOf(emptyList(), sp("farigiraf"), u, true))
}
@Test fun clawitzerPulseSetIsSpecial() = assertEquals(setOf(SlotRole.SPECIAL), roleOf(moves("waterpulse", "darkpulse", "dragonpulse", "aurasphere"), sp("clawitzer"), null, true))
@Test fun incineroarIsFakeOutAndPhysical() = assertEquals(setOf(SlotRole.FAKE_OUT, SlotRole.PHYSICAL), roleOf(moves("fakeout", "flareblitz", "knockoff", "partingshot"), sp("incineroar"), null, true))
@Test fun redirectorWithOneAttackIsSupport() { val r = roleOf(moves("ragepowder", "spore", "pollenpuff", "protect"), sp("amoonguss"), null, true); assertTrue(SlotRole.REDIRECT in r && SlotRole.SUPPORT in r) }
@Test fun setupAttacker() { val r = roleOf(moves("swordsdance", "earthquake", "rockslide", "protect"), sp("garchomp"), null, true); assertTrue(SlotRole.SETUP in r && SlotRole.PHYSICAL in r && SlotRole.SUPPORT !in r) }
@Test fun emptyAndNoUsageReadsTheBaseStats() = assertEquals(setOf(SlotRole.PHYSICAL), roleOf(emptyList(), sp("garchomp"), null, true))
@Test fun foulPlayAloneMakesNoAttacker() = assertTrue(roleOf(moves("trickroom", "foulplay", "protect", "imprison"), sp("farigiraf"), null, true).none { it in setOf(SlotRole.PHYSICAL, SlotRole.SPECIAL, SlotRole.MIXED) })
```
If a move id here is not in a species' learnset, pick another move of the same kind and name the swap in the commit body. `roleOf` doesn't check learnsets.

- [ ] **Step 2: Run it, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.SlotRoleTest" --console=plain`
- [ ] **Step 3: Implement** `brain/SlotRole.kt`.
- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain/SlotRole.kt app/src/test/java/app/pokihelp/core/domain/brain/SlotRoleTest.kt
git commit -m "Set builder: slot roles read from the set and usage"
```

---

### Task 5: Usage in the brain and in the move score

**Files:**
- Create: `brain/SlotUsageLookup.kt`, `test/core/domain/brain/UsageScoringTest.kt`
- Modify: `brain/BrainApi.kt` (`BrainContext`), `brain/BrainHub.kt`, `app/src/main/java/app/pokihelp/AppContainer.kt` (the `BrainHub(` line), `brain/DefaultTeamBrain.kt` (`builds`), `brain/BuildAdvisor.kt` (constructor, `propose`, `fillMoves`, `pickMoves`, `utility`, `valueOnSlot`), `test/core/domain/brain/BrainFixtures.kt` (add `usageBrain`), `test/core/domain/brain/TeamBrainTest.kt` (`theBrainHasNoUsageInput`, on purpose)

**Interfaces:**
- Consumes: `slotUsageOf` (Task 1); plan 1 Task 4's `BrainContext.threats`, `BrainHub(…, threats)` and `BuildAdvisor(…, threatTag)`; plan 1 Task 3's `pickMoves(…, current)`.
- Produces:
  - `BrainContext(data, doubles, owned, metaTeams, threats: BrainThreats? = null, val usageFor: (speciesId: String) -> SlotUsage? = NoUsage)`: the 6th field, after plan 1's `threats`. `object NoUsage : (String) -> SlotUsage? { override fun invoke(speciesId: String): SlotUsage? = null }`, so contexts without usage still compare equal.
  - `class UsageInputs(val file: UsageFile?, val liveDoubles: LiveRankings?, val liveSingles: LiveRankings?) { companion object { val NONE = UsageInputs(null, null, null) } }`. It is a plain class, so it compares by identity: one snapshot of usage.
  - `class SlotUsageLookup(val inputs: UsageInputs, val doubles: Boolean, val data: GameData) : (String) -> SlotUsage?`. It memoises `slotUsageOf(id, live-for-doubles, inputs.file, doubles, data)` per id in a `ConcurrentHashMap`, and caches null too. `equals`/`hashCode` use `inputs` identity, `doubles` and `data` identity, so `BrainHub.brainFor` reuses the brain while usage is unchanged.
  - `BrainHub(owned, format, metaTeams, threats = { _, _ -> flowOf(null) }, usage: Flow<UsageInputs> = flowOf(UsageInputs.NONE))`: the 5th parameter, after plan 1's `threats`. `usage` joins the hub's inputs with `distinctUntilChanged()` (identity). `brains(data)` builds `usageFor = if (u === UsageInputs.NONE) NoUsage else SlotUsageLookup(u, doubles, data)` next to plan 1's `threats`.
  - `AppContainer`: plan 1's trailing-lambda call becomes named arguments: `BrainHub(collection.state, preferences.format, meta.brainMetaTeams(samples), threats = { data, doubles -> meta.brainThreats(data, doubles, samples) }, usage = combine(meta.usage, meta.liveChanges) { f, _ -> UsageInputs(f, meta.liveNow(true), meta.liveNow(false)) })`.
  - `BuildAdvisor(data, doubles, threats, threatTag: String = "Sample", usageFor: (String) -> SlotUsage? = NoUsage)`: the last constructor parameter, after plan 1's `threatTag`. `DefaultTeamBrain.builds` passes `context.usageFor`.
  - `internal fun BuildAdvisor.usageOf(slot: TeamSlot): SlotUsage?` = `usageFor(form.id) ?: usageFor(slot.speciesId!!)`, where `form = battleSpecies(data, slot)`.
  - `pickMoves(…, current: Set<String> = emptySet(), usage: SlotUsage? = null)` and `utility(…, usage: SlotUsage? = null)`, with the new parameter last (after plan 1's `current`). The usage share of a move is `usage.moves.firstOrNull { it.first.id == move.id }?.second`.
    - A damaging move or a listed status move adds `USAGE_WEIGHT * share`, with `Reason("usage:${move.id}", "On ${pct}% of sets", points, Tone.GOOD)`.
    - An unlisted status move scores `UNLISTED_STATUS_FROM_USAGE * share` instead of 5, with the same reason.
    - With no usage (null, or the move not listed), the score is the fixed scorer, unchanged.
    - Starting values: `USAGE_WEIGHT = 40.0`, `UNLISTED_STATUS_FROM_USAGE = 70.0`. The builder may tune them, with a comment.
  - `propose`, `fillMoves` and `valueOnSlot` pass `usageOf(slot)` through.
  - `BrainFixtures.usageBrain(doubles: Boolean = true): DefaultTeamBrain`: a cached brain whose context has `usageFor = SlotUsageLookup(UsageInputs(parseUsageFile(File("src/main/assets/meta/usage.json").readText()), null, null), doubles, data)` and the sample `meta`.

- [ ] **Step 1: Write `UsageScoringTest` (failing)**
```kotlin
@Test fun usageLiftsWhatPlayersRun() {
    val p = usageBrain().builds.propose(TeamSlot("farigiraf", ability = "armortail"), emptyList()).picks.map { it.move.id }
    assertTrue(p.toString(), "trickroom" in p && "helpinghand" in p)
}
@Test fun unlistedStatusTakesItsValueFromUsage() {
    val form = data.speciesById.getValue("farigiraf"); val imprison = data.movesById.getValue("imprison")
    val adv = usageBrain().builds; val needs = adv.needs(emptyList())
    val u = usageBrain().context.usageFor("farigiraf")
    assertEquals(5.0, adv.utility(imprison, emptyList(), form, "armortail", needs, false, false).value, 0.0)
    assertTrue(adv.utility(imprison, emptyList(), form, "armortail", needs, false, false, usage = u).value > 5.0)
}
@Test fun noUsageIsTheFixedScorer() { // 30 roster species: the default advisor and one with NoUsage agree exactly
    val b = brain(); val plain = BuildAdvisor(data, true, b.threats); val none = BuildAdvisor(data, true, b.threats, usageFor = NoUsage)
    b.roster.take(30).forEach { s -> val slot = slotWithSpecies(TeamSlot(), s); assertEquals(s.id, plain.propose(slot, emptyList()), none.propose(slot, emptyList())) }
}
@Test fun lookupBuildsEachSpeciesOnce() { val l = SlotUsageLookup(inputs, true, data); assertSame(l("farigiraf"), l("farigiraf")); assertNull(l("clawitzer")) }
@Test fun hubKeepsOneBrainPerUsageSnapshot() = runBlocking {
    val snap = MutableStateFlow(UsageInputs(file, null, null))
    val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(emptyList()), usage = snap)
    val a = hub.brains(data).first(); val b = hub.brains(data).first()
    assertSame(a, b)
    snap.value = UsageInputs(file, null, null) // new live sets merged: a new snapshot
    assertNotSame(a, hub.brains(data).first())
}
```
Use `CollectionState`'s real constructor (check `core/data/Owned.kt`).

`TeamBrainTest.theBrainHasNoUsageInput` (a plan 1 guard) fails once `usageFor` exists. Change it on purpose, keeping its intent: the sample's numbers (`ladderUsage`, `brought`, `winRate`) still can't reach the brain, and `usageFor` is the one usage input, carrying real per-species usage. Replace its first assertion with:
```kotlin
assertTrue(fields.none { "winrate" in it || "brought" in it || "ladderusage" in it })
assertEquals(listOf("usagefor"), fields.filter { "usage" in it }) // the one usage input: SlotUsage from Battle Data or Smogon, never the sample's numbers
```
Keep the rest of the test (the two fresh brains agree).

- [ ] **Step 2: Run it, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.UsageScoringTest" --tests "app.pokihelp.core.domain.brain.BrainHubTest" --tests "app.pokihelp.core.domain.brain.TeamBrainTest" --console=plain`
- [ ] **Step 3: Implement** as in Interfaces.
- [ ] **Step 4: Run Step 2 plus `AdvisorTest`, `SetAdviceTest`, `BrainPropertyTest`, expect PASS (only `theBrainHasNoUsageInput` changed); then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/AppContainer.kt app/src/main/java/app/pokihelp/core/domain/brain app/src/test/java/app/pokihelp/core/domain/brain
git commit -m "Set builder: the brain reads per-species usage; moves players run score higher"
```
The body says: `TeamBrainTest.theBrainHasNoUsageInput changed on purpose: BrainContext.usageFor is the one usage input (real per-species usage); the sample's ladderUsage, brought and winRate still can't reach the brain.`

---

### Task 6: Keep locks on move places

**Files:**
- Modify: `teams/TeamEditorViewModel.kt` (`TeamEditorActions.onKeep`, its override, `onMove`), `teams/TeamLogic.kt` (`keepAfterMove`), `teams/page/PokemonSheet.kt` (move rows), `teams/brainui/EditorBrainViewModel.kt` (`tips`), `teams/brainui/SlotTipsCard.kt` (the "Use all" call only)
- Test: create `test/feature/teams/KeepLocksTest.kt`

**Interfaces:**
- Consumes: `TeamSlot.keep` (plan 3 Task 1); `TeamBrain.buildFor(slots, slot, keep)` and `useAll(current, changes, keep)` (plan 1 Task 3).
- Produces:
  - `TeamEditorActions.onKeep(slot: Int, place: Int, on: Boolean) {}` (default no-op).
  - `fun keepAfterMove(keep: Set<Int>, place: Int, moveId: String?): Set<Int>` = `keep - place` when `moveId == null`, else `keep`. A hand-picked move keeps its place's lock.
  - The VM's `onKeep` adds `place` only when `slot.moves[place] != null`, and removes it when `on` is false. `onMove` applies `keepAfterMove`.
  - The sheet's move rows: each filled place gets a `PixelFilterChip("Keep", place in slot.keep, { actions.onKeep(index, place, !on) }, role = Role.Checkbox)` after its `MoveRow`. TalkBack: `"Keep ${move.name}: tips won't change it"`. Empty places get no chip. Draw only the chip's own 48 dp target, so rows still fit at 360 dp and 1.3×. `own == false` (foes) shows no chip.
  - `EditorBrainViewModel.tips(index)` = `results { b, s -> b.buildFor(s, index, s[index].keep) }`.
  - `SlotTipsCard`'s "Use all" (plan 1's `useAll(now.moves, tips.moves)`) becomes `useAll(now.moves, tips.moves, keep = now.keep)`.

- [ ] **Step 1: Write `KeepLocksTest` (failing)**
```kotlin
@Test fun keepTogglesAndIsSaved() = runBlocking { /* TeamEditorViewModel on a MemoryPrefsStore team with garchomp (4 moves): onKeep(0, 2, true) -> keep == {2}; saved team slot 0 keep == {2}; onKeep(0, 2, false) -> {} */ }
@Test fun emptyPlacesCantBeKept() = runBlocking { /* moves [eq, null, …]: onKeep(0, 1, true) leaves keep == {}; with keep {0}, onMove(0, 0, null) -> keep == {} */ }
@Test fun handPickedMoveKeepsItsLock() = assertEquals(setOf(0), keepAfterMove(setOf(0), 0, "rockslide"))
@Test fun tipsPassTheKeptPlaces() = runBlocking {
    // A Fake TeamBrain (delegating to StubTeamBrain, as EditorBrainViewModelTest does) records the keep it receives.
    vm.setSlots(team.mapIndexed { i, s -> if (i == 0) s.copy(keep = setOf(1, 3)) else s }); vm.tips(0).first { it is Load.Ready }
    assertEquals(setOf(1, 3), fake.lastKeep)
}
@Test fun useAllGetsTheSlotsLocks() = assertTrue(Regex("""useAll\([^)]*keep\s*=\s*(slot|now)\.keep""").containsMatchIn(File("src/main/java/app/pokihelp/feature/teams/brainui/SlotTipsCard.kt").readText()))
```
Follow `TeamEditorViewModelTest`'s set-up for the VM tests.

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.KeepLocksTest" --console=plain`
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run Step 2 plus `TeamEditorViewModelTest`, `EditorBrainViewModelTest`, `app.pokihelp.feature.teams.page.TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/feature/teams app/src/test/java/app/pokihelp/feature/teams/KeepLocksTest.kt
git commit -m "Set builder: Keep locks on move places reach the tips"
```

---

### Task 7: The popular set and "why players use it"

**Files:**
- Create: `brain/PopularSet.kt`, `test/core/domain/brain/PopularSetTest.kt`
- Modify: `brain/BrainApi.kt` (one interface method), `brain/DefaultTeamBrain.kt` (its override), `teams/brainui/EditorBrainViewModel.kt` (`popular`)

**Interfaces:**
- Consumes: `SlotUsage`, `BrainContext.usageFor` (Tasks 1, 5); `AbilityEffects.boostLabel`, `MoveKinds.of` (plan 1); `battleSpecies`, `battleAbility`.
- Produces:
  - `data class PopularMove(val move: Move, val share: Double, val why: List<Reason>)`.
  - `data class PopularSet(val usage: SlotUsage, val moves: List<PopularMove>, val ability: Pair<Ability, Double>?, val item: Pair<Item, Double>?, val nature: Pair<Nature, Double>?, val spread: Pair<Nature, Stats>?, val rare: List<Pair<Move, Double?>>, val missing: List<Pair<Move, Double>>)`.
    - `moves` holds the top `POPULAR_MOVES` (6) usage moves.
    - `rare` holds the slot's moves with share < `RARE_SHARE` (0.05), or not listed (share null).
    - `missing` holds usage moves with share ≥ `POPULAR_SHARE` (0.30) that the slot lacks, in usage order.
    - Every number comes from `usage` alone.
  - `fun whyPlayersUse(move: Move, form: Species, abilityId: String?, doubles: Boolean, threatTypes: List<List<String>>, mult: (String, List<String>) -> Double): List<Reason>`. It returns at most 2 reasons, keys `"why:${move.id}:<kind>"`, `Tone.INFO`, taken in this order:
    1. `AbilityEffects.boostLabel(abilityId, move)`, e.g. `"Mega Launcher ×1.5"`;
    2. the first matching kind: `TRICK_ROOM` "Sets Trick Room", `TAILWIND` "Sets Tailwind", `FAKE_OUT` "Fake Out: makes a foe flinch on turn 1", `REDIRECT` "Pulls attacks onto itself", `HELPING_HAND` "Boosts its partner's attack", `PROTECT` "Blocks a turn of attacks", `IMPRISON` "Stops foes using moves it knows", `SPEED_CONTROL` "Speed control", `PRIORITY` "Priority: moves first";
    3. STAB on the better attack stat: `"STAB on its better attack stat"`;
    4. in Doubles, `target == "allAdjacentFoes"`: `"Hits both foes, never its partner"`;
    5. N ≥ 2 threats hit super-effectively: `"Hits $n of the top ${threatTypes.size} threats super-effectively"`.
  - `TeamBrain.popularFor(slots: List<TeamSlot>, slot: Int): PopularSet? = null` (interface default, so `StubTeamBrain` is untouched). `DefaultTeamBrain` overrides it: usage = `context.usageFor(form.id) ?: context.usageFor(species.id) ?: return null`; threat types from `threats`.
  - `EditorBrainViewModel.popular(index: Int): Flow<Load<PopularSet?>>` = `results { b, s -> b.popularFor(s, index) }`.

- [ ] **Step 1: Write `PopularSetTest` (failing)**
```kotlin
@Test fun farigirafPopularSetShowsTrickRoom() {
    val team = six(mon("farigiraf", "psychic", "foulplay", "earthquake", "doubleedge", ability = "armortail"))
    val p = usageBrain().popularFor(team, 0)!!
    assertEquals("trickroom", p.moves.first().move.id); assertEquals(0.975, p.moves.first().share, 1e-3)
    assertTrue(p.moves.first().why.any { it.text == "Sets Trick Room" })
    assertEquals("Smogon · Reg M-C · Nov 2026", p.usage.source); assertFalse(p.usage.live)
    assertEquals(listOf("trickroom", "helpinghand", "protect"), p.missing.map { it.first.id }) // Psychic (61%) is already on it
    assertEquals(setOf("foulplay", "earthquake", "doubleedge"), p.rare.map { it.first.id }.toSet())
    assertEquals("armortail", p.ability!!.first.id); assertEquals("sitrusberry", p.item!!.first.id)
}
@Test fun megaLauncherIsTheFirstReason() {
    val c = data.speciesById.getValue("clawitzer")
    assertEquals("Mega Launcher ×1.5", whyPlayersUse(data.movesById.getValue("darkpulse"), c, "megalauncher", true, emptyList(), mult).first().text)
}
@Test fun spreadReasonOnlyForFoesOnlyMoves() {
    val k = data.speciesById.getValue("kingdra")
    assertTrue(whyPlayersUse(data.movesById.getValue("muddywater"), k, null, true, emptyList(), mult).any { it.text == "Hits both foes, never its partner" })
    assertTrue(whyPlayersUse(data.movesById.getValue("surf"), k, null, true, emptyList(), mult).none { it.text == "Hits both foes, never its partner" })
}
@Test fun atMostTwoReasons() = usageBrain().popularFor(six(mon("farigiraf")), 0)!!.moves.forEach { assertTrue(it.why.size <= 2) }
@Test fun noUsageNoPopularSet() = assertNull(usageBrain().popularFor(six(mon("clawitzer", "waterpulse")), 0))
@Test fun singlesNeverBorrowsDoublesUsage() = assertNull(usageBrain(doubles = false).popularFor(six(mon("farigiraf", "trickroom")), 0))
```
`mult` is `{ t, d -> multiplier(data.typeChart, t, d) }`. Use a Water species that learns both Muddy Water and Surf (check the learnset). If plan 1's `boostLabel` wording differs from the spec's `"Mega Launcher ×1.5"`, the spec wins: raise it with plan 1, don't change this test.

- [ ] **Step 2: Run, expect compile failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.PopularSetTest" --console=plain`
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run Step 2 plus `StubTeamBrainTest`, `EditorBrainViewModelTest`, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/main/java/app/pokihelp/feature/teams/brainui/EditorBrainViewModel.kt app/src/test/java/app/pokihelp/core/domain/brain/PopularSetTest.kt
git commit -m "Set builder: the popular set, your set against it, and why players use each move"
```

---

### Task 8: Nature and Stat Points by role

**Files:**
- Modify: `brain/BuildAdvisor.kt` (`pickMoves`' support line, plan 1's `completeBuild` and its Trick Room line, the `fillMoves` and `valueOnSlot` Trick Room lines, `chooseNature`, `chooseSp`)
- Test: create `test/core/domain/brain/RoleBuildTest.kt`; `AdvisorTest` (`speedSpIsTheSmallestThatBeatsTheTarget`, `trickRoomMemberGetsABraveOrQuietNatureAndNoSpeed`) and plan 1's `SetAdviceTest` (`farigirafKeepsTrickRoomAndImprison`, `noTrickRoomSpeedAdviceWithoutASetter`, `leftoverSpIsCalledLeftover`) must stay green.

**Interfaces:**
- Consumes: `roleOf` (Task 4), `usageOf` (Task 5); plan 1 Task 3's `completeBuild(slot, moves, needs)` (ability, nature and SP for the final set) and its Trick Room rule.
- Produces:
  - `private val BULKY_ROLES = setOf(SlotRole.SUPPORT, SlotRole.TRICK_ROOM_SETTER, SlotRole.TAILWIND_SETTER, SlotRole.REDIRECT)`.
  - Roles in plan 1's `completeBuild`: `roles = roleOf(the final moves it is given, form, usage, doubles)`. With no moves, usage fills the set (Task 4 rules). The slot's own Trick Room counts.
  - Plan 2 replaces plan 1's setter check. Plan 1's `trMember = (needs.trSetter || "trickroom" in final move ids) && slow` becomes `trTeam = needs.trSetter || SlotRole.TRICK_ROOM_SETTER in roles`, `trMember = trTeam && form.baseStats.spe <= SLOW_BASE_SPEED`. The behaviour plan 1 pinned stays: a real setter, its own or a teammate's, is required. The same check replaces the Trick Room lines in `fillMoves` and `valueOnSlot`. `ItemAdvisor`'s `trMember` (plan 1) is unchanged.
  - `pickMoves`' `support` = `roleOf(picks moves, form, usage, doubles).any { it in BULKY_ROLES }`. The base "Atk and SpA < 90" test goes.
  - `chooseNature(form, moves, attacks, roles: Set<SlotRole>, trMember, needs, usage: SlotUsage?)` replaces `support: Boolean`.
    1. Usage first: take the first `usage.spreads` entry whose nature fits. It fits when it is not +Speed for a Trick Room setter or member, and not −Speed unless `trMember`. Give it the reason `"Most used spread: ${pct}% of sets"`, or for a live paired guess `Reason("guess:spread", "Most common nature with the most common Stat Points (paired by the app)", tone = Tone.INFO)`.
    2. `trMember` gives today's −Speed natures and the text `"Trick Room: slower moves first"`.
    3. Bulky roles give +Def or +SpD by the threats (+Def when more than half the threats are physical, else +SpD; on a tie, the lower base defence), and lower the attack it doesn't use.
    4. Attackers work as today. When `TRICK_ROOM_SETTER in roles`, never a +Speed nature and never an "outspeeds" reason.
  - `chooseSp(form, nature, attacks, roles, trMember, needs, usage)`:
    - When the chosen nature came from a usage spread, the SP are that spread's SP, with the same reason.
    - `trMember` gives 0 Speed (`"Trick Room: no Speed SP"`).
    - Bulky roles give 0 attack SP and HP 32 plus the matching defence 32, then the other defence. Speed is 0 for a Trick Room setter; others get Speed only to a named target.
    - Attackers get Speed only to reach a named Pokémon from the threats (`"Speed N SP: X Speed, outspeeds <name> (<speed>)"`); with no reachable target, 0 Speed. The 32-Speed spend without a target goes.
  - Keep the old `chooseNature(form, moves, attacks, support: Boolean, trMember, needs)` and `chooseSp(form, nature, attacks, support: Boolean, trMember, needs)` as overloads. They map `support` to `setOf(SlotRole.SUPPORT)` or empty, with usage null, so `AdvisorTest`'s direct calls compile unchanged. Keep today's reason texts wherever their rule still applies ("Can't outspeed X even at 32 SP: SP go to bulk", "Trick Room: slower moves first").
  - Plan 1 owns the leftover wording ("N left over", `sp:left`) and the final-set rule (nature and SP for the set after the swaps). Keep both; Task 8 only changes how the roles are read and what each role gets.

- [ ] **Step 1: Write `RoleBuildTest` (failing)**
```kotlin
@Test fun trickRoomSetterGetsBulkAndNoAttackSp() { // spec item 12; plan 1's farigirafKeepsTrickRoomAndImprison owns the nature and Speed checks
    val team = six(mon("farigiraf", "trickroom", "imprison", "psychic", "protect", ability = "armortail"), mon("incineroar", "fakeout", "flareblitz", ability = "intimidate"), mon("garchomp", "earthquake", "rockslide"))
    val a = brain().buildFor(team, 0)
    assertEquals(0, a.sp.atk); assertEquals(0, a.sp.spa); assertEquals(32, a.sp.hp)
}
@Test fun usageSpreadComesFirst() {
    val a = usageBrain().buildFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")), 0)
    assertEquals(Nature.CALM, a.nature); assertEquals(Stats(31, 0, 15, 0, 20, 0), a.sp) // Smogon Reg M-C top spread, 5%
    assertTrue(a.spReasons.first().text.startsWith("Most used spread"))
}
@Test fun attackerSpeedAlwaysNamesATarget() = brain().roster.filter { it.baseStats.atk >= 110 || it.baseStats.spa >= 110 }.take(25).forEach { s ->
    val a = brain().buildFor(six(slotWithSpecies(TeamSlot(), s)), 0)
    if (a.sp.spe > 0 && SlotRole.TRICK_ROOM_SETTER !in roleOf(a.moves.map { data.movesById.getValue(it.moveId) }, s, null, true)) assertTrue(s.id, a.spReasons.any { "outspeeds" in it.text })
}
@Test fun supportGetsBulkAndNoAttackSp() { val a = brain().buildFor(six(mon("amoonguss", "ragepowder", "spore", "pollenpuff", "protect")), 0); assertEquals(0, a.sp.atk); assertEquals(0, a.sp.spa); assertEquals(32, a.sp.hp) }
```

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.RoleBuildTest" --tests "app.pokihelp.core.domain.brain.AdvisorTest" --console=plain`
- [ ] **Step 3: Implement.** Plan 1 already changed the "two slow Pokémon make Trick Room" case. An `AdvisorTest` case that pinned "32 Speed without a target" output is changed on purpose to the spec rule and named in the commit body. Never weaken it.
- [ ] **Step 4: Run Step 2 plus `SetAdviceTest` (plan 1), expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain/BuildAdvisor.kt app/src/test/java/app/pokihelp/core/domain/brain
git commit -m "Set builder: nature and Stat Points by role; usage spreads first; the Trick Room setter read from SlotRole"
```

---

### Task 9: Items from usage first

**Files:**
- Modify: `brain/BrainApi.kt` (`ItemSuggestion`), `brain/ItemAdvisor.kt` (`values`), `brain/DefaultTeamBrain.kt` (`itemsFor`), `teams/brainui/EditorBrainLogic.kt` (`ItemRow`, `suggestedItemRows`), `teams/brainui/SuggestedItems.kt`
- Test: create `test/core/domain/brain/UsageItemsTest.kt`

**Interfaces:**
- Consumes: `usageFor` (Task 5).
- Produces:
  - `ItemSuggestion(itemId, value, reasons, takenBySlot: Int? = null, usage: Double? = null)`. `usage` is the share when the item came from usage; null means the app's pick.
  - `ItemAdvisor.values(bare, others, needs, otherMega, usage: SlotUsage? = null)`. Each usage item in the data and in Champions gets a value above every rule value (`USAGE_ITEM_BASE + 10 * share`, starting with `USAGE_ITEM_BASE = 20.0`) and `Reason("usage:item", "On ${pct}% of sets", tone = Tone.GOOD)`. Rule-based items keep their values and reasons with `usage = null`. Item Clause stays in `advice`, unchanged.
  - `DefaultTeamBrain.itemsFor` passes `context.usageFor(form.id) ?: context.usageFor(species.id)`.
  - `ItemRow(id, name, reasons, usage: Double? = null)`. `SuggestedItems` shows `"Sitrus Berry 75%"` for a usage row. For an app's pick shown while usage exists, it adds `GuessTag` and the caption `"App's pick"`. With no usage at all, rows look as today.

- [ ] **Step 1: Write `UsageItemsTest` (failing)**
```kotlin
@Test fun usageItemsComeFirst() {
    val a = usageBrain().itemsFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect")), 0)
    assertEquals(listOf("sitrusberry", "colburberry"), a.suggested.take(2).map { it.itemId })
    assertEquals(0.7451, a.suggested.first().usage!!, 1e-4)
}
@Test fun itemClauseStillHolds() {
    val a = usageBrain().itemsFor(six(mon("farigiraf", "trickroom"), mon("incineroar", item = "sitrusberry")), 0)
    assertTrue(a.suggested.none { it.itemId == "sitrusberry" }); assertEquals("sitrusberry", a.betterButTaken?.itemId)
}
@Test fun noUsageMeansAppPicks() = assertTrue(brain().itemsFor(six(mon("farigiraf")), 0).suggested.all { it.usage == null })
@Test fun rowsKeepTheShare() { /* suggestedItemRows(advice, slots, 0, data).first().usage == 0.7451 */ }
```
- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.UsageItemsTest" --tests "app.pokihelp.core.domain.brain.AdvisorTest" --console=plain`
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run Step 2 (`AdvisorTest` item tests unchanged), expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/main/java/app/pokihelp/feature/teams/brainui app/src/test/java/app/pokihelp/core/domain/brain/UsageItemsTest.kt
git commit -m "Set builder: usage items first with their share; rule items marked as the app's pick"
```

---

### Task 10: At most 2 swaps with gains; top 3 per place; rebuild

**Files:**
- Modify: `brain/BuildAdvisor.kt` (`Pick.parts`, `utility` parts, plan 1's swap loop in `adviseBuild`, `SWAP_MIN_GAIN`, `MAX_SWAPS`, `placeOptions`), `brain/BrainApi.kt` (`MoveSuggestion`, `BuildAdvice`, `ScorePart`, `PlaceOptions`, `TeamBrain.rebuildFor`), `brain/DefaultTeamBrain.kt` (`fixedBuilds`, `rebuildFor`)
- Test: create `test/core/domain/brain/EditNotRebuildTest.kt`

**Interfaces:**
- Consumes: plan 1 Task 3's swap loop in `adviseBuild`, `swapGain(slot, incoming, place, needs)`, `roleClash`, `replaceIndices(…, locked)`, `completeBuild`, `SWAP_MIN_GAIN` and `MoveKinds.isRoleMove`; `roleOf` (4); `usageOf` (5); Task 8's nature and SP choices.
- Produces:
  - `enum class ScoreKind { STAB, ABILITY, USAGE, COVERAGE, ROLE }` and `data class ScorePart(val kind: ScoreKind, val points: Double, val label: String)`. Labels: `"STAB"`, the `boostLabel` text, `"On 62% of sets"`, `"Covers Steel and Fairy"`, the status table's reason.
  - `Pick(move, value, reasons, parts: List<ScorePart> = emptyList())`. `utility(explain = true)` fills `parts` with the points each piece added.
  - `MoveSuggestion(moveId, value, reasons, replaceIndex: Int? = null, gain: Double? = null, parts: List<ScorePart> = emptyList())`.
  - `data class PlaceOptions(val place: Int, val current: String?, val options: List<MoveSuggestion>)`: the 3 best moves for that place other than the current one and the moves in the other places, ranked by plan 1's `swapGain`. Each has that `gain` (it may be negative) and its `parts`.
  - `BuildAdvice(…, options: List<PlaceOptions> = emptyList(), fullProposal: Boolean = false)`. Plan 1's shape stays: `moves` is the proposal in pick order, `changes` holds only accepted swaps and fills, ability, nature and SP are for the final set.
  - Plan 2 owns `SWAP_MIN_GAIN` from here on (the name stays; the builder retunes the value with usage on, so plan 1's `SetAdviceTest` and `AdvisorTest` stay green, with a comment). New: `const val MAX_SWAPS = 2` and `const val POPULAR_SHARE = 0.30`.
  - Plan 1's swap loop in `adviseBuild` changes like this (no second loop, no `slotScore`):
    - Fills of empty places (null, or a move the data lacks or the species can't learn) are not swaps and are not counted. They still go through plan 1's `replaceIndices(…, locked = keep)`.
    - A pick that would replace a filled place is a candidate when `swapGain ≥ SWAP_MIN_GAIN`, or `≥ 2 × SWAP_MIN_GAIN` when the old move's usage share is ≥ `POPULAR_SHARE`. Plan 1's role-move protection and `roleClash` lead stay.
    - Candidates are applied best gain first, at most `MAX_SWAPS`; each one rechecks its gain against the set as it now stands. The rest are dropped.
    - Each swap gets `gain` = its `swapGain`. Its first reason is `"+${gain.roundToInt()}: ${biggest part's label}"` (after plan 1's `roleClash` lead when there is one). When it drops a popular move, another reason is `"${name} is on ${pct}% of sets"`.
    - With ≤ 1 move in the data, all of the proposal goes in around the kept places (all fills); `fullProposal = true`.
    - `options` is filled for every place 0..3 (`placeOptions`, using `swapGain`).
  - `TeamBrain.rebuildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int> = emptySet()): BuildAdvice = buildFor(slots, slot, keep)` is an interface default. `DefaultTeamBrain` overrides it: every proposal move not on the slot is placed by `replaceIndices(…, locked = keep)` with no gain filter and no swap cap, using `internal val fixedBuilds by lazy { BuildAdvisor(data, doubles, threats, threatSource().short) }` (plan 1's threats and tag, no usage). Ability, nature and SP come from `completeBuild` on that set.

- [ ] **Step 1: Measure before** — on the `redesign` tip, in a scratch JUnit test that is not committed: the median of 20 runs of `brain().buildFor(reviewTeam1, i)` for i in 0..5 (after 3 warm-up runs). Write the numbers down for the commit body.

- [ ] **Step 2: Write `EditNotRebuildTest` (failing)**
```kotlin
@Test fun aGoodSetGetsAtMostTwoSwaps() = reviewTeam1.indices.forEach { i ->
    val a = usageBrain().buildFor(reviewTeam1, i)
    assertTrue("$i", a.changes.count { c -> reviewTeam1[i].moves.getOrNull(c.replaceIndex ?: -1) != null } <= 2)
}
@Test fun swapsShowTheirGain() = reviewTeam1.indices.flatMap { usageBrain().buildFor(reviewTeam1, it).changes }.filter { it.gain != null }.forEach {
    assertTrue(it.gain!! >= SWAP_MIN_GAIN); assertTrue(it.reasons.first { it.text.startsWith("+") }.text, Regex("""^\+\d+: .+""").matches(it.reasons.first { r -> r.text.startsWith("+") }.text))
}
@Test fun keptPlacesAreNeverTargets() = reviewTeam1.indices.forEach { i ->
    assertTrue(usageBrain().buildFor(reviewTeam1, i, keep = setOf(0, 1, 2, 3)).changes.isEmpty())
    assertTrue(usageBrain().buildFor(reviewTeam1, i, keep = setOf(1)).changes.none { it.replaceIndex == 1 })
}
@Test fun nearEmptyGetsAFullProposal() { val a = brain().buildFor(six(mon("garchomp", "earthquake")), 0); assertTrue(a.fullProposal); assertEquals(4, a.moves.size) }
@Test fun rebuildPlacesTheWholeProposal() { val t = six(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect")); val a = usageBrain().rebuildFor(t, 0); assertEquals(4, a.moves.size); assertEquals(brain().rebuildFor(t, 0).moves, a.moves) // fixed scorer: usage changes nothing
    assertEquals(a.moves.map { it.moveId }.filter { it !in t[0].moves }.toSet(), a.changes.map { it.moveId }.toSet()) } // no gain filter, no cap
@Test fun optionsAreTopThreePerPlace() { val a = usageBrain().buildFor(reviewTeam1, 1); assertEquals(listOf(0, 1, 2, 3), a.options.map { it.place })
    a.options.forEach { p -> assertTrue(p.options.size <= 3); assertEquals(p.options.map { it.moveId }.distinct(), p.options.map { it.moveId })
        val others = reviewTeam1[1].moves.filterIndexed { j, _ -> j != p.place }; assertTrue(p.options.none { it.moveId in others || it.moveId == p.current }); assertTrue(p.options.all { it.parts.isNotEmpty() }) } }
@Test fun popularMovesNeedAReasonToGo() = reviewTeam1.indices.forEach { i ->
    val u = usageBrain().context.usageFor(reviewTeam1[i].speciesId!!) ?: return@forEach
    usageBrain().buildFor(reviewTeam1, i).changes.forEach { c -> val out = reviewTeam1[i].moves.getOrNull(c.replaceIndex ?: -1) ?: return@forEach
        val share = u.moves.firstOrNull { it.first.id == out }?.second ?: 0.0
        if (share >= POPULAR_SHARE) { assertTrue(c.gain!! >= 2 * SWAP_MIN_GAIN); assertTrue(c.reasons.any { "% of sets" in it.text && data.moveName(out) in it.text }) } }
}
@Test fun unknownMoveIsReplaceableNotACrash() { val a = brain().buildFor(six(mon("garchomp", "earthquake", "nosuchmove", "protect", "dragonclaw")), 0); assertTrue(a.changes.any { it.replaceIndex == 1 }) }
```
- [ ] **Step 3: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.EditNotRebuildTest" --tests "app.pokihelp.core.domain.brain.AdvisorTest" --tests "app.pokihelp.core.domain.brain.TeamBrainTest" --console=plain`
- [ ] **Step 4: Implement.** An existing `AdvisorTest`, `TeamBrainTest` or `SetAdviceTest` line that pins more than `MAX_SWAPS` changes switches to `rebuildFor` or to the capped count, on purpose and named in the commit body. Never weaken it. A new `SWAP_MIN_GAIN` value goes in the commit body with the reason.
- [ ] **Step 5: Measure after** — the Step 1 measurement on the task branch. If it is more than 20% slower, limit the candidates per place (for example the 30 best by single-move utility) and measure again. Put both numbers in the commit body.
- [ ] **Step 6: Run Step 3 plus plan 1's spec tests and `BrainPropertyTest`, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 7: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/test/java/app/pokihelp/core/domain/brain
git commit -m "Set builder: at most 2 swaps, each with its gain; top 3 per place; rebuild kept apart"
```

---

### Task 11: The tips card

**Files:**
- Modify: `teams/brainui/SlotTipsCard.kt`, `teams/brainui/EditorBrainLogic.kt` (`tipsSources`, `NO_USAGE_TEXT`), `teams/brainui/EditorBrainViewModel.kt` (`rebuild`)
- Test: create `test/feature/teams/brainui/TipsCardLogicTest.kt`

**Interfaces:**
- Consumes: `PopularSet`, `vm.popular` (7); `TournamentSets`, `tournamentHeadline`, `tournamentMoveLine` (3); `BuildAdvice.changes/options/fullProposal`, `rebuildFor` (10); `TeamSlot.keep` (plan 3 Task 1); plan 1 Task 3's `useAll(current, changes, keep)`; plan 1 Task 4's `BuildAdvice.sources`, `tournamentRange`, Guess row and sources footer (`DataSourceLine`); `GuessTag`, `SampleTag`, `PixelDivider`, `ReasonList`, `ExpandHeader` (existing).
- Produces:
  - `const val NO_USAGE_TEXT = "No usage data for this Pokémon yet"`.
  - No new "use all" function: the card keeps plan 1's `useAll(current, changes, keep = slot.keep)` (Task 6 passes the locks).
  - `fun tipsSources(threatLines: List<String>, usage: SlotUsage?, tournament: TournamentSets?): List<String>`: plan 1's lines (`advice.sources`) first, then one usage line, then one tournament line. The usage line is `"Most used: ${usage.source}"` for Smogon and the sample, and `"Most used: Battle Data · ${usage.source.substringAfter(" · ")}"` for live (the credit itself shows once as the link, below). The tournament line is `"Tournaments: ${t.label} · ${tournamentRange(listOf(t.from, t.to))}"`. One usage line at most.
  - `EditorBrainViewModel.rebuild(index: Int): Flow<Load<BuildAdvice>>` = `results { b, s -> b.rebuildFor(s, index, s[index].keep) }`.
  - Card layout, when open, top to bottom. Pixel face only for short labels; the rest in Inter.
    1. "Popular set" (`PixelText`), usage facts with no Guess tag: the top moves as `"Trick Room 98%"` (`cardTitle`), then the ability, item, nature and spread with %. Only a paired live spread gets a `GuessTag`.
    2. "Your set vs popular" (`body` 600): `"Rare on this Pokémon: Foul Play, Earthquake"` and `"Popular, not in your set: Trick Room 98%, Helping Hand 62%"`; each line only when non-empty. With no `PopularSet`, this whole block is `NoteRow(NO_USAGE_TEXT)`.
    3. Tournament block, in Doubles when `tournamentSets` is non-null: "Tournaments" (`PixelText`), the headline, the move line, and `SampleTag` when `label == SAMPLE_LABEL`. The tournament file is `container.meta.tournaments`.
    4. Plan 1's Guess row (`GuessTag()` + "Tips are the app's reading of this team."), moved here from the top of the card so the facts above stay untagged. Under it, "Why players use it" (`body`): `ReasonList(why, max = 2)` per top move.
    5. Moves: each change as today ("Use", "Replaces X", reasons; the `gain` line first). Under each move place, a `"Show 3 options"` expander lists `options`, each with name, gain and parts (`"STAB · Mega Launcher ×1.5 · On 62% of sets"`) and its own "Use". "Use all" (2 or more changes) stays plan 1's call with Task 6's locks: `useAll(slot.moves, changes, keep = slot.keep)`. "Rebuild from scratch" (secondary) switches the card to `vm.rebuild(index)`; a "Back to tips" button returns.
    6. Ability, Nature, Stat Points as today. A reason with key prefix `"guess:"` gets a `GuessTag`.
    7. Plan 1's sources footer, now fed by `tipsSources(advice.sources, usage, tournament)`: each line as a caption, `SampleTag` beside a sample line. The verbatim credit link (`DataSourceLine(sourceLabel(live = true, updated = …), null, null, url = BATTLE_DATA_SITE)`) shows once when the threats or the usage are live, never twice.
  - `tipsHeadline` and `slotTips` stay. `movesWith` is gone (plan 1 replaced it with `useAll`).

- [ ] **Step 1: Write `TipsCardLogicTest` (failing)**
```kotlin
@Test fun useAllNeverChangesAKeptMove() { // plan 1's useAll; this pins every lock mask
    val current = listOf("trickroom", "psychic", "foulplay", "protect")
    val shown = listOf(MoveSuggestion("helpinghand", 40.0, emptyList(), replaceIndex = 0), MoveSuggestion("expandingforce", 30.0, emptyList(), replaceIndex = 2))
    assertEquals(listOf("trickroom", "psychic", "expandingforce", "protect"), useAll(current, shown, keep = setOf(0)))
    for (mask in 0 until 16) { val keep = (0..3).filter { mask and (1 shl it) != 0 }.toSet()
        val out = useAll(current, shown, keep); assertEquals(4, out.size); keep.forEach { assertEquals("mask=$mask", current[it], out[it]) } }
    assertTrue(Regex("""useAll\([^)]*keep\s*=\s*(slot|now)\.keep""").containsMatchIn(File("src/main/java/app/pokihelp/feature/teams/brainui/SlotTipsCard.kt").readText()))
}
@Test fun speciesWithoutUsageSaysSo() {
    assertEquals("No usage data for this Pokémon yet", NO_USAGE_TEXT)
    assertTrue("NO_USAGE_TEXT" in File("src/main/java/app/pokihelp/feature/teams/brainui/SlotTipsCard.kt").readText())
    assertNull(usageBrainFor(doubles = true).popularFor(six(mon("clawitzer", "waterpulse")), 0)) // what drives it
}
@Test fun theFooterNamesOneUsageSourceAndTheTournamentsApart() {
    val u = slotUsageOf("farigiraf", null, smogon, true, data)!!; val t = tournamentSets("farigiraf", tours, true, data)
    val threats = listOf("Threats: Limitless top 8, 2–21 Dec") // plan 1's advice.sources
    assertEquals(listOf("Threats: Limitless top 8, 2–21 Dec", "Most used: Smogon · Reg M-C · Nov 2026", "Tournaments: Limitless · 2–18 Dec"), tipsSources(threats, u, t))
    assertEquals(listOf("Most used: Smogon · Reg M-C · Nov 2026"), tipsSources(emptyList(), u, null)); assertEquals(threats, tipsSources(threats, null, null))
    val live = u.copy(live = true, source = "$BATTLE_DATA_CREDIT · updated 22 Dec 2026")
    assertEquals(listOf("Most used: Battle Data · updated 22 Dec 2026"), tipsSources(emptyList(), live, null)) // never Smogon and live in one card
}
```
`usageBrainFor` is the same lookup set-up as `BrainFixtures.usageBrain` (the test lives in another package; build the context inline).

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.brainui.TipsCardLogicTest" --console=plain`
- [ ] **Step 3: Implement the card.** Keep `ExpandHeader("Tips for this slot", …)` and the `SlotTipsCard(` name (guard). Check it by eye in the preview at 360 dp and 1.3×: every row min 48 dp, nothing clipped, RTL mirrored.
- [ ] **Step 4: Run Step 2 plus `EditorBrainLogicTest` (plan 1's `useAll` tests), `app.pokihelp.feature.teams.page.TeamPageLogicTest`, `MostUsedTest`, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/feature/teams/brainui app/src/test/java/app/pokihelp/feature/teams/brainui/TipsCardLogicTest.kt
git commit -m "Set builder: tips card with the popular set, tournaments, swaps with gains, top 3 and sources"
```

---

### Task 12: Full gate and pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit).

- [ ] **Step 1: Run the full gate on `redesign` after all merges** (plan 2 Tasks 1–11 and plan 1 Task 7, plan 1's own gate)

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes; the debug APK builds; lint has no new errors or warnings against the baseline the redesign branch holds now. A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards**

`git diff <plan-2-start> -- app/src/test` shows no change to the guards in Global Constraints, except `LiveEverywhereTest.passiveSurfacesDoNotFetch` (Task 2). Every test this plan names as changed on purpose appears in exactly one task's commit body.

- [ ] **Step 3: Pictures on the emulator**

1. Install: `adb install -r app\build\outputs\apk\debug\app-debug.apk`; start: `adb shell am start -n app.pokihelp/.MainActivity`.
2. Paste a Doubles team with Farigiraf (Trick Room, Imprison, Psychic, Protect; Armor Tail) and Clawitzer (Water Pulse, Dark Pulse, Dragon Pulse, Aura Sphere; Mega Launcher), plus 2 others.
3. Open each one's sheet and expand "Tips for this slot". Capture the popular set, the tournament block (Farigiraf), the moves section with one "Show 3 options" open, and the footer: `adb exec-out screencap -p > <scratchpad>\sb2\<mon>-<part>.png`. Clawitzer shows "No usage data for this Pokémon yet" unless its live sets arrived; say which.
4. Lock one Farigiraf move with Keep, tap "Use all", and capture that the locked move stayed.
5. Repeat step 3 for Farigiraf in dark mode, at 360 dp and at 1.3× text (as in phase 1 Task 11), then reset every setting.

- [ ] **Step 4: Report** what changed, the before and after brain timings (Task 10), the tests changed on purpose (per task), the test and lint counts, and the pictures. Don't claim a setup was checked if its picture was not taken. Leave the debug APK path in the report.
