# Release B, Battle Tools Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship the user's Release B battle tools: all 23 special moves in the damage engine, saved calcs and history, field presets, compare, reverse calc, a Speed check against your team, a counter finder and a team weakness report.

**Architecture:** Pure logic first. Tasks 1–2 teach the damage engine the special-move rules and multi-hit moves (`core/domain/damage`). Task 3 moves the calc onto them through one shared damage path (`damageOf`). Tasks 4–9 add each tool's logic and view-model actions, all unit-tested on the real `champions.json`. Tasks 10–13 build the screens on top with the existing HD pixel components. Every task leaves the build green.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12, Material 3 1.5), DataStore Preferences, kotlinx.serialization, manual DI (`AppContainer`), JUnit 4 and kotlinx-coroutines-test. No new dependency.

**Spec:** `docs/superpowers/specs/2026-12-14-pokihelp-battle-tools-design.md` (binding; read it before any task, including its "Rulings" section, which this plan implements).

## Global Constraints

From the spec's "Binding rules", verbatim where they are rules:

- No new dependency. No Hilt, no Room, no dynamic colour.
- The existing 14-bit HD pixel design system only: stair-cut shapes, no rounded corners, no blurred elevation, Departure Mono labels, Inter titles and body, 1dp `PixelLines`. Use the house components (`PixelButton`, `PixelIconButton`, `PixelFilterChip`, `SegmentedControl`, `SectionCard`, `PixelCard`, `PixelText`, `SpriteSlot`, `KoVerdictBadge`, `TypeChip`, `EmptyState`, `PixelBottomSheet`, `SkeletonBlock`) before any Material widget.
- Accessibility: AA contrast, 48dp touch targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions of any animation (reuse `pokiExpandEnter`/`pokiExpandExit`; add no new animation).
- Professional and compact: no truncation and no mid-word breaks at 411dp/font 1.0 and 320dp/font 1.3, in light and dark, with the nav rail and in landscape. Pokémon names go through `breakAfterHyphen(name)` with `Modifier.realName(name)`, as the existing rows do.
- Responsive and safe-area aware: new screens sit inside the existing shell (which applies the insets) and use `screenPadding()`; lists end with bottom padding so the last row clears the gesture bar.
- Offline-first: every tool works with no network. Inputs are the bundled or cached `champions.json`, saved teams and local DataStore.
- Game logic matches Showdown's Gen 9 damage formula as used by Champions, as the engine already does.
- Any sample data shows a "Sample" label.
- Tests are never deleted. A test that pins old behaviour is updated to the new behaviour (and may be renamed to say so).

Project rules for every task:

- Work only in the worktree `C:/Claude Projects/PokiHelp/.claude/worktrees/battle` (branch `battle-tools`). Commands run from the worktree root in Git Bash.
- Build and test: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. 593 tests pass at the base (0 failures). Every task ends green.
- One test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- Unit tests run with `app/` as the working directory; `RealData.data` is the real `src/main/assets/champions.json`.
- JVM unit tests cannot render Compose. UI tasks test their pure helpers and view models; the screens are checked on the emulator at the end.
- When an edit leaves an import unused, delete it. Add the imports each snippet needs (named per step).
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Do not push.

All source paths below are under `app/src/main/java/app/pokihelp/` and test paths under `app/src/test/java/app/pokihelp/`, unless a path starts with `app/` or `docs/`.

## Rulings made while planning

The design rulings (where each tool lives, caps, scoring, semantics) are in the spec's "Rulings" section, with their costs. These are the implementation ones:

