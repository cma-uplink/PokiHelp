# Team advice 0.15.0 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. Commit after every task (and more often inside long ones), keep the progress list in the task's own commit messages, and resume from the last commit after any stop: never restart a task from scratch.

**Goal:** Release 0.15.0, "suggestions that make sense": every suggestion and check on the team page reads one shared picture of what the team already covers (`NeedsCheck`), a change counts only when it adds something new, and each one names what it fixes, for whom, and its cost in Champions currency, in plain words. The second Fire move scores zero and is never shown.

**Architecture:** A pure-Kotlin needs check in `core/domain/brain/needs/` (jobs, team style, answers to top threats, knock-out targets, Speed tiers from real spreads, attack mix, item jobs) is worked out once per analysis and kept by the team page's `AnalysisCache`, so an edit redoes only the Pokémon that changed. A suggestion engine in `core/domain/brain/advice/` builds candidate changes (moves, abilities, Stat Points, teammates through `GapFiller.rank`), values each one by diffing two needs checks, costs it in VP, ranks it by the spec's group / cost / kind / value order and proves it with `settledAnalysis` before showing it. The team page shows checks 4.1 to 4.6, the style, the Fix it sheet and Before and after (from branch t2a) on top of it; the duel judge is t2b's turn-by-turn one with a start-HP input.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, DataStore Preferences, JUnit 4, kotlinx-coroutines-test; the data pipeline is TypeScript run with `tsx --test`. Nothing new is added.

**Spec:** `docs/superpowers/specs/2026-12-16-team-advice-design.md` (sections 2, 3 except item suggestions, 4.1 to 4.6, 7, 8 "0.15.0", 10). Owner ruling since: a win that needs the team's own Trick Room or Tailwind is a soft answer, labelled "with your Trick Room up" (or "with your Tailwind up"); it is never hard.

## Global Constraints

Copied from the spec; every task obeys them.

