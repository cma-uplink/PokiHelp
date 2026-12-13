# PokiHelp Part 2b: the Damage Calc screen

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Calc tab's "coming soon" screen with the flagship Damage Calc from `design/HANDOFF.md` §3 item 3. It opens on the handoff §4 example (Garchomp Earthquake into Incineroar, Doubles) and shows 94–112 of 202 HP, "7.8% chance to 2HKO".

**Architecture:**
- The finished engine in `core/domain/damage` (`calcDamage`, `koChance`, `verdict`) does all the maths. The calc adds no game maths of its own.
- `feature/calc/CalcLogic.kt` is pure Kotlin. It maps the screen's inputs (`CalcInputs`: two `Side`s plus the engine's own `Field`) to engine calls, and builds the whole `CalcUiState` in one function, `buildState`.
- `CalcViewModel` holds `CalcInputs`, rebuilds the state on every change, and follows the Doubles/Singles setting from `Preferences.format`.
- `CalcContent` is stateless and takes `CalcUiState` plus a `CalcActions` interface. This is the same pattern as Home: a ViewModel, a stateless Content, and light and dark previews.
- Wiring is manual: the route builds the ViewModel with `viewModelFactory` from `LocalAppContainer`.

**Tech stack:** Kotlin 2.5, Jetpack Compose (BOM 2026.12.00), Material 3, Navigation Compose, DataStore, Coil 3, JUnit 4, kotlinx-coroutines-test. These are all already in `gradle/libs.versions.toml`.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-v1-design.md`. Section 13 (amendments for Part 2) is binding and overrides sections 6.3, 6.4 and 7. The screen spec is `design/HANDOFF.md`:
- §3 item 3 is the screen.
- §1 is the design system.
- §4 is the game logic and the acceptance example.
- The mocks are the four PNGs in `design/03-calc/`: `damage-calc_*` and `damage-calc-field-and-combo_*`.

## Global Constraints

- No new library dependencies. Use only the libraries already in `gradle/libs.versions.toml`. If a step seems to need one, stop and ask the user first (handoff: "Ask me before adding any dependency not listed above").
- Fonts are bundled files in `app/src/main/res/font/`:
  - Roboto Flex and Roboto Mono, under SIL OFL 1.1.
  - The license text is in `licenses/OFL-RobotoFlex.txt` and `licenses/OFL-RobotoMono.txt`.
- Icons are Material Symbols Rounded, converted to vector drawables in `app/src/main/res/drawable/` (Apache 2.0).
- Packages:
  - `app.pokihelp.core.designsystem`
  - `app.pokihelp.core.data` (existing)
  - `app.pokihelp.core.domain` (existing)
  - `app.pokihelp.core.data.update`
  - `app.pokihelp.feature.<name>`. This plan adds `app.pokihelp.feature.calc`.
- No Hilt and no Room.
- Visual source:
  - `design/HANDOFF.md` gives the exact tokens. Copy its color values verbatim.
  - The PNGs in `design/` set the layout. `design/README.md` says which design pass wins.
  - Open the relevant PNG (light and dark) before writing each screen.
- Every screen and component has `@Preview`s in light and dark.
- Accessibility:
  - WCAG AA contrast.
  - 48dp touch targets.
  - Body text at least 14sp. Nothing functional under 12sp.
  - `contentDescription` on every icon-only button.
  - Status is never shown by color alone. Always pair an icon with a word.
- Never invent game data. Data comes from:
  - `GameData`, or computations on it;
  - the engine;
  - `core/data/sample/*.json` (handoff values only).

  Placeholders are clearly marked.
- Disclaimer text, exact: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."
- Signing key fingerprint (SHA-256), public: `DC:2C:07:F3:8B:F5:66:C2:C0:BD:A5:B0:31:17:BF:54:57:99:52:87:63:11:C8:DD:9B:60:F3:FF:07:1A:18:69`.
- The release signing key is kept outside the repo; the controller gives its location when a task needs it. Never print the password, commit it, or copy the keystore into the repo.
- Releases repo: `cma-uplink/PokiHelp`. The latest-release API URL is `https://api.github.com/repos/cma-uplink/PokiHelp/releases/latest`.
- Version: `versionCode = major*10000 + minor*100 + patch`. This plan does **not** change the version. It stays `0.2.0` (versionCode 200). The controller asks the user before any release.
- Local environment:
  - Use JDK 17 (`JAVA_HOME`); the controller gives the local JDK and Android SDK paths in each dispatch.
  - Emulator: use the existing AVD `cma_16` only. Never create, modify, wipe or delete AVDs.
  - You may install and uninstall `app.pokihelp` on the emulator.
- Git:
  - Work on a new branch, `part2b-damage-calc`, created from `part2a-shell-home` at `bc10478` before Task 1: `git switch -c part2b-damage-calc bc10478`.
  - Commit messages are plain English and end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
  - Never push. Never create tags.
- Each task runs `./gradlew testDebugUnitTest assembleDebug` (from the repo root, Git Bash, with `JAVA_HOME` set) before committing.
- Calc-specific rules:
  - The engine is the only source of damage numbers. Never hard-code a damage value in UI code.
  - **Items:** the item list is a fixed in-app list of the items the engine models: none, Life Orb, Expert Belt, Choice Band, Choice Specs, Sitrus Berry. A Mega holds its own stone. *Reason:* `champions.json` has 182 item ids and names, but no item effects. Listing them all would show items the engine silently ignores. Item display names still come from `GameData.itemsById`.
  - **Current HP:** the calc always assumes full HP. `koChance` uses `hp` as both max and starting HP. The screen has no current-HP control, and the footnote says "Damage assumes full HP".
  - **Abilities:** none are applied. The only exception is Intimidate, which is an explicit toggle. The footnote says so.
  - **Tailwind:** shown but inert, labelled "Speed only; doesn't change damage". The engine has no Speed step.
  - **Placeholders:**
    - "Auto-fill meta set" is shown disabled. There is no live meta data.
    - Combo and Save benchmark show the snackbar "Combo calcs arrive soon" / "Saved benchmarks arrive with Teams".
    - The four other tool chips show "<Tool> arrives soon".
    - The result card's optional combo block is not shown.

---

### Task 1: Calc state and engine mapping (pure Kotlin)

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/domain/damage/Damage.kt`. Make `SPREAD_TARGETS` public. It is the line `private val SPREAD_TARGETS = setOf("allAdjacent", "allAdjacentFoes")`.
- Modify: `app/src/main/java/app/pokihelp/core/domain/damage/KoChance.kt`. Append `VerdictKind` and `verdictKind`.
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcLogic.kt`
- Test: `app/src/test/java/app/pokihelp/feature/calc/CalcLogicTest.kt`
- Test: `app/src/test/java/app/pokihelp/core/domain/damage/KoChanceTest.kt` (append one test)

**Interfaces:**
- Consumes:
  - `GameData` (`speciesById`, `movesById`, `itemsById`, `rules.maxSpPerStat`, `rules.maxSpTotal`, `typeChart`).
  - `Species` (`id`, `num`, `name`, `types`, `baseStats`, `abilities.slot0/slot1/hidden`, `status`, `learnset`, `megaItem`, `isMega`, `isBattleOnly`).
  - `Move` (`id`, `name`, `type`, `category`, `power`, `target`).
  - `Stats(hp, atk, def, spa, spd, spe)` with `get(Stat)`, `total` and `Stats.ZERO`.
  - `Stat`, `Nature` and `statsAt50(base, sp, nature, maxSpPerStat)` from `app.pokihelp.core.domain`.
  - From `app.pokihelp.core.domain.damage`:
    - `Battler(types, stats, boosts, item, burned, grounded)`
    - `Field(doubles, weather, terrain, reflect, lightScreen, auroraVeil, helpingHand, friendGuard, crit, spreadHitsMultiple)`
    - `calcDamage(attacker, defender, move, field, chart): DamageResult`
    - `koChance(rolls, hp, maxHits, sitrus): KoResult?`
    - `verdict(KoResult?): String`
- Produces (later tasks rely on these exact names):
  - In `app.pokihelp.core.domain.damage`:
    - `val SPREAD_TARGETS: Set<String>`
    - `enum class VerdictKind { OHKO, GUARANTEED, CHANCE, SURVIVES }`
    - `fun verdictKind(ko: KoResult?): VerdictKind`
  - In `app.pokihelp.feature.calc`:
    - `val CALC_ITEMS: List<String?>`
    - `const val MAX_HITS = 5`
    - `data class Side(speciesId: String, nature: Nature, sp: Stats, item: String?, moveId: String?, boost: Int = 0, burned: Boolean = false, intimidate: Boolean = false)`
    - `data class CalcInputs(attacker: Side, defender: Side, field: Field = Field(), tailwind: Boolean = false)`
    - `data class SideView(species: Species, stats: Stats, itemName: String)`
    - `data class MoveOption(move: Move, supported: Boolean)`
    - `data class ItemChoice(id: String?, name: String)`
    - `data class ItemOption(id: String?, name: String, minPercent: Double, maxPercent: Double, verdict: String)`
    - `data class Verdict(text: String, kind: VerdictKind)`
    - `data class CalcUiState(inputs, attacker: SideView, defender: SideView, move: Move, moves: List<MoveOption>, result: DamageResult, ko: KoResult?, verdict: Verdict, sentence: String, sitrus: Boolean, itemStrip: List<ItemOption>, items: List<ItemChoice>, roster: List<Species>, attackerRoster: List<Species>, canSwap: Boolean, maxSpTotal: Int)`
    - `fun itemName(data, id: String?): String`
    - `fun calcRoster(data): List<Species>`
    - `fun attackerRoster(data, roster): List<Species>`
    - `fun moveOptions(data, species): List<MoveOption>`
    - `fun defaultMoveId(data, species): String?`
    - `fun withSpecies(side, species, data): Side`
    - `fun withSp(sp, stat, value, maxPer, maxTotal): Stats`
    - `fun attackerBattler(data, side, move, opponentIntimidate: Boolean): Battler`
    - `fun defenderBattler(data, side): Battler`
    - `fun verdictOf(ko, immune): Verdict`
    - `fun shortVerdict(ko, immune): String`
    - `fun koSentence(defender, move, ko, immune, sitrus): String`
    - `fun defaultInputs(data): CalcInputs`
    - `fun swapSides(inputs): CalcInputs`
    - `fun buildState(inputs, data, roster = calcRoster(data), attackers = attackerRoster(data, roster)): CalcUiState`

- [ ] **Step 1: Create the branch.** Run `git switch -c part2b-damage-calc bc10478`.

- [ ] **Step 2: Write the failing `verdictKind` test.** Append this method inside `class KoChanceTest` in `KoChanceTest.kt`. It is the same package, so it needs no new imports.

```kotlin
    @Test fun verdictKinds() {
        assertEquals(VerdictKind.SURVIVES, verdictKind(null))
        assertEquals(VerdictKind.OHKO, verdictKind(KoResult(1, 1.0)))
        assertEquals(VerdictKind.GUARANTEED, verdictKind(KoResult(2, 1.0)))
        assertEquals(VerdictKind.CHANCE, verdictKind(KoResult(1, 0.5)))
        assertEquals(VerdictKind.CHANCE, verdictKind(KoResult(2, 20.0 / 256)))
    }
```

- [ ] **Step 3: Write the failing calc logic tests.** Create `app/src/test/java/app/pokihelp/feature/calc/CalcLogicTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.calcDamage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcLogicTest {
    private val data = RealData.data
    private val eq = data.movesById.getValue("earthquake")
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun opensOnTheHandoffExample() {
        val s = buildState(defaultInputs(data), data)
        assertEquals(listOf(94, 94, 96, 96, 96, 101, 101, 101, 101, 104, 104, 104, 109, 109, 109, 112), s.result.rolls)
        assertEquals(202, s.result.defenderHp)
        assertEquals(200, s.attacker.stats.atk)
        assertEquals(156, s.defender.stats.def)
        assertEquals(Verdict("7.8% chance to 2HKO", VerdictKind.CHANCE), s.verdict)
        assertEquals("Incineroar always survives one hit. Two hits KO 7.8% of the time, counting Sitrus Berry.", s.sentence)
        assertTrue(s.sitrus)
        assertEquals("Life Orb", s.attacker.itemName)
        assertEquals("earthquake", s.move.id)
        assertTrue(s.canSwap)
        assertEquals(66, s.maxSpTotal)
    }

    @Test fun intimidateIsAnAttackDropOnlyWhenOn() {
        val i = defaultInputs(data)
        assertEquals(mapOf(Stat.ATK to -1), attackerBattler(data, i.attacker, eq, opponentIntimidate = true).boosts)
        assertEquals(emptyMap<Stat, Int>(), attackerBattler(data, i.attacker, eq, opponentIntimidate = false).boosts)
        val off = buildState(i.copy(defender = i.defender.copy(intimidate = false)), data)
        val expected = calcDamage(
            attackerBattler(data, i.attacker, eq, false), defenderBattler(data, i.defender), eq, Field(), data.typeChart,
        )
        assertEquals(expected.rolls, off.result.rolls)
        assertTrue(off.result.max > 112)
    }

    @Test fun boostGoesToTheMovesAttackStat() {
        val i = defaultInputs(data)
        val draco = data.movesById.getValue("dracometeor")
        assertEquals(mapOf(Stat.SPA to 1, Stat.ATK to -1), attackerBattler(data, i.attacker.copy(boost = 1), draco, true).boosts)
        assertEquals(mapOf(Stat.ATK to 1), attackerBattler(data, i.attacker.copy(boost = 2), eq, true).boosts)
        assertEquals(mapOf(Stat.ATK to -6), attackerBattler(data, i.attacker.copy(boost = -6), eq, true).boosts)
    }

    @Test fun fieldAndFormatReachTheEngine() {
        val i = defaultInputs(data)
        for (field in listOf(Field(doubles = false, reflect = true), Field(doubles = true, reflect = true), Field(doubles = false))) {
            val expected = calcDamage(
                attackerBattler(data, i.attacker, eq, true), defenderBattler(data, i.defender), eq, field, data.typeChart,
            )
            assertEquals(field.toString(), expected.rolls, buildState(i.copy(field = field), data).result.rolls)
        }
    }

    @Test fun flyingTypesAreNotGrounded() {
        val side = Side("corviknight", Nature.HARDY, Stats.ZERO, null, null)
        assertFalse(defenderBattler(data, side).grounded)
        assertTrue(defenderBattler(data, side.copy(speciesId = "incineroar")).grounded)
    }

    @Test fun immunityReadsAsNoEffect() {
        val i = defaultInputs(data)
        val s = buildState(i.copy(defender = withSpecies(i.defender, species("corviknight"), data)), data)
        assertEquals(Verdict("No effect", VerdictKind.SURVIVES), s.verdict)
        assertEquals("Corviknight is immune to Earthquake.", s.sentence)
        assertTrue(s.itemStrip.all { it.verdict == "No effect" })
    }

    @Test fun rosterKeepsMegasAndDropsBattleOnlyAndUpcoming() {
        val ids = calcRoster(data).map { it.id }.toSet()
        assertTrue("garchompmega" in ids)
        assertTrue("ditto" in ids)
        for (id in listOf("aegislashblade", "mimikyubusted", "castformsunny", "palafinhero", "morpekohangry", "darkraimega"))
            assertFalse(id, id in ids)
        val attackers = attackerRoster(data, calcRoster(data)).map { it.id }
        assertFalse("ditto" in attackers) // Transform only: no damaging move
        assertTrue(attackerRoster(data, calcRoster(data)).all { defaultMoveId(data, it) != null })
    }

    @Test fun moveListMarksVariablePowerMovesUnsupported() {
        val opts = moveOptions(data, species("incineroar"))
        assertTrue(opts.none { it.move.category == "Status" })
        assertEquals(false, opts.first { it.move.id == "lowkick" }.supported)
        assertEquals(false, opts.first { it.move.id == "heatcrash" }.supported)
        assertEquals(true, opts.first { it.move.id == "flareblitz" }.supported)
        // supported moves come first
        assertEquals(opts.sortedBy { !it.supported }, opts)
    }

    @Test fun defaultMoveIsTheStrongestStab() {
        assertEquals("dracometeor", defaultMoveId(data, species("garchomp")))
        assertEquals("blastburn", defaultMoveId(data, species("incineroar")))
        assertNull(defaultMoveId(data, species("ditto")))
    }

    @Test fun pickingSpeciesSetsMoveIntimidateAndMegaStone() {
        val i = defaultInputs(data)
        val mega = withSpecies(i.attacker, species("garchompmega"), data)
        assertEquals("garchompite", mega.item)
        assertEquals("dracometeor", mega.moveId)
        assertTrue(buildState(i.copy(attacker = mega), data).itemStrip.isEmpty())
        assertNull(withSpecies(mega, species("garchomp"), data).item) // the stone does not carry over
        assertEquals("lifeorb", withSpecies(i.attacker, species("rillaboom"), data).item)
        assertTrue(withSpecies(i.attacker, species("incineroar"), data).intimidate)
        assertFalse(withSpecies(i.defender, species("garchomp"), data).intimidate)
    }

    @Test fun itemStripReusesTheEngine() {
        val i = defaultInputs(data)
        val s = buildState(i, data)
        assertEquals(listOf(null, "lifeorb", "choiceband", "expertbelt"), s.itemStrip.map { it.id })
        assertEquals(listOf("No item", "Life Orb", "Choice Band", "Expert Belt"), s.itemStrip.map { it.name })
        val noItem = calcDamage(
            attackerBattler(data, i.attacker.copy(item = null), eq, true), defenderBattler(data, i.defender), eq, Field(), data.typeChart,
        )
        assertEquals(noItem.minPercent, s.itemStrip[0].minPercent, 0.0)
        assertEquals(noItem.maxPercent, s.itemStrip[0].maxPercent, 0.0)
        assertEquals(94 * 100.0 / 202, s.itemStrip[1].minPercent, 1e-9)
        assertEquals("7.8% to 2HKO", s.itemStrip[1].verdict)
        val special = buildState(i.copy(attacker = i.attacker.copy(moveId = "dracometeor")), data)
        assertEquals("choicespecs", special.itemStrip[2].id)
    }

    @Test fun swapExchangesSidesUnlessTheDefenderCannotAttack() {
        val i = defaultInputs(data)
        val swapped = swapSides(i)
        assertEquals("incineroar", swapped.attacker.speciesId)
        assertEquals("garchomp", swapped.defender.speciesId)
        assertEquals(i.field, swapped.field)
        buildState(swapped, data) // builds without throwing
        val ditto = i.copy(defender = withSpecies(i.defender, species("ditto"), data))
        assertFalse(buildState(ditto, data).canSwap)
        assertEquals(ditto, swapSides(ditto))
    }

    @Test fun spRespectsPerStatAndTotalCaps() {
        val full = Stats(2, 32, 0, 0, 0, 32)
        assertEquals(full, withSp(full, Stat.DEF, 20, 32, 66))
        assertEquals(full, withSp(full, Stat.ATK, 40, 32, 66))
        assertEquals(Stats(2, 32, 0, 0, 0, 10), withSp(full, Stat.SPE, 10, 32, 66))
        assertEquals(0, withSp(Stats.ZERO, Stat.HP, -5, 32, 66).hp)
        assertEquals(2, withSp(Stats(32, 0, 32, 0, 0, 0), Stat.SPD, 5, 32, 66).spd)
    }

    @Test fun verdictsAndSentences() {
        assertEquals(Verdict("Survives 5+ hits", VerdictKind.SURVIVES), verdictOf(null, false))
        assertEquals(Verdict("Guaranteed OHKO", VerdictKind.OHKO), verdictOf(KoResult(1, 1.0), false))
        assertEquals(Verdict("Guaranteed 2HKO", VerdictKind.GUARANTEED), verdictOf(KoResult(2, 1.0), false))
        assertEquals(Verdict("No effect", VerdictKind.SURVIVES), verdictOf(null, true))
        assertEquals("7.8% to 2HKO", shortVerdict(KoResult(2, 20.0 / 256), false))
        assertEquals("Guaranteed 2HKO", shortVerdict(KoResult(2, 1.0), false))

        assertEquals("One hit always KOs Incineroar.", koSentence("Incineroar", "Earthquake", KoResult(1, 1.0), false, true))
        assertEquals("One hit KOs Incineroar 87.5% of the time.", koSentence("Incineroar", "Earthquake", KoResult(1, 0.875), false, false))
        assertEquals(
            "Incineroar always survives two hits. Three hits always KO.",
            koSentence("Incineroar", "Earthquake", KoResult(3, 1.0), false, false),
        )
        assertEquals("Incineroar survives five hits.", koSentence("Incineroar", "Earthquake", null, false, false))
        assertEquals("Incineroar is immune to Earthquake.", koSentence("Incineroar", "Earthquake", null, true, false))
    }
}
```

- [ ] **Step 4: Run the tests and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.*' --tests 'app.pokihelp.core.domain.damage.KoChanceTest'`
Expected: compilation FAILS with unresolved references (`buildState`, `VerdictKind`, ...).

- [ ] **Step 5: Engine edits.**
  - In `Damage.kt`, replace `private val SPREAD_TARGETS = setOf("allAdjacent", "allAdjacentFoes")` with:

    ```kotlin
    /** Move targets that hit more than one Pokémon (spread moves). */
    val SPREAD_TARGETS = setOf("allAdjacent", "allAdjacentFoes")
    ```

  - Append to `KoChance.kt`:

```kotlin
/** Badge style for a verdict: Guaranteed OHKO, Guaranteed nHKO, a % chance, or no KO. */
enum class VerdictKind { OHKO, GUARANTEED, CHANCE, SURVIVES }