1. **`calcDamage` resolves the move itself** (`resolveMove` at its top), so every caller gets Weather Ball, Terrain Pulse, Rising Voltage and Expanding Force for free. `resolveMove` must only ever see a data move: `CalcUiState.move` is the resolved move for display and is never passed back to the engine. *If wrong:* callers resolve instead; one line each.
2. **`koChance` keeps its signature** and delegates to the new `koChanceHits`, so every existing caller and test is untouched. *If wrong:* nothing to undo.
3. **One damage path, `damageOf(data, inputs, attacker)`,** serves the result card, the item strip, compare, reverse calc and the counter finder. *If wrong:* each tool would drift from the result card.
4. **Showdown is checked, not remembered.** Tasks 1, 2, 3, 6 and 8 start with a Step 0 that names the Showdown files and functions to read in the local checkout before any expected number is written. *If wrong:* nothing; it only costs reading time.
5. **Special moves are never a species' default move** (`defaultMoveId` skips `SPECIAL_MOVES`), so every existing default and its tests stay as they are. *If wrong:* one filter.
6. **The saved-calc list and history are strings in the settings DataStore**, encoded and decoded in `feature/calc/SavedCalcs.kt`, as the last calc already is. `core/data` stays free of `feature` types. *If wrong:* a store class like `TeamsStore`.
7. **The Saved tab checks ids only** (`withKnownIds`, cheap); a full build happens when a row is opened (`knownInputs`), which reports "This calc can't be opened with the current data." if it fails. *If wrong:* build every row on Default.
8. **Reverse calc runs on `Dispatchers.Default`** through `CalcActions.reverse`, a suspend action with a null default, so previews still pass `object : CalcActions {}`. *If wrong:* compute in the view model state.
9. **`FieldPanel` takes `(inputs, actions)`** instead of six separate callbacks, because presets touch field, Tailwind and Trick Room at once. *If wrong:* one signature.
10. **The Calc screen takes the app's `SnackbarHostState`** (as Teams does) for the Undo after deleting a saved calc. *If wrong:* one parameter.
11. **Counters is a route with optional `threat` and `team` arguments** (`counters?threat={threat}&team={team}`), so the report opens it on a given threat with the edited team chosen. *If wrong:* path arguments.
12. **Meta threat rows are computed in their own flow on `Dispatchers.Default`** (`TeamEditorViewModel.threats`), after each edit and on a format change, because the counter finder runs many damage calcs; coverage stays in the editor state (cheap). *If wrong:* fold them into `buildEditorState` and accept slower slider ticks.
13. **Counters' view model builds its state on `Dispatchers.Default` with `mapLatest`**, for the same reason. *If wrong:* build on the main thread.
14. **A small `StatusTag` composable** (icon + word on a container colour, the shape of today's "Weak spot" tag) is added in `feature/teams` for the counter and report verdicts, so the three-colour verdicts look the same everywhere. *If wrong:* inline it.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/domain/damage/SpecialMoves.kt` | Create: stat overrides, `resolveMove`, hit table, `SPECIAL_MOVES`, `hitPowers` | 1, 2 |
| `core/domain/damage/Damage.kt` | Special-move stats and base power; `MoveDamage`, `calcMoveDamage` | 1, 2 |
| `core/domain/damage/KoChance.kt` | `koByUse`, `koChanceHits`, `SURE_KO`; `koChance` delegates | 2 |
| `feature/calc/CalcLogic.kt` | All 23 supported, `Side.hits`, `damageOf`, `koOf`, `calcField`, resolved move, hit range; Trick Room, speed line, compare; `maxSpPerStat` | 3, 4, 6 |
| `feature/calc/CalcViewModel.kt` | `onHits`; presets, Trick Room, compare; save, load, delete, history; reverse, apply build | 3–6 |
| `feature/calc/CalcResultCard.kt` | `MoveDamage` type (3); per-hit rolls, speed line (10) | 3, 10 |
| `feature/calc/LastCalc.kt` | `withKnownIds`, `knownInputs` (compare side dropped alone) | 4 |
| `feature/calc/FieldPresets.kt` | Create: presets | 4 |
| `feature/calc/CalcControls.kt` | `fieldSummary` Trick Room (4); `boostLabel` (10) | 4, 10 |
| `feature/calc/SavedCalcs.kt` | Create: codec, caps, rows | 5 |
| `core/data/Preferences.kt` | `savedCalcs`, `calcHistory`, atomic updates | 5 |
| `feature/calc/ReverseCalc.kt` | Create: reverse calc and its text | 6 |
| `feature/speed/SpeedLogic.kt`, `SpeedViewModel.kt` | Team rows, team mode, `speedVerdict` | 7, 12 |
| `feature/teams/TeamCounters.kt` | Create: counter finder (12–13 add text and state) | 8, 13 |
| `feature/teams/TeamReport.kt` | Create: coverage, threat levels | 9 |
| `feature/teams/TeamEditorViewModel.kt` | Report in the editor state | 9 |
| `core/data/sample/SampleRepository.kt` | `threatIds()` | 9 |
| `feature/calc/CalcCards.kt`, `CalcScreen.kt`, `FieldPanel.kt`, `CompareCard.kt` (create) | Damage tab UI | 10 |
| `feature/calc/CalcScreen.kt`, `ReverseTab.kt` (create), `SavedTab.kt` (create), `ui/PokiHelpAppUi.kt` | Tool tabs | 11 |
| `feature/teams/TeamPicker.kt` (create), `feature/speed/SpeedScreen.kt` | Speed check UI | 12 |
| `feature/teams/StatusTag.kt`, `CounterScreen.kt` (create), `TeamEditorScreen.kt`, `ui/PokiHelpAppUi.kt` | Counters screen, report UI | 13 |
| `app/src/test/.../feature/teams/TeamFixtures.kt` | Create: shared test team slots | 7 |
| `AppContainer.kt` | `samples` | 9 |
| Tests: `core/domain/damage/{SpecialMovesTest (create), DamageTest, KoChanceTest}`, `feature/calc/{CalcLogicTest, CalcViewModelTest, CalcControlsTest, LastCalcTest, FieldPresetsTest (create), SavedCalcsTest (create), ReverseCalcTest (create)}`, `feature/dex/MoveTextTest`, `core/data/PreferencesHomeTest`, `feature/speed/{SpeedLogicTest, SpeedViewModelTest (create)}`, `feature/teams/{TeamCountersTest, TeamReportTest, CounterScreenTest (create), TeamEditorViewModelTest}`, `core/data/sample/SampleRepositoryTest`, `ui/RoutesTest (create)` | | 1–13 |

---

### Task 1: Special-move rules in the damage engine

**Files:**
- Create: `core/domain/damage/SpecialMoves.kt`
- Modify: `core/domain/damage/Damage.kt` (`calcDamage`, from its KDoc to the `val bp = …` line)
- Test: `core/domain/damage/SpecialMovesTest.kt` (create), `core/domain/damage/DamageTest.kt` (one Facade line)

**Interfaces:**
- Consumes: `Battler`, `Field`, `Weather`, `Terrain`, `calcDamage` (existing).
- Produces: `val DEF_AS_ATTACK: Set<String>`, `val TARGET_ATTACK: Set<String>`, `val HITS_DEFENSE: Set<String>`, `fun offenseStat(move: Move): Stat`, `fun defenseStat(move: Move): Stat`, `fun resolveMove(move: Move, attacker: Battler, defender: Battler, field: Field): Move`. `calcDamage` keeps its signature and now applies Body Press, Foul Play, Psyshock/Psystrike/Secret Sword, Facade, Weather Ball, Terrain Pulse, Rising Voltage and Expanding Force.

- [ ] **Step 0: Check the rules against the Showdown source before writing any expected number**

The local Showdown checkout is `C:/Claude Projects/PokiHelp/data-pipeline/.cache/pokemon-showdown` (the cache of `ensureShowdown` in `data-pipeline/src/showdown.ts`, in the main checkout, not this worktree; commit 24c80ee at planning time). If it is missing, read the same files on GitHub at smogon/pokemon-showdown. Read these and confirm each rule this task's code and tests assume; if one differs, follow Showdown and note the change in the commit message:

- `sim/battle-actions.ts`, `getDamage`: the offensive stat is `move.overrideOffensiveStat || atk/spa` and its boosts are read from it, then `attackStat` is reset to `atk`/`spa` by category before `runEvent('Modify' + statTable[attackStat], …)`. So Body Press reads Def and Def stages but runs `ModifyAtk` (Choice Band applies; Eviolite and Snow's `onModifyDef` on the user do not). `overrideOffensivePokemon: 'target'` (Foul Play) reads the target's stat and stages, while the Modify event still runs on the user. `overrideDefensiveStat` (Psyshock) selects `def` and runs `ModifyDef` on the target.
- `data/moves.ts`: `bodypress`, `foulplay`, `psyshock` (and `psystrike`, `secretsword` if present), `facade` (`onBasePower`), `weatherball` (`onModifyType`, `onModifyMove`), `terrainpulse` (`onModifyType`, `onModifyMove`), `risingvoltage` (`basePowerCallback`), `expandingforce` (`onBasePower`, `onModifyMove`).
- `data/conditions.ts`: `sandstorm` `onModifySpD`, `snowscape` `onModifyDef`, and the terrains' `onBasePower` (with their `onBasePowerPriority`) for the base power order.
- `data/items.ts`: `choiceband` `onModifyAtk`, `choicespecs` `onModifySpA`, `lifeorb` `onModifyDamage`.
- `data/mods/champions/scripts.ts`: `actions.modifyDamage` (Champions' own damage steps, which the existing engine already follows).

- [ ] **Step 1: Write the failing tests**

Create `core/domain/damage/SpecialMovesTest.kt`:

```kotlin
package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialMovesTest {
    private val chart = RealData.data.typeChart
    private val flat = Stats(100, 100, 100, 100, 100, 100)
    private val attacker = Battler(types = listOf("Water"), stats = flat)
    private val defender = Battler(types = listOf("Water"), stats = flat)
    private val singles = Field(doubles = false)

    private fun move(id: String, type: String, category: String, power: Int, target: String = "normal") =
        Move(id, id, type, category, power, 100, 10, 0, target, "")
    private fun plain(m: Move) = m.copy(id = "plain") // same numbers, no special rule
    private fun rolls(a: Battler, d: Battler, m: Move, f: Field = singles) = calcDamage(a, d, m, f, chart).rolls

    private val bodyPress = move("bodypress", "Fighting", "Physical", 80)
    private val foulPlay = move("foulplay", "Dark", "Physical", 95)
    private val psyshock = move("psyshock", "Psychic", "Special", 80)
    private val facade = move("facade", "Normal", "Physical", 70)
    private val weatherBall = move("weatherball", "Normal", "Special", 50)
    private val terrainPulse = move("terrainpulse", "Normal", "Special", 50)
    private val risingVoltage = move("risingvoltage", "Electric", "Special", 70)
    private val expandingForce = move("expandingforce", "Psychic", "Special", 80)

    @Test fun bodyPressUsesTheUsersDefenseAndItsStages() {
        val bulky = attacker.copy(stats = flat.copy(atk = 50, def = 150))
        val strong = attacker.copy(stats = flat.copy(atk = 150, def = 50))
        assertEquals(rolls(strong, defender, plain(bodyPress)), rolls(bulky, defender, bodyPress))
        assertEquals(
            rolls(strong.copy(boosts = mapOf(Stat.ATK to 2)), defender, plain(bodyPress)),
            rolls(bulky.copy(boosts = mapOf(Stat.DEF to 2)), defender, bodyPress),
        )
        // Intimidate (Attack -1) does not touch it. Choice Band still boosts it: getDamage resets attackStat to 'atk' by category
        // before runEvent('Modify' + statTable[attackStat]), so ModifyAtk runs, not ModifyDef (sim/battle-actions.ts, Showdown 24c80ee).
        assertEquals(rolls(bulky, defender, bodyPress), rolls(bulky.copy(boosts = mapOf(Stat.ATK to -1)), defender, bodyPress))
        assertEquals(
            rolls(strong.copy(item = "choiceband"), defender, plain(bodyPress)),
            rolls(bulky.copy(item = "choiceband"), defender, bodyPress),
        )
    }

    @Test fun foulPlayUsesTheTargetsAttackAndItsStages() {
        val weak = attacker.copy(stats = flat.copy(atk = 50))
        val target = defender.copy(stats = flat.copy(atk = 180), boosts = mapOf(Stat.ATK to 1))
        val asIfStrong = attacker.copy(stats = flat.copy(atk = 180), boosts = mapOf(Stat.ATK to 1))
        assertEquals(rolls(asIfStrong, defender, plain(foulPlay)), rolls(weak, target, foulPlay))
        // The user's own Attack and stages do not matter...
        assertEquals(rolls(weak, target, foulPlay), rolls(weak.copy(stats = flat.copy(atk = 250), boosts = mapOf(Stat.ATK to 6)), target, foulPlay))
        // ...but the user's burn still halves it.
        assertTrue(rolls(weak.copy(burned = true), target, foulPlay).max() < rolls(weak, target, foulPlay).max())
    }

    @Test fun psyshockHitsDefenseButStaysSpecial() {
        val frail = defender.copy(stats = flat.copy(def = 50, spd = 200))
        val mirror = defender.copy(stats = flat.copy(def = 200, spd = 50))
        assertEquals(rolls(attacker, mirror, plain(psyshock)), rolls(attacker, frail, psyshock))
        // Light Screen applies (it goes by category), Reflect does not.
        assertEquals(rolls(attacker, frail, psyshock), rolls(attacker, frail, psyshock, singles.copy(reflect = true)))
        assertTrue(rolls(attacker, frail, psyshock, singles.copy(lightScreen = true)).max() < rolls(attacker, frail, psyshock).max())
        // Sand raises a Rock type's Sp. Def, which Psyshock does not hit.
        val rock = frail.copy(types = listOf("Rock"))
        assertEquals(rolls(attacker, rock, psyshock), rolls(attacker, rock, psyshock, singles.copy(weather = Weather.SAND)))
    }

    @Test fun facadeDoublesWhenBurnedAndIgnoresTheBurnHalving() {
        assertEquals(rolls(attacker, defender, plain(facade).copy(power = 140)), rolls(attacker.copy(burned = true), defender, facade))
        assertEquals(rolls(attacker, defender, plain(facade)), rolls(attacker, defender, facade))
    }

    @Test fun weatherBallTakesTheWeathersTypeAndDoublesInPower() {
        for ((weather, type) in listOf(Weather.SUN to "Fire", Weather.RAIN to "Water", Weather.SAND to "Rock", Weather.SNOW to "Ice")) {
            val f = singles.copy(weather = weather)
            assertEquals(weather.name, rolls(attacker, defender, plain(weatherBall).copy(type = type, power = 100), f), rolls(attacker, defender, weatherBall, f))
        }
        assertEquals(rolls(attacker, defender, plain(weatherBall)), rolls(attacker, defender, weatherBall))
    }

    @Test fun terrainPulseNeedsAGroundedUser() {
        for ((terrain, type) in listOf(Terrain.ELECTRIC to "Electric", Terrain.GRASSY to "Grass", Terrain.PSYCHIC to "Psychic", Terrain.MISTY to "Fairy")) {
            val f = singles.copy(terrain = terrain)
            assertEquals(terrain.name, rolls(attacker, defender, plain(terrainPulse).copy(type = type, power = 100), f), rolls(attacker, defender, terrainPulse, f))
        }
        val floating = attacker.copy(grounded = false)
        val electric = singles.copy(terrain = Terrain.ELECTRIC)
        assertEquals(rolls(floating, defender, plain(terrainPulse), electric), rolls(floating, defender, terrainPulse, electric))
    }

    @Test fun risingVoltageDoublesIntoAGroundedTargetInElectricTerrain() {
        val f = singles.copy(terrain = Terrain.ELECTRIC)
        assertEquals(rolls(attacker, defender, plain(risingVoltage).copy(power = 140), f), rolls(attacker, defender, risingVoltage, f))
        val flying = defender.copy(grounded = false)
        assertEquals(rolls(attacker, flying, plain(risingVoltage), f), rolls(attacker, flying, risingVoltage, f))
        assertEquals(rolls(attacker, defender, plain(risingVoltage)), rolls(attacker, defender, risingVoltage))
    }

    @Test fun expandingForceInPsychicTerrain() {
        // BP: chain(Psychic Terrain 5325, own 6144) = 7987 -> pokeRound(80 * 7987/4096) = 156; base 22*156*100/100/50 + 2 = 70.
        assertEquals(70, calcDamage(attacker, defender, expandingForce, singles.copy(terrain = Terrain.PSYCHIC), chart).max)
        // In Doubles it hits both foes: pokeRound(70 * 0.75) = 52.
        assertEquals(52, calcDamage(attacker, defender, expandingForce, Field(doubles = true, terrain = Terrain.PSYCHIC), chart).max)
        // Without the terrain it is a plain 80 BP move: base 22*80*100/100/50 + 2 = 37.
        assertEquals(37, calcDamage(attacker, defender, expandingForce, singles, chart).max)
    }

    @Test fun statPicks() {
        assertEquals(Stat.DEF, offenseStat(bodyPress))
        assertEquals(Stat.ATK, offenseStat(foulPlay))
        assertEquals(Stat.SPA, offenseStat(psyshock))
        assertEquals(Stat.DEF, defenseStat(psyshock))
        assertEquals(Stat.SPD, defenseStat(weatherBall))
        assertEquals(Stat.DEF, defenseStat(bodyPress))
    }
}
```

In `core/domain/damage/DamageTest.kt`, replace the two Facade lines (comment and assertion, today around line 142):

```kotlin
        // Burn does not halve Facade, and a status doubles its power: BP 200 -> base 22*200*100/100/50 + 2 = 90.
        assertEquals(90, calcDamage(plainAttacker.copy(burned = true), plainDefender, testMove.copy(id = "facade"), Field(doubles = false), chart).max)
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.domain.damage.*"`
Expected: compilation fails (`offenseStat`, `defenseStat` unresolved).

- [ ] **Step 3: Create `core/domain/damage/SpecialMoves.kt`**

```kotlin
package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat

/** Uses the user's Defense and Defense stages in place of Attack (Showdown overrideOffensiveStat: 'def'). */
val DEF_AS_ATTACK = setOf("bodypress")

/** Uses the target's Attack and the target's Attack stages (Showdown overrideOffensivePokemon: 'target'). */
val TARGET_ATTACK = setOf("foulplay")

/** Special moves that hit the target's Defense (Showdown overrideDefensiveStat: 'def'). */
val HITS_DEFENSE = setOf("psyshock", "psystrike", "secretsword")

/** The stat the attack side uses for [move]. For Foul Play it is the target's Attack (see calcDamage). */
fun offenseStat(move: Move): Stat = when {
    move.id in DEF_AS_ATTACK -> Stat.DEF
    move.category == "Physical" -> Stat.ATK
    else -> Stat.SPA
}

/** The target's stat that [move] hits. */
fun defenseStat(move: Move): Stat = if (move.category == "Physical" || move.id in HITS_DEFENSE) Stat.DEF else Stat.SPD

/**
 * [move] as it is used on this field. Weather Ball and Terrain Pulse change type and double their power (Showdown
 * onModifyType + onModifyMove), Rising Voltage doubles into a grounded target in Electric Terrain (basePowerCallback),
 * Expanding Force hits both foes in Psychic Terrain (its x1.5 is a base power modifier in calcDamage).
 * Pass the data move only: resolving a resolved move would double its power twice.
 */
fun resolveMove(move: Move, attacker: Battler, defender: Battler, field: Field): Move = when (move.id) {
    "weatherball" -> when (field.weather) {
        Weather.SUN -> move.copy(type = "Fire", power = move.power * 2)
        Weather.RAIN -> move.copy(type = "Water", power = move.power * 2)
        Weather.SAND -> move.copy(type = "Rock", power = move.power * 2)
        Weather.SNOW -> move.copy(type = "Ice", power = move.power * 2)
        Weather.NONE -> move
    }
    "terrainpulse" -> if (!attacker.grounded) move else when (field.terrain) {
        Terrain.ELECTRIC -> move.copy(type = "Electric", power = move.power * 2)
        Terrain.GRASSY -> move.copy(type = "Grass", power = move.power * 2)
        Terrain.PSYCHIC -> move.copy(type = "Psychic", power = move.power * 2)
        Terrain.MISTY -> move.copy(type = "Fairy", power = move.power * 2)
        Terrain.NONE -> move
    }
    "risingvoltage" -> if (field.terrain == Terrain.ELECTRIC && defender.grounded) move.copy(power = move.power * 2) else move
    "expandingforce" -> if (field.terrain == Terrain.PSYCHIC && attacker.grounded) move.copy(target = "allAdjacentFoes") else move
    else -> move
}
```

- [ ] **Step 4: Change `calcDamage` in `core/domain/damage/Damage.kt`**

Replace the KDoc and the function from `fun calcDamage(` down to and including the `val bp = …` line with:

```kotlin
/**
 * Gen 9 damage, in Showdown's order (sim/battle-actions.ts getDamage + champions modifyDamage). Special moves (see
 * SpecialMoves.kt) pick other stats or change type and power. Moves with basePower 0 (Low Kick, Heavy Slam and other
 * weight- or HP-based moves) are not supported yet and return 0 damage.
 */
fun calcDamage(attacker: Battler, defender: Battler, dataMove: Move, field: Field, chart: TypeChart): DamageResult {
    val move = resolveMove(dataMove, attacker, defender, field)
    val hp = defender.stats.hp
    val type = cap(move.type)
    val attackerTypes = attacker.types.map(::cap)
    val defenderTypes = defender.types.map(::cap)
    val effectiveness = multiplier(chart, type, defenderTypes)
    if (move.category == "Status" || move.power <= 0 || effectiveness == 0.0) {
        return DamageResult(List(16) { 0 }, hp, effectiveness)
    }
    val physical = move.category == "Physical"

    // Attack and defense: stage first (floored), then stat modifiers. Body Press, Foul Play and Psyshock pick other stats.
    val atkStat = offenseStat(move)
    val defStat = defenseStat(move)
    val source = if (move.id in TARGET_ATTACK) defender else attacker
    var atkStage = source.boosts[atkStat] ?: 0
    var defStage = defender.boosts[defStat] ?: 0
    if (field.crit) {
        atkStage = maxOf(atkStage, 0)
        defStage = minOf(defStage, 0)
    }
    var a = applyStage(source.stats[atkStat], atkStage)
    // getDamage resets attackStat to atk/spa by category before the Modify event, so the user's Band also boosts Body Press and
    // Foul Play, and Def modifiers on a Body Press user (Snow, Eviolite) do not apply (sim/battle-actions.ts, Showdown 24c80ee).
    if (attacker.item == if (physical) "choiceband" else "choicespecs") a = modify(a, 6144)
    var d = applyStage(defender.stats[defStat], defStage)
    if (field.weather == Weather.SAND && defStat == Stat.SPD && "Rock" in defenderTypes) d = modify(d, 6144)
    if (field.weather == Weather.SNOW && defStat == Stat.DEF && "Ice" in defenderTypes) d = modify(d, 6144)

    // Base power modifiers, chained in Showdown's priority order: Helping Hand (10), terrain (6), the move's own (0).
    val bpMods = buildList {
        if (field.helpingHand) add(6144)
        if (attacker.grounded) when (field.terrain) {
            Terrain.GRASSY -> if (type == "Grass") add(5325)
            Terrain.ELECTRIC -> if (type == "Electric") add(5325)
            Terrain.PSYCHIC -> if (type == "Psychic") add(5325)
            else -> {}
        }
        if (defender.grounded) {
            if (field.terrain == Terrain.MISTY && type == "Dragon") add(2048)
            if (field.terrain == Terrain.GRASSY && move.id in setOf("earthquake", "bulldoze")) add(2048)
        }
        if (move.id == "facade" && attacker.burned) add(8192) // any status doubles it; Burn is the calc's only status
        if (move.id == "expandingforce" && field.terrain == Terrain.PSYCHIC && attacker.grounded) add(6144)
    }
    val bp = maxOf(1, modify(move.power, chain(bpMods)))
```

Everything after `val bp` stays as it is (it already reads `move`, `physical`, `type`, `field` and `attacker.burned` with the Facade exemption).

- [ ] **Step 5: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.domain.damage.*"`
Expected: PASS (all of `SpecialMovesTest`, `DamageTest`, `KoChanceTest`).

- [ ] **Step 6: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL. (The calc still lists these moves as unsupported until Task 3.)

```bash
git add app/src/main/java/app/pokihelp/core/domain/damage app/src/test/java/app/pokihelp/core/domain/damage
git commit -m "Teach the damage engine Body Press, Foul Play, Psyshock, Facade and the weather and terrain moves

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Multi-hit moves and KO chance by use

**Files:**
- Modify: `core/domain/damage/SpecialMoves.kt` (append), `core/domain/damage/Damage.kt` (append), `core/domain/damage/KoChance.kt` (replace `koChance`)
- Test: `core/domain/damage/SpecialMovesTest.kt`, `core/domain/damage/KoChanceTest.kt`

**Interfaces:**
- Consumes: Task 1's `DEF_AS_ATTACK`, `TARGET_ATTACK`, `HITS_DEFENSE`, `calcDamage`.
- Produces: `data class HitRange(val min: Int, val max: Int, val default: Int)`, `val MULTI_HIT: Map<String, HitRange>`, `val SPECIAL_MOVES: Set<String>` (the 23), `fun hitPowers(move: Move, hits: Int?): List<Int>`, `data class MoveDamage(val hits: List<DamageResult>)` with `defenderHp`, `effectiveness`, `min`, `max`, `minPercent`, `maxPercent`, `rolls`, `sameHits`, `fun calcMoveDamage(attacker, defender, move, field, chart, hits: Int? = null): MoveDamage`, `const val SURE_KO`, `fun koByUse(hitRolls: List<List<Int>>, hp: Int, maxUses: Int, sitrus: Boolean = false): List<Double>`, `fun koChanceHits(hitRolls: List<List<Int>>, hp: Int, maxUses: Int = 4, sitrus: Boolean = false): KoResult?`.

- [ ] **Step 0: Check the rules against the Showdown source before writing any expected number**

The local Showdown checkout is `C:/Claude Projects/PokiHelp/data-pipeline/.cache/pokemon-showdown` (the cache of `ensureShowdown` in `data-pipeline/src/showdown.ts`, in the main checkout, not this worktree; commit 24c80ee at planning time). If it is missing, read the same files on GitHub at smogon/pokemon-showdown. Read these and confirm each rule this task's code and tests assume; if one differs, follow Showdown and note the change in the commit message:

- `data/moves.ts`: the `multihit` field of every multi-hit move in `MULTI_HIT`, `tripleaxel` (`basePowerCallback`, `multiaccuracy`) and `populationbomb` (`multihit: 10`).
- `data/mods/champions/scripts.ts`: `actions.hitStepMoveHitLoop` (Champions overrides the hit loop: check how it picks the hit count and that each hit rolls damage separately) and `actions.modifyDamage`.
- `data/items.ts`: `sitrusberry` (`onUpdate`/`onTryEatItem`/`onEat`: heals 1/4 max HP at or below 1/2, once, and can trigger between hits).
- The defaults 3 (2–5 hits) and 3 (Triple Axel) are the Smogon calc's choice, not Showdown's (spec ruling 5); keep them.

- [ ] **Step 1: Write the failing tests**

Append to `SpecialMovesTest` (inside the class):

```kotlin
    @Test fun specialMovesAreTheTwentyThree() {
        assertEquals(
            setOf(
                "scaleshot", "bulletseed", "rockblast", "iciclespear", "dualwingbeat", "tripleaxel", "doublehit", "dragondarts",
                "populationbomb", "watershuriken", "pinmissile", "bonerush", "twinbeam", "bodypress", "foulplay", "psyshock", "psystrike",
                "secretsword", "facade", "weatherball", "expandingforce", "risingvoltage", "terrainpulse",
            ),
            SPECIAL_MOVES,
        )
        assertEquals(23, SPECIAL_MOVES.size)
    }

    @Test fun hitPowersFollowTheTable() {
        val axel = move("tripleaxel", "Ice", "Physical", 20)
        assertEquals(listOf(20, 40, 60), hitPowers(axel, null))
        assertEquals(listOf(20, 40), hitPowers(axel, 2))
        val seed = move("bulletseed", "Grass", "Physical", 25)
        assertEquals(listOf(25, 25, 25), hitPowers(seed, null))
        assertEquals(List(5) { 25 }, hitPowers(seed, 9)) // clamped to 5
        assertEquals(listOf(25, 25), hitPowers(seed, 1)) // clamped to 2
        assertEquals(List(10) { 20 }, hitPowers(move("populationbomb", "Normal", "Physical", 20), null))
        assertEquals(listOf(50, 50), hitPowers(move("dragondarts", "Dragon", "Physical", 50), 5)) // fixed at 2
        assertEquals(listOf(100), hitPowers(move("plain", "Normal", "Physical", 100), 3))
    }

    @Test fun moveDamageSumsTheHits() {
        val seed = move("bulletseed", "Grass", "Physical", 25)
        val one = calcDamage(attacker, defender, seed, singles, chart)
        val three = calcMoveDamage(attacker, defender, seed, singles, chart)
        assertEquals(3, three.hits.size)
        assertEquals(one.min * 3, three.min)
        assertEquals(one.max * 3, three.max)
        assertTrue(three.sameHits)
        val axel = calcMoveDamage(attacker, defender, move("tripleaxel", "Ice", "Physical", 20), singles, chart)
        val byHand = listOf(20, 40, 60).sumOf { calcDamage(attacker, defender, move("tripleaxel", "Ice", "Physical", it), singles, chart).max }
        assertEquals(byHand, axel.max)
        // An ordinary move is one hit, the same as calcDamage.
        assertEquals(rolls(attacker, defender, plain(facade)), calcMoveDamage(attacker, defender, plain(facade), singles, chart).rolls)
        assertEquals(1, calcMoveDamage(attacker, defender, plain(facade), singles, chart).hits.size)
    }
```

In `KoChanceTest`, add `import org.junit.Assert.assertTrue` and append inside the class:

```kotlin
    @Test fun twoHitsInOneUseEqualTwoSingleHits() {
        val two = koChanceHits(listOf(rolls, rolls), 91, maxUses = 1)!!
        assertEquals(1, two.hits)
        assertEquals(koChance(rolls, 91)!!.chance, two.chance, 0.0)
    }

    @Test fun sitrusCanActivateBetweenHitsOfOneUse() {
        val sixty = List(16) { 60 }
        // Without the berry two 60s KO 100 HP in one use. With it: 100 -> 40, heals 25 -> 65, -> 5; the second use KOs.
        assertEquals(KoResult(1, 1.0), koChanceHits(listOf(sixty, sixty), 100))
        assertEquals(KoResult(2, 1.0), koChanceHits(listOf(sixty, sixty), 100, sitrus = true))
    }

    @Test fun koByUseIsCumulativeAndTenHitsStayCertain() {
        assertEquals(listOf(1.0, 1.0), koByUse(List(10) { List(16) { 10 } }, 100, maxUses = 2))
        val byUse = koByUse(listOf(rolls), 91, maxUses = 3)
        assertEquals(0.0, byUse[0], 0.0)
        assertTrue(byUse[1] > 0.0 && byUse[1] < 1.0)
        assertEquals(1.0, byUse[2], 0.0) // three hits of at least 39 always reach 91
    }
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.domain.damage.*"`
Expected: compilation fails (`SPECIAL_MOVES`, `hitPowers`, `calcMoveDamage`, `koChanceHits`, `koByUse` unresolved).

- [ ] **Step 3: Append the hit table to `SpecialMoves.kt`**

```kotlin
/** A multi-hit move's hit count: [min]..[max], and [default] when the user hasn't picked one (the Smogon calc's defaults). */
data class HitRange(val min: Int, val max: Int, val default: Int)

private val TWO = HitRange(2, 2, 2)
private val TWO_TO_FIVE = HitRange(2, 5, 3)

val MULTI_HIT: Map<String, HitRange> = mapOf(
    "doublehit" to TWO, "dualwingbeat" to TWO, "dragondarts" to TWO, "twinbeam" to TWO,
    "tripleaxel" to HitRange(1, 3, 3), "populationbomb" to HitRange(1, 10, 10),
    "scaleshot" to TWO_TO_FIVE, "bulletseed" to TWO_TO_FIVE, "rockblast" to TWO_TO_FIVE, "iciclespear" to TWO_TO_FIVE,
    "pinmissile" to TWO_TO_FIVE, "bonerush" to TWO_TO_FIVE, "watershuriken" to TWO_TO_FIVE,
)

/** The 23 moves with special damage rules, in one set so the calc never ranks them by their listed power. */
val SPECIAL_MOVES: Set<String> = DEF_AS_ATTACK + TARGET_ATTACK + HITS_DEFENSE + MULTI_HIT.keys +
    setOf("facade", "weatherball", "terrainpulse", "risingvoltage", "expandingforce")

/** Base power of each hit: one hit for ordinary moves; Triple Axel climbs 20, 40, 60 (Showdown: 20 * move.hit). [hits] null = default; clamped. */
fun hitPowers(move: Move, hits: Int?): List<Int> {
    val range = MULTI_HIT[move.id] ?: return listOf(move.power)
    val n = (hits ?: range.default).coerceIn(range.min, range.max)
    return List(n) { if (move.id == "tripleaxel") move.power * (it + 1) else move.power }
}
```

- [ ] **Step 4: Append `MoveDamage` to `Damage.kt`**

```kotlin
/** One use of a move: one [DamageResult] per hit (a single hit for ordinary moves). */
data class MoveDamage(val hits: List<DamageResult>) {
    val defenderHp: Int get() = hits.first().defenderHp
    val effectiveness: Double get() = hits.first().effectiveness
    val min: Int get() = hits.sumOf { it.min }
    val max: Int get() = hits.sumOf { it.max }
    val minPercent: Double get() = min * 100.0 / defenderHp
    val maxPercent: Double get() = max * 100.0 / defenderHp
    /** The first hit's 16 rolls: every roll of a one-hit move. */
    val rolls: List<Int> get() = hits.first().rolls
    /** Every hit has the same rolls, so the screen can list them once. */
    val sameHits: Boolean get() = hits.all { it.rolls == hits.first().rolls }
}

/** [move] as used: every hit through [calcDamage] at its own base power. [hits] null = the move's default count. */
fun calcMoveDamage(attacker: Battler, defender: Battler, move: Move, field: Field, chart: TypeChart, hits: Int? = null): MoveDamage =
    MoveDamage(hitPowers(move, hits).map { calcDamage(attacker, defender, move.copy(power = it), field, chart) })
```

- [ ] **Step 5: Replace `koChance` in `KoChance.kt`**

Replace the KDoc and body of `koChance` (keep `KoResult`, `verdict`, `badgeText`, `VerdictKind`, `verdictKind` as they are) with:

```kotlin
/** Within this of 1, a KO chance counts as certain: sums of many 1/16 steps can land a hair under 1.0 in doubles. */
const val SURE_KO = 1.0 - 1e-9

/**
 * Chance to KO within 1, 2 ... [maxUses] uses (cumulative), by dynamic programming over remaining HP. One use is every hit in
 * [hitRolls], each hit with its own 16 equally likely rolls. Sitrus heals floor(hp/4) once, after a hit (even mid-move) leaves
 * the target alive at HP <= floor(hp/2). Probabilities are doubles: exact for single hits (powers of 1/16), no overflow at 10 hits.
 */
fun koByUse(hitRolls: List<List<Int>>, hp: Int, maxUses: Int, sitrus: Boolean = false): List<Double> {
    require(hitRolls.isNotEmpty() && hitRolls.all { it.size == 16 }) { "expected 16 rolls per hit" }
    require(maxUses >= 1) { "maxUses must be at least 1" }
    var states = mapOf((hp to sitrus) to 1.0) // (remaining HP, berry still held) -> probability
    var ko = 0.0
    val out = ArrayList<Double>(maxUses)
    repeat(maxUses) {
        for (rolls in hitRolls) {
            val next = HashMap<Pair<Int, Boolean>, Double>()
            for ((state, p) in states) {
                val q = p / rolls.size
                for (roll in rolls) {
                    var left = state.first - roll
                    var berry = state.second
                    if (left <= 0) { ko += q; continue }
                    if (berry && left <= hp / 2) { left += hp / 4; berry = false }
                    next.merge(left to berry, q, Double::plus)
                }
            }
            states = next
        }
        out += ko
    }
    return out
}

/** The first use count with a KO chance above 0, and that chance (certain within [SURE_KO]); null when none within [maxUses]. */
fun koChanceHits(hitRolls: List<List<Int>>, hp: Int, maxUses: Int = 4, sitrus: Boolean = false): KoResult? {
    val byUse = koByUse(hitRolls, hp, maxUses, sitrus)
    val i = byUse.indexOfFirst { it > 0.0 }
    if (i < 0) return null
    return KoResult(i + 1, if (byUse[i] >= SURE_KO) 1.0 else byUse[i])
}

/** [koChanceHits] for a one-hit move: [chance] (0..1) to KO within [maxHits] hits. */
fun koChance(rolls: List<Int>, hp: Int, maxHits: Int = 4, sitrus: Boolean = false): KoResult? {
    require(rolls.size == 16) { "expected 16 rolls, got ${rolls.size}" }
    require(maxHits in 1..15) { "maxHits must be 1..15" }
    return koChanceHits(listOf(rolls), hp, maxHits, sitrus)
}
```

- [ ] **Step 6: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.domain.damage.*"`
Expected: PASS, including every existing `KoChanceTest` case (the exact `0.0`-delta checks still hold).

- [ ] **Step 7: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/core/domain/damage app/src/test/java/app/pokihelp/core/domain/damage
git commit -m "Add multi-hit moves and an exact KO chance that counts every hit of every use

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: The calc supports all 23 special moves

**Files:**
- Modify: `feature/calc/CalcLogic.kt`, `feature/calc/CalcViewModel.kt`, `feature/calc/CalcResultCard.kt` (one parameter type)
- Test: `feature/calc/CalcLogicTest.kt`, `feature/calc/CalcViewModelTest.kt`, `feature/dex/MoveTextTest.kt`

**Interfaces:**
- Consumes: Task 1–2 `offenseStat`, `TARGET_ATTACK`, `resolveMove`, `SPECIAL_MOVES`, `MULTI_HIT`, `HitRange`, `MoveDamage`, `calcMoveDamage`, `koChanceHits`.
- Produces:
  - `Side.hits: Int? = null` (serialized; null = the move's default).
  - `CalcUiState.result: MoveDamage` (was `DamageResult`; same member names), `CalcUiState.move` is the resolved move (display only), `CalcUiState.hitRange: HitRange?`, `CalcUiState.hits: Int`.
  - `fun calcField(inputs: CalcInputs): Field`, `fun damageOf(data: GameData, inputs: CalcInputs, attacker: Side = inputs.attacker): MoveDamage`, `fun koOf(damage: MoveDamage, sitrus: Boolean, maxUses: Int = MAX_HITS): KoResult?`.
  - `CalcActions.onHits(delta: Int)`.

- [ ] **Step 0: Check the rules against the Showdown source before writing any expected number**

The local Showdown checkout is `C:/Claude Projects/PokiHelp/data-pipeline/.cache/pokemon-showdown` (the cache of `ensureShowdown` in `data-pipeline/src/showdown.ts`, in the main checkout, not this worktree; commit 24c80ee at planning time). If it is missing, read the same files on GitHub at smogon/pokemon-showdown. Read these and confirm each rule this task's code and tests assume; if one differs, follow Showdown and note the change in the commit message:

- `sim/battle-actions.ts`, `getDamage`: `atkBoosts = attacker.boosts[attackStat]` (Body Press uses Def stages, so Intimidate's Attack drop does not touch it; Foul Play uses the target's Attack stages).
- `data/abilities.ts`, `intimidate` (`onStart`: boosts the foe's `atk` by -1), to confirm Intimidate is only an Attack stage.

- [ ] **Step 1: Write the failing tests**

In `feature/calc/CalcLogicTest.kt`, add imports `app.pokihelp.core.domain.damage.HitRange`, `app.pokihelp.core.domain.damage.SPECIAL_MOVES`, `app.pokihelp.core.domain.damage.Weather`. Replace the whole `formulaMovesAreUnsupported` test with (same place in the file):

```kotlin
    @Test fun everySpecialMoveIsSupportedButNeverTheDefault() {
        val umbreon = species("umbreon")
        assertEquals(true, moveOptions(data, umbreon).first { it.move.id == "foulplay" }.supported)
        assertNotEquals("foulplay", defaultMoveId(data, umbreon))
        assertEquals("Not supported yet", moveLine(data.movesById.getValue("foulplay"), supported = false))
        for (id in SPECIAL_MOVES.filter { it in data.movesById }) {
            val learner = data.species.firstOrNull { id in it.learnset } ?: continue
            assertTrue(id, moveOptions(data, learner).first { it.move.id == id }.supported)
            assertFalse(id, defaultMoveId(data, learner)?.let { it in SPECIAL_MOVES } == true)
        }
        // Base-power-0 moves are not among the 23 and stay unsupported.
        assertFalse(moveOptions(data, species("incineroar")).first { it.move.id == "lowkick" }.supported)
    }
```

Append inside the class:

```kotlin
    @Test fun bodyPressIgnoresIntimidateAndUsesTheStepper() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("corviknight"), data).copy(moveId = "bodypress"))
        val base = buildState(i, data)
        assertEquals(base.result.rolls, buildState(i.copy(defender = i.defender.copy(intimidate = !i.defender.intimidate)), data).result.rolls)
        assertTrue(buildState(i.copy(attacker = i.attacker.copy(boost = 2)), data).result.max > base.result.max)
    }

    @Test fun foulPlayStepperIsTheTargetsAttackStage() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("umbreon"), data).copy(moveId = "foulplay"))
        val base = buildState(i, data)
        // Umbreon's own Attack SP don't matter; the stepper (the target's Attack stage) does.
        assertEquals(base.result.rolls, buildState(i.copy(attacker = i.attacker.copy(sp = Stats(0, 32, 0, 0, 0, 0))), data).result.rolls)
        assertTrue(buildState(i.copy(attacker = i.attacker.copy(boost = 1)), data).result.max > base.result.max)
    }

    @Test fun multiHitUsesTheHitCount() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = d.attacker.copy(moveId = "scaleshot"))
        val s = buildState(i, data)
        assertEquals(HitRange(2, 5, 3), s.hitRange)
        assertEquals(3, s.hits)
        assertEquals(3, s.result.hits.size)
        val five = buildState(i.copy(attacker = i.attacker.copy(hits = 5)), data)
        assertEquals(5, five.hits)
        assertTrue(five.result.max > s.result.max)
        assertNull(buildState(d, data).hitRange)
        assertEquals(1, buildState(d, data).hits)
    }

    @Test fun weatherBallShowsItsResolvedTypeAndPower() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("pelipper"), data).copy(moveId = "weatherball"), field = Field(weather = Weather.RAIN))
        val s = buildState(i, data)
        assertEquals("weatherball", s.move.id)
        assertEquals("Water", s.move.type)
        assertEquals(100, s.move.power)
        assertEquals("Normal", buildState(i.copy(field = Field()), data).move.type)
    }

    @Test fun damageOfIsTheResultCardsPath() {
        val d = defaultInputs(data)
        assertEquals(buildState(d, data).result, damageOf(data, d))
        assertEquals(buildState(d, data).ko, koOf(damageOf(data, d), sitrus = true))
    }
```

In `feature/calc/CalcViewModelTest.kt`, append inside the class:

```kotlin
    @Test fun hitsStepperClampsAndAMoveChangeResetsIt() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onMove("scaleshot")
        assertEquals(3, vm.state.value!!.hits)
        repeat(5) { vm.onHits(1) }
        assertEquals(5, vm.state.value!!.hits)
        repeat(9) { vm.onHits(-1) }
        assertEquals(2, vm.state.value!!.hits)
        vm.onMove("earthquake")
        assertNull(vm.state.value!!.inputs.attacker.hits)
        vm.onHits(1) // a one-hit move has no hit count
        assertNull(vm.state.value!!.inputs.attacker.hits)
    }
```

In `feature/dex/MoveTextTest.kt`, in `notes()`, replace the Scale Shot line with:

```kotlin
        assertNull(calcSupportNote(data, garchomp, move("scaleshot"))) // special moves are supported since Release B
        assertEquals("The Damage Calc doesn't support this move yet.", calcSupportNote(data, data.speciesById.getValue("incineroar"), move("lowkick")))
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*" --tests "app.pokihelp.feature.dex.MoveTextTest"`
Expected: compilation fails (`hitRange`, `hits`, `damageOf`, `koOf`, `onHits`, `Side.hits` unresolved).

- [ ] **Step 3: Change `feature/calc/CalcLogic.kt`**

Imports: add `app.pokihelp.core.domain.damage.HitRange`, `…MULTI_HIT`, `…MoveDamage`, `…SPECIAL_MOVES`, `…TARGET_ATTACK`, `…calcMoveDamage`, `…koChanceHits`, `…offenseStat`, `…resolveMove`; remove `…DamageResult`, `…calcDamage`, `…koChance` if unused afterwards.

In `Side`, add the last field:

```kotlin
    val hits: Int? = null,           // multi-hit moves: the chosen hit count; null = the move's default
```

In `CalcUiState`, change `val result: DamageResult,` to `val result: MoveDamage,` and add after `maxSpTotal`:

```kotlin
    val hitRange: HitRange?, // null for one-hit moves; fixed two-hit moves have min == max, so the stepper shows only when min < max
    val hits: Int,
```

Delete the `FORMULA_MOVES` set and its KDoc. Replace `moveOptions` and `defaultMoveId`:

```kotlin
/** Damaging moves the species learns. basePower-0 moves (Low Kick, Heavy Slam...) are listed but unsupported. */
fun moveOptions(data: GameData, species: Species): List<MoveOption> =
    species.learnset.mapNotNull(data.movesById::get)
        .filter { it.category != "Status" }
        .map { MoveOption(it, supported = it.power > 0) }
        .sortedWith(compareBy({ !it.supported }, { it.move.name }))

/**
 * Strongest supported STAB move, preferring the category of the species' higher base attack stat (no preference on a tie); else the
 * strongest supported move. Special moves are never picked: their listed power does not rank them. Null when there is none (Ditto).
 */
fun defaultMoveId(data: GameData, species: Species): String? {
    val b = species.baseStats
    val preferred = if (b.atk > b.spa) "Physical" else if (b.spa > b.atk) "Special" else null
    return moveOptions(data, species).filter { it.supported && it.move.id !in SPECIAL_MOVES }.map { it.move }
        .sortedWith(compareBy({ it.type !in species.types }, { preferred != null && it.category != preferred }, { -it.power }, { it.name }))
        .firstOrNull()?.id
}
```

In `withSpecies`, add `hits = null,` after `boost = 0,`.

In `attackerBattler`, replace the stepper line:

```kotlin
    // The stepper is the stage of the stat the move attacks with (Def for Body Press); Foul Play's is the target's (see damageOf).
    if (side.boost != 0 && move.id !in TARGET_ATTACK) boosts[offenseStat(move)] = side.boost
```

Add after `defenderBattler`:

```kotlin
/** No ally in Singles: Helping Hand and Friend Guard are off there. */
fun calcField(inputs: CalcInputs): Field =
    if (inputs.field.doubles) inputs.field else inputs.field.copy(helpingHand = false, friendGuard = false)

/**
 * [attacker]'s move into the live defender, exactly as the result card shows it (one path for the card, the item strip, compare,
 * reverse calc and counters). [attacker] defaults to the live one. Foul Play's stepper is the target's Attack stage.
 */
fun damageOf(data: GameData, inputs: CalcInputs, attacker: Side = inputs.attacker): MoveDamage {
    val move = data.movesById.getValue(requireNotNull(attacker.moveId) { "the attacker always has a move" })
    val d = inputs.defender
    var defender = defenderBattler(data, d)
    if (move.id in TARGET_ATTACK && attacker.boost != 0) defender = defender.copy(boosts = mapOf(Stat.ATK to attacker.boost.coerceIn(-6, 6)))
    return calcMoveDamage(attackerBattler(data, attacker, move, d.intimidate), defender, move, calcField(inputs), data.typeChart, attacker.hits)
}

/** KO chance of one use of [damage], looking [maxUses] uses ahead. */
fun koOf(damage: MoveDamage, sitrus: Boolean, maxUses: Int = MAX_HITS): KoResult? =
    koChanceHits(damage.hits.map { it.rolls }, damage.defenderHp, maxUses, sitrus)
```

In `buildState`, replace everything from `val move = data.movesById…` through the `return CalcUiState(` call with:

```kotlin
    val raw = data.movesById.getValue(requireNotNull(a.moveId) { "the attacker always has a move" })
    val defender = defenderBattler(data, d)
    val sitrus = d.item == "sitrusberry"
    fun run(item: String?): Pair<MoveDamage, KoResult?> {
        val r = damageOf(data, inputs, a.copy(item = item))
        return r to koOf(r, sitrus)
    }
    val (result, ko) = run(a.item)
    val immune = result.effectiveness == 0.0
    val strip = if (aSpecies.isMega) emptyList() else stripItems(physical(raw)).map { id ->
        val (r, k) = run(id)
        ItemOption(id, itemName(data, id), r.minPercent, r.maxPercent, shortVerdict(k, immune))
    }
    // Display only (Weather Ball in Rain reads "Water · 100 BP"); the engine always gets the data move.
    val move = resolveMove(raw, attackerBattler(data, a, raw, d.intimidate), defender, calcField(inputs))
    return CalcUiState(
        inputs = inputs,
        attacker = SideView(aSpecies, statsOf(data, a, aSpecies), itemName(data, a.item)),
        defender = SideView(dSpecies, defender.stats, itemName(data, d.item)),
        move = move,
        moves = moveOptions(data, aSpecies),
        result = result,
        ko = ko,
        verdict = verdictOf(ko, immune),
        sentence = koSentence(dSpecies.name, move.name, ko, immune, sitrus),
        sitrus = sitrus,
        itemStrip = strip,
        items = CALC_ITEMS.map { ItemChoice(it, itemName(data, it)) },
        roster = roster,
        attackerRoster = attackers,
        canSwap = d.moveId != null,
        maxSpTotal = data.rules.maxSpTotal,
        hitRange = MULTI_HIT[raw.id],
        hits = result.hits.size,
    )
}
```

(Delete the old `val field = …` line in `buildState`: `calcField` replaces it.)

- [ ] **Step 4: Add `onHits` to `feature/calc/CalcViewModel.kt`**

In `CalcActions`, add `fun onHits(delta: Int) {}` after `onBoost`. In the view model, replace `onMove`'s last line and add `onHits`:

```kotlin
    override fun onMove(id: String) {
        if (_state.value?.moves?.none { it.move.id == id && it.supported } != false) return
        editSide(CalcSide.ATTACKER) { it.copy(moveId = id, hits = null) }
    }

    override fun onHits(delta: Int) {
        val range = _state.value?.hitRange ?: return
        editSide(CalcSide.ATTACKER) { it.copy(hits = ((it.hits ?: range.default) + delta).coerceIn(range.min, range.max)) }
    }
```

- [ ] **Step 5: Keep the result card compiling**

In `feature/calc/CalcResultCard.kt`, change `private fun HpRollBar(r: DamageResult, sitrus: Boolean)` to `private fun HpRollBar(r: MoveDamage, sitrus: Boolean)` and the import `…damage.DamageResult` to `…damage.MoveDamage`. It reads only `min`, `max` and `defenderHp`, which `MoveDamage` has.

- [ ] **Step 6: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*" --tests "app.pokihelp.feature.dex.*" --tests "app.pokihelp.feature.home.*" --tests "app.pokihelp.feature.teams.*"`
Expected: PASS. (`HomeViewModel` reads `s.result.minPercent`/`maxPercent`, which `MoveDamage` has.)

- [ ] **Step 7: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/calc app/src/test/java/app/pokihelp/feature
git commit -m "Support all 23 special moves in the calc, with a hit count and one shared damage path

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Field presets, Trick Room, the speed line and compare (logic)

**Files:**
- Create: `feature/calc/FieldPresets.kt`
- Modify: `feature/calc/CalcLogic.kt`, `feature/calc/CalcViewModel.kt`, `feature/calc/LastCalc.kt`, `feature/calc/CalcControls.kt` (`fieldSummary`)
- Test: `feature/calc/FieldPresetsTest.kt` (create), `feature/calc/CalcLogicTest.kt`, `feature/calc/CalcViewModelTest.kt`, `feature/calc/LastCalcTest.kt`, `feature/calc/CalcControlsTest.kt`

**Interfaces:**
- Consumes: Task 3 `damageOf`, `koOf`, `buildState`.
- Produces:
  - `CalcInputs.trickRoom: Boolean = false`, `CalcInputs.compare: Side? = null` (both serialized).
  - `enum class FieldPreset(val label: String)` with `SUN, RAIN, SAND, SNOW, ELECTRIC, GRASSY, PSYCHIC, MISTY, TAILWIND, TRICK_ROOM, SCREENS`; `fun presetOn(inputs: CalcInputs, p: FieldPreset): Boolean`; `fun togglePreset(inputs: CalcInputs, p: FieldPreset): CalcInputs`; `fun clearField(inputs: CalcInputs): CalcInputs`.
  - `fun speedLine(attacker: String, attackerSpe: Int, defender: String, defenderSpe: Int, priority: Int, tailwind: Boolean, trickRoom: Boolean): String`; `CalcUiState.speedLine: String`.
  - `data class CompareLine(val label: String, val attacker: String, val move: String, val range: String, val badge: String, val kind: VerdictKind)`; `CalcUiState.compare: List<CompareLine>?` (A then B; null when off).
  - `fun withKnownIds(inputs: CalcInputs, data: GameData): CalcInputs?`, `fun knownInputs(inputs: CalcInputs, data: GameData): CalcInputs?`.
  - `fun fieldSummary(field: Field, tailwind: Boolean, trickRoom: Boolean = false): String`.
  - `CalcActions.onPreset(p: FieldPreset)`, `onClearField()`, `onTrickRoom(on: Boolean)`, `onCompare()`, `onSwapCompare()`, `onCloseCompare()`.

- [ ] **Step 1: Write the failing tests**

Create `feature/calc/FieldPresetsTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldPresetsTest {
    private val base = defaultInputs(RealData.data)

    @Test fun weatherPresetsReplaceEachOtherAndToggleOff() {
        val sun = togglePreset(base, FieldPreset.SUN)
        assertEquals(Weather.SUN, sun.field.weather)
        assertTrue(presetOn(sun, FieldPreset.SUN))
        val rain = togglePreset(sun, FieldPreset.RAIN)
        assertEquals(Weather.RAIN, rain.field.weather)
        assertFalse(presetOn(rain, FieldPreset.SUN))
        assertEquals(Weather.NONE, togglePreset(rain, FieldPreset.RAIN).field.weather)
    }

    @Test fun terrainScreensTailwindAndTrickRoom() {
        val psychic = togglePreset(togglePreset(base, FieldPreset.SUN), FieldPreset.PSYCHIC)
        assertEquals(Terrain.PSYCHIC, psychic.field.terrain)
        assertEquals(Weather.SUN, psychic.field.weather) // a terrain leaves the weather alone
        val screens = togglePreset(base, FieldPreset.SCREENS)
        assertTrue(screens.field.reflect && screens.field.lightScreen)
        assertFalse(togglePreset(screens, FieldPreset.SCREENS).field.reflect)
        assertFalse(presetOn(base.copy(field = base.field.copy(reflect = true)), FieldPreset.SCREENS)) // both screens, not one
        assertTrue(togglePreset(base, FieldPreset.TAILWIND).tailwind)
        assertTrue(togglePreset(base, FieldPreset.TRICK_ROOM).trickRoom)
        assertFalse(togglePreset(togglePreset(base, FieldPreset.TRICK_ROOM), FieldPreset.TRICK_ROOM).trickRoom)
    }

    @Test fun clearAllKeepsTheFormat() {
        val busy = base.copy(field = Field(doubles = false, weather = Weather.SUN, crit = true), tailwind = true, trickRoom = true)
        assertEquals(base.copy(field = Field(doubles = false)), clearField(busy))
    }
}
```

Append to `CalcLogicTest` (imports: `app.pokihelp.core.domain.damage.badgeText` if missing):

```kotlin
    @Test fun speedLineReadsTurnOrder() {
        assertEquals("Garchomp moves first: 169 vs 80 Speed.", speedLine("Garchomp", 169, "Incineroar", 80, 0, false, false))
        assertEquals("Incineroar moves first: 80 vs 169 Speed in Trick Room.", speedLine("Garchomp", 169, "Incineroar", 80, 0, false, true))
        assertEquals("Garchomp moves first: 160 vs 100 Speed.", speedLine("Garchomp", 80, "Incineroar", 100, 0, true, false))
        assertEquals("Speed tie at 100.", speedLine("Garchomp", 100, "Incineroar", 100, 0, false, false))
        assertEquals("Garchomp moves first: priority move.", speedLine("Garchomp", 50, "Incineroar", 100, 1, false, true))
        assertEquals("Garchomp moves last: negative priority.", speedLine("Garchomp", 200, "Incineroar", 100, -3, false, false))
    }

    @Test fun stateCarriesTheSpeedLine() {
        // Garchomp 32 Spe SP, Adamant (neutral Spe): 154. Incineroar 0 Spe SP, Impish: 80.
        assertEquals("Garchomp moves first: 154 vs 80 Speed.", buildState(defaultInputs(data), data).speedLine)
        assertEquals("Incineroar moves first: 80 vs 154 Speed in Trick Room.", buildState(defaultInputs(data).copy(trickRoom = true), data).speedLine)
    }

    @Test fun compareShowsThePinnedAttackerAndTheLiveOneAgainstTheSameDefender() {
        val d = defaultInputs(data)
        val alone = buildState(d, data)
        assertNull(alone.compare)
        val s = buildState(d.copy(compare = d.attacker, attacker = d.attacker.copy(moveId = "dragonclaw")), data)
        val (a, b) = s.compare!!
        assertEquals(
            CompareLine("A", "Garchomp", "Earthquake", formatRange(alone.result.minPercent, alone.result.maxPercent), badgeText(alone.ko), alone.verdict.kind),
            a,
        )
        assertEquals(
            CompareLine("B", "Garchomp", "Dragon Claw", formatRange(s.result.minPercent, s.result.maxPercent), badgeText(s.ko), s.verdict.kind),
            b,
        )
    }
```

Append to `CalcViewModelTest` (import `app.pokihelp.core.domain.damage.Weather` if missing):

```kotlin
    @Test fun presetsKeepTheFormat() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onPreset(FieldPreset.SUN)
        vm.onPreset(FieldPreset.TRICK_ROOM)
        assertEquals(Weather.SUN, vm.state.value!!.inputs.field.weather)
        assertTrue(vm.state.value!!.inputs.trickRoom)
        vm.onClearField()
        assertEquals(Field(doubles = true), vm.state.value!!.inputs.field)
        assertFalse(vm.state.value!!.inputs.trickRoom)
        vm.onTrickRoom(true)
        assertTrue(vm.state.value!!.inputs.trickRoom)
    }

    @Test fun compareSwapAndClose() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onCompare()
        vm.onMove("dragonclaw")
        assertEquals("earthquake", vm.state.value!!.inputs.compare!!.moveId)
        assertEquals(2, vm.state.value!!.compare!!.size)
        vm.onSwapCompare()
        assertEquals("earthquake", vm.state.value!!.inputs.attacker.moveId)
        assertEquals("dragonclaw", vm.state.value!!.inputs.compare!!.moveId)
        vm.onCloseCompare()
        assertNull(vm.state.value!!.inputs.compare)
        assertNull(vm.state.value!!.compare)
    }
```

Append to `LastCalcTest` (it already has a `roundTrip` helper; if not, add `private fun roundTrip(i: CalcInputs) = decodeLastCalc(encodeLastCalc(i), data)`):

```kotlin
    @Test fun trickRoomAndCompareRoundTrip() {
        val i = base.copy(trickRoom = true, compare = base.attacker.copy(moveId = "dragonclaw"))
        assertEquals(i, decodeLastCalc(encodeLastCalc(i), data))
    }

    @Test fun aCompareSideTheDataLostIsDroppedAlone() {
        assertEquals(base, decodeLastCalc(encodeLastCalc(base.copy(compare = base.attacker.copy(speciesId = "notamon"))), data))
        assertNull(withKnownIds(base.copy(defender = base.defender.copy(item = "notanitem")), data))
    }
```

Append to `CalcControlsTest`:

```kotlin
    @Test fun fieldSummaryNamesTrickRoom() {
        assertEquals("Doubles · Tailwind · Trick Room", fieldSummary(Field(), tailwind = true, trickRoom = true))
    }
```

(If the existing `fieldSummary` test shows another order for Tailwind, keep that order and put "Trick Room" right after "Tailwind".)

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*"`
Expected: compilation fails (`FieldPreset`, `trickRoom`, `compare`, `speedLine`, `CompareLine`, `withKnownIds` unresolved).

- [ ] **Step 3: Extend `CalcInputs` and `CalcUiState` in `CalcLogic.kt`**

Replace `CalcInputs`:

```kotlin
@Serializable
data class CalcInputs(
    val attacker: Side,
    val defender: Side,
    val field: Field = Field(),
    val tailwind: Boolean = false,  // the attacker's side; drives the speed line only
    val trickRoom: Boolean = false, // drives the speed line only
    val compare: Side? = null,      // Compare: the pinned attacker A; the live attacker is B
)
```

Add next to `Verdict`:

```kotlin
/** One side of Compare: who attacks with what, and the result against the live defender. */
data class CompareLine(val label: String, val attacker: String, val move: String, val range: String, val badge: String, val kind: VerdictKind)
```

Add to `CalcUiState`, after `hits`:

```kotlin
    val speedLine: String,
    val compare: List<CompareLine>?,
```

Add after `koSentence`:

```kotlin
/**
 * Who moves first, for the result card (spec ruling 12). Tailwind is the attacker's side and exactly x2, as Stat tiers'
 * effectiveSpeed; Trick Room reverses; a priority move always goes first; the defender's move is taken as priority 0.
 */
fun speedLine(attacker: String, attackerSpe: Int, defender: String, defenderSpe: Int, priority: Int, tailwind: Boolean, trickRoom: Boolean): String {
    if (priority > 0) return "$attacker moves first: priority move."
    if (priority < 0) return "$attacker moves last: negative priority."
    val a = if (tailwind) attackerSpe * 2 else attackerSpe
    val room = if (trickRoom) " in Trick Room" else ""
    return when {
        a == defenderSpe -> "Speed tie at $a$room."
        (a > defenderSpe) != trickRoom -> "$attacker moves first: $a vs $defenderSpe Speed$room."
        else -> "$defender moves first: $defenderSpe vs $a Speed$room."
    }
}
```

In `buildState`, add before `return CalcUiState(`:

```kotlin
    fun compareLine(label: String, side: Side): CompareLine {
        val r = damageOf(data, inputs, side)
        val k = koOf(r, sitrus)
        return CompareLine(
            label, data.speciesById.getValue(side.speciesId).name, data.movesById.getValue(side.moveId!!).name,
            formatRange(r.minPercent, r.maxPercent), badgeText(k), verdictOf(k, r.effectiveness == 0.0).kind,
        )
    }
```

and add at the end of the `CalcUiState(` call:

```kotlin
        speedLine = speedLine(aSpecies.name, statsOf(data, a, aSpecies).spe, dSpecies.name, defender.stats.spe, raw.priority, inputs.tailwind, inputs.trickRoom),
        compare = inputs.compare?.let { listOf(compareLine("A", it), compareLine("B", a)) },
```

Import `app.pokihelp.core.domain.damage.badgeText`.

- [ ] **Step 4: Create `feature/calc/FieldPresets.kt`**

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather

/** One-tap field setups (spec 3). Weathers replace each other, as do terrains; Screens is Reflect plus Light Screen. */
enum class FieldPreset(val label: String) {
    SUN("Sun"), RAIN("Rain"), SAND("Sand"), SNOW("Snow"),
    ELECTRIC("Electric Terrain"), GRASSY("Grassy Terrain"), PSYCHIC("Psychic Terrain"), MISTY("Misty Terrain"),
    TAILWIND("Tailwind"), TRICK_ROOM("Trick Room"), SCREENS("Screens"),
}

private fun weatherOf(p: FieldPreset): Weather? = when (p) {
    FieldPreset.SUN -> Weather.SUN
    FieldPreset.RAIN -> Weather.RAIN
    FieldPreset.SAND -> Weather.SAND
    FieldPreset.SNOW -> Weather.SNOW
    else -> null
}

private fun terrainOf(p: FieldPreset): Terrain? = when (p) {
    FieldPreset.ELECTRIC -> Terrain.ELECTRIC
    FieldPreset.GRASSY -> Terrain.GRASSY
    FieldPreset.PSYCHIC -> Terrain.PSYCHIC
    FieldPreset.MISTY -> Terrain.MISTY
    else -> null
}

/** The field already matches [p], so its chip shows as selected. */
fun presetOn(inputs: CalcInputs, p: FieldPreset): Boolean {
    val f = inputs.field
    return when (p) {
        FieldPreset.TAILWIND -> inputs.tailwind
        FieldPreset.TRICK_ROOM -> inputs.trickRoom
        FieldPreset.SCREENS -> f.reflect && f.lightScreen
        else -> weatherOf(p)?.let { it == f.weather } ?: (terrainOf(p) == f.terrain)
    }
}

/** Turns [p] on, or off when it is already on. */
fun togglePreset(inputs: CalcInputs, p: FieldPreset): CalcInputs {
    val on = presetOn(inputs, p)
    val f = inputs.field
    val weather = weatherOf(p)
    val terrain = terrainOf(p)
    return when {
        p == FieldPreset.TAILWIND -> inputs.copy(tailwind = !on)
        p == FieldPreset.TRICK_ROOM -> inputs.copy(trickRoom = !on)
        p == FieldPreset.SCREENS -> inputs.copy(field = f.copy(reflect = !on, lightScreen = !on))
        weather != null -> inputs.copy(field = f.copy(weather = if (on) Weather.NONE else weather))
        terrain != null -> inputs.copy(field = f.copy(terrain = if (on) Terrain.NONE else terrain))
        else -> inputs
    }
}

/** "Clear all": a fresh field in the same format, no Tailwind, no Trick Room. */
fun clearField(inputs: CalcInputs): CalcInputs = inputs.copy(field = Field(doubles = inputs.field.doubles), tailwind = false, trickRoom = false)
```

- [ ] **Step 5: Check compare sides on restore in `feature/calc/LastCalc.kt`**

Replace `decodeLastCalc` (keep its KDoc) and its private id checks with:

```kotlin
fun decodeLastCalc(json: String?, data: GameData): CalcInputs? =
    json?.let { runCatching { lastCalcJson.decodeFromString(CalcInputs.serializer(), it) }.getOrNull() }?.let { knownInputs(it, data) }

private fun known(s: Side, data: GameData) = s.speciesId in data.speciesById &&
    (s.moveId == null || s.moveId in data.movesById) && (s.item == null || s.item in data.itemsById)

/** [inputs] when every id the calc needs still exists (a gone compare side is dropped alone); else null. Ids only, so it is cheap. */
fun withKnownIds(inputs: CalcInputs, data: GameData): CalcInputs? {
    if (inputs.attacker.moveId == null || !known(inputs.attacker, data) || !known(inputs.defender, data)) return null
    val compare = inputs.compare
    return if (compare != null && (compare.moveId == null || !known(compare, data))) inputs.copy(compare = null) else inputs
}

/** [withKnownIds] plus a full build, which also rejects what ids can't show, such as SP outside the current rules. */
fun knownInputs(inputs: CalcInputs, data: GameData): CalcInputs? =
    withKnownIds(inputs, data)?.takeIf { runCatching { buildState(it, data) }.isSuccess }
```

Keep every check the old `decodeLastCalc` made (read it first); `known` must cover them all, or `knownInputs`' full build does. `LastCalcTest`'s existing cases must still pass unchanged.

- [ ] **Step 6: Trick Room in `fieldSummary` (`CalcControls.kt`)**

Change the signature to `fun fieldSummary(field: Field, tailwind: Boolean, trickRoom: Boolean = false): String` and add `if (trickRoom) add("Trick Room")` right after the Tailwind entry.

- [ ] **Step 7: View model actions (`CalcViewModel.kt`)**

In `CalcActions`, add:

```kotlin
    fun onPreset(p: FieldPreset) {}
    fun onClearField() {}
    fun onTrickRoom(on: Boolean) {}
    fun onCompare() {}
    fun onSwapCompare() {}
    fun onCloseCompare() {}
```

In the view model, add:

```kotlin
    override fun onPreset(p: FieldPreset) = edit { togglePreset(it, p) }
    override fun onClearField() = edit(::clearField)
    override fun onTrickRoom(on: Boolean) = edit { it.copy(trickRoom = on) }
    override fun onCompare() = edit { it.copy(compare = it.attacker) }
    override fun onSwapCompare() = edit { i -> i.compare?.let { i.copy(attacker = it, compare = i.attacker) } ?: i }
    override fun onCloseCompare() = edit { it.copy(compare = null) }
```

- [ ] **Step 8: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*" --tests "app.pokihelp.feature.home.*"`
Expected: PASS.

- [ ] **Step 9: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/calc app/src/test/java/app/pokihelp/feature/calc
git commit -m "Add field presets, Trick Room, a who-moves-first line and compare to the calc logic

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Saved calcs and history (storage and view model)

**Files:**
- Create: `feature/calc/SavedCalcs.kt`
- Modify: `core/data/Preferences.kt`, `feature/calc/CalcViewModel.kt`, `feature/calc/CalcScreen.kt` (view-model factory only)
- Test: `feature/calc/SavedCalcsTest.kt` (create), `core/data/PreferencesHomeTest.kt`, `feature/calc/CalcViewModelTest.kt`

**Interfaces:**
- Consumes: Task 4 `withKnownIds`, `knownInputs`; `itemName` (existing).
- Produces:
  - `const val MAX_SAVED_CALCS = 100`, `const val MAX_HISTORY = 30`, `const val SAVE_CALC_FAILED = "Couldn't save the calc. Try again."`.
  - `@Serializable data class SavedCalc(val id: String, val savedAt: Long, val inputs: CalcInputs)`, `data class SavedCalcList(val entries: List<SavedCalc> = emptyList(), val unreadable: List<JsonElement> = emptyList())`, `enum class SaveOutcome { SAVED, DUPLICATE, FULL }`, `data class SavedCalcRow(val id: String, val title: String, val subtitle: String, val inputs: CalcInputs)`.
  - `fun decodeSavedCalcs(raw: String?): SavedCalcList?`, `fun encodeSavedCalcs(list: SavedCalcList): String`, `fun addSaved(list: SavedCalcList, entry: SavedCalc): Pair<SavedCalcList, SaveOutcome>`, `fun pushHistory(list: SavedCalcList, entry: SavedCalc): SavedCalcList`, `fun savedRows(list: SavedCalcList?, data: GameData): List<SavedCalcRow>`, `fun calcTitle(i: CalcInputs, data: GameData): String`, `fun calcSubtitle(i: CalcInputs, data: GameData): String`.
  - `Preferences.savedCalcs: Flow<String?>`, `Preferences.calcHistory: Flow<String?>`, `suspend fun updateSavedCalcs(change: (String?) -> String?)`, `suspend fun updateCalcHistory(change: (String?) -> String?)`.
  - `CalcViewModel` constructor gains `savedCalcs`, `updateSavedCalcs`, `calcHistory`, `updateCalcHistory`, `now`, `newId` (all defaulted, after the existing four); `val saved: StateFlow<List<SavedCalcRow>>`, `val history: StateFlow<List<SavedCalcRow>>`, `val messages: Flow<String>`, `fun deleteSaved(id: String, onDeleted: (SavedCalc, Int) -> Unit)`, `fun restoreSaved(entry: SavedCalc, index: Int)`; `CalcActions.onSave()`, `onLoad(inputs: CalcInputs)`, `onClearHistory()`.

- [ ] **Step 1: Write the failing tests**

Create `feature/calc/SavedCalcsTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedCalcsTest {
    private val data = RealData.data
    private val inputs = defaultInputs(data)
    private fun entry(id: String, i: CalcInputs = inputs) = SavedCalc(id, 1L, i)

    @Test fun roundTripKeepsUnreadableEntries() {
        val raw = "[{\"broken\":true}," + encodeSavedCalcs(SavedCalcList(listOf(entry("a")))).removePrefix("[")
        val list = decodeSavedCalcs(raw)!!
        assertEquals(listOf(entry("a")), list.entries)
        assertEquals(1, list.unreadable.size)
        assertEquals(list, decodeSavedCalcs(encodeSavedCalcs(list)))
    }

    @Test fun notAnArrayIsNullAndNothingIsEmpty() {
        assertNull(decodeSavedCalcs("{}"))
        assertNull(decodeSavedCalcs("garbage"))
        assertEquals(SavedCalcList(), decodeSavedCalcs(null))
    }

    @Test fun addSavedRefusesDuplicatesAndAFullList() {
        val (one, first) = addSaved(SavedCalcList(), entry("a"))
        assertEquals(SaveOutcome.SAVED, first)
        assertEquals(SaveOutcome.DUPLICATE, addSaved(one, entry("b")).second)
        val other = inputs.copy(trickRoom = true)
        val (two, _) = addSaved(one, entry("b", other))
        assertEquals(listOf("b", "a"), two.entries.map { it.id }) // newest first
        val full = SavedCalcList(List(MAX_SAVED_CALCS) { entry("x$it") })
        assertEquals(SaveOutcome.FULL, addSaved(full, entry("new", other)).second)
    }

    @Test fun historyKeepsOneEntryPerMatchupAndCaps() {
        var h = SavedCalcList()
        h = pushHistory(h, entry("1"))
        h = pushHistory(h, entry("2", inputs.copy(attacker = inputs.attacker.copy(boost = 2))))
        assertEquals(listOf("2"), h.entries.map { it.id })
        h = pushHistory(h, entry("3", inputs.copy(attacker = inputs.attacker.copy(moveId = "dragonclaw"))))
        assertEquals(listOf("3", "2"), h.entries.map { it.id })
        repeat(40) { n -> h = pushHistory(h, entry("d$n", inputs.copy(defender = inputs.defender.copy(speciesId = data.species[n].id)))) }
        assertEquals(MAX_HISTORY, h.entries.size)
    }

    @Test fun rowsHideCalcsTheDataLostAndReadPlainly() {
        val gone = entry("gone", inputs.copy(defender = inputs.defender.copy(speciesId = "notamon")))
        val rows = savedRows(SavedCalcList(listOf(entry("a"), gone)), data)
        assertEquals(listOf("a"), rows.map { it.id })
        assertEquals("Garchomp Earthquake vs Incineroar", rows.single().title)
        assertEquals("Adamant · Life Orb → Impish · Sitrus Berry", rows.single().subtitle)
        assertEquals(emptyList<SavedCalcRow>(), savedRows(null, data))
    }
}
```

Append to `core/data/PreferencesHomeTest.kt` (it already imports `runBlocking`, `first`, `assertEquals`, `assertNull` and `MemoryPrefsStore`; add any that are missing):

```kotlin
    @Test fun savedCalcsAndHistoryUpdateInOneEdit() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.savedCalcs.first())
        p.updateSavedCalcs { (it ?: "") + "a" }
        p.updateSavedCalcs { (it ?: "") + "b" }
        assertEquals("ab", p.savedCalcs.first())
        p.updateSavedCalcs { null } // null leaves the value alone
        assertEquals("ab", p.savedCalcs.first())
        assertNull(p.calcHistory.first())
        p.updateCalcHistory { "[]" }
        assertEquals("[]", p.calcHistory.first())
    }
```

Append to `CalcViewModelTest` (imports: `kotlinx.coroutines.launch`, `kotlinx.coroutines.flow.MutableStateFlow`, `kotlinx.coroutines.test.advanceTimeBy` if missing):

```kotlin
    /** An in-memory string store with the same read-change-write contract as Preferences.updateSavedCalcs. */
    private class FakeList(start: String? = null) {
        val flow = MutableStateFlow(start)
        suspend fun update(change: (String?) -> String?) { change(flow.value)?.let { flow.value = it } }
    }

    private var ids = 0
    private fun savingVm(saved: FakeList, history: FakeList = FakeList()) = CalcViewModel(
        data, flowOf(BattleFormat.DOUBLES),
        savedCalcs = saved.flow, updateSavedCalcs = saved::update,
        calcHistory = history.flow, updateCalcHistory = history::update,
        now = { 42L }, newId = { "id${ids++}" },
    )

    @Test fun saveAddsOnceAndLoadKeepsTheFormat() = runTest(dispatcher) {
        val vm = savingVm(FakeList())
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        runCurrent()
        vm.onSave(); runCurrent()
        vm.onSave(); runCurrent()
        assertEquals(listOf("Calc saved", "Already saved"), messages)
        val row = vm.saved.value.single()
        assertEquals("Garchomp Earthquake vs Incineroar", row.title)
        vm.onMove("dragonclaw")
        vm.onLoad(row.inputs.copy(field = row.inputs.field.copy(doubles = false)))
        assertEquals("earthquake", vm.state.value!!.inputs.attacker.moveId)
        assertTrue(vm.state.value!!.inputs.field.doubles) // the app's format wins
    }

    @Test fun settledEditsGoToHistoryOncePerMatchup() = runTest(dispatcher) {
        val vm = savingVm(FakeList(), FakeList())
        runCurrent()
        vm.onBoost(1); advanceTimeBy(600); runCurrent()
        vm.onBoost(1); advanceTimeBy(600); runCurrent()
        assertEquals(1, vm.history.value.size)
        vm.onMove("dragonclaw"); advanceTimeBy(600); runCurrent()
        assertEquals(listOf("Garchomp Dragon Claw vs Incineroar", "Garchomp Earthquake vs Incineroar"), vm.history.value.map { it.title })
        vm.onClearHistory(); runCurrent()
        assertTrue(vm.history.value.isEmpty())
    }

    @Test fun deleteThenUndo() = runTest(dispatcher) {
        val vm = savingVm(FakeList())
        runCurrent()
        vm.onSave(); runCurrent()
        var undo: Pair<SavedCalc, Int>? = null
        vm.deleteSaved(vm.saved.value.single().id) { e, i -> undo = e to i }
        runCurrent()
        assertTrue(vm.saved.value.isEmpty())
        vm.restoreSaved(undo!!.first, undo!!.second); runCurrent()
        assertEquals(1, vm.saved.value.size)
    }

    @Test fun anUnreadableSavedListIsNeverOverwritten() = runTest(dispatcher) {
        val saved = FakeList("not json")
        val vm = savingVm(saved)
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        runCurrent()
        vm.onSave(); runCurrent()
        assertEquals("not json", saved.flow.value)
        assertEquals(listOf(SAVE_CALC_FAILED), messages)
    }
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*" --tests "app.pokihelp.core.data.PreferencesHomeTest"`
Expected: compilation fails (`SavedCalc`, `savedCalcs`, `onSave` unresolved).

- [ ] **Step 3: Create `feature/calc/SavedCalcs.kt`**

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

const val MAX_SAVED_CALCS = 100
const val MAX_HISTORY = 30
const val SAVE_CALC_FAILED = "Couldn't save the calc. Try again."

/** One saved or recent calc (spec 2). No name: the title comes from the inputs, so a data update renames it correctly. */
@Serializable
data class SavedCalc(val id: String, val savedAt: Long, val inputs: CalcInputs)

/** Readable entries, newest first, plus raw entries this version can't read (kept, so a save never destroys them). */
data class SavedCalcList(val entries: List<SavedCalc> = emptyList(), val unreadable: List<JsonElement> = emptyList())

enum class SaveOutcome { SAVED, DUPLICATE, FULL }

/** A row on the Saved tab. */
data class SavedCalcRow(val id: String, val title: String, val subtitle: String, val inputs: CalcInputs)

// Own Json, as LastCalc: defaults are written so a later change of a default never changes what a saved calc means.
private val savedJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Null when the stored text is not a JSON array: the caller must not write then (never overwrite what we failed to read). */
fun decodeSavedCalcs(raw: String?): SavedCalcList? {
    if (raw == null) return SavedCalcList()
    val array = runCatching { savedJson.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
    val decoded = array.map { it to runCatching { savedJson.decodeFromJsonElement(SavedCalc.serializer(), it) }.getOrNull() }
    return SavedCalcList(decoded.mapNotNull { it.second }, decoded.filter { it.second == null }.map { it.first })
}

fun encodeSavedCalcs(list: SavedCalcList): String = savedJson.encodeToString(
    JsonArray.serializer(),
    JsonArray(list.entries.map { savedJson.encodeToJsonElement(SavedCalc.serializer(), it) } + list.unreadable),
)

/** [entry] on top, unless the same inputs are saved already or the list is full (unreadable entries count toward the cap). */
fun addSaved(list: SavedCalcList, entry: SavedCalc): Pair<SavedCalcList, SaveOutcome> = when {
    list.entries.any { it.inputs == entry.inputs } -> list to SaveOutcome.DUPLICATE
    list.entries.size + list.unreadable.size >= MAX_SAVED_CALCS -> list to SaveOutcome.FULL
    else -> list.copy(entries = listOf(entry) + list.entries) to SaveOutcome.SAVED
}

/** Attacker, move and defender: what makes two history entries the same calc. */
private fun matchup(i: CalcInputs) = Triple(i.attacker.speciesId, i.attacker.moveId, i.defender.speciesId)

/** [entry] on top; an older entry with the same matchup goes; at most [MAX_HISTORY]. Unreadable history is dropped: it is disposable. */
fun pushHistory(list: SavedCalcList, entry: SavedCalc): SavedCalcList =
    SavedCalcList((listOf(entry) + list.entries.filter { matchup(it.inputs) != matchup(entry.inputs) }).take(MAX_HISTORY))

/** Rows for the entries whose ids the data still has (ids only, cheap); the rest stay stored but hidden. */
fun savedRows(list: SavedCalcList?, data: GameData): List<SavedCalcRow> = list?.entries.orEmpty().mapNotNull { e ->
    withKnownIds(e.inputs, data)?.let { SavedCalcRow(e.id, calcTitle(it, data), calcSubtitle(it, data), it) }
}

/** "Garchomp Earthquake vs Incineroar". */
fun calcTitle(i: CalcInputs, data: GameData): String =
    "${data.speciesById.getValue(i.attacker.speciesId).name} ${data.movesById.getValue(i.attacker.moveId!!).name} vs " +
        data.speciesById.getValue(i.defender.speciesId).name

/** "Adamant · Life Orb → Impish · Sitrus Berry". */
fun calcSubtitle(i: CalcInputs, data: GameData): String =
    "${i.attacker.nature.displayName} · ${itemName(data, i.attacker.item)} → ${i.defender.nature.displayName} · ${itemName(data, i.defender.item)}"
```

- [ ] **Step 4: Storage in `core/data/Preferences.kt`**

Add keys next to `lastCalcKey`:

```kotlin
    private val savedCalcsKey = stringPreferencesKey("saved_calcs")
    private val calcHistoryKey = stringPreferencesKey("calc_history")
```

Add after `lastCalc`:

```kotlin
    /** Saved calcs and calc history as JSON arrays (see feature/calc/SavedCalcs.kt); null when none. */
    val savedCalcs: Flow<String?> = store.data.map { it[savedCalcsKey] }.distinctUntilChanged()
    val calcHistory: Flow<String?> = store.data.map { it[calcHistoryKey] }.distinctUntilChanged()
```

Add after `setLastCalc`:

```kotlin
    /** Read-change-write in one edit, so two quick saves never lose one. [change] returns null to leave the value alone. */
    suspend fun updateSavedCalcs(change: (String?) -> String?) { store.edit { p -> change(p[savedCalcsKey])?.let { p[savedCalcsKey] = it } } }
    suspend fun updateCalcHistory(change: (String?) -> String?) { store.edit { p -> change(p[calcHistoryKey])?.let { p[calcHistoryKey] = it } } }
```

- [ ] **Step 5: View model (`feature/calc/CalcViewModel.kt`)**

Imports: `kotlinx.coroutines.channels.Channel`, `kotlinx.coroutines.flow.SharingStarted`, `kotlinx.coroutines.flow.receiveAsFlow`, `kotlinx.coroutines.flow.stateIn`, `java.util.UUID`.

In `CalcActions`, add:

```kotlin
    fun onSave() {}
    fun onLoad(inputs: CalcInputs) {}
    fun onClearHistory() {}
```

Replace the constructor header with (the first four parameters keep their order, so existing callers and tests compile unchanged):

```kotlin
class CalcViewModel(
    private val data: GameData,
    format: Flow<BattleFormat>,
    savedCalc: Flow<String?> = flowOf(null),
    private val saveCalc: suspend (String) -> Unit = {},
    savedCalcs: Flow<String?> = flowOf(null),
    private val updateSavedCalcs: suspend ((String?) -> String?) -> Unit = {},
    calcHistory: Flow<String?> = flowOf(null),
    private val updateCalcHistory: suspend ((String?) -> String?) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel(), CalcActions {
```

Add after `val state`:

```kotlin
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val saved: StateFlow<List<SavedCalcRow>> = savedCalcs.catch { emit(null) }.map { savedRows(decodeSavedCalcs(it), data) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history: StateFlow<List<SavedCalcRow>> = calcHistory.catch { emit(null) }.map { savedRows(decodeSavedCalcs(it), data) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
```

In `init`, replace the `.onEach { i -> … }` block of the debounced save with:

```kotlin
            .onEach { i ->
                try { saveCalc(encodeLastCalc(i)) } catch (e: IOException) { /* only Home's shortcut is lost */ }
                try {
                    updateCalcHistory { raw -> encodeSavedCalcs(pushHistory(decodeSavedCalcs(raw) ?: SavedCalcList(), SavedCalc(newId(), now(), i))) }
                } catch (e: IOException) { /* history is a convenience; the next settled edit tries again */ }
            }
```

Add the actions:

```kotlin
    /** Read-change-write of the saved list. [change] returns null to write nothing. False on a disk error, an unreadable list or no write. */
    private suspend fun editSaved(change: (SavedCalcList) -> SavedCalcList?): Boolean {
        var wrote = false
        try {
            updateSavedCalcs { raw -> decodeSavedCalcs(raw)?.let(change)?.let { wrote = true; encodeSavedCalcs(it) } }
        } catch (e: IOException) {
            return false
        }
        return wrote
    }

    override fun onSave() {
        val i = _state.value?.inputs ?: return
        viewModelScope.launch {
            var outcome: SaveOutcome? = null
            val wrote = editSaved { list ->
                val (next, o) = addSaved(list, SavedCalc(newId(), now(), i))
                outcome = o
                next.takeIf { o == SaveOutcome.SAVED }
            }
            _messages.trySend(
                when (outcome) {
                    SaveOutcome.DUPLICATE -> "Already saved"
                    SaveOutcome.FULL -> "Saved calcs are full ($MAX_SAVED_CALCS). Delete one first."
                    SaveOutcome.SAVED -> if (wrote) "Calc saved" else SAVE_CALC_FAILED
                    null -> SAVE_CALC_FAILED
                },
            )
        }
    }

    /** Opens a saved or recent calc; the app's Doubles/Singles setting wins over the stored one. */
    override fun onLoad(inputs: CalcInputs) {
        val ok = knownInputs(inputs, data)
        if (ok == null) {
            _messages.trySend("This calc can't be opened with the current data.")
            return
        }
        edit { cur -> ok.copy(field = ok.field.copy(doubles = cur.field.doubles)) }
    }

    /** Deletes a saved calc and hands [onDeleted] what Undo needs. */
    fun deleteSaved(id: String, onDeleted: (SavedCalc, Int) -> Unit) {
        viewModelScope.launch {
            var removed: Pair<SavedCalc, Int>? = null
            val wrote = editSaved { list ->
                val at = list.entries.indexOfFirst { it.id == id }
                if (at < 0) null else {
                    removed = list.entries[at] to at
                    list.copy(entries = list.entries.filterIndexed { j, _ -> j != at })
                }
            }
            val r = removed
            if (wrote && r != null) onDeleted(r.first, r.second) else _messages.trySend(SAVE_CALC_FAILED)
        }
    }

    fun restoreSaved(entry: SavedCalc, index: Int) {
        viewModelScope.launch {
            val ok = editSaved { list -> list.copy(entries = list.entries.toMutableList().apply { add(index.coerceIn(0, size), entry) }) }
            if (!ok) _messages.trySend(SAVE_CALC_FAILED)
        }
    }

    override fun onClearHistory() {
        viewModelScope.launch {
            try { updateCalcHistory { encodeSavedCalcs(SavedCalcList()) } } catch (e: IOException) { _messages.trySend(SAVE_CALC_FAILED) }
        }
    }
```

- [ ] **Step 6: Wire the store in `feature/calc/CalcScreen.kt`**

Replace the `initializer { CalcViewModel(…) }` line with:

```kotlin
            initializer {
                val p = container.preferences
                CalcViewModel(data, p.format, p.lastCalc, p::setLastCalc, p.savedCalcs, p::updateSavedCalcs, p.calcHistory, p::updateCalcHistory)
            }
```

- [ ] **Step 7: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*" --tests "app.pokihelp.core.data.*"`
Expected: PASS, including the existing `savesEditsAfterAPauseButNotTheOpeningState`.

- [ ] **Step 8: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/calc app/src/main/java/app/pokihelp/core/data/Preferences.kt app/src/test/java/app/pokihelp
git commit -m "Store saved calcs and a calc history, with caps and undo, never overwriting unreadable data

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Reverse calc (logic)

**Files:**
- Create: `feature/calc/ReverseCalc.kt`
- Modify: `feature/calc/CalcLogic.kt` (`CalcUiState.maxSpPerStat`), `feature/calc/CalcViewModel.kt`
- Test: `feature/calc/ReverseCalcTest.kt` (create), `feature/calc/CalcViewModelTest.kt`

**Interfaces:**
- Consumes: Task 3 `damageOf`; Task 2 `koByUse`, `SURE_KO`; Task 1 `offenseStat`, `defenseStat`, `TARGET_ATTACK`; `withSp`, `withSpecies` (existing).
- Produces:
  - `enum class ReverseGoal { SURVIVE, KO }`, `data class SpPlan(val nature: Nature, val sp: Stats)`, `data class ReverseResult(val goal: ReverseGoal, val hits: Int, val stat: Stat?, val plans: List<SpPlan>, val alreadyMet: Boolean, val immune: Boolean)`.
  - `fun koWithin(data: GameData, inputs: CalcInputs, uses: Int): Double`, `fun boostingNature(base: Stats, stat: Stat): Nature`, `fun bulkToSurvive(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature): Stats?`, `fun powerToKo(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature): Stats?`, `fun reverseCalc(data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult`, `fun reverseStatus(r: ReverseResult, move: String, maxPer: Int, maxTotal: Int): String`, `fun planLine(plan: SpPlan, stat: Stat, goal: ReverseGoal, base: Stats): String`.
  - `CalcUiState.maxSpPerStat: Int`.
  - `CalcActions.reverse(inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult?` (suspend, default null) and `CalcActions.onApplyBuild(side: CalcSide, plan: SpPlan)`.

- [ ] **Step 0: Check the rules against the Showdown source before writing any expected number**

The local Showdown checkout is `C:/Claude Projects/PokiHelp/data-pipeline/.cache/pokemon-showdown` (the cache of `ensureShowdown` in `data-pipeline/src/showdown.ts`, in the main checkout, not this worktree; commit 24c80ee at planning time). If it is missing, read the same files on GitHub at smogon/pokemon-showdown. Read these and confirm each rule this task's code and tests assume; if one differs, follow Showdown and note the change in the commit message:

- Reverse calc adds no game rule: it reuses Task 3's `damageOf` and Task 2's `koByUse`. Before trusting the damage numbers in the test comments, recompute them from `data/mods/champions/scripts.ts` `statModify` (level-50 stats with SP) and `actions.modifyDamage`, plus `sim/battle-actions.ts` `getDamage`; the assertions themselves check minimality by brute force and need no hand numbers.

- [ ] **Step 1: Write the failing tests**

Create `feature/calc/ReverseCalcTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReverseCalcTest {
    private val data = RealData.data
    private val base = defaultInputs(data)
    private fun species(id: String) = data.speciesById.getValue(id)

    // Singles, no Life Orb, no Intimidate, no Sitrus: Earthquake does 148-174 to today's 202 HP Incineroar
    // (survives) and 188-222 to a 0 HP / 0 Def one (170 HP: KO), so the minimum lies strictly between.
    private val hard = base.copy(
        attacker = base.attacker.copy(item = null),
        defender = base.defender.copy(intimidate = false, item = null),
        field = Field(doubles = false),
    )

    @Test fun boostingNatureKeepsTheBetterAttackingStat() {
        val inc = species("incineroar").baseStats // Atk 115 > SpA 80
        assertEquals(Nature.IMPISH, boostingNature(inc, Stat.DEF))
        assertEquals(Nature.CAREFUL, boostingNature(inc, Stat.SPD))
        assertEquals(Nature.ADAMANT, boostingNature(inc, Stat.ATK))
        assertEquals(Nature.MODEST, boostingNature(inc, Stat.SPA))
        val zam = species("alakazam").baseStats // Atk 50 < SpA 135
        assertEquals(Nature.BOLD, boostingNature(zam, Stat.DEF))
        assertEquals(Nature.CALM, boostingNature(zam, Stat.SPD))
    }

    @Test fun surviveFindsTheFewestSpAndOneLessFails() {
        val r = reverseCalc(data, hard, ReverseGoal.SURVIVE, 1)
        assertEquals(Stat.DEF, r.stat)
        assertTrue(r.alreadyMet)
        val plan = r.plans.first()
        assertEquals(Nature.IMPISH, plan.nature)
        fun survives(sp: Stats) = koWithin(data, hard.copy(defender = hard.defender.copy(sp = sp)), 1) == 0.0
        assertTrue(survives(plan.sp))
        val total = plan.sp.hp + plan.sp.def
        assertTrue(total > 0)
        for (hp in 0..minOf(32, total - 1)) { // brute force: no spread with one SP less survives
            val def = total - 1 - hp
            if (def in 0..32) assertFalse("$hp/$def", survives(plan.sp.copy(hp = hp, def = def)))
        }
        assertEquals(hard.defender.sp.copy(hp = 0, def = 0), plan.sp.copy(hp = 0, def = 0)) // other SP untouched
    }

    @Test fun aBoostingNatureIsOfferedOnlyWhenItSavesSp() {
        val hardy = hard.copy(defender = hard.defender.copy(nature = Nature.HARDY))
        val r = reverseCalc(data, hardy, ReverseGoal.SURVIVE, 1)
        assertEquals(Nature.HARDY, r.plans.first().nature)
        r.plans.getOrNull(1)?.let { impish ->
            assertEquals(Nature.IMPISH, impish.nature)
            assertTrue(impish.sp.hp + impish.sp.def < r.plans.first().sp.hp + r.plans.first().sp.def)
        }
    }

    @Test fun koFindsTheFewestAttackSp() {
        // 0 HP / 0 Def Impish Incineroar (170 HP): 0 Atk SP does 156-186 (not sure), 32 Atk SP does 186-222 (sure).
        val frail = hard.copy(defender = hard.defender.copy(sp = Stats.ZERO), attacker = hard.attacker.copy(sp = Stats(0, 0, 0, 0, 0, 32)))
        val r = reverseCalc(data, frail, ReverseGoal.KO, 1)
        assertEquals(Stat.ATK, r.stat)
        assertFalse(r.alreadyMet)
        val plan = r.plans.single() // Adamant already boosts Attack: no second nature
        assertEquals(Nature.ADAMANT, plan.nature)
        fun kos(atk: Int) = koWithin(data, frail.copy(attacker = frail.attacker.copy(sp = plan.sp.copy(atk = atk))), 1) >= SURE_KO
        assertTrue(kos(plan.sp.atk))
        assertFalse(kos(plan.sp.atk - 1))
        assertEquals(32, plan.sp.spe)
    }

    @Test fun foulPlayKoAndImmunityHaveNoStat() {
        val umbreon = base.copy(attacker = withSpecies(base.attacker, species("umbreon"), data).copy(moveId = "foulplay"))
        val r = reverseCalc(data, umbreon, ReverseGoal.KO, 1)
        assertNull(r.stat)
        assertTrue(r.plans.isEmpty())
        val flying = base.copy(defender = withSpecies(base.defender, species("corviknight"), data)) // Earthquake can't touch it
        assertTrue(reverseCalc(data, flying, ReverseGoal.SURVIVE, 1).let { it.immune && it.alreadyMet && it.stat == null })
        assertTrue(reverseCalc(data, flying, ReverseGoal.KO, 2).let { it.immune && !it.alreadyMet && it.plans.isEmpty() })
    }

    @Test fun impossibleIsAnEmptyList() {
        // Doubles Helping Hand Life Orb Earthquake, no Intimidate, no Sitrus: up to about 250 into 202 HP even at 32 HP / 32 Def Impish.
        val brutal = base.copy(defender = base.defender.copy(intimidate = false, item = null), field = base.field.copy(helpingHand = true))
        val r = reverseCalc(data, brutal, ReverseGoal.SURVIVE, 1)
        assertFalse(r.alreadyMet)
        assertTrue(r.plans.isEmpty())
    }

    @Test fun textReadsPlainly() {
        val inc = species("incineroar").baseStats
        assertEquals("Impish: 20 HP, 12 Def SP → 190 HP, 134 Def", planLine(SpPlan(Nature.IMPISH, Stats(20, 0, 12, 0, 0, 0)), Stat.DEF, ReverseGoal.SURVIVE, inc))
        assertEquals("Adamant: 28 Atk SP → 195 Atk", planLine(SpPlan(Nature.ADAMANT, Stats(0, 28, 0, 0, 0, 0)), Stat.ATK, ReverseGoal.KO, species("garchomp").baseStats))
        val none = ReverseResult(ReverseGoal.SURVIVE, 1, Stat.DEF, emptyList(), alreadyMet = false, immune = false)
        assertEquals("Not possible within 32 SP per stat and 66 in total.", reverseStatus(none, "Earthquake", 32, 66))
        assertEquals("Foul Play uses the target's Attack: your SP can't change it.", reverseStatus(none.copy(goal = ReverseGoal.KO, stat = null), "Foul Play", 32, 66))
        assertEquals("No effect.", reverseStatus(none.copy(stat = null, immune = true), "Earthquake", 32, 66))
        assertEquals("Already survives. The fewest SP that still do:", reverseStatus(none.copy(alreadyMet = true), "Earthquake", 32, 66))
        assertEquals("Fewest SP to KO:", reverseStatus(none.copy(goal = ReverseGoal.KO, plans = listOf(SpPlan(Nature.ADAMANT, Stats.ZERO))), "Earthquake", 32, 66))
    }
}
```

Append to `CalcViewModelTest`:

```kotlin
    @Test fun applyBuildSetsNatureAndSpWithinTheRules() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onApplyBuild(CalcSide.DEFENDER, SpPlan(Nature.BOLD, Stats(10, 0, 20, 0, 0, 0)))
        assertEquals(Nature.BOLD, vm.state.value!!.inputs.defender.nature)
        assertEquals(Stats(10, 0, 20, 0, 0, 0), vm.state.value!!.inputs.defender.sp)
        vm.onApplyBuild(CalcSide.DEFENDER, SpPlan(Nature.BOLD, Stats(40, 0, 0, 0, 0, 0))) // over the per-stat cap: ignored
        assertEquals(Stats(10, 0, 20, 0, 0, 0), vm.state.value!!.inputs.defender.sp)
        assertEquals(32, vm.state.value!!.maxSpPerStat)
    }
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*"`
Expected: compilation fails (`reverseCalc`, `SpPlan`, `onApplyBuild`, `maxSpPerStat` unresolved).

- [ ] **Step 3: Create `feature/calc/ReverseCalc.kt`**

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.statsAt50

enum class ReverseGoal { SURVIVE, KO }

/** One way to reach the goal: a nature and the side's whole SP spread. */
data class SpPlan(val nature: Nature, val sp: Stats)

/**
 * [stat]: the SP stat searched besides HP (SURVIVE) or alone (KO); null when SP can't change the result (Foul Play's KO, an immune
 * target). [plans]: the current nature first, then at most one nature that boosts [stat]; empty when nothing in the budget works.
 */
data class ReverseResult(val goal: ReverseGoal, val hits: Int, val stat: Stat?, val plans: List<SpPlan>, val alreadyMet: Boolean, val immune: Boolean)

/** Chance the live attacker KOs the live defender within [uses] uses: the result card's own damage path and KO program. */
fun koWithin(data: GameData, inputs: CalcInputs, uses: Int): Double {
    val dmg = damageOf(data, inputs)
    if (dmg.effectiveness == 0.0) return 0.0
    return koByUse(dmg.hits.map { it.rolls }, dmg.defenderHp, uses, inputs.defender.item == "sitrusberry").last()
}

/** The +[stat] nature whose minus is the lower of base Atk and Sp. Atk (never [stat] itself), keeping the better attacking stat. */
fun boostingNature(base: Stats, stat: Stat): Nature {
    val minus = when (stat) {
        Stat.ATK -> Stat.SPA
        Stat.SPA -> Stat.ATK
        else -> if (base.atk <= base.spa) Stat.ATK else Stat.SPA
    }
    return Nature.entries.first { it.plus == stat && it.minus == minus }
}

/** Smallest value in [lo]..[hi] where [ok] holds, for an [ok] that stays true once true; null when even [hi] fails. */
private fun firstTrue(lo: Int, hi: Int, ok: (Int) -> Boolean): Int? {
    if (hi < lo || !ok(hi)) return null
    var a = lo
    var b = hi
    while (a < b) {
        val m = (a + b) / 2
        if (ok(m)) b = m else a = m + 1
    }
    return a
}

/**
 * Fewest HP + hit-stat SP for the defender to survive [hits] uses every time (KO chance 0), with [nature]. The other SP stay;
 * only what the budget leaves is spent; ties keep more HP. Damage only falls as the stat rises, so each HP value binary-searches.
 */
fun bulkToSurvive(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature): Stats? {
    val stat = defenseStat(data.movesById.getValue(inputs.attacker.moveId!!))
    val r = data.rules
    fun set(sp: Stats, s: Stat, v: Int) = withSp(sp, s, v, r.maxSpPerStat, r.maxSpTotal)
    val bare = set(set(inputs.defender.sp, Stat.HP, 0), stat, 0)
    val room = r.maxSpTotal - bare.total
    var best: Stats? = null
    for (hp in 0..minOf(r.maxSpPerStat, room)) {
        val withHp = set(bare, Stat.HP, hp)
        fun survives(v: Int) = koWithin(data, inputs.copy(defender = inputs.defender.copy(nature = nature, sp = set(withHp, stat, v))), hits) == 0.0
        val v = firstTrue(0, minOf(r.maxSpPerStat, room - hp), ::survives) ?: continue
        val now = best
        if (now == null || hp + v < now.hp + now[stat] || (hp + v == now.hp + now[stat] && hp > now.hp)) best = set(withHp, stat, v)
    }
    return best
}

/** Fewest SP in the attacking stat for a guaranteed KO within [hits] uses, with [nature]. The other SP stay. */
fun powerToKo(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature): Stats? {
    val stat = offenseStat(data.movesById.getValue(inputs.attacker.moveId!!))
    val r = data.rules
    val bare = withSp(inputs.attacker.sp, stat, 0, r.maxSpPerStat, r.maxSpTotal)
    fun kos(v: Int) = koWithin(
        data, inputs.copy(attacker = inputs.attacker.copy(nature = nature, sp = withSp(bare, stat, v, r.maxSpPerStat, r.maxSpTotal))), hits,
    ) >= SURE_KO
    val v = firstTrue(0, minOf(r.maxSpPerStat, r.maxSpTotal - bare.total), ::kos) ?: return null
    return withSp(bare, stat, v, r.maxSpPerStat, r.maxSpTotal)
}

/** Reverse calc (spec 5) on the live calc: SURVIVE searches the defender, KO the attacker. */
fun reverseCalc(data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult {
    val move = data.movesById.getValue(inputs.attacker.moveId!!)
    val immune = damageOf(data, inputs).effectiveness == 0.0
    val side = if (goal == ReverseGoal.SURVIVE) inputs.defender else inputs.attacker
    val stat = when {
        immune -> null
        goal == ReverseGoal.SURVIVE -> defenseStat(move)
        move.id in TARGET_ATTACK -> null
        else -> offenseStat(move)
    }
    val chance = koWithin(data, inputs, hits)
    val alreadyMet = if (goal == ReverseGoal.SURVIVE) chance == 0.0 else chance >= SURE_KO
    if (stat == null) return ReverseResult(goal, hits, null, emptyList(), alreadyMet, immune)
    fun search(n: Nature) = if (goal == ReverseGoal.SURVIVE) bulkToSurvive(data, inputs, hits, n) else powerToKo(data, inputs, hits, n)
    fun cost(sp: Stats) = if (goal == ReverseGoal.SURVIVE) sp.hp + sp[stat] else sp[stat]
    val keep = search(side.nature)?.let { SpPlan(side.nature, it) }
    val boosting = boostingNature(data.speciesById.getValue(side.speciesId).baseStats, stat)
    val other = if (side.nature.plus == stat) null else search(boosting)?.let { SpPlan(boosting, it) }
        ?.takeIf { keep == null || cost(it.sp) < cost(keep.sp) }
    return ReverseResult(goal, hits, stat, listOfNotNull(keep, other), alreadyMet, immune)
}

/** The answer's status line. */
fun reverseStatus(r: ReverseResult, move: String, maxPer: Int, maxTotal: Int): String = when {
    r.immune -> "No effect."
    r.stat == null -> "$move uses the target's Attack: your SP can't change it."
    r.alreadyMet && r.goal == ReverseGoal.SURVIVE -> "Already survives. The fewest SP that still do:"
    r.alreadyMet -> "Already KOs. The fewest SP that still do:"
    r.plans.isEmpty() -> "Not possible within $maxPer SP per stat and $maxTotal in total."
    r.goal == ReverseGoal.SURVIVE -> "Fewest SP to survive:"
    else -> "Fewest SP to KO:"
}

/** "Impish: 20 HP, 12 Def SP → 190 HP, 134 Def" or "Adamant: 28 Atk SP → 195 Atk". */
fun planLine(plan: SpPlan, stat: Stat, goal: ReverseGoal, base: Stats): String {
    val s = statsAt50(base, plan.sp, plan.nature)
    return if (goal == ReverseGoal.SURVIVE) "${plan.nature.displayName}: ${plan.sp.hp} HP, ${plan.sp[stat]} ${stat.short} SP → ${s.hp} HP, ${s[stat]} ${stat.short}"
    else "${plan.nature.displayName}: ${plan.sp[stat]} ${stat.short} SP → ${s[stat]} ${stat.short}"
}
```

- [ ] **Step 4: `maxSpPerStat` in `CalcLogic.kt`**

Add `val maxSpPerStat: Int,` to `CalcUiState` after `maxSpTotal`, and `maxSpPerStat = data.rules.maxSpPerStat,` to the `buildState` call after `maxSpTotal = …`. (`buildState` is the only place that constructs `CalcUiState`.)

- [ ] **Step 5: View model (`CalcViewModel.kt`)**

Imports: `kotlinx.coroutines.Dispatchers`, `kotlinx.coroutines.withContext`.

In `CalcActions`, add:

```kotlin
    /** Reverse calc for [inputs]; computed off the main thread. Null in previews. */
    suspend fun reverse(inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult? = null
    fun onApplyBuild(side: CalcSide, plan: SpPlan) {}
```

In the view model:

```kotlin
    override suspend fun reverse(inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult =
        withContext(Dispatchers.Default) { reverseCalc(data, inputs, goal, hits) }

    override fun onApplyBuild(side: CalcSide, plan: SpPlan) {
        val r = data.rules
        if (Stat.entries.any { plan.sp[it] !in 0..r.maxSpPerStat } || plan.sp.total > r.maxSpTotal) return
        editSide(side) { it.copy(nature = plan.nature, sp = plan.sp) }
    }
```

- [ ] **Step 6: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*"`
Expected: PASS. If a number in a test comment is off by one roll, the assertions still hold: they check minimality by brute force, not fixed values (except `planLine`, which is pure stat math).

- [ ] **Step 7: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/calc app/src/test/java/app/pokihelp/feature/calc
git commit -m "Add the reverse calc: the fewest Stat Points to survive a hit or to KO, with an optional better nature

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Speed check against your team (logic)

**Files:**
- Modify: `feature/speed/SpeedLogic.kt`, `feature/speed/SpeedViewModel.kt`
- Create (test fixtures): `app/src/test/java/app/pokihelp/feature/teams/TeamFixtures.kt`
- Test: `feature/speed/SpeedLogicTest.kt`, `feature/speed/SpeedViewModelTest.kt` (create)

**Interfaces:**
- Consumes: `slotStats` (teams), `effectiveSpeed`, `SpeedMods`, `orderOf`, `Order` (existing), `TeamsState`, `Team`.
- Produces:
  - `data class TeamSpeedRow(val species: Species, val speed: Int, val scarf: Boolean, val order: Order?)`.
  - `fun teamSpeedRows(data: GameData, slots: List<TeamSlot>, opponent: Int?, myTailwind: Boolean, trickRoom: Boolean): List<TeamSpeedRow>`.
  - `fun speedVerdict(o: Order): String` ("Moves first", "Moves after", "Speed tie").
  - `SpeedInputs.teamMode: Boolean = false`, `teamId: String? = null`, `myTailwind: Boolean = false`.
  - `SpeedUiState.teams: List<Team> = emptyList()`, `team: Team? = null`, `teamRows: List<TeamSpeedRow> = emptyList()`.
  - `fun buildSpeedState(data, inputs, roster = speedRoster(data), teams: List<Team> = emptyList()): SpeedUiState`.
  - `SpeedViewModel(data: GameData, teams: Flow<TeamsState> = emptyFlow())`; `SpeedActions.onTeamMode(on: Boolean)`, `onTeam(id: String)`, `onMyTailwind(on: Boolean)`.
  - Test fixtures `weavileSlot`, `snorlaxSlot`, `teamOf(vararg slots)` used by Tasks 7–9.

- [ ] **Step 1: Write the fixtures and the failing tests**

Create `app/src/test/java/app/pokihelp/feature/teams/TeamFixtures.kt`:

```kotlin
package app.pokihelp.feature.teams

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature

/** Jolly 32 Atk / 32 Spe Weavile with Triple Axel and Ice Shard: 194 Speed. */
val weavileSlot = TeamSlot(
    speciesId = "weavile", nature = Nature.JOLLY, sp = Stats(0, 32, 0, 0, 0, 32),
    moves = listOf("tripleaxel", "iceshard", null, null),
)

/** Hardy 0 SP Snorlax with a Choice Scarf and only Protect: 50 Speed, 75 with the Scarf; no damaging move. */
val snorlaxSlot = TeamSlot(speciesId = "snorlax", item = "choicescarf", moves = listOf("protect", null, null, null))

/** A six-slot team with [slots] first and empty slots after. */
fun teamOf(vararg slots: TeamSlot) = Team("t", "Test", slots.toList() + List(6 - slots.size) { TeamSlot() })
```

Append to `SpeedLogicTest` (imports: `app.pokihelp.feature.teams.weavileSlot`, `app.pokihelp.feature.teams.snorlaxSlot`, `app.pokihelp.feature.teams.teamOf`):

```kotlin
    @Test fun teamRowsUseEachBuildAndScarf() {
        val slots = teamOf(snorlaxSlot, weavileSlot).slots
        val rows = teamSpeedRows(data, slots, opponent = 169, myTailwind = false, trickRoom = false)
        assertEquals(listOf("weavile" to 194, "snorlax" to 75), rows.map { it.species.id to it.speed }) // fastest first
        assertEquals(listOf(Order.FIRST, Order.LAST), rows.map { it.order })
        assertTrue(rows[1].scarf)
        val tw = teamSpeedRows(data, slots, opponent = 169, myTailwind = true, trickRoom = false)
        assertEquals(listOf(388, 150), tw.map { it.speed })
        val tr = teamSpeedRows(data, slots, opponent = 169, myTailwind = false, trickRoom = true)
        assertEquals(listOf("snorlax", "weavile"), tr.map { it.species.id }) // slowest first
        assertEquals(listOf(Order.FIRST, Order.LAST), tr.map { it.order })
        assertNull(teamSpeedRows(data, slots, opponent = null, myTailwind = false, trickRoom = false).first().order)
        assertEquals(Order.TIE, teamSpeedRows(data, slots, opponent = 194, myTailwind = false, trickRoom = false).first().order)
    }

    @Test fun verdictWords() {
        assertEquals("Moves first", speedVerdict(Order.FIRST))
        assertEquals("Moves after", speedVerdict(Order.LAST))
        assertEquals("Speed tie", speedVerdict(Order.TIE))
    }

    @Test fun teamModeStateUsesThePinAsTheOpponent() {
        val team = teamOf(weavileSlot)
        val i = SpeedInputs(teamMode = true, pin = PinConfig("garchomp"))
        val s = buildSpeedState(data, i, teams = listOf(team))
        assertEquals(team, s.team) // the first team by default
        assertEquals(169, s.pinnedValue)
        assertEquals(listOf(194), s.teamRows.map { it.speed })
        // Their Tailwind doubles the opponent only.
        val theirs = buildSpeedState(data, i.copy(tailwind = true), teams = listOf(team))
        assertEquals(338, theirs.pinnedValue)
        assertEquals(listOf(Order.LAST), theirs.teamRows.map { it.order })
        assertTrue(buildSpeedState(data, i.copy(teamId = "gone"), teams = listOf(team)).teamRows.isNotEmpty()) // a gone id falls back
        assertTrue(buildSpeedState(data, i.copy(teamMode = false), teams = listOf(team)).teamRows.isEmpty())
    }
```

Create `feature/speed/SpeedViewModelTest.kt`:

```kotlin
package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SpeedViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun teamModeForcesSpeedAndFollowsTheStore() {
        val teams = MutableStateFlow(TeamsState(emptyList()))
        val vm = SpeedViewModel(data, teams)
        vm.onKind(StatKind.ATK)
        vm.onTeamMode(true)
        assertEquals(StatKind.SPE, vm.state.value.inputs.kind)
        assertTrue(vm.state.value.teams.isEmpty())
        teams.value = TeamsState(listOf(teamOf(weavileSlot), teamOf(weavileSlot).copy(id = "u", name = "Other")))
        vm.onPin("garchomp")
        vm.onTeam("u")
        assertEquals("u", vm.state.value.team!!.id)
        vm.onMyTailwind(true)
        assertEquals(listOf(388), vm.state.value.teamRows.map { it.speed })
    }
}
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.speed.*"`
Expected: compilation fails (`teamSpeedRows`, `teamMode`, `onTeamMode` unresolved).

- [ ] **Step 3: Logic in `feature/speed/SpeedLogic.kt`**

Imports: `app.pokihelp.core.data.Team`, `app.pokihelp.core.data.TeamSlot`, `app.pokihelp.feature.teams.slotStats`.

Add after `orderOf`:

```kotlin
/** The word beside a team member's verdict icon. */
fun speedVerdict(o: Order): String = when (o) {
    Order.FIRST -> "Moves first"
    Order.LAST -> "Moves after"
    Order.TIE -> "Speed tie"
}

/** One team member in My team mode. [order] is against the opponent; null until one is picked. */
data class TeamSpeedRow(val species: Species, val speed: Int, val scarf: Boolean, val order: Order?)

/**
 * Each member's Speed from its saved build (SP clamped to the rules, nature, Choice Scarf when held), doubled by [myTailwind],
 * against [opponent]'s effective Speed. Turn order: fastest first, slowest first in Trick Room; ties keep team order.
 */
fun teamSpeedRows(data: GameData, slots: List<TeamSlot>, opponent: Int?, myTailwind: Boolean, trickRoom: Boolean): List<TeamSpeedRow> {
    val rows = slots.mapNotNull { slot ->
        val species = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
        val stats = slotStats(data, slot) ?: return@mapNotNull null
        val scarf = slot.item == "choicescarf"
        val speed = effectiveSpeed(stats.spe, SpeedMods(tailwind = myTailwind, scarf = scarf))
        TeamSpeedRow(species, speed, scarf, opponent?.let { orderOf(speed, it, trickRoom) })
    }
    return if (trickRoom) rows.sortedBy { it.speed } else rows.sortedByDescending { it.speed }
}
```

Replace `SpeedInputs` and `SpeedUiState`:

```kotlin
data class SpeedInputs(
    val kind: StatKind = StatKind.SPE, val lowestFirst: Boolean = false, val tailwind: Boolean = false, val trickRoom: Boolean = false,
    val query: String = "", val types: Set<String> = emptySet(), val pin: PinConfig? = null,
    /** My team mode (spec 6): the pin is the opponent; [tailwind] is "Their Tailwind" and [myTailwind] doubles the team. */
    val teamMode: Boolean = false, val teamId: String? = null, val myTailwind: Boolean = false,
)

data class SpeedUiState(
    val inputs: SpeedInputs, val entries: List<SpeedEntry>, val roster: List<Species>,
    val pinned: Species?, val pinnedBase: Int, val pinnedValue: Int,
    val teams: List<Team> = emptyList(), val team: Team? = null, val teamRows: List<TeamSpeedRow> = emptyList(),
)
```

In `buildSpeedState`, add the parameter `teams: List<Team> = emptyList()` after `roster`, and replace its `return` line with:

```kotlin
    val team = teams.firstOrNull { it.id == inputs.teamId } ?: teams.firstOrNull()
    val teamRows = if (inputs.teamMode && team != null) teamSpeedRows(data, team.slots, value.takeIf { pinned != null }, inputs.myTailwind, trickRoom) else emptyList()
    return SpeedUiState(inputs, entries, roster, pinned, base, value, teams, team, teamRows)
```

- [ ] **Step 4: View model (`feature/speed/SpeedViewModel.kt`)**

Imports: `androidx.lifecycle.viewModelScope`, `app.pokihelp.core.data.Team`, `app.pokihelp.core.data.TeamsState`, `kotlinx.coroutines.flow.Flow`, `kotlinx.coroutines.flow.emptyFlow`, `kotlinx.coroutines.launch`.

In `SpeedActions`, add:

```kotlin
    fun onTeamMode(on: Boolean) {}
    fun onTeam(id: String) {}
    fun onMyTailwind(on: Boolean) {}
```

Replace the class header through `edit` with:

```kotlin
class SpeedViewModel(private val data: GameData, teams: Flow<TeamsState> = emptyFlow()) : ViewModel(), SpeedActions {
    private val roster = speedRoster(data)
    private val inputs = MutableStateFlow(SpeedInputs())
    private var teamList: List<Team> = emptyList()
    private val _state = MutableStateFlow(buildSpeedState(data, inputs.value, roster))
    val state: StateFlow<SpeedUiState> = _state.asStateFlow()

    init {
        // TeamsStore.teams already turns a read failure into an empty error state, so this never throws on disk errors.
        viewModelScope.launch { teams.collect { teamList = it.teams; rebuild() } }
    }

    private fun rebuild() { _state.value = buildSpeedState(data, inputs.value, roster, teamList) }

    private fun edit(f: (SpeedInputs) -> SpeedInputs) {
        inputs.update(f)
        rebuild()
    }
```

Add the actions:

```kotlin
    /** My team mode is Speed only (spec ruling 15). */
    override fun onTeamMode(on: Boolean) = edit { it.copy(teamMode = on, kind = if (on) StatKind.SPE else it.kind) }
    override fun onTeam(id: String) = edit { it.copy(teamId = id) }
    override fun onMyTailwind(on: Boolean) = edit { it.copy(myTailwind = on) }
```

- [ ] **Step 5: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.speed.*"`
Expected: PASS.

- [ ] **Step 6: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/speed app/src/test/java/app/pokihelp/feature/speed app/src/test/java/app/pokihelp/feature/teams/TeamFixtures.kt
git commit -m "Add the Speed check logic: each team member's Speed and turn order against a chosen opponent

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 8: Counter finder (logic)

**Files:**
- Create: `feature/teams/TeamCounters.kt`
- Test: `feature/teams/TeamCountersTest.kt` (create)

**Interfaces:**
- Consumes: Task 3 `damageOf`, `koOf`; Task 2 `koByUse`, `MoveDamage`; `moveOptions`, `legalSp`, `slotStats`, `CALC_ITEMS`, `MAX_HITS`, `Side`, `CalcInputs`, `Order`, `orderOf`.
- Produces:
  - `enum class Matchup(val label: String) { WINS("Wins"), SPEED_TIE("Speed tie"), LOSES("Loses") }`.
  - `data class Hit(val move: Move, val damage: MoveDamage, val ko: KoResult?, val uses: Int?)`.
  - `data class CounterRow(val species: Species, val dealt: Hit?, val taken: Hit?, val speed: Int, val threatSpeed: Int, val order: Order, val matchup: Matchup)`.
  - `fun threatSide(data: GameData, species: Species): Side`, `fun usesToKo(damage: MoveDamage, sitrus: Boolean): Int?`, `fun matchupOf(mine: Int?, theirs: Int?, order: Order): Matchup`, `fun bestHit(data: GameData, attacker: Side, moveIds: List<String>, defender: Side, doubles: Boolean): Hit?`, `fun findCounters(data: GameData, slots: List<TeamSlot>, threat: Species, doubles: Boolean): List<CounterRow>`.

- [ ] **Step 0: Check the rules against the Showdown source before writing any expected number**

The local Showdown checkout is `C:/Claude Projects/PokiHelp/data-pipeline/.cache/pokemon-showdown` (the cache of `ensureShowdown` in `data-pipeline/src/showdown.ts`, in the main checkout, not this worktree; commit 24c80ee at planning time). If it is missing, read the same files on GitHub at smogon/pokemon-showdown. Read these and confirm each rule this task's code and tests assume; if one differs, follow Showdown and note the change in the commit message:

- `data/abilities.ts`, `intimidate` (`onStart`): the member's Intimidate lowers the threat's Attack by one stage.
- `data/mods/champions/scripts.ts`, `pokemon.getActionSpeed`, and `sim/battle.ts`, `comparePriority`/`speedSort`: equal Speed is a random tie, which is why `Matchup.SPEED_TIE` exists.
- `data/mods/champions/scripts.ts`, `statModify`: the level-50 Speed values the test expects (Jolly 32 Spe Weavile 194, Adamant 32 Spe Garchomp 154).

- [ ] **Step 1: Write the failing tests**

Create `feature/teams/TeamCountersTest.kt`:

```kotlin
package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TeamCountersTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun threatBuildFollowsTheBetterAttackingStat() {
        val chomp = threatSide(data, species("garchomp")) // Atk 130 > SpA 80
        assertEquals(Nature.ADAMANT, chomp.nature)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), chomp.sp)
        assertNull(chomp.item)
        val zam = threatSide(data, species("alakazam")) // SpA 135 > Atk 50
        assertEquals(Nature.MODEST, zam.nature)
        assertEquals(Stats(2, 0, 0, 32, 0, 32), zam.sp)
    }

    @Test fun matchupRules() {
        assertEquals(Matchup.WINS, matchupOf(1, 2, Order.LAST)) // fewer uses
        assertEquals(Matchup.WINS, matchupOf(2, null, Order.LAST)) // the threat can't KO it
        assertEquals(Matchup.WINS, matchupOf(1, 1, Order.FIRST))
        assertEquals(Matchup.SPEED_TIE, matchupOf(1, 1, Order.TIE))
        assertEquals(Matchup.LOSES, matchupOf(1, 1, Order.LAST))
        assertEquals(Matchup.LOSES, matchupOf(3, 2, Order.FIRST))
        assertEquals(Matchup.LOSES, matchupOf(null, 5, Order.FIRST)) // nothing that KOs
    }

    @Test fun weavileBeatsGarchompAndSnorlaxCannotHitIt() {
        val rows = findCounters(data, teamOf(snorlaxSlot, weavileSlot).slots, species("garchomp"), doubles = true)
        assertEquals(listOf("weavile", "snorlax"), rows.map { it.species.id }) // wins first
        val w = rows[0]
        assertEquals("tripleaxel", w.dealt!!.move.id) // the highest max damage of its moves
        assertEquals(1, w.dealt!!.uses)
        assertEquals(194, w.speed)
        assertEquals(154, w.threatSpeed) // Adamant 32 Spe Garchomp
        assertEquals(Order.FIRST, w.order)
        assertEquals(Matchup.WINS, w.matchup)
        val s = rows[1]
        assertNull(s.dealt) // Protect only
        assertNotNull(s.taken)
        assertEquals(Matchup.LOSES, s.matchup)
    }

    @Test fun emptySlotsAndAnEmptyTeamGiveNoRows() {
        assertEquals(emptyList<CounterRow>(), findCounters(data, teamOf().slots, species("garchomp"), doubles = false))
    }
}
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.teams.TeamCountersTest"`
Expected: compilation fails (`threatSide`, `findCounters` unresolved).

- [ ] **Step 3: Create `feature/teams/TeamCounters.kt`**

```kotlin
package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.feature.calc.CALC_ITEMS
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.koOf
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf

/** A member's verdict against the threat (spec 7). Ordinal order is the sort order. */
enum class Matchup(val label: String) { WINS("Wins"), SPEED_TIE("Speed tie"), LOSES("Loses") }

/** One side's best hit. [uses]: the first use count with at least a 50% KO chance within [MAX_HITS] (spec ruling 17), else null. */
data class Hit(val move: Move, val damage: MoveDamage, val ko: KoResult?, val uses: Int?)

/** One team member against the threat: what it deals, what it takes, Speed, and the verdict. */
data class CounterRow(
    val species: Species, val dealt: Hit?, val taken: Hit?, val speed: Int, val threatSpeed: Int, val order: Order, val matchup: Matchup,
)

/** Spec ruling 16: a +nature and 32 SP on the better attacking stat (Atk on a tie), 32 Speed SP, 2 HP SP, no item. */
fun threatSide(data: GameData, species: Species): Side {
    val physical = species.baseStats.atk >= species.baseStats.spa
    val sp = if (physical) Stats(2, 32, 0, 0, 0, 32) else Stats(2, 0, 0, 32, 0, 32)
    return Side(speciesId = species.id, nature = if (physical) Nature.ADAMANT else Nature.MODEST, sp = legalSp(data, sp), item = null, moveId = null)
}

fun usesToKo(damage: MoveDamage, sitrus: Boolean): Int? =
    koByUse(damage.hits.map { it.rolls }, damage.defenderHp, MAX_HITS, sitrus).indexOfFirst { it >= 0.5 }.takeIf { it >= 0 }?.plus(1)

/** Fewer uses wins; equal uses goes to whoever moves first; no KO at all loses. */
fun matchupOf(mine: Int?, theirs: Int?, order: Order): Matchup = when {
    mine == null -> Matchup.LOSES
    theirs == null || mine < theirs -> Matchup.WINS
    mine > theirs -> Matchup.LOSES
    order == Order.FIRST -> Matchup.WINS
    order == Order.TIE -> Matchup.SPEED_TIE
    else -> Matchup.LOSES
}

/** [attacker]'s move with the highest max damage into [defender], through the calc's own damage path; null when none hits. */
fun bestHit(data: GameData, attacker: Side, moveIds: List<String>, defender: Side, doubles: Boolean): Hit? {
    val sitrus = defender.item == "sitrusberry"
    return moveIds.map { id ->
        val d = damageOf(data, CalcInputs(attacker.copy(moveId = id), defender, Field(doubles = doubles)))
        Hit(data.movesById.getValue(id), d, koOf(d, sitrus), usesToKo(d, sitrus))
    }.filter { it.damage.effectiveness > 0.0 }.maxByOrNull { it.damage.max }
}

private fun supportedMoves(data: GameData, species: Species): Set<String> =
    moveOptions(data, species).filter { it.supported }.mapTo(LinkedHashSet()) { it.move.id }

/**
 * Every filled slot against [threat] (spec 7). Members use their saved build, their supported damaging moves and their item
 * when the calc models it; a member with Intimidate lowers the threat's Attack. Sorted: wins first, then fewer uses to KO,
 * then more uses to be KO'd, then Speed.
 */
fun findCounters(data: GameData, slots: List<TeamSlot>, threat: Species, doubles: Boolean): List<CounterRow> {
    val t = threatSide(data, threat)
    val threatMoves = supportedMoves(data, threat).toList()
    val threatSpeed = slotStats(data, TeamSlot(speciesId = threat.id, nature = t.nature, sp = t.sp))!!.spe
    return slots.mapNotNull { slot ->
        val species = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
        val stats = slotStats(data, slot) ?: return@mapNotNull null
        val member = Side(
            speciesId = species.id, nature = slot.nature, sp = legalSp(data, slot.sp), item = slot.item?.takeIf { it in CALC_ITEMS },
            moveId = null, intimidate = slot.ability == "intimidate",
        )
        val supported = supportedMoves(data, species)
        val dealt = bestHit(data, member, slot.moves.filterNotNull().filter { it in supported }.distinct(), t, doubles)
        val taken = bestHit(data, t, threatMoves, member, doubles)
        val order = orderOf(stats.spe, threatSpeed, reversed = false)
        CounterRow(species, dealt, taken, stats.spe, threatSpeed, order, matchupOf(dealt?.uses, taken?.uses, order))
    }.sortedWith(
        compareBy<CounterRow>({ it.matchup.ordinal }, { it.dealt?.uses ?: Int.MAX_VALUE }, { -(it.taken?.uses ?: Int.MAX_VALUE) }, { -it.speed }),
    )
}
```

- [ ] **Step 4: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.teams.*"`
Expected: PASS.

- [ ] **Step 5: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/teams/TeamCounters.kt app/src/test/java/app/pokihelp/feature/teams/TeamCountersTest.kt
git commit -m "Add the counter finder logic: who on a team beats a given Pokemon, and how

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 9: Team weakness report (logic)

**Files:**
- Create: `feature/teams/TeamReport.kt`
- Modify: `feature/teams/TeamEditorViewModel.kt`, `feature/teams/TeamEditorScreen.kt` (factory only), `core/data/sample/SampleRepository.kt`, `AppContainer.kt`
- Test: `feature/teams/TeamReportTest.kt` (create), `feature/teams/TeamEditorViewModelTest.kt`, `core/data/sample/SampleRepositoryTest.kt`

**Interfaces:**
- Consumes: Task 8 `findCounters`, `Matchup`; `ALL_TYPES`, `multiplier`.
- Produces:
  - `data class OffenseCoverage(val type: String, val best: Double, val superEffective: Int)` with `gap: Boolean` (best ≤ 1) and `resistsAll: Boolean` (best < 1); `fun teamOffense(data: GameData, slots: List<TeamSlot>): List<OffenseCoverage>` (empty when no member has a damaging move; gaps first).
  - `enum class ThreatLevel(val label: String) { DANGER("No answer"), WATCH("One answer"), HANDLED("Handled") }`, `data class ThreatSummary(val species: Species, val answers: Int, val level: ThreatLevel)`, `const val MAX_META_THREATS = 6`, `fun threatSummaries(data: GameData, slots: List<TeamSlot>, threatIds: List<String>, doubles: Boolean): List<ThreatSummary>`, `fun threatLabel(s: ThreatSummary): String`.
  - `TeamEditorUiState.offense: List<OffenseCoverage> = emptyList()`.
  - `TeamEditorViewModel(data, store, saver, teamId, threatIds: List<String> = emptyList(), format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES))` with `val threats: StateFlow<List<ThreatSummary>>`.
  - `SampleRepository.threatIds(): List<String>`; `AppContainer.samples: SampleRepository`.

- [ ] **Step 1: Write the failing tests**

Create `feature/teams/TeamReportTest.kt`:

```kotlin
package app.pokihelp.feature.teams

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamReportTest {
    private val data = RealData.data

    @Test fun iceOnlyCoverage() {
        val report = teamOffense(data, teamOf(weavileSlot).slots) // Triple Axel and Ice Shard: Ice only
        assertEquals(18, report.size)
        assertEquals(setOf("Fire", "Water", "Ice", "Steel"), report.filter { it.resistsAll }.map { it.type }.toSet())
        val dragon = report.single { it.type == "Dragon" }
        assertEquals(2.0, dragon.best, 0.0)
        assertEquals(1, dragon.superEffective)
        assertFalse(dragon.gap)
        assertTrue(report.single { it.type == "Normal" }.let { it.gap && !it.resistsAll })
        assertTrue(report.first().gap) // gaps first
    }

    @Test fun statusMovesAndEmptyTeamsHaveNoCoverage() {
        assertEquals(emptyList<OffenseCoverage>(), teamOffense(data, teamOf(snorlaxSlot).slots))
        assertEquals(emptyList<OffenseCoverage>(), teamOffense(data, teamOf().slots))
    }

    @Test fun threatLevelsCountTheWinners() {
        val one = threatSummaries(data, teamOf(weavileSlot).slots, listOf("garchomp"), doubles = true).single()
        assertEquals(ThreatLevel.WATCH, one.level)
        assertEquals("One answer", threatLabel(one))
        val none = threatSummaries(data, teamOf(snorlaxSlot).slots, listOf("garchomp"), doubles = true).single()
        assertEquals(ThreatLevel.DANGER, none.level)
        val two = threatSummaries(data, teamOf(weavileSlot, weavileSlot).slots, listOf("garchomp", "notamon"), doubles = true).single()
        assertEquals("Handled, 2 answers", threatLabel(two))
        assertTrue(threatSummaries(data, teamOf().slots, listOf("garchomp"), doubles = true).isEmpty())
        assertEquals(MAX_META_THREATS, threatSummaries(data, teamOf(weavileSlot).slots, data.species.take(10).map { it.id }, true).size)
    }
}
```

Append to `SampleRepositoryTest`:

```kotlin
    @Test fun threatIdsAreSortedByUsage() {
        assertEquals(listOf("garchomp"), repo.threatIds())
    }
```

Append to `TeamEditorViewModelTest` (imports: `app.pokihelp.core.data.BattleFormat`, `kotlinx.coroutines.flow.flowOf`):

```kotlin
    @Test fun reportShowsCoverageAndMetaThreats() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val vm = TeamEditorViewModel(data, store, saver, "a", threatIds = listOf("garchomp"), format = flowOf(BattleFormat.SINGLES))
        assertEquals(18, ready(vm).offense.size)
        val threats = withTimeout(5_000) { vm.threats.first { it.isNotEmpty() } }
        assertEquals(ThreatLevel.WATCH, threats.single().level)
        vm.onClearSlot(0)
        withTimeout(5_000) { vm.threats.first { it.isEmpty() } } // recomputed after the edit
    }
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.teams.*" --tests "app.pokihelp.core.data.sample.*"`
Expected: compilation fails (`teamOffense`, `threatSummaries`, `threatIds` unresolved).

- [ ] **Step 3: Create `feature/teams/TeamReport.kt`**

```kotlin
package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.multiplier

/** Against a Pokémon of single type [type]: the team's best multiplier and how many members hit it super-effectively (spec 8). */
data class OffenseCoverage(val type: String, val best: Double, val superEffective: Int) {
    /** Nothing on the team hits this type super-effectively. */
    val gap: Boolean get() = best <= 1.0
    /** Every damaging move the team has is resisted (or does nothing). */
    val resistsAll: Boolean get() = best < 1.0
}

/**
 * Coverage by single defending type (spec ruling 18). Any damaging move counts, supported in the calc or not; move type only
 * (Weather Ball counts as Normal). Empty when no member has a damaging move. Gaps first, worst first; the rest keep type order.
 */
fun teamOffense(data: GameData, slots: List<TeamSlot>): List<OffenseCoverage> {
    val members = slots.filter { it.speciesId in data.speciesById }.map { s ->
        s.moves.mapNotNull { id -> id?.let(data.movesById::get) }.filter { it.category != "Status" && it.power > 0 }
    }.filter { it.isNotEmpty() }
    if (members.isEmpty()) return emptyList()
    return ALL_TYPES.map { t ->
        val per = members.map { moves -> moves.maxOf { multiplier(data.typeChart, it.type, listOf(t)) } }
        OffenseCoverage(t, per.max(), per.count { it > 1.0 })
    }.sortedWith(compareBy({ !it.gap }, { if (it.gap) it.best else 0.0 }))
}

enum class ThreatLevel(val label: String) { DANGER("No answer"), WATCH("One answer"), HANDLED("Handled") }

/** A meta threat and how many members beat it in the counter finder. */
data class ThreatSummary(val species: Species, val answers: Int, val level: ThreatLevel)

const val MAX_META_THREATS = 6

/** The top [MAX_META_THREATS] known threats run through [findCounters]; empty for an empty team. */
fun threatSummaries(data: GameData, slots: List<TeamSlot>, threatIds: List<String>, doubles: Boolean): List<ThreatSummary> {
    if (slots.none { it.speciesId in data.speciesById }) return emptyList()
    return threatIds.mapNotNull(data.speciesById::get).take(MAX_META_THREATS).map { t ->
        val n = findCounters(data, slots, t, doubles).count { it.matchup == Matchup.WINS }
        ThreatSummary(t, n, when (n) { 0 -> ThreatLevel.DANGER; 1 -> ThreatLevel.WATCH; else -> ThreatLevel.HANDLED })
    }
}

/** "No answer", "One answer" or "Handled, 3 answers". */
fun threatLabel(s: ThreatSummary): String = if (s.level == ThreatLevel.HANDLED) "Handled, ${s.answers} answers" else s.level.label
```

- [ ] **Step 4: Sample threats (`core/data/sample/SampleRepository.kt` and `AppContainer.kt`)**

Add to `SampleRepository`:

```kotlin
    /** Species ids by ladder usage, most used first: the report's meta threats until real usage data arrives (Release D). */
    fun threatIds(): List<String> = pokemon().sortedByDescending { it.ladderUsage }.map { it.speciesId }
```

Add to `AppContainer`, after `teams` (import `app.pokihelp.core.data.sample.SampleRepository`):

```kotlin
    val samples = SampleRepository { name -> context.assets.open("sample/$name").bufferedReader().use { it.readText() } }
```

- [ ] **Step 5: The editor state and view model (`feature/teams/TeamEditorViewModel.kt`)**

Add to `TeamEditorUiState`, last: `val offense: List<OffenseCoverage> = emptyList(),` and in `buildEditorState`'s constructor call: `offense = teamOffense(data, team.slots),`.

Imports: `app.pokihelp.core.data.BattleFormat`, `kotlinx.coroutines.Dispatchers`, `kotlinx.coroutines.ExperimentalCoroutinesApi`, `kotlinx.coroutines.flow.Flow`, `kotlinx.coroutines.flow.catch`, `kotlinx.coroutines.flow.combine`, `kotlinx.coroutines.flow.distinctUntilChanged`, `kotlinx.coroutines.flow.filterNotNull`, `kotlinx.coroutines.flow.flowOf`, `kotlinx.coroutines.flow.mapLatest`, `kotlinx.coroutines.withContext`.

Replace the constructor header with:

```kotlin
@OptIn(ExperimentalCoroutinesApi::class)
class TeamEditorViewModel(
    private val data: GameData,
    private val store: TeamsStore,
    private val saver: TeamSaver,
    private val teamId: String,
    private val threatIds: List<String> = emptyList(),
    format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES),
) : ViewModel(), TeamEditorActions {
```

Add after `val state`:

```kotlin
    /**
     * Meta threats for the report, recomputed on a background thread after each edit and on a Doubles/Singles change (many damage
     * calcs, too slow for a slider tick on the main thread); a newer team replaces an older result.
     */
    val threats: StateFlow<List<ThreatSummary>> = combine(
        _state.map { (it as? TeamEditorScreenState.Ready)?.ui?.team?.slots }.filterNotNull().distinctUntilChanged(),
        format.catch { emit(BattleFormat.DOUBLES) },
    ) { slots, f -> slots to (f == BattleFormat.DOUBLES) }
        .mapLatest { (slots, doubles) -> withContext(Dispatchers.Default) { threatSummaries(data, slots, threatIds, doubles) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
```

- [ ] **Step 6: Wire the factory (`feature/teams/TeamEditorScreen.kt`)**

Replace the `initializer { TeamEditorViewModel(…) }` with:

```kotlin
        factory = viewModelFactory {
            initializer {
                // Sample usage until Release D; a broken sample file only hides the meta threats.
                val threats = runCatching { container.samples.threatIds() }.getOrDefault(emptyList())
                TeamEditorViewModel(data, container.teams, container.teamSaver, teamId, threats, container.preferences.format)
            }
        },
```

- [ ] **Step 7: Run the tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.teams.*" --tests "app.pokihelp.core.data.sample.*"`
Expected: PASS.

- [ ] **Step 8: Run everything and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp app/src/test/java/app/pokihelp
git commit -m "Add the team report logic: coverage gaps and how the team handles the top meta threats

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 10: Damage tab UI (special moves, presets, speed line, compare, Save)

**Files:**
- Create: `feature/calc/CompareCard.kt`
- Modify: `feature/calc/CalcControls.kt`, `feature/calc/CalcCards.kt`, `feature/calc/CalcResultCard.kt`, `feature/calc/FieldPanel.kt`, `feature/calc/CalcScreen.kt`
- Test: `feature/calc/CalcControlsTest.kt`

**Interfaces:**
- Consumes: Tasks 3–5 state and actions (`hitRange`, `hits`, `onHits`, `speedLine`, `compare`, `presetOn`, `onPreset`, `onClearField`, `onTrickRoom`, `onCompare`, `onSwapCompare`, `onCloseCompare`, `onSave`, `vm.messages`), Task 1 `offenseStat`, `defenseStat`, `TARGET_ATTACK`.
- Produces: `fun boostLabel(move: Move): String`; `data class RollGroup(val label: String?, val rolls: List<Int>)`, `fun rollGroups(d: MoveDamage): List<RollGroup>`; `const val CALC_FOOTNOTE`; `FieldPanel(inputs: CalcInputs, actions: CalcActions, modifier, initiallyOpen)`; `CompareCard(lines, actions, modifier)`; `Stepper(label, value, onDelta, range = -6..6, signed = true)` (internal).

- [ ] **Step 1: Write the failing tests**

Append to `CalcControlsTest` (imports: `app.pokihelp.core.domain.damage.DamageResult`, `app.pokihelp.core.domain.damage.MoveDamage`):

```kotlin
    @Test fun boostLabelFollowsTheStatTheMoveUses() {
        fun label(id: String) = boostLabel(data.movesById.getValue(id))
        assertEquals("Attack boost", label("earthquake"))
        assertEquals("Sp. Atk boost", label("psyshock")) // hits Defense, attacks with Sp. Atk
        assertEquals("Defense boost", label("bodypress"))
        assertEquals("Target's Attack boost", label("foulplay"))
    }

    @Test fun rollGroupsListIdenticalHitsOnce() {
        val a = DamageResult(List(16) { 10 + it / 4 }, 100, 1.0)
        val b = DamageResult(List(16) { 20 + it / 4 }, 100, 1.0)
        assertEquals(listOf(RollGroup(null, a.rolls)), rollGroups(MoveDamage(listOf(a))))
        assertEquals(listOf(RollGroup("Each of 3 hits", a.rolls)), rollGroups(MoveDamage(listOf(a, a, a))))
        assertEquals(listOf(RollGroup("Hit 1", a.rolls), RollGroup("Hit 2", b.rolls)), rollGroups(MoveDamage(listOf(a, b))))
    }

    @Test fun footnoteNamesWhatIsStillNotModelled() {
        assertFalse("not supported yet" in CALC_FOOTNOTE.lowercase())
        assertTrue("accuracy" in CALC_FOOTNOTE)
    }
```

(`DamageResult` has exactly the three constructor values `rolls`, `defenderHp`, `effectiveness`; if Task 1 or 2 added a field, pass its default.)

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.CalcControlsTest"`
Expected: compilation fails (`boostLabel`, `rollGroups`, `CALC_FOOTNOTE` unresolved).

- [ ] **Step 3: Helpers in `feature/calc/CalcControls.kt`**

Imports: `app.pokihelp.core.data.Move`, `app.pokihelp.core.domain.Stat`, `app.pokihelp.core.domain.damage.MoveDamage`, `app.pokihelp.core.domain.damage.TARGET_ATTACK`, `app.pokihelp.core.domain.damage.offenseStat`.

```kotlin
/** The attacker stepper's label: the stat the move attacks with (Body Press: Defense; Foul Play: the target's Attack). */
fun boostLabel(move: Move): String = when {
    move.id in TARGET_ATTACK -> "Target's Attack boost"
    else -> when (offenseStat(move)) {
        Stat.DEF -> "Defense boost"
        Stat.SPA -> "Sp. Atk boost"
        else -> "Attack boost"
    }
}

/** One line of the rolls panel: [label] null for a one-hit move. */
data class RollGroup(val label: String?, val rolls: List<Int>)

/** A one-hit move or identical hits list their 16 rolls once; otherwise each hit gets its own line. */
fun rollGroups(d: MoveDamage): List<RollGroup> = when {
    d.hits.size == 1 -> listOf(RollGroup(null, d.rolls))
    d.sameHits -> listOf(RollGroup("Each of ${d.hits.size} hits", d.rolls))
    else -> d.hits.mapIndexed { i, h -> RollGroup("Hit ${i + 1}", h.rolls) }
}

/** What the calc still does not model, under the Damage tab. */
const val CALC_FOOTNOTE = "Not modelled: damage assumes full HP; abilities other than Intimidate are not applied; Levitate and Air Balloon " +
    "are not applied; accuracy is not applied (multi-hit moves use the hit count you set). Knock Off, Hex and Acrobatics ignore their " +
    "bonus conditions, and Facade doubles only from Burn."
```

- [ ] **Step 4: Cards (`feature/calc/CalcCards.kt`)**

Imports: `app.pokihelp.core.domain.damage.defenseStat`, `app.pokihelp.core.domain.damage.offenseStat`.

Make `Stepper` internal and general (the boost stepper keeps its look; the hit stepper shows plain numbers):

```kotlin
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Stepper(label: String, value: Int, onDelta: (Int) -> Unit, range: IntRange = -6..6, signed: Boolean = true) {
    val shown = if (signed && value > 0) "+$value" else "$value"
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.semantics(mergeDescendants = true) { stateDescription = shown }, style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            PixelIconButton(PixelIcons.minus, "Lower $label", { onDelta(-1) }, enabled = value > range.first)
            Text(
                shown, Modifier.widthIn(min = 40.dp).clearAndSetSemantics {},
                textAlign = TextAlign.Center, style = NumberStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            PixelIconButton(PixelIcons.plus, "Raise $label", { onDelta(1) }, enabled = value < range.last)
        }
    }
}
```

In `AttackerCard`, replace the `physical`/`stat` lines and the boost stepper:

```kotlin
    val physical = state.move.category == "Physical"
    val stat = offenseStat(state.move) // Body Press: Def
```

```kotlin
        Stepper(boostLabel(state.move), side.boost, actions::onBoost)
        state.hitRange?.takeIf { it.min < it.max }?.let { r -> Stepper("Hits", state.hits, actions::onHits, range = r.min..r.max, signed = false) }
```

In `DefenderCard`, replace the `stat` line with `val stat = defenseStat(state.move) // Psyshock: Def`.

- [ ] **Step 5: Result card (`feature/calc/CalcResultCard.kt`)**

After the `Text(state.sentence, …)` line add the speed line (icon + words; the line is the whole statement, so TalkBack reads it as is):

```kotlin
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.bolt, null)
                Text(state.speedLine, style = MaterialTheme.typography.bodyMedium)
            }
```

Replace `RollsGrid(r.rolls)` with `RollsList(rollGroups(r))`, change the toggle's labels to "Hide the rolls"/"Show the rolls" (a multi-hit move has more than 16), and replace `RollsGrid` with:

```kotlin
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RollsList(groups: List<RollGroup>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        groups.forEach { g ->
            g.label?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
            // Each roll is its own item, so a line break can only fall between whole numbers.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                g.rolls.forEach { Text(it.toString(), style = NumberStyle.copy(fontSize = 14.sp), softWrap = false) }
            }
        }
    }
}
```

- [ ] **Step 6: Field card with presets (`feature/calc/FieldPanel.kt`)**

Imports: `androidx.compose.foundation.lazy.LazyRow`, `androidx.compose.foundation.lazy.items`, `app.pokihelp.core.designsystem.components.PixelButton`, `app.pokihelp.core.designsystem.components.PixelButtonStyle`, `app.pokihelp.core.designsystem.components.PixelFilterChip`.

Replace the signature and body head:

```kotlin
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldPanel(inputs: CalcInputs, actions: CalcActions, modifier: Modifier = Modifier, initiallyOpen: Boolean = false) {
    val field = inputs.field
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    SectionCard(title = null, modifier) {
        // header Row unchanged, except: Text(fieldSummary(field, inputs.tailwind, inputs.trickRoom), …)
        // Presets stay visible while the card is collapsed (spec 3).
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            items(FieldPreset.entries) { p -> PixelFilterChip(p.label, presetOn(inputs, p), { actions.onPreset(p) }) }
            item { PixelButton("Clear all", actions::onClearField, style = PixelButtonStyle.Secondary) }
        }
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            // the existing chips and switches, with every onField(…) call becoming actions.onField(…)
        }
    }
}
```

Inside the expanded column, replace the Tailwind switch with:

```kotlin
                SwitchRow("Tailwind", "Attacker's side doubles its Speed", inputs.tailwind, actions::onTailwind)
                SwitchRow("Trick Room", "Slower Pokémon move first", inputs.trickRoom, actions::onTrickRoom)
```

- [ ] **Step 7: Create `feature/calc/CompareCard.kt`**

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName

/** Spec 4: the pinned attacker A and the live attacker B against the same defender. Rows on Compact, columns on wider screens. */
@Composable
internal fun CompareCard(lines: List<CompareLine>, actions: CalcActions, modifier: Modifier = Modifier) {
    val wide = LocalWidthClass.current != WidthClass.Compact
    SectionCard("Compare", modifier, icon = VoxelIcons.calc, trailing = { PixelIconButton(PixelIcons.cross, "Close compare", actions::onCloseCompare) }) {
        if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { lines.forEach { CompareSide(it, Modifier.weight(1f)) } }
        else lines.forEach { CompareSide(it) }
        PixelButton("Swap A and B", actions::onSwapCompare, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, shorter = listOf("Swap"))
    }
}

@Composable
private fun CompareSide(line: CompareLine, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PixelText(line.label, spokenText = "Side ${line.label}")
        Text(breakAfterHyphen(line.attacker), Modifier.realName(line.attacker), style = MaterialTheme.typography.titleMedium)
        Text(line.move, style = MaterialTheme.typography.bodyMedium)
        Text(line.range, style = NumberStyle.copy(fontSize = 18.sp))
        KoVerdictBadge(line.badge, line.kind, compact = true)
    }
}
```


- [ ] **Step 8: Screen wiring (`feature/calc/CalcScreen.kt`)**

In `CalcScreen`, after the two `LaunchedEffect`s add `LaunchedEffect(vm) { vm.messages.collect(onMessage) }`.

In `CalcContent`:
- Before `ResultCard(state, card)`: `state.compare?.let { CompareCard(it, actions, card) }`.
- Replace the `FieldPanel(…)` call with `FieldPanel(state.inputs, actions, card, initiallyOpen = fieldOpen)`.
- Replace the placeholder button row with:

```kotlin
        Row(card, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Compare", actions::onCompare, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.compare)
            PixelButton("Save", actions::onSave, Modifier.weight(1f), icon = PixelIcons.starFilled)
        }
```

- Replace the footnote string with `CALC_FOOTNOTE`.

- [ ] **Step 9: Run the tests and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL. Check the previews in `CalcScreen.kt` still compile (they pass `previewCalcState`, which comes from `buildState`).

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature/calc app/src/test/java/app/pokihelp/feature/calc
git commit -m "Show hits, the right stat, a speed line, presets, compare and Save on the Damage tab

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 11: Calc tool tabs: Reverse calc and Saved

**Files:**
- Create: `feature/calc/ReverseTab.kt`, `feature/calc/SavedTab.kt`
- Modify: `feature/calc/CalcScreen.kt`, `ui/PokiHelpAppUi.kt`
- Test: `feature/calc/CalcControlsTest.kt`

**Interfaces:**
- Consumes: Task 5 `saved`, `history`, `deleteSaved`, `restoreSaved`, `onLoad`, `onClearHistory`; Task 6 `reverse`, `reverseStatus`, `planLine`, `onApplyBuild`.
- Produces: `enum class CalcTool(val label: String)` (`DAMAGE`, `REVERSE`, `SAVED`, `TIERS`, `COUNTERS`); `fun reverseChoices(goal: ReverseGoal): List<String>`; `CalcScreen(data, attackerRequests, attackerSets, snackbar: SnackbarHostState, onMessage, modifier, onSpeedTiers, onCounters)`; `CalcContent(…, saved, history, onDeleteSaved, onCounters, initialTool)`.

- [ ] **Step 1: Write the failing test**

Append to `CalcControlsTest`:

```kotlin
    @Test fun toolsAndReverseChoicesReadPlainly() {
        assertEquals(listOf("Damage", "Reverse calc", "Saved", "Stat tiers", "Counters"), CalcTool.entries.map { it.label })
        assertEquals(listOf("Survive 1 hit", "Survive 2 hits"), reverseChoices(ReverseGoal.SURVIVE))
        assertEquals(listOf("OHKO", "2HKO"), reverseChoices(ReverseGoal.KO))
    }
```

- [ ] **Step 2: Run the test to see it fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.CalcControlsTest"`
Expected: compilation fails (`CalcTool`, `reverseChoices` unresolved).

- [ ] **Step 3: Tools row (`feature/calc/CalcScreen.kt`)**

Replace `TOOLS`, `TOOL_ICONS` and `ToolsRow` with:

```kotlin
/** Spec ruling 2. Stat tiers and Counters open their own screens; the others are tabs here. */
enum class CalcTool(val label: String) { DAMAGE("Damage"), REVERSE("Reverse calc"), SAVED("Saved"), TIERS("Stat tiers"), COUNTERS("Counters") }

/** Each tool's voxel identity, in the nav icon family. */
private val TOOL_ICONS = mapOf(
    CalcTool.DAMAGE to VoxelIcons.calc, CalcTool.REVERSE to VoxelIcons.tiers, CalcTool.SAVED to VoxelIcons.data,
    CalcTool.TIERS to VoxelIcons.meta, CalcTool.COUNTERS to VoxelIcons.shield,
)
private val TOOL_VOXEL = 20.dp

@Composable
internal fun ToolsRow(selected: CalcTool, onSelect: (CalcTool) -> Unit) {
    // One scrolling row: the end padding lets the next chip peek.
    LazyRow(contentPadding = PaddingValues(horizontal = screenPadding()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        items(CalcTool.entries) { t ->
            FilterChip(
                selected = t == selected,
                onClick = { onSelect(t) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoxelIcon(TOOL_ICONS.getValue(t), null, size = TOOL_VOXEL)
                        Text(t.label, maxLines = 1, softWrap = false)
                    }
                },
                leadingIcon = if (t == selected) ({ PixelIcon(PixelIcons.check, null) }) else null,
            )
        }
    }
}
```

(import `androidx.compose.foundation.lazy.items`; drop `itemsIndexed` if unused.)

- [ ] **Step 4: Create `feature/calc/ReverseTab.kt`**

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock

/** The second segmented control's words for [goal]. */
fun reverseChoices(goal: ReverseGoal): List<String> =
    if (goal == ReverseGoal.SURVIVE) listOf("Survive 1 hit", "Survive 2 hits") else listOf("OHKO", "2HKO")

/** Spec 5, on the live calc. The search runs off the main thread (CalcActions.reverse); a skeleton shows meanwhile. */
@Composable
internal fun ReverseTab(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier) {
    var goal by rememberSaveable { mutableStateOf(ReverseGoal.SURVIVE) }
    var hits by rememberSaveable { mutableIntStateOf(1) }
    val result by produceState<ReverseResult?>(null, state.inputs, goal, hits) {
        value = null
        value = actions.reverse(state.inputs, goal, hits)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionCard("Reverse calc", icon = VoxelIcons.tiers) {
            Text(headline(state.attacker.species.name, state.move.name, state.defender.species.name), style = MaterialTheme.typography.labelLarge)
            SegmentedControl(listOf("Defender bulk", "Attacker power"), goal.ordinal, { goal = ReverseGoal.entries[it] }, Modifier.fillMaxWidth())
            SegmentedControl(reverseChoices(goal), hits - 1, { hits = it + 1 }, Modifier.fillMaxWidth())
        }
        val r = result
        if (r == null) SkeletonBlock(Modifier.fillMaxWidth().height(140.dp)) else ReverseAnswer(r, state, actions)
    }
}

@Composable
private fun ReverseAnswer(r: ReverseResult, state: CalcUiState, actions: CalcActions) {
    val side = if (r.goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER
    val species = if (side == CalcSide.DEFENDER) state.defender.species else state.attacker.species
    SectionCard(title = null) {
        // Icon + words: met, impossible, or the answer.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(if (r.alreadyMet) PixelIcons.check else if (r.plans.isEmpty()) PixelIcons.warn else PixelIcons.info, null)
            Text(reverseStatus(r, state.move.name, state.maxSpPerStat, state.maxSpTotal), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        val stat = r.stat ?: return@SectionCard
        r.plans.forEach { plan ->
            Text(planLine(plan, stat, r.goal, species.baseStats), style = MaterialTheme.typography.bodyLarge)
            PixelButton("Use this build", { actions.onApplyBuild(side, plan) }, style = PixelButtonStyle.Secondary)
        }
    }
}
```

(`headline` is in `CalcFormat.kt`.)

- [ ] **Step 5: Create `feature/calc/SavedTab.kt`**

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.breakAfterHyphen

/** Spec 2: saved calcs (deletable, with Undo) and recent calcs. Tapping a row opens it on the Damage tab. */
@Composable
internal fun SavedTab(
    saved: List<SavedCalcRow>, history: List<SavedCalcRow>, onOpen: (SavedCalcRow) -> Unit, onDelete: (SavedCalcRow) -> Unit,
    onClearHistory: () -> Unit, modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionCard("Saved", icon = VoxelIcons.data) {
            if (saved.isEmpty()) Hint("Tap Save on the Damage tab to keep a calc here.")
            saved.forEach { row -> SavedRow(row, onOpen) { PixelIconButton(PixelIcons.cross, "Delete saved calc ${row.title}", { onDelete(row) }) } }
        }
        SectionCard(
            "Recent", icon = VoxelIcons.calc,
            trailing = if (history.isEmpty()) null else ({ PixelButton("Clear recent", onClearHistory, style = PixelButtonStyle.Secondary) }),
        ) {
            if (history.isEmpty()) Hint("Calcs you finish on the Damage tab appear here.")
            history.forEach { row -> SavedRow(row, onOpen, trailing = null) }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SavedRow(row: SavedCalcRow, onOpen: (SavedCalcRow) -> Unit, trailing: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open on the Damage tab") { onOpen(row) }.padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(breakAfterHyphen(row.title), style = MaterialTheme.typography.bodyLarge)
            Text(row.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}
```

- [ ] **Step 6: Screen (`feature/calc/CalcScreen.kt`)**

Change `CalcScreen`'s signature to:

```kotlin
fun CalcScreen(
    data: GameData, attackerRequests: Flow<String>, attackerSets: Flow<Side>, snackbar: SnackbarHostState, onMessage: (String) -> Unit,
    modifier: Modifier = Modifier, onSpeedTiers: () -> Unit = {}, onCounters: () -> Unit = {},
)
```

Collect the lists and wire delete-with-undo (imports: `androidx.compose.material3.SnackbarDuration`, `androidx.compose.material3.SnackbarHostState`, `androidx.compose.material3.SnackbarResult`, `androidx.compose.runtime.rememberCoroutineScope`, `kotlinx.coroutines.launch`):

```kotlin
    val saved by vm.saved.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    state?.let {
        CalcContent(
            it, vm, onMessage, modifier, onSpeedTiers = onSpeedTiers, onCounters = onCounters, saved = saved, history = history,
            onDeleteSaved = { row ->
                vm.deleteSaved(row.id) { entry, index ->
                    scope.launch {
                        val r = snackbar.showSnackbar("Saved calc deleted", actionLabel = "Undo", duration = SnackbarDuration.Long)
                        if (r == SnackbarResult.ActionPerformed) vm.restoreSaved(entry, index)
                    }
                }
            },
        )
    }
```

Change `CalcContent`'s signature to add, after `onSpeedTiers`:

```kotlin
    onCounters: () -> Unit = {},
    saved: List<SavedCalcRow> = emptyList(),
    history: List<SavedCalcRow> = emptyList(),
    onDeleteSaved: (SavedCalcRow) -> Unit = {},
    initialTool: CalcTool = CalcTool.DAMAGE,
```

and its body to switch tabs (the Damage tab content is today's body, unchanged apart from Task 10):

```kotlin
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    // …
        ToolsRow(tool) { t ->
            when (t) {
                CalcTool.TIERS -> onSpeedTiers()
                CalcTool.COUNTERS -> onCounters()
                else -> tool = t
            }
        }
        when (tool) {
            CalcTool.REVERSE -> ReverseTab(state, actions, card)
            CalcTool.SAVED -> SavedTab(saved, history, { actions.onLoad(it.inputs); tool = CalcTool.DAMAGE }, onDeleteSaved, actions::onClearHistory, card)
            else -> { /* today's Damage tab: ResultCard … footnote */ }
        }
```

Add previews for the two new tabs next to the existing ones:

```kotlin
@Preview(showBackground = true, heightDp = 1200) @Composable private fun CalcReverseLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, initialTool = CalcTool.REVERSE) } }
@Preview(showBackground = true, heightDp = 1200, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcSavedDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, initialTool = CalcTool.SAVED) } }
```

- [ ] **Step 7: App wiring (`ui/PokiHelpAppUi.kt`)**

In `composable(Routes.CALC)`, pass `snackbar` after the two flows: `CalcScreen(it, …, …, snackbar, onMessage = …, onSpeedTiers = …)`. (`onCounters` is wired in Task 13.)

- [ ] **Step 8: Run the tests and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

Run: `grep -rniE "coming soon|coming with" app/src/main/java/app/pokihelp/feature/calc`
Expected: no output. Every tool in the row now exists, and Task 10 replaced the Combo and Save benchmark placeholders with Compare and Save (spec 2 and 4).

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/app/pokihelp app/src/test/java/app/pokihelp/feature/calc
git commit -m "Add the Reverse calc and Saved tabs to the calc tools row

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 12: Stat tiers "My team" mode (UI)

**Files:**
- Create: `feature/teams/TeamPicker.kt`
- Modify: `feature/speed/SpeedScreen.kt`
- Test: `feature/speed/SpeedLogicTest.kt`

**Interfaces:**
- Consumes: Task 7 state and actions.
- Produces: `TeamPickerRow(teams: List<Team>, selectedId: String?, onSelect: (String) -> Unit, modifier)` (used again in Task 13); `fun teamRowSpoken(r: TeamSpeedRow): String`.

- [ ] **Step 1: Write the failing test**

Append to `SpeedLogicTest`:

```kotlin
    @Test fun teamRowReadsAsOneSentence() {
        val rows = teamSpeedRows(data, teamOf(snorlaxSlot).slots, opponent = 169, myTailwind = false, trickRoom = false)
        assertEquals("Snorlax. Speed 75, Choice Scarf. Moves after.", teamRowSpoken(rows.single()))
        val none = teamSpeedRows(data, teamOf(weavileSlot).slots, opponent = null, myTailwind = false, trickRoom = false)
        assertEquals("Weavile. Speed 194.", teamRowSpoken(none.single()))
    }
```

- [ ] **Step 2: Run the test to see it fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.speed.SpeedLogicTest"`
Expected: compilation fails (`teamRowSpoken` unresolved).

- [ ] **Step 3: Add `teamRowSpoken` to `feature/speed/SpeedLogic.kt`**

```kotlin
/** What TalkBack reads for a team row: name, Speed, Scarf, verdict. */
fun teamRowSpoken(r: TeamSpeedRow): String =
    "${r.species.name}. Speed ${r.speed}" + (if (r.scarf) ", Choice Scarf" else "") + "." + (r.order?.let { " ${speedVerdict(it)}." } ?: "")
```

- [ ] **Step 4: Create `feature/teams/TeamPicker.kt`**

```kotlin
package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.components.PixelFilterChip

/** One chip per saved team, in the store's order; used by Speed check and Counters. */
@Composable
fun TeamPickerRow(teams: List<Team>, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(teams, key = { it.id }) { t -> PixelFilterChip(t.name.ifBlank { "Untitled team" }, t.id == selectedId, { onSelect(t.id) }) }
    }
}
```

- [ ] **Step 5: Screen (`feature/speed/SpeedScreen.kt`)**

Factory (import `app.pokihelp.ui.LocalAppContainer`):

```kotlin
    val container = LocalAppContainer.current
    val vm: SpeedViewModel = viewModel(key = "speed-${data.dataVersion}", factory = viewModelFactory { initializer { SpeedViewModel(data, container.teams.teams) } })
```

`PinSummary` gets `emptyLabel: String = "Compare a Pokémon"` and uses it for the button text.

In `SpeedContent`, add as the first item, and move the stat-chip row's `padding(top = Spacing.md)` onto it:

```kotlin
        item {
            SegmentedControl(listOf("All Pokémon", "My team"), if (i.teamMode) 1 else 0, { actions.onTeamMode(it == 1) }, Modifier.fillMaxWidth().padding(top = Spacing.md))
        }
```

Wrap today's items from the stat chips through the type chips in `if (!i.teamMode) { … }` (the Tailwind/Trick Room row, the sticky header and the tier rows stay for All Pokémon). Then add the team-mode items, so the whole list reads:

```kotlin
        if (i.teamMode) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelFilterChip("My Tailwind", i.myTailwind, { actions.onMyTailwind(!i.myTailwind) })
                    PixelFilterChip("Their Tailwind", i.tailwind, { actions.onTailwind(!i.tailwind) })
                    PixelFilterChip("Trick Room", i.trickRoom, { actions.onTrickRoom(!i.trickRoom) })
                }
            }
            if (state.teams.isEmpty()) item {
                EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.")
            } else {
                item { TeamPickerRow(state.teams, state.team?.id, actions::onTeam) }
                stickyHeader {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(top = 8.dp, bottom = 4.dp)) {
                        PinSummary(state, onAdjust = { adjust = true }, onPick = { picker = true }, emptyLabel = "Pick the opponent")
                    }
                }
                if (state.teamRows.isEmpty()) item {
                    Text("This team has no Pokémon yet.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(state.teamRows) { TeamSpeedRowView(it) }
            }
        } else {
            // today's Tailwind/Trick Room chips, sticky header, empty state and tier rows, unchanged
        }
```

Add the row (it reuses `Num`, `verdictIcon` and the tier row's sizes):

```kotlin
@Composable
private fun TeamSpeedRowView(r: TeamSpeedRow) {
    val s = r.species
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).semantics(mergeDescendants = true) { contentDescription = teamRowSpoken(r) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpriteSlot(s.spriteId, s.types.first(), 48.dp, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(breakAfterHyphen(s.name), Modifier.realName(s.name), style = MaterialTheme.pokiType.cardTitle)
            if (r.scarf) Text("Choice Scarf", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.order?.let { o ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(verdictIcon(o, StatKind.SPE), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(speedVerdict(o), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Num(r.speed, bold = true)
    }
}
```

(No list keys on team rows: a team may hold the same species twice.)

- [ ] **Step 6: Run the tests and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature app/src/test/java/app/pokihelp/feature/speed
git commit -m "Add a My team mode to Stat tiers: your team's Speed and turn order against one opponent

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 13: Counters screen and the report in the team editor (UI)

**Files:**
- Create: `feature/teams/StatusTag.kt`, `feature/teams/CounterScreen.kt`
- Modify: `feature/teams/TeamEditorScreen.kt`, `ui/PokiHelpAppUi.kt`
- Test: `feature/teams/CounterScreenTest.kt` (create), `ui/RoutesTest.kt` (create)

**Interfaces:**
- Consumes: Tasks 8–9 (`findCounters`, `CounterRow`, `Matchup`, `Hit`, `ThreatSummary`, `threatLabel`, `teamOffense`, `vm.threats`), Task 12 `TeamPickerRow`, `SpeciesPickerSheet` (calc, internal).
- Produces:
  - `enum class StatusTone { GOOD, WARN, BAD, NEUTRAL }`, `StatusTag(text, icon, tone, modifier)`.
  - `data class CounterUiState(val threat: Species?, val teams: List<Team>, val team: Team?, val rows: List<CounterRow>, val roster: List<Species>)`, `fun buildCounterState(data: GameData, threatId: String?, teams: List<Team>, teamId: String?, doubles: Boolean, roster: List<Species>): CounterUiState`, `fun dealtLine(h: Hit?): String`, `fun takenLine(h: Hit?): String`, `const val THREAT_NOTE`, `CounterViewModel`, `CounterScreen(data, threat: String?, team: String?, modifier)`.
  - `Routes.COUNTERS = "counters?threat={threat}&team={team}"`, `fun Routes.counters(threat: String? = null, team: String? = null): String`.
  - `TeamEditorScreen(…, onOpenCounters: (threat: String, team: String) -> Unit = { _, _ -> })`.

- [ ] **Step 1: Write the failing tests**

Create `feature/teams/CounterScreenTest.kt`:

```kotlin
package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterScreenTest {
    private val data = RealData.data
    private val roster = attackerRoster(data, calcRoster(data))
    private val teams = listOf(teamOf(weavileSlot).copy(id = "a", name = "A"), teamOf(snorlaxSlot).copy(id = "b", name = "B"))

    @Test fun stateDefaultsToTheFirstTeamAndFollowsTheChoice() {
        val s = buildCounterState(data, "garchomp", teams, teamId = null, doubles = true, roster = roster)
        assertEquals("a", s.team!!.id)
        assertEquals(listOf("weavile"), s.rows.map { it.species.id })
        assertEquals("b", buildCounterState(data, "garchomp", teams, "b", true, roster).team!!.id)
        val none = buildCounterState(data, "notamon", teams, null, true, roster)
        assertNull(none.threat)
        assertTrue(none.rows.isEmpty())
    }

    @Test fun linesReadPlainly() {
        val row = buildCounterState(data, "garchomp", teams, null, true, roster).rows.single()
        assertTrue(dealtLine(row.dealt).startsWith("Triple Axel: "))
        assertTrue(dealtLine(row.dealt).endsWith(" · OHKO"))
        assertTrue(takenLine(row.taken).startsWith("Takes "))
        assertEquals("No damaging move it can use", dealtLine(null))
        assertEquals("Takes no damage", takenLine(null))
    }
}
```

Create `ui/RoutesTest.kt`:

```kotlin
package app.pokihelp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {
    @Test fun countersRoute() {
        assertEquals("counters", Routes.counters())
        assertEquals("counters?threat=garchomp", Routes.counters("garchomp"))
        assertEquals("counters?threat=garchomp&team=t1", Routes.counters("garchomp", "t1"))
    }
}
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.teams.CounterScreenTest" --tests "app.pokihelp.ui.RoutesTest"`
Expected: compilation fails (`buildCounterState`, `dealtLine`, `Routes.counters` unresolved).

- [ ] **Step 3: Create `feature/teams/StatusTag.kt`**

```kotlin
package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors

enum class StatusTone { GOOD, WARN, BAD, NEUTRAL }

/** Icon + word on a container colour (plan ruling 14): the shape of the "Weak spot" tag, for every verdict in the team tools. */
@Composable
fun StatusTag(text: String, icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val (bg, fg) = when (tone) {
        StatusTone.GOOD -> x.successContainer to x.onSuccessContainer
        StatusTone.WARN -> x.warningContainer to x.onWarningContainer
        StatusTone.BAD -> c.errorContainer to c.onErrorContainer
        StatusTone.NEUTRAL -> c.surfaceContainerHigh to c.onSurface
    }
    Row(
        modifier.pixelSurface(shape = PixelShapes.c2, fill = bg, shadowOffset = 2.dp).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(icon, null, tint = fg)
        PixelText(text, color = fg, maxLines = Int.MAX_VALUE)
    }
}
```

(Copy the `PixelShapes`, `pixelSurface` and `pokiColors` import lines from `TeamEditorScreen.kt` if their packages differ.) In `TeamEditorScreen.kt`'s `DefenseRow`, replace the weak-spot `Row { … }` with `if (cov.weakSpot) StatusTag("Weak spot", PixelIcons.warn, StatusTone.BAD)`.

- [ ] **Step 4: Create `feature/teams/CounterScreen.kt`**

```kotlin
package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.speed.speedVerdict
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

const val THREAT_NOTE = "The threat is built to hit hard: a nature and 32 SP for its better attacking stat, 32 Speed SP, 2 HP SP, no item, " +
    "and the strongest move it learns against each member. Abilities other than Intimidate are not modelled."

data class CounterUiState(val threat: Species?, val teams: List<Team>, val team: Team?, val rows: List<CounterRow>, val roster: List<Species>)

/** The chosen team (or the first), the threat if the data has it, and the counter rows. */
fun buildCounterState(data: GameData, threatId: String?, teams: List<Team>, teamId: String?, doubles: Boolean, roster: List<Species>): CounterUiState {
    val threat = threatId?.let(data.speciesById::get)
    val team = teams.firstOrNull { it.id == teamId } ?: teams.firstOrNull()
    val rows = if (threat != null && team != null) findCounters(data, team.slots, threat, doubles) else emptyList()
    return CounterUiState(threat, teams, team, rows, roster)
}

/** "Triple Axel: 270.3–318.4% · OHKO". */
fun dealtLine(h: Hit?): String =
    if (h == null) "No damaging move it can use" else "${h.move.name}: ${formatRange(h.damage.minPercent, h.damage.maxPercent)} · ${badgeText(h.ko)}"

/** "Takes 60.1–71.2% from Dragon Claw · 2HKO". */
fun takenLine(h: Hit?): String =
    if (h == null) "Takes no damage" else "Takes ${formatRange(h.damage.minPercent, h.damage.maxPercent)} from ${h.move.name} · ${badgeText(h.ko)}"

interface CounterActions {
    fun onThreat(id: String) {}
    fun onTeam(id: String) {}
}

/** Many damage calcs per change, so the state is built on a background thread; a newer choice replaces an older result. */
@OptIn(ExperimentalCoroutinesApi::class)
class CounterViewModel(
    private val data: GameData, teams: Flow<TeamsState>, format: Flow<BattleFormat>, threat: String?, team: String?,
) : ViewModel(), CounterActions {
    private val roster = attackerRoster(data, calcRoster(data))
    private val choice = MutableStateFlow(threat to team)
    val state: StateFlow<CounterUiState?> = combine(choice, teams, format.catch { emit(BattleFormat.DOUBLES) }) { c, t, f -> Triple(c, t.teams, f) }
        .mapLatest { (c, t, f) -> withContext(Dispatchers.Default) { buildCounterState(data, c.first, t, c.second, f == BattleFormat.DOUBLES, roster) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    override fun onThreat(id: String) { choice.value = id to choice.value.second }
    override fun onTeam(id: String) { choice.value = choice.value.first to id }
}

@Composable
fun CounterScreen(data: GameData, threat: String?, team: String?, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val vm: CounterViewModel = viewModel(
        key = "counters-$threat-$team-${data.dataVersion}",
        factory = viewModelFactory { initializer { CounterViewModel(data, container.teams.teams, container.preferences.format, threat, team) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonBlock(modifier.fillMaxWidth().padding(screenPadding()).height(240.dp)) else CounterContent(s, vm, modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CounterContent(state: CounterUiState, actions: CounterActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false) {
    var picker by rememberSaveable { mutableStateOf(pickerOpen) }
    val t = state.threat
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SectionCard("Threat", icon = VoxelIcons.shield) {
            if (t == null) PixelButton("Pick a threat", { picker = true }, Modifier.fillMaxWidth())
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SpriteSlot(t.spriteId, t.types.first(), 48.dp, contentDescription = null)
                Text(breakAfterHyphen(t.name), Modifier.weight(1f).realName(t.name), style = MaterialTheme.typography.titleMedium)
                PixelButton("Change", { picker = true }, style = PixelButtonStyle.Secondary)
            }
            Text(THREAT_NOTE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.")
        } else {
            TeamPickerRow(state.teams, state.team?.id, actions::onTeam)
            if (t != null && state.rows.isEmpty()) Text("This team has no Pokémon yet.", style = MaterialTheme.typography.bodyMedium)
            state.rows.forEach { CounterRowCard(it) }
        }
    }
    if (picker) SpeciesPickerSheet(state.roster, { actions.onThreat(it); picker = false }, { picker = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterRowCard(r: CounterRow) {
    val (icon, tone) = when (r.matchup) {
        Matchup.WINS -> PixelIcons.check to StatusTone.GOOD
        Matchup.SPEED_TIE -> PixelIcons.compare to StatusTone.WARN
        Matchup.LOSES -> PixelIcons.cross to StatusTone.BAD
    }
    PixelCard(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), 48.dp, contentDescription = null)
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(breakAfterHyphen(r.species.name), Modifier.realName(r.species.name), style = MaterialTheme.typography.titleMedium)
                StatusTag(r.matchup.label, icon, tone)
            }
        }
        Text(dealtLine(r.dealt), style = MaterialTheme.typography.bodyMedium)
        Text(takenLine(r.taken), style = MaterialTheme.typography.bodyMedium)
        Text("${speedVerdict(r.order)}: ${r.speed} vs ${r.threatSpeed} Speed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
```

- [ ] **Step 5: Route, title and entry points (`ui/PokiHelpAppUi.kt`)**

In `Routes`:

```kotlin
    const val COUNTERS = "counters?threat={threat}&team={team}"
    fun counters(threat: String? = null, team: String? = null): String = buildString {
        append("counters")
        val args = listOfNotNull(threat?.let { "threat=$it" }, team?.let { "team=$it" })
        if (args.isNotEmpty()) append("?").append(args.joinToString("&"))
    }
```

In the sub-screen title `when (route)`, add `Routes.COUNTERS -> "Counters" to VoxelIcons.shield`.

Add the destination after `Routes.SPEED`:

```kotlin
                            composable(
                                Routes.COUNTERS,
                                arguments = listOf(
                                    navArgument("threat") { type = NavType.StringType; nullable = true; defaultValue = null },
                                    navArgument("team") { type = NavType.StringType; nullable = true; defaultValue = null },
                                ),
                            ) { entry -> Dissolving {
                                data?.let { CounterScreen(it, entry.arguments?.getString("threat"), entry.arguments?.getString("team")) } ?: LoadingSkeleton()
                            } }
```

In `composable(Routes.CALC)`, pass `onCounters = { nav.navigate(Routes.counters()) { launchSingleTop = true } }`. In `composable(Routes.TEAM)`, pass `onOpenCounters = { threat, team -> if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.counters(threat, team)) }`.

Team ids are UUIDs and species ids are lowercase letters and digits, so neither needs URL encoding.

- [ ] **Step 6: The report in the team editor (`feature/teams/TeamEditorScreen.kt`)**

`TeamEditorScreen` gets `onOpenCounters: (String, String) -> Unit = { _, _ -> }`, collects `val threats by vm.threats.collectAsStateWithLifecycle()`, and passes `threats = threats, onOpenCounters = { onOpenCounters(it, s.ui.team.id) }` to `TeamEditorContent`, which gains `threats: List<ThreatSummary> = emptyList()` and `onOpenCounters: (String) -> Unit = {}` and passes them to `Overview(state, threats, onOpenCounters, pad)`.

In `Overview`, after the "Team weaknesses" card (imports: `app.pokihelp.core.domain.multiplierText`, `app.pokihelp.core.designsystem.components.TypeChip`, `app.pokihelp.core.designsystem.components.SpriteSlot`):

```kotlin
        PixelCard {
            PixelText("Coverage gaps")
            Text("The best hit your team's damaging moves land on each single type. Move types only.", style = t.body, color = c.onSurfaceVariant)
            val gaps = state.offense.filter { it.gap }
            when {
                state.offense.isEmpty() -> Text("Add damaging moves to see coverage.", style = t.body)
                gaps.isEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.check, "OK", tint = MaterialTheme.pokiColors.success)
                    Text("No gaps: every type is hit super-effectively.", style = t.body)
                }
                else -> gaps.forEach { CoverageRow(it) }
            }
        }
        PixelCard {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelText("Meta threats", Modifier.weight(1f))
                StatusTag("Sample", PixelIcons.info, StatusTone.NEUTRAL) // sample usage until Release D
            }
            Text("Top Pokémon by usage, run through the counter finder. Tap one to see who beats it.", style = t.body, color = c.onSurfaceVariant)
            if (state.slots.none { it.species != null }) Text("Add Pokémon to see how your team handles them.", style = t.body)
            else if (threats.isEmpty()) SkeletonBlock(Modifier.fillMaxWidth().height(48.dp))
            else threats.forEach { ThreatRow(it) { onOpenCounters(it.species.id) } }
        }
```

and the two rows:

```kotlin
@Composable
private fun CoverageRow(cov: OffenseCoverage) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeChip(cov.type)
        Text("Best ${multiplierText(cov.best)}", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        if (cov.resistsAll) StatusTag("Resists all", PixelIcons.warn, StatusTone.WARN)
    }
}

@Composable
private fun ThreatRow(s: ThreatSummary, onOpen: () -> Unit) {
    val (icon, tone) = when (s.level) {
        ThreatLevel.DANGER -> PixelIcons.warn to StatusTone.BAD
        ThreatLevel.WATCH -> PixelIcons.clock to StatusTone.WARN
        ThreatLevel.HANDLED -> PixelIcons.check to StatusTone.GOOD
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open counters") { onOpen() }
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(s.species.spriteId, s.species.types.first(), 40.dp, contentDescription = null)
        Text(breakAfterHyphen(s.species.name), Modifier.weight(1f).realName(s.species.name), style = MaterialTheme.pokiType.body)
        StatusTag(threatLabel(s), icon, tone)
        PixelIcon(PixelIcons.chevronRight, null)
    }
}
```

`PixelText(text, modifier)` takes a modifier second; if `Modifier.weight` cannot reach it, wrap it in `Box(Modifier.weight(1f))`.

- [ ] **Step 7: Run the tests and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp app/src/test/java/app/pokihelp
git commit -m "Add the Counters screen and the coverage and meta threat report to the team editor

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Acceptance (after Task 13)

- [ ] `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug` is green; the test count is 593 plus the new tests, with no test deleted (`git diff --stat main -- app/src/test` shows no removed test file).
- [ ] `grep -rniE "coming soon|coming with" app/src/main/java/app/pokihelp/feature/calc` finds nothing (no placeholder message for a tool that now exists).
- [ ] Install on the emulator and check, at 411dp/font 1.0 and 320dp/font 1.3, light and dark, portrait with the bottom bar and landscape with the nav rail:
  - Damage tab: Garchomp Scale Shot shows the Hits stepper (2–5, default 3) and per-hit rolls; Umbreon Foul Play reads "Target's Attack boost"; Corviknight Body Press reads "Defense boost" and its Def; Pelipper Weather Ball in Rain reads Water and 100 BP; the speed line flips with Trick Room; presets scroll in one row with the card collapsed and "Clear all" keeps Doubles/Singles.
  - Compare: pin, change B's move, Swap A and B, Close compare; two rows on a phone, two columns on a tablet or in landscape.
  - Save twice ("Calc saved", then "Already saved"); the Saved tab lists it; delete and Undo; Recent fills after edits and clears.
  - Reverse calc: Survive 1 hit and OHKO show a skeleton, then the answer; "Use this build" changes the calc and the answer turns to "Already …".
  - Stat tiers → My team: no teams shows the empty state; with teams, rows show Speed and "Moves first/after/Speed tie" with icons; Trick Room puts the slowest first.
  - Counters from the tools row and from a meta threat row in the team editor (that team preselected); rows show "Wins/Speed tie/Loses" with icons.
  - Team editor Overview: Coverage gaps and Meta threats (with the "Sample" tag).
  - No text is cut or broken mid-word anywhere above; every icon-only button reads its description in TalkBack; Reduce motion leaves only the existing expand/collapse.
  - Airplane mode: every tool works.

## Self-review

- Spec coverage: 1 → Tasks 1–3, 10; 2 → 5, 11; 3 → 4, 10; 4 → 4, 10; 5 → 6, 11; 6 → 7, 12; 7 → 8, 13; 8 → 9, 13. Every roadmap item has a logic task and a UI task.
- Types used across tasks: `MoveDamage` (2 → 3, 6, 8, 10), `damageOf`/`koOf` (3 → 4, 6, 8), `withKnownIds`/`knownInputs` (4 → 5), `SpPlan`/`ReverseResult` (6 → 11), `TeamSpeedRow` (7 → 12), `CounterRow`/`Hit`/`Matchup` (8 → 9, 13), `ThreatSummary`/`OffenseCoverage` (9 → 13), `TeamPickerRow` (12 → 13). Names match at every use.
- Known soft spots for the implementer: numbers in test comments (damage ranges) were worked by hand; the assertions that matter check behaviour (minimality by brute force, order, verdicts), not those comments.
