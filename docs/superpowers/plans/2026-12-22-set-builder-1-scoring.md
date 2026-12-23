# Set builder, plan 1: scoring and threats — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The brain scores moves the way a good player would: the ability counts (Mega Launcher keeps pulse moves), spread moves that hit the partner pay for it, Foul Play and recoil are scored honestly, role moves and locked places are never swapped away, a Trick Room Pokémon is advised as one only when someone sets Trick Room, threats follow the format, and every threat line names its real source.

**Architecture:**
- Two shared tables first, in `core/domain/brain`: `AbilityEffects` (ability → power, type, partner immunity) and `MoveKinds` (move → job tags). Plan 2 starts once Task 1 is merged.
- `BuildAdvisor` reads them. Tips become "swap only when it clearly helps": a change must beat the move it replaces by `SWAP_MIN_GAIN` with the slot's other moves as context, role moves and locked places are skipped, and nature/SP are worked out on the set the user ends up with.
- Threats come from one pure function, `brainThreats`, fed to the brain through `BrainContext.threats` (format-aware, labelled). The brain never fetches.
- Duels pass abilities into the calc's battlers (measured first) and keep a second, Trick Room cell per threat.

**Tech Stack:** Kotlin, Jetpack Compose (only the tips card, grade card and weakness screen text), JUnit4 on the JVM, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-set-builder-design.md` (binding). This plan covers items A 1–5 and C 15–17, plus the shared `AbilityEffects` and `MoveKinds`. Plan 2 (B 6–14, `SlotUsage`, `SlotRole`) and plan 3 (D, E, `TeamSlot.keep`/`shiny`) are separate.

**Paths:** `brain/` = `app/src/main/java/app/pokihelp/core/domain/brain/`; `meta/` = `app/src/main/java/app/pokihelp/core/data/meta/`; `brainui/` = `app/src/main/java/app/pokihelp/feature/teams/brainui/`; `test/` = `app/src/test/java/app/pokihelp/`.

## Global Constraints

- **Branch:** work on `redesign`. Each task runs on its own branch off `redesign` (one git worktree per parallel task) and is merged back in wave order. No push, merge to `main`, tag, release or version change (owner Q2 = a: everything ships with the single redesign release; no 0.15.1).
- **Libraries and maths:** no new data source and no new library. No change to the damage calculator's maths: only reuse it (`calcDamage`, `calcMoveDamage`, `ATE`, `NO_TYPE_CHANGE`, `abilityTypeModifier`, `TARGET_ATTACK`, `DEF_AS_ATTACK` stay as they are).
- **Data source:** live Champions Battle Data drives usage features; Smogon is only a fallback. The credit stays verbatim: `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`. Limitless and "Sample" labels stay where true. Team-wide lists (threats) keep the whole-list rule: one list, one source.
- **Never fetch from the brain.** Threats read `MetaRepository.bestUsage` and the bundled files only. `LiveEverywhereTest.passiveSurfacesDoNotFetch` stays unchanged in this plan (plan 2 changes it on purpose).
- **Anti-goals:** no surface with numbers but no source and date; app reasoning never presented as a fact from the source (a "Guess" tag marks it); never drop information a screen shows today; "Use all" never changes a move the user locked.
- **Legal:** the fan-app disclaimer stays word for word. No sprite changes.
- **Text:** the pixel font only for short labels (≤ 2 words, ≤ 14 characters). Touch targets ≥ 48 dp; heights are minimums. Everything works at 360 dp, 1.3× text, light/dark, RTL and Pro mode.
- **Performance:** the brain runs on the team page; new scoring must not make tips noticeably slower. Item 16 is measured before and after (Task 5); more than 20% slower means cache or limit.
- **Brain API for locks:** the brain takes `keep: Set<Int>` (kept move places 0–3) as a parameter. It never reads `TeamSlot.keep` (plan 3 adds that field; plan 2 passes `slot.keep`).
- **Shared signatures** (spec "Shared interface signatures", owned by this plan, exactly):
  - `object AbilityEffects { fun powerMultiplier(abilityId: String?, move: Move, user: Species): Double; fun boostLabel(abilityId: String?, move: Move): String?; fun typeAfterAbility(abilityId: String?, move: Move): String; fun partnerImmuneTo(abilityId: String?, moveType: String): Boolean }` in `brain/AbilityEffects.kt`.
  - `enum class MoveKind { PROTECT, SPEED_CONTROL, TRICK_ROOM, TAILWIND, REDIRECT, FAKE_OUT, HELPING_HAND, STAT_DROP, STATUS, TERRAIN, WEATHER, PIVOT, PRIORITY, SETUP, RECOVERY, IMPRISON }` and `object MoveKinds { fun of(move: Move): Set<MoveKind>; fun isRoleMove(move: Move, doubles: Boolean): Boolean }` in `brain/MoveKinds.kt`.
- **Tests:** a test that pins old behaviour is changed on purpose, in the one task listed for it, and named in that commit body. Never weaken or delete a test to make it pass. These guards stay green and unchanged: `TeamPageLogicTest`, `LiveThreatsTest`, `LiveEverywhereTest`, `NoticesTest`, `LegalPagesTest`, `MetaTeamsSourceTest` (existing tests), `BrainHubTest` (existing tests), `TeamBrainTest.theBrainHasNoUsageInput`, `TeamBrainTest.bestSixWithEveryPokemonOwnedFinishesInBudget`, `BrainPropertyTest.performanceTargets`, `AdvisorTest.duelAgreesWithTheCounterFinder`, `AdvisorTest.trickRoomMemberGetsABraveOrQuietNatureAndNoSpeed`.
- **Line endings:** files are CRLF in the working tree, LF in the index. Keep each file's endings; new files are CRLF; a scripted edit reads with `newline=''` and writes CRLF back; never write `\r\r\n`.
- **Comments:** keep existing comments unless the code they describe changes. Every score constant gets a short comment saying why its value (spec "Left to the builder").
- **Gradle** (PowerShell, worktree root):
  - one class: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.AbilityEffectsTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t<N>" --console=plain`
  - always pass the registry flag in a worktree, so parallel builds don't share a daemon. Never run a plain `gradlew --stop`.
  - at most 3 builders at once, shared with plans 2 and 3 (RAM).
- **Commits:** at least one per task. Message style `Brain: pulse moves keep their Mega Launcher boost`, a short body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (with the registry flag).

## Rulings on spec gaps (apply them; don't re-decide)

- **Swap gain lives here.** Item 11's threshold belongs to plan 2, but the item 1 and 4 tests can't pass while a tip may swap a better move for a worse one. This plan adds `SWAP_MIN_GAIN = 10.0`. A proposed move replaces a filled place only when it beats the old move by at least that much, with both scored against the slot's other moves. Plan 2 owns the value and the "at most 2 swaps, show the gain" rules.
- **Trick Room setter fix lives here.** Item 10 (`SlotRole`) is plan 2's, but the Farigiraf and "no Speed SP without a setter" tests are this plan's. So `BuildAdvisor` counts the slot's own Trick Room, and the Trick Room nature/SP rules need a real setter. Plan 2 swaps the helper for `SlotRole`. The "Atk and SpA < 90" support test stays for plan 2.
- **Role moves:** Helping Hand, Follow Me, Rage Powder and Protect are role moves in Doubles only: the first three do nothing in Singles. The only named reason to replace a role move in this plan is Tailwind on a team where another member sets Trick Room ("clashes with your Trick Room").
- **Immune partner** means any teammate: immune by type (the type chart gives 0) or by ability (`AbilityEffects.partnerImmuneTo`, Telepathy for every type).
- **AbilityEffects scope:** only boosts that need no battle state. Leave out Guts, Toxic Boost, Flare Boost, Blaze and its kin, Analytic, Flash Fire (switched on), Sand Force, Supreme Overlord, Stakeout, Slow Start, Defeatist, Solar Power, Protosynthesis, Quark Drive, Hadron Engine, Orichalcum Pulse, Mega Sol and Hustle. Agreement with the calc is proved by a test (spec "Left to the builder": either is fine); the calc does not read the table.
- **Foul Play** is scored against the threats' mean base Attack (100 with no threats), capped at the user's own best attack stat. Foul Play and Body Press count as neither physical nor special when choosing nature and SP.
- **Singles with no Singles usage** gets no threats (the Meta threats part scales away). Singles never falls back to tournament or sample teams, which are Doubles.
- **Trick Room in duels:** "Trick Room member" means a slow member (base Speed ≤ 60, `Member.slow`). "The team sets Trick Room" means any member has `Role.TRICK_ROOM`. It changes the team score, the checklist and the solo highlights. The planner (`BattlePlanner`) and the Counter, pair and damage screens are unchanged.
- **Guess tag:** in this plan every tip is the app's reading, so the card shows one Guess line at the top. Plan 2 splits usage facts (untagged) from reasoning (tagged).