fun verdictKind(ko: KoResult?): VerdictKind = when {
    ko == null -> VerdictKind.SURVIVES
    ko.chance < 1.0 -> VerdictKind.CHANCE
    ko.hits == 1 -> VerdictKind.OHKO
    else -> VerdictKind.GUARANTEED
}
```

- [ ] **Step 6: Create `CalcLogic.kt`.**

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.core.domain.damage.koChance
import app.pokihelp.core.domain.damage.verdict
import app.pokihelp.core.domain.damage.verdictKind
import app.pokihelp.core.domain.statsAt50
import java.util.Locale

/** shortcut: champions.json has no item effects, so the calc offers only the items the engine models; add ids here as the engine learns them. */
val CALC_ITEMS: List<String?> = listOf(null, "lifeorb", "expertbelt", "choiceband", "choicespecs", "sitrusberry")

/** koChance looks this many hits ahead; past it the verdict is "Survives 5+ hits". */
const val MAX_HITS = 5

/** One Pokémon in the calc. Both sides carry every field so a swap is a plain exchange. */
data class Side(
    val speciesId: String,
    val nature: Nature,
    val sp: Stats,
    val item: String?,
    val moveId: String?,             // null only for species with no supported damaging move (Ditto); such a side never attacks
    val boost: Int = 0,              // attack-stat stage from the stepper, -6..6
    val burned: Boolean = false,
    val intimidate: Boolean = false, // this Pokémon's Intimidate is active against the other side
)

data class CalcInputs(
    val attacker: Side,
    val defender: Side,
    val field: Field = Field(),
    val tailwind: Boolean = false, // shortcut: the engine has no Speed step, so Tailwind is shown but inert; wire it in with Speed tiers
)

data class SideView(val species: Species, val stats: Stats, val itemName: String)
data class MoveOption(val move: Move, val supported: Boolean)
data class ItemChoice(val id: String?, val name: String)
data class ItemOption(val id: String?, val name: String, val minPercent: Double, val maxPercent: Double, val verdict: String)
data class Verdict(val text: String, val kind: VerdictKind)

data class CalcUiState(
    val inputs: CalcInputs,
    val attacker: SideView,
    val defender: SideView,
    val move: Move,
    val moves: List<MoveOption>,
    val result: DamageResult,
    val ko: KoResult?,
    val verdict: Verdict,
    val sentence: String,
    val sitrus: Boolean,
    val itemStrip: List<ItemOption>,
    val items: List<ItemChoice>,
    val roster: List<Species>,
    val attackerRoster: List<Species>,
    val canSwap: Boolean,
    val maxSpTotal: Int,
)

fun itemName(data: GameData, id: String?): String = if (id == null) "No item" else data.itemsById[id]?.name ?: id

/** Species a player can bring: legal, no battle-only formes (Megas stay, chosen via their stone). */
fun calcRoster(data: GameData): List<Species> =
    data.species.filter { it.status == "legal" && !it.isBattleOnly }.sortedWith(compareBy({ it.num }, { it.name }))

fun attackerRoster(data: GameData, roster: List<Species>): List<Species> = roster.filter { defaultMoveId(data, it) != null }

/** Damaging moves the species learns. basePower-0 moves (Low Kick, Heavy Slam, Seismic Toss...) are listed but unsupported. */
fun moveOptions(data: GameData, species: Species): List<MoveOption> =
    species.learnset.mapNotNull(data.movesById::get)
        .filter { it.category != "Status" }
        .map { MoveOption(it, supported = it.power > 0) }
        .sortedWith(compareBy({ !it.supported }, { it.move.name }))

/** Strongest supported STAB move, else the strongest supported move; null when there is none (Ditto). */
fun defaultMoveId(data: GameData, species: Species): String? =
    moveOptions(data, species).filter { it.supported }.map { it.move }
        .sortedWith(compareBy({ it.type !in species.types }, { -it.power }, { it.name }))
        .firstOrNull()?.id

fun withSpecies(side: Side, species: Species, data: GameData): Side = side.copy(
    speciesId = species.id,
    moveId = defaultMoveId(data, species),
    item = when {
        species.isMega -> species.megaItem
        side.item in CALC_ITEMS -> side.item
        else -> null // leaving a Mega: its stone does not carry over
    },
    boost = 0,
    intimidate = with(species.abilities) { "intimidate" in listOf(slot0, slot1, hidden) },
)

/** Sets one stat's SP, clamped to 0..[maxPer] and to what the [maxTotal] budget leaves. */
fun withSp(sp: Stats, stat: Stat, value: Int, maxPer: Int, maxTotal: Int): Stats {
    val room = maxTotal - (sp.total - sp[stat])
    val v = value.coerceIn(0, maxOf(0, minOf(maxPer, room)))
    return when (stat) {
        Stat.HP -> sp.copy(hp = v)
        Stat.ATK -> sp.copy(atk = v)
        Stat.DEF -> sp.copy(def = v)
        Stat.SPA -> sp.copy(spa = v)
        Stat.SPD -> sp.copy(spd = v)
        Stat.SPE -> sp.copy(spe = v)
    }
}

private fun physical(move: Move) = move.category == "Physical"

private fun statsOf(data: GameData, side: Side, species: Species) =
    statsAt50(species.baseStats, side.sp, side.nature, data.rules.maxSpPerStat)

/** The stepper boosts the move's attack stat; the defender's Intimidate adds Atk -1 on top. */
fun attackerBattler(data: GameData, side: Side, move: Move, opponentIntimidate: Boolean): Battler {
    val species = data.speciesById.getValue(side.speciesId)
    val boosts = HashMap<Stat, Int>()
    if (side.boost != 0) boosts[if (physical(move)) Stat.ATK else Stat.SPA] = side.boost
    if (opponentIntimidate) boosts.merge(Stat.ATK, -1, Int::plus)
    return Battler(
        types = species.types,
        stats = statsOf(data, side, species),
        boosts = boosts.mapValues { it.value.coerceIn(-6, 6) },
        item = side.item,
        burned = side.burned,
        grounded = "Flying" !in species.types, // Levitate and Air Balloon are not modelled
    )
}

fun defenderBattler(data: GameData, side: Side): Battler {
    val species = data.speciesById.getValue(side.speciesId)
    return Battler(
        types = species.types,
        stats = statsOf(data, side, species),
        item = side.item,
        burned = side.burned,
        grounded = "Flying" !in species.types,
    )
}

fun verdictOf(ko: KoResult?, immune: Boolean): Verdict = when {
    immune -> Verdict("No effect", VerdictKind.SURVIVES)
    ko == null -> Verdict("Survives $MAX_HITS+ hits", VerdictKind.SURVIVES)
    else -> Verdict(verdict(ko), verdictKind(ko))
}

/** Item-strip form: "7.8% to 2HKO". */
fun shortVerdict(ko: KoResult?, immune: Boolean): String = verdictOf(ko, immune).text.replace(" chance to ", " to ")

private val WORDS = listOf("zero", "one", "two", "three", "four", "five")

private fun pct(chance: Double) = String.format(Locale.ROOT, "%.1f%%", (chance * 100).coerceIn(0.1, 99.9))

/** The plain-English line under the HP bar. */
fun koSentence(defender: String, move: String, ko: KoResult?, immune: Boolean, sitrus: Boolean): String {
    val berry = if (sitrus) ", counting Sitrus Berry" else ""
    if (immune) return "$defender is immune to $move."
    if (ko == null) return "$defender survives ${WORDS[MAX_HITS]} hits$berry."
    if (ko.hits == 1) {
        return if (ko.chance >= 1.0) "One hit always KOs $defender." else "One hit KOs $defender ${pct(ko.chance)} of the time."
    }
    val before = ko.hits - 1
    val survives = "$defender always survives ${WORDS[before]} hit${if (before > 1) "s" else ""}."
    val n = WORDS[ko.hits].replaceFirstChar { it.uppercase() }
    return if (ko.chance >= 1.0) "$survives $n hits always KO$berry." else "$survives $n hits KO ${pct(ko.chance)} of the time$berry."
}

/** Handoff §4 acceptance example: Adamant Garchomp (Life Orb) Earthquake into Intimidate Impish Incineroar (Sitrus). */
fun defaultInputs(data: GameData): CalcInputs = CalcInputs(
    attacker = Side("garchomp", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "lifeorb", "earthquake"),
    defender = Side(
        "incineroar", Nature.IMPISH, Stats(32, 0, 32, 0, 0, 0), "sitrusberry",
        moveId = defaultMoveId(data, data.speciesById.getValue("incineroar")),
        intimidate = true,
    ),
)

fun swapSides(inputs: CalcInputs): CalcInputs =
    if (inputs.defender.moveId == null) inputs else inputs.copy(attacker = inputs.defender, defender = inputs.attacker)

private fun stripItems(physical: Boolean): List<String?> =
    listOf(null, "lifeorb", if (physical) "choiceband" else "choicespecs", "expertbelt")

/** Everything the screen shows, from the inputs alone. The view model passes cached rosters. */
fun buildState(
    inputs: CalcInputs,
    data: GameData,
    roster: List<Species> = calcRoster(data),
    attackers: List<Species> = attackerRoster(data, roster),
): CalcUiState {
    val a = inputs.attacker
    val d = inputs.defender
    val aSpecies = data.speciesById.getValue(a.speciesId)
    val dSpecies = data.speciesById.getValue(d.speciesId)
    val move = data.movesById.getValue(requireNotNull(a.moveId) { "the attacker always has a move" })
    val defender = defenderBattler(data, d)
    val sitrus = d.item == "sitrusberry"
    fun run(item: String?): Pair<DamageResult, KoResult?> {
        val r = calcDamage(attackerBattler(data, a.copy(item = item), move, d.intimidate), defender, move, inputs.field, data.typeChart)
        return r to koChance(r.rolls, r.defenderHp, MAX_HITS, sitrus)
    }
    val (result, ko) = run(a.item)
    val immune = result.effectiveness == 0.0
    val strip = if (aSpecies.isMega) emptyList() else stripItems(physical(move)).map { id ->
        val (r, k) = run(id)
        ItemOption(id, itemName(data, id), r.minPercent, r.maxPercent, shortVerdict(k, immune))
    }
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
    )
}
```

