# Pair judge (0.48.0) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Judge teams on how pairs play together, who really gets brought, more than one foe set, and what happens when the plan is stopped.

**Architecture:** A new deterministic 2v2 model (`PairBattle`) reads a cached damage table. `TeamScorer` gains a Pair play part. Searches rank on a cheap score that estimates it; every score a screen shows is the full one. `BattlePlanner` picks leads with the same model, so all screens agree.

**Tech Stack:** Kotlin, JUnit4, existing calc and brain. No new library.

**Spec:** `docs/superpowers/specs/2026-12-28-smarter-team-engines-design.md`, "Release 1". Releases 2 and 3 get their own plans once this one is merged, because their interfaces depend on it.

## Global Constraints

- Start from `redesign` after `setsense` (0.47.3) is merged: `setProblems(data, slot): List<String>` must stay empty for every proposed set.
- One judge: `TeamScorer` and `gradeOf` produce every shown score. A cheap score is never displayed.
- Never show a predicted win percentage. Foe leads are called "likely leads".
- Best 6 keeps its current time budget. The Summary score of an already seen team takes no longer than today.
- Foe variants need an item share of at least 15%. Text form: "with Choice Scarf (22% of sets)".
- "Rarely brought" means under 15% of the top teams.
- Mechanics come from existing helpers (`effectivePriority`, `fakeOutTargets`, `PRIORITY_BLOCKERS`, `hitChance`, `duelWeather`), never from new copies.
- Never raise a time limit or lower `CALIBRATION_MARGIN` (10.0) to make a test pass.
- Gradle only through `gradle-slot.sh`. CRLF files. Commits end with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.
- Tests live in `app/src/test/java/app/pokihelp/core/domain/brain/`, sources in `app/src/main/java/app/pokihelp/core/domain/brain/`.

## Review Focus

1. A team with fewer than 4 filled slots, or a member with no moves: scores without a crash, and Pair play uses the members there are. (Task 2)
2. A lead of two support Pokémon with no attacks: the battle ends after three turns with a low value, never a division by zero. (Task 1)
3. Singles: no Pair play part, and totals still sum to 100. (Task 2)
4. Live ranks missing, or a species with no usage row: the threat keeps its one set and its weight. (Task 4)
5. The user edits the team while the score is computing: the work cancels and no stale grade shows. (Task 2)

---

### Task 1: The 2v2 model

**Files:** Create `PairBattle.kt`; Test `PairBattleTest.kt`

**Interfaces:**
- Consumes: `Member`, `bestDuelHit`'s calc path, `duelSpeed`, `duelWeather`, `hitChance`.
- Produces:
```kotlin
enum class PlanStop { NONE, SETTER_TAUNTED, SETTER_KO }
data class PairOutcome(val value: Double, val myHp: Double, val foeHp: Double, val turns: List<String>)
class PairTable(data: GameData, cap: Int = 60_000)          // thread-safe LRU of mean damage share by (attacker slot, target slot, move, weather, spread, intimidated)
class PairBattle(data: GameData, table: PairTable) {
    fun play(mine: List<Member>, foes: List<Member>, stop: PlanStop = PlanStop.NONE, explain: Boolean = false): PairOutcome
}
```

Rules the tests fix: three turns; `value` is 0 to 1 and 0.5 for a mirror; `value = 0.5 + 0.5 * (myHp - foeHp)` with the HP sums as shares of two full Pokémon, then ±0.05 for holding speed control after turn 3, clamped. Each side picks the joint action with the best result for that turn against the other side's best plain attacks. Ties break by move id, then slot, so the result never varies.

- [ ] **Step 1: Write failing tests** using `BrainFixtures` / `MetaBrainFixture.usualSets`:
  - `mirrorIsEven`: the same two members on both sides gives `value == 0.5` within 1e-9.
  - `swappingSidesMirrorsTheValue`: `play(a, b).value + play(b, a).value == 1.0` within 1e-9 for 20 seeded pairs.
  - `doubleTargetKosWhatOneHitCannot`: two attackers that each deal 50 to 99% to one foe remove it on turn 1.
  - `fakeOutProtectsTheSetter`: Incineroar + Farigiraf sets Trick Room into Fake Out-able foes and scores above the same pair with Fake Out replaced by a status move.
  - `fakeOutDoesNothingIntoGhostOrArmorTail`.
  - `followMeTakesSingleTargetHitsNotSpread`.
  - `spreadDamageIsReducedWithTwoTargets`: 75% of the single-target table value.
  - `trickRoomReversesOrderFromTheNextTurn`.
  - `protectIsNotUsedTwiceInARow`.
  - `focusSashHoldsAtOneHpOnce`.
  - `twoSupportsWithNoAttacksFinish`: no exception, `value in 0.0..1.0`.
  - `tauntedSetterNeverSetsUp`: with `SETTER_TAUNTED` no Trick Room or Tailwind; Mental Herb and Prankster-into-Dark immunity respected.
