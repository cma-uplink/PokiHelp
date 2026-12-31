# One builder Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One button replaces the nine team tools: build, improve and tune a team with one plan, one score, locks, and always a best pick, several alternatives and the player's own choice.

**Architecture:** `TeamBuilder` (`core/domain/builder/BuilderApi.kt`, already written) is the only thing screens talk to. Behind it, thin adapters use the brain's tested engines. `feature/builder` holds the new screens. The parts are built at the same time against that contract, then joined; the old screens go in the last task.

**Tech Stack:** Kotlin, Jetpack Compose, coroutines, kotlinx.serialization, JUnit, Robolectric/Roborazzi. No new library.

**Spec:** `docs/superpowers/specs/2026-12-29-one-builder-design.md`

**Release:** one release, 0.53.0, instead of the three in the spec. The three parts are built side by side, so splitting them would only add two more rounds of full checks and throwaway screens. If Perish Song or both speed modes are not good enough, that style is hidden and the rest ships ("Styles that a release cannot build yet are not shown").

## Global Constraints

- Every shown score is `TeamBrain.score`. `estimate` only ranks candidates. Never a predicted win percentage; "beats 16 of the top 20".
- Time limits of the calculations are never raised (`IMPROVE_BUDGET_MS`, `GAP_TOTAL_MS`, `FIX_BUDGET_MS`, `FIT_BUDGET_MS`, search budgets). The calibration margin of 10 is never lowered.
- A locked thing never changes, on any path. `ChangeLimit` is a hard limit. The main Pokémon and the only speed setter never go without asking.
- `Change.apply` works on a slot as it is; the ticked set is scored exactly.
- Work off the main thread, with progress, cancellable. Existing `checkCancel` pattern.
- Every tappable thing 48 × 48 dp; 320 dp, landscape, tablet, font 2.0, dark, Reduce motion. Use the design system's components and the look of 0.52.0 (`docs/design-0.51-progress.md`); no new visual language.
- Plain words. No shorthand without explanation, no pro players' names, no "%" for live data (ranks only).
- Commits end with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`. Never commit `app/src/test/resources/battledata/live-doubles-top20.json`. No push by task workers.
- Tests during a task: only the task's own classes and the touched engine's classes. The full suites run once after the join.

## Review Focus

1. A team with every member locked, or all six locked but one move: the builder says nothing can change, it does not loop or show an empty page. (Task 1)
2. Species changed on a slot by any existing path (picker, paste, undo): old locks must not stay on the new Pokémon. (Task 1)
3. A saved team or backup from 0.52.0 without `locks` and `main`, and one with a main Pokémon no longer on the team: loads, main falls back to the Mega. (Task 1)
4. No usage data (offline first start) and Singles: choices still come, without partner-only kinds in Singles. (Task 2)
5. Team edited while the builder runs, rotation or process death on a step: no stale result is applied; the step comes back. (Tasks 3 and 4)

---

### Task 1: Locks, limits and Improve

**Files:**
- Create: `core/domain/builder/LockGuard.kt`, `BuilderChecks.kt`, `BuilderImprove.kt`, `BuilderTune.kt`
- Modify: `core/data/TeamsStore.kt` users that change a slot's species or copy it (`TeamEditorViewModel.kt`, `CollectionLogic.kt`, `PickerScoreCache.kt`, backup and share code); `TeamImprover.kt`, `CheckGaps.kt`, `FitTeam.kt`, `WorstMatchups.kt` only where a lock or limit has to reach inside a search
- Test: `core/domain/builder/LockGuardTest.kt`, `BuilderChecksTest.kt`, `BuilderImproveTest.kt`, `core/data/SlotLocksTest.kt`

**Interfaces:**
- Consumes: `BuilderApi.kt`; `improveTeam`, `GapCheck`, `FixSearch`, `fitTeam`, `wholeFit`, Optimize vs meta (`core/domain/pro/prep/MetaSpread.kt`, `MetaMoves.kt`), `matchupFacts`, `diffReasons`.
- Produces:
  - `class LockGuard(data: GameData, start: List<TeamSlot>, mainSlot: Int?, setters: Set<Int>, limit: ChangeLimit)` with `fun allows(next: List<TeamSlot>): Boolean`, `fun restore(next: List<TeamSlot>): List<TeamSlot>` (puts locked details back), `val frozen: Set<Int>` (Pokémon that must stay)
  - `fun mainSlotOf(data: GameData, slots: List<TeamSlot>, main: String?): Int?`
  - `fun builderCheck(brain: DefaultTeamBrain, r: BuilderRequest): BuilderCheck`
  - `fun builderImprove(brain: DefaultTeamBrain, r: BuilderRequest, cancel, onProgress): BuilderResult`

- [ ] **Step 1: failing tests for the saved format.** `SlotLocksTest`: a team JSON without `locks`/`main` decodes to `SlotLocks.NONE`/`null`; a round trip keeps them; changing the species through `TeamEditorViewModel.onSpecies` clears `locks` and `keep`; clearing and Undo brings both back; backup export and import keep them; the share text and share code do not contain them.
- [ ] **Step 2: failing tests for the guard.** For each lock kind (Pokémon, move, item, ability, nature, points) × each task (BETTER, META, FIX, TUNE): on the owner's team from `ImproveOwnerTeamTest`, no returned change, option or choice alters the locked thing. A detail lock also keeps the species. A Pokémon lock keeps the Mega Stone and lets the rest be tuned.
- [ ] **Step 3: failing tests for limits.** SETS never changes a species; FEW swaps at most 2 Pokémon counted over `changes`; the main Pokémon and the only speed setter stay under ANY as well; everything locked gives no changes and a `verdict` that says so.
- [ ] **Step 4: failing tests for the check.** Same item locked on two members, a locked move the Pokémon can't learn, two locked Mega Stones: one `LockConflict` each, naming the Pokémon. Style Tailwind on a Trick Room team with SETS: `StyleNeed` with `swaps > 0`, `allowed.limit` high enough, `kept.style == ANY`. A style the team already has: null.
- [ ] **Step 5: implement** the guard, the check and the four tasks. BETTER = Improve team + Check gaps' findings as one list; META = the same with the foes' weights on `foes` when picked by hand (the grade stays the normal one, `beaten` filled); FIX = `choice` from `TeamBuilder.choose` plus set-only fixes as changes; TUNE = Fit whole team and Optimize vs meta merged into one best set per member, never two answers. The stated `gain` of each change is its real share in the end score.
- [ ] **Step 6: run** `LockGuardTest`, `BuilderChecksTest`, `BuilderImproveTest`, `SlotLocksTest`, `TeamImproverTest`, `ImproveSearchTest`, `ImproveOwnerTeamTest`, `CheckGapsTest`, `FitTeamTest`, `FitOneJudgeTest`, `VgcSanityTest`. Expected: all pass. Commit.

### Task 2: The three-part choice

**Files:**
- Create: `core/domain/builder/BuilderChoices.kt`, `HelpKinds.kt`, `OwnChoice.kt`
- Test: `core/domain/builder/BuilderChoicesTest.kt`, `OwnChoiceTest.kt`

**Interfaces:**
- Consumes: `BuilderApi.kt`; `GuidedBuild` (`weakSpots`, `picks`, `needs`), `SwitchInModel`, `switchLoops`, `TeamSearch.rankSlot`, `fillGaps`, `whyNot`, `matchupFacts`, `pickFit`, `answerGaps`.
- Produces: `fun builderChoose(brain: DefaultTeamBrain, r: BuilderRequest, place: Int?, cancel): BuilderChoice`, `fun builderOwnChoice(brain: DefaultTeamBrain, r: BuilderRequest, speciesId: String, place: Int?, cancel): OwnVerdict`

- [ ] **Step 1: failing tests for the kinds.** Mega Pinsir with Thrash and Quick Attack kept, problem Rock: Swampert is among the best pick and the first three alternatives; the shown list has at least three different `HelpKind`s when the pool has them; a pick with neutral damage that survives and knocks the attacker out is HITS_BACK; a pick that would not take the hit but beats the carriers is THREATENS; Wide Guard, redirection and Intimidate are BLOCKS. No pick names a blocked move (priority under Psychic Terrain, Fake Out into Ghost).
- [ ] **Step 2: failing tests for the lists.** Mega Camerupt: at least one of Pelipper, Dragonite, a Grass type or Hisuian Decidueye among best and shown alternatives. Every pick has at least one good line and, when `gain < 0` or a new shared weakness appears, at least one catch. `betterWhen` set on every alternative, `betterAt`/`worseAt` not both empty. Fewer than four useful picks: `shortBecause` set. "Not for me" (a `Block` for the team) removes the pick and the next one takes its place. `ownedOnly` holds. Singles: no BLOCKS by redirection or Wide Guard.
- [ ] **Step 3: failing tests for the own choice.** Charizard beside Mega Pinsir: RISKY, a catch about Rock 4× with a spread move hitting both, a catch about Electric, a good line about Fire or Steel. Swampert there: GREAT. A blocked Pokémon chosen by hand still gets a verdict. Already on the team: `impossible` set. A good core member in the wrong speed mode: CATCH, not RISKY.
- [ ] **Step 4: implement.** Candidates once per place (gap filler, team search, live teammates of the main Pokémon), rough order by estimate, the leaders by full score, then spread over the kinds: best first, then the best of each other kind, then the rest. The limits between GREAT, CATCH and RISKY are decided from facts, not from the grade alone: shared 4× or double weakness that top foes carry, speed plan clash, lost job.
- [ ] **Step 5: run** both new classes with `GuidedBuildTest`, `WhyNotTest`, `TeamSearchTest`, `BlockRulesTest`. Expected: all pass. Print the choices of the four example teams of the spec and read them as a player; fix what a player would laugh at. Commit.

### Task 3: Pop-up, results and choice screens

**Files:**
- Create: `feature/builder/BuilderSheet.kt` (the pop-up), `BuilderViewModel.kt`, `BuilderResultPage.kt`, `ChoiceCards.kt`, `OwnChoiceSheet.kt`, `LocksSheet.kt`, `FakeTeamBuilder.kt` (test sources)
- Test: `feature/builder/BuilderViewModelTest.kt`, `BuilderSheetTest.kt`, `BuilderResultTest.kt`, `screenshots/BuilderScreenshotTest.kt`

**Interfaces:**
- Consumes: `TeamBuilder` only.
- Produces:
  - `@Composable fun BuilderSheet(request: BuilderRequest, data: GameData, styles: List<BuilderStyle>, onStart: (BuilderRequest) -> Unit, onDismiss: () -> Unit)`
  - `class BuilderViewModel(builder: Flow<TeamBuilder>, …)` with `val ui: StateFlow<BuilderUi>`, `start(BuilderRequest)`, `tick(Int)`, `notForMe(speciesId, NotForMe)`, `own(speciesId)`, `keepLooking()`, `cancel()`, and `fun chosen(): List<TeamSlot>`
  - `@Composable fun ChoiceCards(choice: BuilderChoice, data: GameData, onAdd: (BuilderPick) -> Unit, onNotForMe: (BuilderPick, NotForMe) -> Unit, onOwn: () -> Unit)` — Task 4 uses it as is
  - `enum class NotForMe { DISLIKE, NOT_OWNED, WRONG_STYLE }`
- [ ] **Step 1: failing tests.** The pop-up shows the five choices with their one-line help; on an empty team the first reads "Build me a strong team", Fix and Tune are dimmed with a reason; styles not passed in are not shown; a `LockConflict` shows before any search; a `StyleNeed` offers exactly "Allow it" and "Keep the style". Ticking off a change shows the score of exactly the rest (`scoreOf`), "…" while it is worked out, never the old number. A team edited meanwhile: nothing is applied, one line says so. One Undo takes everything back. All off: Apply is hidden.
- [ ] **Step 2: implement**, using `SheetHeader`, `EngineParts`, `ImproveSheet`'s and `MatchupFixSheet`'s pieces. Result page: old and new grade, "now beats", "gives up", then the changes with ticks, then "More you could do".
- [ ] **Step 3: pictures** at 393 dp light and dark, 320 dp with font 2.0, tablet: pop-up, empty team, result, nothing better, choice, compared with the best pick, own choice risky, locks, style need, conflict. Look at every picture; fix clipped or doubled texts. Commit.

### Task 4: Building around a Pokémon

**Files:**
- Create: `core/domain/builder/BuildSteps.kt`, `BuilderFinish.kt`, `feature/builder/BuildPage.kt`, `BuildViewModel.kt`, `BuildSteps*.kt` parts, `BuildDraft.kt`
- Test: `core/domain/builder/BuildStepsTest.kt`, `BuilderFinishTest.kt`, `feature/builder/BuildViewModelTest.kt`, `BuildDraftTest.kt`, `screenshots/BuildScreenshotTest.kt`

**Interfaces:**
- Consumes: `GuidedBuild` (`anchorSlot`, `cover`, `weakSpots`, `needs`, `autoRest`), `TeamSearch.run`, `BestSix` (three kinds of teams), `TeamBuilder.choose`; from Task 3 `ChoiceCards` (a local stand-in with the same signature until the join).
- Produces: `fun builderStep(brain, r, step, cancel): StepView`, `fun builderFinish(brain, r, cancel, onProgress): FinishedTeams`, `@Composable fun BuildPage(data: GameData, around: String?, onOpenTeam: (String) -> Unit, nav: TeamPageNav)`

- [ ] **Step 1: failing engine tests.** Mega Pinsir: SPEED offers Tailwind, Trick Room, both and neither with `firstAfter` counted against the real speeds, exactly one `advised`; STOPS lists Rock first and only types top foes carry; `formNote` set. FINISH keeps every lock and gives points a purpose line per member. `finish` on an empty team gives up to three teams, any two sharing at most three members, `fewer` set when under three; `ownedOnly` holds; the main Pokémon is on all of them.
- [ ] **Step 2: failing screen tests.** Skip, back, "Finish it for me" on every step; a pick changes what the next step says; leaving and coming back resumes; an old `GuidedDraft` opens as a new draft with the same team and nearest step; saving gives a team with `main` set.
- [ ] **Step 3: implement** engine and screens; one step per page with the progress ruler of today's step by step page.
- [ ] **Step 4: run** the new classes with `GuidedBuildTest`, `GuidedDraftTest`, `BestThreeTest`; pictures as in Task 3; commit.

### Task 5: Both speed modes and Perish Song

**Files:**
- Modify: `core/domain/brain/SpeedPlan.kt`, `GamePlan.kt`, `TeamScorer.kt`, `TeamSearch.kt`, `BrainApi.kt` (`Role`), `PickFit.kt`
- Create: `core/domain/brain/PerishSong.kt`
- Test: `core/domain/brain/DualModeTest.kt`, `PerishSongTest.kt`

**Interfaces:**
- Produces: `TeamStyle.BOTH`, `TeamStyle.PERISH_SONG`, `Role.PERISH_SONG`, `Role.TRAP`; `fun buildableStyles(brain: DefaultTeamBrain, main: String?): List<BuilderStyle>`; `SearchConstraints.styles` accepts both new styles.

- [ ] **Step 1: failing tests for both modes.** A team with a Tailwind setter, a Trick Room setter, two fast and two slow attackers: styles contain BOTH, the game plan names a four for each mode, the speed part is judged per mode with those four. The same team without slow attackers is not BOTH. Every score of a team that is not BOTH or PERISH_SONG stays exactly as before (compare the owner's teams and the tournament teams of the calibration test).
- [ ] **Step 2: failing tests for Perish Song.** Singer, trapper (Shadow Tag, or a trapping move with switching stopped) and two that stall (Protect, Fake Out, redirection): style found, plan line in plain words with the three turns. A singer without a trapper is not the style. `buildableStyles` leaves PERISH_SONG out when the data has no legal singer and trapper.
- [ ] **Step 3: implement**; the calibration test and its margin of 10 stay as they are and pass.
- [ ] **Step 4: run** the new classes, `TeamBrainTest`, `VgcSanityTest`, `TeamSearchTest`, the calibration classes. Commit.

### Task 6: Join, remove the old tools, release

**Files:**
- Create: `core/domain/builder/DefaultTeamBuilder.kt`
- Modify: `TeamPage.kt`, `SummaryTab.kt`, `SummaryBlocks.kt`, `TeamMenu.kt`, `ScoreDetailsPage.kt`, `TeamsScreen.kt`, `PokiHelpAppUi.kt`, `Routes`, the Dex button, `MatchLogScreen.kt`, `MetaCheck`, the slot editor's tools, the tour, Rules guide texts
- Delete: the old screens (`ImproveSheet`, `GapsSheet`, `FitWholeTeam`, `MatchupFixSheet`, `BestSixScreen`, `GuidedBuildScreen`, `SuggestPokemon`, `OptimizeTeam`'s page) with their view models, tests and pictures, once nothing uses them. The engines stay.

- [ ] **Step 1:** merge the task branches; `DefaultTeamBuilder(brain)` calls the four engine entry points and checks each answer with `LockGuard`.
- [ ] **Step 2:** one button on the Summary tab and the Teams page; every old way in opens the builder with the question filled in; old routes (`best_six`, `guided`) still open the new page.
- [ ] **Step 3:** a test that no screen offers an old tool name; every way in opens the builder with the right task.
- [ ] **Step 4:** full logic tests, pictures and boards, each once, at the same time where memory allows. Boards of removed screens go; a list of them goes in the changelog notes for the owner.
- [ ] **Step 5:** judge it as a player on the four example teams on the emulator; send pictures; version 0.53.0, changelog, R8 release build check, merge, tag.

## Rulings during the build

- A suggestion that makes a team "both modes" shows that team's new real score, so it may rank lower than before. Scores of teams that are neither new style stay identical (254 teams compared). (Task 5)
- Watch in the full run: `FitTeamTest` c and f are sensitive to a busy PC (f also fails there on the unchanged base).
- Before release: time "Finish it for me" on the emulator; check that asking twice inside the time limit gives the same teams.