- [ ] **Step 7: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.*' --tests 'app.pokihelp.core.domain.damage.*'`
Expected: PASS. `DamageTest` must still pass, because only the visibility of `SPREAD_TARGETS` changed.

If `defaultMoveIsTheStrongestStab` or `moveListMarksVariablePowerMovesUnsupported` fail because the bundled data changed:
- Print the actual values.
- Update the expected ids in the test only if the new value is still the strongest STAB, or still a basePower-0 move.
- Note it in the report.

- [ ] **Step 8: Run the full suite and the build, then commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add app/src/main/java/app/pokihelp/core/domain/damage/Damage.kt app/src/main/java/app/pokihelp/core/domain/damage/KoChance.kt app/src/main/java/app/pokihelp/feature/calc/CalcLogic.kt app/src/test/java/app/pokihelp/feature/calc/CalcLogicTest.kt app/src/test/java/app/pokihelp/core/domain/damage/KoChanceTest.kt
git commit -m "Add damage calc state and engine mapping

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: CalcViewModel and the format flow

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcViewModel.kt`
- Test: `app/src/test/java/app/pokihelp/feature/calc/CalcViewModelTest.kt`

**Interfaces:**
- Consumes:
  - Everything Task 1 produced in `app.pokihelp.feature.calc`.
  - `BattleFormat { DOUBLES, SINGLES }` from `app.pokihelp.core.data`.
  - `Preferences.format: Flow<BattleFormat>`. The test passes a plain flow.
- Produces:
  - `enum class CalcSide { ATTACKER, DEFENDER }`
  - `interface CalcActions`. Every method has a default no-op body, so previews pass `object : CalcActions {}`. The methods:
    - `onSpecies(side: CalcSide, id: String)`
    - `onMove(id: String)`
    - `onBoost(delta: Int)`
    - `onNature(side: CalcSide, nature: Nature)`
    - `onSp(side: CalcSide, stat: Stat, value: Int)`
    - `onItem(side: CalcSide, id: String?)`
    - `onBurned(side: CalcSide, burned: Boolean)`
    - `onIntimidate(on: Boolean)`
    - `onField(field: Field)`
    - `onTailwind(on: Boolean)`
    - `onSwap()`
  - `class CalcViewModel(data: GameData, format: Flow<BattleFormat>) : ViewModel(), CalcActions` with `val state: StateFlow<CalcUiState>`.

- [ ] **Step 1: Write the failing tests.** Create `CalcViewModelTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcDamage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CalcViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm() = CalcViewModel(data, flowOf(BattleFormat.DOUBLES))

    @Test fun opensOnTheHandoffExample() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val s = vm.state.value
        assertEquals(94, s.result.min)
        assertEquals(112, s.result.max)
        assertEquals("7.8% chance to 2HKO", s.verdict.text)
        assertTrue(s.inputs.field.doubles)
    }

    @Test fun formatDrivesSpreadAndReflect() = runTest(dispatcher) {
        val format = MutableStateFlow(BattleFormat.DOUBLES)
        val vm = CalcViewModel(data, format)
        runCurrent()
        vm.onField(vm.state.value.inputs.field.copy(reflect = true))
        val doublesRolls = vm.state.value.result.rolls
        format.value = BattleFormat.SINGLES
        runCurrent()
        val s = vm.state.value
        assertFalse(s.inputs.field.doubles)
        assertTrue(s.inputs.field.reflect)
        val eq = data.movesById.getValue("earthquake")
        val expected = calcDamage(
            attackerBattler(data, s.inputs.attacker, eq, true), defenderBattler(data, s.inputs.defender), eq,
            Field(doubles = false, reflect = true), data.typeChart,
        )
        assertEquals(expected.rolls, s.result.rolls)
        assertNotEquals(doublesRolls, s.result.rolls)
    }

    @Test fun onFieldCannotOverrideTheFormat() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onField(Field(doubles = false, crit = true))
        assertTrue(vm.state.value.inputs.field.doubles)
        assertTrue(vm.state.value.inputs.field.crit)
    }

    @Test fun boostClampsToPlusMinusSix() = runTest(dispatcher) {
        val vm = vm()
        repeat(8) { vm.onBoost(1) }
        assertEquals(6, vm.state.value.inputs.attacker.boost)
        repeat(20) { vm.onBoost(-1) }
        assertEquals(-6, vm.state.value.inputs.attacker.boost)
    }

    @Test fun unsupportedMovesAreIgnored() = runTest(dispatcher) {
        val vm = vm()
        vm.onSpecies(CalcSide.ATTACKER, "incineroar")
        vm.onMove("lowkick")
        assertNotEquals("lowkick", vm.state.value.inputs.attacker.moveId)
        vm.onMove("flareblitz")
        assertEquals("flareblitz", vm.state.value.inputs.attacker.moveId)
        vm.onMove("thunderbolt") // not in Incineroar's learnset
        assertEquals("flareblitz", vm.state.value.inputs.attacker.moveId)
    }

    @Test fun speciesChangeSetsIntimidateFromAbilities() = runTest(dispatcher) {
        val vm = vm()
        vm.onSpecies(CalcSide.DEFENDER, "garchomp")
        assertFalse(vm.state.value.inputs.defender.intimidate)
        vm.onSpecies(CalcSide.DEFENDER, "incineroar")
        assertTrue(vm.state.value.inputs.defender.intimidate)
        vm.onIntimidate(false)
        assertFalse(vm.state.value.inputs.defender.intimidate)
    }

    @Test fun dittoCanDefendButNotAttack() = runTest(dispatcher) {
        val vm = vm()
        vm.onSpecies(CalcSide.ATTACKER, "ditto")
        assertEquals("garchomp", vm.state.value.inputs.attacker.speciesId)
        vm.onSpecies(CalcSide.DEFENDER, "ditto")
        assertEquals("ditto", vm.state.value.inputs.defender.speciesId)
        assertFalse(vm.state.value.canSwap)
        vm.onSwap()
        assertEquals("garchomp", vm.state.value.inputs.attacker.speciesId)
    }

    @Test fun swapExchangesSides() = runTest(dispatcher) {
        val vm = vm()
        vm.onSwap()
        val s = vm.state.value
        assertEquals("incineroar", s.inputs.attacker.speciesId)
        assertEquals("garchomp", s.inputs.defender.speciesId)
        assertFalse(s.inputs.defender.intimidate) // Garchomp has no Intimidate
    }

    @Test fun itemsAreLimitedAndMegasKeepTheirStone() = runTest(dispatcher) {
        val vm = vm()
        vm.onItem(CalcSide.ATTACKER, "leftovers")
        assertEquals("lifeorb", vm.state.value.inputs.attacker.item)
        vm.onItem(CalcSide.ATTACKER, "choiceband")
        assertEquals("choiceband", vm.state.value.inputs.attacker.item)
        vm.onSpecies(CalcSide.ATTACKER, "garchompmega")
        vm.onItem(CalcSide.ATTACKER, "lifeorb")
        assertEquals("garchompite", vm.state.value.inputs.attacker.item)
        assertTrue(vm.state.value.itemStrip.isEmpty())
        vm.onSpecies(CalcSide.ATTACKER, "garchomp")
        assertNull(vm.state.value.inputs.attacker.item)
    }

    @Test fun spEditsRespectTheBudget() = runTest(dispatcher) {
        val vm = vm()
        vm.onSp(CalcSide.ATTACKER, Stat.DEF, 10) // 2/32/0/0/0/32 already spends 66
        assertEquals(0, vm.state.value.inputs.attacker.sp.def)
        vm.onSp(CalcSide.DEFENDER, Stat.HP, 0)
        assertEquals(202 - 32, vm.state.value.defender.stats.hp)
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.CalcViewModelTest'`
Expected: compilation FAILS with "Unresolved reference: CalcViewModel".

- [ ] **Step 3: Create `CalcViewModel.kt`.**

```kotlin
package app.pokihelp.feature.calc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

enum class CalcSide { ATTACKER, DEFENDER }

/** Everything the calc screen can ask for. Default bodies let previews pass `object : CalcActions {}`. */
interface CalcActions {
    fun onSpecies(side: CalcSide, id: String) {}
    fun onMove(id: String) {}
    fun onBoost(delta: Int) {}
    fun onNature(side: CalcSide, nature: Nature) {}
    fun onSp(side: CalcSide, stat: Stat, value: Int) {}
    fun onItem(side: CalcSide, id: String?) {}
    fun onBurned(side: CalcSide, burned: Boolean) {}
    fun onIntimidate(on: Boolean) {}
    fun onField(field: Field) {}
    fun onTailwind(on: Boolean) {}
    fun onSwap() {}
}

class CalcViewModel(private val data: GameData, format: Flow<BattleFormat>) : ViewModel(), CalcActions {
    private val roster = calcRoster(data)
    private val attackers = attackerRoster(data, roster)
    private val _state = MutableStateFlow(build(defaultInputs(data)))
    val state: StateFlow<CalcUiState> = _state.asStateFlow()

    init {
        // Doubles/Singles is app-wide (top bar); it decides spread damage and Reflect's strength.
        format.onEach { f -> edit { it.copy(field = it.field.copy(doubles = f == BattleFormat.DOUBLES)) } }
            .launchIn(viewModelScope)
    }

    private fun build(inputs: CalcInputs) = buildState(inputs, data, roster, attackers)
    private fun edit(change: (CalcInputs) -> CalcInputs) = _state.update { build(change(it.inputs)) }
    private fun editSide(side: CalcSide, change: (Side) -> Side) = edit {
        if (side == CalcSide.ATTACKER) it.copy(attacker = change(it.attacker)) else it.copy(defender = change(it.defender))
    }

    override fun onSpecies(side: CalcSide, id: String) {
        val species = data.speciesById[id] ?: return
        if (side == CalcSide.ATTACKER && species !in attackers) return
        editSide(side) { withSpecies(it, species, data) }
    }

    override fun onMove(id: String) {
        if (_state.value.moves.none { it.move.id == id && it.supported }) return
        editSide(CalcSide.ATTACKER) { it.copy(moveId = id) }
    }

    override fun onBoost(delta: Int) = editSide(CalcSide.ATTACKER) { it.copy(boost = (it.boost + delta).coerceIn(-6, 6)) }
    override fun onNature(side: CalcSide, nature: Nature) = editSide(side) { it.copy(nature = nature) }
    override fun onSp(side: CalcSide, stat: Stat, value: Int) =
        editSide(side) { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onItem(side: CalcSide, id: String?) {
        if (id !in CALC_ITEMS) return
        editSide(side) { s -> if (data.speciesById[s.speciesId]?.isMega == true) s else s.copy(item = id) }
    }

    override fun onBurned(side: CalcSide, burned: Boolean) = editSide(side) { it.copy(burned = burned) }
    override fun onIntimidate(on: Boolean) = editSide(CalcSide.DEFENDER) { it.copy(intimidate = on) }
    override fun onField(field: Field) = edit { it.copy(field = field.copy(doubles = it.field.doubles)) }
    override fun onTailwind(on: Boolean) = edit { it.copy(tailwind = on) }
    override fun onSwap() = edit(::swapSides)
}
```

- [ ] **Step 4: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.*'`
Expected: PASS.

- [ ] **Step 5: Run the full suite and the build, then commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add app/src/main/java/app/pokihelp/feature/calc/CalcViewModel.kt app/src/test/java/app/pokihelp/feature/calc/CalcViewModelTest.kt
git commit -m "Add calc view model driven by the Doubles/Singles setting

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Calc icons, KoVerdictBadge and SpSlider

**Files:**
- Create in `app/src/main/res/drawable/`: `ic_warning.xml`, `ic_schedule.xml`, `ic_shield.xml`, `ic_swap_vert.xml`, `ic_expand_more.xml`, `ic_expand_less.xml`, `ic_remove.xml`, `ic_auto_awesome.xml`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/KoVerdictBadge.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/SpSlider.kt`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/IconsTest.kt` (append one test)

**Interfaces:**
- Consumes:
  - `VerdictKind` from `app.pokihelp.core.domain.damage` (Task 1).
  - `NumberStyle` and `PokiHelpTheme` from `app.pokihelp.core.designsystem`.
- Produces:
  - `R.drawable.ic_warning`, `ic_schedule`, `ic_shield`, `ic_swap_vert`, `ic_expand_more`, `ic_expand_less`, `ic_remove`, `ic_auto_awesome`.
  - `@Composable fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier)`
  - `@Composable fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32)`

- [ ] **Step 1: Write the failing icon test.** Append inside `class IconsTest`:

```kotlin
    @Test fun calcIconsExist() {
        for (n in listOf("warning", "schedule", "shield", "swap_vert", "expand_more", "expand_less", "remove", "auto_awesome"))
            assertTrue("missing ic_$n.xml", File("src/main/res/drawable/ic_$n.xml").exists())
    }
```

- [ ] **Step 2: Run it and confirm it fails.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.designsystem.IconsTest'`
Expected: FAIL with "missing ic_warning.xml".

- [ ] **Step 3: Fetch and convert the icons.** Save this throwaway script to your scratchpad directory as `icons.js`. Do not commit it.

```js
// usage (from the repo root): node <scratchpad>/icons.js warning schedule ...
const fs = require('fs');
(async () => {
  for (const n of process.argv.slice(2)) {
    const url = `https://raw.githubusercontent.com/google/material-design-icons/master/symbols/web/${n}/materialsymbolsrounded/${n}_24px.svg`;
    const res = await fetch(url);
    if (!res.ok) throw new Error(`${n}: HTTP ${res.status} for ${url}`);
    const d = /<path d="([^"]+)"/.exec(await res.text())?.[1];
    if (!d) throw new Error(`${n}: no path in ${url}`);
    fs.writeFileSync(`app/src/main/res/drawable/ic_${n}.xml`,
`<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="960"
    android:viewportHeight="960">
    <group android:translateY="960">
        <path
            android:fillColor="@android:color/black"
            android:pathData="${d}" />
    </group>
</vector>
`);
    console.log('wrote', n);
  }
})().catch(e => { console.error(e.message); process.exit(1); });
```

Run: `node "<scratchpad>/icons.js" warning schedule shield swap_vert expand_more expand_less remove auto_awesome`

If a name 404s, pick the closest Material Symbol, save it under the name listed above, and note it in the report.

- [ ] **Step 4: Create `KoVerdictBadge.kt`.** It matches the "KO verdict badge" row of `design/00-design-system/components-v2-pro.png`.

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.damage.VerdictKind

/** Handoff: Guaranteed OHKO = error, Guaranteed nHKO = primary, % chance = tertiary, survives = neutral; always icon + text. */
@Composable
fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (kind) {
        VerdictKind.OHKO -> Triple(c.error, c.onError, R.drawable.ic_warning)
        VerdictKind.GUARANTEED -> Triple(c.primary, c.onPrimary, R.drawable.ic_check)
        VerdictKind.CHANCE -> Triple(c.tertiary, c.onTertiary, R.drawable.ic_schedule)
        VerdictKind.SURVIVES -> Triple(c.surfaceContainerHighest, c.onSurface, R.drawable.ic_shield)
    }
    Surface(modifier, shape = CircleShape, color = bg, contentColor = fg) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(icon), null, Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun BadgeSamples() = FlowRow(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    KoVerdictBadge("Guaranteed OHKO", VerdictKind.OHKO)
    KoVerdictBadge("Guaranteed 2HKO", VerdictKind.GUARANTEED)
    KoVerdictBadge("7.8% chance to 2HKO", VerdictKind.CHANCE)
    KoVerdictBadge("Survives 5+ hits", VerdictKind.SURVIVES)
}

@Preview(showBackground = true) @Composable private fun BadgeLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { BadgeSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun BadgeDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { BadgeSamples() } }
```