## Review Focus

- **A Mega holder:** scoring must use the Mega's ability in proposals too, not the base form's. Blastoise holding Blastoisinite scores its pulse moves with Mega Launcher. Owned by Task 2 (test `megaHolderScoresWithTheMegaAbility`).
- **-ate abilities:** Sylveon's Pixilate Hyper Voice is a Fairy STAB move for STAB, coverage and the same-type check, not a Normal one. Owned by Task 2 (test `ateMovesTakeTheirNewTypeAndStab`).
- **Duplicate moves already on a slot** (the editor allows them today): "Use all" and the swap logic never write a move already on the slot, and never put two changes in one place. Owned by Task 3 (test `useAllNeverDuplicatesAMove`).
- **Every place locked or a role move:** a checklist or weakness "Teach X" fix for that slot is dropped. It is never offered with no place to go, which the editor would answer with "stale fix". Owned by Task 3 (test `teachFixesSkipASlotWithNoFreePlace`).
- **Live data arriving mid-session:** the threat source changes from Limitless to Battle Data. The brain is rebuilt, and the footer and grade card name the new source together. Owned by Task 4 (test `aNewThreatSourceGivesANewBrain`).

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Needs |
|---|---|---|
| A | 1 AbilityEffects and MoveKinds · 4 Format-aware threats and honest labels · 5 Abilities in duels (measured) | `redesign` tip |
| B | 2 Ability-aware, spread-aware scorer · 6 Trick Room in duels | 2 after 1; 6 after 4 and 5 |
| C | 3 Role moves kept, locks, Trick Room setter, final-set nature | 2 (and 4 merged) |
| D | 7 Full gate | everything before |

- Merge a wave's branches into `redesign` one at a time, running the whole unit-test suite after each merge, before starting the next wave.
- Task 1 merges first in wave A: plan 2 starts after it.
- The builder budget (3) is shared with plans 2 and 3. When plan 3 is running, start wave A's tasks as builders free up. The Needs column is the only hard order.
- Overlaps inside a wave are small and in different hunks:
  - wave A: `BrainTables.kt` (1: header comment only); `BuildAdvisor.kt`, `ItemAdvisor.kt`, `Checklist.kt`, `DefaultTeamBrain.kt` (4: label strings and threat source); `MemberFacts.kt` (5: the two battlers).
  - wave B: `BuildAdvisor.kt` (2), against `MemberFacts.kt`, `Duel.kt`, `TeamScorer.kt`, `Checklist.threats`, `DefaultTeamBrain.member` and `soloValue` (6).
- **For plan 2's controller:** plan 2's `BuildAdvisor` tasks should start after this plan's Task 3 merges. `BrainContext` gains `threats` here as its 5th parameter, so plan 2 adds `usageFor` after it.

---

### Task 1: `AbilityEffects` and `MoveKinds`