- **Jobs and credits (2.1):** Fake Out 1; Follow Me, Rage Powder 1 / Lightning Rod, Storm Drain 0.5; Tailwind 1 (Prankster noted); Trick Room 1 with 2 or more slow members (base Speed 60 or less, setter included), else 0.5; Paralysis (Thunder Wave, Nuzzle, Glare, Stun Spore, Zap Cannon) 0.5; Slows both foes (Icy Wind, Electroweb, Bulldoze) 1; Slows one foe (Rock Tomb, Low Sweep, Scary Face, Mud Shot, Pounce, Drum Beating, Syrup Bomb, String Shot, Cotton Spore) 0.5; Moves first (any attack with priority above 0 except Fake Out; Grassy Glide only for a grounded user with a Grassy setter on the team; Gale Wings Flying moves) 0.5; Faster itself (Choice Scarf; Unburden with a consumable; Chlorophyll, Swift Swim, Sand Rush, Slush Rush, Surge Surfer with the matching setter on the team) 0, the weather abilities 1 for a Weather style; Switch-out move (U-turn, Volt Switch, Flip Turn, Parting Shot, Chilly Reception, Shed Tail, Teleport) 1; Intimidate 1, a Mega whose base form has it 0.5 ("until it Mega Evolves"); Hits both foes (damaging spread move, Doubles only) 1, 0.5 if it also hits a partner that is not immune; Sets weather (Drought, Drizzle, Sand Stream, Snow Warning, a Mega's too) 1 / (Sunny Day, Rain Dance, Sandstorm, Snowscape, Chilly Reception) 0.5; Sets terrain (four Surges) 1 / (four terrain moves) 0.5; Screens (Reflect, Light Screen; Aurora Veil only with snow from the team) 1; Healing (Recover, Roost, Soft-Boiled, Slack Off, Milk Drink, Synthesis, Moonlight, Morning Sun, Strength Sap, Wish, Life Dew, Heal Pulse, Pollen Puff, Hospitality, a Grassy setter) 1 / (Draining Kiss, Drain Punch, Giga Drain, Horn Leech, Leech Life, Matcha Gotcha) 0.5; Buys a safe turn (Fake Out, Follow Me, Rage Powder, Spore, Sleep Powder, Yawn, Encore, Wide Guard, Quick Guard on a teammate of a turn spender) 1; Stops a foe (Taunt, Encore, Will-O-Wisp, Snarl, Throat Chop, Imprison, Haze, Clear Smog, Disable, Spore, Sleep Powder, Yawn) 1. A turn spender: Trick Room, Tailwind without Prankster, a move in `SETUP_MOVES`, Shell Smash. Speed control counts modes with credit 1 or more (two half-credit sources of one mode make 1). Protect is counted per member.
- **Style order (2.4):** Perish trap (Perish Song and Shadow Tag, Arena Trap, Mean Look or Block); Trick Room (a setter and 2 or more slow members with 3 attacks or a set-up move); Weather (a setting ability and weather use `Member.uses` of 1.0 or more by members other than the setter); Tailwind (a setter); Bulky set-up (a set-up move plus screens, redirection or a second set-up member); Hyper offense (4 or more members with 3 attacks, no screens, no healing move, abilities don't count); Balance. "Attacks" never counts Fake Out. First match is the style, the next later match is the second mode.
- **Needs per style (columns HO, Tailwind, TR, Weather, Balance, Set-up, Perish):** Fake Out 1,1,2,1,1,1,1; Draws attacks 0,0,1 (or a 2nd Fake Out),0,0,1,0; Speed control modes 1, 2 (one Tailwind), 2 (one Trick Room), 1, 1, 0, 1; Switch-out moves 0,1,1,1,2,1,1; Intimidate 0,1,1,1,1,1,1; Hits both foes 2,2,1,2,1,1,0; Sets weather 0,0,0,1,0,0,0; Screens 0,0,0,0,0,1,0; Healing 0,0,0,0,1,1,0; Buys a safe turn 1 with a spender, 1, 2, 1 with a spender, 1 with a spender, 1, 1 with a spender; Stops a foe 0,0,0,0,1,0,1; Protect 4,4,3,4,4,4,4. Every setter and set-up member also needs Protect or a Focus Sash. A need of 0 is never suggested. With a second mode, Speed control and Buys a safe turn take the higher need.
- **Weights (columns as above):** New knock-out on a top threat 1.5,1.5,1.5,1.5,1,1,0.5; Answer to a thin or open threat 1 everywhere; Safe switch-in 0.5,0.5,0.5,0.5,1.5,1,1; Speed tier 1.5, 1.5 (with Tailwind), 1 (slower is better), 1, 1, 0.5, 0.5; Bulk target 0.5,0.5,1,0.5,1,1.5,1; Missing job 1 everywhere. All numbers sit in `Weights.kt`.
- **Answers (2.2):** hard = full-HP duel won and won again from the HP left after one hit of the threat's chosen move; soft = full-HP win only; a speed tie that decides the duel is neither; plan up = a member that wins only under the team's own Trick Room or Tailwind is soft, labelled "with your Trick Room up"; covered = two answers with at least one hard; thin = answers, not covered; open = none. Safe switch-in = at most half its HP (highest roll, no critical hit) from each of the threat's four moves, its own Intimidate counted. Field: only the weather and terrain the two Pokémon bring.
- **Costs (3.7):** Stat Points 5 VP per point added to a stat, points taken away free; an owned Pokémon whose saved build has the needed move or ability free; a new move 250 VP; ability or nature 500 VP; an owned item or Mega Stone free; an item or Mega Stone not owned its price from `assets/meta/costs.json`, unknown price ranks after 500 VP changes and before Pokémon not owned and says "price not known"; a Pokémon not owned last. An owned species with no saved build knows none of its moves.
- **Order (3.7):** group (two or more problems, one problem, patches), then VP cost, then kind (set change, owned teammate, not owned), then value. For a one-member problem 3.3's kind order wins over cost; for a shared weakness 3.4's teammate-first order does. A teammate placed into a full team costs no VP; its value is what it fixes minus what the replaced Pokémon brought, and that loss is shown as a cost.
- **Plain words (3.9), in every mode, Pro too:** never "OHKO", "2HKO", "check", "counter", "hard answer", "soft answer", "STAB", "pivot", "spread move", "redirection", "win condition", "dead slot", "speed creep", "speed tie", "EVs"; say "knocks out in one hit", "in 2 hits", "beats it and can switch in", "beats it if already out", "its own type", "switch-out move", "hits both foes", "draws attacks", "your closer", "does little", "one point faster", "same Speed, a coin flip", "Stat Points".
- **Threat list (7):** Top 10, 20 or 30 (default 20), source Smogon ladder or tournament teams (default ladder); one value in Preferences replaces `TOP_THREATS` (20) and `SCORED_THREATS` (12).
- **Speed:** each member gets the share of each threat's sets it outspeeds, ties and loses to; reversed under Trick Room, doubled with Tailwind.
- **Quality bar (10):** every rule has a test on a real team worked by hand; frozen data and usage files in test resources; if the frozen data disagrees, the verdict is checked again by hand and the test says why, never changed only to match the code; a suggestion is shown only after `settledAnalysis` agrees it solves what it claims; the needs check under 300 ms for a full team against 20 threats on a mid-range phone, the full list under 3 seconds with "Checking changes…" meanwhile.
- **Standing rules:** no Hilt, no Room, no dynamic color, no new dependency; never rounded corners or blurred elevation; pixel art at whole-number scale with `FilterQuality.None`; 48dp touch targets; body text at least 14sp; an icon plus a word for every status; `contentDescription` on icon-only buttons; a reduced-motion version of every animation; plain words only in all advice (no jargon even in Pro mode); compact and professional at 320dp with font scale 1.3 (whole words, no mid-word breaks, no pills, one right-aligned value column, chrome clamped near 1.15x, 12dp between blocks, a small sprite on every Pokémon row); the user-visible app name is Bitto; Pokémon images from Showdown only; our own code-drawn HD voxel icons, no generators; every coroutine test has a timeout; view models and stores take an injectable dispatcher with the production default.

**Commands** (from the worktree root `C:/Claude Projects/PokiHelp/.claude/worktrees/as`):
- One test class: `bash "C:/Users/Chavez M Abbott/AppData/Local/Temp/claude/s/092418116367/scratchpad/gw.sh" testDebugUnitTest --tests '<pattern>' -q`
- Full suite: `bash "C:/Users/Chavez M Abbott/AppData/Local/Temp/claude/s/092418116367/scratchpad/gw.sh" testDebugUnitTest assembleDebug -q`
- Pipeline: `cd data-pipeline && npx tsx --test test/meta-costs.test.ts`

Below, `GW` stands for the first command's prefix: `bash "C:/Users/Chavez M Abbott/AppData/Local/Temp/claude/s/092418116367/scratchpad/gw.sh"`.

---

## File structure

Paths under `app/src/main/java/app/pokihelp/` unless they start with `app/`, `data/` or `data-pipeline/`.

**New, core:**
- `core/domain/brain/needs/NeedsModel.kt`: every needs type (`NeedsCheck`, `JobKind`, `SpeedMode`, `JobSource`, `JobCount`, `Style`, `StyleRead`, `AnswerKind`, `Answer`, `ThreatState`, `ThreatNeed`, `MoveRef`, `SpeedSet`, `SpeedShare`, `SpeedTier`, `AttackMix`, `ItemJobKind`, `ItemJob`, `TeamMember`).
- `core/domain/brain/needs/Jobs.kt`: `jobCounts`, `unguarded`, `spenders`, `needOf`.
- `core/domain/brain/needs/StyleRules.kt`: `detectStyle`.
- `core/domain/brain/needs/Answers.kt`: `switchInHp`, `threatNeeds`, `stateOf`, `safeSwitchIn`.
- `core/domain/brain/needs/KoTargets.kt`: `koTargets`, `bestKo`.
- `core/domain/brain/needs/SpeedTiers.kt`: `foeSpeedSets`, `shareVs`, `speedTiers`, `speedAt`.
- `core/domain/brain/needs/Needs.kt`: `NeedsInput`, `teamMembers`, `attackMix`, `itemJobs`, `sharedWeaknesses`, `needsCheck`.
- `core/domain/brain/advice/AdviceModel.kt`: `Problem`, `Fixed`, `FixGroup`, `FixKind`, `AdviceCost`, `AdviceRow`, `AdviceList`.
- `core/domain/brain/advice/Gains.kt`: `gains`, `losses`, `deadMoves`, `weightOf`.
- `core/domain/brain/advice/Candidates.kt`: move, ability and teammate candidates.
- `core/domain/brain/advice/SpreadAdvice.kt`: Stat Point rows, `wastedPoints`.
- `core/domain/brain/advice/AdviceEngine.kt`: `adviceList`, `orderFor`, `groupOf`, `costOf`.
- `core/domain/brain/advice/PlainWords.kt`: `NEVER_SHOWN`, `plainProblems`.
- `core/data/meta/Costs.kt`: `CostFile`, `parseCostFile`, `costProblems`.
- `core/data/meta/ThreatList.kt`: `ThreatSource`, `ThreatSettings`, `ThreatList`, `threatList`.
- `core/data/OwnedItems.kt`: `OwnedItemsStore`.
- `core/designsystem/art/PlanIcons.kt` (from origin/t2b, plus `perish` and `balance`), `core/designsystem/art/CheckIcons.kt`.

**New, team page (`feature/teams/page/`):** `TurnDuelJudge.kt` (from t2b), `ChecksPart.kt`, `ChecksCard.kt`, `StyleRow.kt`, `ThreatListSheet.kt`, `FixIt.kt` (from t2a, rebuilt), `FixItSheet.kt` and `BeforeAfter.kt` (from t2a), `SuggestionsCard.kt`.

**New, other:** `feature/collection/OwnedItemsTab.kt`; `feature/teams/AdviceMemory.kt`; `data-pipeline/src/meta/build-costs.ts`, `data-pipeline/costs-extra.json`, `data-pipeline/test/meta-costs.test.ts`; `data/costs.json` and `app/src/main/assets/meta/costs.json` (written by the pipeline); `app/src/test/resources/frozen/champions.json`, `app/src/test/resources/frozen/usage.json`.

**Modified:** `core/domain/brain/Duel.kt` (t2b's, plus start HP and the one-use filter), `BrainTables.kt`, `Weights.kt`, `BrainApi.kt`, `DefaultTeamBrain.kt`, `StubTeamBrain.kt`, `TeamScorer.kt`, `BrainHub.kt`; `core/data/Preferences.kt`, `core/data/meta/MetaRepository.kt`, `AppContainer.kt`; `feature/teams/page/PairDuel.kt`, `TeamAnalysis.kt`, `ThreatsPart.kt`, `ThreatsTab.kt`, `SpeedPart.kt`, `SummaryPart.kt`, `SummaryTab.kt`, `TeamJobs.kt`, `PickerSorts.kt`, `PokemonPicker.kt`, `PokemonSheet.kt`, `TeamPage.kt`, `DefenseTab.kt`, `OffenseTab.kt`; `feature/teams/TeamEditorScreen.kt`, `TeamEditorViewModel.kt`, `BackupExtras.kt`, `TeamsViewModel.kt` (backup wiring); `feature/teams/weakness/WeaknessLogic.kt`, `feature/teams/brainui/EditorBrainLogic.kt`, `EditorBrainOverview.kt`; `feature/collection/CollectionScreen.kt`; `feature/home/HomeScreen.kt`, `HomeViewModel.kt`; `core/designsystem/components/MoveRow.kt`; `CHANGELOG.md`; `app/build.gradle.kts`.

**Deleted:** `core/domain/brain/Checklist.kt`; `TeamBrain.checklist`, `CheckKind`, `CheckStatus`, `CheckItem`; the `Jobs` class and old `JobKind` in `TeamJobs.kt`; `MoveDuel` and `moveDuelJudge` in `PairDuel.kt`; `TOP_THREATS`; `SCORED_THREATS`; `Fixes`/`FixesPanel` in `EditorBrainOverview.kt`; the coverage `Fixes(CheckKind.COVERAGE…)` call in `TeamPage.kt`; `varied`, `needMet`, `FitRow`, `SUBJECT_NEEDS` in `PickerSorts.kt`.

---

## Task 1: One duel judge: t2b's turn-by-turn duel with a start-HP input

Deliverable: every duel in the app (brain and team page) goes through t2b's turn-by-turn `Duel`; a side whose `Side.hpPercent` is below 100 starts the duel at that HP; Trick Room and Tailwind can be asked for; t2b's failing tests 1 to 7 are settled as its report proposes; the full suite is green.

**Files:**
- Replace: `core/domain/brain/Duel.kt` with `git show origin/t2b:app/src/main/java/app/pokihelp/core/domain/brain/Duel.kt`, then edit (below).
- Create: `feature/teams/page/TurnDuelJudge.kt` (from origin/t2b, then edit).
- Modify: `feature/teams/page/PairDuel.kt`, `core/domain/brain/BrainTables.kt`.
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/DuelTest.kt` (from origin/t2b, minus `aSlowTorkoalGetsEruptionOnlyWithTrickRoom`, which needs t2b's `TeamPlan` from 0.16), `PairDuelTest.kt`, `AdvisorTest.kt`, `ReviewFixesTest.kt`, `feature/teams/CounterScreenTest.kt`.

Consumes: nothing. Produces for later tasks:
- `class Fighter(val battler: Battler, moves: List<Move>, val sitrus: Boolean)` whose `moves` already leave out `ONE_USE_MOVES`, `SELF_KO_MOVES` and `"focuspunch"`; the start HP is `battler.hpPercent`.
- `fun turnDuel(data: GameData, mine: Threat, theirs: Threat, field: Field, trickRoom: Boolean = false, tailwind: Boolean = false): Bout`
- `val turnDuelJudge: DuelJudge`, and `duelJudge` returns it.
- `val ONE_USE_MOVES: Set<String>` and `val SELF_KO_MOVES: Set<String>` in `core/domain/brain/BrainTables.kt`.

- [ ] **Step 1: Bring the files over.**

```bash
git checkout origin/t2b -- app/src/main/java/app/pokihelp/core/domain/brain/Duel.kt app/src/main/java/app/pokihelp/feature/teams/page/TurnDuelJudge.kt app/src/test/java/app/pokihelp/core/domain/brain/DuelTest.kt
```

Delete the test `aSlowTorkoalGetsEruptionOnlyWithTrickRoom` from `DuelTest.kt` (it reads `TeamPlan` and `needs(…, plan)`, which come with t2b's plan engine in 0.16).

- [ ] **Step 2: Write the failing tests for start HP and the plan switches.** Append to `DuelTest.kt`:

```kotlin
    /** A switch-in that already took a hit starts lower: it falls a turn sooner, and its Focus Sash is no help any more. */
    @Test fun aSideStartsAtItsOwnHp() {
        val hitter = member("baxcalibur", "glaiverush", nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32))
        val sash = member("dragonite", "roost", ability = "innerfocus", item = "focussash")
        val fresh = Duel(data, Fighter(hitter.attacker, hitter.moves, false), Fighter(sash.defender.copy(item = "focussash"), sash.moves, false), Field(doubles = true))
        val hurt = Duel(data, Fighter(hitter.attacker, hitter.moves, false), Fighter(sash.defender.copy(item = "focussash", hpPercent = 60), sash.moves, false), Field(doubles = true))
        assertEquals(2, fresh.result(hitter.speed, sash.speed).mine!!.uses)
        assertEquals(1, hurt.result(hitter.speed, sash.speed).mine!!.uses)
    }

    @Test fun oneUseMovesAreLeftOutOfEveryDuel() {
        val fake = member("incineroar", "fakeout", "hyperbeam", "explosion", "focuspunch")
        assertEquals(emptyList<String>(), Fighter(fake.attacker, fake.moves, false).moves.map { it.id })
    }
```

Add to `PairDuelTest.kt`:

```kotlin
    /** Under its own Trick Room the slow one moves first; with its Tailwind the fast one stays faster. */
    @Test fun trickRoomAndTailwindCanBeAskedFor() {
        val torkoal = slot("torkoal", "drought", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "eruption", "heatwave", item = "charcoal")
        val (x, y) = threatOf(data, torkoal)!! to threatOf(data, sneasler)!!
        val field = broughtField(data, x.side, y.side, true)
        assertEquals(Matchup.LOSES, turnDuel(data, x, y, field).matchup)
        assertEquals(Order.FIRST, turnDuel(data, x, y, field, trickRoom = true).order)
        assertEquals(Matchup.WINS, turnDuel(data, x, y, field, trickRoom = true).matchup)
    }

    /** One hit of Close Combat first (85 to 102 of 177): the duel judged from what is left. */
    @Test fun theJudgeReadsTheStartHpFromTheSide() {
        val torkoal = slot("torkoal", "drought", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "heatwave", item = "charcoal")
        val (x, y) = threatOf(data, torkoal)!! to threatOf(data, garchomp)!!
        val field = broughtField(data, x.side, y.side, true)
        val full = duelJudge.judge(data, x, y, field)
        val hurt = duelJudge.judge(data, x.copy(side = x.side.copy(hpPercent = 40)), y, field)
        assertTrue((hurt.theirs?.turns ?: 0) <= (full.theirs?.turns ?: 0))
    }
```

- [ ] **Step 3: Run them and watch them fail.**

Run: `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.DuelTest' --tests 'app.pokihelp.feature.teams.page.PairDuelTest' -q`
Expected: compile errors (`turnDuel` missing, `duelJudge` still `MoveDuel`), then failures.

- [ ] **Step 4: Move the one-use sets into the brain.** In `BrainTables.kt`, after `RECHARGE_MOVES`:

```kotlin
/** Attacks that can't be used two turns in a row: they never wear a foe down in a duel. */
val ONE_USE_MOVES: Set<String> = app.pokihelp.core.domain.pro.FIRST_TURN_MOVES + RECHARGE_MOVES
/** Attacks that take their user out. */
val SELF_KO_MOVES: Set<String> = setOf("explosion", "selfdestruct", "mistyexplosion", "finalgambit")
/** Moves a duel leaves out: they work once, take the user out, or fail when it is hit first. */
val DUEL_SKIPS: Set<String> = ONE_USE_MOVES + SELF_KO_MOVES + "focuspunch"
```

- [ ] **Step 5: Edit `Duel.kt`.** Three changes to t2b's file:

```kotlin
/** One side of a [Duel]. [battler] already carries the foe's Intimidate; its [Battler.hpPercent] is the HP it starts with. */
class Fighter(val battler: Battler, moves: List<Move>, val sitrus: Boolean) {
    val moves: List<Move> = moves.filter {
        it.id !in DUEL_SKIPS && it.category != "Status" && (it.power > 0 || it.id in USER_HP_MOVES || it.id in TARGET_HP_MOVES)
    }
}
```

In `private class Body(val fighter: Fighter)`:

```kotlin
        val full = fighter.battler.stats.hp.toDouble()
        var left = full * fighter.battler.hpPercent.coerceIn(1, 100) / 100.0
        var taken = 0.0
        // A Pokémon that starts hurt has been hit already: Focus Sash, Sturdy and Multiscale are spent.
        var hits = if (fighter.battler.hpPercent < 100) 1 else 0
```

The `duel(...)` function at the end keeps its signature (`trickRoom: Boolean = false`).

- [ ] **Step 6: Edit `TurnDuelJudge.kt`.** The adapter stops filtering one-use moves itself (the `Fighter` does), keeps leaving out moves that charge on this field, reads the start HP from the side, and gains the plan switches:

```kotlin
/** The turn-by-turn duel of `core/domain/brain` on this page's terms. A side starts at its [Side.hpPercent]. */
fun turnDuel(data: GameData, mine: Threat, theirs: Threat, field: Field, trickRoom: Boolean = false, tailwind: Boolean = false): Bout {
    fun fighter(t: Threat, other: Side): Fighter {
        val moves = t.moves.filter { moveCatch(data, t.side, it, field) == null }.map(data.movesById::getValue) // charging on this field: no
        // attackerBattler only reads the move for a boost stepper, which is 0 here; it carries the side's HP.
        val battler: Battler = attackerBattler(data, t.side, data.movesById.values.first(), intimidates(data, other))
        return Fighter(battler, moves, t.side.item == "sitrusberry")
    }
    fun ability(s: Side) = abilityOf(s, data.speciesById.getValue(s.speciesId))
    val inputs = CalcInputs(mine.side, theirs.side, field)
    val d = Duel(data, fighter(mine, theirs.side), fighter(theirs, mine.side), field)
        .result(sideSpeed(data, inputs, mine.side, tailwind), sideSpeed(data, inputs, theirs.side, false), reversed = trickRoom) { m, isMine, hp ->
            (if (isMine) mine.side else theirs.side).let { s -> priorityOf(m, ability(s), hp * 100, if (groundedSide(data, s)) field.terrain else Terrain.NONE) } // Grassy Glide: grounded users only
        }
    fun hp(s: Side) = attackerBattler(data, s, data.movesById.values.first(), false).stats.hp
    fun left(h: DuelHit?, target: Side) = h?.let { (target.hpPercent - it.mean * 100 / hp(target)).toInt().coerceAtLeast(0) } ?: target.hpPercent
    return Bout(
        d.mine?.let { Blow(it.moveId, if (d.order == Order.LAST) left(d.theirs, mine.side) else mine.side.hpPercent, it.uses) },
        d.theirs?.let { Blow(it.moveId, if (d.order == Order.FIRST) left(d.mine, theirs.side) else theirs.side.hpPercent, it.uses) },
        d.order, d.matchup,
    )
}

val turnDuelJudge = DuelJudge { data, mine, theirs, field -> turnDuel(data, mine, theirs, field) }
```

- [ ] **Step 7: Edit `PairDuel.kt`.** Delete `MoveDuel`, `USER_HP_MOVES`, the page's `ONE_USE_MOVES` and `SELF_KO_MOVES` and their imports. Set:

```kotlin
/** The judge everything asks: the brain's turn-by-turn duel. */
val duelJudge: DuelJudge get() = turnDuelJudge
```

In `Judged`, the shown hits follow the bout's turns (failing tests 6 and 7):

```kotlin
    private fun hit(b: Blow?, from: Side, to: Side) =
        b?.let { moveHit(data, from.copy(hpPercent = if (it.hp == 0) 100 else it.hp), it.moveId, to, field).copy(uses = it.turns) }
```

Grep before deleting: `grep -rn "moveDuelJudge\|MoveDuel\|ONE_USE_MOVES\|SELF_KO_MOVES" app/src` must show only the brain's new sets afterwards.

- [ ] **Step 8: Settle failing tests 1 to 7 as the t2b report proposes.**

1. `PairDuelTest.eruptionIsWorthTheHpLeftWhenItsUserMovesSecond`: Torkoal falls on turn 2 to Close Combat before a third Eruption. Replace `assertEquals(3, j.bout.mine.turns)` with `assertNull(j.bout.mine.turns) // Close Combat ends Torkoal on turn 2, before a third Eruption` and keep `LOSES`.
2. `PairDuelTest.theBestHitIsTheBestOneAtTheHpLeft`: replace `assertEquals(2 to 2, …)` with `assertEquals(null to 2, j.bout.mine!!.turns to j.bout.theirs!!.turns) // Torkoal falls before its second Heat Wave` and keep `LOSES`.
3. `PairDuelTest.aChargingMoveLeavesTheFoeUnhurtOnTheFirstTurn`: ruling (the report left it open; decided here under full autonomy): a move that charges on this field is a free turn for the foe and is left out of the duel, as Fake Out is. Rename to `aChargingMoveIsNoAttackOutsideItsWeather` and assert `assertNull(j.bout.mine)` and `assertEquals(Matchup.LOSES, j.bout.matchup)`. The Threats row already words a null hit ("No attack"), so nothing on screen changes.
4. `PairDuelTest.oneUseMovesOnlyCountWhenOneUseIsEnough`: a Fake Out-only side has no attack: `assertNull(fake.bout.mine)` and `LOSES`.
5. `AdvisorTest.duelAgreesWithTheCounterFinder`: passes once `Fighter` filters `DUEL_SKIPS` (step 5); no change to the test.
6. `ReviewFixesTest.aCounterCardNeverContradictsItself` and 7. `CounterScreenTest.compareRunsEveryRowAgainWithItemB`: pass once `Judged.hit` copies the bout's turns (step 7). Re-check item B's row by hand: its expected turns must equal the bout's turns; if a number in the test differs, write the hand working in the test's comment before changing it.

- [ ] **Step 9: Run the touched classes, then the full suite.**

Run: `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.*' --tests 'app.pokihelp.feature.teams.*' -q`, then the full suite.
Expected: green. A test that still fails because a duel flipped: work the duel by hand in its comment (the t2b report's trial found 91 of 2,400 duels flipped, mostly Hyper Beam and Sucker Punch) and update it only when the hand result agrees with the new judge.

- [ ] **Step 10: Commit.**

```bash
git add -A && git commit -m "One duel judge: t2b's turn-by-turn duel everywhere, with a start HP and Trick Room or Tailwind

Settles t2b's failing tests 1 to 7: Eruption and Fake Out flips accepted, a charging move outside its
weather is no attack, one-use moves are left out inside Duel.Fighter, shown hits copy the bout's turns.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Task 2: Threat list settings (Top 10, 20 or 30; ladder or tournaments)

Deliverable: one Preferences setting drives Threats, Speed, Damage, the brain's scored threats and Home; the Threats tab header names the source and its dates and opens a sheet to change it; `TOP_THREATS` and `SCORED_THREATS` are gone.

**Files:**
- Create: `core/data/meta/ThreatList.kt`, `feature/teams/page/ThreatListSheet.kt`.
- Modify: `core/data/Preferences.kt`, `core/data/meta/MetaRepository.kt`, `core/domain/brain/BrainApi.kt` (`BrainContext`), `DefaultTeamBrain.kt`, `Weights.kt`, `BrainHub.kt`, `AppContainer.kt`, `feature/teams/page/TeamAnalysis.kt` (`Foes.Top`, `topFoe`), `feature/teams/TeamEditorScreen.kt`, `feature/teams/TeamEditorViewModel.kt`, `feature/teams/page/ThreatsTab.kt`, `feature/home/HomeScreen.kt`, `feature/home/HomeViewModel.kt`.
- Test: `app/src/test/java/app/pokihelp/core/data/meta/ThreatListTest.kt`, `app/src/test/java/app/pokihelp/core/data/PreferencesAdviceTest.kt` (new; Task 3 adds to it), `app/src/test/java/app/pokihelp/core/domain/brain/BrainFixtures.kt` (pin 12).

Consumes: nothing. Produces:
- `enum class ThreatSource(val label: String) { LADDER("Smogon ladder"), TOURNAMENTS("Tournament teams") }`
- `data class ThreatSettings(val count: Int = DEFAULT_THREATS, val source: ThreatSource = ThreatSource.LADDER)`, `const val DEFAULT_THREATS = 20`, `val THREAT_COUNTS = listOf(10, 20, 30)`
- `data class ThreatList(val ids: List<String>, val sets: Map<String, TeamSlot>, val guessed: Set<String>, val header: String)`
- `fun threatList(settings: ThreatSettings, doubles: Boolean, data: GameData, usage: UsageFile?, teamLists: TeamListFile?, tournaments: TournamentFile?, sampleIds: () -> List<String>): ThreatList`
- `Foes.Top(ids, label, usage, edits, sets: Map<String, TeamSlot> = emptyMap(), guessed: Set<String> = emptySet(), header: String? = null)`
- `Preferences.threatSettings: Flow<ThreatSettings>`, `setThreatCount(n: Int)`, `setThreatSource(s: ThreatSource)`
- `BrainContext(…, threatCount: Int = DEFAULT_THREATS)`

- [ ] **Step 1: Write the failing test.** `ThreatListTest.kt`:

```kotlin
package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThreatListTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val lists = parseTeamListFile(File("src/main/assets/meta/team-lists.json").readText())
    private val tours = parseTournamentFile(File("src/main/assets/meta/tournaments.json").readText())
    private fun list(s: ThreatSettings, doubles: Boolean = true) = threatList(s, doubles, data, usage, lists, tours) { listOf("garchomp") }

    @Test fun ladderTakesTheChosenCountInRankOrder() {
        val ten = list(ThreatSettings(10))
        val thirty = list(ThreatSettings(30))
        assertEquals(10, ten.ids.size)
        assertEquals(30, thirty.ids.size)
        assertEquals(ten.ids, thirty.ids.take(10))
        assertTrue(ten.sets.isEmpty()) // ladder sets come from the usage file, as today
        assertEquals("Top 10 on the Smogon ladder, ${usage.doubles!!.month}", ten.header)
    }

    @Test fun tournamentsRankByTeamsThatCarryThemAndBringTheirTop8Sets() {
        val t = list(ThreatSettings(20, ThreatSource.TOURNAMENTS))
        assertEquals(20, t.ids.size)
        val counts = lists.species.indices.associate { i -> lists.species[i] to lists.teams.count { row -> i in row.take(6) } }
        assertEquals(t.ids, t.ids.sortedByDescending { counts[it] ?: 0 }) // most carried first
        t.sets.forEach { (id, slot) -> assertEquals(id, slot.speciesId) }
        assertTrue(t.header.startsWith("Top 20 in tournament teams, ${lists.from} to ${lists.to}"))
    }

    @Test fun singlesHasNoTournamentListSoItUsesTheLadder() {
        assertEquals(list(ThreatSettings(20), doubles = false).ids, list(ThreatSettings(20, ThreatSource.TOURNAMENTS), doubles = false).ids)
    }
}
```

`PreferencesAdviceTest.kt` (same setup as `PreferencesHomeTest`: `Preferences(MemoryPrefsStore())`):

```kotlin
package app.pokihelp.core.data

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.ThreatSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class PreferencesAdviceTest {
    @Test fun threatSettingsDefaultTo20OnTheLadderAndAreKept() = runTest(timeout = 10.seconds) {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(ThreatSettings(20, ThreatSource.LADDER), p.threatSettings.first())
        p.setThreatCount(30); p.setThreatSource(ThreatSource.TOURNAMENTS)
        assertEquals(ThreatSettings(30, ThreatSource.TOURNAMENTS), p.threatSettings.first())
        p.setThreatCount(25) // not offered: ignored
        assertEquals(30, p.threatSettings.first().count)
    }
}
```

- [ ] **Step 2: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.core.data.meta.ThreatListTest' --tests 'app.pokihelp.core.data.PreferencesAdviceTest' -q` → compile errors.

- [ ] **Step 3: Implement `ThreatList.kt`.**

```kotlin
package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot

enum class ThreatSource(val label: String) { LADDER("Smogon ladder"), TOURNAMENTS("Tournament teams") }

const val DEFAULT_THREATS = 20
val THREAT_COUNTS = listOf(10, 20, 30)

/** The one threat-list setting (spec 7) Threats, Speed, Damage, the needs check, suggestions and Best 6 share. */
data class ThreatSettings(val count: Int = DEFAULT_THREATS, val source: ThreatSource = ThreatSource.LADDER)

/** [sets]: tournament sets by species id (empty on the ladder); [guessed]: ids whose set had guessed Stat Points. */
data class ThreatList(val ids: List<String>, val sets: Map<String, TeamSlot>, val guessed: Set<String>, val header: String)

/**
 * Ladder: usage ranks, as today. Tournaments (Doubles only; the team lists are Doubles): species by how many current-regulation
 * teams carry them, each with its set from the newest tournament top 8 that has one. A file that is missing falls back to the ladder,
 * and a missing ladder to the sample order.
 */
fun threatList(
    settings: ThreatSettings, doubles: Boolean, data: GameData, usage: UsageFile?, teamLists: TeamListFile?, tournaments: TournamentFile?,
    sampleIds: () -> List<String>,
): ThreatList {
    val n = settings.count.takeIf { it in THREAT_COUNTS } ?: DEFAULT_THREATS
    val lists = teamLists?.takeIf { doubles && settings.source == ThreatSource.TOURNAMENTS && it.regulation == data.regulation }
    if (lists != null) {
        val count = IntArray(lists.species.size)
        lists.teams.forEach { row -> row.take(6).forEach { count[it]++ } }
        val ids = lists.species.indices.sortedWith(compareBy({ -count[it] }, { lists.species[it] })).map { lists.species[it] }
            .filter { it in data.speciesById }.take(n)
        val sets = HashMap<String, TeamSlot>()
        val guessed = HashSet<String>()
        tournaments?.tournaments.orEmpty().forEach { t -> t.teams.forEach { team -> team.slots.forEach { s ->
            val id = s.speciesId ?: return@forEach
            if (id in ids && id !in sets) { sets[id] = s; if (team.spGuessed) guessed += id }
        } } }
        return ThreatList(ids, sets, guessed, "Top $n in tournament teams, ${lists.from} to ${lists.to} (${lists.events} events)")
    }
    val format = usage?.takeIf { it.label != SAMPLE_LABEL }?.let { if (doubles) it.doubles else it.singles }
    if (format != null) {
        val ids = format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).map { it.id }.filter { it in data.speciesById }.distinct().take(n)
        return ThreatList(ids, emptyMap(), emptySet(), "Top $n on the Smogon ladder, ${format.month}")
    }
    return ThreatList(runCatching(sampleIds).getOrDefault(emptyList()).take(n), emptyMap(), emptySet(), "Top $n from sample teams")
}
```

Check `GameData.regulation` against `TeamListFile.regulation` with the real files (both read "Reg M-D" style names; if `GameData.regulation` uses another spelling, compare with the same normaliser the regulation screen uses and say so in a comment).

- [ ] **Step 4: Preferences.** Keys `threat_count` (string) and `threat_source` (string), added to `textSettings` so backups carry them:

```kotlin
    private val threatCountKey = stringPreferencesKey("threat_count")
    private val threatSourceKey = stringPreferencesKey("threat_source")

    /** Spec 7: Top 10, 20 or 30 from the ladder or tournament teams. */
    val threatSettings: Flow<ThreatSettings> = data.map { p ->
        ThreatSettings(p[threatCountKey]?.toIntOrNull()?.takeIf { it in THREAT_COUNTS } ?: DEFAULT_THREATS, enumOr(p[threatSourceKey], ThreatSource.LADDER))
    }.distinctUntilChanged()
    suspend fun setThreatCount(n: Int) { if (n in THREAT_COUNTS) edit { it[threatCountKey] = n.toString() } }
    suspend fun setThreatSource(s: ThreatSource) = edit { it[threatSourceKey] = s.name }
```

`textSettings` gains `threatCountKey to THREAT_COUNTS.map { it.toString() }, threatSourceKey to ThreatSource.entries.map { it.name }`.

- [ ] **Step 5: Replace `TOP_THREATS` and `SCORED_THREATS`.**
- `MetaRepository.kt`: delete `TOP_THREATS` and `threatIds`; add

```kotlin
    /** The team page's top foes under [settings] (spec 7). */
    fun threatList(settings: ThreatSettings, doubles: Boolean, data: GameData, samples: SampleRepository): ThreatList =
        threatList(settings, doubles, data, usage.value, teamLists.value, tournaments.value) { samples.threatIds() }
```

- `Weights.kt`: delete `SCORED_THREATS`. `BrainApi.kt`: `data class BrainContext(val data: GameData, val doubles: Boolean, val owned: List<OwnedEntry>, val metaTeams: List<MetaTeam>, val threatCount: Int = DEFAULT_THREATS)`. `DefaultTeamBrain.threats` becomes `allThreats.take(context.threatCount)`.
- `BrainHub(owned, format, metaTeams, threatCount: Flow<Int> = flowOf(DEFAULT_THREATS))`: add it to `inputs` (`combine` of four) and pass it into `BrainContext`.
- `AppContainer.kt`: `BrainHub(collection.state, preferences.format, meta.brainMetaTeams(samples), preferences.threatSettings.map { it.count })`.
- `BrainFixtures.brain(...)`: build `BrainContext(…, threatCount = 12)` with the comment `// the hand-worked brain tests were written against 12 scored threats`.
- `TeamAnalysis.kt`: `Foes.Top` gains `val sets: Map<String, TeamSlot> = emptyMap(), val guessed: Set<String> = emptySet(), val header: String? = null`; `topFoe` reads `top.sets[id]?.let { it to true } ?: prefillBuild(data, id, top.usage)`.
- `TeamEditorViewModel`: `topFoes: (doubles: Boolean, settings: ThreatSettings) -> Foes.Top` and a new parameter `threatSettings: Flow<ThreatSettings> = flowOf(ThreatSettings())`, combined beside `format` so a change re-reads the list. `TeamEditorViewModelTest`'s `topFoes = { Foes.Top(…) }` lambdas take the second parameter (`{ _, _ -> Foes.Top(…) }`).
- `TeamEditorScreen`: `topFoes = { doubles, s -> val t = meta.threatList(s, doubles, data, container.samples); val usage = meta.usage.value; Foes.Top(t.ids, realUsageLabel(usage, doubles), if (doubles) usage?.doubles else usage?.singles, sets = t.sets, guessed = t.guessed, header = t.header) }`, `threatSettings = container.preferences.threatSettings`, and `foesRefresh = merge(meta.usage, meta.teamLists, meta.tournaments)`.
- `HomeScreen` / `HomeViewModel`: the `threatIds(d)` lambda becomes `{ d -> meta.threatList(settings, d, data, samples).ids }` with `settings` collected from `preferences.threatSettings` beside the other inputs.

- [ ] **Step 6: The header and the sheet.** `ThreatsTab` gets a first row: the `header` text (body, 14sp) and a secondary `PixelButton("Change", …, icon = PixelIcons.filter, spokenText = "Change the threat list")`. `ThreatListSheet.kt`:

```kotlin
/** Spec 7: how many top Pokémon, and from where. Changes apply at once to Threats, Speed, Damage and every suggestion. */
@Composable
internal fun ThreatListSheet(settings: ThreatSettings, onCount: (Int) -> Unit, onSource: (ThreatSource) -> Unit, onDismiss: () -> Unit)
```

Content: title "Threat list"; `SegmentedControl(listOf("Top 10", "Top 20", "Top 30"), THREAT_COUNTS.indexOf(settings.count), { onCount(THREAT_COUNTS[it]) })`; `SegmentedControl(listOf("Smogon ladder", "Tournament teams"), …)`; a muted line "Tournament teams are Doubles only. Singles uses the ladder."; a muted line "Used by Threats, Speed, Damage and every suggestion." The page wires `onCount`/`onSource` to `container.preferences` through two new `TeamEditorViewModel` functions `onThreatCount(n)` / `onThreatSource(s)` that call a `ThreatSettingsStore` interface (`suspend fun setCount(n: Int)`, `suspend fun setSource(s: ThreatSource)`) with a no-op default, implemented in `TeamEditorScreen` by `Preferences`.

- [ ] **Step 7: Run, fix callers, run the suite.** `GW testDebugUnitTest --tests 'app.pokihelp.core.data.*' --tests 'app.pokihelp.feature.home.*' --tests 'app.pokihelp.feature.teams.*' -q`, then the full suite. `grep -rn "TOP_THREATS\|SCORED_THREATS\|threatIds(" app/src` → only `SampleRepository.threatIds` remains.

- [ ] **Step 8: Commit.** `git commit -am "Threat list setting: Top 10, 20 or 30 from the ladder or tournament teams, one value for every tab and the brain" ` with the attribution line.

---

## Task 3: The needs model, the jobs table and team style

Deliverable: `jobCounts` and `detectStyle` give, for any team, each job's have, need and who does it with what, the found style, the second mode and the player's choice; the id lists live in `BrainTables.kt` and are checked by `BrainTablesTest`; style needs and weights live in `Weights.kt`; the five spec teams read the right style.

**Files:**
- Create: `core/domain/brain/needs/NeedsModel.kt`, `core/domain/brain/needs/Jobs.kt`, `core/domain/brain/needs/StyleRules.kt`, `feature/teams/AdviceMemory.kt`.
- Modify: `core/domain/brain/BrainTables.kt`, `core/domain/brain/Weights.kt`, `core/data/Preferences.kt`.
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/needs/JobsTest.kt`, `StyleRulesTest.kt`, `app/src/test/java/app/pokihelp/core/domain/brain/needs/SpecTeams.kt` (the five section-10 teams as slots, shared by later tasks), `BrainTablesTest.kt` (add the new tables).

Consumes: `Member`, `memberFacts` (brain). Produces (all in package `app.pokihelp.core.domain.brain.needs`):

```kotlin
enum class JobKind(val label: String, val doublesOnly: Boolean = false) {
    FAKE_OUT("Fake Out", true), DRAWS_ATTACKS("Draws attacks", true), SPEED("Speed control"), SWITCH_OUT("Switch-out move"),
    INTIMIDATE("Intimidate"), HITS_BOTH("Hits both foes", true), SETS_WEATHER("Sets weather"), SETS_TERRAIN("Sets terrain"),
    SCREENS("Screens"), HEALING("Healing"), SAFE_TURN("Buys a safe turn"), STOPS_FOE("Stops a foe"), PROTECT("Protect"),
}
enum class SpeedMode(val label: String) {
    TAILWIND("Tailwind"), TRICK_ROOM("Trick Room"), PARALYSIS("Paralysis"), SLOWS_BOTH("Slows both foes"), SLOWS_ONE("Slows one foe"),
    MOVES_FIRST("Moves first"), FASTER_ITSELF("Faster itself"),
}
/** [id]: the move, ability or item id; [credit] per 2.1; [mode] for Speed control. */
data class JobSource(val slot: Int, val id: String, val credit: Double, val mode: SpeedMode? = null, val note: String? = null)
/** [have]: summed credit (Speed control: modes at credit 1 or more); [need] from the style; [mustMode]: the mode the need names. */
data class JobCount(val have: Double, val need: Double, val sources: List<JobSource>, val mustMode: SpeedMode? = null) {
    val mustMissing: Boolean get() = mustMode != null && sources.filter { it.mode == mustMode }.groupBy { it.slot }.values.sumOf { l -> l.maxOf { it.credit } } < 1.0
    val short: Boolean get() = need > 0 && (have < need || mustMissing)
}
enum class Style(val label: String, val column: Int) {
    PERISH_TRAP("Perish trap", 6), TRICK_ROOM("Trick Room", 2), SUN("Sun", 3), RAIN("Rain", 3), SAND("Sand", 3), SNOW("Snow", 3),
    TAILWIND("Tailwind", 1), BULKY_SETUP("Bulky set-up", 5), HYPER_OFFENSE("Hyper offense", 0), BALANCE("Balance", 4),
}
data class StyleRead(val found: Style, val second: Style?, val chosen: Style? = null) { val style: Style get() = chosen ?: found }
fun jobCounts(team: List<Member?>, doubles: Boolean, style: StyleRead): Map<JobKind, JobCount>
fun unguarded(team: List<Member?>): List<Int>      // spenders without Protect or a Focus Sash
fun spenders(team: List<Member?>): Set<Int>
fun speedModes(count: JobCount): Map<SpeedMode, Double> // summed credit per mode, any credit above 0
fun detectStyle(team: List<Member?>, chosen: Style? = null): StyleRead
```

and in `Weights.kt` (package `app.pokihelp.core.domain.brain`):

```kotlin
enum class ProblemKind { NEW_KO, ANSWER, SAFE_SWITCH, SPEED_TIER, BULK, MISSING_JOB }
val STYLE_NEEDS: Map<JobKind, DoubleArray>
val SPEED_MUST: Map<Int, SpeedMode>                 // column -> the mode the speed need names
val SAFE_TURN_IF_SPENDER: Set<Int>                  // columns where Buys a safe turn is needed only with a spender
val STYLE_WEIGHTS: Map<ProblemKind, DoubleArray>
fun weight(kind: ProblemKind, style: Style): Double
```

`AdviceMemory.kt` (package `app.pokihelp.feature.teams`): `data class AdviceChoices(val style: Style? = null, val left: Set<String> = emptySet())`, `interface AdviceMemory { fun choices(teamId: String): Flow<AdviceChoices>; suspend fun setStyle(teamId: String, style: Style?); suspend fun setLeft(teamId: String, keys: Set<String>) }`, `object NoAdviceMemory : AdviceMemory`, `class SavedAdvice(private val preferences: Preferences) : AdviceMemory`.

- [ ] **Step 1: The spec teams, shared by every later test.** `SpecTeams.kt` (test source set):

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature

/**
 * The five teams of spec section 10, as their sources gave them. Where a source gave no item, fourth move, nature or Stat Points,
 * the fixture picks one and no verdict depends on it. Incineroar cannot learn Knock Off in this data: it runs Darkest Lariat
 * (the same Dark attack, no job) in teams 1 and 5.
 */
object SpecTeams {
    private val atk = Stats(2, 32, 0, 0, 0, 32)
    private val spa = Stats(2, 0, 0, 32, 0, 32)
    private val bulk = Stats(32, 2, 0, 0, 32, 0)
    private val slowSpa = Stats(32, 0, 2, 32, 0, 0)
    private fun s(id: String, ability: String?, item: String?, nature: Nature, sp: Stats, vararg moves: String?) =
        TeamSlot(id, ability, item, nature, sp, List(4) { moves.getOrNull(it) })

    /** 1. bsmifffy's Gholdengo team. */
    val gholdengo = listOf(
        s("gholdengo", "goodasgold", "lifeorb", Nature.MODEST, spa, "makeitrain", "shadowball", "nastyplot", "protect"),
        s("sneasler", "unburden", "grassyseed", Nature.JOLLY, atk, "closecombat", "direclaw", "rockslide", "protect"),
        s("rillaboom", "grassysurge", "miracleseed", Nature.ADAMANT, bulk.copy(atk = 32, spd = 2), "fakeout", "grassyglide", "woodhammer", "uturn"),
        s("incineroar", "intimidate", "rockyhelmet", Nature.CAREFUL, bulk, "fakeout", "flareblitz", "partingshot", "darkestlariat"),
        s("garchomp", "roughskin", "choicescarf", Nature.JOLLY, atk, "earthquake", "stompingtantrum", "rockslide", "dragonclaw"),
        s("charizard", "blaze", "charizarditey", Nature.TIMID, spa, "heatwave", "solarbeam", "airslash", "protect"),
    )

    /** 2. Wolfey's Heatran team. */
    val heatran = listOf(
        s("heatran", "flashfire", "heatranite", Nature.MODEST, slowSpa, "protect", "heatwave", "earthpower", "magmastorm"),
        s("ninetalesalola", "snowwarning", "lightclay", Nature.TIMID, spa, "blizzard", "auroraveil", "protect", "encore"),
        s("regieleki", "transistor", "lifeorb", Nature.TIMID, spa, "wildcharge", "voltswitch", "thunderbolt", "protect"),
        s("rillaboom", "grassysurge", "assaultvest", Nature.ADAMANT, bulk.copy(atk = 32, spd = 2), "fakeout", "woodhammer", "grassyglide", "uturn"),
        s("basculegion", "adaptability", "choicescarf", Nature.ADAMANT, atk, "wavecrash", "flipturn", "lastrespects", "aquajet"),
        s("garchomp", "roughskin", "garchompitez", Nature.MODEST, spa, "dracometeor", "earthpower", "powergem", "protect"),
    )

    /** 3. Arsal's Floette and sun team. */
    val floette = listOf(
        s("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, bulk, "flareblitz", "fakeout", "partingshot", "throatchop"),
        s("sinistcha", "hospitality", "kasibberry", Nature.BOLD, Stats(32, 0, 32, 2, 0, 0), "matchagotcha", "ragepowder", "trickroom", "protect"),
        s("floetteeternal", "flowerveil", "floettite", Nature.MODEST, spa, "moonblast", "dazzlinggleam", "calmmind", "protect"),
        s("garchomp", "roughskin", "choicescarf", Nature.JOLLY, atk, "rockslide", "earthquake", "dragonclaw", "stompingtantrum"),
        s("charizard", "blaze", "charizarditey", Nature.TIMID, spa, "heatwave", "solarbeam", "weatherball", "protect"),
        s("venusaur", "chlorophyll", "focussash", Nature.MODEST, spa, "sludgebomb", "earthpower", "sleeppowder", "protect"),
    )

    /** 4. Cybertron's Camerupt Trick Room team. Farigiraf's ability and item and Sylveon's item are the fixture's. */
    val camerupt = listOf(
        s("camerupt", "solidrock", "cameruptite", Nature.QUIET, slowSpa, "heatwave", "earthpower", "ancientpower", "protect"),
        s("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, bulk, "fakeout", "partingshot", "darkestlariat", "flareblitz"),
        s("rillaboom", "grassysurge", "lifeorb", Nature.ADAMANT, bulk.copy(atk = 32, spd = 2), "fakeout", "woodhammer", "grassyglide", "uturn"),
        s("farigiraf", "armortail", "mentalherb", Nature.QUIET, slowSpa, "trickroom", "helpinghand", "psychic", "protect"),
        s("sylveon", "pixilate", "leftovers", Nature.QUIET, slowSpa, "calmmind", "hypervoice", "moonblast", "protect"),
        s("raichu", "lightningrod", "raichunitey", Nature.TIMID, spa, "zapcannon", "focusblast", "thunderbolt", "protect"),
    )

    /** 5. Two Fire moves: Garchomp has one empty move. */
    val twoFire = listOf(
        s("charizard", "blaze", "charizarditey", Nature.TIMID, spa, "heatwave", "solarbeam", "airslash", "protect"),
        s("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, bulk, "fakeout", "flareblitz", "partingshot", "darkestlariat"),
        s("garchomp", "roughskin", "choicescarf", Nature.JOLLY, atk, "earthquake", "rockslide", "dragonclaw", null),
        s("whimsicott", "prankster", "focussash", Nature.TIMID, spa, "tailwind", "moonblast", "encore", "protect"),
        s("basculegion", "adaptability", "lifeorb", Nature.ADAMANT, atk, "wavecrash", "aquajet", "lastrespects", "protect"),
        s("kingambit", "defiant", "blackglasses", Nature.ADAMANT, Stats(32, 32, 2, 0, 0, 0), "kowtowcleave", "suckerpunch", "ironhead", "protect"),
    )
}
```

(Every species, item, move and ability id above was checked against `app/src/main/assets/champions.json` while writing this plan; `SpecTeamsTest` in Task 12 asserts each is legal.)

- [ ] **Step 2: Write the failing tests.** `JobsTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.memberFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JobsTest {
    private val data = RealData.data
    private fun team(slots: List<TeamSlot>) = slots.map { memberFacts(data, it) }
    private fun jobs(slots: List<TeamSlot>, doubles: Boolean = true) = team(slots).let { jobCounts(it, doubles, detectStyle(it)) }

    @Test fun twoFakeOutsMeetHyperOffense() {
        val j = jobs(SpecTeams.gholdengo).getValue(JobKind.FAKE_OUT)
        assertEquals(2.0, j.have, 0.0)
        assertEquals(1.0, j.need, 0.0)
        assertFalse(j.short)
        assertEquals(listOf(2, 3), j.sources.map { it.slot })
    }

    /** Wolfey: Grassy Glide (grounded, Grassy Surge on the team) and Aqua Jet are half each: one Moves first mode meets Balance's 1. */
    @Test fun twoHalfSourcesOfOneModeMakeAMode() {
        val speed = jobs(SpecTeams.heatran).getValue(JobKind.SPEED)
        assertEquals(1.0, speed.have, 0.0)
        assertEquals(1.0, speed.need, 0.0)
        assertFalse(speed.short)
        assertEquals(setOf(SpeedMode.MOVES_FIRST), speed.sources.filter { it.credit > 0 }.mapNotNull { it.mode }.toSet())
    }

    @Test fun auroraVeilCountsWithTheTeamsOwnSnowAndEncoreStopsAFoe() {
        val j = jobs(SpecTeams.heatran)
        assertEquals(1.0, j.getValue(JobKind.SCREENS).have, 0.0)
        assertEquals(1.0, j.getValue(JobKind.STOPS_FOE).have, 0.0)
        assertEquals(3.0, j.getValue(JobKind.SWITCH_OUT).have, 0.0) // Volt Switch, U-turn, Flip Turn
        assertFalse(j.getValue(JobKind.SWITCH_OUT).short)
        val noSnow = SpecTeams.heatran.mapIndexed { i, s -> if (i == 1) s.copy(ability = "snowcloak") else s }
        assertEquals(0.0, jobs(noSnow).getValue(JobKind.SCREENS).have, 0.0)
    }

    /** Arsal: Chlorophyll with Drought on the team counts 1 for a Weather style, so Sun's one speed mode is met. */
    @Test fun chlorophyllInTheTeamsSunIsSpeedForASunTeam() {
        val speed = jobs(SpecTeams.floette).getValue(JobKind.SPEED)
        assertTrue(speed.sources.any { it.id == "chlorophyll" && it.credit == 1.0 && it.mode == SpeedMode.FASTER_ITSELF })
        assertFalse(speed.short)
    }

    /** Cybertron: Trick Room is full with 4 slow members; Zap Cannon and Grassy Glide are half a mode each, of different modes. */
    @Test fun trickRoomModesAreCountedOnePerMode() {
        val speed = jobs(SpecTeams.camerupt).getValue(JobKind.SPEED)
        assertEquals(mapOf(SpeedMode.TRICK_ROOM to 1.0, SpeedMode.PARALYSIS to 0.5, SpeedMode.MOVES_FIRST to 0.5), speedModes(speed))
        assertEquals(1.0, speed.have, 0.0)
        assertEquals(2.0, speed.need, 0.0)
        assertEquals(SpeedMode.TRICK_ROOM, speed.mustMode)
    }

    @Test fun aMegaWithIntimidateOnItsBaseFormIsHalf() {
        val gyarados = TeamSlot("gyarados", "intimidate", "gyaradosite", moves = listOf("waterfall", null, null, null))
        assertEquals(0.5, jobs(listOf(gyarados)).getValue(JobKind.INTIMIDATE).have, 0.0)
    }

    @Test fun earthquakeIsWholeWhenAPartnerIsImmune() {
        val hb = jobs(SpecTeams.gholdengo).getValue(JobKind.HITS_BOTH)
        assertEquals(1.0, hb.sources.single { it.id == "earthquake" }.credit, 0.0) // Charizard is immune to Ground
        assertEquals(1.0, hb.sources.single { it.id == "heatwave" }.credit, 0.0)
        assertEquals(0.0, jobs(SpecTeams.gholdengo, doubles = false).getValue(JobKind.HITS_BOTH).need, 0.0)
    }

    @Test fun aSafeTurnIsNeededOnlyWithASpender() {
        val ho = jobs(SpecTeams.gholdengo).getValue(JobKind.SAFE_TURN)
        assertEquals(1.0, ho.need, 0.0) // Gholdengo's Nasty Plot spends a turn
        assertTrue(ho.sources.none { it.slot == 0 })
        val noPlot = SpecTeams.gholdengo.mapIndexed { i, s -> if (i == 0) s.copy(moves = listOf("makeitrain", "shadowball", "thunderbolt", "protect")) else s }
        assertEquals(0.0, jobs(noPlot).getValue(JobKind.SAFE_TURN).need, 0.0)
    }

    @Test fun everySpenderNeedsProtectOrASash() {
        assertEquals(emptyList<Int>(), unguarded(team(SpecTeams.camerupt))) // Farigiraf has Protect
        val bare = SpecTeams.camerupt.mapIndexed { i, s -> if (i == 3) s.copy(moves = listOf("trickroom", "helpinghand", "psychic", "foulplay")) else s }
        assertEquals(listOf(3), unguarded(team(bare)))
    }
}
```

`StyleRulesTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.RealData
import app.pokihelp.core.domain.brain.memberFacts
import org.junit.Assert.assertEquals
import org.junit.Test

class StyleRulesTest {
    private fun read(t: List<app.pokihelp.core.data.TeamSlot>, chosen: Style? = null) = detectStyle(t.map { memberFacts(RealData.data, it) }, chosen)

    @Test fun theFiveSpecTeams() {
        assertEquals(StyleRead(Style.HYPER_OFFENSE, null), read(SpecTeams.gholdengo)) // Incineroar's Fire is half a sun user: no Sun
        assertEquals(Style.BALANCE, read(SpecTeams.heatran).found)          // Aurora Veil rules out Hyper offense
        assertEquals(StyleRead(Style.SUN, Style.BULKY_SETUP), read(SpecTeams.floette)) // Venusaur uses the sun; Calm Mind and Rage Powder
        assertEquals(Style.TRICK_ROOM, read(SpecTeams.camerupt).found)       // Camerupt and Sylveon: slow, 3 attacks or Calm Mind
        assertEquals(Style.TAILWIND, read(SpecTeams.twoFire).found)
    }

    @Test fun thePlayersChoiceWins() {
        val r = read(SpecTeams.camerupt, chosen = Style.BALANCE)
        assertEquals(Style.TRICK_ROOM, r.found)
        assertEquals(Style.BALANCE, r.style)
    }

    @Test fun perishTrapNeedsBothHalves() {
        fun slot(id: String, ability: String?, vararg m: String) = app.pokihelp.core.data.TeamSlot(id, ability, moves = List(4) { m.getOrNull(it) })
        val half = listOf(slot("gengar", "cursedbody", "perishsong", "shadowball", "protect"))
        assertEquals(Style.BALANCE, read(half).found)
        assertEquals(Style.PERISH_TRAP, read(half + slot("umbreon", "synchronize", "meanlook", "foulplay", "protect")).found)
    }
}
```

(Checked in this data: Gengar learns Perish Song, Umbreon learns Mean Look; the only Shadow Tag holder is Mega Gengar, so the trapper here is the move.)

- [ ] **Step 3: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.needs.*' -q` → compile errors.

- [ ] **Step 4: The tables.** In `BrainTables.kt`, add one table per job. `PARALYSIS_MOVES` already exists: widen it in place to the five ids below (its other reader, `Member.roles`, only gains Stun Spore and Zap Cannon). The older `SPEED_CONTROL`, `SPEED_DROP_MOVES`, `MORE_SPEED_DROPS`, `HEAL_MOVES`, `DISRUPT_MOVES` and `TAUNT_MOVES` stay while other code reads them; Task 9 deletes each one `grep` shows unread:

```kotlin
/* Spec 2.1, one table per job. */
val DRAW_MOVES = setOf("followme", "ragepowder")                       // credit 1
val DRAW_ABILITIES = setOf("lightningrod", "stormdrain")               // credit 0.5
val PARALYSIS_MOVES = setOf("thunderwave", "nuzzle", "glare", "stunspore", "zapcannon") // replaces the old three-id set
val SLOWS_BOTH_MOVES = setOf("icywind", "electroweb", "bulldoze")
val SLOWS_ONE_MOVES = setOf("rocktomb", "lowsweep", "scaryface", "mudshot", "pounce", "drumbeating", "syrupbomb", "stringshot", "cottonspore")
val WEATHER_SPEED_ABILITIES: Map<String, FieldKind> = mapOf(
    "chlorophyll" to FieldKind.SUN, "swiftswim" to FieldKind.RAIN, "sandrush" to FieldKind.SAND, "slushrush" to FieldKind.SNOW, "surgesurfer" to FieldKind.ELECTRIC,
)
/** Items Unburden can lose: berries, seeds, herbs, gems, Focus Sash, White Herb, Booster Energy. */
fun consumable(item: String?): Boolean = item != null && (item.endsWith("berry") || item.endsWith("seed") || item.endsWith("herb") || item.endsWith("gem") || item in setOf("focussash", "boosterenergy", "airballoon"))
val SWITCH_OUT_MOVES = setOf("uturn", "voltswitch", "flipturn", "partingshot", "chillyreception", "shedtail", "teleport")
val WEATHER_SET_MOVES = setOf("sunnyday", "raindance", "sandstorm", "snowscape", "chillyreception")
val TERRAIN_SET_MOVES = setOf("electricterrain", "grassyterrain", "psychicterrain", "mistyterrain")
val SCREEN_PAIR = setOf("reflect", "lightscreen")
val SNOW_SETTERS = setOf("snowwarning", "snowscape", "chillyreception")
val HEAL_FULL_MOVES = setOf(
    "recover", "roost", "softboiled", "slackoff", "milkdrink", "synthesis", "moonlight", "morningsun", "strengthsap", "wish", "lifedew",
    "healpulse", "pollenpuff", "grassyterrain",
)
val HEAL_FULL_ABILITIES = setOf("hospitality", "grassysurge")
val DRAIN_HEAL_MOVES = setOf("drainingkiss", "drainpunch", "gigadrain", "hornleech", "leechlife", "matchagotcha")
val SAFE_TURN_MOVES = setOf("fakeout", "followme", "ragepowder", "spore", "sleeppowder", "yawn", "encore", "wideguard", "quickguard")
val STOP_FOE_MOVES = setOf("taunt", "encore", "willowisp", "snarl", "throatchop", "imprison", "haze", "clearsmog", "disable", "spore", "sleeppowder", "yawn")
val PERISH_TRAPPERS = setOf("shadowtag", "arenatrap")
val TRAP_MOVES = setOf("meanlook", "block")
```

`BrainTablesTest` gets one assertion per new table: every id is a move (or ability, for the `*_ABILITIES` sets) in `RealData.data`, following the file's existing `assertKnown(...)` helper. Ids the data lacks are named in the failure and dropped from the table with a comment, not left in.

- [ ] **Step 5: Needs and weights.** In `Weights.kt`:

```kotlin
/** Problem kinds a suggestion's value is weighted by (spec 2.4 weights). */
enum class ProblemKind { NEW_KO, ANSWER, SAFE_SWITCH, SPEED_TIER, BULK, MISSING_JOB }

private fun cols(vararg v: Double) = v // columns: HO, Tailwind, TR, Weather, Balance, Set-up, Perish ([Style.column])

/** Spec 2.4 needs per style. Speed control counts modes. */
val STYLE_NEEDS: Map<JobKind, DoubleArray> = mapOf(
    JobKind.FAKE_OUT to cols(1.0, 1.0, 2.0, 1.0, 1.0, 1.0, 1.0),
    JobKind.DRAWS_ATTACKS to cols(0.0, 0.0, 1.0, 0.0, 0.0, 1.0, 0.0),
    JobKind.SPEED to cols(1.0, 2.0, 2.0, 1.0, 1.0, 0.0, 1.0),
    JobKind.SWITCH_OUT to cols(0.0, 1.0, 1.0, 1.0, 2.0, 1.0, 1.0),
    JobKind.INTIMIDATE to cols(0.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0),
    JobKind.HITS_BOTH to cols(2.0, 2.0, 1.0, 2.0, 1.0, 1.0, 0.0),
    JobKind.SETS_WEATHER to cols(0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0),
    JobKind.SETS_TERRAIN to cols(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
    JobKind.SCREENS to cols(0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0),
    JobKind.HEALING to cols(0.0, 0.0, 0.0, 0.0, 1.0, 1.0, 0.0),
    JobKind.SAFE_TURN to cols(1.0, 1.0, 2.0, 1.0, 1.0, 1.0, 1.0),
    JobKind.STOPS_FOE to cols(0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 1.0),
    JobKind.PROTECT to cols(4.0, 4.0, 3.0, 4.0, 4.0, 4.0, 4.0),
)
/** "2, one Tailwind" and "2, one Trick Room". */
val SPEED_MUST: Map<Int, SpeedMode> = mapOf(1 to SpeedMode.TAILWIND, 2 to SpeedMode.TRICK_ROOM)
/** "1 with a spender": Hyper offense, Weather, Balance, Perish trap. */
val SAFE_TURN_IF_SPENDER = setOf(0, 3, 4, 6)

val STYLE_WEIGHTS: Map<ProblemKind, DoubleArray> = mapOf(
    ProblemKind.NEW_KO to cols(1.5, 1.5, 1.5, 1.5, 1.0, 1.0, 0.5),
    ProblemKind.ANSWER to cols(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0),
    ProblemKind.SAFE_SWITCH to cols(0.5, 0.5, 0.5, 0.5, 1.5, 1.0, 1.0),
    ProblemKind.SPEED_TIER to cols(1.5, 1.5, 1.0, 1.0, 1.0, 0.5, 0.5),
    ProblemKind.BULK to cols(0.5, 0.5, 1.0, 0.5, 1.0, 1.5, 1.0),
    ProblemKind.MISSING_JOB to cols(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0),
)
fun weight(kind: ProblemKind, style: Style): Double = STYLE_WEIGHTS.getValue(kind)[style.column]
```

- [ ] **Step 6: `NeedsModel.kt`.** All the types listed under "Produces" above and in Tasks 4 and 5 (`AnswerKind`, `Answer`, `ThreatState`, `ThreatNeed`, `MoveRef`, `SpeedSet`, `SpeedShare`, `SpeedTier`, `AttackMix`, `ItemJobKind`, `ItemJob`, `TeamMember`, `NeedsCheck`) go in this one file now, so later tasks only fill functions. `NeedsCheck`:

```kotlin
/** Spec 2: worked out once per analysis and read by every suggestion, check, the picker, Fix it and (0.16) Best 6. */
data class NeedsCheck(
    val style: StyleRead,
    val jobs: Map<JobKind, JobCount>,
    val protects: Int,
    val unguarded: List<Int>,                 // setters and set-up members without Protect or a Focus Sash
    val threats: List<ThreatNeed>,
    val ko: Map<MoveRef, Map<String, Int>>,   // each member's move -> foe key -> hits to knock out (1 or 2)
    val bestKo: Map<String, Int?>,            // foe key -> the team's fewest hits; null: none within 2
    val speed: List<SpeedTier>,
    val foeSpeeds: Map<String, List<SpeedSet>>, // foe key -> its sets' Speeds and shares, for Tailwind and Stat Point questions
    val mix: AttackMix,
    val items: List<ItemJob>,
    val sharedWeak: List<String>,             // 3.4: 3 or more weak, or 2 weak and none resists or is immune
) {
    fun threat(key: String): ThreatNeed? = threats.firstOrNull { it.key == key }
}
```

(The spec's data class has the first nine fields; `unguarded`, `foeSpeeds` and `sharedWeak` are added because checks 4.1, 4.6 and rule 3.4 read them and nothing may work them out a second way.)

- [ ] **Step 7: `Jobs.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.brain.*

/** Who must be given a free turn (2.1): Trick Room, Tailwind without Prankster, a set-up move, Shell Smash. */
fun spenders(team: List<Member?>): Set<Int> = team.withIndex().filter { (_, m) ->
    m != null && ("trickroom" in m.moveIds || "tailwind" in m.moveIds && m.ability != "prankster" || m.moveIds.any { it in SETUP_MOVES })
}.mapTo(LinkedHashSet()) { it.index }

/** Every setter and set-up member also needs Protect or a Focus Sash (2.4). Prankster Tailwind setters count as setters here. */
fun unguarded(team: List<Member?>): List<Int> = team.withIndex().filter { (_, m) ->
    m != null && ("trickroom" in m.moveIds || "tailwind" in m.moveIds || m.moveIds.any { it in SETUP_MOVES }) && !m.hasProtect && m.slot.item != "focussash"
}.map { it.index }

/** Summed credit per Speed control mode, a member's best source per mode. */
fun speedModes(count: JobCount): Map<SpeedMode, Double> = count.sources.filter { it.credit > 0 }.groupBy { it.mode!! }
    .mapValues { (_, l) -> l.groupBy { it.slot }.values.sumOf { s -> s.maxOf { it.credit } } }
    .toSortedMap(compareBy { it.ordinal })

private fun movesFirst(mv: Move, m: Member, grassy: Boolean) = mv.category != "Status" && mv.id != FAKE_OUT && (
    mv.priority > 0 && mv.id != "grassyglide" || mv.id == "grassyglide" && grassy && m.grounded || m.ability == "galewings" && mv.type == "Flying")

fun jobCounts(team: List<Member?>, doubles: Boolean, style: StyleRead): Map<JobKind, JobCount> {
    val ms = team.withIndex().mapNotNull { (i, m) -> m?.let { i to it } }
    val slow = ms.count { it.second.slow }
    val grassy = ms.any { (_, m) -> m.ability == "grassysurge" || "grassyterrain" in m.moveIds }
    val snow = ms.any { (_, m) -> m.ability == "snowwarning" || m.moveIds.any { it in SNOW_SETTERS } }
    val fields = ms.flatMap { it.second.sets.keys }.toSet()
    val spend = spenders(team)
    val weatherStyle = style.style.column == 3
    val src = JobKind.entries.associateWith { mutableListOf<JobSource>() }
    fun add(k: JobKind, i: Int, id: String, c: Double, mode: SpeedMode? = null, note: String? = null) { src.getValue(k) += JobSource(i, id, c, mode, note) }
    for ((i, m) in ms) {
        for (mv in m.moves) {
            val id = mv.id
            if (id == FAKE_OUT) add(JobKind.FAKE_OUT, i, id, 1.0)
            if (id in DRAW_MOVES) add(JobKind.DRAWS_ATTACKS, i, id, 1.0)
            if (id == "tailwind") add(JobKind.SPEED, i, id, 1.0, SpeedMode.TAILWIND, "Prankster".takeIf { m.ability == "prankster" })
            if (id == "trickroom") add(JobKind.SPEED, i, id, if (slow >= 2) 1.0 else 0.5, SpeedMode.TRICK_ROOM)
            if (id in PARALYSIS_MOVES) add(JobKind.SPEED, i, id, 0.5, SpeedMode.PARALYSIS)
            if (id in SLOWS_BOTH_MOVES) add(JobKind.SPEED, i, id, 1.0, SpeedMode.SLOWS_BOTH)
            if (id in SLOWS_ONE_MOVES) add(JobKind.SPEED, i, id, 0.5, SpeedMode.SLOWS_ONE)
            if (movesFirst(mv, m, grassy)) add(JobKind.SPEED, i, id, 0.5, SpeedMode.MOVES_FIRST)
            if (id in SWITCH_OUT_MOVES) add(JobKind.SWITCH_OUT, i, id, 1.0)
            if (doubles && mv in m.spreadMoves) {
                val partnerImmune = ms.any { (j, o) -> j != i && o.takesFrom(mv.type) == 0.0 }
                add(JobKind.HITS_BOTH, i, id, if (mv.target == "allAdjacent" && !partnerImmune) 0.5 else 1.0)
            }
            if (id in WEATHER_SET_MOVES) add(JobKind.SETS_WEATHER, i, id, 0.5)
            if (id in TERRAIN_SET_MOVES) add(JobKind.SETS_TERRAIN, i, id, 0.5)
            if (id in SCREEN_PAIR || id == "auroraveil" && snow) add(JobKind.SCREENS, i, id, 1.0)
            if (id in HEAL_FULL_MOVES) add(JobKind.HEALING, i, id, 1.0)
            if (id in DRAIN_HEAL_MOVES) add(JobKind.HEALING, i, id, 0.5)
            if (id in SAFE_TURN_MOVES && (spend - i).isNotEmpty()) add(JobKind.SAFE_TURN, i, id, 1.0)
            if (id in STOP_FOE_MOVES) add(JobKind.STOPS_FOE, i, id, 1.0)
            if (id in PROTECT_MOVES) add(JobKind.PROTECT, i, id, 1.0)
        }
        val a = m.ability
        if (a == INTIMIDATE) add(JobKind.INTIMIDATE, i, a, 1.0)
        else if (m.isMega && m.slot.ability == INTIMIDATE) add(JobKind.INTIMIDATE, i, INTIMIDATE, 0.5, note = "until it Mega Evolves")
        if (a in DRAW_ABILITIES) add(JobKind.DRAWS_ATTACKS, i, a!!, 0.5)
        FIELD_SETTER_ABILITIES[a]?.let { f -> add(if (f.weather) JobKind.SETS_WEATHER else JobKind.SETS_TERRAIN, i, a!!, 1.0) }
        if (a in HEAL_FULL_ABILITIES && (a != "hospitality" || doubles)) add(JobKind.HEALING, i, a!!, 1.0)
        if (m.scarf) add(JobKind.SPEED, i, "choicescarf", 0.0, SpeedMode.FASTER_ITSELF)
        if (a == "unburden" && consumable(m.slot.item)) add(JobKind.SPEED, i, a, 0.0, SpeedMode.FASTER_ITSELF)
        WEATHER_SPEED_ABILITIES[a]?.takeIf { it in fields }?.let { f -> add(JobKind.SPEED, i, a!!, if (weatherStyle && f.weather) 1.0 else 0.0, SpeedMode.FASTER_ITSELF) }
    }
    fun summed(k: JobKind) = src.getValue(k).groupBy { it.slot }.values.sumOf { l -> l.maxOf { it.credit } }
    val speed = JobCount(0.0, 0.0, src.getValue(JobKind.SPEED))
    return JobKind.entries.associateWith { k ->
        val have = when (k) {
            JobKind.SPEED -> speedModes(speed).count { it.value >= 1.0 }.toDouble()
            JobKind.PROTECT -> ms.count { it.second.hasProtect }.toDouble()
            else -> summed(k)
        }
        JobCount(have, needOf(k, style, doubles, spend.isNotEmpty(), summed(JobKind.FAKE_OUT)), src.getValue(k), if (k == JobKind.SPEED) SPEED_MUST[style.style.column] else null)
    }
}

/** A job's need for [style] (2.4); the second mode raises Speed control and Buys a safe turn to the higher need. */
fun needOf(k: JobKind, style: StyleRead, doubles: Boolean, hasSpender: Boolean, fakeOuts: Double): Double {
    if (k.doublesOnly && !doubles) return 0.0
    if (k == JobKind.SAFE_TURN && !doubles) return 0.0
    fun col(s: Style): Double {
        val c = s.column
        return when {
            k == JobKind.SAFE_TURN && c in SAFE_TURN_IF_SPENDER && !hasSpender -> 0.0
            k == JobKind.DRAWS_ATTACKS && c == 2 && fakeOuts >= 2 -> 0.0 // Trick Room: "1, or a 2nd Fake Out"
            else -> STYLE_NEEDS.getValue(k)[c]
        }
    }
    val main = col(style.style)
    val second = style.second?.takeIf { k == JobKind.SPEED || k == JobKind.SAFE_TURN }?.let(::col) ?: 0.0
    return maxOf(main, second)
}
```

- [ ] **Step 8: `StyleRules.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.core.domain.brain.*

private fun attacks(m: Member) = m.damaging.count { it.id != FAKE_OUT }
private fun setup(m: Member) = m.moveIds.any { it in SETUP_MOVES }
private val Member.healing get() = moveIds.any { it in HEAL_FULL_MOVES || it in DRAIN_HEAL_MOVES }
private val Member.screens get() = moveIds.any { it in SCREEN_PAIR || it == "auroraveil" }

/** Spec 2.4: the first rule that matches is the style, the next later one the second mode. [chosen]: the player's pick. */
fun detectStyle(team: List<Member?>, chosen: Style? = null): StyleRead {
    val ms = team.filterNotNull()
    val weather: Style? = ms.firstNotNullOfOrNull { setter ->
        val f = FIELD_SETTER_ABILITIES[setter.ability]?.takeIf { it.weather } ?: return@firstNotNullOfOrNull null
        val use = ms.filter { it !== setter }.sumOf { it.uses[f] ?: 0.0 }
        if (use >= 1.0) Style.valueOf(f.name) else null // FieldKind SUN, RAIN, SAND, SNOW share Style's names
    }
    val matches = listOfNotNull(
        Style.PERISH_TRAP.takeIf { ms.any { "perishsong" in it.moveIds } && ms.any { it.ability in PERISH_TRAPPERS || it.moveIds.any { id -> id in TRAP_MOVES } } },
        Style.TRICK_ROOM.takeIf { ms.any { "trickroom" in it.moveIds } && ms.count { it.slow && (attacks(it) >= 3 || setup(it)) } >= 2 },
        weather,
        Style.TAILWIND.takeIf { ms.any { "tailwind" in it.moveIds } },
        Style.BULKY_SETUP.takeIf { ms.any(::setup) && (ms.any { it.screens } || ms.any { it.moveIds.any { id -> id in DRAW_MOVES } } || ms.count(::setup) >= 2) },
        Style.HYPER_OFFENSE.takeIf { ms.count { attacks(it) >= 3 } >= 4 && ms.none { it.screens } && ms.none { it.healing } },
    )
    return StyleRead(matches.firstOrNull() ?: Style.BALANCE, matches.getOrNull(1), chosen)
}
```

- [ ] **Step 9: The style choice and "Leave it" memory.** `Preferences` gains `team_styles` and `team_left` (lines `id=VALUE`, newest first, capped at `MAX_TEAM_TABS` like `team_tabs`):

```kotlin
    private val teamStylesKey = stringPreferencesKey("team_styles")
    private val teamLeftKey = stringPreferencesKey("team_left")
    /** The player's style per team ("id=TRICK_ROOM"); none: the found style is used. */
    fun teamStyle(teamId: String): Flow<String?> = data.map { p -> splitLines(p[teamStylesKey]).firstOrNull { it.substringBeforeLast('=') == teamId }?.substringAfterLast('=') }.distinctUntilChanged()
    suspend fun setTeamStyle(teamId: String, style: String?) = edit { p ->
        val others = splitLines(p[teamStylesKey]).filter { it.substringBeforeLast('=') != teamId }
        p[teamStylesKey] = (listOfNotNull(style?.let { "$teamId=$it" }) + others).take(MAX_TEAM_TABS).joinToString("\n")
    }
    /** Threats the player left on purpose, per team ("id=key1,key2"). */
    fun teamLeft(teamId: String): Flow<Set<String>> = data.map { p -> splitLines(p[teamLeftKey]).firstOrNull { it.substringBeforeLast('=') == teamId }?.substringAfterLast('=')?.split(',')?.filter { it.isNotEmpty() }?.toSet().orEmpty() }.distinctUntilChanged()
    suspend fun setTeamLeft(teamId: String, keys: Set<String>) = edit { p ->
        val others = splitLines(p[teamLeftKey]).filter { it.substringBeforeLast('=') != teamId }
        p[teamLeftKey] = (listOfNotNull(keys.takeIf { it.isNotEmpty() }?.let { "$teamId=${it.sorted().joinToString(",")}" }) + others).take(MAX_TEAM_TABS).joinToString("\n")
    }
```

`SavedAdvice` maps these with `Style.entries.firstOrNull { it.name == s }`. Saved teams, backups and shares keep their format: nothing is added to `Team`. Add a `PreferencesAdviceTest` case (`runTest(timeout = 10.seconds)`): set a style and left keys for team "a", read them back, clear the style with `null`, and team "b" reads nothing.

- [ ] **Step 10: Run until green, then commit.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.*' --tests 'app.pokihelp.core.data.PreferencesAdviceTest' -q`. A spec-team verdict that disagrees with the data: re-check by hand, and write the reason in the test (never just flip the expectation). Commit: "Needs model: jobs with credits and needs per style, team style with a second mode, style choice kept per team".

---
## Task 4: Answers to top threats, safe switch-ins and knock-out targets

Deliverable: for each top threat, the team's hard and soft answers (plan-up soft answers labelled with the team's own Trick Room or Tailwind), its safe switch-ins and its state (covered, thin, open, left on purpose); for each member's damaging move, the threats it knocks out in 1 or 2 hits and the team's best per threat. All duels and damage go through `AnalysisCache.pair`, so they are shared with the Threats tab and redone only for a member that changed.

**Files:**
- Create: `core/domain/brain/needs/Answers.kt`, `core/domain/brain/needs/KoTargets.kt`, `core/domain/brain/needs/Needs.kt` (only `teamMembers` now; Task 5 adds the rest).
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/needs/TeamSlotFixtures.kt`, `AnswersTest.kt`, `KoTargetsTest.kt`.

Consumes: `turnDuel`, `duelJudge` (Task 1); `judge`, `Judged`, `Foe`, `foeThreats`, `AnalysisCache.pair`, `broughtField`, `moveHit`, `threatOf`, `meanDamage`, `FAILS_IF_HIT` (existing); `StyleRead`, `SpeedMode` (Task 3). Produces:

```kotlin
class TeamMember(val slot: Int, val build: TeamSlot, val threat: Threat, val facts: Member)      // in NeedsModel.kt
fun teamMembers(data: GameData, slots: List<TeamSlot>): List<TeamMember>
enum class AnswerKind { HARD, SOFT }
/** [moveId]: the move it wins with; [planUp]: it wins only under the team's own Trick Room or Tailwind. */
data class Answer(val slot: Int, val kind: AnswerKind, val moveId: String?, val planUp: SpeedMode? = null)
enum class ThreatState(val word: String) { COVERED("Covered"), THIN("Thin"), OPEN("Open") }
data class ThreatNeed(val key: String, val species: Species, val answers: List<Answer>, val safe: List<Int>, val state: ThreatState, val left: Boolean)
data class MoveRef(val slot: Int, val moveId: String)
data class SwitchIn(val hp: Int, val item: String?)
fun switchInHp(data: GameData, me: Side, foe: Side, moveId: String, field: Field): SwitchIn
fun stateOf(answers: List<Answer>): ThreatState
fun threatNeeds(data: GameData, team: List<TeamMember>, foes: List<Foe>, doubles: Boolean, style: StyleRead, left: Set<String>, cache: AnalysisCache, checkCancel: () -> Unit = {}): List<ThreatNeed>
fun safeSwitchIn(data: GameData, m: TeamMember, foe: Foe, doubles: Boolean, cache: AnalysisCache): Boolean
fun koTargets(data: GameData, team: List<TeamMember>, foes: List<Foe>, doubles: Boolean, cache: AnalysisCache, checkCancel: () -> Unit = {}): Map<MoveRef, Map<String, Int>>
fun bestKo(ko: Map<MoveRef, Map<String, Int>>, foes: List<Foe>): Map<String, Int?>
```

- [ ] **Step 1: Write the failing tests.** The numbers come from `PairDuelTest`'s hand working (Garchomp Atk 200, Def 115, HP 185, Speed 154; Sneasler Atk 200, Def 80, HP 157, Speed 172; Earthquake 212 to 252 of Sneasler after the spread cut; Close Combat 118 to 139 of Garchomp's 185).

`TeamSlotFixtures.kt`:

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature

/** PairDuelTest's two hand-worked builds. */
object TeamSlotFixtures {
    private val fast = Stats(2, 32, 0, 0, 0, 32)
    fun slot(id: String, ability: String, nature: Nature, sp: Stats, vararg moves: String, item: String? = null) =
        TeamSlot(id, ability, item, nature, sp, List(4) { moves.getOrNull(it) })
    val sneasler = slot("sneasler", "unburden", Nature.ADAMANT, fast, "closecombat", "direclaw", "fakeout", "protect", item = "whiteherb")
    val garchomp = slot("garchomp", "roughskin", Nature.ADAMANT, fast, "earthquake", "dragonclaw")
    /** Quiet Torkoal with Charcoal: loses to Sneasler, wins under Trick Room (Task 1's PairDuelTest). */
    val torkoal = slot("torkoal", "drought", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "eruption", "heatwave", item = "charcoal")
}
```

`AnswersTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.garchomp
import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.sneasler
import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.torkoal
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.foeThreats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswersTest {
    private val data = RealData.data
    private val gholdengo = SpecTeams.gholdengo[0]
    private val foes = foeThreats(data, Foes.Team("Rival", listOf(sneasler)))
    private fun needs(team: List<TeamSlot>, style: StyleRead = StyleRead(Style.BALANCE, null), left: Set<String> = emptySet()) =
        threatNeeds(data, teamMembers(data, team), foes, true, style, left, AnalysisCache()).single()

    /** Close Combat does 118 to 139 of 185, mean about 128: Garchomp comes in at about 30%. */
    @Test fun aSwitchInStartsAtWhatOneHitLeaves() {
        val me = teamMembers(data, listOf(garchomp)).single().threat.side
        val foe = foes.single().threat.side
        val s = switchInHp(data, me, foe, "closecombat", broughtField(data, me, foe, true))
        assertTrue("${s.hp}", s.hp in 29..31)
    }

    /**
     * Garchomp wins from full HP (Earthquake in 1, Close Combat needs 2) but not after taking a Close Combat first: soft.
     * Gholdengo takes nothing from Close Combat, Dire Claw or Fake Out: hard, and a safe switch-in. Two answers, one hard: covered.
     */
    @Test fun hardSoftSafeAndCovered() {
        val t = needs(listOf(garchomp, gholdengo))
        assertEquals(Answer(0, AnswerKind.SOFT, "earthquake"), t.answers[0])
        assertEquals(1 to AnswerKind.HARD, t.answers[1].slot to t.answers[1].kind)
        assertEquals(listOf(1), t.safe)
        assertEquals(ThreatState.COVERED, t.state)
        assertEquals(ThreatState.THIN, needs(listOf(garchomp)).state)
        assertEquals(ThreatState.OPEN, needs(listOf(garchomp.copy(moves = listOf("dragonclaw", null, null, null)))).state)
    }

    /** Torkoal loses to Sneasler, but wins under its own team's Trick Room: soft, "with your Trick Room up". */
    @Test fun aWinUnderTheTeamsOwnTrickRoomIsSoft() {
        val setter = SpecTeams.camerupt[3] // Farigiraf with Trick Room
        val tr = needs(listOf(torkoal, setter), StyleRead(Style.TRICK_ROOM, null))
        assertEquals(Answer(0, AnswerKind.SOFT, null, SpeedMode.TRICK_ROOM), tr.answers.first { it.slot == 0 })
        assertTrue(needs(listOf(torkoal, setter), StyleRead(Style.BALANCE, null)).answers.none { it.slot == 0 }) // no plan, no answer
        assertTrue(needs(listOf(torkoal), StyleRead(Style.TRICK_ROOM, null)).answers.none { it.slot == 0 })        // nobody sets it
    }

    @Test fun leaveItIsKept() {
        assertTrue(needs(listOf(garchomp), left = setOf(foes.single().key)).left)
    }
}
```

`KoTargetsTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.RealData
import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.garchomp
import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.sneasler
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.foeThreats
import org.junit.Assert.assertEquals
import org.junit.Test

class KoTargetsTest {
    private val data = RealData.data
    private val foes = foeThreats(data, Foes.Team("Rival", listOf(sneasler)))
    private fun ko(vararg slots: app.pokihelp.core.data.TeamSlot) = koTargets(data, teamMembers(data, slots.toList()), foes, true, AnalysisCache())

    /**
     * Earthquake: 212 to 252 of Sneasler's 157: one hit. Dragon Claw: 22 × 80 × 200 / 80 / 50 + 2 = 90, rolls 76 to 90, its own
     * type 114 to 135: never one hit, always two.
     */
    @Test fun eachMoveNamesTheThreatsItKnocksOut() {
        val both = ko(garchomp)
        assertEquals(mapOf("0" to 1), both[MoveRef(0, "earthquake")])
        assertEquals(mapOf("0" to 2), both[MoveRef(0, "dragonclaw")])
        assertEquals(mapOf("0" to 1), bestKo(both, foes))
        assertEquals(mapOf("0" to 2), bestKo(ko(garchomp.copy(moves = listOf("dragonclaw", null, null, null))), foes))
    }
}
```

- [ ] **Step 2: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.needs.AnswersTest' --tests 'app.pokihelp.core.domain.brain.needs.KoTargetsTest' -q`.

- [ ] **Step 3: `Needs.kt` (first part).**

```kotlin
package app.pokihelp.core.domain.brain.needs

/** The filled slots the calc and the brain both know, in team order. */
fun teamMembers(data: GameData, slots: List<TeamSlot>): List<TeamMember> = slots.mapIndexedNotNull { i, s ->
    val t = threatOf(data, s) ?: return@mapIndexedNotNull null
    val m = memberFacts(data, s) ?: return@mapIndexedNotNull null
    TeamMember(i, s, t, m)
}
```

- [ ] **Step 4: `Answers.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.needs

/** Mean damage of one hit; Focus Sash or Sturdy hold at 1 HP; a Sitrus Berry heals a quarter at half or less. 0 HP: it falls. */
fun switchInHp(data: GameData, me: Side, foe: Side, moveId: String, field: Field): SwitchIn {
    val hit = moveHit(data, foe, moveId, me, field)
    val hp = hit.damage.defenderHp.toDouble()
    var left = hp - meanDamage(hit.damage)
    var item = me.item
    if (left <= 0 && hit.damage.holdsOn) { left = 1.0; if (item == "focussash") item = null }
    if (left > 0 && left <= hp / 2 && item == "sitrusberry") { left += hp / 4; item = null }
    return SwitchIn(if (left <= 0) 0 else (left * 100 / hp).toInt().coerceIn(1, 100), item)
}

/** Covered: two answers, one hard. Thin: some. Open: none (2.2). */
fun stateOf(answers: List<Answer>): ThreatState = when {
    answers.size >= 2 && answers.any { it.kind == AnswerKind.HARD } -> ThreatState.COVERED
    answers.isNotEmpty() -> ThreatState.THIN
    else -> ThreatState.OPEN
}

/** The plan a style can lean on, when a member of the team sets it. */
private fun planOf(style: StyleRead, team: List<TeamMember>): SpeedMode? {
    val cols = listOfNotNull(style.style.column, style.second?.column)
    return when {
        2 in cols && team.any { "trickroom" in it.facts.moveIds } -> SpeedMode.TRICK_ROOM
        1 in cols && team.any { "tailwind" in it.facts.moveIds } -> SpeedMode.TAILWIND
        else -> null
    }
}

fun threatNeeds(
    data: GameData, team: List<TeamMember>, foes: List<Foe>, doubles: Boolean, style: StyleRead, left: Set<String>, cache: AnalysisCache,
    checkCancel: () -> Unit = {},
): List<ThreatNeed> {
    val plan = planOf(style, team)
    return foes.map { foe ->
        val answers = team.mapNotNull { m -> checkCancel(); answer(data, m, foe, doubles, plan, cache) }
        val safe = team.filter { m -> safeSwitchIn(data, m, foe, doubles, cache) }.map { it.slot }
        ThreatNeed(foe.key, foe.species, answers, safe, stateOf(answers), foe.key in left)
    }
}

private fun answer(data: GameData, m: TeamMember, foe: Foe, doubles: Boolean, plan: SpeedMode?, cache: AnalysisCache): Answer? {
    val own = broughtField(data, m.threat.side, foe.threat.side, doubles) // only what the two bring (2026-12-16 ruling)
    val full = cache.pair(m.build, foe.slot, doubles) { judge(data, m.threat, foe.threat, own) } // the Threats tab's own entry
    if (full.bout.matchup == Matchup.WINS) {
        val theirs = full.bout.theirs?.moveId ?: return Answer(m.slot, AnswerKind.HARD, full.bout.mine?.moveId) // nothing of theirs hurts it
        val hard = cache.pair(m.build, foe.slot, doubles, "switch-in") {
            val s = switchInHp(data, m.threat.side, foe.threat.side, theirs, own)
            s.hp > 0 && duelJudge.judge(data, m.threat.copy(side = m.threat.side.copy(hpPercent = s.hp, item = s.item)), foe.threat, own).matchup == Matchup.WINS
        }
        return Answer(m.slot, if (hard) AnswerKind.HARD else AnswerKind.SOFT, full.bout.mine?.moveId)
    }
    if (plan == null) return null
    val won = cache.pair(m.build, foe.slot, doubles, plan) {
        turnDuel(data, m.threat, foe.threat, own, trickRoom = plan == SpeedMode.TRICK_ROOM, tailwind = plan == SpeedMode.TAILWIND).matchup == Matchup.WINS
    }
    return if (won) Answer(m.slot, AnswerKind.SOFT, null, plan) else null
}

/** Takes at most half its HP (highest roll, no critical hit) from each of the threat's moves, its own Intimidate counted (2.2). */
fun safeSwitchIn(data: GameData, m: TeamMember, foe: Foe, doubles: Boolean, cache: AnalysisCache): Boolean = cache.pair(m.build, foe.slot, doubles, "safe") {
    val own = broughtField(data, m.threat.side, foe.threat.side, doubles)
    foe.threat.moves.all { id -> moveHit(data, foe.threat.side, id, m.threat.side, own).damage.maxPercent <= 50.0 }
}
```

Add one line to `AnalysisCache.pair`'s comment: one key holds one kind of result; the needs check tags its own entries with `field` (`"switch-in"`, `"safe"`, `"ko"`, the plan) beside the Threats tab's untagged `Judged`.

- [ ] **Step 5: `KoTargets.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.needs

/** Each member's damaging move against each foe: the fewest hits for a likely knock-out (the calc's rule), kept at 1 or 2 (2.3). */
fun koTargets(data: GameData, team: List<TeamMember>, foes: List<Foe>, doubles: Boolean, cache: AnalysisCache, checkCancel: () -> Unit = {}): Map<MoveRef, Map<String, Int>> {
    val out = LinkedHashMap<MoveRef, MutableMap<String, Int>>()
    for (m in team) for (foe in foes) {
        checkCancel()
        val hits: Map<String, Int?> = cache.pair(m.build, foe.slot, doubles, "ko") {
            val own = broughtField(data, m.threat.side, foe.threat.side, doubles)
            m.threat.moves.associateWith { id -> moveHit(data, m.threat.side, id, foe.threat.side, own).let { h -> h.turns?.takeIf { it <= 2 && h.catch != FAILS_IF_HIT } } }
        }
        hits.forEach { (id, n) -> if (n != null) out.getOrPut(MoveRef(m.slot, id)) { LinkedHashMap() }[foe.key] = n }
    }
    return out
}

fun bestKo(ko: Map<MoveRef, Map<String, Int>>, foes: List<Foe>): Map<String, Int?> =
    foes.associate { f -> f.key to ko.values.mapNotNull { it[f.key] }.minOrNull() }
```

- [ ] **Step 6: Run until green, commit.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.needs.*' -q`. Commit: "Needs check: hard and soft answers, plan-up answers, safe switch-ins, knock-out targets per move".

---

## Task 5: Speed tiers from real spreads, attack mix, item jobs, the assembled NeedsCheck, and the page reading it

Deliverable: `needsCheck` assembles the whole picture once per analysis; `AnalysisCache.needs` keeps it; Summary carries it; the Threats tab counts answers by it (hard and soft, plan-up, safe switch-ins, Leave it); "What your team brings" shows `NeedsCheck.jobs` (the old `Jobs` class is deleted); the player's style and left threats reach the analysis.

**Files:**
- Create: `core/domain/brain/needs/SpeedTiers.kt`.
- Modify: `core/domain/brain/needs/Needs.kt`, `feature/teams/page/TeamAnalysis.kt`, `SummaryPart.kt`, `ThreatsPart.kt`, `TeamJobs.kt`, `SummaryTab.kt` (`fixWords`), `feature/teams/TeamEditorViewModel.kt`, `feature/teams/TeamEditorScreen.kt`.
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/needs/SpeedTiersTest.kt`, `NeedsCheckTest.kt`, `NeedsBenchmarkTest.kt`; update `SummaryPartTest.kt`, `TeamPartsTest.kt`, `PairDuelTest.kt` (headline words), `TeamPageLogicTest.kt` where they read the old `JobKind`.

Consumes: Tasks 2, 3 and 4. Produces:

```kotlin
data class SpeedSet(val speed: Int, val share: Double, val guess: Boolean = false)
data class SpeedShare(val faster: Double, val tie: Double, val slower: Double) { fun reversed() = SpeedShare(slower, tie, faster) }
data class SpeedTier(val slot: Int, val speed: Int, val vs: Map<String, SpeedShare>)
fun foeSpeedSets(data: GameData, foe: Foe, usage: UsageFormat?, guess: Boolean): List<SpeedSet>
fun shareVs(mine: Int, sets: List<SpeedSet>, trickRoom: Boolean = false): SpeedShare
fun speedAt(data: GameData, slot: TeamSlot, speSp: Int): Int   // final Speed with that many Speed points, Scarf counted
data class AttackMix(val physical: List<Int>, val special: List<Int>, val types: Map<String, List<Int>>, val attackTypes: Map<String, List<Int>>)
enum class ItemJobKind { FASTER, LIVES_ONE_HIT, LASTING_BULK, LIVES_NAMED_HIT, MORE_DAMAGE, SPECIAL_BULK, LONGER_FIELD, MEGA, ONE_EFFECT }
data class ItemJob(val slot: Int, val itemId: String, val kind: ItemJobKind, val text: String)
data class NeedsInput(val data: GameData, val slots: List<TeamSlot>, val doubles: Boolean, val foes: List<Foe>, val usage: UsageFormat?, val guessed: Set<String>, val topList: Boolean, val chosen: Style?, val left: Set<String>)
fun needsCheck(input: NeedsInput, cache: AnalysisCache, checkCancel: () -> Unit = {}): NeedsCheck
fun sharedWeaknesses(team: List<Member>): List<String>
fun attackMix(team: List<TeamMember>): AttackMix
fun itemJobs(team: List<TeamMember>, data: GameData): List<ItemJob>
// team page
AnalysisInput(…, style: Style? = null, left: Set<String> = emptySet())
fun AnalysisCache.needs(input: AnalysisInput, checkCancel: () -> Unit = {}): NeedsCheck   // a member function
SummaryPart(score, jobs, todo, brainPending, needs: NeedsCheck? = null)
ThreatRow(…, state: ThreatState? = null, answersBy: List<Answer> = emptyList(), safe: List<String> = emptyList(), left: Boolean = false)
fun teamJobs(needs: NeedsCheck, data: GameData, slots: List<TeamSlot>): List<Job>
TeamEditorViewModel.onStyle(style: Style?), TeamEditorViewModel.onLeave(foeKey: String, leave: Boolean)
```

- [ ] **Step 1: Write the failing tests.** `SpeedTiersTest.kt`, worked by hand: Sneasler base Speed 120; neutral 32 points = 120 + 20 + 32 = 172, Jolly 189 (172 × 1.1, floored); Choice Scarf ×1.5 = 258 and 283 (283.5 rounds half down). Shares: Jolly 0.6 and Adamant 0.4, Scarf on 25%: 283 → 0.15, 258 → 0.10, 189 → 0.45, 172 → 0.30.

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.topFoe
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedTiersTest {
    private val data = RealData.data
    private val mon = UsageMon(
        "sneasler", 1, 0.5, abilities = listOf(Share("unburden", 1.0)), items = listOf(Share("choicescarf", 0.25), Share("whiteherb", 0.75)),
        moves = listOf(Share("closecombat", 1.0), Share("direclaw", 1.0), Share("fakeout", 1.0), Share("protect", 1.0)),
        spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.6), SpreadShare("Adamant:2/32/0/0/0/32", 0.4)), teammates = emptyList(),
    )
    private val format = UsageFormat("f", "Reg M-D", "2026-11", 1630, 1, listOf("2026-11"), pokemon = listOf(mon))
    private val foe = topFoe(data, Foes.Top(listOf("sneasler"), usage = format), "sneasler")!!
    private val sets = foeSpeedSets(data, foe, format, guess = false)
    private fun r(x: Double) = Math.round(x * 100) / 100.0

    @Test fun spreadsAndScarfShareGiveTheSpeeds() {
        assertEquals(listOf(283 to 0.15, 258 to 0.10, 189 to 0.45, 172 to 0.30), sets.map { it.speed to r(it.share) })
    }

    @Test fun sharesFasterTiedSlowerReversedUnderTrickRoom() {
        fun three(s: SpeedShare) = listOf(r(s.faster), r(s.tie), r(s.slower))
        assertEquals(listOf(0.30, 0.0, 0.70), three(shareVs(180, sets)))
        assertEquals(listOf(0.70, 0.0, 0.30), three(shareVs(180, sets, trickRoom = true)))
        assertEquals(listOf(0.30, 0.45, 0.25), three(shareVs(189, sets))) // the same Speed as 45%: a coin flip
        assertEquals(listOf(1.0, 0.0, 0.0), three(shareVs(360, sets)))     // 180 doubled by Tailwind
    }

    @Test fun noSpreadsMeansTheFoesOwnSetMarkedAGuessWhenItIsOne() {
        assertEquals(listOf(SpeedSet(foe.threat.speed, 1.0, guess = true)), foeSpeedSets(data, foe, null, guess = true))
    }
}
```

`NeedsCheckTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.foeThreats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeedsCheckTest {
    private val data = RealData.data
    private val foes = foeThreats(data, Foes.Team("Rival", SpecTeams.camerupt))
    private fun input(slots: List<TeamSlot>) = NeedsInput(data, slots, true, foes, null, emptySet(), topList = false, chosen = null, left = emptySet())

    /** By hand from SpecTeams.gholdengo: Protect on Gholdengo, Sneasler and Charizard; physical attackers Sneasler, Rillaboom, Incineroar, Garchomp. */
    @Test fun oneCheckHoldsEveryPart() {
        val n = needsCheck(input(SpecTeams.gholdengo), AnalysisCache())
        assertEquals(Style.HYPER_OFFENSE, n.style.style)
        assertEquals(2.0, n.jobs.getValue(JobKind.FAKE_OUT).have, 0.0)
        assertEquals(3, n.protects)
        assertEquals(listOf(1, 2, 3, 4), n.mix.physical.sorted())
        assertEquals(listOf(0, 5), n.mix.special.sorted())
        assertEquals(6, n.speed.size)
        assertEquals(foes.size, n.threats.size)
        assertTrue(n.items.any { it.itemId == "choicescarf" && it.kind == ItemJobKind.FASTER })
    }

    @Test fun lightClaysJobIsScreensLastEightTurns() {
        assertEquals("Screens last 8 turns", needsCheck(input(SpecTeams.heatran), AnalysisCache()).items.single { it.itemId == "lightclay" }.text)
    }

    /** Camerupt (4× Water) and Incineroar are weak to Water, but Rillaboom resists it: not a shared weakness. */
    @Test fun aWeaknessAResistCoversIsNotShared() {
        assertTrue("Water" !in needsCheck(input(SpecTeams.camerupt), AnalysisCache()).sharedWeak)
    }

    @Test fun aWarmCacheGivesTheSameAnswer() {
        val cache = AnalysisCache()
        val a = needsCheck(input(SpecTeams.twoFire), cache)
        assertEquals(a, needsCheck(input(SpecTeams.twoFire), cache))
        val edited = SpecTeams.twoFire.mapIndexed { i, s -> if (i == 2) s.copy(moves = listOf("earthquake", "rockslide", "dragonclaw", "protect")) else s }
        assertEquals(needsCheck(input(edited), AnalysisCache()), needsCheck(input(edited), cache)) // never an old answer
    }
}
```

- [ ] **Step 2: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.needs.*' -q`.

- [ ] **Step 3: `SpeedTiers.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.needs

/**
 * A foe's Speeds by share (2.3): its ladder spreads with its Choice Scarf share; with none, its own set (a guess when the set was).
 * A Mega holds its stone, so never a Scarf.
 */
fun foeSpeedSets(data: GameData, foe: Foe, usage: UsageFormat?, guess: Boolean): List<SpeedSet> {
    val mon = usageMon(usage, foe.species.id)
    val spreads = mon?.spreads.orEmpty().mapNotNull { s -> parseSpread(s.spread, data.rules)?.let { Triple(it.first, it.second, s.p) } }
    if (mon == null || spreads.isEmpty()) return listOf(SpeedSet(foe.threat.speed, 1.0, guess))
    val scarf = if (foe.species.isMega) 0.0 else mon.items.firstOrNull { it.id == "choicescarf" }?.p ?: 0.0
    val total = spreads.sumOf { it.third }
    return spreads.flatMap { (nature, sp, p) ->
        val raw = statsAt50(foe.species.baseStats, legalSp(data, sp), nature, data.rules.maxSpPerStat).spe
        listOfNotNull(SpeedSet(raw, p / total * (1 - scarf)), SpeedSet(effectiveSpeed(raw, SpeedMods(scarf = true)), p / total * scarf).takeIf { scarf > 0 })
    }.groupBy { it.speed }.map { (s, l) -> SpeedSet(s, l.sumOf { it.share }) }.sortedByDescending { it.speed }
}

fun shareVs(mine: Int, sets: List<SpeedSet>, trickRoom: Boolean = false): SpeedShare {
    val s = SpeedShare(sets.filter { mine > it.speed }.sumOf { it.share }, sets.filter { mine == it.speed }.sumOf { it.share }, sets.filter { mine < it.speed }.sumOf { it.share })
    return if (trickRoom) s.reversed() else s
}

/** [slot]'s final Speed with [speSp] Speed points, Choice Scarf counted. */
fun speedAt(data: GameData, slot: TeamSlot, speSp: Int): Int {
    val form = battleSpecies(data, slot) ?: return 0
    val raw = statsAt50(form.baseStats, legalSp(data, slot.sp.copy(spe = speSp)), slot.nature, data.rules.maxSpPerStat).spe
    return effectiveSpeed(raw, SpeedMods(scarf = slot.item == "choicescarf"))
}
```

- [ ] **Step 4: Finish `Needs.kt`.**

```kotlin
data class NeedsInput(
    val data: GameData, val slots: List<TeamSlot>, val doubles: Boolean, val foes: List<Foe>, val usage: UsageFormat?, val guessed: Set<String>,
    val topList: Boolean, val chosen: Style?, val left: Set<String>,
)

/** Spec 3.4: 3 or more weak, or 2 weak and none resists or is immune. */
fun sharedWeaknesses(team: List<Member>): List<String> = ALL_TYPES.filter { t ->
    val weak = team.count { it.takesFrom(t) > 1.0 }
    weak >= 3 || weak == 2 && team.none { it.takesFrom(t) < 1.0 }
}

fun attackMix(team: List<TeamMember>): AttackMix {
    val attackers = team.filter { m -> m.facts.coverage.any { it.id != FAKE_OUT } }
    val (p, s) = attackers.partition { it.facts.physical }
    return AttackMix(
        p.map { it.slot }, s.map { it.slot },
        team.flatMap { m -> m.facts.types.map { it to m.slot } }.groupBy({ it.first }, { it.second }),
        team.flatMap { m -> m.facts.damaging.filter { it.id != FAKE_OUT }.map { it.type to m.slot }.distinct() }.groupBy({ it.first }, { it.second }),
    )
}

/** Spec 2.3's item table. */
fun itemJobs(team: List<TeamMember>, data: GameData): List<ItemJob> = team.mapNotNull { m ->
    val id = m.build.item ?: return@mapNotNull null
    val (kind, text) = when {
        id == "choicescarf" -> ItemJobKind.FASTER to "Faster itself"
        id == "focussash" -> ItemJobKind.LIVES_ONE_HIT to "Lives one hit"
        id == "sitrusberry" || id == "leftovers" -> ItemJobKind.LASTING_BULK to "Lasting bulk"
        id in RESIST_BERRY.values -> ItemJobKind.LIVES_NAMED_HIT to "Lives one ${RESIST_BERRY.entries.first { it.value == id }.key} hit"
        id in setOf("lifeorb", "choiceband", "choicespecs", "expertbelt") || id in TYPE_BOOSTERS -> ItemJobKind.MORE_DAMAGE to "More damage"
        id == "assaultvest" -> ItemJobKind.SPECIAL_BULK to "Special bulk"
        id == "lightclay" -> ItemJobKind.LONGER_FIELD to "Screens last 8 turns"
        id in WEATHER_ROCKS -> ItemJobKind.LONGER_FIELD to "Weather lasts 8 turns"
        id == "terrainextender" -> ItemJobKind.LONGER_FIELD to "Terrain lasts 8 turns"
        m.facts.isMega && m.facts.form.megaItem == id -> ItemJobKind.MEGA to "Mega Evolves"
        else -> ItemJobKind.ONE_EFFECT to (data.itemsById[id]?.name ?: id)
    }
    ItemJob(m.slot, id, kind, text)
}

fun needsCheck(input: NeedsInput, cache: AnalysisCache, checkCancel: () -> Unit = {}): NeedsCheck {
    val data = input.data
    val team = teamMembers(data, input.slots)
    val facts: List<Member?> = input.slots.indices.map { i -> team.firstOrNull { it.slot == i }?.facts }
    val style = detectStyle(facts, input.chosen)
    val ko = koTargets(data, team, input.foes, input.doubles, cache, checkCancel)
    val foeSpeeds = input.foes.associate { f -> f.key to foeSpeedSets(data, f, input.usage, guess = input.topList && (f.key in input.guessed || !f.fromUsage)) }
    return NeedsCheck(
        style = style, jobs = jobCounts(facts, input.doubles, style), protects = team.count { it.facts.hasProtect }, unguarded = unguarded(facts),
        threats = threatNeeds(data, team, input.foes, input.doubles, style, input.left, cache, checkCancel),
        ko = ko, bestKo = bestKo(ko, input.foes),
        speed = team.map { m -> SpeedTier(m.slot, m.threat.speed, foeSpeeds.mapValues { shareVs(m.threat.speed, it.value) }) },
        foeSpeeds = foeSpeeds, mix = attackMix(team), items = itemJobs(team, data), sharedWeak = sharedWeaknesses(team.map { it.facts }),
    )
}
```

- [ ] **Step 5: The page keeps and reads it.**
- `AnalysisInput` gains `val style: Style? = null, val left: Set<String> = emptySet()`.
- `AnalysisCache` gains a small LRU of needs checks (16 entries):

```kotlin
    private data class NeedsKey(val slots: List<TeamSlot>, val foes: Foes, val doubles: Boolean, val style: Style?, val left: Set<String>)
    private val checks = object : LinkedHashMap<NeedsKey, NeedsCheck>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<NeedsKey, NeedsCheck>) = size > 16
    }
    /** The one needs check for [input] (spec 2), worked out once; its duels and damage sit in [pair], so an edit redoes only what changed. */
    fun needs(input: AnalysisInput, checkCancel: () -> Unit = {}): NeedsCheck = NeedsKey(input.slots, input.foes, input.doubles, input.style, input.left).let { k ->
        checks[k] ?: needsCheck(NeedsInput(
            input.data, input.slots, input.doubles, foes(input), (input.foes as? Foes.Top)?.usage, (input.foes as? Foes.Top)?.guessed.orEmpty(),
            topList = input.foes is Foes.Top, chosen = input.style, left = input.left,
        ), this, checkCancel).also { checks[k] = it }
    }
```

- `AnalysisRunner`: a change of `style` or `left` alone recomputes Summary and Threats only (a branch beside the brain one: `old.input.copy(style = input.style, left = input.left) == input -> old.copy(input = input, pending = old.pending + TeamTab.SUMMARY + TeamTab.THREATS)`). `AnalysisRunnerTest` gets one case for it, with `runTest(timeout = 10.seconds)`.
- `summaryPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit)` (the default keeps `SummaryPartTest`'s calls working): `analysisPart` passes its `cache`; `SummaryPart.needs = cache.needs(input, checkCancel)` when a slot is filled, else null; `jobs = needs?.let { teamJobs(it, input.data, input.slots) }.orEmpty()`.
- `threatsPart`: keep `best` (the row's shown duel) as today; take `answers = need.answers.size`, `state = need.state`, `answersBy = need.answers`, `safe = need.safe.map { species name of that slot }`, `left = need.left` from `cache.needs(input, checkCancel).threat(foe.key)`. `ThreatRow.level` reads `state` when present (`COVERED → HANDLED`, `THIN → WATCH`, `OPEN → DANGER`), else the old answer count, so older tests keep passing. Rows left on purpose sort after all others. `threatLabel`: `COVERED → "Covered, N answers"`, `THIN → "Thin, 1 answer"` / `"Thin, N answers"`, `OPEN → "No answer"`, left → `"Left on purpose"`. `threatHeadline` reads `"3 of 20 have no answer, 5 thin"`, `"All 20 answered, 4 thin"` or `"All 20 covered"`; update `PairDuelTest.theHeadlineCountsThinAnswersAndNamesWhoTheyHangOn` to these words (`"All 5 answered, 4 thin"`, `"1 of 3 has no answer, 1 thin"`, `"2 of 2 have no answer"`, `"All 2 covered"`) and `ThreatLevel.WATCH`'s label from "One answer" to "Thin".
- `TeamJobs.kt`: delete the `Jobs` class, the old `JobKind`, `FASTER_IN`, `FAST`, `WHOLE_SIDE_SPEED`; keep `JobStatus`, `JobLine`, `Job` (its `kind` is now `needs.JobKind`), `PREFERRED`, `nameList`. New body:

```kotlin
/**
 * "What your team brings" from the one needs check (spec 2.1): every job with a need or someone doing it, done ones first, with who
 * does it with what. [JobStatus.NOT_YET]: short, but a free move or an unpicked ability could still do it.
 */
fun teamJobs(needs: NeedsCheck, data: GameData, slots: List<TeamSlot>): List<Job> = needs.jobs.filter { (_, c) -> c.need > 0 || c.have > 0 }.map { (k, c) ->
    fun name(id: String) = data.movesById[id]?.name ?: data.abilitiesById[id]?.name ?: data.itemsById[id]?.name ?: id
    val who = c.sources.filter { it.credit > 0 }.groupBy { it.id }
        .map { (id, s) -> JobLine(name(id) + (s.first().note?.let { " ($it)" } ?: ""), s.map { slots[it.slot].speciesId?.let(data.speciesById::get)?.name.orEmpty() }) }
    val status = when {
        !c.short -> JobStatus.DONE
        c.have > 0 -> JobStatus.PARTLY
        openChoice(k, data, slots) != null -> JobStatus.NOT_YET
        else -> JobStatus.MISSING
    }
    Job(k, status, who, jobNote(k, c, needs.style.style, data, slots))
}.sortedBy { when (it.status) { JobStatus.DONE, JobStatus.PARTLY -> 0; JobStatus.NOT_YET -> 1; JobStatus.MISSING -> 2 } }
```

`jobNote` (one plain sentence or null): short → `"${style.label} wants ${need.fmt()}; you have ${have.fmt()}."` (`fmt` drops ".0" and writes 0.5 as "half"); Speed control with `mustMissing` → `"${style.label} wants 2 ways to control Speed, one of them ${mustMode.label}."`; a half Intimidate → `"Only until it Mega Evolves."`; not yet → `openChoice`'s sentence ("Garchomp learns Protect and has a free move."). `openChoice` is the old `Jobs.open()` moved to a private top-level function that reads Task 3's job tables, same behaviour.
- `SummaryTab.fixWords(kind: JobKind)`: "Ways to add Fake Out", "Ways to draw attacks", "Ways to control Speed", "Ways to add a switch-out move", "Ways to add Intimidate", "Ways to hit both foes", "Ways to set weather", "Ways to set terrain", "Ways to add screens", "Ways to add healing", "Ways to buy a safe turn", "Ways to stop a foe", "Ways to add Protect".
- `TeamEditorViewModel(…, advice: AdviceMemory = NoAdviceMemory)`: collects `advice.choices(teamId)` into the input flow and passes `style`/`left` into `AnalysisInput`; `onStyle(style)` and `onLeave(foeKey, leave)` write through it on `viewModelScope`. `TeamEditorScreen` passes `SavedAdvice(container.preferences)`. `TeamEditorViewModelTest` gets one case (inline dispatcher, `runTest(timeout = 10.seconds)`): `onStyle(Style.BALANCE)` reaches `analysis.value.input.style`.
- `SummaryPartTest`'s "jobs the checklist also judges" test becomes: for `handTeam`, every job `teamJobs` calls Done has `needs.jobs[k].short == false`, and every short job is not Done. `TeamPartsTest`'s Intimidate case reads `needs.jobs.getValue(JobKind.INTIMIDATE).have`.

- [ ] **Step 6: The speed budget.** `NeedsBenchmarkTest` (`@Test(timeout = 120_000)`): build the 20 bundled ladder threats (`foeThreats(data, Foes.Top(threatList(ThreatSettings(), true, data, usage, null, null) { emptyList() }.ids, usage = usage.doubles))`), warm up three cold runs of `needsCheck` on `SpecTeams.gholdengo`, then time a cold run (fresh cache) and a one-member edit (warm cache, Garchomp's Dragon Claw swapped for Protect); print both; assert the edit under 100 ms and the cold run under 1,500 ms on the PC JVM (a mid-range phone is about 3x slower: 300 ms for the edit a player waits on). A miss is fixed in the duel's cost, never by raising the number.

- [ ] **Step 7: Run the page and needs tests, then the suite; commit.** "Needs check assembled once per analysis; Threats count hard and soft answers and safe switch-ins; What your team brings reads the needs check".

---

## Task 6: Costs data and owned items

Deliverable: `assets/meta/costs.json` comes from the data pipeline like the other meta files and the app reads it; My Pokémon has an Items tab where the player ticks owned items and Mega Stones (searchable, stones grouped), kept by `OwnedItemsStore` and carried in backups.

**Files:**
- Create: `data-pipeline/src/meta/build-costs.ts`, `data-pipeline/costs-extra.json`, `data-pipeline/test/meta-costs.test.ts`; `core/data/meta/Costs.kt`; `core/data/OwnedItems.kt`; `feature/collection/OwnedItemsTab.kt`.
- Modify: `data-pipeline/package.json` (script), `data-pipeline/src/meta/types.ts` (`CostFile`), `core/data/meta/MetaRepository.kt`, `AppContainer.kt` (`ownedItems`, and `BackupStores(…, ownedItems)` at line 94), `feature/collection/CollectionScreen.kt`, `feature/collection/CollectionViewModel.kt`, `feature/teams/BackupExtras.kt`.
- Generated: `data/costs.json`, `app/src/main/assets/meta/costs.json`.
- Test: `app/src/test/java/app/pokihelp/core/data/meta/CostsTest.kt`, `app/src/test/java/app/pokihelp/core/data/OwnedItemsStoreTest.kt`, `app/src/test/java/app/pokihelp/feature/teams/BackupExtrasTest.kt` (add), `MetaRepositoryTest.kt` (add).

Consumes: nothing. Produces:

```kotlin
@Serializable data class VpCosts(val statPoint: Int = 5, val move: Int = 250, val ability: Int = 500, val nature: Int = 500, val recruit: Int = 2500)
@Serializable data class CostFile(val schema: Int, val version: Long, val generatedAt: String, val source: String, val sourceUrl: String, val vp: VpCosts, val items: Map<String, Int> = emptyMap())
fun parseCostFile(text: String): CostFile
fun costProblems(f: CostFile): List<String>
val MetaRepository.costs: StateFlow<CostFile?>
class OwnedItemsStore(store: DataStore<Prefs>, io: CoroutineContext = Dispatchers.Default) { val items: Flow<Set<String>>; suspend fun set(id: String, owned: Boolean): Boolean; suspend fun addAll(ids: Set<String>): Int }
BackupExtras(…, ownedItems: Set<String> = emptySet())
```

- [ ] **Step 1: Write the failing pipeline test.** `data-pipeline/test/meta-costs.test.ts`:

```ts
import { test } from "node:test";
import assert from "node:assert/strict";
import { buildCosts, costProblems } from "../src/meta/build-costs.ts";
import type { GameData } from "../src/types.ts";

const champions = (items: string[]) => ({ species: [], moves: [], abilities: [], items: items.map((id) => ({ id })) }) as unknown as GameData;
const extra = { source: "Wolfey's Champions guide", sourceUrl: "https://www.smogon.com/", vp: { statPoint: 5, move: 250, ability: 500, nature: 500, recruit: 2500 }, items: { lifeorb: 1000 } };

test("costs: the hand-kept VP costs and item prices become the published file", () => {
  const f = buildCosts(extra, 3, new Date("2026-12-16T00:00:00Z"));
  assert.deepEqual([f.schema, f.version, f.vp.move, f.items.lifeorb], [1, 3, 250, 1000]);
});

test("costs: an unknown item, a price below 1 or a missing VP cost cannot be published", () => {
  const ok = buildCosts(extra, 1, new Date());
  assert.deepEqual(costProblems(ok, champions(["lifeorb"])), []);
  assert.match(costProblems(buildCosts({ ...extra, items: { nosuchitem: 5 } }, 1, new Date()), champions(["lifeorb"])).join(), /unknown item nosuchitem/);
  assert.match(costProblems(buildCosts({ ...extra, items: { lifeorb: 0 } }, 1, new Date()), champions(["lifeorb"])).join(), /lifeorb: price 0/);
  assert.match(costProblems(buildCosts({ ...extra, vp: { ...extra.vp, move: 0 } }, 1, new Date()), champions(["lifeorb"])).join(), /vp.move/);
});
```

- [ ] **Step 2: Run it and watch it fail.** `cd data-pipeline && npx tsx --test test/meta-costs.test.ts`.

- [ ] **Step 3: `build-costs.ts` and the source file.**

```ts
import { readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { nextDataVersion } from "../version.ts";
import type { GameData } from "../types.ts";
import type { CostFile } from "./types.ts";
import { ids, publishMeta, repoPath, sizeProblem } from "./validate-meta.ts";

export interface CostExtra { source: string; sourceUrl: string; vp: CostFile["vp"]; items: Record<string, number> }

/** costs-extra.json is kept by hand from the cited guide: only prices that guide states. An item with none shows "price not known". */
export function buildCosts(extra: CostExtra, version: number, now: Date): CostFile {
  return { schema: 1, version, generatedAt: now.toISOString(), source: extra.source, sourceUrl: extra.sourceUrl, vp: extra.vp, items: extra.items };
}

export function costProblems(f: CostFile, d: GameData): string[] {
  const out: string[] = [];
  for (const k of ["statPoint", "move", "ability", "nature", "recruit"] as const) if (!(f.vp[k] > 0)) out.push(`vp.${k} is ${f.vp[k]}`);
  const known = ids(d).items;
  for (const [id, p] of Object.entries(f.items)) {
    if (!known.has(id)) out.push(`unknown item ${id}`);
    if (!Number.isInteger(p) || p < 1) out.push(`${id}: price ${p}`);
  }
  return [...out, ...sizeProblem(f)];
}

/** `npm run build-costs` */
if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const champions: GameData = JSON.parse(readFileSync(repoPath("data/champions.json"), "utf8"));
  const extra: CostExtra = JSON.parse(readFileSync(repoPath("data-pipeline/costs-extra.json"), "utf8"));
  const now = new Date();
  await publishMeta<CostFile>("costs.json", async (old) => buildCosts(extra, nextDataVersion(old, now), now), (f) => costProblems(f, champions));
}
```

`types.ts` gains `export interface CostFile { schema: number; version: number; generatedAt: string; source: string; sourceUrl: string; vp: { statPoint: number; move: number; ability: number; nature: number; recruit: number }; items: Record<string, number> }`. `package.json` gains `"build-costs": "tsx src/meta/build-costs.ts"`.

`costs-extra.json` starts with the VP change costs the spec cites from Wolfey's guide and an empty `items` map:

```json
{ "source": "Wolfey's Pokémon Champions guide", "sourceUrl": "https://www.smogon.com/", "vp": { "statPoint": 5, "move": 250, "ability": 500, "nature": 500, "recruit": 2500 }, "items": {} }
```

Item and Mega Stone prices go in only with the guide's figure for each (copied by a person, one per line in the commit message); until then every item not owned honestly says "price not known" and ranks where 3.7 puts unknown prices. The `sourceUrl` must be on a host `safeLink` allows (smogon.com, limitlesstcg.com, pokemonshowdown.com); point it at the guide's thread there.

Run `cd data-pipeline && npm run build-costs` to write `data/costs.json` and `app/src/main/assets/meta/costs.json`.

- [ ] **Step 4: The app reads it.** `Costs.kt`:

```kotlin
package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable

/** Champions VP costs (spec 3.7). */
@Serializable data class VpCosts(val statPoint: Int = 5, val move: Int = 250, val ability: Int = 500, val nature: Int = 500, val recruit: Int = 2500)

/** costs.json: change costs and the prices of items and Mega Stones the cited guide states. A missing item has no known price. */
@Serializable
data class CostFile(
    val schema: Int, val version: Long, val generatedAt: String, val source: String, val sourceUrl: String,
    val vp: VpCosts = VpCosts(), val items: Map<String, Int> = emptyMap(),
)

fun parseCostFile(text: String): CostFile = GameJson.decodeFromString(CostFile.serializer(), text).let { it.copy(sourceUrl = safeLink(it.sourceUrl).orEmpty()) }

fun costProblems(f: CostFile): List<String> = buildList {
    if (f.schema != META_SCHEMA) add("unsupported schema ${f.schema}")
    with(f.vp) { if (listOf(statPoint, move, ability, nature, recruit).any { it <= 0 }) add("a VP cost below 1") }
    f.items.forEach { (id, p) -> if (p <= 0) add("$id: price $p") }
}
```

`MetaRepository`: `private val costSlot = Slot("costs.json", ::parseCostFile, ::costProblems, optional = true) { it.version }`, added to `slots`; `val costs: StateFlow<CostFile?> = costSlot.state.asStateFlow()`. `CostsTest` parses the bundled asset and asserts `costProblems` is empty and `vp == VpCosts()`. `MetaRepositoryTest` gets a case: a bundled costs file loads, a missing one leaves `costs.value` null and the check result unchanged (optional).

- [ ] **Step 5: `OwnedItemsStore` test, then code.** `OwnedItemsStoreTest` (temp-file DataStore as `CollectionStoreTest` does, `runTest(timeout = 10.seconds)`, an `UnconfinedTestDispatcher` passed as `io`): empty at first; `set("lifeorb", true)` then `set("charizarditey", true)` reads both; `set("lifeorb", false)` removes it; `addAll(setOf("a", "lifeorb"))` returns the number added.

```kotlin
package app.pokihelp.core.data

/** Owned items and Mega Stones (spec 3.7), in the collection's DataStore under "owned_items". Costs read them: an owned one is free. */
class OwnedItemsStore(private val store: DataStore<Prefs>, private val io: CoroutineContext = Dispatchers.Default) {
    private val key = stringSetPreferencesKey("owned_items")
    val items: Flow<Set<String>> = store.data.map { it[key].orEmpty() }.catch { if (it is IOException) emit(emptySet()) else throw it }.distinctUntilChanged().flowOn(io)
    /** False when it could not be saved. */
    suspend fun set(id: String, owned: Boolean): Boolean = try {
        store.editFully(io) { p -> val now = p[key].orEmpty(); p[key] = if (owned) now + id else now - id }; true
    } catch (e: IOException) { false }
    /** Adds [ids] (a restore only adds); how many were new, or -1 when it could not be saved. */
    suspend fun addAll(ids: Set<String>): Int = try {
        var n = 0
        store.editFully(io) { p -> val now = p[key].orEmpty(); n = (ids - now).size; p[key] = now + ids }; n
    } catch (e: IOException) { -1 }
}
```

`AppContainer`: `val ownedItems = OwnedItemsStore(context.collectionDataStore)`.

- [ ] **Step 6: Backups.** `BackupExtras.ownedItems: Set<String> = emptySet()`; `encodeExtras` writes `"ownedItems"` as a string array when not empty; `decodeExtras` reads it like `favorites`; `PART_LIMITS["ownedItems"] = 5_000`; `BackupStores` takes `ownedItems: OwnedItemsStore` (also in `BackupExtrasTest`'s construction), `read` adds `ownedItems.items.first()`, `restore` calls `addAll` and says `"N items"` / fails as `"items"`. `BackupExtrasTest`: encode then decode keeps the set; a file without the key reads empty; restoring adds and reports "2 items".

- [ ] **Step 7: The Items tab.** `CollectionScreen`: `TABS = listOf("Pokémon", "Items", "Progress")`; tab 1 is `OwnedItemsTab`:

```kotlin
/**
 * My Pokémon, Items (spec 3.7): every Champions item, searchable, a tick per item; Mega Stones grouped under their own heading.
 * Suggestions count an owned item or stone as free. Each row: the item's own icon (ItemIcons), its name, a 48dp checkbox row.
 */
@Composable
internal fun OwnedItemsTab(data: GameData, owned: Set<String>, onSet: (id: String, owned: Boolean) -> Unit, modifier: Modifier = Modifier)
```

Shown words: the search bar placeholder "Search ${n} items"; headings "Mega Stones" and "Other items"; the count line "${owned.size} owned"; empty search: `EmptyState(BittoPose.NoResults, "Nothing found", "Check the spelling.")`; the row's spoken text "${name}, owned" / "${name}, not owned". Items: `data.items` minus `data.notInChampionsItems`, sorted by name; stones are the ids in `data.species.mapNotNull { it.megaItem }`. `CollectionViewModel` takes `ownedItems: OwnedItemsStore` and exposes `items: StateFlow<Set<String>>` and `setItem(id, owned)` (a failed save posts "Couldn't save. Try again." through `messages`).

- [ ] **Step 8: Run, then commit.** Pipeline test, `GW testDebugUnitTest --tests 'app.pokihelp.core.data.*' --tests 'app.pokihelp.feature.teams.BackupExtrasTest' --tests 'app.pokihelp.feature.collection.*' -q`, then the suite. Commit: "Costs file from the data pipeline; owned items and Mega Stones in My Pokémon, in backups".

---

## Task 7: The suggestion engine (rules 3.1 to 3.7 and 3.9)

Deliverable: `adviceList(input, cache, filter)` returns every change that adds something new, each with what it fixes (named target), its cost in VP (and what it loses), its group, kind and value, in the spec's order, and each proven by `settledAnalysis` before it is returned; covered threats get nothing; thin and open threats nothing fixes are listed as "Gaps you're leaving"; left threats go last. The second Fire move scores zero.

**Files:**
- Create: `core/domain/brain/advice/AdviceModel.kt`, `Gains.kt`, `Candidates.kt`, `AdviceEngine.kt`, `PlainWords.kt`.
- Create: `feature/teams/page/FixIt.kt` with only `settledAnalysis` (copied as is from `git show origin/t2a:app/src/main/java/app/pokihelp/feature/teams/page/FixIt.kt`) and a new `solves`.
- Modify: `core/domain/brain/BrainApi.kt` (`Fix.SetSpread`), `feature/teams/weakness/WeaknessLogic.kt` (`applyFix` branch), `feature/teams/brainui/EditorBrainLogic.kt` (`fixTitle` and `applyFix` branches).
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/advice/AdviceOrderTest.kt`, `AdviceRulesTest.kt`, `PlainWordsTest.kt`.

Consumes: Tasks 2 to 6; `GapFiller.rank`, `BuildAdvisor.learnable`, `BuildAdvisor.replaceIndices`, `BuildAdvisor.needs`, `applyFix` (weakness), `DefaultTeamBrain.threats/member`, `CostFile`, `OwnedItemsStore`. Produces:

```kotlin
// BrainApi.kt
data class SetSpread(val slot: Int, val nature: Nature, val sp: Stats, override val reason: Reason) : Fix
// AdviceModel.kt (package app.pokihelp.core.domain.brain.advice)
data class Fixed(val key: String, val kind: ProblemKind, val text: String, val left: Boolean = false)
sealed interface Problem { val button: String; fun matches(row: AdviceRow): Boolean
    data class Job(val kind: JobKind); data class Guard(val slot: Int, val name: String); data class Threat(val foe: String, val name: String, val answers: Int)
    data class SharedWeakness(val type: String, val users: Set<String>); data class Member(val slot: Int, val name: String)
    data class Speed(val slot: Int, val name: String); data class Bulk(val slot: Int, val name: String); data class SafeSwitch(val foe: String, val name: String) }
enum class FixGroup(val heading: String) { SEVERAL("Fixes two or more problems"), ONE("Fixes one problem"), PATCH("Patches") }
enum class FixKind { SET_CHANGE, OWNED, NOT_OWNED }
data class AdviceCost(val vp: Int?, val priceKnown: Boolean = true, val text: String, val loses: List<Fixed> = emptyList()) { val rank: Double }
data class AdviceRow(val fix: Fix, val slots: List<TeamSlot>, val title: String, val fixes: List<Fixed>, val cost: AdviceCost, val kind: FixKind, val value: Double) { val onlyLeft: Boolean; val count: Int }
data class AdviceList(val rows: List<AdviceRow>, val gaps: List<ThreatNeed>, val left: List<ThreatNeed>)
fun jobFixWords(kind: JobKind): String
// Gains.kt
class Words(val data: GameData, val slots: List<TeamSlot>, val foes: List<Foe>)
fun gains(before: NeedsCheck, after: NeedsCheck, words: Words): List<Fixed>
fun losses(before: NeedsCheck, after: NeedsCheck, words: Words): List<Fixed>
fun deadMoves(needs: NeedsCheck, slots: List<TeamSlot>, data: GameData): Set<MoveRef>
// AdviceEngine.kt
fun adviceList(input: AnalysisInput, cache: AnalysisCache, ownedItems: Set<String>, costs: CostFile?, filter: Problem? = null, checkCancel: () -> Unit = {}): AdviceList
fun groupOf(row: AdviceRow, filter: Problem?): FixGroup
fun orderFor(filter: Problem?): Comparator<AdviceRow>
internal class AdviceContext(...)
internal fun evaluate(ctx: AdviceContext, fix: Fix, claims: List<Fixed> = emptyList()): AdviceRow?
// FixIt.kt (page)
fun settledAnalysis(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit = {}): TeamAnalysis
fun solves(row: AdviceRow, before: TeamAnalysis, after: TeamAnalysis): Boolean
// PlainWords.kt
val NEVER_SHOWN: List<String>
fun plainProblems(text: String): List<String>
```

- [ ] **Step 1: Write the failing order tests (pure).** `AdviceOrderTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.advice

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.ProblemKind
import app.pokihelp.core.domain.brain.Reason
import org.junit.Assert.assertEquals
import org.junit.Test

class AdviceOrderTest {
    private fun row(name: String, kind: FixKind, vp: Int?, fixes: Int, value: Double = 1.0, priceKnown: Boolean = true, left: Boolean = false, slot: Int = 0) = AdviceRow(
        Fix.SetAbility(slot, name, Reason(name, name)), emptyList(), name,
        List(fixes) { Fixed("ko:$name$it", ProblemKind.NEW_KO, "x", left) }, AdviceCost(vp, priceKnown, ""), kind, value,
    )
    private fun order(filter: Problem?, vararg r: AdviceRow) = r.sortedWith(orderFor(filter)).map { it.title }

    /** 3.5: one slot, two jobs beats one job, whatever it costs. */
    @Test fun twoProblemsBeforeOne() = assertEquals(listOf("two", "one"), order(null, row("one", FixKind.SET_CHANGE, 0, 1), row("two", FixKind.NOT_OWNED, null, 2)))

    /** 3.7: in a group, VP first, then kind, then value. An unknown item price sits after 500 VP changes and before Pokémon not owned. */
    @Test fun cheapestFirstThenKindThenValue() = assertEquals(
        listOf("free owned", "move 250", "ability 500", "price not known", "not owned"),
        order(null, row("not owned", FixKind.NOT_OWNED, null, 1, 9.0), row("ability 500", FixKind.SET_CHANGE, 500, 1), row("move 250", FixKind.SET_CHANGE, 250, 1),
            row("price not known", FixKind.OWNED, null, 1, priceKnown = false), row("free owned", FixKind.OWNED, 0, 1)),
    )

    /** 3.3: for one member's problem, its own set first, then an owned teammate, then one not owned, before cost. */
    @Test fun fixTheSetFirstForAOneMemberProblem() = assertEquals(
        listOf("set 500", "owned 0", "not owned"),
        order(Problem.Member(0, "Garchomp"), row("owned 0", FixKind.OWNED, 0, 1), row("not owned", FixKind.NOT_OWNED, null, 1), row("set 500", FixKind.SET_CHANGE, 500, 1)),
    )

    /** 3.4: for a shared weakness, every teammate before any set change, which become Patch rows. */
    @Test fun teammatesBeforePatchesForASharedWeakness() {
        val p = Problem.SharedWeakness("Water", emptySet())
        val patch = row("berry 0", FixKind.SET_CHANGE, 0, 1)
        assertEquals(listOf("owned 0", "not owned", "berry 0"), order(p, patch, row("not owned", FixKind.NOT_OWNED, null, 1), row("owned 0", FixKind.OWNED, 0, 1)))
        assertEquals(FixGroup.PATCH, groupOf(patch, p))
    }

    /** 2.2: suggestions for a threat left on purpose go to the end. */
    @Test fun leftOnPurposeGoesLast() = assertEquals(listOf("kept", "left"), order(null, row("left", FixKind.SET_CHANGE, 0, 2, left = true), row("kept", FixKind.NOT_OWNED, null, 1)))
}
```

- [ ] **Step 2: Write the failing rule tests (real teams).** `AdviceRulesTest.kt`; foes are the 20 bundled ladder threats; the brain is `BrainFixtures.brain()`:

```kotlin
package app.pokihelp.core.domain.brain.advice

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatList
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.needs.SpecTeams
import app.pokihelp.core.domain.brain.needs.ThreatState
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AdviceRulesTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val top = Foes.Top(threatList(ThreatSettings(), true, data, usage, null, null) { emptyList() }.ids, usage = usage.doubles)
    private val roster = teamRoster(data).mapTo(HashSet()) { it.id }
    private fun input(slots: List<TeamSlot>) = AnalysisInput(data, roster, slots, true, BrainFixtures.brain(), top)
    private fun list(slots: List<TeamSlot>, filter: Problem? = null) = adviceList(input(slots), AnalysisCache(), emptySet(), null, filter)
    private fun type(f: Fix) = (f as? Fix.AddMove)?.moveId?.let { data.movesById[it]?.type }

    /** 3.1: Heat Wave and Flare Blitz already reach every Fire knock-out, so no Fire move is offered to anyone; Garchomp's Fire Blast scores zero. */
    @Test fun oneJobOneMove() {
        assertTrue(list(SpecTeams.twoFire).rows.none { type(it.fix) == "Fire" })
        val ctx = contextFor(input(SpecTeams.twoFire), AnalysisCache(), emptySet(), null)!!
        assertNull(evaluate(ctx, Fix.AddMove(2, "fireblast", 3, app.pokihelp.core.domain.brain.Reason("t", "t"))))
    }

    /** 3.1 and fixture 1: two Fake Outs meet Hyper offense's one, so Fake Out scores zero on every member that learns it. */
    @Test fun aThirdFakeOutScoresZero() {
        val ctx = contextFor(input(SpecTeams.gholdengo), AnalysisCache(), emptySet(), null)!!
        listOf(1).forEach { i -> assertNull(evaluate(ctx, Fix.AddMove(i, "fakeout", 3, app.pokihelp.core.domain.brain.Reason("t", "t")))) } // Sneasler
    }

    /** 3.6: a covered threat gets no suggestion; thin and open ones nothing fixes are listed as gaps. */
    @Test fun twoAnswersIsEnough() {
        val l = list(SpecTeams.twoFire)
        val before = AnalysisCache().needs(input(SpecTeams.twoFire))
        l.rows.flatMap { it.fixes }.filter { it.key.startsWith("threat:") }.forEach { f ->
            assertTrue(f.text, before.threat(f.key.removePrefix("threat:"))!!.state != ThreatState.COVERED)
        }
        l.gaps.forEach { assertTrue(it.state != ThreatState.COVERED && !it.left) }
    }

    /** 3.2 and 3.9: every row names what it fixes and a target or a job, and its cost in VP or "price not known" or "Not owned". */
    @Test fun everyRowNamesItsFixAndCost() {
        list(SpecTeams.twoFire).rows.forEach { r ->
            assertTrue(r.title, r.fixes.isNotEmpty() && r.fixes.all { it.text.isNotBlank() })
            assertTrue(r.cost.text, r.cost.text.contains("VP") || r.cost.text.contains("price not known") || r.cost.text.contains("Not owned") || r.cost.text.startsWith("Free"))
        }
    }

    /** 3.9: Garchomp's empty fourth move is only offered a move with a target or a job. */
    @Test fun anEmptyMoveIsFilledOnlyWithPurpose() {
        list(SpecTeams.twoFire).rows.filter { (it.fix as? Fix.AddMove)?.slot == 2 }.forEach { r ->
            assertTrue(r.title, r.fixes.any { it.key.startsWith("ko:") || it.key.startsWith("job:") || it.key.startsWith("threat:") })
        }
    }

    /** 3.3: filtered to one member, its own changes come first. */
    @Test fun aMembersOwnSetFirst() {
        val rows = list(SpecTeams.twoFire, Problem.Member(2, "Garchomp")).rows
        assertEquals(rows.sortedWith(orderFor(Problem.Member(2, "Garchomp"))), rows)
        assertTrue(rows.takeWhile { it.kind == FixKind.SET_CHANGE }.all { (it.fix as? Fix.AddMove)?.slot == 2 || (it.fix as? Fix.SetAbility)?.slot == 2 || (it.fix as? Fix.SetSpread)?.slot == 2 })
    }

    /** Spec 10: a suggestion is shown only after settledAnalysis agrees it solves what it claims. */
    @Test fun everyRowIsProven() {
        val i = input(SpecTeams.twoFire)
        val before = app.pokihelp.feature.teams.page.settledAnalysis(i)
        list(SpecTeams.twoFire).rows.take(8).forEach { r ->
            assertTrue(r.title, app.pokihelp.feature.teams.page.solves(r, before, app.pokihelp.feature.teams.page.settledAnalysis(i.copy(slots = r.slots))))
        }
    }
}
```

`PlainWordsTest.kt`:

```kotlin
package app.pokihelp.core.domain.brain.advice

import org.junit.Assert.assertEquals
import org.junit.Test

class PlainWordsTest {
    @Test fun theNeverShownWordsAreFoundAsWholeWords() {
        assertEquals(listOf("OHKO"), plainProblems("An OHKO on Heatran"))
        assertEquals(listOf("speed tie"), plainProblems("A speed tie with Floette"))
        assertEquals(emptyList<String>(), plainProblems("Checking changes… knocks out Heatran in one hit"))
        assertEquals(listOf("pivot", "STAB"), plainProblems("A pivot with STAB"))
    }
}
```

- [ ] **Step 3: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.advice.*' -q`.

- [ ] **Step 4: `Fix.SetSpread` everywhere a `Fix` is matched.** `BrainApi.kt` adds `data class SetSpread(val slot: Int, val nature: Nature, val sp: Stats, override val reason: Reason) : Fix`. `WeaknessLogic.applyFix`: `is Fix.SetSpread -> { val s = slots.getOrNull(fix.slot)?.takeIf { it.speciesId != null } ?: return null; Applied(with(fix.slot, s.copy(nature = fix.nature, sp = legalSp(data, fix.sp))), "New Stat Points for ${name(fix.slot)}") }`. `EditorBrainLogic.fixTitle`: `is Fix.SetSpread -> "New Stat Points for ${at(fix.slot)}"`; `EditorBrainLogic.applyFix`: apply through `actions.onSp` and `actions.onNature` (the editor's own actions, so Undo and history work). `grep -rn "is Fix.OpenCounters" app/src/main` lists every exhaustive `when`; each gets the branch.

- [ ] **Step 5: `AdviceModel.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.advice

/** One problem a change fixes or causes, under a stable key: "job:FAKE_OUT", "guard:3", "threat:<foe>", "safe:<foe>", "ko:<foe>", "weak:Water", "speed:<slot>:<foe>", "bulk:<slot>:<foe>:<move>". */
data class Fixed(val key: String, val kind: ProblemKind, val text: String, val left: Boolean = false)

/** What the Fix it list is filtered to. [button] says what the list finds, on the row that opens it. */
sealed interface Problem {
    val button: String
    fun matches(row: AdviceRow): Boolean
    data class Job(val kind: JobKind) : Problem {
        override val button get() = jobFixWords(kind)
        override fun matches(row: AdviceRow) = row.fixes.any { it.key == "job:$kind" }
    }
    data class Guard(val slot: Int, val name: String) : Problem {
        override val button get() = "Ways to keep $name safe"
        override fun matches(row: AdviceRow) = row.fixes.any { it.key == "guard:$slot" }
    }
    data class Threat(val foe: String, val name: String, val answers: Int) : Problem {
        override val button get() = if (answers == 0) "Answers to $name" else "More answers to $name"
        override fun matches(row: AdviceRow) = row.fixes.any { it.key == "threat:$foe" }
    }
    /** [users]: the top threats that carry a move of the type: a set change that knocks one out is a patch for it. */
    data class SharedWeakness(val type: String, val users: Set<String>) : Problem {
        override val button get() = "Ways to cover $type"
        override fun matches(row: AdviceRow) = row.fixes.any { it.key == "weak:$type" } ||
            row.kind == FixKind.SET_CHANGE && row.fixes.any { it.key.startsWith("ko:") && it.key.removePrefix("ko:") in users }
    }
    data class Member(val slot: Int, val name: String) : Problem {
        override val button get() = "Better choices for $name"
        override fun matches(row: AdviceRow) = row.fix.slotOrNull() == slot || (row.fix as? Fix.AddPokemon)?.replaceSlot == slot
    }
    data class Speed(val slot: Int, val name: String) : Problem {
        override val button get() = "Speed for $name"
        override fun matches(row: AdviceRow) = row.fixes.any { it.key.startsWith("speed:$slot:") }
    }
    data class Bulk(val slot: Int, val name: String) : Problem {
        override val button get() = "Bulk for $name"
        override fun matches(row: AdviceRow) = row.fixes.any { it.key.startsWith("bulk:$slot:") }
    }
    data class SafeSwitch(val foe: String, val name: String) : Problem {
        override val button get() = "Safe switch-ins for $name"
        override fun matches(row: AdviceRow) = row.fixes.any { it.key == "safe:$foe" }
    }
}

/** The member a set change touches. */
fun Fix.slotOrNull(): Int? = when (this) { is Fix.AddMove -> slot; is Fix.SetAbility -> slot; is Fix.SetItem -> slot; is Fix.SetSpread -> slot; else -> null }

enum class FixGroup(val heading: String) { SEVERAL("Fixes two or more problems"), ONE("Fixes one problem"), PATCH("Patches") }
/** Spec 3.3's kinds, in order. */
enum class FixKind { SET_CHANGE, OWNED, NOT_OWNED }

/** An unknown item price ranks after 500 VP changes and before Pokémon not owned (3.7). */
const val UNKNOWN_PRICE_RANK = 500.5

/** [vp]: null for a Pokémon not owned (last) or an unknown price ([priceKnown] false). [text]: "250 VP; loses Dragon Claw, which had no target". */
data class AdviceCost(val vp: Int?, val priceKnown: Boolean = true, val text: String, val loses: List<Fixed> = emptyList()) {
    val rank: Double get() = vp?.toDouble() ?: if (!priceKnown) UNKNOWN_PRICE_RANK else Double.MAX_VALUE
}

/** One suggestion (3.9): the change, the team after it, what it fixes with its target, its cost, its kind and value. */
data class AdviceRow(val fix: Fix, val slots: List<TeamSlot>, val title: String, val fixes: List<Fixed>, val cost: AdviceCost, val kind: FixKind, val value: Double) {
    val onlyLeft: Boolean get() = fixes.isNotEmpty() && fixes.all { it.left }
    /** Problems it fixes, threats left on purpose not counted (3.5). */
    val count: Int get() = fixes.count { !it.left }
}

/** [gaps]: thin and open threats no row fixes ("Gaps you're leaving"); [left]: threats left on purpose. */
data class AdviceList(val rows: List<AdviceRow>, val gaps: List<ThreatNeed>, val left: List<ThreatNeed>)

fun jobFixWords(kind: JobKind): String = when (kind) {
    JobKind.FAKE_OUT -> "Ways to add Fake Out"; JobKind.DRAWS_ATTACKS -> "Ways to draw attacks"; JobKind.SPEED -> "Ways to control Speed"
    JobKind.SWITCH_OUT -> "Ways to add a switch-out move"; JobKind.INTIMIDATE -> "Ways to add Intimidate"; JobKind.HITS_BOTH -> "Ways to hit both foes"
    JobKind.SETS_WEATHER -> "Ways to set weather"; JobKind.SETS_TERRAIN -> "Ways to set terrain"; JobKind.SCREENS -> "Ways to add screens"
    JobKind.HEALING -> "Ways to add healing"; JobKind.SAFE_TURN -> "Ways to buy a safe turn"; JobKind.STOPS_FOE -> "Ways to stop a foe"
    JobKind.PROTECT -> "Ways to add Protect"
}
```

`SummaryTab.fixWords` (Task 5) becomes a call to `jobFixWords`.

- [ ] **Step 6: `Gains.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.advice

/** Names and facts for the shown words of one team. */
class Words(val data: GameData, val slots: List<TeamSlot>, val foes: List<Foe>) {
    private val facts = slots.map { memberFacts(data, it) }
    fun slot(i: Int) = slots.getOrNull(i)?.speciesId?.let { data.speciesById[it]?.name } ?: "Slot ${i + 1}"
    fun foe(key: String) = foes.firstOrNull { it.key == key }?.species?.name ?: key
    fun move(id: String) = data.movesById[id]?.name ?: id
    fun hits(n: Int) = if (n == 1) "in one hit" else "in $n hits"
    /** The top threats that carry an attack of [type]. */
    fun usersOf(type: String): Set<String> = foes.filter { f -> f.threat.moves.any { data.movesById[it]?.type == type } }.mapTo(HashSet()) { it.key }
    fun resists(slot: Int, type: String) = facts.getOrNull(slot)?.let { it.takesFrom(type) < 1.0 } == true
    fun how(a: Answer) = when {
        a.planUp != null -> "beats it with your ${a.planUp.label} up"
        a.kind == AnswerKind.HARD -> "beats it and can switch in"
        else -> "beats it if already out"
    }
}

private fun ordinal(n: Int) = when (n) { 1 -> "first"; 2 -> "second"; 3 -> "third"; else -> "${n}th" }
private fun Double.words() = if (this == 0.5) "half" else if (this % 1.0 == 0.0) toInt().toString() else toString()

/** What [after] fixes or improves of what [before] lacked (3.1): a job below need raised, a setter kept safe, a thin or open threat answered better, a first safe switch-in on a top threat (weighted by 2.4's Safe switch-in row), a top threat knocked out in fewer hits, a shared weakness covered by a member that knocks out its top users in 2 hits or less (3.4). */
fun gains(before: NeedsCheck, after: NeedsCheck, w: Words): List<Fixed> = buildList {
    val style = after.style.style
    for ((k, b) in before.jobs) {
        val a = after.jobs[k] ?: continue
        if (!b.short || !(a.have > b.have || b.mustMissing && !a.mustMissing)) continue
        val new = a.sources.filter { s -> b.sources.none { it.slot == s.slot && it.id == s.id } && s.credit > 0 }.joinToString(" and ") { w.move(it.id).let { n -> w.data.abilitiesById[it.id]?.name ?: n } }
        add(Fixed("job:$k", ProblemKind.MISSING_JOB, "Adds ${k.label.lowercase().replaceFirstChar { it.uppercase() }}${if (new.isNotEmpty()) " ($new)" else ""}: ${style.label} wants ${a.need.words()}"))
    }
    (before.unguarded - after.unguarded.toSet()).forEach { add(Fixed("guard:$it", ProblemKind.MISSING_JOB, "Keeps ${w.slot(it)} safe while it uses its turn")) }
    for (b in before.threats) {
        if (b.state == ThreatState.COVERED) continue
        val a = after.threat(b.key) ?: continue
        val hard = { t: ThreatNeed -> t.answers.count { it.kind == AnswerKind.HARD } }
        if (a.answers.size <= b.answers.size && hard(a) <= hard(b)) continue
        val newest = a.answers.firstOrNull { n -> b.answers.none { it.slot == n.slot && it.kind == n.kind } } ?: a.answers.last()
        add(Fixed("threat:${b.key}", ProblemKind.ANSWER, "A ${ordinal(a.answers.size)} answer to ${b.species.name}: ${w.slot(newest.slot)} ${w.how(newest)}", left = b.left))
    }
    for (b in before.threats) {
        if (b.safe.isNotEmpty()) continue
        val a = after.threat(b.key) ?: continue
        if (a.safe.isNotEmpty()) add(Fixed("safe:${b.key}", ProblemKind.SAFE_SWITCH, "${w.slot(a.safe.first())} switches in safely on ${b.species.name}", left = b.left))
    }
    for ((key, b) in before.bestKo) {
        val a = after.bestKo[key] ?: continue
        if (b != null && a >= b) continue
        add(Fixed("ko:$key", ProblemKind.NEW_KO, "Knocks out ${w.foe(key)} ${w.hits(a)}" + if (b == null) ", which nothing on your team did" else ", one hit sooner than before", left = before.threat(key)?.left == true))
    }
    for (t in before.sharedWeak - after.sharedWeak.toSet()) {
        val users = w.usersOf(t)
        val by = after.ko.entries.firstOrNull { (ref, hits) -> w.resists(ref.slot, t) && hits.any { (foe, n) -> foe in users && n <= 2 } } ?: continue
        add(Fixed("weak:$t", ProblemKind.ANSWER, "${w.slot(by.key.slot)} resists $t and knocks out ${w.foe(by.value.keys.first { it in users })} ${w.hits(by.value.values.min())}"))
    }
}

/** What a change takes away (3.7): shown as a cost and taken off its value. */
fun losses(before: NeedsCheck, after: NeedsCheck, w: Words): List<Fixed> = buildList {
    for ((k, b) in before.jobs) {
        val a = after.jobs[k] ?: continue
        if (a.short && (!b.short || a.have < b.have)) add(Fixed("job:$k", ProblemKind.MISSING_JOB, "loses ${k.label}, which ${before.style.style.label} wants"))
    }
    (after.unguarded - before.unguarded.toSet()).forEach { add(Fixed("guard:$it", ProblemKind.MISSING_JOB, "leaves ${w.slot(it)} with no Protect or Focus Sash")) }
    for (b in before.threats) {
        val a = after.threat(b.key) ?: continue
        if (a.state.ordinal > b.state.ordinal || a.answers.size < b.answers.size && a.answers.size < 2)
            add(Fixed("threat:${b.key}", ProblemKind.ANSWER, if (a.answers.isEmpty()) "leaves ${b.species.name} with no answer" else "leaves ${b.species.name} with ${a.answers.size} answer${if (a.answers.size == 1) "" else "s"}", left = b.left))
        if (b.safe.isNotEmpty() && a.safe.isEmpty()) add(Fixed("safe:${b.key}", ProblemKind.SAFE_SWITCH, "leaves nothing that switches in safely on ${b.species.name}", left = b.left))
    }
    for ((key, b) in before.bestKo) {
        val a = after.bestKo[key]
        if (b != null && (a == null || a > b)) add(Fixed("ko:$key", ProblemKind.NEW_KO, "no longer knocks out ${w.foe(key)} ${w.hits(b)}", left = before.threat(key)?.left == true))
    }
    (after.sharedWeak - before.sharedWeak.toSet()).forEach { add(Fixed("weak:$it", ProblemKind.ANSWER, "makes $it a shared weakness")) }
}

/**
 * 3.1's dead move: a damaging move, or a status move from a job table, that brings no job the team still needs, no knock-out the
 * team lacks, and is not the move its holder wins any answer duel with. Protect and status moves outside every job table are never
 * called dead: "no needed job" says nothing about them (ruling, 2026-12-16 plan).
 */
fun deadMoves(needs: NeedsCheck, slots: List<TeamSlot>, data: GameData): Set<MoveRef> = buildSet {
    slots.forEachIndexed { i, s ->
        for (id in s.moves.filterNotNull().distinct()) {
            val move = data.movesById[id] ?: continue
            if (id in PROTECT_MOVES) continue
            val asJob = needs.jobs.values.filter { c -> c.sources.any { it.slot == i && it.id == id && it.credit > 0 } }
            if (move.category == "Status" && asJob.isEmpty()) continue
            val neededJob = asJob.any { c -> c.need > 0 && c.have - (c.sources.filter { it.slot == i }.maxOf { it.credit }) < c.need }
            val ref = MoveRef(i, id)
            val onlyKo = needs.ko[ref].orEmpty().any { (foe, n) -> needs.bestKo[foe] == n && needs.ko.none { (r, h) -> r != ref && h[foe] == n } }
            val wins = needs.threats.any { t -> t.answers.any { it.slot == i && it.moveId == id } }
            if (!neededJob && !onlyKo && !wins) add(ref)
        }
    }
}
```

- [ ] **Step 7: `Candidates.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.advice

/** Everything one list is worked out from. */
internal class AdviceContext(
    val input: AnalysisInput, val cache: AnalysisCache, val brain: DefaultTeamBrain, val before: NeedsCheck,
    val team: List<TeamMember>, val foes: List<Foe>, val dead: Set<MoveRef>, val ownedItems: Set<String>, val costs: CostFile?,
) {
    val data get() = input.data
    val slots get() = input.slots
}

internal fun contextFor(input: AnalysisInput, cache: AnalysisCache, ownedItems: Set<String>, costs: CostFile?): AdviceContext? {
    val brain = input.brain as? DefaultTeamBrain ?: return null
    val before = cache.needs(input)
    return AdviceContext(input, cache, brain, before, teamMembers(input.data, input.slots), cache.foes(input), deadMoves(before, input.slots, input.data), ownedItems, costs)
}

private const val PER_MEMBER = 4
private const val MAX_MOVES = 24
private const val TEAMMATES = 4

/** Does [move] do [kind]'s job (Task 3's tables)? */
internal fun doesJob(kind: JobKind, move: Move, team: List<TeamMember>): Boolean = when (kind) {
    JobKind.FAKE_OUT -> move.id == FAKE_OUT
    JobKind.DRAWS_ATTACKS -> move.id in DRAW_MOVES
    JobKind.SPEED -> move.id == "tailwind" || move.id == "trickroom" || move.id in PARALYSIS_MOVES || move.id in SLOWS_BOTH_MOVES || move.id in SLOWS_ONE_MOVES ||
        move.category != "Status" && move.priority > 0 && move.id != FAKE_OUT
    JobKind.SWITCH_OUT -> move.id in SWITCH_OUT_MOVES
    JobKind.HITS_BOTH -> move.category != "Status" && move.power > 0 && move.target in SPREAD_TARGETS
    JobKind.SETS_WEATHER -> move.id in WEATHER_SET_MOVES
    JobKind.SETS_TERRAIN -> move.id in TERRAIN_SET_MOVES
    JobKind.SCREENS -> move.id in SCREEN_PAIR || move.id == "auroraveil" && team.any { it.facts.ability == "snowwarning" || it.facts.moveIds.any { m -> m in SNOW_SETTERS } }
    JobKind.HEALING -> move.id in HEAL_FULL_MOVES || move.id in DRAIN_HEAL_MOVES
    JobKind.SAFE_TURN -> move.id in SAFE_TURN_MOVES
    JobKind.STOPS_FOE -> move.id in STOP_FOE_MOVES
    JobKind.PROTECT -> move.id in PROTECT_MOVES
}

/** Where a new move goes on [m] (3.1): over a dead move first, else a free place, else the move the brain values least. */
internal fun placeFor(ctx: AdviceContext, m: TeamMember, id: String): Int? {
    ctx.dead.filter { it.slot == m.slot }.map { m.build.moves.indexOf(it.moveId) }.firstOrNull { it >= 0 }?.let { return it }
    m.build.moves.indexOf(null).takeIf { it >= 0 }?.let { return it }
    val others = ctx.team.filter { it !== m }.map { it.facts }
    return ctx.brain.builds.replaceIndices(m.build, listOf(id), emptySet(), ctx.brain.builds.needs(others))[id]
}

/**
 * Moves worth trying (3.1), cheapest checks first: a move for a job below its need (or a Protect for an unguarded setter); a damaging
 * move that knocks out a top threat in fewer hits than the team's best; one that hits a thin or open threat harder than the member's
 * own best move does. The needs diff decides afterwards; this only keeps the list short.
 */
internal fun moveCandidates(ctx: AdviceContext, checkCancel: () -> Unit): List<Fix.AddMove> {
    val short = ctx.before.jobs.filterValues { it.short }.keys
    val koFoes = ctx.foes.filter { ctx.before.bestKo[it.key].let { b -> b == null || b == 2 } }
    val thin = ctx.before.threats.filter { it.state != ThreatState.COVERED }.mapNotNull { t -> ctx.foes.firstOrNull { it.key == t.key } }
    val out = ArrayList<Pair<Fix.AddMove, Int>>()
    for (m in ctx.team) {
        val learn = ctx.brain.builds.learnable(m.facts.species).filter { it.id !in m.facts.moveIds }
        fun offer(id: String, score: Int) { placeFor(ctx, m, id)?.let { out += Fix.AddMove(m.slot, id, it, Reason("advice:move:$id", id)) to score } }
        learn.filter { mv -> short.any { k -> doesJob(k, mv, ctx.team) } || m.slot in ctx.before.unguarded && mv.id in PROTECT_MOVES }.forEach { offer(it.id, 3) }
        val supported = defaultThreat(ctx.data, m.facts.form).moves.toSet() // the calc's supported damaging moves for this form
        for (mv in learn.filter { it.id in supported }) {
            checkCancel()
            fun field(f: Foe) = broughtField(ctx.data, m.threat.side, f.threat.side, ctx.input.doubles)
            val ko = koFoes.count { f -> moveHit(ctx.data, m.threat.side, mv.id, f.threat.side, field(f)).turns.let { it != null && it < (ctx.before.bestKo[f.key] ?: 3) } }
            val answer = thin.count { f ->
                val now = m.threat.moves.maxOfOrNull { moveHit(ctx.data, m.threat.side, it, f.threat.side, field(f)).damage.maxPercent } ?: 0.0
                moveHit(ctx.data, m.threat.side, mv.id, f.threat.side, field(f)).damage.maxPercent > now
            }
            if (ko + answer > 0) offer(mv.id, ko * 2 + answer)
        }
    }
    return out.sortedByDescending { it.second }.distinctBy { it.first.slot to it.first.moveId }
        .groupBy { it.first.slot }.values.flatMap { it.take(PER_MEMBER) }.sortedByDescending { it.second }.take(MAX_MOVES).map { it.first }
}

/** Abilities worth trying: one that does a job below its need, or takes a shared weakness away. Megas keep their own. */
internal fun abilityCandidates(ctx: AdviceContext): List<Fix.SetAbility> {
    val short = ctx.before.jobs.filterValues { it.short }.keys
    val fields = ctx.team.flatMap { it.facts.sets.keys }.toSet()
    fun helps(id: String) = JobKind.INTIMIDATE in short && id == INTIMIDATE || JobKind.DRAWS_ATTACKS in short && id in DRAW_ABILITIES ||
        JobKind.SETS_WEATHER in short && FIELD_SETTER_ABILITIES[id]?.weather == true || JobKind.HEALING in short && id in HEAL_FULL_ABILITIES ||
        JobKind.SPEED in short && WEATHER_SPEED_ABILITIES[id]?.let { it in fields } == true ||
        ctx.before.sharedWeak.any { (abilityTypeModifier(id, it) ?: 1.0) < 1.0 }
    return ctx.team.filter { !it.facts.isMega }.flatMap { m ->
        abilityIds(m.facts.species).filter { it != m.build.ability && it in ctx.data.abilitiesById && helps(it) }.map { Fix.SetAbility(m.slot, it, Reason("advice:ability:$it", it)) }
    }
}

/** The filled slots whose loss costs least (3.7: a teammate into a full team is judged against what the replaced one brought). */
internal fun cheapestToLose(ctx: AdviceContext, n: Int): List<Int> = ctx.team.map { m ->
    val without = ctx.slots.mapIndexed { i, s -> if (i == m.slot) TeamSlot() else s }
    val lost = losses(ctx.before, ctx.cache.needs(ctx.input.copy(slots = without)), Words(ctx.data, ctx.slots, ctx.foes))
    m.slot to lost.sumOf { weight(it.kind, ctx.before.style.style) }
}.sortedBy { it.second }.take(n).map { it.first }

/** Teammates (3.3, 3.4, 3.5): the brain's gap filler picks them, kept only when they do a job below need, beat a thin or open threat in the brain's own duel, or resist a shared weakness. */
internal fun teammateCandidates(ctx: AdviceContext, checkCancel: () -> Unit): List<Fix.AddPokemon> {
    val short = ctx.before.jobs.filterValues { it.short }.keys
    val open = ctx.before.threats.filter { it.state != ThreatState.COVERED && !it.left }.mapTo(HashSet()) { it.species.id }
    val idx = ctx.brain.threats.indices.filter { ctx.brain.threats[it].form.id in open || ctx.brain.threats[it].id in open }
    val keep: (Member) -> Boolean = { m ->
        jobCounts(listOf(m), ctx.input.doubles, ctx.before.style).any { (k, c) -> k in short && c.have > 0 } ||
            idx.any { m.cells.getOrElse(it) { 0.0 } >= 1.0 } || ctx.before.sharedWeak.any { m.takesFrom(it) < 1.0 }
    }
    val filler = GapFiller(ctx.brain)
    val empty = ctx.slots.indexOfFirst { it.speciesId == null }
    val targets = if (empty >= 0) listOf(empty) else cheapestToLose(ctx, 2)
    return targets.flatMap { t ->
        val (owned, notOwned) = filler.rank(ctx.slots, t, keep, TEAMMATES, pass2 = TEAMMATES, checkCancel = checkCancel)
        (owned + notOwned).map { s -> Fix.AddPokemon(s, t.takeIf { ctx.slots[t].speciesId != null }, s.reasons.firstOrNull() ?: Reason("advice:add", "Add")) }
    }
}
```

`defaultThreat(data, species).moves` is the calc's own list of supported damaging moves for a species (`TeamCounters.kt`); the import is `app.pokihelp.feature.teams.defaultThreat`.

- [ ] **Step 8: `AdviceEngine.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.advice

fun groupOf(row: AdviceRow, filter: Problem?): FixGroup = when {
    filter is Problem.SharedWeakness && row.kind == FixKind.SET_CHANGE -> FixGroup.PATCH
    row.count >= 2 -> FixGroup.SEVERAL
    else -> FixGroup.ONE
}

/** 3.7's order; 3.3's kind order wins over cost for one member's problem; 3.4 puts teammates first for a shared weakness (patches are a later group). */
fun orderFor(filter: Problem?): Comparator<AdviceRow> {
    val head = compareBy<AdviceRow> { it.onlyLeft }.thenBy { groupOf(it, filter) }
    return when (filter) {
        is Problem.Member, is Problem.SharedWeakness -> head.thenBy { it.kind }.thenBy { it.cost.rank }.thenByDescending { it.value }
        else -> head.thenBy { it.cost.rank }.thenBy { it.kind }.thenByDescending { it.value }
    }.thenBy { it.title }
}

internal fun kindOf(fix: Fix): FixKind = when (fix) {
    is Fix.AddPokemon -> if (fix.suggestion.candidate.owned) FixKind.OWNED else FixKind.NOT_OWNED
    else -> FixKind.SET_CHANGE
}

/** 3.9's change words: "Garchomp: Rock Slide in place of Dragon Claw", "Rillaboom in place of Regieleki", "Add Sneasler". */
internal fun titleOf(ctx: AdviceContext, fix: Fix): String {
    val w = Words(ctx.data, ctx.slots, ctx.foes)
    return when (fix) {
        is Fix.AddMove -> ctx.slots[fix.slot].moves.getOrNull(fix.replaceIndex ?: -1)?.let { "${w.slot(fix.slot)}: ${w.move(fix.moveId)} in place of ${w.move(it)}" }
            ?: "${w.slot(fix.slot)}: learn ${w.move(fix.moveId)}"
        is Fix.SetAbility -> "${w.slot(fix.slot)}: ${ctx.data.abilitiesById[fix.abilityId]?.name ?: fix.abilityId}" +
            (ctx.slots[fix.slot].ability?.let { " in place of ${ctx.data.abilitiesById[it]?.name ?: it}" } ?: "")
        is Fix.SetSpread -> "${w.slot(fix.slot)}: ${spreadWords(ctx.data, ctx.slots[fix.slot], fix)}"
        is Fix.AddPokemon -> (ctx.data.speciesById[fix.suggestion.candidate.speciesId]?.name ?: "").let { n -> fix.replaceSlot?.let { "$n in place of ${w.slot(it)}" } ?: "Add $n" }
        else -> fixTitle(fix, ctx.slots, ctx.data)
    }
}

/** "1 more Speed point (155)", "12 Stat Points in HP", "Modest nature, 4 more Sp. Atk points". */
internal fun spreadWords(data: GameData, old: TeamSlot, fix: Fix.SetSpread): String {
    val added = Stat.entries.map { it to fix.sp[it] - old.sp[it] }.filter { it.second > 0 }
    val parts = added.map { (s, n) -> if (n == 1) "1 more ${statWord(s)} point" else "$n more ${statWord(s)} points" }
    val nature = if (fix.nature != old.nature) "${fix.nature.displayName} nature" else null
    return (listOfNotNull(nature) + parts).joinToString(", ").ifEmpty { "Stat Points moved" }
}
internal fun statWord(s: Stat) = when (s) { Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"; Stat.SPA -> "Sp. Atk"; Stat.SPD -> "Sp. Def"; Stat.SPE -> "Speed" }

/** 3.7's costs. */
internal fun costOf(ctx: AdviceContext, fix: Fix, lost: List<Fixed>): AdviceCost {
    val vp = ctx.costs?.vp ?: VpCosts()
    val w = Words(ctx.data, ctx.slots, ctx.foes)
    fun itemCost(id: String?): Pair<Int?, Boolean> = when {
        id == null || id in ctx.ownedItems -> 0 to true
        else -> ctx.costs?.items?.get(id)?.let { it to true } ?: (null to false)
    }
    val lossWords = lost.joinToString("; ") { it.text }
    fun text(head: String) = listOf(head, lossWords).filter { it.isNotEmpty() }.joinToString("; ")
    val base = when (fix) {
        is Fix.AddMove -> {
            val dropped = ctx.slots[fix.slot].moves.getOrNull(fix.replaceIndex ?: -1)
            val drop = dropped?.let { d -> "loses ${w.move(d)}" + if (MoveRef(fix.slot, d) in ctx.dead) ", which had no target" else "" }
            AdviceCost(vp.move, text = text(listOfNotNull("${vp.move} VP", drop).joinToString("; ")))
        }
        is Fix.SetAbility -> AdviceCost(vp.ability, text = text("${vp.ability} VP"))
        is Fix.SetSpread -> {
            val old = ctx.slots[fix.slot]
            val n = Stat.entries.sumOf { maxOf(0, fix.sp[it] - old.sp[it]) } * vp.statPoint + if (fix.nature != old.nature) vp.nature else 0
            AdviceCost(n, text = text("$n VP"))
        }
        is Fix.AddPokemon -> {
            val c = fix.suggestion.candidate
            val original = ctx.brain.context.owned.firstOrNull { it.speciesId == c.speciesId }?.builds?.firstOrNull { it.label.ifBlank { null } == c.buildLabel }?.slot?.item
            when {
                !c.owned -> AdviceCost(null, text = text("Not owned"))
                c.source == BuildSource.OWNED_BUILD -> {
                    val (p, known) = if (c.slot.item == original) 0 to true else itemCost(c.slot.item)
                    if (!known) AdviceCost(null, false, text("Free; its item: price not known")) else AdviceCost(p, text = text(if (p == 0) "Free: in My Pokémon" else "$p VP for its item"))
                }
                else -> { // owned, but no saved build: it knows none of its moves (3.7)
                    val moves = c.slot.moves.count { it != null } * vp.move
                    val (p, known) = itemCost(c.slot.item)
                    if (!known) AdviceCost(null, false, text("$moves VP for its moves; its item: price not known")) else AdviceCost(moves + (p ?: 0), text = text("${moves + (p ?: 0)} VP for its moves" + if ((p ?: 0) > 0) " and item" else ""))
                }
            }
        }
        else -> AdviceCost(null, text = text(""))
    }
    return base.copy(loses = lost)
}

/** One candidate, judged by the team's own needs check before and after (3.1); null when it adds nothing or costs more than it brings. */
internal fun evaluate(ctx: AdviceContext, fix: Fix, claims: List<Fixed> = emptyList()): AdviceRow? {
    val applied = applyFix(ctx.data, Team("", "", ctx.slots), fix) ?: return null
    val after = ctx.cache.needs(ctx.input.copy(slots = applied.team.slots))
    var got = gains(ctx.before, after, Words(ctx.data, applied.team.slots, ctx.foes))
    if (fix !is Fix.AddPokemon) got = got.filter { !it.key.startsWith("weak:") } // 3.4: only a teammate covers a shared weakness
    got = got + claims.filter { c -> got.none { it.key == c.key } }
    val lost = losses(ctx.before, after, Words(ctx.data, ctx.slots, ctx.foes))
    val style = ctx.before.style.style
    val value = got.sumOf { weight(it.kind, style) } - lost.sumOf { weight(it.kind, style) }
    if (got.isEmpty() || value <= 0.0) return null
    return AdviceRow(fix, applied.team.slots, titleOf(ctx, fix), got, costOf(ctx, fix, lost), kindOf(fix), value)
}

/**
 * Spec 3: every change that adds something new, in 3.7's order, each proven by [settledAnalysis] (spec 10). [filter]: only rows for
 * that problem, in its order. [ownedItems] and [costs] price items (3.7). CPU work: call it off the main thread.
 */
fun adviceList(input: AnalysisInput, cache: AnalysisCache, ownedItems: Set<String>, costs: CostFile?, filter: Problem? = null, checkCancel: () -> Unit = {}): AdviceList {
    val ctx = contextFor(input, cache, ownedItems, costs) ?: return AdviceList(emptyList(), emptyList(), emptyList())
    val rows = (moveCandidates(ctx, checkCancel) + abilityCandidates(ctx) + teammateCandidates(ctx, checkCancel)).mapNotNull { checkCancel(); evaluate(ctx, it) } +
        spreadCandidates(ctx, checkCancel).mapNotNull { (fix, claims) -> checkCancel(); evaluate(ctx, fix, claims) }
    val before = settledAnalysis(input, cache, checkCancel)
    val shown = rows.filter { filter == null || filter.matches(it) }.sortedWith(orderFor(filter)).distinctBy { it.title }
        .filter { r -> checkCancel(); solves(r, before, settledAnalysis(input.copy(slots = r.slots), cache, checkCancel)) }
    val claimed = rows.flatMapTo(HashSet()) { r -> r.fixes.map { it.key } }
    return AdviceList(shown, ctx.before.threats.filter { it.state != ThreatState.COVERED && !it.left && "threat:${it.key}" !in claimed }, ctx.before.threats.filter { it.left })
}
```

Until Task 8 lands, `spreadCandidates` is `internal fun spreadCandidates(ctx: AdviceContext, checkCancel: () -> Unit): List<Pair<Fix.SetSpread, List<Fixed>>> = emptyList()` in `SpreadAdvice.kt`.

- [ ] **Step 9: `FixIt.kt` (page): `settledAnalysis` from t2a as is, and `solves`.**

```kotlin
/** Whether [after] really gives every claim of [row] (spec 10): the same needs check the tabs read, before and after. */
fun solves(row: AdviceRow, before: TeamAnalysis, after: TeamAnalysis): Boolean {
    val b = before.summary?.needs ?: return false
    val a = after.summary?.needs ?: return false
    val got = gains(b, a, Words(after.input.data, after.input.slots, AnalysisCache().foes(after.input))).mapTo(HashSet()) { it.key }
    return row.fixes.all { f -> f.key in got || spreadClaimHolds(f, before, after) }
}
```

`spreadClaimHolds` returns false until Task 8 fills it (Task 8 makes Speed and bulk claims provable). `settledAnalysis` already works the Summary part, which now carries the needs check, and shares the cache, so the proof costs only the grade and the Defense and Offense parts.

- [ ] **Step 10: `PlainWords.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.advice

/** Spec 3.9: never shown in any mode, Pro too. */
val NEVER_SHOWN = listOf(
    "OHKO", "2HKO", "check", "counter", "hard answer", "soft answer", "STAB", "pivot", "spread move", "redirection",
    "win condition", "dead slot", "speed creep", "speed tie", "EVs",
)

/** The never-shown words in [text], whole words only ("Checking" is fine). */
fun plainProblems(text: String): List<String> = NEVER_SHOWN.filter { Regex("\\b${Regex.escape(it)}s?\\b", RegexOption.IGNORE_CASE).containsMatchIn(text) }
```

- [ ] **Step 11: Run until green; time it.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.advice.*' -q`. Add to `NeedsBenchmarkTest`: a warm `adviceList` on `SpecTeams.twoFire` against the 20 ladder threats prints its time and asserts under 1,000 ms on the PC JVM (about 3 s on a mid-range phone). A miss is fixed by trimming candidates (`PER_MEMBER`, `MAX_MOVES`, `TEAMMATES`), not by raising the number. Then the suite; commit: "Suggestion engine: one job one move, named targets, costs in VP, the spec's order, every row proven".

---

## Task 8: Stat Points that change a knock-out, a survival or a Speed tier; wasted points

Deliverable: Stat Point rows reach one named threshold with the fewest points through `optimizeSpread` (a knock-out in fewer hits on a top threat, a named top-threat hit survived at 15 of 16 or more within 12 points, or the next Speed tier that passes 10% or more of a threat's sets), costed at 5 VP per point added; wasted points are found per stat and worded ("4 Speed points pass no one new"); `solves` proves Speed and bulk claims.

**Files:**
- Create: `core/domain/brain/advice/SpreadAdvice.kt` (replacing Task 7's empty stub).
- Modify: `feature/teams/page/FixIt.kt` (`spreadClaimHolds`).
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/advice/SpreadAdviceTest.kt`.

Consumes: `optimizeSpread`, `Goal`, `defaultLeftoverOrder`, `SpreadPlan` (`core/domain/pro/prep/SpreadOptimizer.kt`); `offenseStat`, `defenseStat`; `koByUse`; Tasks 4, 5 and 7. Produces:

```kotlin
data class BulkHit(val foe: String, val foeName: String, val moveId: String, val attacker: Side, val field: Field, val survived: Int) // survived of 16
fun bulkTargets(data: GameData, m: TeamMember, needs: NeedsCheck, foes: List<Foe>, doubles: Boolean): List<BulkHit>   // up to 3 (4.2)
fun survivedRolls(data: GameData, attacker: Side, moveId: String, me: Side, field: Field): Int
fun speedTarget(needs: NeedsCheck, slot: Int, mySpeed: Int, foe: String, trickRoom: Boolean): Pair<Int, Double>?    // the next Speed and the share it adds
data class Wasted(val slot: Int, val stat: Stat, val points: Int, val text: String)
fun wastedPoints(data: GameData, m: TeamMember, needs: NeedsCheck, foes: List<Foe>, doubles: Boolean): List<Wasted>
internal fun spreadCandidates(ctx: AdviceContext, checkCancel: () -> Unit): List<Pair<Fix.SetSpread, List<Fixed>>>
fun spreadClaimHolds(f: Fixed, before: TeamAnalysis, after: TeamAnalysis): Boolean
const val BULK_CAP = 12
```

- [ ] **Step 1: Write the failing tests.** Worked by hand from the Speed formula (base + 20 + points, ×1.1 for a +Speed nature, floored): Garchomp base 102, Jolly, 30 points: (102 + 20 + 30) × 1.1 = 167; 31 points: 168; 32 points: 169.

```kotlin
package app.pokihelp.core.domain.brain.advice

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.needs.NeedsCheck
import app.pokihelp.core.domain.brain.needs.SpeedSet
import app.pokihelp.core.domain.brain.needs.speedAt
import app.pokihelp.core.domain.brain.needs.teamMembers
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.foeThreats
import app.pokihelp.feature.teams.page.pageInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpreadAdviceTest {
    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", null, Nature.JOLLY, Stats(2, 32, 0, 0, 0, 30), listOf("earthquake", "dragonclaw", "rockslide", "protect"))

    @Test fun speedAtFollowsTheFormula() {
        assertEquals(listOf(167, 168, 169), (30..32).map { speedAt(data, chomp, it) })
    }

    /** Garchomp at 167 (30 points); a foe's sets sit at 168 (40%) and 175 (60%). Passing the 168 sets needs 169: 32 points, 2 more. */
    @Test fun theNextTierIsTheFewestPointsThatPassTenPercent() {
        val needs = NeedsCheckFixtures.withFoeSpeeds(mapOf("x" to listOf(SpeedSet(175, 0.6), SpeedSet(168, 0.4))))
        assertEquals(169 to 0.4, speedTarget(needs, 0, 167, "x", trickRoom = false))
        assertEquals(null, speedTarget(needs, 0, 176, "x", trickRoom = false)) // already faster than every set
        assertEquals(167 to 0.4, speedTarget(needs, 0, 170, "x", trickRoom = true)) // under Trick Room: get below 168
    }

    /** Kingambit, base 50, neutral, 0 Speed points: 70. Garchomp Jolly with 0 points is (102 + 20) × 1.1 = 134: all 32 Speed points pass no one new. */
    @Test fun wastedSpeedPassesNoOneNew() {
        val slot = chomp.copy(sp = chomp.sp.copy(spe = 32))
        val rival = Foes.Team("Rival", listOf(TeamSlot("kingambit", "defiant", null, Nature.ADAMANT, Stats(32, 32, 2, 0, 0, 0), listOf("kowtowcleave", null, null, null))))
        val needs = AnalysisCache().needs(pageInput(listOf(slot), foes = rival))
        val w = wastedPoints(data, teamMembers(data, listOf(slot)).single(), needs, foeThreats(data, rival), true).single { it.stat == Stat.SPE }
        assertEquals(32, w.points)
        assertEquals("32 Speed points pass no one new", w.text)
    }

    /** 4.2: a bulk row adds at most 12 Stat Points. */
    @Test fun aBulkRowNeverAddsMoreThanTwelvePoints() {
        val ctx = contextFor(pageInputWithBrain(SpecTeams.camerupt), AnalysisCache(), emptySet(), null)!!
        spreadCandidates(ctx) {}.filter { (_, c) -> c.any { it.key.startsWith("bulk:") } }.forEach { (fix, _) ->
            val old = ctx.slots[fix.slot].sp
            assertTrue(Stat.entries.sumOf { maxOf(0, fix.sp[it] - old[it]) } <= BULK_CAP)
        }
    }
}
```

Test helpers in the same package: `NeedsCheckFixtures.withFoeSpeeds(map)` builds a `NeedsCheck` with `StyleRead(Style.BALANCE, null)`, empty jobs, threats, ko, speed, items and shared weaknesses, `AttackMix(emptyList(), emptyList(), emptyMap(), emptyMap())`, and only `foeSpeeds = map`; `pageInputWithBrain(slots)` is `pageInput(slots, brain = BrainFixtures.brain(), foes = Foes.Top(<the 20 ladder threat ids>, usage = <bundled usage>.doubles))`. Import `SpecTeams` from `core.domain.brain.needs`.

- [ ] **Step 2: Run and watch them fail.**

- [ ] **Step 3: `SpreadAdvice.kt`.**

```kotlin
package app.pokihelp.core.domain.brain.advice

const val BULK_CAP = 12
private const val MAX_GOALS_PER_MEMBER = 6

/** Of 16 damage rolls of one hit, how many [me] lives through. */
fun survivedRolls(data: GameData, attacker: Side, moveId: String, me: Side, field: Field): Int {
    val hit = moveHit(data, attacker, moveId, me, field)
    val ko = hit.damage.koByUse(1, me.item == "sitrusberry").first()
    return ((1 - ko) * 16).roundToInt()
}

/** Up to three hits (4.2): the threat's chosen move in [m]'s answer duels, then the strongest hit of each threat it switches in on safely. */
fun bulkTargets(data: GameData, m: TeamMember, needs: NeedsCheck, foes: List<Foe>, doubles: Boolean): List<BulkHit> {
    fun hit(f: Foe, id: String): BulkHit {
        val field = broughtField(data, m.threat.side, f.threat.side, doubles)
        return BulkHit(f.key, f.species.name, id, f.threat.side, field, survivedRolls(data, f.threat.side, id, m.threat.side, field))
    }
    val fromAnswers = needs.threats.filter { t -> t.answers.any { it.slot == m.slot } }.mapNotNull { t ->
        val f = foes.firstOrNull { it.key == t.key } ?: return@mapNotNull null
        val field = broughtField(data, m.threat.side, f.threat.side, doubles)
        duelJudge.judge(data, m.threat, f.threat, field).theirs?.moveId?.let { hit(f, it) }
    }
    val fromSafe = needs.threats.filter { m.slot in it.safe }.mapNotNull { t ->
        val f = foes.firstOrNull { it.key == t.key } ?: return@mapNotNull null
        val field = broughtField(data, m.threat.side, f.threat.side, doubles)
        f.threat.moves.maxByOrNull { moveHit(data, f.threat.side, it, m.threat.side, field).damage.maxPercent }?.let { hit(f, it) }
    }
    return (fromAnswers + fromSafe).distinctBy { it.foe to it.moveId }.take(3)
}

/** The fewest extra Speed that passes 10% or more more of [foe]'s sets (slower under Trick Room): the target Speed and the share it adds. */
fun speedTarget(needs: NeedsCheck, slot: Int, mySpeed: Int, foe: String, trickRoom: Boolean): Pair<Int, Double>? {
    val sets = needs.foeSpeeds[foe] ?: return null
    return if (!trickRoom) {
        sets.filter { it.speed >= mySpeed }.sortedBy { it.speed }.runningFold(0.0 to mySpeed) { (sum, _), s -> sum + s.share to s.speed }.drop(1)
            .firstOrNull { it.first >= 0.10 }?.let { (share, speed) -> speed + 1 to share }
    } else {
        sets.filter { it.speed <= mySpeed }.sortedByDescending { it.speed }.runningFold(0.0 to mySpeed) { (sum, _), s -> sum + s.share to s.speed }.drop(1)
            .firstOrNull { it.first >= 0.10 }?.let { (share, speed) -> speed - 1 to share }
    }
}

/**
 * Points that, taken down as far as nothing changes, change no knock-out, no listed survival and no Speed order against any top
 * threat's sets (3.8). Speed: the fewest points with the same faster, same-Speed and slower shares against every foe. Attack or Sp.
 * Atk: the fewest with the same knock-out hits for every move. HP and the defences: the fewest with every bulk target still lived.
 */
fun wastedPoints(data: GameData, m: TeamMember, needs: NeedsCheck, foes: List<Foe>, doubles: Boolean): List<Wasted> = buildList {
    val sp = m.build.sp
    fun lowest(stat: Stat, same: (TeamSlot) -> Boolean): Int = (0..sp[stat]).firstOrNull { v -> same(m.build.copy(sp = withSp(sp, stat, v, data.rules.maxSpPerStat, data.rules.maxSpTotal))) } ?: sp[stat]
    if (sp.spe > 0) {
        val now = needs.foeSpeeds.mapValues { shareVs(m.threat.speed, it.value) }
        val low = lowest(Stat.SPE) { s -> val v = speedAt(data, s, s.sp.spe); needs.foeSpeeds.all { (k, sets) -> shareVs(v, sets) == now[k] } }
        if (sp.spe - low > 0) add(Wasted(m.slot, Stat.SPE, sp.spe - low, "${sp.spe - low} Speed points pass no one new"))
    }
    val attack = m.facts.damaging.filter { it.id != FAKE_OUT }.map { offenseStat(it) }.distinct().filter { it == Stat.ATK || it == Stat.SPA }
    for (stat in attack) if (sp[stat] > 0) {
        val now = needs.ko.filterKeys { it.slot == m.slot }
        val low = lowest(stat) { s ->
            val t = threatOf(data, s) ?: return@lowest false
            now.all { (ref, hits) -> hits.all { (foe, n) -> foes.firstOrNull { it.key == foe }?.let { f -> moveHit(data, t.side, ref.moveId, f.threat.side, broughtField(data, t.side, f.threat.side, doubles)).turns == n } == true } }
        }
        if (sp[stat] - low > 0) add(Wasted(m.slot, stat, sp[stat] - low, "${sp[stat] - low} ${statWord(stat)} points knock out no one sooner"))
    }
    val hits = bulkTargets(data, m, needs, foes, doubles).filter { it.survived >= 15 }
    for (stat in listOf(Stat.HP, Stat.DEF, Stat.SPD)) if (sp[stat] > 0 && hits.isNotEmpty()) {
        val low = lowest(stat) { s -> val t = threatOf(data, s) ?: return@lowest false; hits.all { survivedRolls(data, it.attacker, it.moveId, t.side, it.field) >= 15 } }
        if (sp[stat] - low > 0) add(Wasted(m.slot, stat, sp[stat] - low, "${sp[stat] - low} ${statWord(stat)} points survive nothing new"))
    }
}

private class Named(val goal: Goal, val fixed: Fixed, val cap: Int?)

private fun goalsFor(ctx: AdviceContext, m: TeamMember): List<Named> = buildList {
    val w = Words(ctx.data, ctx.slots, ctx.foes)
    val tr = ctx.before.style.style == Style.TRICK_ROOM
    for (f in ctx.foes) {
        val best = ctx.before.bestKo[f.key]
        val field = broughtField(ctx.data, m.threat.side, f.threat.side, ctx.input.doubles)
        for (id in m.threat.moves) {
            val now = ctx.before.ko[MoveRef(m.slot, id)]?.get(f.key)
            val target = when { now == 2 && (best == null || best == 2) -> 1; now == null && best == null -> 2; else -> null } ?: continue
            add(Named(Goal.Ko(f.threat.side, id, target, field, 0.5, must = true), Fixed("ko:${f.key}", ProblemKind.NEW_KO, "${w.move(id)} knocks out ${f.species.name} ${w.hits(target)}"), null))
        }
        speedTarget(ctx.before, m.slot, m.threat.speed, f.key, tr)?.let { (target, share) ->
            val pct = (share * 100).roundToInt()
            add(Named(Goal.Outspeed(if (tr) target + 1 else target - 1, f.species.name, SpeedMods(scarf = m.facts.scarf), under = tr, must = true),
                Fixed("speed:${m.slot}:${f.key}", ProblemKind.SPEED_TIER, (if (tr) "Slower than" else "Faster than") + " the ${f.species.name} at ${if (tr) target + 1 else target - 1} ($pct% of its sets)"), null))
        }
    }
    for (h in bulkTargets(ctx.data, m, ctx.before, ctx.foes, ctx.input.doubles)) if (h.survived < 15) {
        val weather = h.field.weather.takeIf { it != Weather.NONE }?.let { " in ${it.name.lowercase().replaceFirstChar(Char::uppercase)}" }.orEmpty()
        add(Named(Goal.Survive(h.attacker.copy(moveId = h.moveId), 1, h.field, 1.0 / 16, must = true),
            Fixed("bulk:${m.slot}:${h.foe}:${h.moveId}", ProblemKind.BULK, "Survives ${h.foeName}'s ${w.move(h.moveId)}$weather, 15 of 16 or better"), BULK_CAP))
    }
}.take(MAX_GOALS_PER_MEMBER)

/** The goal's stats get what the plan gives them, never less than now; any overflow comes from the stats the goal doesn't use, most points first. */
private fun merged(data: GameData, now: Stats, plan: SpreadPlan, goal: Goal): Stats? {
    val stats: Set<Stat> = when (goal) {
        is Goal.Ko -> setOf(offenseStat(data.movesById.getValue(goal.moveId)))
        is Goal.Survive -> setOf(Stat.HP, defenseStat(data.movesById.getValue(goal.attacker.moveId!!)))
        is Goal.Outspeed -> setOf(Stat.SPE)
    }
    var out = now
    for (s in stats) out = withSp(out, s, maxOf(now[s], plan.sp[s]), data.rules.maxSpPerStat, Int.MAX_VALUE)
    var over = out.total - data.rules.maxSpTotal
    for (s in Stat.entries.filter { it !in stats }.sortedByDescending { out[it] }) {
        if (over <= 0) break
        val take = minOf(over, out[s])
        out = withSp(out, s, out[s] - take, data.rules.maxSpPerStat, Int.MAX_VALUE)
        over -= take
    }
    return out.takeIf { over <= 0 }
}

internal fun spreadCandidates(ctx: AdviceContext, checkCancel: () -> Unit): List<Pair<Fix.SetSpread, List<Fixed>>> = ctx.team.flatMap { m ->
    goalsFor(ctx, m).mapNotNull { n ->
        checkCancel()
        val plan = optimizeSpread(ctx.data, m.threat.side, listOf(n.goal), defaultLeftoverOrder(m.facts.form.baseStats), checkCancel).minByOrNull { it.used } ?: return@mapNotNull null
        if (!plan.results.all { it.met }) return@mapNotNull null
        val sp = merged(ctx.data, m.build.sp, plan, n.goal) ?: return@mapNotNull null
        val added = Stat.entries.sumOf { maxOf(0, sp[it] - m.build.sp[it]) }
        if (n.cap != null && added > n.cap || sp == m.build.sp && plan.nature == m.build.nature) return@mapNotNull null
        Fix.SetSpread(m.slot, plan.nature, sp, Reason(n.fixed.key, n.fixed.text)) to listOf(n.fixed)
    }
}

/** Speed and bulk claims are not needs-check problems; they are proven by working them out again on [after]. */
fun spreadClaimHolds(f: Fixed, before: TeamAnalysis, after: TeamAnalysis): Boolean {
    val parts = f.key.split(':')
    val a = after.summary?.needs ?: return false
    val b = before.summary?.needs ?: return false
    val slot = parts.getOrNull(1)?.toIntOrNull() ?: return false
    return when (parts[0]) {
        "speed" -> {
            val tr = b.style.style == Style.TRICK_ROOM
            fun gain(n: NeedsCheck) = n.speed.firstOrNull { it.slot == slot }?.vs?.get(parts[2])?.let { if (tr) it.slower else it.faster } ?: 0.0
            gain(a) - gain(b) >= 0.10 - 1e-9
        }
        "bulk" -> {
            val data = after.input.data
            val me = threatOf(data, after.input.slots[slot]) ?: return false
            val foe = AnalysisCache().foes(after.input).firstOrNull { it.key == parts[2] } ?: return false
            survivedRolls(data, foe.threat.side, parts[3], me.side, broughtField(data, me.side, foe.threat.side, after.input.doubles)) >= 15
        }
        else -> false
    }
}
```

`statWord` is Task 7's. Two Speed notes: the Fixed text names the foe's Speed it passes, and the row's title (Task 7's `spreadWords`) names the new Speed in brackets when Speed changes: append `" (${speedAt(data, slotAfter, sp.spe)})"` to the Speed part in `spreadWords`, so the row reads "Garchomp: 2 more Speed points (169)", "Faster than the Kingambit at 168 (40% of its sets)", "10 VP".

- [ ] **Step 4: Run, then the suite; commit.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.advice.*' -q`. Commit: "Stat Point suggestions that reach a named knock-out, survival or Speed tier; wasted points".

---

## Task 9: The grade reads job counts and style needs; the old checklist goes; the picker orders by the engine

Deliverable: the grade's Fake Out, Intimidate, draws-attacks, speed and hits-both-foes parts score have against the style's need, so the grade never disagrees with the list (a need of 0 scores full); `Checklist.kt`, `TeamBrain.checklist`, `CheckKind`, `CheckStatus`, `CheckItem` and the editor's `Fixes` panel are deleted; "Fits my team" ranks by suggestion value with the usage nudge kept at most half, and its notes are the engine's own fix words; the grade's part names are plain words.

**Files:**
- Modify: `core/domain/brain/TeamScorer.kt`, `core/domain/brain/BrainApi.kt` (`Part` labels; delete `CheckKind`, `CheckStatus`, `CheckItem`, `TeamBrain.checklist`), `DefaultTeamBrain.kt`, `StubTeamBrain.kt`, `feature/teams/brainui/EditorBrainOverview.kt` (delete `Fixes`, `FixesPanel`), `EditorBrainLogic.kt` (delete `statusTone`, `visibleFixes`), `EditorBrainParts.kt` (delete `CheckStatusTag`), `feature/teams/page/TeamPage.kt` (delete the Offense `Fixes(CheckKind.COVERAGE…)` call), `SummaryTab.kt` (`JobsCard` loses `Fixes`), `PickerSorts.kt`, `PokemonPicker.kt`, `feature/teams/TeamEditorScreen.kt` (`PickerSources`).
- Delete: `core/domain/brain/Checklist.kt`.
- Test: `TeamScorerTest.kt`, `TeamBrainTest.kt`, `StubTeamBrainTest.kt`, `EngineScreensTest.kt`, `BrainPropertyTest.kt`, `EditorBrainLogicTest.kt`, `PickerSortsTest.kt`, `TeamPageLogicTest.kt`.

Consumes: `jobCounts`, `detectStyle`, `needOf` (Task 3); `evaluate`, `contextFor`, `AdviceRow` (Task 7). Produces:

```kotlin
fun jobCredit(c: JobCount): Double   // TeamScorer.kt: 1 when the need is 0, else have/need capped at 1 (one below when the named mode is missing)
data class PickerSources(val doubles: Boolean = true, val usage: UsageFile? = null, val teams: TeamListFile? = null, val ownedItems: Set<String> = emptySet(), val costs: CostFile? = null)
fun fitNumbers(input: AnalysisInput, index: Int, limit: Int = Int.MAX_VALUE, usage: Map<String, Double> = emptyMap(), ownedItems: Set<String> = emptySet(), costs: CostFile? = null, checkCancel: () -> Unit): Map<String, PickNumber>
```

- [ ] **Step 1: Write the failing grade tests.** Add to `TeamScorerTest.kt` (the file's `part(...)` helper scores a member list):

```kotlin
    /** Spec 8: the grade's job parts read the job counts and the style's needs. */
    @Test fun jobPartsScoreHaveAgainstTheStylesNeed() {
        val ho = SpecTeams.gholdengo.map { memberFacts(data, it)!! }          // Hyper offense: Fake Out 2 of 1, no Intimidate needed
        val s = scorer.score(ho)
        assertEquals(scorer.max(Part.FAKE_OUT), part(s, Part.FAKE_OUT).points, 1e-9)
        assertEquals(scorer.max(Part.INTIMIDATE), part(s, Part.INTIMIDATE).points, 1e-9) // need 0: full, and the line says so
        assertTrue(part(s, Part.INTIMIDATE).reasons.any { it.text == "Hyper offense doesn't need Intimidate" })
        val tr = SpecTeams.camerupt.map { memberFacts(data, it)!! }           // Trick Room: 2 speed modes wanted, 1 full
        assertEquals(scorer.max(Part.SPEED_CONTROL) * 0.5, part(scorer.score(tr), Part.SPEED_CONTROL).points, 1e-9)
    }

    @Test fun partNamesArePlainWords() {
        assertEquals("Draws attacks", Part.REDIRECTION.label)
        assertEquals("Hits both foes", Part.SPREAD.label)
    }
```

- [ ] **Step 2: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.TeamScorerTest' -q`.

- [ ] **Step 3: `TeamScorer`.** In `score`, work the jobs once: `val style = detectStyle(members); val jobs = jobCounts(members, doubles, style)`. Replace `speedControl`, `rolePart` (Fake Out, Intimidate), `redirection` and `spread` with one `jobPart`:

```kotlin
/** A job's share of its part: full when the style needs none, else have over need, one short while the named mode is missing. */
fun jobCredit(c: JobCount): Double = when {
    c.need <= 0.0 -> 1.0
    c.mustMissing -> minOf(c.have, c.need - 1) / c.need
    else -> minOf(1.0, c.have / c.need)
}

private fun jobPart(members: List<Member>, label: String, key: String, c: JobCount, style: Style, max: Double, r: MutableList<Reason>?): Double {
    val credit = jobCredit(c)
    if (r != null) {
        val who = c.sources.filter { it.credit > 0 }.joinToString(", ") { s -> "${data.movesById[s.id]?.name ?: data.abilitiesById[s.id]?.name ?: s.id} (${members[s.slot].name})" }
        when {
            c.need <= 0.0 && c.have <= 0.0 -> r += Reason("$key:none-needed", "${style.label} doesn't need $label", 0.0, Tone.INFO)
            credit >= 1.0 -> r += Reason("$key:ok", "$label: $who", 0.0, Tone.GOOD)
            else -> r += Reason("$key:short:${c.have}", "${style.label} wants ${c.need.words()} $label; you have ${c.have.words()}", -max * (1 - credit), if (c.have > 0) Tone.WARN else Tone.BAD)
        }
    }
    return max * credit
}
```

(`members` is the scored list; a source's `slot` is its place in that list. `words()` is Task 7's number wording: change it from `private` to `internal` in `advice/Gains.kt` and import it.) Call sites: `part(Part.FAKE_OUT) { m, r -> jobPart(members, "Fake Out", "fakeout", jobs.getValue(JobKind.FAKE_OUT), style.style, m, r) }`, and the same for `INTIMIDATE`, `REDIRECTION` (`DRAWS_ATTACKS`), `SPEED_CONTROL` (`SPEED`) and `SPREAD` (`HITS_BOTH`). Labels per part: Speed control "ways to control Speed", Fake Out "Fake Out", Intimidate "Intimidate", Draws attacks "a Pokémon that draws attacks", Hits both foes "attacks that hit both foes". `Part.REDIRECTION("Draws attacks")`, `Part.SPREAD("Hits both foes")`. Then `grep -rn "SPEED_CONTROL\b\|SPEED_DROP_MOVES\|MORE_SPEED_DROPS\|HEAL_MOVES\|DISRUPT_MOVES\|TAUNT_MOVES" app/src/main` and delete each table nothing reads any more (keep the ones `Member`, `BuildAdvisor` or `ItemAdvisor` still read). Delete `speedCredit`, `speedScore`, `ONE_SOURCE` after grepping their callers (`ItemAdvisor`, `BuildAdvisor`, `BestSix` may read `speedScore`: give those callers `jobCredit(jobCounts(ms, doubles, detectStyle(ms)).getValue(JobKind.SPEED))` instead). Update the old `TeamScorerTest` speed and Fake Out cases to the new lines, each re-worked by hand in its comment (one Tailwind on a Tailwind team: 1 mode of 2 wanted, and the Tailwind mode is there: half the part).

- [ ] **Step 4: Delete the checklist.** Remove `Checklist.kt`, `TeamBrain.checklist` and its overrides, `CheckKind`, `CheckStatus`, `CheckItem`, `Fixes`/`FixesPanel`, `statusTone`, `visibleFixes`, `CheckStatusTag`, the coverage `Fixes` call on Offense, and their tests (`TeamBrainTest.checklistOnTheSunSample`, `checklistOnALoneGarchompUsesEmptySlotsAndMoves`, `checklistPartlyStates`, the Singles checklist test and line 283's checklist comparison; `StubTeamBrainTest.checklistHasNineKindsAndEveryMissingItemOneAddPokemonFix`; `EngineScreensTest.checklistFixesApplyOnAPartialTeam`; the checklist lines in `BrainPropertyTest`; `EditorBrainLogicTest.checklistStatusIsAToneAndAWord` and its `visibleFixes` lines). `TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced` replaces `"Fixes("` with `"FixItSheet("` (placed by Task 11). `grep -rn "checklist\|CheckKind\|CheckItem\|CheckStatus" app/src` is empty afterwards.

- [ ] **Step 5: The picker.** Write the failing test in `PickerSortsTest.kt`:

```kotlin
    /** Spec 3 and 8: "Fits my team" is the suggestion value; usage adds at most half; the notes are the engine's fix words. */
    @Test fun fitsMyTeamFollowsTheEngine() {
        val input = pageInput(SpecTeams.twoFire.take(5), brain = BrainFixtures.brain(), foes = ladderTop20())
        val fits = fitNumbers(input, 5, limit = 12) {}
        assertTrue(fits.isNotEmpty())
        fits.values.forEach { n -> assertTrue(n.value.startsWith("Fixes ")); n.notes.forEach { assertTrue(plainProblems(it.text).isEmpty()) } }
        val used = fitNumbers(input, 5, limit = 12, usage = mapOf(fits.keys.last() to 1.0)) {}
        assertTrue(used.keys.indexOf(fits.keys.last()) <= fits.keys.indexOf(fits.keys.last())) // usage can lift it, never past half its own value
    }
```

(`ladderTop20()` is a test helper in `HandTeam.kt`: `Foes.Top(threatList(ThreatSettings(), true, RealData.data, usage, null, null) { emptyList() }.ids, usage = usage.doubles)` with the bundled usage file.) Then rewrite `fitNumbers`:

```kotlin
/**
 * Every Pokémon that can fill slot [index], ranked by what it fixes for this team (spec 3): the suggestion engine's value for it, plus
 * up to half that again from its ladder [usage] share (8 × the square root of the share). [limit] judges only that many of the gap
 * filler's best candidates (owned and not owned each); the rest follow, unnumbered. CPU work: call it off the main thread.
 */
fun fitNumbers(
    input: AnalysisInput, index: Int, limit: Int = Int.MAX_VALUE, usage: Map<String, Double> = emptyMap(), ownedItems: Set<String> = emptySet(),
    costs: CostFile? = null, checkCancel: () -> Unit,
): Map<String, PickNumber> {
    val brain = input.brain as? DefaultTeamBrain ?: return emptyMap()
    val open = input.slots.mapIndexed { i, s -> if (i == index) TeamSlot() else s } // a swap is judged by what the other five need
    val cache = AnalysisCache()
    val ctx = contextFor(input.copy(slots = open), cache, ownedItems, costs) ?: return emptyMap()
    val n = minOf(limit, MAX_FITS)
    val (owned, notOwned) = GapFiller(brain).rank(open, index, { true }, n, pass2 = n, checkCancel = checkCancel)
    val others = ctx.team.map { it.facts }
    val rows = (owned + notOwned).mapNotNull { s -> checkCancel(); evaluate(ctx, Fix.AddPokemon(s, null, Reason("fit", "fit")))?.let { s to it } }
        .map { (s, r) -> Triple(s, r, r.value + minOf(r.value / 2, 8 * sqrt(usage[s.candidate.speciesId] ?: 0.0))) }
        .sortedWith(compareBy({ -it.third }, { it.first.candidate.speciesId }))
    return rows.associate { (s, r, _) ->
        val m = brain.member(s.candidate.slot)
        val notes = r.fixes.take(2).map { Reason(it.key, it.text, 0.0, Tone.GOOD) } + listOfNotNull(m?.let { costOf(it, others) })
        s.candidate.speciesId to PickNumber("Fixes ${r.count}", notes.take(2))
    }
}

private const val MAX_FITS = 40
```

Delete `varied`, `FitRow`, `SUBJECT_NEEDS`, `needMet` and the old body; keep `costOf`, `usageShares`, `usedNumbers`, `pickable`, `pickRows`, `percent`. `PokemonPicker` takes `input: AnalysisInput?` instead of `brain: TeamBrain?` (its `fits` state keys on `input`, and it passes `sources.ownedItems` and `sources.costs`); `TeamPage` passes `analysis?.input`. `PickerSources` gains `ownedItems` and `costs`; `TeamEditorScreen` fills them from `container.ownedItems.items` and `container.meta.costs` (collected with `collectAsStateWithLifecycle`). Old `PickerSortsTest` cases that assert grade points are replaced by this one; cases for `usedNumbers`, `pickRows`, `pickable`, `costOf` stay.

- [ ] **Step 6: Run the brain and page tests, then the suite; commit.** "Grade reads job counts and style needs; the old checklist is gone; Fits my team follows the suggestion engine".

---

## Task 10: Team page checks 4.1 to 4.6, the style row and their icons

Deliverable: Summary shows "Style: Trick Room (found)" with its icon (a tap lists the styles; a choice shows "(your choice)" and "Use found style"), then six check rows, each with our pixel icon, a state word (Fine, Watch, Problem) with its icon, at most two lines, a tap for the detail, and a Fix button that opens the list filtered to it. Worked out in the Summary part, from the needs check.

**Files:**
- Create: `feature/teams/page/ChecksPart.kt`, `feature/teams/page/ChecksCard.kt`, `feature/teams/page/StyleRow.kt`, `core/designsystem/art/CheckIcons.kt`, `core/designsystem/art/PlanIcons.kt` (`git checkout origin/t2b -- app/src/main/java/app/pokihelp/core/designsystem/art/PlanIcons.kt app/src/test/java/app/pokihelp/core/designsystem/art/PlanIconsTest.kt`, then add `perish` and `balance`).
- Modify: `feature/teams/page/SummaryPart.kt` (`checks`), `SummaryTab.kt`, `TeamPage.kt` (wires `onStyle`).
- Test: `app/src/test/java/app/pokihelp/feature/teams/page/ChecksPartTest.kt`, `app/src/test/java/app/pokihelp/core/designsystem/art/CheckIconsTest.kt`, `PlanIconsTest.kt` (the two new glyphs), `StatGridFitTest.kt`-style layout test `ChecksLayoutTest.kt`.

Consumes: Tasks 3 to 8 (`NeedsCheck`, `speedModes`, `bulkTargets`, `speedTarget`, `speedAt`, `wastedPoints`, `Problem`). Produces:

```kotlin
enum class CheckId { SPEED, BULK, MIX, PIVOTS, SWITCH_INS, PLAN }
enum class CheckState(val word: String) { FINE("Fine"), WATCH("Watch"), PROBLEM("Problem") }
data class CheckRow(val id: CheckId, val state: CheckState, val lines: List<String>, val detail: List<String>, val problem: Problem?)
fun teamChecks(needs: NeedsCheck, input: AnalysisInput, foes: List<Foe>): List<CheckRow>
SummaryPart(…, checks: List<CheckRow> = emptyList())
object CheckIcons { val speed: ImageVector; val bulk; val mix; val pivots; val switchIns; val plan }
PlanIcons.perish, PlanIcons.balance
fun styleIcon(style: Style): ImageVector
```

- [ ] **Step 1: Write the failing logic tests.** `ChecksPartTest.kt`:

```kotlin
package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.needs.SpecTeams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksPartTest {
    private fun checks(slots: List<TeamSlot>, foes: Foes = ladderTop20()): Map<CheckId, CheckRow> {
        val input = pageInput(slots, foes = foes)
        val cache = AnalysisCache()
        return teamChecks(cache.needs(input), input, cache.foes(input)).associateBy { it.id }
    }

    /** Fixture 4: Farigiraf has Protect, and Fake Out from Incineroar and Rillaboom; the modes are Trick Room, Paralysis and Moves first. */
    @Test fun thePlanChecklistOfTheTrickRoomTeam() {
        val plan = checks(SpecTeams.camerupt).getValue(CheckId.PLAN)
        assertEquals("1 full way to control Speed: Trick Room. Some too: Paralysis, Moves first.", plan.lines[0])
        assertEquals("Farigiraf is protected: Protect, and Fake Out from Incineroar and Rillaboom.", plan.lines[1])
        plan.detail.filter { it.contains("%)") }.forEach { line -> assertTrue(line, line.contains(" beats ") || line.contains("Nothing on your team beats")) }
    }

    @Test fun noPlanChecklistWithoutAPlanStyle() {
        assertTrue(CheckId.PLAN !in checks(SpecTeams.heatran)) // Balance
    }

    /** Fixture 2: three switch-out moves and Balance wants 2. */
    @Test fun pivotsSayWhatTheStyleWants() {
        assertEquals("3 switch-out moves; Balance wants 2.", checks(SpecTeams.heatran).getValue(CheckId.PIVOTS).lines[0])
    }

    /** 4.3: four of six attack physically (Sneasler, Rillaboom, Incineroar, Garchomp): Watch. */
    @Test fun attackMixWatchesAtFour() {
        val mix = checks(SpecTeams.gholdengo).getValue(CheckId.MIX)
        assertEquals(CheckState.WATCH, mix.state)
        assertEquals("4 of 6 attack physically: one Intimidate or Will-O-Wisp cuts most of your damage.", mix.lines[0])
    }

    /** 4.1's sentence shapes. */
    @Test fun speedLinesNameTheTopPokemonAndCoinFlips() {
        val speed = checks(SpecTeams.twoFire).getValue(CheckId.SPEED)
        assertTrue(speed.detail.any { Regex("^Garchomp, \\d+: faster than \\d+ of 20 top Pokémon\\.").containsMatchIn(it) })
        speed.detail.filter { "coin flip" in it }.forEach { assertTrue(it, Regex("Same Speed as \\d+% of .+: a coin flip\\.").containsMatchIn(it)) }
    }

    @Test fun everyLineIsPlainAndAtMostTwoPerRow() {
        checks(SpecTeams.floette).values.forEach { r ->
            assertTrue(r.lines.size <= 2)
            (r.lines + r.detail).forEach { assertEquals(it, emptyList<String>(), app.pokihelp.core.domain.brain.advice.plainProblems(it)) }
        }
    }
}
```

- [ ] **Step 2: Run and watch them fail.** `GW testDebugUnitTest --tests 'app.pokihelp.feature.teams.page.ChecksPartTest' -q`.

- [ ] **Step 3: `ChecksPart.kt`.**

```kotlin
package app.pokihelp.feature.teams.page

enum class CheckId { SPEED, BULK, MIX, PIVOTS, SWITCH_INS, PLAN }
enum class CheckState(val word: String) { FINE("Fine"), WATCH("Watch"), PROBLEM("Problem") }
/** One check row (spec 4): [lines] at most two, [detail] for the tap, [problem] for the Fix button (null: no button). */
data class CheckRow(val id: CheckId, val state: CheckState, val lines: List<String>, val detail: List<String>, val problem: Problem?)

private const val VP_PER_POINT = 5 // shortcut: check lines use the spec's 5 VP per point; suggestion rows read costs.json. Upgrade if costs.json ever changes it.
private fun pct(x: Double) = "${(x * 100).roundToInt()}%"

/** Spec 4.1 to 4.6 (4.6 only for Trick Room, Tailwind and weather styles). */
fun teamChecks(needs: NeedsCheck, input: AnalysisInput, foes: List<Foe>): List<CheckRow> {
    val data = input.data
    val team = teamMembers(data, input.slots)
    fun name(slot: Int) = team.firstOrNull { it.slot == slot }?.facts?.name ?: "Slot ${slot + 1}"
    fun foeName(key: String) = foes.firstOrNull { it.key == key }?.species?.name ?: key
    return listOfNotNull(
        speedCheck(needs, input, team, foes, ::name, ::foeName), bulkCheck(needs, input, team, foes, ::name), mixCheck(needs, team),
        pivotCheck(needs, team, foes, data), switchInCheck(needs, ::name, ::foeName), planCheck(needs, input, team, foes, ::name, ::foeName),
    )
}

private fun speedCheck(needs: NeedsCheck, input: AnalysisInput, team: List<TeamMember>, foes: List<Foe>, name: (Int) -> String, foeName: (String) -> String): CheckRow {
    val tr = needs.style.style == Style.TRICK_ROOM
    val tiers = needs.speed.sortedBy { if (tr) it.speed else -it.speed }
    val per = tiers.map { t ->
        val ahead = t.vs.count { (_, s) -> (if (tr) s.slower else s.faster) >= 0.5 }
        val flip = t.vs.maxByOrNull { it.value.tie }?.takeIf { it.value.tie >= 0.25 }
        "${name(t.slot)}, ${t.speed}: ${if (tr) "slower" else "faster"} than $ahead of ${t.vs.size} top Pokémon." +
            (flip?.let { (k, s) -> " Same Speed as ${pct(s.tie)} of ${foeName(k)}: a coin flip." } ?: "")
    }
    val own = needs.speed.groupBy { it.speed }.filterValues { it.size >= 2 }.map { (sp, l) -> "${l.joinToString(" and ") { name(it.slot) }} are both $sp: you can't tell which moves first." }
    val gaps = team.mapNotNull { m ->
        foes.mapNotNull { f -> speedTarget(needs, m.slot, m.threat.speed, f.key, tr)?.let { (target, share) -> f to (target to share) } }
            .mapNotNull { (f, t) ->
                val range = if (tr) (m.build.sp.spe - 1 downTo 0) else (m.build.sp.spe + 1..input.data.rules.maxSpPerStat)
                range.firstOrNull { s -> speedAt(input.data, m.build, s).let { if (tr) it <= t.first else it >= t.first } }?.let { s -> Triple(f, t, s) }
            }.minByOrNull { kotlin.math.abs(it.third - m.build.sp.spe) }?.let { (f, t, s) ->
                val n = kotlin.math.abs(s - m.build.sp.spe)
                val at = if (tr) t.first + 1 else t.first - 1
                val more = if (n == 1) "One point ${if (tr) "less" else "more"}" else "$n points ${if (tr) "less" else "more"}"
                val vp = if (tr) "free" else "${n * VP_PER_POINT} VP"
                "${name(m.slot)}: $more (${speedAt(input.data, m.build, s)}) ${if (n == 1) "passes" else "pass"} the ${f.species.name} at $at. $vp." to m.slot
            }
    }
    val flips = per.filter { "coin flip" in it }
    val wasted = team.flatMap { m -> wastedPoints(input.data, m, needs, foes, input.doubles).filter { it.stat == Stat.SPE }.map { "${name(m.slot)}: ${it.text}." } }
    val lines = (own + flips).take(2).ifEmpty { listOf("No coin flips against the top Pokémon.") }
    return CheckRow(CheckId.SPEED, if (own.isNotEmpty() || flips.isNotEmpty()) CheckState.WATCH else CheckState.FINE, lines, per + own + gaps.map { it.first } + wasted,
        gaps.firstOrNull()?.second?.let { Problem.Speed(it, name(it)) })
}

private fun bulkCheck(needs: NeedsCheck, input: AnalysisInput, team: List<TeamMember>, foes: List<Foe>, name: (Int) -> String): CheckRow {
    val lines = ArrayList<String>(); val misses = ArrayList<Pair<String, Int>>()
    for (m in team) for (h in bulkTargets(input.data, m, needs, foes, input.doubles)) {
        val weather = h.field.weather.takeIf { it != Weather.NONE }?.let { " in ${weatherWord(it)}" }.orEmpty()
        val move = input.data.movesById[h.moveId]?.name ?: h.moveId
        lines += "${name(m.slot)}: survives ${h.foeName}'s $move$weather, ${h.survived} of 16."
        if (h.survived < 15) {
            val plan = optimizeSpread(input.data, m.threat.side, listOf(Goal.Survive(h.attacker.copy(moveId = h.moveId), 1, h.field, 1.0 / 16, must = true)), defaultLeftoverOrder(m.facts.form.baseStats)).minByOrNull { it.used }
            val added = plan?.let { p -> Stat.entries.sumOf { maxOf(0, p.sp[it] - m.build.sp[it]) } }
            if (plan != null && plan.results.all { it.met } && added != null && added <= BULK_CAP && plan.nature == m.build.nature) {
                val stat = Stat.entries.filter { plan.sp[it] > m.build.sp[it] }.joinToString(" and ") { statWord(it) }
                misses += "${name(m.slot)}: $added Stat Points in $stat survive $move$weather, ${added * VP_PER_POINT} VP." to m.slot
            }
        }
    }
    val wasted = team.flatMap { m -> wastedPoints(input.data, m, needs, foes, input.doubles).filter { it.stat in setOf(Stat.HP, Stat.DEF, Stat.SPD) }.map { "${name(m.slot)}: ${it.text}." } }
    return CheckRow(CheckId.BULK, if (misses.isNotEmpty()) CheckState.WATCH else CheckState.FINE, misses.map { it.first }.take(2).ifEmpty { listOf("Every listed hit is survived 15 of 16 times or more.") },
        lines + misses.map { it.first } + wasted, misses.firstOrNull()?.second?.let { Problem.Bulk(it, name(it)) })
}

private fun mixCheck(needs: NeedsCheck, team: List<TeamMember>): CheckRow {
    val n = team.size
    val p = needs.mix.physical.size; val s = needs.mix.special.size
    val kind = when { p >= 4 -> "physically" to "one Intimidate or Will-O-Wisp"; s >= 4 -> "specially" to "one Snarl or Light Screen"; else -> null }
    val stacked = needs.mix.types.filterValues { it.size >= 3 }.map { (t, l) -> "${l.size} $t types." }
    val line = kind?.let { (how, cut) -> "${maxOf(p, s)} of $n attack $how: $cut cuts most of your damage." } ?: "$p attack physically, $s specially."
    val state = when { maxOf(p, s) >= 5 -> CheckState.PROBLEM; maxOf(p, s) == 4 || stacked.isNotEmpty() -> CheckState.WATCH; else -> CheckState.FINE }
    return CheckRow(CheckId.MIX, state, (listOf(line) + stacked).take(2), listOf(line) + stacked, null)
}

private val LOOP = listOf("Fire", "Water", "Grass")

private fun pivotCheck(needs: NeedsCheck, team: List<TeamMember>, foes: List<Foe>, data: GameData): CheckRow {
    val c = needs.jobs.getValue(JobKind.SWITCH_OUT)
    val n = c.have.toInt()
    val head = "$n switch-out move${if (n == 1) "" else "s"}; ${needs.style.style.label} " + if (c.need > 0) "wants ${c.need.toInt()}." else "needs none."
    val gaps = foes.flatMap { f -> f.species.types.filter { it in LOOP }.map { t -> f to t } }.filter { (f, t) ->
        team.none { m -> m.facts.takesFrom(t) < 1.0 && m.facts.damaging.any { mv -> multiplier(data.typeChart, mv.type, f.species.types) > 1.0 } }
    }.map { (f, t) -> "Nothing takes ${f.species.name}'s $t hits and hits back." to f }
    val state = if (c.short || gaps.isNotEmpty()) CheckState.WATCH else CheckState.FINE
    val problem = if (c.short) Problem.Job(JobKind.SWITCH_OUT) else gaps.firstOrNull()?.second?.let { f -> Problem.Threat(f.key, f.species.name, needs.threat(f.key)?.answers?.size ?: 0) }
    return CheckRow(CheckId.PIVOTS, state, (listOf(head) + gaps.map { it.first }).take(2), listOf(head) + gaps.map { it.first }, problem)
}

private fun switchInCheck(needs: NeedsCheck, name: (Int) -> String, foeName: (String) -> String): CheckRow {
    val none = needs.threats.filter { it.safe.isEmpty() }
    val line = if (none.isEmpty()) "Each top Pokémon has a safe switch-in." else "Nothing switches in safely on ${none.size} of ${needs.threats.size} top Pokémon: ${none.take(3).joinToString(", ") { foeName(it.key) }}."
    return CheckRow(CheckId.SWITCH_INS, if (none.isEmpty()) CheckState.FINE else CheckState.WATCH, listOf(line),
        needs.threats.map { t -> "${foeName(t.key)}: " + if (t.safe.isEmpty()) "nothing switches in safely." else "safe to switch in: ${t.safe.joinToString(", ") { name(it) }}." },
        none.firstOrNull()?.let { Problem.SafeSwitch(it.key, foeName(it.key)) })
}
```

```kotlin
/** Spec 4.6's stoppers per plan. */
private val BASE_STOPPERS = setOf("taunt", "imprison", "encore", "haze", "roar", "whirlwind", FAKE_OUT)
private fun stoppers(style: Style, team: List<TeamMember>, modes: Map<SpeedMode, Double>): Set<String> = BASE_STOPPERS + when (style.column) {
    2 -> setOf("trickroom")
    1 -> setOf("tailwind", "trickroom")
    3 -> WEATHER_SET_MOVES + FIELD_SETTER_ABILITIES.filterValues { it.weather && it.name != style.name }.keys
    else -> emptySet()
} + if (SpeedMode.MOVES_FIRST in modes) setOf("psychicterrain", "psychicsurge") else emptySet()

private fun planCheck(needs: NeedsCheck, input: AnalysisInput, team: List<TeamMember>, foes: List<Foe>, name: (Int) -> String, foeName: (String) -> String): CheckRow? {
    val style = needs.style.style
    if (style.column !in setOf(1, 2, 3)) return null
    val data = input.data
    val modes = speedModes(needs.jobs.getValue(JobKind.SPEED))
    val full = modes.filterValues { it >= 1.0 }.keys; val some = modes.filterValues { it < 1.0 }.keys
    val modesLine = "${full.size} full way${if (full.size == 1) "" else "s"} to control Speed${if (full.isEmpty()) "" else ": " + full.joinToString(", ") { it.label }}." +
        if (some.isEmpty()) "" else " Some too: ${some.joinToString(", ") { it.label }}."
    val setters = team.filter { m -> when (style.column) { 2 -> "trickroom" in m.facts.moveIds; 1 -> "tailwind" in m.facts.moveIds; else -> FIELD_SETTER_ABILITIES[m.facts.ability]?.name == style.name } }
    val guard = setters.map { s ->
        val own = listOfNotNull("Protect".takeIf { s.facts.hasProtect }, "Focus Sash".takeIf { s.build.item == "focussash" })
        val fake = team.filter { it !== s && FAKE_OUT in it.facts.moveIds }.map { it.facts.name }
        val draw = team.filter { it !== s && (it.facts.moveIds.any { id -> id in DRAW_MOVES }) }.map { it.facts.name }
        val help = listOfNotNull(fake.takeIf { it.isNotEmpty() }?.let { "Fake Out from ${nameList(it)}" }, draw.takeIf { it.isNotEmpty() }?.let { "attacks drawn by ${nameList(it)}" })
        when {
            own.isEmpty() -> "${s.facts.name} has no Protect or Focus Sash." to s.slot
            help.isEmpty() -> "${s.facts.name} has ${own.joinToString(" and ")}, but nothing uses Fake Out or draws attacks for it." to null
            else -> "${s.facts.name} is protected: ${own.joinToString(" and ")}, and ${help.joinToString(" and ")}." to null
        }
    }
    val kinds = stoppers(style, team, modes)
    val usage = (input.foes as? Foes.Top)?.usage
    val stops = foes.flatMap { f ->
        val mon = usageMon(usage, f.species.id)
        val shares: Map<String, Double> = mon?.let { (it.moves + it.abilities).associate { s -> s.id to s.p } } ?: (f.slot.moves.filterNotNull() + listOfNotNull(f.slot.ability)).associateWith { 1.0 }
        shares.filter { (id, p) -> id in kinds && p >= 0.05 }.map { (id, p) -> Triple(f, id, p) }
    }.sortedByDescending { it.third }.map { (f, id, p) ->
        val what = data.movesById[id]?.name ?: data.abilitiesById[id]?.name ?: id
        val beater = needs.threat(f.key)?.answers?.sortedBy { it.kind }?.firstOrNull()
        "$what: ${f.species.name} (${pct(p)}). " + (beater?.let { "${name(it.slot)} beats ${f.species.name}." } ?: "Nothing on your team beats ${f.species.name}.") to (f.takeIf { beater == null })
    }
    val unguarded = guard.firstNotNullOfOrNull { it.second }
    val unbeaten = stops.firstNotNullOfOrNull { it.second }
    val state = when { unguarded != null -> CheckState.PROBLEM; needs.jobs.getValue(JobKind.SPEED).short || unbeaten != null -> CheckState.WATCH; else -> CheckState.FINE }
    val problem = unguarded?.let { Problem.Guard(it, name(it)) } ?: Problem.Job(JobKind.SPEED).takeIf { needs.jobs.getValue(JobKind.SPEED).short }
        ?: unbeaten?.let { Problem.Threat(it.key, it.species.name, needs.threat(it.key)?.answers?.size ?: 0) }
    return CheckRow(CheckId.PLAN, state, listOf(modesLine) + guard.map { it.first }.take(1), listOf(modesLine) + guard.map { it.first } + stops.map { it.first }.take(8), problem)
}
```

`summaryPart` adds `checks = needs?.let { teamChecks(it, input, cache.foes(input)) }.orEmpty()`. `Problem`, `BULK_CAP`, `statWord`, `bulkTargets`, `speedTarget`, `wastedPoints` come from `core/domain/brain/advice`; `speedModes`, `speedAt` from `needs`.

- [ ] **Step 4: Icons.** Bring `PlanIcons.kt` and `PlanIconsTest.kt` from t2b (step command above). Add to `PlanIcons`:

```kotlin
    /** Perish trap: an hourglass, its sand half run through. */
    val perish: ImageVector by lazy {
        hd("perish", shape(22, 28) { x, y ->
            val w = if (y <= 13) 10.5 - y * 0.62 else 10.5 - (27 - y) * 0.62
            y <= 2 || y >= 25 || abs(x - 10.5) <= maxOf(1.6, w) && (y in 3..24)
        }, VoxelIcons.PURPLE)
    }

    /** Balance: a scale: a post, a beam and two pans. */
    val balance: ImageVector by lazy {
        hd("balance", shape(28, 26) { x, y ->
            (x in 12..15 && y in 3..23) || (y in 3..5 && x in 2..25) || (y in 22..25 && x in 7..20) ||
                listOf(4.5, 22.5).any { cx -> y in 11..14 && abs(x - cx) <= 4.5 || seg(x, y, cx, 5.0, cx - 3.5, 11.0) <= 1.0 || seg(x, y, cx, 5.0, cx + 3.5, 11.0) <= 1.0 }
        }, VoxelIcons.STEEL)
    }
```

`styleIcon(style)`: `TRICK_ROOM → trickRoom, TAILWIND → tailwind, SUN → sun, RAIN → rain, SAND → sand, SNOW → snow, HYPER_OFFENSE → attack, BULKY_SETUP → bulky, PERISH_TRAP → perish, BALANCE → balance`. `PlanIconsTest`'s map gains `"Perish" to perish, "Balance" to balance`.

`CheckIcons.kt` (same `hd`, `seg` and `shape` helpers as `PlanIcons`; copy the two private helpers):

```kotlin
/** Team page check glyphs on the HD 32 grid, lit top left, 1px ink outline, strokes at least 3px. Drawn untinted with PixelImage. */
object CheckIcons {
    /** Speed tiers: a stopwatch: a ring, a crown button, one hand. */
    val speed: ImageVector by lazy { hd("speed", shape(26, 28) { x, y -> hypot(x - 12.5, y - 15.5) in 8.4..12.0 || y in 0..2 && x in 10..15 || y in 3..4 && x in 11..14 || seg(x, y, 12.5, 15.5, 17.0, 10.5) <= 1.6 }, VoxelIcons.TEAL) }
    /** Bulk targets: a shield. */
    val bulk: ImageVector by lazy { hd("bulk", shape(24, 28) { x, y -> val half = if (y <= 12) 11.5 else 11.5 * sqrt(maxOf(0.0, 1 - ((y - 12) / 15.5).pow(2))); abs(x - 11.5) <= half }, VoxelIcons.BLUE) }
    /** Attack mix: a disc split in two halves with a gap. */
    val mix: ImageVector by lazy { hd("mix", shape(28, 28) { x, y -> hypot(x - 13.5, y - 13.5) <= 12.5 && abs(x - 13.5) >= 1.5 }, VoxelIcons.ORANGE) }
    /** Switch-out moves and the type loop: a U-turn arrow. */
    val pivots: ImageVector by lazy {
        val head = listOf(16.0 to 15.0, 27.0 to 15.0, 21.5 to 23.5)
        hd("pivots", shape(28, 26) { x, y -> (x in 3..6 && y in 9..25) || (x in 18..21 && y in 9..15) || hypot(x - 12.0, y - 9.0) in 6.5..9.5 && y <= 9 || PixelIconsHd.inPolygon(head, x + 0.5, y + 0.5) }, VoxelIcons.GREEN)
    }
    /** Safe switch-ins: a door, ajar. */
    val switchIns: ImageVector by lazy { hd("switch-ins", shape(22, 28) { x, y -> (x in 1..20 && y in 0..2) || (x in 1..3 && y in 0..27) || (x in 18..20 && y in 0..27) || (x in 6..14 && y in 5..27 && !(x in 11..12 && y in 14..16)) }, VoxelIcons.BROWN) }
    /** Plan checklist: a clipboard with two ticks. */
    val plan: ImageVector by lazy {
        hd("plan", shape(24, 28) { x, y -> (x in 0..23 && y in 3..27 && !(x in 3..20 && y in 6..24)) || (x in 7..16 && y in 0..5) ||
            seg(x, y, 5.0, 12.0, 8.0, 15.0) <= 1.2 || seg(x, y, 8.0, 15.0, 13.0, 9.0) <= 1.2 || (x in 15..19 && y in 12..13) || (x in 5..19 && y in 19..20) }, VoxelIcons.GOLD)
    }
}
```

`CheckIconsTest` copies `PlanIconsTest`'s two tests for these six (HD 32 grid, ink-ringed, inside the 1px margin, more than 150 opaque pixels, all distinct; preview sheets `check-icons.png` and `check-icons-dark.png`). Look at both preview sheets at 4x; redraw any glyph that reads as a blob at 24dp before committing.

- [ ] **Step 5: The UI.** `StyleRow.kt`:

```kotlin
/** "Style: Trick Room (found)" with its icon; with a second mode ", with Bulky set-up". A tap opens [StyleSheet]. 48dp row. */
@Composable internal fun StyleRow(style: StyleRead, onOpen: () -> Unit, modifier: Modifier = Modifier)
/** The ten styles, each with its icon; the found one marked "(found)"; a pick calls [onPick]; "Use found style" calls it with null. */
@Composable internal fun StyleSheet(style: StyleRead, onPick: (Style?) -> Unit, onDismiss: () -> Unit)
```

Words: row text `"Style: ${style.style.label} (${if (style.chosen != null) "your choice" else "found"})"` + `", with ${second.label}"` when the found style has a second mode and no choice is made; spoken text the same. Sheet title "Team style"; under it the muted line "Bitto reads it from your moves and abilities. Pick another to judge the team by it."; one 48dp row per style (icon 24dp at whole-number scale, label, "(found)" beside the found one, a check icon beside the current one); a secondary button "Use found style" shown only when a choice is set.

`ChecksCard.kt`:

```kotlin
/** Spec 4's check rows in one card: icon, state word with its icon, at most two lines, tap for detail, Fix for the filtered list. */
@Composable internal fun ChecksCard(rows: List<CheckRow>, onFix: ((Problem) -> Unit)?, modifier: Modifier = Modifier)
@Composable private fun CheckRowView(row: CheckRow, onOpen: () -> Unit, onFix: (() -> Unit)?)
@Composable internal fun CheckDetailSheet(row: CheckRow, onFix: (() -> Unit)?, onDismiss: () -> Unit)
```

Card title "Checks". Row titles: SPEED "Speed tiers", BULK "Bulk targets", MIX "Attack mix", PIVOTS "Switch-out moves and type loop", SWITCH_INS "Safe switch-ins", PLAN "Plan checklist". State tag: `StatusTag(row.state.word, icon, tone)` with FINE → `PixelIcons.check`/GOOD, WATCH → `PixelIcons.warn`/WARN, PROBLEM → `PixelIcons.cross`/BAD. Each line a body `Text` (14sp, whole words, no `maxLines` cut). The row is one 48dp-minimum clickable with `semantics(mergeDescendants = true)` and contentDescription `"${title}: ${state.word}. ${lines.joinToString(" ")}"`. The Fix button `PixelButton("Fix", …, style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle, spokenText = row.problem!!.button)` shows only when `onFix != null && row.problem != null`. The detail sheet: title, state tag, every `detail` line, the Fix button. No animation beyond the bottom sheet's own (already reduced-motion aware).

`SummaryTab` order: headlines, `StyleRow`, `GradeCard`, `ChecksCard`, `JobsCard`, `SuggestionsCard` (Task 11), `TodoCard`; 12dp between blocks (`Rhythm.block`). `TeamPage` holds `var styleSheet by rememberSaveable { mutableStateOf(false) }` and calls `vm.onStyle`.

`ChecksLayoutTest` (pure, like `StatGridFitTest`): every row title and state word fits one line at 320dp width with font scale 1.3 using the project's text-measure helper the other layout tests use; every line breaks only at spaces (no `breakAfterHyphen` needed for these words).

- [ ] **Step 6: Run, look, commit.** `GW testDebugUnitTest --tests 'app.pokihelp.feature.teams.page.*' --tests 'app.pokihelp.core.designsystem.art.*' -q`, then the suite. Commit: "Team page checks: Speed tiers, bulk targets, attack mix, switch-out moves and type loop, safe switch-ins, plan checklist; the team style row".

---

## Task 11: Fix it and Before and after on the new engine; suggestions on Summary, Threats and the Pokémon sheet

Deliverable: every problem row (a job, a check, a threat, a shared weakness, a member) has a Fix button that opens t2a's Fix it sheet listing that problem's suggestions from `adviceList` (grouped, each with what it fixes, its target and its cost, "Use this" as one Undo step); Summary shows the first five suggestions and "All suggestions (N)", with "Checking changes…" meanwhile; Before and after (t2a, as is) shows what an edit changed; the Threats tab names hard and soft answers, safe switch-ins, "Leave it" and the "Left on purpose" list; "Gaps you're leaving" is listed; each damaging move on the Pokémon sheet names its target (3.2).

**Files:**
- Create: `feature/teams/page/FixItSheet.kt` and `BeforeAfter.kt` (`git checkout origin/t2a -- app/src/main/java/app/pokihelp/feature/teams/page/FixItSheet.kt app/src/main/java/app/pokihelp/feature/teams/page/BeforeAfter.kt app/src/test/java/app/pokihelp/feature/teams/page/BeforeAfterTest.kt`), `feature/teams/page/SuggestionsCard.kt`.
- Modify: `FixItSheet.kt` (rebuilt on `adviceList`), `FixIt.kt` (add `headlineProblem`, `threatProblem`, `moveNotes`), `SummaryTab.kt`, `TeamPage.kt`, `ThreatsTab.kt`, `DefenseTab.kt`, `PokemonSheet.kt`, `core/designsystem/components/MoveRow.kt`.
- Test: `app/src/test/java/app/pokihelp/feature/teams/page/FixItTest.kt`, `BeforeAfterTest.kt` (from t2a), `MoveNotesTest.kt`.

Consumes: Tasks 5, 7, 8, 10. Produces:

```kotlin
fun headlineProblem(a: TeamAnalysis, tab: TeamTab): Problem?      // Defense: the first shared weakness; Threats: the first open or thin threat; else null
fun threatProblem(r: ThreatRow): Problem.Threat
fun moveNotes(needs: NeedsCheck, slot: Int, input: AnalysisInput, foes: List<Foe>): List<String?>   // one per move place, 3.2
@Composable internal fun FixItSheet(problem: Problem?, input: AnalysisInput, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, sources: PickerSources, onDismiss: () -> Unit)
@Composable internal fun SuggestionsCard(input: AnalysisInput, sources: PickerSources, onAll: () -> Unit, onUse: (AdviceRow) -> Unit)
fun MoveRow(…, note: String? = null)
```

- [ ] **Step 1: Write the failing tests.** `MoveNotesTest.kt` (3.2, worked from Task 4's numbers):

```kotlin
package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.garchomp
import app.pokihelp.core.domain.brain.needs.TeamSlotFixtures.sneasler
import org.junit.Assert.assertEquals
import org.junit.Test

class MoveNotesTest {
    /** Earthquake knocks Sneasler out in one hit and nothing else on the team does; Dragon Claw only in 2: nothing the team lacks. */
    @Test fun eachMoveNamesItsTarget() {
        val input = pageInput(listOf(garchomp), foes = Foes.Team("Rival", listOf(sneasler)))
        val cache = AnalysisCache()
        val notes = moveNotes(cache.needs(input), 0, input, cache.foes(input))
        assertEquals("Knocks out Sneasler in one hit, the only one on your team", notes[0])
        assertEquals("Nothing your team doesn't already do", notes[1])
        assertEquals(listOf(null, null), notes.drop(2)) // empty places
    }
}
```

`FixItTest.kt`:

```kotlin
package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.advice.Problem
import app.pokihelp.core.domain.brain.advice.adviceList
import app.pokihelp.core.domain.brain.needs.JobKind
import app.pokihelp.core.domain.brain.needs.SpecTeams
import org.junit.Assert.assertTrue
import org.junit.Test

class FixItTest {
    /** A filtered list only holds rows that fix that problem, each proven on the team. */
    @Test fun theListIsFilteredToItsProblem() {
        val bare = SpecTeams.camerupt.mapIndexed { i, s -> if (i == 1 || i == 2) s.copy(moves = s.moves.map { m -> if (m == "fakeout") null else m }) else s } // no Fake Out left
        val input = pageInput(bare, brain = BrainFixtures.brain(), foes = ladderTop20())
        val rows = adviceList(input, AnalysisCache(), emptySet(), null, Problem.Job(JobKind.FAKE_OUT)).rows
        assertTrue(rows.isNotEmpty())
        rows.forEach { r -> assertTrue(r.title, r.fixes.any { it.key == "job:FAKE_OUT" }) }
    }

    @Test fun theDefenseButtonOpensASharedWeaknessOnly() {
        val a = settledAnalysis(pageInput(SpecTeams.camerupt, brain = BrainFixtures.brain(), foes = ladderTop20()))
        val p = headlineProblem(a, TeamTab.DEFENSE)
        assertTrue(p == null || p is Problem.SharedWeakness && p.type in a.summary!!.needs!!.sharedWeak)
    }
}
```

`BeforeAfterTest.kt` comes from t2a unchanged; it must pass with the new `Job.kind` type (it reads `kind.label` and `JobStatus`).

- [ ] **Step 2: Run and watch them fail.**

- [ ] **Step 3: `moveNotes` (3.2) in `FixIt.kt`.**

```kotlin
/**
 * What each move of [slot] is for (3.2): "Knocks out Heatran in 2 hits, the only one on your team", "Hits both foes", the job it does,
 * or "Nothing your team doesn't already do" for a dead move. Null for an empty place.
 */
fun moveNotes(needs: NeedsCheck, slot: Int, input: AnalysisInput, foes: List<Foe>): List<String?> {
    val dead = deadMoves(needs, input.slots, input.data)
    fun foe(k: String) = foes.firstOrNull { it.key == k }?.species?.name ?: k
    return input.slots[slot].moves.map { id ->
        if (id == null) return@map null
        val ref = MoveRef(slot, id)
        val ko = needs.ko[ref].orEmpty()
        val only = ko.entries.filter { (k, n) -> needs.bestKo[k] == n && needs.ko.none { (r, h) -> r != ref && h[k] == n } }.minByOrNull { it.value }
        val job = needs.jobs.entries.firstOrNull { (_, c) -> c.sources.any { it.slot == slot && it.id == id && it.credit > 0 } }?.key
        when {
            only != null -> "Knocks out ${foe(only.key)} ${if (only.value == 1) "in one hit" else "in 2 hits"}, the only one on your team"
            ref in dead -> "Nothing your team doesn't already do"
            job == JobKind.HITS_BOTH -> "Hits both foes"
            job == JobKind.SPEED -> needs.jobs.getValue(JobKind.SPEED).sources.first { it.slot == slot && it.id == id }.mode?.let { "Speed control: ${it.label}" }
            job != null -> job.label
            ko.isNotEmpty() -> ko.minByOrNull { it.value }!!.let { (k, n) -> "Knocks out ${foe(k)} ${if (n == 1) "in one hit" else "in 2 hits"}" }
            else -> null
        }
    }
}
```

`MoveRow` gains `note: String? = null`, shown as a muted 14sp line under the name inside the same merged row (its contentDescription gains ". $note"). `PokemonSheet` gets `moveNotes: List<String?> = emptyList()` and passes `moveNotes.getOrNull(i)`; `TeamPage` computes it from `analysis?.summary?.needs` for the open slot (a cheap read of the cached check).

- [ ] **Step 4: Rebuild `FixItSheet` on the engine.** Keep t2a's sheet frame, loading, `ChangeLine` and `ChangeStrip`; replace the `FixOption` list:

```kotlin
/** The list for [problem] (null: every suggestion), worked out when opened for the team as it is now. A tap applies one change as one Undo step. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixItSheet(problem: Problem?, input: AnalysisInput, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, sources: PickerSources, onDismiss: () -> Unit) =
    PixelBottomSheet(onDismiss) {
        val slots = state.team.slots
        val load by produceState<Load<AdviceList>>(Load.Loading, problem, slots, input.foes, input.brain, input.doubles, input.style, input.left, sources.ownedItems, sources.costs) {
            value = try {
                val job = coroutineContext
                Load.Ready(withContext(Dispatchers.Default) { adviceList(input.copy(slots = slots), AnalysisCache(), sources.ownedItems, sources.costs, problem) { job.ensureActive() } })
            } catch (e: CancellationException) { throw e } catch (e: Exception) { Load.Failed }
        }
        // … title: problem?.button ?: "All suggestions"; then by state:
    }
```

Words: loading `"Checking changes…"` with `BrainLoading(3)`; failed `"These can't be worked out right now. Your team is not affected."`; empty `"No change found that fixes this."`; the note under the title `"Each one is tried on your team first."`. Rows grouped by `groupOf(row, problem).heading`; each row: a small sprite (the member it changes or the incoming Pokémon; Showdown sprite through `SpriteSlot`), the title (`breakAfterHyphen`), `NotOwnedTag()` for `FixKind.NOT_OWNED`, one `ChangeLine` per `Fixed` (check icon), the cost line (`"Cost: ${row.cost.text}"`, a warn icon when `row.cost.loses` is not empty, else the coin-free info icon), and `PixelButton("Use this", …, icon = PixelIcons.check, spokenText = "Use this: ${row.title}")` which calls `actions.onReplaceTeam(state.team.copy(slots = row.slots))` (the editor's own one-step edit, so Undo takes it back) and dismisses. After the rows: a "Gaps you're leaving" heading with `"${name}: no change here fixes it."` per gap (thin or open threats no row fixes), and a "Left on purpose" heading with `"${name}: ${answers} answers"` per left threat and a "Bring back" secondary button (calls `vm.onLeave(key, false)` through a new `onLeave` parameter).

- [ ] **Step 5: Wire the buttons.** `TeamPage` keeps t2a's `fixing: Problem?` state, `BeforeAfter` strip and `LaunchedEffect`s (8 s, cleared by the next edit, `STRIP_MS = 8_000`), and opens `FixItSheet(fixing, …, picker, …)`. Problem sources:
- `SummaryTab.JobsCard`: each job not Done → `Problem.Job(kind)`; `ChecksCard` → `row.problem`; headline rows → `headlineProblem`.
- `headlineProblem`: `DEFENSE → needs.sharedWeak.firstOrNull()?.let { Problem.SharedWeakness(it, Words(data, slots, foes).usersOf(it)) }`; `THREATS → rows.firstOrNull { !it.left && it.level != ThreatLevel.HANDLED }?.let(::threatProblem)`; Offense → null (coverage offers are gone, spec 8).
- `DefenseTab`: t2a's "Ways to cover X" button only on shared weaknesses (3.4's definition), else none.
- `ThreatsTab` rows: under the shown duel, one line per answer kind: `"Beats it and can switch in: Incineroar"`, `"Beats it if already out: Garchomp"`, `"Beats it with your Trick Room up: Camerupt"` (or "with your Tailwind up"), then `"Safe to switch in: Incineroar, Gholdengo"` or `"Nothing switches in safely"`. Thin and open rows get two secondary buttons: `threatProblem(row).button` (opens Fix it) and `"Leave it"` (calls `onLeave(row.foe, true)`); rows left on purpose sit under a "Left on purpose" heading with their counts and a "Bring back" button. All buttons 48dp, icon plus word.
- `SuggestionsCard`: computes `adviceList(input, AnalysisCache(), sources.ownedItems, sources.costs)` with `produceState` off the main thread; shows `"Checking changes…"` meanwhile, then the first five rows (title, first fix line, cost line, "Use this") and a secondary button `"All suggestions (${rows.size})"` that opens `FixItSheet(null, …)`; with no rows: `"Nothing to add: every change Bitto tried brings nothing new."`. Its title is "Suggestions".

- [ ] **Step 6: Run, then the suite; commit.** `GW testDebugUnitTest --tests 'app.pokihelp.feature.teams.*' -q`, then the full suite. Commit: "Fix it and Before and after on the new engine; suggestions on Summary; Threats name hard and soft answers and safe switch-ins; moves name their targets".

---

## Task 12: The five spec teams, plain words everywhere, timing, release 0.15.0

Deliverable: the section-10 fixture tests run on frozen copies of the data and usage files and pass (or say, by hand, why the frozen data disagrees); no shown string holds a never-shown word; the timing budgets hold; the version is 0.15.0 with its CHANGELOG entry.

**Files:**
- Create: `app/src/test/resources/frozen/champions.json`, `app/src/test/resources/frozen/usage.json` (copies of `app/src/main/assets/champions.json` and `app/src/main/assets/meta/usage.json` as of this task), `app/src/test/java/app/pokihelp/Frozen.kt`, `app/src/test/java/app/pokihelp/core/domain/brain/needs/SpecTeamsTest.kt`, `app/src/test/java/app/pokihelp/feature/teams/page/PlainWordsEverywhereTest.kt`.
- Modify: `CHANGELOG.md`, `app/build.gradle.kts` (`appVersionName = "0.15.0"`).

Consumes: everything above.

- [ ] **Step 1: Freeze the data.**

```bash
mkdir -p app/src/test/resources/frozen
cp app/src/main/assets/champions.json app/src/test/resources/frozen/champions.json
cp app/src/main/assets/meta/usage.json app/src/test/resources/frozen/usage.json
```

`Frozen.kt`:

```kotlin
package app.pokihelp

/** Frozen copies of the data and usage files (spec 10): fixture verdicts never move when the bundled files update. */
object Frozen {
    val data by lazy { app.pokihelp.core.data.parseGameData(java.io.File("src/test/resources/frozen/champions.json").readText()) }
    val usage by lazy { app.pokihelp.core.data.meta.parseUsageFile(java.io.File("src/test/resources/frozen/usage.json").readText()) }
}
```

- [ ] **Step 2: Write the fixture tests.** `SpecTeamsTest.kt` (each expectation is spec 10's, worked by hand there; a line the frozen data disagrees with is re-checked by hand and its comment says why, never flipped to match):

```kotlin
package app.pokihelp.core.domain.brain.needs

import app.pokihelp.Frozen
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.threatList
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.advice.adviceList
import app.pokihelp.core.domain.brain.advice.contextFor
import app.pokihelp.core.domain.brain.advice.evaluate
import app.pokihelp.core.domain.brain.advice.plainProblems
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.CheckId
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.moveNotes
import app.pokihelp.feature.teams.page.teamChecks
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecTeamsTest {
    private val data = Frozen.data
    private val top = Foes.Top(threatList(ThreatSettings(), true, data, Frozen.usage, null, null) { emptyList() }.ids, usage = Frozen.usage.doubles)
    private val brain = DefaultTeamBrain(BrainContext(data, true, emptyList<OwnedEntry>(), emptyList()))
    private val roster = teamRoster(data).mapTo(HashSet()) { it.id }
    private fun input(t: List<TeamSlot>) = AnalysisInput(data, roster, t, true, brain, top)
    private fun needs(t: List<TeamSlot>) = AnalysisCache().needs(input(t))
    private fun rows(t: List<TeamSlot>) = adviceList(input(t), AnalysisCache(), emptySet(), null).rows
    private fun moveType(f: Fix) = (f as? Fix.AddMove)?.moveId?.let { data.movesById[it]?.type }
    private fun key(id: String) = top.ids.indexOf(id).let { if (it >= 0) id else null }

    @Test fun everyFixtureIsALegalTeam() {
        listOf(SpecTeams.gholdengo, SpecTeams.heatran, SpecTeams.floette, SpecTeams.camerupt, SpecTeams.twoFire).flatten().forEach { s ->
            val sp = data.speciesById.getValue(s.speciesId!!)
            s.moves.filterNotNull().forEach { assertTrue("${sp.id} $it", it in sp.learnset) }
            s.ability?.let { assertTrue("${sp.id} $it", it in abilityIds(sp)) }
            s.item?.let { assertTrue("${sp.id} $it", it in data.itemsById) }
        }
    }

    /** 1. bsmifffy: Hyper offense; Fake Out 2 so Fake Out scores zero on every member; Mega Charizard Y covered with a hard answer; Earthquake named; Ghost left as a gap, not forced. */
    @Test fun bsmifffysGholdengoTeam() {
        val t = SpecTeams.gholdengo
        val n = needs(t)
        assertEquals(Style.HYPER_OFFENSE, n.style.style)
        assertEquals(2.0, n.jobs.getValue(JobKind.FAKE_OUT).have, 0.0)
        val ctx = contextFor(input(t), AnalysisCache(), emptySet(), null)!!
        t.indices.filter { "fakeout" in data.speciesById.getValue(t[it].speciesId!!).learnset && "fakeout" !in t[it].moves }
            .forEach { i -> assertNull(evaluate(ctx, Fix.AddMove(i, "fakeout", 3, app.pokihelp.core.domain.brain.Reason("t", "t")))) }
        key("charizardmegay")?.let { k ->
            val y = n.threat(k)!!
            assertEquals(ThreatState.COVERED, y.state)
            assertTrue(y.answers.any { it.kind == AnswerKind.HARD })
        }
        assertTrue(moveNotes(n, 4, input(t), AnalysisCache().foes(input(t)))[0] != null) // Earthquake names what it is for
        assertTrue(rows(t).none { r -> r.fixes.all { it.key == "weak:Ghost" } })     // Ghost is not a forced fix
    }

    /** 2. Wolfey: Balance; 3 switch-out moves, none suggested; Aurora Veil counts as screens; Light Clay's job; Encore stops a foe; Moves first meets the speed need: no Tailwind or Icy Wind listed. */
    @Test fun wolfeysHeatranTeam() {
        val t = SpecTeams.heatran
        val n = needs(t)
        assertEquals(Style.BALANCE, n.style.style)
        assertEquals(3.0, n.jobs.getValue(JobKind.SWITCH_OUT).have, 0.0)
        assertEquals(1.0, n.jobs.getValue(JobKind.SCREENS).have, 0.0)
        assertEquals("Screens last 8 turns", n.items.single { it.itemId == "lightclay" }.text)
        assertEquals(1.0, n.jobs.getValue(JobKind.STOPS_FOE).have, 0.0)
        assertFalse(n.jobs.getValue(JobKind.SPEED).short)
        val r = rows(t)
        assertTrue(r.none { it.fixes.any { f -> f.key == "job:SWITCH_OUT" || f.key == "job:SPEED" } })
        assertTrue(r.none { (it.fix as? Fix.AddMove)?.moveId in setOf("tailwind", "icywind") })
    }

    /** 3. Arsal: Sun with second mode Bulky set-up; Chlorophyll with Drought meets the speed need; no Grass move among Venusaur's suggestions; Earth Power names its targets. */
    @Test fun arsalsFloetteSunTeam() {
        val t = SpecTeams.floette
        val n = needs(t)
        assertEquals(StyleRead(Style.SUN, Style.BULKY_SETUP), n.style)
        assertFalse(n.jobs.getValue(JobKind.SPEED).short)
        assertTrue(rows(t).none { r -> (r.fix as? Fix.AddMove)?.slot == 5 && moveType(r.fix) == "Grass" })
        val note = moveNotes(n, 5, input(t), AnalysisCache().foes(input(t)))[1]
        assertTrue("$note", note == null || note.startsWith("Knocks out") || note == "Nothing your team doesn't already do")
    }

    /** 4. Cybertron: Trick Room; Fake Out 2 meets the need; Farigiraf protected; stoppers each with who beats them; modes Trick Room, Paralysis, Moves first; Water is met by Rillaboom, so no resist berry. */
    @Test fun cybertronsCameruptTrickRoomTeam() {
        val t = SpecTeams.camerupt
        val n = needs(t)
        assertEquals(Style.TRICK_ROOM, n.style.style)
        assertFalse(n.jobs.getValue(JobKind.FAKE_OUT).short)
        val plan = teamChecks(n, input(t), AnalysisCache().foes(input(t))).single { it.id == CheckId.PLAN }
        assertEquals("Farigiraf is protected: Protect, and Fake Out from Incineroar and Rillaboom.", plan.lines[1])
        assertEquals(listOf(SpeedMode.TRICK_ROOM, SpeedMode.PARALYSIS, SpeedMode.MOVES_FIRST), speedModes(n.jobs.getValue(JobKind.SPEED)).keys.toList())
        assertTrue("Water" !in n.sharedWeak)
        assertTrue(rows(t).none { (it.fix as? Fix.SetItem)?.itemId == "passhoberry" })
    }

    /** 5. Two Fire moves: Tailwind; every Fire move any of the six learns scores zero and none is listed; Garchomp's empty move gets only a move with a target or a job. */
    @Test fun twoFireMoves() {
        val t = SpecTeams.twoFire
        assertEquals(Style.TAILWIND, needs(t).style.style)
        val r = rows(t)
        assertTrue(r.none { moveType(it.fix) == "Fire" })
        val ctx = contextFor(input(t), AnalysisCache(), emptySet(), null)!!
        t.indices.forEach { i ->
            data.speciesById.getValue(t[i].speciesId!!).learnset.mapNotNull(data.movesById::get).filter { it.type == "Fire" && it.category != "Status" && it.id !in t[i].moves }
                .forEach { mv -> assertNull("${t[i].speciesId} ${mv.id}", evaluate(ctx, Fix.AddMove(i, mv.id, t[i].moves.indexOf(null).takeIf { it >= 0 } ?: 3, app.pokihelp.core.domain.brain.Reason("t", "t")))) }
        }
        r.filter { (it.fix as? Fix.AddMove)?.slot == 2 }.forEach { assertTrue(it.title, it.fixes.any { f -> f.key.startsWith("ko:") || f.key.startsWith("job:") || f.key.startsWith("threat:") }) }
    }

    /** 3.9: no shown word from the never-shown column, on any fixture. */
    @Test fun plainWordsOnEveryFixture() {
        listOf(SpecTeams.gholdengo, SpecTeams.heatran, SpecTeams.floette, SpecTeams.camerupt, SpecTeams.twoFire).forEach { t ->
            val texts = rows(t).flatMap { r -> listOf(r.title, r.cost.text) + r.fixes.map { it.text } } +
                teamChecks(needs(t), input(t), AnalysisCache().foes(input(t))).flatMap { it.lines + it.detail }
            texts.forEach { assertEquals(it, emptyList<String>(), plainProblems(it)) }
        }
    }
}
```

`PlainWordsEverywhereTest.kt` scans the string literals of the files that make advice (`feature/teams/page/*.kt` and `core/domain/brain/advice/*.kt`, `core/domain/brain/needs/*.kt`, `TeamScorer.kt`) with `plainProblems` on each double-quoted literal, the way `TeamPageLogicTest` reads sources; KDoc and comments are skipped. Literals that are ids (all lower case, no spaces) are skipped.

- [ ] **Step 3: Run them.** `GW testDebugUnitTest --tests 'app.pokihelp.core.domain.brain.needs.SpecTeamsTest' --tests 'app.pokihelp.feature.teams.page.PlainWordsEverywhereTest' -q`. For a failing verdict: work the duel or job by hand on the frozen data, write the working in the test comment, and fix the code when the code is wrong; when the frozen data really disagrees with the spec's verdict (a learnset or a usage set differs from the source's game), keep the spec's verdict out of the assertion only for that one line and say why in the comment.

- [ ] **Step 4: Timing.** Run `NeedsBenchmarkTest` and note the printed times in the commit message. The needs check's one-member edit stays under 100 ms and the cold check under 1,500 ms on the PC JVM; the warm `adviceList` under 1,000 ms (about 3 s on a mid-range phone, during which the page says "Checking changes…").

- [ ] **Step 5: Release notes and version.** `app/build.gradle.kts`: `val appVersionName = "0.15.0"`. `CHANGELOG.md`, a new section above 0.14.1:

```markdown
## 0.15.0
- Team advice that builds on what your team already does. Every suggestion now names what it fixes, for which Pokémon, and what it costs in VP: "Garchomp: Rock Slide in place of Dragon Claw. A second answer to Mega Charizard Y: knocks it out in 2 hits. 250 VP; loses Dragon Claw, which had no target." A change that adds nothing new (a second Fire move when Heat Wave already does the job) is never offered.
- Your team's style is read from its moves and abilities (Trick Room, Tailwind, Sun, Rain, Sand, Snow, Hyper offense, Bulky set-up, Perish trap or Balance) and sets what it needs: how many Fake Outs, ways to control Speed, switch-out moves and more. Tap the style to pick another.
- New checks on Summary: Speed tiers against the real spreads top players use (with coin flips and the points that pass the next one), bulk targets (which top hits each Pokémon survives, and the Stat Points that would make it), attack mix, switch-out moves and the Fire, Water and Grass loop, safe switch-ins, and for Trick Room, Tailwind and weather teams a plan checklist: your ways to control Speed, whether the setter is protected, and what stops the plan and who beats it.
- Threats: each top Pokémon shows who beats it and can switch in, who beats it if already out, and who wins only with your Trick Room or Tailwind up; two answers with one that switches in is enough. "Leave it" moves a threat you accept to "Left on purpose".
- Fix it: every problem has a button that lists the changes that fix it, cheapest first, each tried on your team before it is shown; Use this is one Undo step, and Before and after shows what the edit changed.
- Threat list setting: the top 10, 20 or 30, from the Smogon ladder or tournament teams.
- My Pokémon has an Items tab: tick the items and Mega Stones you own, and suggestions count them as free.
- Fairer duels everywhere: one turn-by-turn judge for every matchup, where whoever moves second hits with the HP it has left, and a Pokémon switching in is judged from the HP one hit leaves it.
```

- [ ] **Step 6: The full suite, then commit.** `GW testDebugUnitTest assembleDebug -q`. Commit: "Release 0.15.0: team advice that builds on what the team already does".

---

## Spec coverage (0.15.0)

| Spec item | Task |
|---|---|
| 2 `NeedsCheck`, kept by `AnalysisCache`, edits redo only changed members | 3, 5 |
| 2.1 jobs, credits, modes, Protect per member, tables in `BrainTables`, `TeamJobs` shows `NeedsCheck.jobs` | 3, 5 |
| 2.2 hard, soft, plan up (owner ruling), covered / thin / open, Leave it, safe switch-ins, start-HP input | 1, 4, 5, 11 |
| 2.3 KO targets per move, Speed from real spreads (tournament: ladder spreads, else the set marked "guess"), attack mix, item jobs | 4, 5 |
| 2.4 style, second mode, choice kept per team id, needs table, setters need Protect or Sash, weights in `Weights.kt` | 3, 10 |
| 3.1 one job one move, dead moves | 7, 11 |
| 3.2 every move names its target | 11 |
| 3.3 set first, then owned teammate, then not owned | 7 |
| 3.4 teammate first for a shared weakness, Patch rows | 5, 7 |
| 3.5 one slot two jobs | 7 |
| 3.6 two answers is enough, Gaps you're leaving | 7, 11 |
| 3.7 costs, order, `costs.json`, owned items and Mega Stones, unknown price, owned species without a build | 6, 7 |
| 3.8 Stat Points to a threshold through `optimizeSpread`, wasted points | 8, 10 |
| 3.9 fix, cost and target in plain words, first five and "All suggestions (N)" | 7, 11, 12 |
| 4.1 to 4.6 checks | 10 (4.5's per-row lines: 11) |
| 7 threat list settings, replaces `TOP_THREATS` and `SCORED_THREATS` | 2 |
| 8 t2b judge and tests 1 to 7; t2a Fix it, `settledAnalysis`, `solves`, Before and after; replaces checklist fixes, `Jobs`, `ThreatsPart` answer counts, `fitNumbers` grade order (usage nudge kept); grade reads job counts | 1, 5, 7, 9, 11 |
| 10 fixtures on frozen data, one test per rule, plain words, proven rows, timing | 3 to 12 |