- [ ] **Step 5: Create `SpSlider.kt`.** The M3 `Slider` in this BOM already has the handoff look: a 16dp track and a 4×44dp handle. Only the value pill is ours. `steps` is left at 0 so that 31 tick dots don't clutter the track; the value is rounded instead.

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import kotlin.math.roundToInt

/** Stat Points for one stat: label, 0..[max] slider, mono value pill. The caller enforces the total budget. */
@Composable
fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.widthIn(min = 56.dp), style = MaterialTheme.typography.labelLarge)
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..max.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface) {
            Text(
                value.toString(), Modifier.widthIn(min = 40.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SliderSamples() = Column(Modifier.padding(16.dp)) {
    SpSlider("Atk SP", 32, {})
    SpSlider("HP SP", 0, {})
}

@Preview(showBackground = true) @Composable private fun SpSliderLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { SliderSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun SpSliderDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { SliderSamples() } }
```

- [ ] **Step 6: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.designsystem.IconsTest'`
Expected: PASS. Both `calcIconsExist` and the existing `pathDataMatchesViewport` must pass for the new files.

- [ ] **Step 7: Run the full suite and the build, then commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add app/src/main/res/drawable/ic_warning.xml app/src/main/res/drawable/ic_schedule.xml app/src/main/res/drawable/ic_shield.xml app/src/main/res/drawable/ic_swap_vert.xml app/src/main/res/drawable/ic_expand_more.xml app/src/main/res/drawable/ic_expand_less.xml app/src/main/res/drawable/ic_remove.xml app/src/main/res/drawable/ic_auto_awesome.xml app/src/main/java/app/pokihelp/core/designsystem/components/KoVerdictBadge.kt app/src/main/java/app/pokihelp/core/designsystem/components/SpSlider.kt app/src/test/java/app/pokihelp/core/designsystem/IconsTest.kt
git commit -m "Add KO verdict badge, SP slider and calc icons

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Result card, item strip, tools row and the Calc route

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcFormat.kt`
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcResultCard.kt`
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcPreviewData.kt`
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt`
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt`. Change the `composable(Routes.CALC)` line and add one import.
- Test: `app/src/test/java/app/pokihelp/feature/calc/CalcFormatTest.kt`

**Interfaces:**
- Consumes:
  - Task 1: `CalcUiState`, `ItemOption`, `defaultInputs`, `buildState`.
  - Task 2: `CalcViewModel`, `CalcActions`, `CalcSide`.
  - Task 3: `KoVerdictBadge`.
  - Existing:
    - `LocalAppContainer` (`ui/PokiHelpAppUi.kt`)
    - `AppContainer.preferences.format`
    - `NumberStyle`, `Motion.countUpMs`, `Motion.emphasizedDecelerate`, `LocalPokiTypeColors` and `PokiHelpTheme` (`core/designsystem`)
    - `formatPercent` (`components/Format.kt`)
- Produces:
  - `fun formatRange(minPercent: Double, maxPercent: Double): String`
  - `fun headline(attacker: String, move: String, defender: String): String`
  - `data class HpSegments(safe: Double, rollEnd: Double)` and `fun hpSegments(min: Int, max: Int, hp: Int): HpSegments`
  - `@Composable fun CalcScreen(data: GameData, onMessage: (String) -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun CalcContent(state: CalcUiState, actions: CalcActions, onMessage: (String) -> Unit, modifier: Modifier = Modifier)`. Task 5 replaces its body.
  - `@Composable internal fun ToolsRow(onMessage: (String) -> Unit)`
  - `@Composable internal fun ResultCard(state: CalcUiState, modifier: Modifier = Modifier)`
  - `@Composable internal fun ItemStrip(options: List<ItemOption>, selected: String?, onSelect: (String?) -> Unit)`
  - `internal val previewCalcData: GameData` and `internal val previewCalcState: CalcUiState`

- [ ] **Step 1: Open the mocks.** Look at `design/03-calc/damage-calc_light.png` and `damage-calc_dark.png` before writing any UI. Match:
  - The result card: `primaryContainer`, about 28dp corners. The headline is two lines in `labelLarge` caps. The badge is top right. The range is a big mono number.
  - The HP bar: a green safe segment, a yellow hatched roll range and a light track.
  - The strip of outlined cards, with the selected one in a 2dp `primary` border.

- [ ] **Step 2: Write the failing tests.** Create `CalcFormatTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Test

class CalcFormatTest {
    @Test fun rangeHasOneDecimalAndAnEnDash() {
        assertEquals("46.5–55.4%", formatRange(94 * 100.0 / 202, 112 * 100.0 / 202))
        assertEquals("0.0–0.0%", formatRange(0.0, 0.0))
        assertEquals("123.8–145.5%", formatRange(123.76, 145.54))
    }

    @Test fun headlineIsUpperCase() {
        assertEquals("GARCHOMP EARTHQUAKE → INCINEROAR", headline("Garchomp", "Earthquake", "Incineroar"))
    }

    @Test fun hpSegmentsSplitTheBar() {
        val s = hpSegments(94, 112, 202)
        assertEquals(90.0 / 202, s.safe, 1e-12)
        assertEquals(108.0 / 202, s.rollEnd, 1e-12)
        assertEquals(HpSegments(0.0, 0.0), hpSegments(250, 300, 202)) // always a OHKO
        assertEquals(HpSegments(1.0, 1.0), hpSegments(0, 0, 202))     // immune
        assertEquals(HpSegments(0.0, 0.5), hpSegments(101, 300, 202))
    }

    @Test fun previewDataGivesTheSameCalcAsRealData() {
        assertEquals(
            buildState(defaultInputs(RealData.data), RealData.data).result.rolls,
            buildState(defaultInputs(previewCalcData), previewCalcData).result.rolls,
        )
    }
}
```

- [ ] **Step 3: Run them and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.CalcFormatTest'`
Expected: compilation FAILS with "Unresolved reference: formatRange".

- [ ] **Step 4: Create `CalcFormat.kt`.**

```kotlin
package app.pokihelp.feature.calc

import java.util.Locale

/** "46.5–55.4%": one decimal each, en dash. */
fun formatRange(minPercent: Double, maxPercent: Double): String =
    String.format(Locale.ROOT, "%.1f–%.1f%%", minPercent, maxPercent)

/** "GARCHOMP EARTHQUAKE → INCINEROAR". */
fun headline(attacker: String, move: String, defender: String): String =
    "$attacker $move → $defender".uppercase(Locale.ROOT)

/** HP bar as fractions of max HP from the left: [0, safe) is left even after the top roll; [safe, rollEnd) is the roll range. */
data class HpSegments(val safe: Double, val rollEnd: Double)

fun hpSegments(min: Int, max: Int, hp: Int): HpSegments =
    HpSegments((1.0 - max.toDouble() / hp).coerceIn(0.0, 1.0), (1.0 - min.toDouble() / hp).coerceIn(0.0, 1.0))
```

- [ ] **Step 5: Create `CalcPreviewData.kt`.** These are real values only: Showdown base stats and moves for the two species in the default calc. The `previewDataGivesTheSameCalcAsRealData` test guards them.

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats

// Previews only. A unit test checks the default calc matches the bundled data.
internal val previewCalcData = GameData(
    schemaVersion = 1, dataVersion = 0, generatedAt = "", showdownCommit = "", regulation = "Reg M-D",
    rules = Rules(50, 32, 66),
    species = listOf(
        Species(
            "garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102),
            Abilities("sandveil", null, "roughskin"), "garchomp", status = "legal", learnset = listOf("earthquake"), spriteId = "garchomp",
        ),
        Species(
            "incineroar", 727, "Incineroar", listOf("Fire", "Dark"), Stats(95, 115, 90, 80, 90, 60),
            Abilities("blaze", null, "intimidate"), "incineroar", status = "legal", learnset = listOf("earthquake", "lowkick"), spriteId = "incineroar",
        ),
    ),
    moves = listOf(
        Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", ""),
        Move("lowkick", "Low Kick", "Fighting", "Physical", 0, 100, 20, 0, "normal", ""),
    ),
    abilities = emptyList(),
    items = listOf(
        Item("lifeorb", "Life Orb", ""), Item("expertbelt", "Expert Belt", ""), Item("choiceband", "Choice Band", ""),
        Item("choicespecs", "Choice Specs", ""), Item("sitrusberry", "Sitrus Berry", ""),
    ),
    typeChart = mapOf("Ground" to mapOf("Fire" to 2.0)),
)

internal val previewCalcState: CalcUiState get() = buildState(defaultInputs(previewCalcData), previewCalcData)
```

- [ ] **Step 6: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.*'`
Expected: PASS.

- [ ] **Step 7: Create `CalcResultCard.kt`.**

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.R
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.formatPercent
import app.pokihelp.core.domain.damage.DamageResult

/** Counts up from 0 on first show, then glides between results (handoff: 600ms). Static in previews. */
@Composable
private fun countUp(target: Double): Double {
    if (LocalInspectionMode.current) return target
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target.toFloat(), tween(Motion.countUpMs, easing = Motion.emphasizedDecelerate)) }
    // Once settled, show the exact Double so the text matches the screen-reader label.
    return if (anim.value == target.toFloat()) target else anim.value.toDouble()
}

@Composable
internal fun ResultCard(state: CalcUiState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.result
    var showRolls by rememberSaveable { mutableStateOf(false) }
    val min = countUp(r.minPercent)
    val max = countUp(r.maxPercent)
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    headline(state.attacker.species.name, state.move.name, state.defender.species.name),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                )
                KoVerdictBadge(state.verdict.text, state.verdict.kind)
            }
            Text(
                formatRange(min, max),
                Modifier.semantics { contentDescription = "${formatRange(r.minPercent, r.maxPercent)} of HP" },
                style = NumberStyle.copy(fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                "${r.min}–${r.max} of ${r.defenderHp} HP · 16 rolls",
                style = NumberStyle.copy(fontSize = 14.sp), color = c.onPrimaryContainer.copy(alpha = 0.8f),
            )
            HpRollBar(r, state.sitrus)
            Text(state.sentence, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            TextButton(
                onClick = { showRolls = !showRolls },
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = c.onPrimaryContainer),
            ) {
                Text("All 16 damage rolls", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Icon(painterResource(if (showRolls) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)
            }
            AnimatedVisibility(showRolls) { RollsGrid(r.rolls) }
        }
    }
}

/** Safe segment (green), hatched roll range (yellow), the rest of the track; a tick at 50% when Sitrus is held. */
@Composable
private fun HpRollBar(r: DamageResult, sitrus: Boolean) {
    val seg = hpSegments(r.min, r.max, r.defenderHp)
    val types = LocalPokiTypeColors.current
    val safe = types["grass"].accent
    val hatch = types["electric"].chip
    val stripe = Color.Black.copy(alpha = 0.25f)
    val track = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
    val tick = MaterialTheme.colorScheme.onPrimaryContainer
    val desc = "HP left after the hit: ${formatPercent(seg.safe * 100)} to ${formatPercent(seg.rollEnd * 100)}"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).semantics { contentDescription = desc }) {
            val x0 = size.width * seg.safe.toFloat()
            val x1 = size.width * seg.rollEnd.toFloat()
            drawRect(track)
            drawRect(safe, size = Size(x0, size.height))
            clipRect(left = x0, right = x1) {
                drawRect(hatch, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height))
                var x = x0 - size.height
                while (x < x1) {
                    drawLine(stripe, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.dp.toPx())
                    x += 6.dp.toPx()
                }
            }
            if (sitrus) drawLine(tick, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), strokeWidth = 2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("HP left after hit", style = MaterialTheme.typography.labelMedium)
            if (sitrus) Text("Sitrus at 50%", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun RollsGrid(rolls: List<Int>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rolls.chunked(8).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { Text(it.toString(), style = NumberStyle.copy(fontSize = 14.sp)) }
            }
        }
    }
}