**Files:**
- Create: `brain/AbilityEffects.kt`, `brain/MoveKinds.kt`
- Modify: `brain/BrainTables.kt` (the header comment at lines 3–6 only: it says champions.json has no move flags, which is stale since schema 2. New text: the data has flags; these tables hold what flags can't say, and `MoveKinds` is the one lookup new code reads)
- Test: create `test/core/domain/brain/AbilityEffectsTest.kt`, `test/core/domain/brain/MoveKindsTest.kt`

**Interfaces:**
- Consumes: `ATE`, `NO_TYPE_CHANGE` (`core/domain/damage/MoveConditions.kt`), `abilityTypeModifier` (`feature/teams/TeamCoverage.kt`), the `BrainTables` move lists.
- Produces (beyond the four shared signatures in Global Constraints):
  - `AbilityEffects.covered: Set<String>`: ability ids with a power or type rule.
  - `AbilityEffects.names: Map<String, String>`: display names for the labels, so `boostLabel` needs no `GameData`.
  - `fun AbilityEffects.partnerEffect(abilityId: String?): String?`: the one-line partner job for `armortail`, `queenlymajesty`, `dazzling`, `friendguard` and `telepathy`, else null.
  - `internal val MoveKinds.listedIds: Set<String>`.

Power rules (factor; condition on the move): `technician` 1.5 (data power 1..60) · `megalauncher` 1.5 (`pulse`) · `strongjaw` 1.5 (`bite`) · `sharpness` 1.5 (`slicing`) · `steelyspirit` 1.5 (Steel) · `toughclaws` 1.3 (`contact`) · `punkrock` 1.3 (`sound`) · `sheerforce` 1.3 (`secondary`, or `electroshot`/`orderup`) · `ironfist` 1.2 (`punch`) · `reckless` 1.2 (`recoil`) · `aerilate`/`pixilate`/`refrigerate`/`galvanize`/`dragonize` 1.2 (Normal move not in `NO_TYPE_CHANGE`; type from `ATE`) · `normalize` 1.2 (type becomes Normal) · `liquidvoice` 1.0 (`sound` becomes Water) · `hugepower`/`purepower` 2.0 (Physical) · `gorillatactics` 1.5 (Physical) · `dragonsmaw` (Dragon), `firemane` (Fire), `steelworker` (Steel), `rockypayload` (Rock) 1.5 · `transistor` 1.3 (Electric) · `waterbubble` 2.0 (Water) · `adaptability` 4/3 when `typeAfterAbility` is one of `user.types`. Only damaging moves (category not Status) are boosted. `boostLabel` is `"${names[id]} ×${factor}"` with `×1.5`, `×1.3`, `×1.2`, `×2` written that way. It is null for Adaptability, whose effect shows in the STAB line (Task 2).

Kinds: `PROTECT` = `PROTECT_MOVES` · `SPEED_CONTROL` = `SPEED_CONTROL.keys` + `MORE_SPEED_DROPS` · `TRICK_ROOM` = `trickroom` · `TAILWIND` = `tailwind` · `REDIRECT` = `REDIRECT_MOVES` · `FAKE_OUT` = `fakeout` · `HELPING_HAND` = `helpinghand` · `IMPRISON` = `imprison` · `STAT_DROP` = `SPEED_DROP_MOVES` + `MORE_SPEED_DROPS` + `snarl, partingshot, charm, featherdance, faketears, screech, nobleroar, tickle, eerieimpulse, metalsound, spiritbreak, lunge, breakingswipe, strugglebug, mysticalfire, skittersmack, chillingwater` · `STATUS` = `STATUS_SPREADERS` + `hypnosis, stunspore, poisonpowder, confuseray` · `TERRAIN`/`WEATHER` = `FIELD_SETTER_MOVES` by `FieldKind.weather` · `PIVOT` = `SWITCH_MOVES` · `PRIORITY` = data `priority > 0` and category not Status · `SETUP` = `SETUP_MOVES` + `coil, growth, shiftgear, tidyup, irondefense` · `RECOVERY` = `HEAL_MOVES` − `healbell`. Every id above was checked against `champions.json` (all present). `isRoleMove(move, doubles)`: the kinds meet `{TRICK_ROOM, TAILWIND, FAKE_OUT, IMPRISON}`, or `doubles` and the kinds meet `{REDIRECT, HELPING_HAND, PROTECT}`.

- [ ] **Step 1: Write `AbilityEffectsTest` (failing)**

```kotlin
private fun move(id: String) = data.movesById.getValue(id)
private fun species(id: String) = data.speciesById.getValue(id)

@Test fun megaLauncherBoostsPulseMovesOnly() { val claw = species("clawitzer")
    assertEquals(1.5, AbilityEffects.powerMultiplier("megalauncher", move("dragonpulse"), claw), 0.0)
    assertEquals(1.5, AbilityEffects.powerMultiplier("megalauncher", move("aurasphere"), claw), 0.0)
    assertEquals(1.0, AbilityEffects.powerMultiplier("megalauncher", move("surf"), claw), 0.0)
    assertEquals(1.0, AbilityEffects.powerMultiplier(null, move("dragonpulse"), claw), 0.0)
    assertEquals("Mega Launcher ×1.5", AbilityEffects.boostLabel("megalauncher", move("waterpulse")))
    assertNull(AbilityEffects.boostLabel("megalauncher", move("surf"))) }
@Test fun adaptabilityIsStabOnly() { val pz = species("porygonz")
    assertEquals(4.0 / 3, AbilityEffects.powerMultiplier("adaptability", move("hypervoice"), pz), 1e-12)
    assertEquals(1.0, AbilityEffects.powerMultiplier("adaptability", move("thunderbolt"), pz), 0.0)
    assertNull(AbilityEffects.boostLabel("adaptability", move("hypervoice"))) }
@Test fun ateChangesTypeAndPower() {
    assertEquals("Fairy", AbilityEffects.typeAfterAbility("pixilate", move("hypervoice")))
    assertEquals(1.2, AbilityEffects.powerMultiplier("pixilate", move("hypervoice"), species("sylveon")), 1e-12)
    assertEquals("Normal", AbilityEffects.typeAfterAbility("pixilate", move("weatherball"))) // NO_TYPE_CHANGE
    assertEquals("Water", AbilityEffects.typeAfterAbility("liquidvoice", move("hypervoice")))
    assertEquals("Psychic", AbilityEffects.typeAfterAbility(null, move("psychic"))) }
@Test fun statDoublersAndPowerCaps() { val az = species("azumarill")
    assertEquals(2.0, AbilityEffects.powerMultiplier("hugepower", move("playrough"), az), 0.0)
    assertEquals(1.0, AbilityEffects.powerMultiplier("hugepower", move("surf"), az), 0.0)
    assertEquals(1.5, AbilityEffects.powerMultiplier("technician", move("bulletseed"), az), 0.0)
    assertEquals(1.0, AbilityEffects.powerMultiplier("technician", move("seedbomb"), az), 0.0) }
@Test fun partnerImmunities() {
    assertTrue(AbilityEffects.partnerImmuneTo("levitate", "Ground")); assertTrue(AbilityEffects.partnerImmuneTo("waterabsorb", "Water"))
    assertTrue(AbilityEffects.partnerImmuneTo("stormdrain", "Water")); assertTrue(AbilityEffects.partnerImmuneTo("telepathy", "Fire"))
    assertFalse(AbilityEffects.partnerImmuneTo("levitate", "Water")); assertFalse(AbilityEffects.partnerImmuneTo(null, "Ground"))
    assertNotNull(AbilityEffects.partnerEffect("armortail")); assertNull(AbilityEffects.partnerEffect("levitate")) }
@Test fun everyIdAndNameIsInTheData() {
    assertEquals(emptySet<String>(), AbilityEffects.covered - data.abilitiesById.keys)
    AbilityEffects.covered.forEach { assertEquals(it, data.abilitiesById.getValue(it).name, AbilityEffects.names.getValue(it)) } }
```

Add `everyBoostAgreesWithTheCalc`, so the table and the calc can't drift. The attacker is `Battler(listOf("Normal"), Stats(200, 200, 150, 200, 150, 100))` and the defender `Battler(listOf("Normal"), Stats(200, 150, 150, 150, 150, 100))`; the user species for `powerMultiplier` is any Normal-type species (Porygon-Z). For every id in `covered` and every data move with category not Status and power > 0:
- `base = calcDamage(attacker, defender, move.copy(type = typeAfterAbility(a, move)), Field(doubles = false), data.typeChart)`;
- `got = calcDamage(attacker.copy(ability = a), defender, move, Field(doubles = false), data.typeChart)`;
- skip the pair when `base.rolls.max() < 40`, or when `base.effects.any { it.id == move.id }` (the calc changed the move's power by its own rule, e.g. Acrobatics);
- else `assertEquals("$a ${move.id}", AbilityEffects.powerMultiplier(a, move, user), got.rolls.max() / base.rolls.max().toDouble(), 0.04 * expected)`.

- [ ] **Step 2: Write `MoveKindsTest` (failing)**

```kotlin
@Test fun kindsComeFromDataAndShortLists() {
    assertEquals(setOf(MoveKind.TRICK_ROOM, MoveKind.SPEED_CONTROL), MoveKinds.of(move("trickroom")))
    assertEquals(setOf(MoveKind.TAILWIND, MoveKind.SPEED_CONTROL), MoveKinds.of(move("tailwind")))
    assertEquals(setOf(MoveKind.FAKE_OUT, MoveKind.PRIORITY), MoveKinds.of(move("fakeout")))
    assertEquals(setOf(MoveKind.PROTECT), MoveKinds.of(move("protect")))
    assertEquals(setOf(MoveKind.IMPRISON), MoveKinds.of(move("imprison")))
    assertEquals(setOf(MoveKind.REDIRECT), MoveKinds.of(move("followme")))
    assertEquals(setOf(MoveKind.SPEED_CONTROL, MoveKind.STAT_DROP), MoveKinds.of(move("icywind")))
    assertEquals(setOf(MoveKind.TERRAIN), MoveKinds.of(move("psychicterrain")))
    assertEquals(setOf(MoveKind.WEATHER), MoveKinds.of(move("raindance")))
    assertTrue(MoveKind.PRIORITY in MoveKinds.of(move("suckerpunch"))); assertTrue(MoveKind.PIVOT in MoveKinds.of(move("uturn")))
    assertEquals(emptySet<MoveKind>(), MoveKinds.of(move("dragonpulse"))) }
@Test fun roleMovesByFormat() {
    listOf("trickroom", "tailwind", "fakeout", "imprison").forEach { assertTrue(it, MoveKinds.isRoleMove(move(it), true)); assertTrue(it, MoveKinds.isRoleMove(move(it), false)) }
    listOf("followme", "ragepowder", "helpinghand", "protect", "detect").forEach { assertTrue(it, MoveKinds.isRoleMove(move(it), true)); assertFalse(it, MoveKinds.isRoleMove(move(it), false)) }
    listOf("dragonpulse", "icywind", "uturn").forEach { assertFalse(it, MoveKinds.isRoleMove(move(it), true)) } }
@Test fun everyListedIdIsInTheData() = assertEquals(emptySet<String>(), MoveKinds.listedIds - data.movesById.keys)
```

- [ ] **Step 3: Run both, expect compile failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.AbilityEffectsTest" --tests "app.pokihelp.core.domain.brain.MoveKindsTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t1" --console=plain`

- [ ] **Step 4: Implement both objects and the comment fix** (tables are `Map`s built once; `of` is a lookup plus the data-driven `PRIORITY` check). If `everyBoostAgreesWithTheCalc` fails for an entry, the table is wrong, not the calc: fix the table entry, or remove the ability from the table and name it in the commit body.

- [ ] **Step 5: Run Step 3 again, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 6: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/test/java/app/pokihelp/core/domain/brain
git commit -m "Brain: AbilityEffects and MoveKinds tables, checked against the calc"
```

---

### Task 2: Ability-aware, spread-aware scorer (items 1, 2, 3)

**Files:**
- Modify: `brain/BuildAdvisor.kt` (`TeamNeeds`, `propose`, `damageUtility`, `abilityValue`, `chooseNature`, `chooseSp`)
- Test: create `test/core/domain/brain/ScoringTest.kt`

**Interfaces:**
- Consumes: `AbilityEffects.*` (Task 1); `TARGET_ATTACK`, `DEF_AS_ATTACK` (`damage/SpecialMoves.kt`).
- Produces:
  - `fun TeamNeeds.immuneAlly(type: String): Member?`: the first other member the type chart gives 0, or whose ability `partnerImmuneTo` the type. `TeamNeeds` keeps `others`.
  - `internal fun terrainBoost(move: Move, terrain: Set<FieldKind>, userGrounded: Boolean): Pair<Double, Boolean>?`: (power factor, now hits both foes) or null. `expandingforce` with `PSYCHIC` and a grounded user gives `1.5 to true`; `risingvoltage` with `ELECTRIC` gives `2.0 to false`.
  - Constants with comments: `ALLY_HIT_FACTOR = 0.7`, `RECOIL_FACTOR = 0.85`, `FOUL_PLAY_TYPICAL_ATK = 100`. Plan 2 may retune; the tests below pin today's values.
- Unchanged signatures: `damageUtility(move, picks, form, ability, needs, slower, explain)`, `chooseNature(…)`, `chooseSp(…)`, `chooseAbility(…)`.

`damageUtility` after this task:
- `type = AbilityEffects.typeAfterAbility(ability, move)` drives STAB (`type in form.types`, factor 1.5), the gap and threat masks, the same-type check (also against `typeAfterAbility` of each earlier pick) and the reason text ("STAB Fairy").
- `power × AbilityEffects.powerMultiplier(ability, move, form)`. The old `adaptability -> 2.0` branch goes: the table's 4/3 gives the same result. A `boostLabel` adds its own reason line.
- Foul Play (`TARGET_ATTACK`): `stat` = mean base Atk of `threats` (or `FOUL_PLAY_TYPICAL_ATK`), with `fit = min(1.0, stat / max(atk, spa))`.
- Doubles spread:
  - `allAdjacentFoes` ×1.15, text ", hits both foes";
  - `allAdjacent` with `needs.immuneAlly(type) != null`: ×1.15, text ", hits both foes; <Name> is immune";
  - other `allAdjacent`: ×`ALLY_HIT_FACTOR`, text ", also hits your partner".
- `move.recoil` and ability not `rockhead`: ×`RECOIL_FACTOR`, reason "Recoil: hurts itself".
- `terrainBoost(move, needs.setters + (FIELD_SETTER_ABILITIES[ability]?.let(::setOf) ?: emptySet()), grounded)`: power × factor, spread if true. Reason "Your team's Psychic Terrain: ×1.5, hits both foes" or "Your team's Electric Terrain: double power".
- `propose` scores picks with `battleAbility(slot.copy(ability = firstAbility), form)`, so a Mega holder scores with the Mega's ability (Review Focus).
- `abilityValue`: the `POWER_BONUS` line becomes "boosted = moves with `powerMultiplier > 1.0`". With boosted > 0: value `min(10.0, 3.0 × boosted)`, text `"$name boosts $boosted of ${moveIds.size} moves"`; with none: `1.0` and the bare name. `partnerEffect` abilities score 6.0 in Doubles, 3.0 in Singles, with their text. `friendguard` keeps its own line.
- `chooseNature` and `chooseSp` count `phys` = Physical moves not in `TARGET_ATTACK`/`DEF_AS_ATTACK`, and `spec` = Special moves, in place of `attacks.size − phys`.

- [ ] **Step 1: Write `ScoringTest` (failing)**

Use the same `move(id)` and `species(id)` helpers as `AbilityEffectsTest`, plus `adv = BuildAdvisor(data, doubles = true, threats = emptyList())`, `singles = BuildAdvisor(data, false, emptyList())` and `fun needsWith(vararg s: TeamSlot) = adv.needs(s.map { memberFacts(data, it)!! })`. With no attacking teammate every type is a gap, so each value below is exact:

```kotlin
@Test fun megaLauncherBoostsPulseMovesInTheScore() { val claw = species("clawitzer"); val n = adv.needs(emptyList())
    val boosted = adv.damageUtility(move("waterpulse"), emptyList(), claw, "megalauncher", n, false)
    assertEquals(78.75, boosted.value, 1e-9) // 60 × 1.5 STAB × 1.5 = 135; × 0.45 = 60.75; + 18 for three gap types
    assertEquals(58.5, adv.damageUtility(move("waterpulse"), emptyList(), claw, null, n, false).value, 1e-9)
    assertTrue(boosted.reasons.any { it.text == "Mega Launcher ×1.5" })
    assertTrue(adv.damageUtility(move("surf"), emptyList(), claw, "megalauncher", n, false).value <
        adv.damageUtility(move("muddywater"), emptyList(), claw, "megalauncher", n, false).value) } // Surf hits the partner
@Test fun earthquakeLosesToRockSlideWithoutAnImmunePartner() { val gross = species("metagross")
    val plain = needsWith(mon("incineroar", "fakeout", "partingshot"))
    val eq = adv.damageUtility(move("earthquake"), emptyList(), gross, "clearbody", plain, false)
    val rs = adv.damageUtility(move("rockslide"), emptyList(), gross, "clearbody", plain, false)
    assertEquals(49.5, eq.value, 1e-9); assertEquals(52.93125, rs.value, 1e-9); assertTrue(eq.value < rs.value)
    assertTrue(eq.reasons.first().text.endsWith(", also hits your partner"))
    val flying = needsWith(mon("talonflame", "tailwind", "protect"))
    val eq2 = adv.damageUtility(move("earthquake"), emptyList(), gross, "clearbody", flying, false)
    assertEquals(69.75, eq2.value, 1e-9); assertTrue(eq2.reasons.first().text.endsWith("Talonflame is immune"))
    assertEquals(65.25, adv.damageUtility(move("earthquake"), emptyList(), species("garchomp"), "roughskin", plain, false).value, 1e-9) } // STAB still beats Rock Slide
@Test fun foulPlayUsesTheFoesAttackAndIsNotPhysical() { val giraf = species("farigiraf"); val n = adv.needs(emptyList())
    assertEquals(50.86, adv.damageUtility(move("foulplay"), emptyList(), giraf, "armortail", n, false).value, 0.01) // 95 × 100/110 × 0.45 + 12
    val atk = listOf(move("psychic"), move("foulplay"), move("doubleedge"))
    assertEquals(Nature.MODEST, adv.chooseNature(giraf, atk, atk, support = false, trMember = false, needs = n).first)
    val sp = adv.chooseSp(giraf, Nature.MODEST, atk, support = false, trMember = false, needs = n).first
    assertEquals(32, sp.spa); assertEquals(0, sp.atk) }
@Test fun recoilCostsAndRockHeadPays() { val giraf = species("farigiraf"); val n = adv.needs(emptyList())
    val de = move("doubleedge"); assertTrue(de.recoil)
    val clean = adv.damageUtility(de.copy(recoil = false), emptyList(), giraf, null, n, false).value
    assertEquals(clean * 0.85, adv.damageUtility(de, emptyList(), giraf, null, n, false).value, 1e-9)
    assertEquals(clean, adv.damageUtility(de, emptyList(), giraf, "rockhead", n, false).value, 1e-9) }
@Test fun terrainMovesNeedTheTerrain() {
    assertEquals(1.5 to true, terrainBoost(move("expandingforce"), setOf(FieldKind.PSYCHIC), userGrounded = true))
    assertNull(terrainBoost(move("expandingforce"), setOf(FieldKind.PSYCHIC), userGrounded = false))
    assertEquals(2.0 to false, terrainBoost(move("risingvoltage"), setOf(FieldKind.ELECTRIC), userGrounded = true))
    assertNull(terrainBoost(move("risingvoltage"), emptySet(), true))
    val giraf = species("farigiraf"); val with = needsWith(mon("indeedeef", "psychicterrain", "followme", ability = "psychicsurge"))
    val ef = adv.damageUtility(move("expandingforce"), emptyList(), giraf, null, with, false)
    assertTrue(ef.value > adv.damageUtility(move("expandingforce"), emptyList(), giraf, null, adv.needs(emptyList()), false).value)
    assertTrue(ef.reasons.any { "Psychic Terrain" in it.text }) }
@Test fun ateMovesTakeTheirNewTypeAndStab() {
    val hv = singles.damageUtility(move("hypervoice"), emptyList(), species("sylveon"), "pixilate", singles.needs(emptyList()), false)
    assertEquals(90.9, hv.value, 1e-9) // 90 × 1.2 × 1.5 STAB Fairy = 162; × 0.45 = 72.9; + 18
    assertTrue(hv.reasons.first().text.startsWith("STAB Fairy")) }
@Test fun adaptabilityStillDoublesStab() =
    assertEquals(81.0, singles.damageUtility(move("hypervoice"), emptyList(), species("porygonz"), "adaptability", singles.needs(emptyList()), false).value, 1e-9)
@Test fun theAbilityIsRescoredByWhatItBoosts() { val claw = species("clawitzer")
    val (_, why) = adv.chooseAbility(claw, claw, setOf("waterpulse", "darkpulse", "dragonpulse", "aurasphere"), adv.needs(emptyList()), mon("clawitzer"))
    assertEquals("Mega Launcher boosts 4 of 4 moves", why.single().text) }
@Test fun megaHolderScoresWithTheMegaAbility() { val b = brain()
    val mega = mon("blastoise", "waterpulse", "icebeam", item = "blastoisinite"); val n = b.builds.needs(emptyList())
    assertEquals(20.25, b.builds.valueOnSlot(mega, move("waterpulse"), n) - b.builds.valueOnSlot(mega.copy(item = null), move("waterpulse"), n), 1e-9) // 0.45 × (135 − 90)
    b.buildFor(six(mega), 0).moves.filter { move(it.moveId).has("pulse") }.forEach { m -> assertTrue(m.moveId, m.reasons.any { it.text == "Mega Launcher ×1.5" }) } }
```

- [ ] **Step 2: Run, expect FAIL**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.ScoringTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t2" --console=plain`

- [ ] **Step 3: Implement the scorer changes above in `BuildAdvisor.kt`.** `Checklist.bestMove` and `WeaknessAdvisor`'s fix moves already call `damageUtility` with the member's battle ability, so item 1 reaches them with no edit there.

- [ ] **Step 4: Run Step 2, then `AdvisorTest`, `TeamBrainTest`, `BrainPropertyTest`, `TeamScorerTest`; expect PASS; then the whole suite and `assembleDebug`.** A failing assertion that pinned an old pick (for example a spread-move or Foul Play choice) is changed on purpose to the new value and named in the commit body. The guards listed in Global Constraints must pass unchanged.

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/test/java/app/pokihelp/core/domain/brain
git commit -m "Brain: ability boosts, partner-hitting spread moves, Foul Play, recoil and terrain in move scores"
```

---

### Task 3: Role moves kept, Keep locks, Trick Room setter, final-set nature (items 4, 5 leftover SP)

**Files:**
- Modify: `brain/BuildAdvisor.kt` (`replaceIndices`, new `swapGain`, `roleClash` and `completeBuild`, `pickMoves`/`utility`/`statusValue` Trick Room value, `chooseSp` leftover, `adviseBuild`), `brain/BrainApi.kt` (`TeamBrain.buildFor`), `brain/DefaultTeamBrain.kt` (`buildFor`), `brain/StubTeamBrain.kt` (`buildFor` signature), `brain/ItemAdvisor.kt` (`trMember`), `brain/Checklist.kt` (`addMove` nullable), `brain/WeaknessAdvisor.kt` (drop a fix with no place), `brainui/EditorBrainLogic.kt` (`useAll` replaces `movesWith`), `brainui/SlotTipsCard.kt` ("Use all")
- Test: create `test/core/domain/brain/SetAdviceTest.kt`; modify `test/feature/teams/brainui/EditorBrainLogicTest.kt` (the `movesWith` assertion goes with `movesWith`; named in the commit body)

**Interfaces:**
- Consumes: `MoveKinds.isRoleMove` (Task 1); Task 2's scorer.
- Produces:
  - `fun TeamBrain.buildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int> = emptySet()): BuildAdvice` (the default lives on the interface; the `DefaultTeamBrain` and `StubTeamBrain` overrides take `keep: Set<Int>` without one; the stub ignores it); `DefaultTeamBrain.adviseBuild(slots, index, keep: Set<Int> = emptySet())`.
  - `fun BuildAdvisor.replaceIndices(slot: TeamSlot, incoming: List<String>, keep: Set<String>, needs: TeamNeeds, locked: Set<Int> = emptySet()): Map<String, Int>`: places in `locked` and protected role moves are never offered.
  - `fun BuildAdvisor.roleClash(move: Move, needs: TeamNeeds): String?` = `"clashes with your Trick Room"` for `tailwind` when `needs.trSetter`, else null. A role move with a null clash is protected.
  - `fun BuildAdvisor.swapGain(slot: TeamSlot, incoming: Move, place: Int, needs: TeamNeeds): Double` = `utility(incoming, ctx) − utility(old, ctx)`, where `ctx` = the slot's other moves as `Pick(move, 0.0, emptyList())`.
  - `const val SWAP_MIN_GAIN = 10.0` (comment: blocks sideways swaps like Ice Beam for Dragon Pulse on Clawitzer, +3.1; plan 2 owns the value).
  - `fun BuildAdvisor.completeBuild(slot: TeamSlot, moves: List<Move>, needs: TeamNeeds): Proposal`: ability, nature and SP for exactly these moves. `propose` = `pickMoves` + `completeBuild`.
  - `fun useAll(current: List<String?>, changes: List<MoveSuggestion>, keep: Set<Int> = emptySet()): List<String?>` in `EditorBrainLogic.kt`.
- `BuildAdvice` shape unchanged: `moves` is still the proposal in pick order; `changes` now holds only accepted swaps; `ability`, `nature`, `sp` and their reasons are for the final set.

Rules:
- **Trick Room.** `pickMoves(…, current: Set<String> = emptySet())`. When `"trickroom" in current`, Trick Room is worth 66 in Doubles and 45 in Singles, reason "Its own Trick Room: keep it". `trMember = (needs.trSetter || "trickroom" in final move ids) && base Speed ≤ SLOW_BASE_SPEED`. A slow teammate without a setter no longer makes anyone a Trick Room member. `ItemAdvisor`: `trMember = m.slow && (needs.trSetter || Role.TRICK_ROOM in m.roles)`.
- **Leftover SP.** In `chooseSp`, a bulk stat that gets fewer than `maxSpPerStat` points from the final fill is left out of the bulk reason. It gets its own reason, `"$n left over (${label(stat)})"` (key `sp:left`, `Tone.INFO`).
- **Swaps in `adviseBuild`** (the order matters):

```
work = slot.moves.toMutableList(); changes = []
for pick in proposal.picks (pick order), pick.move.id not in work:
    place = replaceIndices(slot.copy(moves = work), [id], keep = proposal ids, needs, locked = keep)[id] ?: continue
    old = work[place]?.let(data.movesById::get)
    if old != null:
        if swapGain(slot.copy(moves = work), pick.move, place, needs) < SWAP_MIN_GAIN: continue
        lead = roleClash(old, needs)?.let { Reason("move:$id", "Replaces ${old.name}: $it", 0.0, Tone.GOOD) }
    work[place] = id; changes += MoveSuggestion(id, pick.value, listOfNotNull(lead) + pick.reasons, place)
final = completeBuild(slot.copy(moves = work), work moves, needs)
```

- **Teach fixes.** `Checklist.addMove` returns `Fix.AddMove?`. It is null when `replaceIndices` finds no place; callers `mapNotNull`. `WeaknessAdvisor` drops a move fix whose `where[mv.id]` is null and whose slot has no free place.
- **Items and sources.** `items` = `itemsFor(slots with [index] = the final slot)`, not the raw proposal, so the Scarf line never claims "outspeeds" for a Trick Room setter whose Trick Room was kept. Keep Task 4's `sources` field as it is.
- **"Use all".** `SlotTipsCard` calls `useAll(now.moves, tips.moves)`; plan 2 adds `keep = slot.keep`. The spoken text becomes `"Use all ${tips.moves.size} suggested moves"`. `useAll` handles changes in order:
  - a change for a move already on the slot is skipped;
  - a change whose `replaceIndex` already took another change in this run is skipped;
  - a change whose `replaceIndex` is in `keep` goes to the first empty place not in `keep`, else it is skipped;
  - otherwise the change goes to its `replaceIndex`.

- [ ] **Step 1: Write `SetAdviceTest` (failing)**

```kotlin
private val pulses = mon("clawitzer", "dragonpulse", "darkpulse", "waterpulse", "aurasphere", ability = "megalauncher")
private fun allText(a: BuildAdvice) = (a.natureReasons + a.spReasons + a.abilityReasons + a.moves.flatMap { it.reasons } + a.items.suggested.flatMap { it.reasons }).map { it.text }

@Test fun clawitzerWithMegaLauncherKeepsItsPulseMoves() {
    for (doubles in listOf(true, false)) for (withMeta in listOf(true, false)) for (team in listOf(six(pulses), six(pulses, mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate")))) {
        val a = brain(doubles, withMeta = withMeta).buildFor(team, 0)
        assertEquals("doubles=$doubles meta=$withMeta", emptyList<MoveSuggestion>(), a.changes)
        assertTrue(a.abilityReasons.any { it.text.startsWith("Mega Launcher boosts") }) } }
@Test fun farigirafKeepsTrickRoomAndImprison() {
    val giraf = mon("farigiraf", "trickroom", "imprison", "protect", "expandingforce", ability = "armortail")
    for (doubles in listOf(true, false)) { val a = brain(doubles).buildFor(six(giraf), 0)
        assertTrue(a.changes.none { it.replaceIndex == 0 || it.replaceIndex == 1 })
        val final = useAll(giraf.moves, a.changes); assertTrue("trickroom" in final && "imprison" in final)
        assertEquals("doubles=$doubles", Stat.SPE, a.nature.minus)   // Relaxed, Sassy, Brave or Quiet: bulky or slow, never +Speed
        assertNotEquals(Stat.SPE, a.nature.plus)
        assertEquals(0, a.sp.spe)
        assertTrue(allText(a).none { "outspeed" in it.lowercase() }) }
    assertTrue(brain(true).buildFor(six(giraf), 0).changes.none { it.replaceIndex == 2 }) } // Protect is a role move in Doubles
@Test fun noTrickRoomSpeedAdviceWithoutASetter() {
    val a = brain().buildFor(six(pulses, mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate"),
        mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", ability = "defiant")), 0)
    assertTrue((a.natureReasons + a.spReasons).none { "Trick Room" in it.text })
    assertNotEquals(Stat.SPE, a.nature.minus) }
@Test fun keptPlacesAreNeverChanged() { val b = brain(); val slot = mon("garchomp", "dragontail")
    assertTrue("control: Dragon Tail goes without a lock", b.buildFor(six(slot), 0).changes.any { it.replaceIndex == 0 })
    val locked = b.buildFor(six(slot), 0, keep = setOf(0)); assertTrue(locked.changes.all { it.replaceIndex in 1..3 })
    assertEquals(emptyList<MoveSuggestion>(), b.buildFor(six(pulses), 0, keep = setOf(0, 1, 2, 3)).changes) }
@Test fun tailwindGoesOnlyWithItsReason() {
    val a = brain().buildFor(six(mon("talonflame", "bravebird", "tailwind", "protect", "willowisp"), mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect")), 0)
    val c = a.changes.single { it.replaceIndex == 1 }
    assertEquals("Replaces Tailwind: clashes with your Trick Room", c.reasons.first().text) }
@Test fun leftoverSpIsCalledLeftover() {
    val a = brain().buildFor(six(mon("farigiraf", "trickroom", "imprison", "protect", "expandingforce", ability = "armortail")), 0)
    assertTrue(a.spReasons.any { it.text == "2 left over (Sp. Def)" }); assertTrue(a.spReasons.none { "Sp. Def 2 SP" in it.text }) }
@Test fun teachFixesSkipASlotWithNoFreePlace() {
    val giraf = mon("farigiraf", "trickroom", "imprison", "helpinghand", "protect", ability = "armortail")
    brain().checklist(six(giraf, mon("garchomp", "earthquake"))).flatMap { it.fixes }.filterIsInstance<Fix.AddMove>()
        .forEach { assertNotEquals("no Teach fix for a slot whose every place is a role move", 0, it.slot) } }
```

Add to `EditorBrainLogicTest`:

```kotlin
@Test fun lockedMoveIsNeverChangedByUseAll() {
    val cur = listOf("trickroom", "imprison", "protect", "expandingforce")
    val ch = listOf(MoveSuggestion("psychic", 70.0, emptyList(), 3), MoveSuggestion("helpinghand", 40.0, emptyList(), 0))
    assertEquals(listOf("trickroom", "imprison", "protect", "psychic"), useAll(cur, ch, keep = setOf(0)))
    assertEquals(listOf("helpinghand", "imprison", "protect", "psychic"), useAll(cur, ch))
    assertEquals(cur, useAll(cur, ch, keep = setOf(0, 1, 2, 3))) }
@Test fun useAllNeverDuplicatesAMove() {
    assertEquals(listOf("psychic", "psychic", null, null), useAll(listOf("psychic", "psychic", null, null), listOf(MoveSuggestion("psychic", 1.0, emptyList(), 2))))
    assertEquals(listOf("a", "b", null, null), useAll(listOf("a", null, null, null), listOf(MoveSuggestion("b", 1.0, emptyList(), 1), MoveSuggestion("c", 1.0, emptyList(), 1)))) }
```

The first `useAllNeverDuplicatesAMove` line pins today's duplicates as they are (the editor allows them; plan 3 blocks new ones). The second gives one change per place: "c" was aimed at the place "b" already took, so it is skipped.

- [ ] **Step 2: Run, expect FAIL**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.SetAdviceTest" --tests "app.pokihelp.feature.teams.brainui.EditorBrainLogicTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t3" --console=plain`

- [ ] **Step 3: Implement the rules above.** The `keptPlacesAreNeverChanged` control must hold: on its own, Dragon Tail (priority −6, so −30 awkward) loses its place. Check `AdvisorTest.buildForGivesChangesWithReplaceIndices`. If only its `assertEquals(a.moves.filter { it.moveId !in slot.moves }, a.changes)` line fails because of `SWAP_MIN_GAIN`, change that line on purpose:
  - every change is a move not on the slot;
  - every move not on the slot that is missing from `changes` would have gained less than `SWAP_MIN_GAIN`.

  Name it in the commit body.

- [ ] **Step 4: Run Step 2, then `AdvisorTest`, `BrainPropertyTest`, `TeamBrainTest`, `StubTeamBrainTest`, `EditorBrainViewModelTest`; expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/main/java/app/pokihelp/feature/teams/brainui app/src/test/java/app/pokihelp
git commit -m "Brain: keep role moves and locked places, swap only for a clear gain, Trick Room advice needs a setter"
```

---

### Task 4: Format-aware threats and honest labels (items 15, 5)

**Files:**
- Modify: `meta/MetaTeamsSource.kt` (`BrainThreats`, `brainThreats`, `tournamentRange`, the shared team-picking helper), `meta/MetaRepository.kt` (`brainThreats` flow), `brain/BrainApi.kt` (`BrainContext.threats`, `threatSource()`, `BuildAdvice.sources`, `ThreatUse.from`), `brain/BrainHub.kt`, `app/src/main/java/app/pokihelp/AppContainer.kt` (wiring), `brain/DefaultTeamBrain.kt` (`allThreats`, `threatSource`, `highlights` text), `brain/BuildAdvisor.kt` (`threatTag` in the 4 label strings at today's lines 166, 293, 308, 337; `sources` in `adviseBuild`), `brain/ItemAdvisor.kt` (lines 59, 70), `brain/Checklist.kt` (line 187), `brain/WeaknessAdvisor.kt` (`from`), `brainui/SlotTipsCard.kt` (Guess line and footer), `brainui/EditorBrainLogic.kt` (two overloads), `brainui/EditorBrainOverview.kt` (`GradeCard(threats)`), `feature/teams/page/SummaryPart.kt`, `feature/teams/page/SummaryTab.kt`, `feature/teams/weakness/WeaknessScreen.kt` (lines 139, 212)
- Test: `test/core/data/meta/MetaTeamsSourceTest.kt` (add tests only), `test/core/domain/brain/BrainHubTest.kt` (add tests only), `test/core/domain/brain/TeamBrainTest.kt` (add tests only), `test/feature/teams/brainui/EditorBrainLogicTest.kt` (add tests only)

**Interfaces:**
- Produces:
  - `data class BrainThreats(val slots: List<TeamSlot>, val short: String, val line: String, val isSample: Boolean, val fromTeams: Boolean = false, val liveUpdated: String? = null)` in `MetaTeamsSource.kt`. `short` goes inside reasons ("Limitless top 8"); `line` goes in footers, with dates; `liveUpdated` is "2026-12-22" for Battle Data.
  - `fun brainThreats(doubles: Boolean, best: BestUsage, file: TournamentFile?, sample: MetaSample?, data: GameData): BrainThreats`; `fun tournamentRange(dates: List<String>): String`; `const val BRAIN_THREATS = 12`.
  - `fun MetaRepository.brainThreats(data: GameData, doubles: Boolean, samples: SampleRepository): Flow<BrainThreats>`: combines `usage`, `liveChanges` and `tournaments`, maps through `brainThreats(doubles, bestUsage(doubles, data, BRAIN_THREATS), …)`, then `distinctUntilChanged()` and `flowOn(Dispatchers.Default)`. Never a request.
  - `BrainContext(data, doubles, owned, metaTeams, val threats: BrainThreats? = null)` (5th parameter); `fun BrainContext.threatSource(): BrainThreats` = `threats ?: BrainThreats(metaThreats(metaTeams), "Sample", "Sample teams, not real usage", isSample = true, fromTeams = true)`.
  - `BrainHub(owned, format, metaTeams, threats: (GameData, Boolean) -> Flow<BrainThreats?> = { _, _ -> flowOf(null) })`. `brains(data)` does `flatMapLatest` on the format into `threats(data, doubles).catch { emit(null) }`.
  - `BuildAdvisor(data, doubles, threats, threatTag: String = "Sample")` and `ItemAdvisor(…, threatTag: String = "Sample")` (last parameter); the brain passes `threatSource().short`.
  - `BuildAdvice(…, val sources: List<String> = emptyList())` (last field) = `listOf("Threats: ${t.line}")`.
  - `ThreatUse(threat, metaTeamName, moveId, hits, val from: String = metaTeamName)`.
  - `fun gradedAgainst(t: BrainThreats): String` = `"Graded against ${t.line}."`; `fun brainThreatsLabel(t: BrainThreats): String` = `"Threats, ${t.short}"`. The existing `(Boolean, Int)` and `(Boolean)` versions stay for the null case.
  - `SummaryPart(…, val threats: BrainThreats? = null)` (last field) = `input.brain?.context?.threatSource()`; `GradeCard(…, threats: BrainThreats? = null)`.

`brainThreats` rules (slots are `threatSets(format, data, BRAIN_THREATS).map { it.slot }`, or `metaThreats(teams)`, filtered to species in `data`):

| Case | slots | short | line |
|---|---|---|---|
| `best.live` (either format) | `best.format` top sets | `Battle Data top 12` | `Battle Data · Doubles · updated 22 Dec 2026` (or `Singles`), `liveUpdated = best.updated` |
| Singles, `best.format != null`, label not Sample | top sets | `Smogon top 12` | `Smogon · Reg M-C · Nov 2026` (`label · regulation · monthText(month)`) |
| Singles, label Sample | top sets | `Sample` | `Sample usage, not real`, `isSample` |
| Singles, `best.format == null` | empty | `No Singles usage` | `No Singles usage data yet` |
| Doubles, tournament file usable (`brainMetaTeams` not sample) | `metaThreats(teams)`, `fromTeams` | `Limitless top 8` | `Limitless top 8, ${tournamentRange(dates of the events whose teams were picked)}` |
| Doubles, otherwise | `metaThreats(sample.teams)`, `fromTeams` | `Sample` | `Sample teams, not real usage`, `isSample` |

`tournamentRange`: `["2026-12-02","2026-12-21"]` → `2–21 Dec`; `["2026-11-28","2026-12-21"]` → `28 Nov–21 Dec`; `["2026-12-21"]` → `21 Dec`; `["2026-12-28","2027-01-03"]` → `28 Dec 2026–3 Jan 2027` (en dash, min to max).

Label strings:
- `BuildAdvisor`: "Hits A and B ($threatTag) super-effectively"; "most threats ($threatTag) hit physically"; "…outspeeds A and B ($threatTag), which Modest can't"; "Already outspeeds every threat ($threatTag): SP go to bulk".
- `ItemAdvisor`: "…, outspeeds A and B ($threatTag)."; "+20% on super-effective hits: $se threats ($threatTag)".
- `Checklist`: "Every threat ($short) has 2 or more answers".
- `highlights`: "Beats $wins of ${threats.size} threats ($short)".
- `WeaknessAdvisor` `from`: with `fromTeams` and a team found, `"$team sample team"` when `isSample`, else the team name; otherwise `short`. `WeaknessScreen` shows `use.from`, and line 139 reads "No threat carries a $type move."

UI:
- `SlotTipsCard`'s body starts with a row: `GuessTag()` and the caption "Tips are the app's reading of this team."
- It ends with the footer: a caption `advice.sources` line. When `liveUpdated != null`, the footer is "Threats: Battle Data top 12" plus `DataSourceLine(sourceLabel(live = true, updated = dateText(liveUpdated)), null, null, url = BATTLE_DATA_SITE)`, so the verbatim credit link shows.
- `GradeCard` with non-null `threats`: the Sample tag only when `threats.isSample` (and the threats part counts), the line `gradedAgainst(threats)`, and the parts list name `brainThreatsLabel(threats)`.

- [ ] **Step 1: Write the failing tests**

`MetaTeamsSourceTest` (fixtures from `MetaFixtures`; `sampleVgc = MetaSample("Sample", "Reg M-D", listOf(MetaTeam("Sun", listOf(TeamSlot("incineroar")))))`):

```kotlin
@Test fun singlesThreatsNeverComeFromVgcTeams() { val data = RealData.data
    val vgc = tournamentFile(tournaments = listOf(tournament("big", 128, teams = listOf(team(1, "incineroar", "rillaboom")))))
    val s = brainThreats(false, BestUsage(format(mon("garchomp", 1, 0.3), mon("gholdengo", 2, 0.2)), "Smogon"), vgc, sampleVgc, data)
    assertEquals(listOf("garchomp", "gholdengo"), s.slots.map { it.speciesId })
    assertEquals("Smogon top 12", s.short); assertEquals("Smogon · Reg M-D · Nov 2026", s.line); assertFalse(s.isSample)
    val none = brainThreats(false, BestUsage(null, null), vgc, sampleVgc, data)
    assertEquals(emptyList<TeamSlot>(), none.slots); assertEquals("No Singles usage", none.short)
    for (t in listOf(s, none)) assertTrue(t.slots.none { it.speciesId in setOf("incineroar", "rillaboom") }) }
@Test fun doublesThreatsAreLiveElseTournamentElseSample() { val data = RealData.data
    val live = brainThreats(true, BestUsage(format(mon("garchomp", 1, 0.0)), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE), null, sampleVgc, data)
    assertEquals("Battle Data top 12", live.short); assertEquals("Battle Data · Doubles · updated 22 Dec 2026", live.line); assertEquals("2026-12-22", live.liveUpdated)
    val tour = brainThreats(true, BestUsage(null, "Smogon"), tournamentFile(tournaments = listOf(
        tournament("a", 64, "2026-12-02", listOf(team(1, "incineroar"))), tournament("b", 32, "2026-12-21", listOf(team(1, "rillaboom"))))), sampleVgc, data)
    assertEquals("Limitless top 8", tour.short); assertEquals("Limitless top 8, 2–21 Dec", tour.line); assertTrue(tour.fromTeams)
    val sample = brainThreats(true, BestUsage(null, "Smogon"), null, sampleVgc, data)
    assertEquals("Sample", sample.short); assertTrue(sample.isSample) }
@Test fun tournamentRangeText() {
    assertEquals("2–21 Dec", tournamentRange(listOf("2026-12-21", "2026-12-02"))); assertEquals("28 Nov–21 Dec", tournamentRange(listOf("2026-11-28", "2026-12-21")))
    assertEquals("21 Dec", tournamentRange(listOf("2026-12-21"))); assertEquals("28 Dec 2026–3 Jan 2027", tournamentRange(listOf("2026-12-28", "2027-01-03"))) }
@Test fun brainThreatCountMatchesTheBrain() = assertEquals(app.pokihelp.core.domain.brain.SCORED_THREATS, BRAIN_THREATS)
```

`BrainHubTest`:
- `threatsFollowTheFormat`: the lambda returns `flowOf(BrainThreats(emptyList(), "T-$doubles", "", false))`; with `flowOf(BattleFormat.SINGLES)`, `context.threats!!.short == "T-false"`.
- `aNewThreatSourceGivesANewBrain`: a `MutableStateFlow` of `BrainThreats` changing `short` from `"Limitless top 8"` to `"Battle Data top 12"` gives two brains, the second carrying the new `short` (same `async`/`take(2)` pattern as `aNewMetaTeamsListGivesANewBrain`).

`TeamBrainTest`:

```kotlin
@Test fun brainThreatsAndLabelsComeFromTheContext() {
    val t = BrainThreats(listOf(mon("garchomp", "earthquake", "dragonclaw")), "Smogon top 12", "Smogon · Reg M-D · Nov 2026", false)
    val b = DefaultTeamBrain(BrainContext(data, false, emptyList(), BrainFixtures.meta, threats = t))
    assertEquals(listOf("garchomp"), b.threats.map { it.id })
    val a = b.buildFor(six(mon("weavile", "iceshard")), 0)
    assertEquals(listOf("Threats: Smogon · Reg M-D · Nov 2026"), a.sources)
    assertTrue((a.moves.flatMap { it.reasons } + a.natureReasons + a.spReasons).none { "(Sample)" in it.text || "sample threat" in it.text }) }
@Test fun noHardCodedSampleInBrainText() { fun src(f: String) = File("src/main/java/app/pokihelp/core/domain/brain/$f").readText()
    for (f in listOf("BuildAdvisor.kt", "ItemAdvisor.kt", "Checklist.kt", "DefaultTeamBrain.kt")) { assertFalse(f, "(Sample)" in src(f)); assertFalse(f, "sample threat" in src(f)) } }
```

`EditorBrainLogicTest`:

```kotlin
@Test fun gradeLinesNameTheThreatSource() {
    assertEquals("Graded against Limitless top 8, 2–21 Dec.", gradedAgainst(BrainThreats(emptyList(), "Limitless top 8", "Limitless top 8, 2–21 Dec", false)))
    assertEquals("Threats, Smogon top 12", brainThreatsLabel(BrainThreats(emptyList(), "Smogon top 12", "Smogon · Reg M-D · Nov 2026", false))) }
```

- [ ] **Step 2: Run, expect compile failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.data.meta.MetaTeamsSourceTest" --tests "app.pokihelp.core.domain.brain.BrainHubTest" --tests "app.pokihelp.core.domain.brain.TeamBrainTest" --tests "app.pokihelp.feature.teams.brainui.EditorBrainLogicTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t4" --console=plain`

- [ ] **Step 3: Implement.** `brainMetaTeams` keeps its signature and output (its tests are guards). Both it and `brainThreats` read one private picker returning the picked `(Tournament, TourTeam)` pairs. AppContainer: `BrainHub(collection.state, preferences.format, meta.brainMetaTeams(samples)) { data, doubles -> meta.brainThreats(data, doubles, samples) }`.

- [ ] **Step 4: Run Step 2 plus `LiveThreatsTest`, `LiveEverywhereTest`, `StubTeamBrainTest`, `TeamPageLogicTest` (all unchanged), expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp app/src/test/java/app/pokihelp
git commit -m "Brain: format-aware threats with their real source, no hard-coded Sample, tips footer and Guess line"
```

---

### Task 5: Abilities in duels, measured (item 16)

**Files:**
- Modify: `brain/MemberFacts.kt` (`attacker` and `defender` get `ability = ability`; update the comment that says abilities are not modelled)
- Create, never commit: `test/core/domain/brain/DuelTimingProbe.kt`
- Test: `test/core/domain/brain/AdvisorTest.kt` (add `duelsCountAbilities` only)

**Interfaces:**
- Produces: `Member.attacker.ability == Member.ability`, and the same for `defender`; `attackerIntimidated` keeps its Intimidate boosts.

- [ ] **Step 1: Write the probe (scratch only)**

```kotlin
class DuelTimingProbe { @Test fun measure() {
    val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
    fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }
    val half = BrainFixtures.sun.take(4) + List(2) { TeamSlot() }
    fun run() { val b = BrainFixtures.fresh(); b.score(BrainFixtures.sun); b.checklist(BrainFixtures.sun); b.buildFor(BrainFixtures.sun, 2); b.fillGaps(half); b.weakness(BrainFixtures.sun, "Ground") }
    run(); run() // JIT warm-up; a fresh brain each time, so every duel is worked out again
    val t = (1..5).map { ms(::run) }.sorted()[2] // median of 5
    File("build/brain-timing.txt").appendText("${System.currentTimeMillis()} $t\n") } }
```

- [ ] **Step 2: Measure before:** `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.DuelTimingProbe" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t5" --console=plain` on the unchanged branch. Read the last line of `app/build/brain-timing.txt` and write it down as `before`.

- [ ] **Step 3: Write `duelsCountAbilities` (failing)**

```kotlin
@Test fun duelsCountAbilities() {
    val chomp = memberFacts(data, mon("garchomp", "earthquake", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))!!
    val rotom = memberFacts(data, mon("rotomwash", "hydropump"))!! // Levitate
    assertNull(bestDuelHit(data, chomp, rotom, doubles = false))
    assertEquals("levitate", rotom.defender.ability)
    assertEquals("megalauncher", memberFacts(data, mon("clawitzer", "waterpulse"))!!.attacker.ability) }
```

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.AdvisorTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t5" --console=plain`. Expected: FAIL on `assertNull`.

- [ ] **Step 4: Pass the ability into both battlers**

- [ ] **Step 5: Measure after** (Step 2 command) and apply the 20% rule:
  - If `after ≤ 1.2 × before`, go on.
  - Otherwise limit it: pass the ability only when it is in the calc's `MODELLED_ABILITIES` (`damage/MoveConditions.kt`), else null. Measure again.
  - If still over 1.2×, stop. Report BLOCKED with both numbers; don't merge.

- [ ] **Step 6: Run `AdvisorTest` (with `duelAgreesWithTheCounterFinder` unchanged), `TeamScorerTest`, `TeamBrainTest`, `BrainPropertyTest`; then the whole suite and `assembleDebug`.** A brain test that pinned a duel outcome which now changes because an ability counts is updated on purpose. Name the test and the ability in the commit body. Delete `DuelTimingProbe.kt`.

- [ ] **Step 7: Commit** (the body states `Brain time on a full team: before <b> ms, after <a> ms (<+x>%)`, and the limit if applied)

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain/MemberFacts.kt app/src/test/java/app/pokihelp/core/domain/brain/AdvisorTest.kt
git commit -m "Brain: duels count abilities (Levitate, Mega Launcher and the rest)"
```

---

### Task 6: Trick Room in duels (item 17)

**Files:**
- Modify: `brain/Duel.kt` (`DuelResult.trMatchup`, `trValue`), `brain/MemberFacts.kt` (`cellsTr`, `cellsIn`), `brain/DefaultTeamBrain.kt` (`member` fills both arrays from one duel; `soloValue` and `highlights` read `cellsIn`), `brain/TeamScorer.kt` (`threatPart`), `brain/Checklist.kt` (`threats`)
- Test: `test/core/domain/brain/AdvisorTest.kt`, `test/core/domain/brain/TeamScorerTest.kt` (add tests only)

**Interfaces:**
- Produces:
  - `DuelResult(mine, theirs, order, matchup, val trMatchup: Matchup = matchup)` with `val trValue: Double get() = cellValue(trMatchup)`. `duel()` computes `trMatchup` from the same two hits: priority first, then `orderOf(a.speed, b.speed, reversed = true)`.
  - `Member.cellsTr: DoubleArray` (`internal set`, like `cells`); `fun Member.cellsIn(trickRoom: Boolean): DoubleArray = if (trickRoom && slow) cellsTr else cells`.
  - The team sets Trick Room when `ms.any { Role.TRICK_ROOM in it.roles }`. The scorer and checklist sum `cellsIn(thatFlag)`; `soloValue`/`highlights` use `Role.TRICK_ROOM in m.roles`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// AdvisorTest
@Test fun trickRoomReversesSpeedForTheSlowerMirror() {
    val slow = memberFacts(data, mon("hatterene", "dazzlinggleam"))!!
    val fast = memberFacts(data, mon("hatterene", "dazzlinggleam", sp = Stats(0, 0, 0, 0, 0, 32)))!!
    val r = duel(data, slow, fast, doubles = false)
    assertNotNull(r.mine?.uses); assertEquals(r.mine?.uses, r.theirs?.uses)
    assertEquals(Matchup.LOSES, r.matchup); assertEquals(Matchup.WINS, r.trMatchup) }
// TeamScorerTest
@Test fun trickRoomTeamsReadReversedCellsForSlowMembers() { val b = brain()
    val setter = b.member(mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect"))!!
    val torkoal = b.member(mon("torkoal", "eruption", "heatwave", ability = "drought"))!!
    val chomp = b.member(mon("garchomp", "earthquake"))!!
    assertSame(torkoal.cellsTr, torkoal.cellsIn(true)); assertSame(torkoal.cells, torkoal.cellsIn(false)); assertSame(chomp.cells, chomp.cellsIn(true))
    val ms = listOf(setter, torkoal, chomp)
    val part = b.scorer.score(ms).parts.first { it.part == Part.THREATS }
    val expected = part.max * b.threats.indices.sumOf { k -> answerLevel(ms.sumOf { it.cellsIn(true)[k] }) } / b.threats.size
    assertEquals(expected, part.points, 1e-9) }
```

- [ ] **Step 2: Run, expect compile failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.domain.brain.AdvisorTest" --tests "app.pokihelp.core.domain.brain.TeamScorerTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p1t6" --console=plain`

- [ ] **Step 3: Implement** (one `bestDuelHit` pair per threat, as today; only the order is worked out twice).

- [ ] **Step 4: Run Step 2, then `BrainPropertyTest.performanceTargets` (unchanged), `TeamBrainTest`, `Checklist`-covering tests; then the whole suite and `assembleDebug`.** A test that pinned a threat-part total for a team with a Trick Room setter and a slow member changes on purpose; name it in the commit body.

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/domain/brain app/src/test/java/app/pokihelp/core/domain/brain
git commit -m "Brain: slow members on a Trick Room team win their speed races in reverse"
```

---

### Task 7: Full gate

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit).

- [ ] **Step 1: Record the lint baseline on `redesign` before Task 1's merge** (`lintDebug` warning and hint counts). Then, after all merges, run `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`. Expected: every test passes; the debug APK builds; lint shows 0 errors and no new warnings against the baseline (a new warning is fixed, not suppressed).
- [ ] **Step 2: Check the guards:** `git diff <redesign before Task 1> -- app/src/test` shows the guards in Global Constraints unchanged, apart from added tests in `MetaTeamsSourceTest`, `BrainHubTest` and `TeamBrainTest`. Every test changed on purpose is named in exactly one task's commit body.
- [ ] **Step 3: Check the spec's tests that belong here exist with their assertions:**
  - Clawitzer pulses (`SetAdviceTest.clawitzerWithMegaLauncherKeepsItsPulseMoves`);
  - Farigiraf (`farigirafKeepsTrickRoomAndImprison`);
  - no Speed SP without a setter (`noTrickRoomSpeedAdviceWithoutASetter`);
  - Earthquake vs Rock Slide (`ScoringTest.earthquakeLosesToRockSlideWithoutAnImmunePartner`);
  - Foul Play (`foulPlayUsesTheFoesAttackAndIsNotPhysical`);
  - Singles threats (`MetaTeamsSourceTest.singlesThreatsNeverComeFromVgcTeams`);
  - locks (`EditorBrainLogicTest.lockedMoveIsNeverChangedByUseAll`, `SetAdviceTest.keptPlacesAreNeverChanged`).
- [ ] **Step 4: Report** to the controller:
  - test and lint counts;
  - the Task 5 timing line;
  - the tests changed on purpose, per task;
  - anything left for plan 2: `SWAP_MIN_GAIN` and the other constants to retune with usage; the support test and `SlotRole`; `keep = slot.keep` in `SlotTipsCard` and the view model.

  Pictures are taken at the track's stop rule, not here.