- [ ] **Step 2: Run** `testDebugUnitTest --tests app.pokihelp.core.domain.brain.PairBattleTest`. Expected: compile failure.
- [ ] **Step 3: Implement** the interface above. Turns read only `PairTable`; no calc call inside the turn loop once the table is warm.
- [ ] **Step 4: Run again.** Expected: 12 passed.
- [ ] **Step 5: Add `pairBattleIsFast`**: 10,000 warm plays; print the time and assert under 2 s. Run; expected PASS.
- [ ] **Step 6: Commit** "Brain: a 2v2 model for how pairs play".

### Task 2: Pair play in the score, bring 4 rates

**Files:** Modify `Weights.kt`, `TeamScorer.kt`, `DefaultTeamBrain.kt`, `BrainApi.kt`, `BattlePlanner.kt`, `TeamSearch.kt`, `BestSix.kt`, `GapFiller.kt`, `FitTeam.kt`, `BrainHub.kt`; Create `PairPlay.kt`; Test `PairPlayTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces:
```kotlin
Part.PAIR_PLAY("Pair play")
class PairPlay(private val battle: PairBattle, private val teams: List<List<Member>>) {
    fun likelyLeads(foes: List<Member>): List<List<Member>>   // at most 2, by BattlePlanner's lead value
    fun bestLead(four: List<Member>, foes: List<Member>): Pair<List<Member>, PairOutcome>
    fun value(team: List<Member>): Double                      // 0..1, mean over teams, cached by member-set key
    fun bringRates(team: List<Member>): Map<String, Double>    // species id to share of teams it is brought to
}
fun TeamScorer.score(members: List<Member>, explain: Boolean = true, deep: Boolean = true): TeamScore
const val RARELY_BROUGHT = 0.15
```

`deep = false` gives Pair play its maximum times the Top teams ratio, as the estimate. Only these use it: `TeamSearch`'s beam and local search, `BestSix`'s inner loops, `GapFiller`'s first pass, `FitTeam.cheap`. Each then rescores its best 12 with `deep = true` and orders by that.

- [ ] **Step 1: Write failing tests**
  - `partsSumTo100` for Doubles at Top 10, 20, 50, for Singles, and with no meta teams; `partMax(PAIR_PLAY)` is 0 in the last two.
  - `everyShownScoreIsDeep`: for the owner team and 3 anchors, `BestTeam.score.total`, `brain.score(slots).total` and the Improve/Fit/Check gaps "after" totals are equal within 1e-9.
  - `planAndScoreAgreeOnTheLead`: `BattlePlanner.bringFour(...).lead` is `PairPlay.bestLead`'s pair for that four.
  - `rarelyBroughtMemberIsNamed`: a team with a member in no best four gets a reason with key `rare:<id>` and text "Rarely brought: Name, 0 of N top teams"; N is the real count.
  - `fewerThanFourMembersScore`: 1, 2 and 3 members, and a member with no moves, score without an exception.
  - `scoringStopsWhenCancelled`: a throwing `checkCancel` passed through `bringFour` and `metaCheck` propagates and caches nothing.
- [ ] **Step 2: Run** the class. Expected: compile failure.
- [ ] **Step 3: Implement.** Start the split at Pair play 8, taking 4 from Top teams, 2 from Turn-1 support and 2 from Spread moves. `gradeOf`'s S rule keeps reading Top teams.
- [ ] **Step 4: Run** `PairPlayTest`, `TeamScorerTest`, `BestSixGradeTest`, `TopNConsistencyTest`, `FitOneJudgeTest`. Expected: all pass. A golden number that moves because of the new part is updated with its new value listed in the report; a changed pick is examined, not just updated.
- [ ] **Step 5: Commit** "Score: Pair play and how often each member is brought".

### Task 3: Plan B

**Files:** Create `PlanB.kt`; Modify `TeamScorer.kt` (speed control part), `GamePlan.kt`; Test `PlanBTest.kt`

**Interfaces:**
- Consumes: `PairBattle.play(stop = …)`, `PairPlay`.
- Produces: `data class PlanBResult(val setter: Member, val stop: PlanStop, val before: Double, val after: Double, val stillBeats: Int, val of: Int)` and `fun planB(play: PairPlay, scorer: TeamScorer, team: List<Member>): PlanBResult?` (null with no speed setter). The worse of the two stops is returned.

- [ ] **Step 1: Write failing tests**
  - `noSetterNoPlanB`: returns null and costs nothing.
  - `secondSetterSoftensTheDrop`: adding a second Trick Room setter lowers `before - after`.
  - `mentalHerbStopsTaunt`: the setter with Mental Herb never returns `SETTER_TAUNTED` as the worse stop.
  - `lineNamesTheSetterAndCount`: text is "If Farigiraf is Taunted: your best four still beat 11 of the top 20" in form, with counts recomputed in the test from the scorer's cells.
  - `costIsCapped`: at most 3 of Speed control's points.
- [ ] **Step 2: Run.** Expected: compile failure.
- [ ] **Step 3: Implement**; the Game plan card shows the line under the win condition's ▾.
- [ ] **Step 4: Run** `PlanBTest`, `TeamCoachTest`. Expected: pass.
- [ ] **Step 5: Commit** "Score: what is left when the speed plan is stopped".

### Task 4: More than one set per foe

Independent of Tasks 1 to 3, so it can be built beside them.

**Files:** Create `FoeVariants.kt`; Modify `DefaultTeamBrain.kt` (`member`), `MatchupGrid.kt`, `feature/teams/page/ThreatsTab.kt`, `feature/prep/VsMetaWords.kt`; Test `FoeVariantsTest.kt`

**Interfaces:**
- Produces:
```kotlin
data class FoeVariant(val member: Member, val share: Double, val itemId: String?)
const val VARIANT_MIN_SHARE = 0.15
fun foeVariants(data: GameData, top: TeamSlot, usage: SlotUsage?): List<FoeVariant>   // top set first, at most 3, shares sum to 1
fun beatsShare(cells: DoubleArray, variants: List<FoeVariant>): Double
```
Items that make a variant: `choicescarf`, `choiceband`, `choicespecs`, `focussash`, `assaultvest`, `lifeorb`, `covertcloak`, `mentalherb`, the resist Berries, and another Mega Stone of the species. A variant must pass `setProblems`; Assault Vest replaces status moves with the next most used attacks.

- [ ] **Step 1: Write failing tests**
  - `noUsageKeepsOneSet`: null usage gives one variant with share 1.0, equal to `top`.
  - `itemsUnder15PercentAreIgnored` (0.149 out, 0.15 in).
  - `sharesSumToOne` and `atMostThree` over the Top 50.
  - `everyVariantIsCoherent`: `setProblems` empty over the Top 50.
  - `scarfTurnsAWinIntoALoss`: a faster attacker loses only to the Scarf variant; the cell is the weighted mean, strictly between 0 and 1.
  - `oneVariantMatchesToday`: with a single variant every cell equals the 0.47.3 value.
- [ ] **Step 2: Run.** Expected: compile failure.
- [ ] **Step 3: Implement.** The cell becomes the weighted mean. Code that reads a cell as `>= 1.0` or `== 0.0` (grep `cells`, `v(`, `cellsOn`) moves to two shared helpers in this file: `fun beats(cell: Double) = cell >= 0.75` and `fun loses(cell: Double) = cell <= 0.25`.
- [ ] **Step 4: Add the text.** Threats tab and Vs meta rows show "Beats 78% of its sets" and "Loses to Choice Scarf (22% of sets)" only when variants disagree. Record goldens for the row in light, dark and 1.3× font.
- [ ] **Step 5: Run** `FoeVariantsTest`, `MatchupGridTest`, `DuelCache` users, `VgcSanityTest`. Expected: pass.
- [ ] **Step 6: Commit** "Foes: judged on their common sets, not one".

### Task 5: Calibrate and check as a player

**Files:** Modify `Weights.kt`, `ScoreCalibrationTest.kt`; Test `VgcSanityTest.kt`

- [ ] **Step 1: Record the baseline** gap (top mean minus control mean) at Top 10, 20 and 50 on the commit before Task 1.
- [ ] **Step 2: Sweep** Pair play at 0, 4, 6, 8, 10 and 12, taken from Top teams, Turn-1 support and Spread moves in a 2:1:1 ratio, never below 0. The sweep reuses one `PairTable` and finishes in about a minute per Top N.
- [ ] **Step 3: Choose** the highest weight whose gap is at least the baseline at all three sizes. When none qualifies, set it to 0 and keep it as a tie-breaker and a reason. Write the table into the `Weights.kt` comment.
- [ ] **Step 4: Tighten** `ScoreCalibrationTest`: assert the gap is at least the recorded baseline minus 0.5 for each size, alongside the existing margin.
- [ ] **Step 5: Print** Best 6, Build around (Mega Camerupt, Regigigas, Kingambit, Dragapult, Pelipper) and Improve for the owner's team, before and after. Read every pick as a player would. A pick that breaks a sense rule gets a `VgcSanityTest` case and a fix.
- [ ] **Step 6: Commit** "Score: calibrated Pair play".

### Task 6: Release 0.48.0

- [ ] **Step 1:** Full `testDebugUnitTest`, `lintDebug` and `recordRoborazziDebug`; 0 failures, no new lint warnings; look at every changed golden.
- [ ] **Step 2:** Compare Best 6 and Summary times with 0.47.3 on the emulator; neither slower beyond run-to-run noise.
- [ ] **Step 3:** Changelog and version, `assembleRelease`, sign with the debug key, install, open Best 6, Build around and Summary, check `adb logcat -b crash` is empty.
- [ ] **Step 4:** Merge to `main`, tag `v0.48.0`, push, wait until the release is published, send pictures.