@Composable
internal fun ItemStrip(options: List<ItemOption>, selected: String?, onSelect: (String?) -> Unit) {
    if (options.isEmpty()) return // a Mega holds its stone
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "SAME HIT, DIFFERENT ITEM", Modifier.padding(horizontal = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { o ->
                val on = o.id == selected
                OutlinedCard(
                    onClick = { onSelect(o.id) },
                    modifier = Modifier.width(120.dp).semantics { this.selected = on },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) c.primary else c.outline),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(o.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatRange(o.minPercent, o.maxPercent), style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                        Text(o.verdict, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 8: Create `CalcScreen.kt`.** It holds the tools row, the result card and the strip. Task 5 adds the cards below.

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.ui.LocalAppContainer

@Composable
fun CalcScreen(data: GameData, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val vm: CalcViewModel = viewModel(
        key = "calc-${data.dataVersion}",
        factory = viewModelFactory { initializer { CalcViewModel(data, container.preferences.format) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    CalcContent(state, vm, onMessage, modifier)
}

private val TOOLS = listOf("Damage", "SP Optimizer", "Speed tiers", "Threat matrix", "Benchmarks")

@Composable
internal fun ToolsRow(onMessage: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TOOLS.forEachIndexed { i, name ->
            FilterChip(
                selected = i == 0,
                onClick = { if (i > 0) onMessage("$name arrives soon") },
                label = { Text(name) },
                leadingIcon = if (i == 0) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,
            )
        }
    }
}

@Composable
fun CalcContent(state: CalcUiState, actions: CalcActions, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ToolsRow(onMessage)
        ResultCard(state, Modifier.padding(horizontal = 16.dp))
        ItemStrip(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
    }
}

@Preview(showBackground = true, heightDp = 1400) @Composable private fun CalcLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}) } }
@Preview(showBackground = true, heightDp = 1400, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}) } }
```

- [ ] **Step 9: Wire the route.** In `ui/PokiHelpAppUi.kt`:
  - Add `import app.pokihelp.feature.calc.CalcScreen`.
  - Replace the line `composable(Routes.CALC) { ComingSoonScreen(R.drawable.ic_calculate, "Damage calc arrives next", "Damage ranges and speed benchmarks for your sets.") }` with:

    ```kotlin
                    composable(Routes.CALC) {
                        data?.let { CalcScreen(it, onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } }) } ?: LoadingSkeleton()
                    }
    ```

  - Keep `ComingSoonScreen`, because Dex, Teams and Meta still use it.

- [ ] **Step 10: Run the full suite and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 11: Check it on `cma_16` (debug).**
  - Start the emulator if it isn't running: `$ANDROID_HOME/emulator/emulator -avd cma_16 &`, then `adb wait-for-device`.
  - Install and launch: `adb install -r app/build/outputs/apk/debug/app-debug.apk && adb shell am start -n app.pokihelp/.MainActivity`.
  - Open the Calc tab with this Git Bash helper. It taps the last node whose text matches, which is the bottom-nav label:

    ```bash
    ADB=adb
    tap_text() {
      $ADB shell uiautomator dump /sdcard/ui.xml > /dev/null
      $ADB shell cat /sdcard/ui.xml | grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | tail -1 \
        | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' \
        | { read a b c d; $ADB shell input tap $(( (a + c) / 2 )) $(( (b + d) / 2 )); }
    }
    tap_text Calc
    ```

  - Confirm the card reads "46.5–55.4%", "94–112 of 202 HP · 16 rolls", the badge "7.8% chance to 2HKO" and the mock's sentence.
  - Confirm the number counts up when the tab first opens.
  - Tap "All 16 damage rolls" and confirm the 16 values appear.
  - Tap "Choice Band" in the strip and confirm the card changes. Tap "Life Orb" to go back.
  - Tap "SP Optimizer" and confirm the snackbar "SP Optimizer arrives soon".
  - Take screenshots in light and dark with `adb exec-out screencap -p > <scratchpad>/calc-t4-light.png`, switching with `adb shell cmd uimode night yes|no`. List the paths in the report.

- [ ] **Step 12: Commit.**

```bash
git add app/src/main/java/app/pokihelp/feature/calc/CalcFormat.kt app/src/main/java/app/pokihelp/feature/calc/CalcResultCard.kt app/src/main/java/app/pokihelp/feature/calc/CalcPreviewData.kt app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/feature/calc/CalcFormatTest.kt
git commit -m "Show the damage calc result card and item strip on the Calc tab

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Attacker and Defender cards, pickers, swap, Field panel

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcControls.kt`. It holds the pure helpers `filterRoster`, `moveLine`, `spSummary`, `fieldSummary` and `enumLabel`.
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcCards.kt`. It holds `AttackerCard`, `DefenderCard`, `SwapButton`, `SwitchRow` and private helpers.
- Create: `app/src/main/java/app/pokihelp/feature/calc/CalcPickers.kt`. It holds `SpeciesPickerSheet` and `MovePickerSheet`.
- Create: `app/src/main/java/app/pokihelp/feature/calc/FieldPanel.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt`. Replace the body of `CalcContent`, add imports, and set the preview `heightDp = 2600`.
- Test: `app/src/test/java/app/pokihelp/feature/calc/CalcControlsTest.kt`

**Interfaces:**
- Consumes:
  - Task 1: `CalcUiState`, `Side`, `SideView`, `MoveOption`, `calcRoster`, `SPREAD_TARGETS`.
  - Task 2: `CalcActions`, `CalcSide`.
  - Task 3: `SpSlider`, and the icons `ic_swap_vert`, `ic_expand_more`, `ic_expand_less`, `ic_remove`, `ic_auto_awesome`.
  - Task 4: `ToolsRow`, `ResultCard`, `ItemStrip`, `previewCalcState`.
  - Existing:
    - `SectionCard(title, modifier, trailing, content)`
    - `SpriteDisc(spriteId, primaryType, size, modifier, shiny, contentDescription)`
    - `TypeChip(type, modifier, size)` and `ChipSize.Sm`
    - `NumberStyle`
    - `normalizeForSearch` and `rankByName` (internal) from `app.pokihelp.core.domain` (`Search.kt`)
    - `Nature.entries`, `Nature.label` and `Nature.displayName`
    - `Weather`, `Terrain` and `Field`
- Produces:
  - `fun filterRoster(roster: List<Species>, query: String): List<Species>`
  - `fun moveLine(move: Move): String`
  - `fun spSummary(sp: Stats): String`
  - `fun fieldSummary(field: Field, tailwind: Boolean): String`
  - `fun enumLabel(e: Enum<*>): String`
  - The final `CalcContent` (same signature as Task 4).

- [ ] **Step 1: Write the failing tests.** Create `CalcControlsTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcControlsTest {
    private val data = RealData.data
    private val roster = calcRoster(data)

    @Test fun rosterFilterRanksPrefixFirstAndKeepsMegas() {
        val ids = filterRoster(roster, "garch").map { it.id }
        assertEquals("garchomp", ids.first())
        assertTrue("garchompmega" in ids)
        assertEquals(roster, filterRoster(roster, "  "))
        assertFalse(filterRoster(roster, "aegislash").any { it.id == "aegislashblade" })
        assertEquals("mrmime", filterRoster(roster, "mr mime").first().id) // punctuation-insensitive: "Mr. Mime"
    }

    @Test fun moveLines() {
        assertEquals("100 BP · spread", moveLine(data.movesById.getValue("earthquake")))
        assertEquals("120 BP", moveLine(data.movesById.getValue("flareblitz")))
        assertEquals("Not supported yet", moveLine(data.movesById.getValue("lowkick")))
    }

    @Test fun spSummaryListsAllSix() {
        assertEquals("2/32/0/0/0/32", spSummary(Stats(2, 32, 0, 0, 0, 32)))
    }

    @Test fun fieldSummaryNamesWhatIsOn() {
        assertEquals("Doubles", fieldSummary(Field(), false))
        assertEquals(
            "Singles · Sun · Grassy Terrain · Reflect · Crit · Tailwind",
            fieldSummary(Field(doubles = false, weather = Weather.SUN, terrain = Terrain.GRASSY, reflect = true, crit = true), true),
        )
        assertEquals("None", enumLabel(Weather.NONE))
        assertEquals("Snow", enumLabel(Weather.SNOW))
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.CalcControlsTest'`
Expected: compilation FAILS with "Unresolved reference: filterRoster".

- [ ] **Step 3: Create `CalcControls.kt`.**

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName

/** Same ranking as global search: exact, then prefix, then substring; accent-insensitive. */
fun filterRoster(roster: List<Species>, query: String): List<Species> {
    val q = normalizeForSearch(query)
    return if (q.isEmpty()) roster else rankByName(roster, q, roster.size) { it.name }
}

/** "100 BP · spread"; basePower-0 moves read "Not supported yet". */
fun moveLine(move: Move): String =
    if (move.power <= 0) "Not supported yet"
    else "${move.power} BP" + if (move.target in SPREAD_TARGETS) " · spread" else ""

fun spSummary(sp: Stats): String = "${sp.hp}/${sp.atk}/${sp.def}/${sp.spa}/${sp.spd}/${sp.spe}"

fun enumLabel(e: Enum<*>): String = e.name.lowercase().replaceFirstChar { it.uppercase() }

/** One line under the collapsed Field header: the format plus everything switched on. */
fun fieldSummary(field: Field, tailwind: Boolean): String = buildList {
    add(if (field.doubles) "Doubles" else "Singles")
    if (field.weather != Weather.NONE) add(enumLabel(field.weather))
    if (field.terrain != Terrain.NONE) add("${enumLabel(field.terrain)} Terrain")
    if (field.reflect) add("Reflect")
    if (field.lightScreen) add("Light Screen")
    if (field.auroraVeil) add("Aurora Veil")
    if (field.helpingHand) add("Helping Hand")
    if (field.friendGuard) add("Friend Guard")
    if (field.crit) add("Crit")
    if (tailwind) add("Tailwind")
}.joinToString(" · ")
```

- [ ] **Step 4: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.*'`
Expected: PASS.

- [ ] **Step 5: Create `CalcCards.kt`.** Match the Attacker card in `damage-calc_light.png`:
  - An "ATTACKER" label in `primary`, with "Auto-fill meta set" on the right.
  - A sprite row with the name, "item · nature", and on the right the mono spread plus the bold stat.
  - A move row in `surfaceContainerHighest` with a type chip, the name, "100 BP · spread" and a chevron.
  - An "Attack boost" stepper with round − and + buttons.

  The mock cuts off below the stepper. The remaining controls (nature, SP, item, burn) follow in the same card.

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.R
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

@Composable
internal fun AttackerCard(
    state: CalcUiState, actions: CalcActions, onPickSpecies: () -> Unit, onPickMove: () -> Unit, modifier: Modifier = Modifier,
) {
    val side = state.inputs.attacker
    val physical = state.move.category == "Physical"
    val stat = if (physical) Stat.ATK else Stat.SPA
    SectionCard(title = null, modifier) {
        CardLabel("ATTACKER") {
            // Placeholder: no live meta data yet, so there are no sets to fill in.
            FilledTonalButton(
                onClick = {}, enabled = false,
                modifier = Modifier.semantics { stateDescription = "Arrives with live meta data" },
            ) {
                Icon(painterResource(R.drawable.ic_auto_awesome), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Auto-fill meta set")
            }
        }
        SpeciesRow(state.attacker, side, "${stat.short} ${state.attacker.stats[stat]}", onPickSpecies)
        MoveRow(state.move, onPickMove)
        Stepper(if (physical) "Attack boost" else "Sp. Atk boost", side.boost, actions::onBoost)
        MenuField("Nature", side.nature.label, Nature.entries.map { it.label }) { actions.onNature(CalcSide.ATTACKER, Nature.entries[it]) }
        SpSlider("${stat.short} SP", side.sp[stat], { actions.onSp(CalcSide.ATTACKER, stat, it) })
        SpLeft(state.maxSpTotal - side.sp.total, state.maxSpTotal)
        MenuField("Item", state.attacker.itemName, state.items.map { it.name }, enabled = !state.attacker.species.isMega) {
            actions.onItem(CalcSide.ATTACKER, state.items[it].id)
        }
        BurnChip(side.burned) { actions.onBurned(CalcSide.ATTACKER, it) }
    }
}

@Composable
internal fun DefenderCard(state: CalcUiState, actions: CalcActions, onPickSpecies: () -> Unit, modifier: Modifier = Modifier) {
    val side = state.inputs.defender
    val stat = if (state.move.category == "Physical") Stat.DEF else Stat.SPD
    val stats = state.defender.stats
    SectionCard(title = null, modifier) {
        CardLabel("DEFENDER")
        SpeciesRow(state.defender, side, "HP ${stats.hp} · ${stat.short} ${stats[stat]}", onPickSpecies)
        MenuField("Nature", side.nature.label, Nature.entries.map { it.label }) { actions.onNature(CalcSide.DEFENDER, Nature.entries[it]) }
        SpSlider("HP SP", side.sp.hp, { actions.onSp(CalcSide.DEFENDER, Stat.HP, it) })
        SpSlider("${stat.short} SP", side.sp[stat], { actions.onSp(CalcSide.DEFENDER, stat, it) })
        SpLeft(state.maxSpTotal - side.sp.total, state.maxSpTotal)
        MenuField("Item", state.defender.itemName, state.items.map { it.name }, enabled = !state.defender.species.isMega) {
            actions.onItem(CalcSide.DEFENDER, state.items[it].id)
        }
        SwitchRow("Intimidate", "Lowers the attacker's Attack by 1 stage", side.intimidate, actions::onIntimidate)
        BurnChip(side.burned) { actions.onBurned(CalcSide.DEFENDER, it) }
        Text(
            "A burn only changes damage when this Pokémon attacks.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SwapButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FilledTonalIconButton(
            onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
        ) { Icon(painterResource(R.drawable.ic_swap_vert), "Swap attacker and defender") }
    }
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun CardLabel(text: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
        )
        action?.invoke()
    }
}

@Composable
private fun SpeciesRow(view: SideView, side: Side, statLine: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClickLabel = "Change Pokémon", onClick = onClick).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteDisc(view.species.spriteId, view.species.types.first(), 48.dp, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(view.species.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${view.itemName} · ${side.nature.displayName}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(spSummary(side.sp), style = NumberStyle.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(statLine, style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun MoveRow(move: Move, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TypeChip(move.type, size = ChipSize.Sm)
            Text(move.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(moveLine(move), style = NumberStyle.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(painterResource(R.drawable.ic_expand_more), "Change move")
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, onDelta: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        OutlinedIconButton(onClick = { onDelta(-1) }, enabled = value > -6) { Icon(painterResource(R.drawable.ic_remove), "Lower $label") }
        Text(
            if (value > 0) "+$value" else "$value", Modifier.widthIn(min = 40.dp),
            textAlign = TextAlign.Center, style = NumberStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        )
        OutlinedIconButton(onClick = { onDelta(1) }, enabled = value < 6) { Icon(painterResource(R.drawable.ic_add), "Raise $label") }
    }
}

@Composable
private fun MenuField(label: String, value: String, options: List<String>, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(72.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (enabled) Icon(painterResource(R.drawable.ic_expand_more), null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o) }, onClick = { open = false; onSelect(i) }) }
        }
    }
}

@Composable
private fun SpLeft(left: Int, total: Int) {
    Text("$left of $total SP left", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BurnChip(burned: Boolean, onChange: (Boolean) -> Unit) {
    FilterChip(
        selected = burned, onClick = { onChange(!burned) }, label = { Text("Burned") },
        leadingIcon = if (burned) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,
    )
}
```

- [ ] **Step 6: Create `CalcPickers.kt`.** These are bottom sheets, so the shell's top bar and nav stay put.

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeciesPickerSheet(roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        TextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
            placeholder = { Text("Search Pokémon") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
            singleLine = true, shape = CircleShape,
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        )
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            items(shown, key = { it.id }) { s ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(s.id) }.heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SpriteDisc(s.spriteId, s.types.first(), 40.dp, contentDescription = null)
                    Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    s.types.forEach { TypeChip(it, size = ChipSize.Sm) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MovePickerSheet(moves: List<MoveOption>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(moves, key = { it.move.id }) { o ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = o.supported) { onPick(o.move.id) }
                        .alpha(if (o.supported) 1f else 0.38f).heightIn(min = 60.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TypeChip(o.move.type, size = ChipSize.Sm)
                    Column(Modifier.weight(1f)) {
                        Text(o.move.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${o.move.category} · ${moveLine(o.move)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 7: Create `FieldPanel.kt`.**

```kotlin
package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather

@Composable
internal fun FieldPanel(field: Field, tailwind: Boolean, onField: (Field) -> Unit, onTailwind: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionCard(title = null, modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = if (open) "Collapse field" else "Expand field") { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Field", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(fieldSummary(field, tailwind), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChoiceChips("Weather", Weather.entries, field.weather) { onField(field.copy(weather = it)) }
                ChoiceChips("Terrain", Terrain.entries, field.terrain) { onField(field.copy(terrain = it)) }
                Text("Screens", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleChip("Reflect", field.reflect) { onField(field.copy(reflect = it)) }
                    ToggleChip("Light Screen", field.lightScreen) { onField(field.copy(lightScreen = it)) }
                    ToggleChip("Aurora Veil", field.auroraVeil) { onField(field.copy(auroraVeil = it)) }
                }
                SwitchRow("Helping Hand", "Ally raises this move's power by 50%", field.helpingHand) { onField(field.copy(helpingHand = it)) }
                SwitchRow("Friend Guard", "Defender's ally cuts the damage by 25%", field.friendGuard) { onField(field.copy(friendGuard = it)) }
                SwitchRow("Critical hit", null, field.crit) { onField(field.copy(crit = it)) }
                SwitchRow("Tailwind", "Speed only; doesn't change damage", tailwind, onTailwind)
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> ChoiceChips(title: String, options: List<T>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> ToggleChip(enumLabel(o), o == selected) { onSelect(o) } }
        }
    }
}

@Composable
private fun ToggleChip(text: String, selected: Boolean, onToggle: (Boolean) -> Unit) {
    FilterChip(
        selected = selected, onClick = { onToggle(!selected) }, label = { Text(text) },
        leadingIcon = if (selected) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,
    )
}
```

- [ ] **Step 8: Finish `CalcContent`.** In `CalcScreen.kt`:
  - Add these imports:

    ```kotlin
    import androidx.compose.foundation.layout.fillMaxWidth
    import androidx.compose.material3.Button
    import androidx.compose.material3.MaterialTheme
    import androidx.compose.material3.OutlinedButton
    import androidx.compose.runtime.mutableStateOf
    import androidx.compose.runtime.remember
    import androidx.compose.runtime.setValue
    ```

  - Change both previews' `heightDp = 1400` to `heightDp = 2600`.
  - Replace the whole `CalcContent` function with:

```kotlin
private enum class Picker { ATTACKER, DEFENDER, MOVE }

@Composable
fun CalcContent(state: CalcUiState, actions: CalcActions, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    var picker by remember { mutableStateOf<Picker?>(null) }
    val card = Modifier.padding(horizontal = 16.dp)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ToolsRow(onMessage)
        ResultCard(state, card)
        ItemStrip(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
        Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AttackerCard(state, actions, onPickSpecies = { picker = Picker.ATTACKER }, onPickMove = { picker = Picker.MOVE })
            SwapButton(state.canSwap, actions::onSwap)
            DefenderCard(state, actions, onPickSpecies = { picker = Picker.DEFENDER })
        }
        FieldPanel(state.inputs.field, state.inputs.tailwind, actions::onField, actions::onTailwind, card)
        Row(card, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Placeholders until combo calcs and saved benchmarks exist.
            OutlinedButton(onClick = { onMessage("Combo calcs arrive soon") }, Modifier.weight(1f)) { Text("Combo") }
            Button(onClick = { onMessage("Saved benchmarks arrive with Teams") }, Modifier.weight(1f)) { Text("Save benchmark") }
        }
        Text(
            "Abilities aren't applied yet, except Intimidate. Damage assumes full HP.",
            card.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when (picker) {
        Picker.ATTACKER -> SpeciesPickerSheet(state.attackerRoster, { actions.onSpecies(CalcSide.ATTACKER, it); picker = null }, { picker = null })
        Picker.DEFENDER -> SpeciesPickerSheet(state.roster, { actions.onSpecies(CalcSide.DEFENDER, it); picker = null }, { picker = null })
        Picker.MOVE -> MovePickerSheet(state.moves, { actions.onMove(it); picker = null }, { picker = null })
        null -> {}
    }
}
```

- [ ] **Step 9: Run the full suite and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

If `FlowRow` or `ModalBottomSheet` reports a missing opt-in in this BOM, add `@OptIn(ExperimentalLayoutApi::class)` or `@OptIn(ExperimentalMaterial3Api::class)` to that function. `HomeCards.kt` does the same for `FlowRow`.

- [ ] **Step 10: Check it on `cma_16` (debug).** Install it, open Calc (Task 4's `tap_text` helper), and confirm each of these:
  1. Tap the Garchomp row. The sheet lists Garchomp-Mega but not Aegislash-Blade. Type "rilla" and pick Rillaboom. The card and result update.
  2. Pick Garchomp-Mega. The item shows "Garchompite" and is disabled, and the item strip disappears. Pick Garchomp again: the item reads "No item".
  3. Swap. Incineroar now attacks. Open the move row and confirm Low Kick and Heat Crash are greyed out with "Not supported yet" and can't be picked. Pick Flare Blitz.
  4. Swap back. Toggle Intimidate off: the range rises. Toggle it on again.
  5. Open Field and turn on Reflect: the range drops. In the top bar, switch to Singles: the range changes again (no spread, and Reflect at half instead of 2732/4096). Switch back to Doubles.
  6. The stepper: + raises the range, and − twice drops it below the start.
  7. Combo and Save benchmark each show their snackbar.

  Screenshot the cards, the open Field panel, a picker sheet, and the swapped state, in light and dark. Save them to the scratchpad and list the paths.

- [ ] **Step 11: Commit.**

```bash
git add app/src/main/java/app/pokihelp/feature/calc/CalcControls.kt app/src/main/java/app/pokihelp/feature/calc/CalcCards.kt app/src/main/java/app/pokihelp/feature/calc/CalcPickers.kt app/src/main/java/app/pokihelp/feature/calc/FieldPanel.kt app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt app/src/test/java/app/pokihelp/feature/calc/CalcControlsTest.kt
git commit -m "Add attacker, defender, swap and field controls to the damage calc

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Device check on `cma_16` against the mocks

**Files:**
- No planned file changes. If the check finds a defect, fix it in the file that owns it, add a unit test when the fix is logic (not layout), and commit it.

**Interfaces:**
- Consumes: the finished Calc tab from Tasks 1–5, and the mocks `design/03-calc/damage-calc_light.png`, `damage-calc_dark.png`, `damage-calc-field-and-combo_light.png` and `damage-calc-field-and-combo_dark.png`.
- Produces: screenshots in the scratchpad and a written comparison in the report. No tag, no push.

- [ ] **Step 1: Fresh build and install.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`. Then:

```bash
adb uninstall app.pokihelp
adb install app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.pokihelp/.MainActivity
```

Make sure the app's format is Doubles. A fresh install defaults to DOUBLES.

- [ ] **Step 2: Acceptance numbers.** Open Calc (Task 4's `tap_text Calc`) without touching anything else. The screen must show:
  - "GARCHOMP EARTHQUAKE → INCINEROAR" with the badge "7.8% chance to 2HKO" (tertiary, clock icon);
  - "46.5–55.4%";
  - "94–112 of 202 HP · 16 rolls";
  - the sentence "Incineroar always survives one hit. Two hits KO 7.8% of the time, counting Sitrus Berry.";
  - Life Orb selected in the strip, and "Garchomp", "Life Orb · Adamant", "2/32/0/0/0/32" and "Atk 200" on the Attacker card.

  If any value differs, stop and report. Do not edit the numbers to match.

- [ ] **Step 3: Screenshots to compare.** Take each in light (`adb shell cmd uimode night no`) and dark (`... yes`). Save to the scratchpad as `calc-<name>-<light|dark>.png`.
  1. `top`: Calc as opened. Compare it with `damage-calc_*.png`.
  2. `rolls`: with "All 16 damage rolls" expanded.
  3. `cards`: scrolled to the Attacker card, swap button and Defender card. Use `adb shell input swipe 540 1800 540 700 400`.
  4. `field`: the Field panel expanded with Reflect and Sun on.
  5. `bottom`: Combo, Save benchmark and the footnote.

- [ ] **Step 4: Compare against the mocks and list the differences.** Open each mock next to its screenshot. Report every visible difference with a reason: fixed, intended, or left for later. Expected, intended differences:
  - **Item strip values.** The mock's strip shows hand-written sample values (No item 35.6–42.6% "1.8% to 3HKO"; Choice Band 53.5–63.4% "3.5% to 2HKO"). The app shows engine results, which may differ.
  - **Combo block.** The combo block from `damage-calc-field-and-combo_*.png` is not shown, because combo is a placeholder.
  - **Attacker subtitle.** It shows "item · nature" without the ability, because abilities aren't applied.
  - **Swap button.** It sits between the cards and does not overlap them.

  Fix anything else that is clearly off (spacing, color role, type size, corner radius) in this task. Then re-screenshot.

- [ ] **Step 5: Behaviour sweep on the device.** Repeat Task 5 Step 10 items 1–7 quickly, plus these:
  - In Singles, the result card changes.
  - Rotate the device (`adb shell settings put system user_rotation 1`, then `0`). The calc keeps its state, because the ViewModel survives configuration changes.
  - TalkBack spot check. Run `adb shell uiautomator dump` and confirm these nodes carry content descriptions:
    - the swap button ("Swap attacker and defender");
    - the stepper buttons ("Raise Attack boost", "Lower Attack boost");
    - the HP bar ("HP left after the hit: …").

- [ ] **Step 6: Crash check.** Run `adb logcat -d | grep -i "FATAL\|AndroidRuntime"`. It must print nothing from `app.pokihelp`.

- [ ] **Step 7: Run the full suite and the build. Commit only if Step 4 or 5 changed files.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add <the files you changed>
git commit -m "Polish the damage calc after the device check

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

Do not tag and do not push. In the report, list all screenshot paths and the difference list from Step 4. The controller shows the user the Damage Calc before anything else starts (handoff: "show me Home, then the Damage Calc").

---

## Self-review notes (plan author)

- **Handoff §3 item 3 coverage:**
  - Tools chips row: Task 4.
  - Result card (headline, badge, count-up range, "x–y of HP · 16 rolls", HP bar with safe and hatched segments and the Sitrus tick, sentence, "All 16 damage rolls"): Task 4.
  - Combo block: not shown (placeholder).
  - "Same hit, different item" strip: Task 4.
  - Attacker card (Auto-fill disabled, move selector, attack-boost stepper, nature, SP, item, burn): Task 5.
  - Swap: Task 5.
  - Defender card (HP and Def/SpD SP, nature, Intimidate, status as burn, item including Sitrus): Task 5.
  - Field panel (weather, terrain, screens, Helping Hand, Friend Guard, crit, inert Tailwind): Task 5.
  - Combo and Save benchmark placeholders: Task 5.
- **Handoff §4:**
  - The engine is already done.
  - The acceptance example is the default state. It is checked in Task 1 (`opensOnTheHandoffExample`), Task 2 and on the device in Task 6.
  - Intimidate maps to Atk −1, and the stepper boosts the move's attack stat (Task 1).
  - Format drives spread and Reflect (Task 2, `formatDrivesSpreadAndReflect`).
- **Roster:**
  - No `isBattleOnly`, no upcoming species, Megas included (Task 1).
  - Ditto can defend but not attack. It has no damaging move, so swap is disabled (Tasks 1 and 2).
- **basePower-0 moves:** every variable-power move (Low Kick, Heavy Slam, Heat Crash, Seismic Toss, Counter...) is listed greyed out as "Not supported yet" and can't be picked. Tasks 1, 2 and 5.
- **Spec 13.1:** no new dependencies, `feature/calc` package, `viewModelFactory` wiring through `LocalAppContainer`, light and dark previews (Tasks 3, 4 and 5).
- **Data gap decision:** fixed item list (Global Constraints). The data has item names but no effects.
- **Carry-over:** full HP only. `koChance` is unchanged, and the footnote says so.
- **Not in this plan (and why):**
  - SP Optimizer, Speed tiers, Threat matrix, Benchmarks: snackbar placeholders.
  - Pokémon detail: not in scope.
  - Saved calcs: needs Room, which comes with Teams.
  - Meta auto-fill: disabled, no live meta.
  - "Spread hits only one target" toggle: not asked for; doubles always assumes 2+ targets.
  - Levitate, Air Balloon and other abilities: not modelled.
  - A version bump: the controller asks the user before a release.
