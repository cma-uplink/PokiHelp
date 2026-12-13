# PokiHelp Part 2c: the Pokémon detail screen

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the Pokémon detail screen from `design/HANDOFF.md` §3 item 2. Tapping a Pokémon in Home's search results opens it. The screen shows a type-tinted hero and six tabs (Stats, Usage, Counters, Matchups, Moves, Abilities), and opening Garchomp shows the handoff §5 values: 183/150/115/100/105/122 at 0 SP, BST 600, and Ice ×4 / Electric ×0.

**Architecture:**
- `feature/dex/DetailLogic.kt` is pure Kotlin. It builds the whole `DetailUiState` in one function, `buildDetail(inputs, data, samples, favorites, calcAttackers)`, from `GameData`, the sample JSON and the domain functions (`statsAt50`, `defensiveMatchups`, `weaknessGroups`).
- `DetailViewModel` holds `DetailInputs`, rebuilds the state on every change, and reads and writes favourites through two lambdas backed by `Preferences`.
- `DetailContent` is stateless. It takes `DetailUiState`, `GameData` (for the sheets' "learned by" and "Pokémon with this ability" lists) and a `DetailActions` interface. This is the Home and Calc pattern: a ViewModel, a stateless Content, and light and dark previews.
- The calc's own rules are reused, not copied: `attackerRoster(calcRoster(data))` decides whether "Open in calc" works, `moveOptions` decides the "not supported by the calc" note in the move sheet, and `withSp` enforces the SP budget.
- The route is `pokemon/{id}`. It pushes over the shell and hides the top bar and the nav bar. A `SharedTransitionLayout` around the `NavHost` morphs the search-result sprite disc into the hero disc, and the name into the title. The detail route's pop transition drives predictive back.

**Tech stack:** Kotlin 2.5, Jetpack Compose (BOM 2026.12.00: Compose 1.13.1, Material 3 1.5.0), Navigation Compose 2.10.2, DataStore, Coil 3, JUnit 4 and kotlinx-coroutines-test. They are all already in `gradle/libs.versions.toml`.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-v1-design.md`. Section 13 (amendments for Part 2) is binding and overrides sections 6.3, 6.4 and 7. The screen spec is `design/HANDOFF.md`:
- §3 item 2 is the screen.
- §1 is the design system.
- §2 is the shell: detail screens push over the shell, hide the nav bar, use predictive back, and use SharedTransitionLayout.
- §4 is the stat formula and the SP rules.
- §5 is the sample data (Garchomp's real values, usage numbers and the common build).
- The mocks are the 18 PNGs in `design/02-pokemon-detail/`. `design/README.md` says which pass wins:
  - The v2 mocks set the hero and the Stats, Usage and Counters tabs: `detail-stats_*`, `detail-usage_*` and `detail-counters_*`.
  - The v1 mocks set the Moves, Abilities and Matchups tabs, the Mega/Shiny state and both sheets: `detail-moves_*`, `detail-abilities_*`, `detail-matchups_*`, `detail-mega-shiny_*`, `sheet-move_*` and `sheet-ability_*`. Their hero header (+ and ⋮ actions, 4 tabs) is replaced by the v2 header (favourite, compare and calc actions, 6 tabs).

## Global Constraints

- No new library dependencies. Use only the libraries already in `gradle/libs.versions.toml`. If a step seems to need one, stop and ask the user first (handoff: "Ask me before adding any dependency not listed above"). `SharedTransitionLayout` comes from `androidx.compose.animation`, which Material 3 already pulls in.
- Fonts are bundled files in `app/src/main/res/font/`:
  - Roboto Flex and Roboto Mono, under SIL OFL 1.1.
  - The license text is in `licenses/OFL-RobotoFlex.txt` and `licenses/OFL-RobotoMono.txt`.
- Icons are Material Symbols Rounded, converted to vector drawables in `app/src/main/res/drawable/` (Apache 2.0).
- Packages:
  - `app.pokihelp.core.designsystem`
  - `app.pokihelp.core.data` (existing)
  - `app.pokihelp.core.domain` (existing)
  - `app.pokihelp.feature.<name>`. This plan adds `app.pokihelp.feature.dex` (the handoff's ground rules list `feature/dex`; the Dex list joins it in a later part).
- No Hilt and no Room.
- Visual source:
  - `design/HANDOFF.md` gives the exact tokens. Copy its color values verbatim.
  - The PNGs in `design/` set the layout. `design/README.md` says which design pass wins.
  - Open the relevant PNG (light and dark) before writing each tab.
- Every screen and component has `@Preview`s in light and dark.
- Accessibility:
  - WCAG AA contrast.
  - 48dp touch targets.
  - Body text at least 14sp. Nothing functional under 12sp.
  - `contentDescription` on every icon-only button.
  - Status is never shown by color alone. Always pair an icon with a word.
- Never invent game data. Data comes from:
  - `GameData`, or computations on it;
  - `core/data/sample/*.json` (handoff values only).

  Placeholders are clearly marked.
- Disclaimer text, exact: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."
- Version: `versionCode = major*10000 + minor*100 + patch`. This plan does **not** change the version. It stays `0.3.0` (versionCode 300). The controller asks the user before any release. There is no release build in this plan, so no signing key is needed.
- Local environment:
  - Use JDK 17 (`JAVA_HOME`). The controller gives local JDK and Android SDK paths in each dispatch. Steps write `JAVA_HOME=$JDK17`.
  - Emulator: use the existing AVD `cma_16` only. Never create, modify, wipe or delete AVDs.
  - You may install and uninstall `app.pokihelp` on the emulator.
- Git:
  - Work on the existing branch `part2c-pokemon-detail`. It was made from `main` at the v0.3.0 release. Check with `git branch --show-current` before Task 1.
  - Commit messages are plain English and end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
  - Never push. Never create tags.
- Each task runs `./gradlew testDebugUnitTest assembleDebug` (from the repo root, Git Bash, with `JAVA_HOME` set) before committing.
- Detail-specific rules. These decisions come from checking the bundled `champions.json`:
  - **Descriptions:** every move, ability and item `desc` in the bundled data is empty (525 moves, 232 abilities, 182 items). The pipeline asks Showdown for `shortDesc`/`desc` but gets nothing. The sheets show the description when it isn't blank. Otherwise they show "No description in the game data yet." Never write descriptions by hand. Fixing the pipeline is out of scope; the report flags it.
  - **Tier:** the data has no tier. The hero shows "#0445" without "· B tier in M-D".
  - **Move sheet:** the data has no contact flag and no learn method (Lv. up / TM). The sheet drops the "Contact" cell and the "Lv. up / TM" column. "Learned by" lists every species that has the move (no Megas, no battle-only formes).
  - **Usage:** handoff §5 gives real numbers for base Garchomp only: ladder usage 18.7%, brought 54.6%, win rate when brought 48.8%, and the build Life Orb, Rough Skin, Dragon Claw, Rock Slide, Stomping Tantrum, Protect. They live in `assets/sample/pokemon_sample.json`, and the tab labels them "Sample numbers from the design handoff, not live data." The mock's "B tier", "Also seen: …" and "Common spread 2/32/0/0/0/32" are not in §5, so they are not shown. Every other species, Mega Garchomp, the Tournament toggle, the trend chart and teammates show `EmptyState`s.
  - **Counters:** §5 has no counter data for anyone. The tab is an `EmptyState` for every species, with a "See matchups" button.
  - **Sprites:** the shiny toggle uses `Sprites.home(spriteId, shiny = true)`. Some new Champions Megas have no Showdown sprite yet (for example `garchomp-megaz` and `zeraora-mega` return 404). `SpriteDisc` already falls back to the silhouette.
  - **Megas:** the Base/Mega control lists the default forme plus every Mega whose `baseSpecies` is that forme's id (for example Charizard, Mega X, Mega Y). Megas whose base species isn't in the data (Darkrai, Zygarde, Magearna, Zeraora, Floette) show no control. Regional and other formes (Rotom-Wash, Meowstic-F) show no control.
  - **Upcoming without moves:** `zygardemega` and `zeraoramega` have empty learnsets. Their Moves tab shows "Moves not announced yet". This is the Part 1 carry-over.
  - **Open in calc:** feasible. Tapping it switches to the Calc tab with this species (the selected form) as the attacker. It goes through `CalcViewModel.onSpecies(CalcSide.ATTACKER, id)`, so the calc's own roster rules apply. The icon is dimmed for species the calc can't take: upcoming species, battle-only formes, and species with no supported damaging move (Ditto). Tapping it then shows the snackbar "<Name> can't be used in the Damage Calc yet."
  - **Favourite:** persisted in DataStore as a string set (spec 6.4: favourites are ID sets), keyed by the base form's id, so Garchomp and Mega Garchomp share one star.
  - **Compare:** the snackbar "Compare arrives with the Dex".
  - **Shared transition:** feasible with Compose 1.13.1 and Navigation 2.10.2. There is no new dependency.
  - **Calc pickers:** they do not open detail. A tap there picks a Pokémon, and adding a second tap target to each row isn't cheap or clear.
  - **SP preview:** not saved (spec 6.4). The nature picker sets +10% / −10% per stat, as the mock does, so the preview can show "+10% Atk" without a −10% stat. The caption names the nature only when both are set ("Adamant nature").

---

### Task 1: Detail state, logic and sample data (pure Kotlin)

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/domain/Stats.kt`. Add a `statsAt50(base, sp, plus, minus, maxSpPerStat)` overload, and make the `Nature` version delegate to it.
- Modify: `app/src/main/java/app/pokihelp/core/domain/Matchups.kt`. Make `GROUP_ORDER` public by removing `private`.
- Modify: `app/src/main/java/app/pokihelp/core/data/sample/SampleRepository.kt`. Add `SampleBuild`, `PokemonSample` and `pokemon()`.
- Create: `app/src/main/assets/sample/pokemon_sample.json`
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailLogic.kt`
- Test: `app/src/test/java/app/pokihelp/core/domain/StatsTest.kt` (append one test)
- Test: `app/src/test/java/app/pokihelp/core/data/sample/SampleRepositoryTest.kt` (append one test)
- Test: `app/src/test/java/app/pokihelp/feature/dex/DetailLogicTest.kt`

**Interfaces:**
- Consumes:
  - `GameData` (`species`, `speciesById`, `movesById`, `abilitiesById`, `itemsById`, `rules.maxSpPerStat`, `rules.maxSpTotal`, `typeChart`).
  - `Species` (`id`, `num`, `name`, `types`, `baseStats`, `abilities.slot0/slot1/hidden`, `baseSpecies`, `forme`, `status`, `learnset`, `spriteId`, `battleOnly`, `isMega`, `isUpcoming`, `isBattleOnly`).
  - `Move(id, name, type, category, power, accuracy, pp, priority, target, desc)`.
  - `Stats` with `get(Stat)`, `total` and `Stats.ZERO`; `Stat` (`short`); `Nature` (`plus`, `minus`, `displayName`).
  - `ALL_TYPES`, `TypeChart`, `defensiveMatchups(chart, types)` and `weaknessGroups(matchups)` from `app.pokihelp.core.domain`.
  - `GameJson` from `app.pokihelp.core.data`.
- Produces (later tasks rely on these exact names):
  - In `app.pokihelp.core.domain`:
    - `fun statsAt50(base: Stats, sp: Stats, plus: Stat?, minus: Stat?, maxSpPerStat: Int = 32): Stats`
    - `val GROUP_ORDER: List<Double>` (now public; `[4.0, 2.0, 0.5, 0.25, 0.0]`)
  - In `app.pokihelp.core.data.sample`:
    - `data class SampleBuild(item: String, ability: String, moves: List<String>)`
    - `data class PokemonSample(speciesId: String, regulation: String, ladderUsage: Double, brought: Double, winRate: Double, build: SampleBuild)`
    - `fun SampleRepository.pokemon(): List<PokemonSample>`
  - In `app.pokihelp.feature.dex`:
    - `enum class DetailTab(label: String) { STATS, USAGE, COUNTERS, MATCHUPS, MOVES, ABILITIES }`
    - `enum class AbilitySlot(label: String) { FIRST, SECOND, HIDDEN }` with labels "Ability 1", "Ability 2" and "Hidden".
    - `val MOVE_CATEGORIES: List<String>` (`Physical`, `Special`, `Status`)
    - `data class StatRow(stat: Stat, value: Int, zeroSp: Int, base: Int)`
    - `data class AbilityRow(id: String, name: String, desc: String, slot: AbilitySlot)`
    - `data class UsageView(regulation: String, ladderUsage: Double, brought: Double, winRate: Double, item: String, ability: String, moves: List<Move>)`
    - `data class DetailInputs(speciesId: String, shiny = false, tab = DetailTab.STATS, sp = Stats.ZERO, plus: Stat? = null, minus: Stat? = null, spStat = Stat.ATK, moveType: String? = null, categories: Set<String> = emptySet(), openedId: String = speciesId)`
    - `data class DetailUiState(inputs, species, name, group: List<Species>, stats: List<StatRow>, bst: Int, nature: Nature?, spLeft: Int, maxSpPerStat: Int, maxSpTotal: Int, matchups: List<Pair<Double, List<String>>>, moves: List<Move>, shownMoves: List<Move>, moveTypes: List<String>, abilities: List<AbilityRow>, megaNotes: List<String>, usage: UsageView?, canOpenInCalc: Boolean, favorite: Boolean)` with `val rootId: String`
    - `fun formGroup(data, species): List<Species>`
    - `fun formLabel(species): String`
    - `fun displayName(species): String`
    - `fun dexNumber(num: Int): String`
    - `fun withNatureMod(plus: Stat?, minus: Stat?, stat: Stat, mod: Int): Pair<Stat?, Stat?>`
    - `fun natureMod(plus: Stat?, minus: Stat?, stat: Stat): Int`
    - `fun natureOf(plus: Stat?, minus: Stat?): Nature?`
    - `fun statRows(species, sp, plus, minus, maxSpPerStat): List<StatRow>`
    - `fun matchupGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>>`
    - `fun learnsetMoves(data, species): List<Move>`
    - `fun filterMoves(moves, type: String?, categories: Set<String>): List<Move>`
    - `fun abilitySlot(species, abilityId): AbilitySlot?`
    - `fun abilityRows(data, species): List<AbilityRow>`
    - `fun abilityHolders(data, abilityId): List<Pair<Species, AbilitySlot>>`
    - `fun moveLearners(data, moveId): List<Species>`
    - `fun megaNotes(data, group, species): List<String>`
    - `fun usageView(sample: PokemonSample?, data): UsageView?`
    - `fun buildDetail(inputs, data, samples: List<PokemonSample>, favorites: Set<String>, calcAttackers: Set<String>): DetailUiState`

- [ ] **Step 1: Check the branch.** Run `git branch --show-current`. It must print `part2c-pokemon-detail`. If it doesn't, stop and report.

- [ ] **Step 2: Write the failing stat-overload test.** Append this method inside `class StatsTest` in `StatsTest.kt`. It is the same package, so it needs no new imports.

```kotlin
    @Test fun plusAndMinusGivenDirectly() {
        val sp = Stats(0, 32, 0, 0, 0, 0)
        assertEquals(200, statsAt50(garchomp, sp, Stat.ATK, null).atk) // floor(182 * 1.1)
        assertEquals(135, statsAt50(garchomp, Stats.ZERO, null, Stat.ATK).atk) // floor(150 * 0.9)
        assertEquals(statsAt50(garchomp, sp, Nature.ADAMANT), statsAt50(garchomp, sp, Stat.ATK, Stat.SPA))
    }
```

- [ ] **Step 3: Write the failing sample test.** Append this method inside `class SampleRepositoryTest`:

```kotlin
    @Test fun pokemonSampleHasHandoffValues() {
        val g = repo.pokemon().single()
        assertEquals("garchomp", g.speciesId)
        assertEquals("Reg M-D", g.regulation)
        assertEquals(18.7, g.ladderUsage, 0.0)
        assertEquals(54.6, g.brought, 0.0)
        assertEquals(48.8, g.winRate, 0.0)
        assertEquals(SampleBuild("lifeorb", "roughskin", listOf("dragonclaw", "rockslide", "stompingtantrum", "protect")), g.build)
        val d = RealData.data
        assertTrue(g.build.item in d.itemsById)
        assertTrue(g.build.ability in d.abilitiesById)
        g.build.moves.forEach { assertTrue("$it not learned", it in d.speciesById.getValue("garchomp").learnset) }
    }
```

- [ ] **Step 4: Write the failing logic tests.** Create `DetailLogicTest.kt`:

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DetailLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private val samples = SampleRepository { File("src/main/assets/sample/$it").readText() }.pokemon()

    @Test fun formGroups() {
        val chomp = listOf("garchomp", "garchompmega", "garchompmegaz")
        assertEquals(chomp, formGroup(data, sp("garchomp")).map { it.id })
        assertEquals(chomp, formGroup(data, sp("garchompmega")).map { it.id })
        assertEquals(listOf("charizard", "charizardmegax", "charizardmegay"), formGroup(data, sp("charizard")).map { it.id })
        assertEquals(listOf("darkraimega"), formGroup(data, sp("darkraimega")).map { it.id }) // base Darkrai isn't in the data
        assertEquals(listOf("rotomwash"), formGroup(data, sp("rotomwash")).map { it.id })
        assertEquals(listOf("meowsticf"), formGroup(data, sp("meowsticf")).map { it.id }) // Megas hang off the default forme only
        assertEquals(listOf("aegislashblade"), formGroup(data, sp("aegislashblade")).map { it.id })
    }

    @Test fun namesAndLabels() {
        assertEquals("Garchomp", displayName(sp("garchomp")))
        assertEquals("Mega Garchomp", displayName(sp("garchompmega")))
        assertEquals("Mega Charizard X", displayName(sp("charizardmegax")))
        assertEquals("Base", formLabel(sp("garchomp")))
        assertEquals("Mega", formLabel(sp("garchompmega")))
        assertEquals("Mega Z", formLabel(sp("garchompmegaz")))
        assertEquals("#0445", dexNumber(445))
    }

    @Test fun statRowsMatchTheHandoffAndMocks() {
        val zero = statRows(sp("garchomp"), Stats.ZERO, null, null, 32)
        assertEquals(listOf(183, 150, 115, 100, 105, 122), zero.map { it.value })
        assertEquals(zero.map { it.value }, zero.map { it.zeroSp })
        assertEquals(listOf(108, 130, 95, 80, 85, 102), zero.map { it.base })
        val atk = statRows(sp("garchomp"), Stats(0, 32, 0, 0, 0, 0), Stat.ATK, null, 32).first { it.stat == Stat.ATK }
        assertEquals(StatRow(Stat.ATK, 200, 150, 130), atk) // detail-stats mock: "Atk 150 → 200"
        val mega = statRows(sp("garchompmega"), Stats(0, 32, 0, 0, 0, 0), Stat.ATK, null, 32).first { it.stat == Stat.ATK }
        assertEquals(StatRow(Stat.ATK, 244, 190, 170), mega) // detail-mega-shiny mock: "Atk 190 → 244"
    }

    @Test fun natureEdits() {
        assertEquals(Stat.ATK to null, withNatureMod(null, null, Stat.ATK, 1))
        assertEquals(Stat.ATK to Stat.SPA, withNatureMod(Stat.ATK, null, Stat.SPA, -1))
        assertEquals(null to Stat.SPA, withNatureMod(Stat.ATK, Stat.SPA, Stat.ATK, 0))
        assertEquals(Stat.SPA to null, withNatureMod(Stat.ATK, Stat.SPA, Stat.SPA, 1)) // +10% moves onto the −10% stat, which clears it
        assertEquals(Stat.ATK to null, withNatureMod(Stat.ATK, null, Stat.HP, -1)) // natures never touch HP
        assertEquals(1, natureMod(Stat.ATK, Stat.SPA, Stat.ATK))
        assertEquals(-1, natureMod(Stat.ATK, Stat.SPA, Stat.SPA))
        assertEquals(0, natureMod(Stat.ATK, Stat.SPA, Stat.DEF))
        assertEquals(Nature.ADAMANT, natureOf(Stat.ATK, Stat.SPA))
        assertNull(natureOf(Stat.ATK, null))
    }

    @Test fun matchupsKeepAllFiveGroups() {
        val g = matchupGroups(data.typeChart, sp("garchomp").types)
        assertEquals(listOf(4.0, 2.0, 0.5, 0.25, 0.0), g.map { it.first })
        assertEquals(listOf("Ice"), g[0].second)
        assertEquals(listOf("Dragon", "Fairy"), g[1].second)
        assertEquals(listOf("Fire", "Poison", "Rock"), g[2].second)
        assertTrue(g[3].second.isEmpty())
        assertEquals(listOf("Electric"), g[4].second)
    }

    @Test fun movesSortAndFilter() {
        val moves = learnsetMoves(data, sp("garchomp"))
        assertEquals(sp("garchomp").learnset.size, moves.size)
        val damaging = moves.count { it.category != "Status" }
        assertTrue(moves.take(damaging).none { it.category == "Status" }) // status moves come last
        assertEquals("Draco Meteor", moves.first().name) // strongest STAB move first
        assertEquals(
            setOf("outrage", "dragonrush", "dragonclaw", "breakingswipe", "dragontail", "scaleshot"),
            filterMoves(moves, "Dragon", setOf("Physical")).map { it.id }.toSet(),
        )
        assertEquals(moves, filterMoves(moves, null, emptySet()))
        assertTrue(learnsetMoves(data, sp("zygardemega")).isEmpty())
    }

    @Test fun abilitiesAndMegaNotes() {
        assertEquals(
            listOf("Sand Veil" to AbilitySlot.FIRST, "Rough Skin" to AbilitySlot.HIDDEN),
            abilityRows(data, sp("garchomp")).map { it.name to it.slot },
        )
        val group = formGroup(data, sp("garchomp"))
        assertEquals(
            listOf(
                "Mega Garchomp has Sand Force. Switch to Mega above to see it.",
                "Mega Garchomp Z has Levitate. Switch to Mega Z above to see it.",
            ),
            megaNotes(data, group, sp("garchomp")),
        )
        assertTrue(megaNotes(data, group, sp("garchompmega")).isEmpty())
        assertEquals(AbilitySlot.HIDDEN, abilitySlot(sp("garchomp"), "roughskin"))
        assertNull(abilitySlot(sp("garchomp"), "levitate"))
        assertEquals(
            listOf("sharpedo" to AbilitySlot.FIRST, "garchomp" to AbilitySlot.HIDDEN),
            abilityHolders(data, "roughskin").map { it.first.id to it.second },
        )
    }

    @Test fun learnersSkipMegasAndBattleFormes() {
        val ids = moveLearners(data, "earthquake").map { it.id }
        assertTrue("garchomp" in ids)
        assertFalse("garchompmega" in ids)
        assertTrue(moveLearners(data, "earthquake").all { it.battleOnly == null })
    }

    @Test fun usageSampleMapsToNames() {
        val u = usageView(samples.firstOrNull { it.speciesId == "garchomp" }, data)!!
        assertEquals(18.7, u.ladderUsage, 0.0)
        assertEquals("Life Orb", u.item)
        assertEquals("Rough Skin", u.ability)
        assertEquals(listOf("Dragon Claw", "Rock Slide", "Stomping Tantrum", "Protect"), u.moves.map { it.name })
        assertNull(usageView(null, data))
    }

    @Test fun buildDetailWiresItTogether() {
        val s = buildDetail(DetailInputs("garchompmega"), data, samples, setOf("garchomp"), setOf("garchompmega"))
        assertEquals("Mega Garchomp", s.name)
        assertEquals("garchomp", s.rootId)
        assertTrue(s.favorite) // favourites are stored by the base form
        assertTrue(s.canOpenInCalc)
        assertNull(s.usage) // the handoff gives usage for base Garchomp only
        assertEquals(700, s.bst)
        assertEquals(66, s.spLeft)
        assertEquals("garchompmega", s.inputs.openedId)
        assertEquals(s.moves.size, s.shownMoves.size)
        assertTrue("Dragon" in s.moveTypes && "Ice" !in s.moveTypes)
    }
}
```

- [ ] **Step 5: Run the tests and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.domain.StatsTest' --tests 'app.pokihelp.core.data.sample.SampleRepositoryTest' --tests 'app.pokihelp.feature.dex.*'`
Expected: compilation FAILS with unresolved references (`pokemon`, `SampleBuild`, `formGroup`, ...).

- [ ] **Step 6: Add the stat overload.** In `Stats.kt`, replace the whole `statsAt50` function (from its KDoc line to its closing brace) with:

```kotlin
/** Champions level-50 stats (Showdown champions/scripts.ts): IVs fixed, SP replaces EVs. */
fun statsAt50(base: Stats, sp: Stats = Stats.ZERO, nature: Nature = Nature.HARDY, maxSpPerStat: Int = 32): Stats =
    statsAt50(base, sp, nature.plus, nature.minus, maxSpPerStat)

/** Same formula with the +10% and −10% stats given directly; the detail SP preview can set one without the other. */
fun statsAt50(base: Stats, sp: Stats, plus: Stat?, minus: Stat?, maxSpPerStat: Int = 32): Stats {
    Stat.entries.forEach { require(sp[it] in 0..maxSpPerStat) { "SP for $it out of range: ${sp[it]}" } }
    fun other(stat: Stat): Int {
        val raw = base[stat] + sp[stat] + 20
        return when (stat) {
            plus -> raw * 110 / 100
            minus -> raw * 90 / 100
            else -> raw
        }
    }
    return Stats(
        hp = base.hp + sp.hp + 75,
        atk = other(Stat.ATK), def = other(Stat.DEF), spa = other(Stat.SPA),
        spd = other(Stat.SPD), spe = other(Stat.SPE),
    )
}
```

- [ ] **Step 7: Make the group order public.** In `Matchups.kt`, replace `private val GROUP_ORDER = listOf(4.0, 2.0, 0.5, 0.25, 0.0)` with:

```kotlin
/** Weakness groups in display order: ×4, ×2, ×½, ×¼, ×0. */
val GROUP_ORDER = listOf(4.0, 2.0, 0.5, 0.25, 0.0)
```

- [ ] **Step 8: Add the sample file.** Create `app/src/main/assets/sample/pokemon_sample.json`. The values are handoff §5, verbatim:

```json
[
  {
    "speciesId": "garchomp",
    "regulation": "Reg M-D",
    "ladderUsage": 18.7,
    "brought": 54.6,
    "winRate": 48.8,
    "build": {"item": "lifeorb", "ability": "roughskin", "moves": ["dragonclaw", "rockslide", "stompingtantrum", "protect"]}
  }
]
```

- [ ] **Step 9: Extend `SampleRepository.kt`.** Add the two classes under `SampleTeam`, and add `pokemon()` inside the class:

```kotlin
@Serializable data class SampleBuild(val item: String, val ability: String, val moves: List<String>)
@Serializable data class PokemonSample(
    val speciesId: String,
    val regulation: String,
    val ladderUsage: Double,
    val brought: Double,
    val winRate: Double,
    val build: SampleBuild,
)
```

```kotlin
    /** Per-Pokémon usage from handoff §5 (Garchomp only). Ids, not names, so names come from GameData. */
    fun pokemon(): List<PokemonSample> = GameJson.decodeFromString(readAsset("pokemon_sample.json"))
```

- [ ] **Step 10: Create `DetailLogic.kt`.**

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.PokemonSample
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.GROUP_ORDER
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.defensiveMatchups
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.core.domain.weaknessGroups
import java.util.Locale

enum class DetailTab(val label: String) {
    STATS("Stats"), USAGE("Usage"), COUNTERS("Counters"), MATCHUPS("Matchups"), MOVES("Moves"), ABILITIES("Abilities"),
}

enum class AbilitySlot(val label: String) { FIRST("Ability 1"), SECOND("Ability 2"), HIDDEN("Hidden") }

val MOVE_CATEGORIES = listOf("Physical", "Special", "Status")

/** [value] is the stat now; [zeroSp] is the same stat at 0 SP and neutral nature (the bar's base fill). */
data class StatRow(val stat: Stat, val value: Int, val zeroSp: Int, val base: Int)
data class AbilityRow(val id: String, val name: String, val desc: String, val slot: AbilitySlot)
data class UsageView(
    val regulation: String,
    val ladderUsage: Double,
    val brought: Double,
    val winRate: Double,
    val item: String,
    val ability: String,
    val moves: List<Move>,
)

data class DetailInputs(
    val speciesId: String,
    val shiny: Boolean = false,
    val tab: DetailTab = DetailTab.STATS,
    val sp: Stats = Stats.ZERO,
    val plus: Stat? = null,
    val minus: Stat? = null,
    val spStat: Stat = Stat.ATK,
    val moveType: String? = null,
    val categories: Set<String> = emptySet(),
    val openedId: String = speciesId, // shared-element key: stays the opened species while the form changes
)

data class DetailUiState(
    val inputs: DetailInputs,
    val species: Species,
    val name: String,
    val group: List<Species>,
    val stats: List<StatRow>,
    val bst: Int,
    val nature: Nature?,
    val spLeft: Int,
    val maxSpPerStat: Int,
    val maxSpTotal: Int,
    val matchups: List<Pair<Double, List<String>>>,
    val moves: List<Move>,
    val shownMoves: List<Move>,
    val moveTypes: List<String>,
    val abilities: List<AbilityRow>,
    val megaNotes: List<String>,
    val usage: UsageView?,
    val canOpenInCalc: Boolean,
    val favorite: Boolean,
) {
    /** The base form's id: favourites and the form switcher hang off it. */
    val rootId: String get() = group.first().id
}

/** The default forme plus its Megas. Other formes, and Megas whose base isn't in the data, stand alone. */
fun formGroup(data: GameData, species: Species): List<Species> {
    val baseId = species.baseSpecies
    val root = if (species.isMega) data.speciesById[baseId]?.takeIf { !it.isMega } else species
    if (root != null && root.id != baseId) return listOf(root)
    return listOfNotNull(root) + data.species.filter { it.isMega && it.baseSpecies == baseId }
}

/** "Base", "Mega", "Mega X", "Curly Mega"... */
fun formLabel(species: Species): String = if (!species.isMega) "Base" else species.forme.orEmpty().replace('-', ' ')

/** "Garchomp-Mega-Z" -> "Mega Garchomp Z"; other names stay as Showdown writes them. */
fun displayName(species: Species): String =
    if (!species.isMega) species.name else "Mega " + species.name.split('-').filter { it != "Mega" }.joinToString(" ")

fun dexNumber(num: Int): String = String.format(Locale.ROOT, "#%04d", num)

/** Sets [stat] to +10% ([mod] 1), −10% (-1) or neutral (0). HP is never changed by a nature. */
fun withNatureMod(plus: Stat?, minus: Stat?, stat: Stat, mod: Int): Pair<Stat?, Stat?> {
    if (stat == Stat.HP) return plus to minus
    val p = if (plus == stat) null else plus
    val m = if (minus == stat) null else minus
    return when (mod) {
        1 -> stat to m
        -1 -> p to stat
        else -> p to m
    }
}

fun natureMod(plus: Stat?, minus: Stat?, stat: Stat): Int = when (stat) {
    plus -> 1
    minus -> -1
    else -> 0
}

/** The real nature for a +/− pair, or null while only one side is set. */
fun natureOf(plus: Stat?, minus: Stat?): Nature? =
    if (plus == null || minus == null) null else Nature.entries.firstOrNull { it.plus == plus && it.minus == minus }

fun statRows(species: Species, sp: Stats, plus: Stat?, minus: Stat?, maxSpPerStat: Int): List<StatRow> {
    val now = statsAt50(species.baseStats, sp, plus, minus, maxSpPerStat)
    val zero = statsAt50(species.baseStats)
    return Stat.entries.map { StatRow(it, now[it], zero[it], species.baseStats[it]) }
}

/** All five groups in [GROUP_ORDER], empty ones kept so the tab can say "None" (v1 matchups mock). */
fun matchupGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>> {
    val found = weaknessGroups(defensiveMatchups(chart, types)).toMap()
    return GROUP_ORDER.map { it to found[it].orEmpty() }
}

/** Damaging moves first, STAB first, then strongest, then by name. */
fun learnsetMoves(data: GameData, species: Species): List<Move> =
    species.learnset.mapNotNull(data.movesById::get)
        .sortedWith(compareBy({ it.category == "Status" }, { it.type !in species.types }, { -it.power }, { it.name }))

/** No type and no categories selected means "all". */
fun filterMoves(moves: List<Move>, type: String?, categories: Set<String>): List<Move> =
    moves.filter { (type == null || it.type == type) && (categories.isEmpty() || it.category in categories) }

fun abilitySlot(species: Species, abilityId: String): AbilitySlot? = when (abilityId) {
    species.abilities.slot0 -> AbilitySlot.FIRST
    species.abilities.slot1 -> AbilitySlot.SECOND
    species.abilities.hidden -> AbilitySlot.HIDDEN
    else -> null
}

fun abilityRows(data: GameData, species: Species): List<AbilityRow> = with(species.abilities) {
    listOfNotNull(slot0 to AbilitySlot.FIRST, slot1?.let { it to AbilitySlot.SECOND }, hidden?.let { it to AbilitySlot.HIDDEN })
}.map { (id, slot) ->
    val a = data.abilitiesById[id]
    AbilityRow(id, a?.name ?: id, a?.desc.orEmpty(), slot)
}

/** Megas stay (their ability is their own); battle-only formes would only repeat their base. */
fun abilityHolders(data: GameData, abilityId: String): List<Pair<Species, AbilitySlot>> =
    data.species.filter { !it.isBattleOnly }.mapNotNull { s -> abilitySlot(s, abilityId)?.let { s to it } }

/** Megas and battle-only formes share their base's learnset, so they are left out. */
fun moveLearners(data: GameData, moveId: String): List<Species> =
    data.species.filter { it.battleOnly == null && moveId in it.learnset }

/** v1 abilities mock: "Mega Garchomp has Sand Force. Switch to Mega above to see it." */
fun megaNotes(data: GameData, group: List<Species>, species: Species): List<String> =
    if (species.isMega) emptyList() else group.filter { it.isMega }.map { m ->
        val ability = data.abilitiesById[m.abilities.slot0]?.name ?: m.abilities.slot0
        "${displayName(m)} has $ability. Switch to ${formLabel(m)} above to see it."
    }

fun usageView(sample: PokemonSample?, data: GameData): UsageView? = sample?.let { s ->
    UsageView(
        regulation = s.regulation, ladderUsage = s.ladderUsage, brought = s.brought, winRate = s.winRate,
        item = data.itemsById[s.build.item]?.name ?: s.build.item,
        ability = data.abilitiesById[s.build.ability]?.name ?: s.build.ability,
        moves = s.build.moves.mapNotNull(data.movesById::get),
    )
}

fun buildDetail(
    inputs: DetailInputs,
    data: GameData,
    samples: List<PokemonSample>,
    favorites: Set<String>,
    calcAttackers: Set<String>,
): DetailUiState {
    val species = data.speciesById.getValue(inputs.speciesId)
    val group = formGroup(data, species)
    val moves = learnsetMoves(data, species)
    return DetailUiState(
        inputs = inputs,
        species = species,
        name = displayName(species),
        group = group,
        stats = statRows(species, inputs.sp, inputs.plus, inputs.minus, data.rules.maxSpPerStat),
        bst = species.baseStats.total,
        nature = natureOf(inputs.plus, inputs.minus),
        spLeft = data.rules.maxSpTotal - inputs.sp.total,
        maxSpPerStat = data.rules.maxSpPerStat,
        maxSpTotal = data.rules.maxSpTotal,
        matchups = matchupGroups(data.typeChart, species.types),
        moves = moves,
        shownMoves = filterMoves(moves, inputs.moveType, inputs.categories),
        moveTypes = ALL_TYPES.filter { t -> moves.any { it.type == t } },
        abilities = abilityRows(data, species),
        megaNotes = megaNotes(data, group, species),
        usage = usageView(samples.firstOrNull { it.speciesId == species.id }, data),
        canOpenInCalc = species.id in calcAttackers,
        favorite = group.first().id in favorites,
    )
}
```

- [ ] **Step 11: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.domain.*' --tests 'app.pokihelp.core.data.sample.SampleRepositoryTest' --tests 'app.pokihelp.feature.dex.*'`
Expected: PASS. The existing `StatsTest` and `MatchupsTest` tests still pass, because the `Nature` overload gives the same results.

- [ ] **Step 12: Run the full suite and the build, then commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add app/src/main/java/app/pokihelp/core/domain/Stats.kt app/src/main/java/app/pokihelp/core/domain/Matchups.kt app/src/main/java/app/pokihelp/core/data/sample/SampleRepository.kt app/src/main/assets/sample/pokemon_sample.json app/src/main/java/app/pokihelp/feature/dex/DetailLogic.kt app/src/test/java/app/pokihelp/core/domain/StatsTest.kt app/src/test/java/app/pokihelp/core/data/sample/SampleRepositoryTest.kt app/src/test/java/app/pokihelp/feature/dex/DetailLogicTest.kt
git commit -m "Add Pokémon detail state, logic and Garchomp sample usage

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Favourites in DataStore and DetailViewModel

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/data/Preferences.kt`. Add `favoriteSpecies` and `setFavorite`.
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailViewModel.kt`
- Test: `app/src/test/java/app/pokihelp/feature/dex/DetailViewModelTest.kt`

**Interfaces:**
- Consumes:
  - Everything Task 1 produced in `app.pokihelp.feature.dex`, plus `PokemonSample`.
  - From `app.pokihelp.feature.calc`: `calcRoster(data): List<Species>`, `attackerRoster(data, roster): List<Species>` and `withSp(sp, stat, value, maxPer, maxTotal): Stats`.
- Produces:
  - `val Preferences.favoriteSpecies: Flow<Set<String>>`
  - `suspend fun Preferences.setFavorite(id: String, on: Boolean)`
  - `interface DetailActions`. Every method has a default no-op body, so previews pass `object : DetailActions {}`. The methods:
    - `onForm(id: String)`
    - `onShiny(on: Boolean)`
    - `onTab(tab: DetailTab)`
    - `onSpStat(stat: Stat)`
    - `onSp(value: Int)` (for the selected stat)
    - `onNatureMod(mod: Int)` (−1, 0 or 1, for the selected stat)
    - `onMoveType(type: String?)`
    - `onMoveCategory(category: String)` (toggles it)
    - `onFavorite()`
  - `class DetailViewModel(data: GameData, speciesId: String, samples: List<PokemonSample>, favorites: Flow<Set<String>>, setFavorite: suspend (String, Boolean) -> Unit) : ViewModel(), DetailActions` with `val state: StateFlow<DetailUiState>`.

- [ ] **Step 1: Write the failing tests.** Create `DetailViewModelTest.kt`:

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.Stat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data
    private val samples = SampleRepository { File("src/main/assets/sample/$it").readText() }.pokemon()
    private val favorites = MutableStateFlow<Set<String>>(emptySet())

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(id: String = "garchomp") = DetailViewModel(data, id, samples, favorites) { sid, on ->
        favorites.value = if (on) favorites.value + sid else favorites.value - sid
    }

    private fun atk(vm: DetailViewModel) = vm.state.value.stats.first { it.stat == Stat.ATK }

    @Test fun opensOnZeroSpNeutralStats() {
        val s = vm().state.value
        assertEquals(listOf(183, 150, 115, 100, 105, 122), s.stats.map { it.value })
        assertEquals(600, s.bst)
        assertEquals(DetailTab.STATS, s.inputs.tab)
        assertEquals(Stat.ATK, s.inputs.spStat)
        assertEquals(66, s.spLeft)
        assertFalse(s.inputs.shiny)
    }

    @Test fun spAndNatureMatchTheStatsMock() {
        val vm = vm()
        vm.onSp(32)
        vm.onNatureMod(1)
        assertEquals(StatRow(Stat.ATK, 200, 150, 130), atk(vm))
        assertEquals(34, vm.state.value.spLeft)
        assertNull(vm.state.value.nature) // only +10% is set
        vm.onSpStat(Stat.SPA)
        vm.onNatureMod(-1)
        assertEquals("Adamant", vm.state.value.nature?.displayName)
    }

    @Test fun megaKeepsTheSpPreview() {
        val vm = vm()
        vm.onSp(32)
        vm.onNatureMod(1)
        vm.onForm("garchompmega")
        assertEquals("Mega Garchomp", vm.state.value.name)
        assertEquals(244, atk(vm).value)
        assertEquals(700, vm.state.value.bst)
        vm.onForm("charizard") // not in Garchomp's group
        assertEquals("garchompmega", vm.state.value.species.id)
    }

    @Test fun spRespectsTheBudget() {
        val vm = vm()
        vm.onSpStat(Stat.HP); vm.onSp(32)
        vm.onSpStat(Stat.ATK); vm.onSp(32)
        vm.onSpStat(Stat.DEF); vm.onSp(10)
        assertEquals(2, vm.state.value.inputs.sp.def)
        assertEquals(0, vm.state.value.spLeft)
        vm.onSp(40)
        assertEquals(2, vm.state.value.inputs.sp.def)
    }

    @Test fun hpIgnoresNaturePicks() {
        val vm = vm()
        vm.onSpStat(Stat.HP)
        vm.onNatureMod(1)
        assertNull(vm.state.value.inputs.plus)
    }

    @Test fun favoriteTogglesThroughTheStore() = runTest(dispatcher) {
        val vm = vm("garchompmega")
        runCurrent()
        vm.onFavorite()
        runCurrent()
        assertEquals(setOf("garchomp"), favorites.value)
        assertTrue(vm.state.value.favorite)
        vm.onFavorite()
        runCurrent()
        assertFalse(vm.state.value.favorite)
    }

    @Test fun moveFilters() {
        val vm = vm()
        vm.onTab(DetailTab.MOVES)
        vm.onMoveType("Dragon")
        vm.onMoveCategory("Physical")
        val shown = vm.state.value.shownMoves
        assertTrue(shown.isNotEmpty() && shown.all { it.type == "Dragon" && it.category == "Physical" })
        vm.onMoveCategory("Physical") // toggles off
        assertTrue(vm.state.value.shownMoves.any { it.id == "dracometeor" })
        vm.onMoveType(null)
        assertEquals(vm.state.value.moves, vm.state.value.shownMoves)
    }

    @Test fun openInCalcFollowsTheCalcRoster() {
        assertTrue(vm("garchomp").state.value.canOpenInCalc)
        assertTrue(vm("garchompmega").state.value.canOpenInCalc)
        assertFalse(vm("zeraoramega").state.value.canOpenInCalc) // upcoming
        assertFalse(vm("aegislashblade").state.value.canOpenInCalc) // battle-only
        assertFalse(vm("ditto").state.value.canOpenInCalc) // no damaging move
    }

    @Test fun usageSampleOnlyForBaseGarchomp() {
        assertEquals(18.7, vm("garchomp").state.value.usage!!.ladderUsage, 0.0)
        assertNull(vm("garchompmega").state.value.usage)
        assertNull(vm("incineroar").state.value.usage)
    }

    @Test fun upcomingMegaWithoutMoves() {
        val s = vm("zygardemega").state.value
        assertTrue(s.species.isUpcoming)
        assertTrue(s.moves.isEmpty())
        assertEquals(listOf("zygardemega"), s.group.map { it.id })
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.dex.DetailViewModelTest'`
Expected: compilation FAILS with "Unresolved reference: DetailViewModel".

- [ ] **Step 3: Add favourites to `Preferences.kt`.** Add the import `androidx.datastore.preferences.core.stringSetPreferencesKey`. Add these members inside the class, under `dynamicKey` and the setters:

```kotlin
    private val favoritesKey = stringSetPreferencesKey("favorite_species")

    /** Favourite Pokémon by base-form id (spec 6.4: favourites are ID sets in DataStore). */
    val favoriteSpecies: Flow<Set<String>> = store.data.map { it[favoritesKey] ?: emptySet() }

    suspend fun setFavorite(id: String, on: Boolean) {
        store.edit { p ->
            val now = p[favoritesKey] ?: emptySet()
            p[favoritesKey] = if (on) now + id else now - id
        }
    }
```

- [ ] **Step 4: Create `DetailViewModel.kt`.**

```kotlin
package app.pokihelp.feature.dex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.sample.PokemonSample
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.withSp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the detail screen can ask for. Default bodies let previews pass `object : DetailActions {}`. */
interface DetailActions {
    fun onForm(id: String) {}
    fun onShiny(on: Boolean) {}
    fun onTab(tab: DetailTab) {}
    fun onSpStat(stat: Stat) {}
    fun onSp(value: Int) {}
    fun onNatureMod(mod: Int) {}
    fun onMoveType(type: String?) {}
    fun onMoveCategory(category: String) {}
    fun onFavorite() {}
}

class DetailViewModel(
    private val data: GameData,
    speciesId: String,
    private val samples: List<PokemonSample>,
    favorites: Flow<Set<String>>,
    private val setFavorite: suspend (String, Boolean) -> Unit,
) : ViewModel(), DetailActions {
    // "Open in calc" works only for species the calc's own attacker picker accepts.
    private val calcAttackers = attackerRoster(data, calcRoster(data)).mapTo(HashSet()) { it.id }
    private var favoriteIds: Set<String> = emptySet()
    private val _state = MutableStateFlow(build(DetailInputs(speciesId)))
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    init {
        favorites.onEach { ids -> favoriteIds = ids; edit { it } }.launchIn(viewModelScope)
    }

    private fun build(inputs: DetailInputs) = buildDetail(inputs, data, samples, favoriteIds, calcAttackers)
    private fun edit(change: (DetailInputs) -> DetailInputs) = _state.update { build(change(it.inputs)) }

    override fun onForm(id: String) {
        if (_state.value.group.any { it.id == id }) edit { it.copy(speciesId = id) }
    }

    override fun onShiny(on: Boolean) = edit { it.copy(shiny = on) }
    override fun onTab(tab: DetailTab) = edit { it.copy(tab = tab) }
    override fun onSpStat(stat: Stat) = edit { it.copy(spStat = stat) }
    override fun onSp(value: Int) =
        edit { it.copy(sp = withSp(it.sp, it.spStat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onNatureMod(mod: Int) = edit {
        val (plus, minus) = withNatureMod(it.plus, it.minus, it.spStat, mod)
        it.copy(plus = plus, minus = minus)
    }

    override fun onMoveType(type: String?) = edit { it.copy(moveType = type) }
    override fun onMoveCategory(category: String) = edit {
        it.copy(categories = if (category in it.categories) it.categories - category else it.categories + category)
    }

    override fun onFavorite() {
        val s = _state.value
        viewModelScope.launch { setFavorite(s.rootId, !s.favorite) }
    }
}
```

- [ ] **Step 5: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.dex.*'`
Expected: PASS.

- [ ] **Step 6: Run the full suite and the build, then commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add app/src/main/java/app/pokihelp/core/data/Preferences.kt app/src/main/java/app/pokihelp/feature/dex/DetailViewModel.kt app/src/test/java/app/pokihelp/feature/dex/DetailViewModelTest.kt
git commit -m "Add the detail view model with favourites stored in DataStore

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Detail icons, StatBar and WeaknessGroup

**Files:**
- Create in `app/src/main/res/drawable/`: `ic_star.xml`, `ic_star_fill1.xml`, `ic_compare_arrows.xml`, `ic_visibility_off.xml`, `ic_flare.xml`, `ic_radio_button_checked.xml`, `ic_contrast.xml`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/StatBar.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/WeaknessGroup.kt`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/IconsTest.kt` (append one test)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/components/WeaknessGroupTest.kt`

**Interfaces:**
- Consumes: `NumberStyle`, `PokiHelpTheme` and `LocalPokiTypeColors` from `app.pokihelp.core.designsystem`, and `TypeChip` from the components package.
- Produces:
  - `R.drawable.ic_star`, `ic_star_fill1`, `ic_compare_arrows`, `ic_visibility_off`, `ic_flare` (Physical), `ic_radio_button_checked` (Special) and `ic_contrast` (Status).
  - `@Composable fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255, color: Color = MaterialTheme.colorScheme.primary)`
  - `@Composable fun WeaknessGroup(multiplier: Double, types: List<String>, modifier: Modifier = Modifier)`
  - `fun weaknessLabel(multiplier: Double): Pair<String, String>`

- [ ] **Step 1: Write the failing tests.** Append inside `class IconsTest`:

```kotlin
    @Test fun detailIconsExist() {
        for (n in listOf("star", "star_fill1", "compare_arrows", "visibility_off", "flare", "radio_button_checked", "contrast"))
            assertTrue("missing ic_$n.xml", File("src/main/res/drawable/ic_$n.xml").exists())
    }
```

Create `WeaknessGroupTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class WeaknessGroupTest {
    @Test fun labelsPairASymbolWithAWord() {
        assertEquals("×4" to "Weak", weaknessLabel(4.0))
        assertEquals("×2" to "Weak", weaknessLabel(2.0))
        assertEquals("×½" to "Resists", weaknessLabel(0.5))
        assertEquals("×¼" to "Resists", weaknessLabel(0.25))
        assertEquals("×0" to "Immune", weaknessLabel(0.0))
    }
}
```

- [ ] **Step 2: Run them and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.designsystem.*'`
Expected: compilation FAILS with "Unresolved reference: weaknessLabel".

- [ ] **Step 3: Fetch and convert the icons.** Save this throwaway script to your scratchpad directory as `icons.js`. Do not commit it. It is the Part 2b script, plus support for the filled variant: `star_fill1` reads `star/materialsymbolsrounded/star_fill1_24px.svg`.

```js
// usage (from the repo root): node <scratchpad>/icons.js star star_fill1 ...
const fs = require('fs');
(async () => {
  for (const n of process.argv.slice(2)) {
    const folder = n.replace(/_fill1$/, '');
    const url = `https://raw.githubusercontent.com/google/material-design-icons/master/symbols/web/${folder}/materialsymbolsrounded/${n}_24px.svg`;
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

Run: `node "<scratchpad>/icons.js" star star_fill1 compare_arrows visibility_off flare radio_button_checked contrast`

If a name 404s, pick the closest Material Symbol, save it under the name listed above, and note it in the report. Open each file and check it has one `<path>`.

- [ ] **Step 4: Create `StatBar.kt`.** It matches the stat rows of `detail-stats_*.png`: the bar fills in the type accent, and the gain from SP and nature is a tertiary segment.

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme

/**
 * Handoff StatBar: an 8dp track, [base] filled in [color], and the gain up to [value] in tertiary.
 * Scaled to [max]; 255 keeps nearly every level-50 stat inside the track, and anything higher fills it.
 */
@Composable
fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255, color: Color = MaterialTheme.colorScheme.primary) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val gain = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2)
        fun w(v: Int) = size.width * (v.toFloat() / max).coerceIn(0f, 1f)
        drawRoundRect(track, cornerRadius = r)
        if (value > base) drawRoundRect(gain, size = Size(w(value), size.height), cornerRadius = r)
        drawRoundRect(color, size = Size(w(minOf(base, value)), size.height), cornerRadius = r)
    }
}

@Composable
private fun BarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    StatBar(183, 183)
    StatBar(150, 200)
    StatBar(150, 135)
}

@Preview(showBackground = true) @Composable private fun StatBarLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { BarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun StatBarDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { BarSamples() } }
```

- [ ] **Step 5: Create `WeaknessGroup.kt`.** It matches `detail-matchups_*.png`: a multiplier pill, a word (WEAK, RESISTS or IMMUNE) and the type chips. The color is never the only signal, because the word and the "×n" text are always shown.

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme

/** ×4 -> ("×4", "Weak"). */
fun weaknessLabel(multiplier: Double): Pair<String, String> = when (multiplier) {
    4.0 -> "×4" to "Weak"
    2.0 -> "×2" to "Weak"
    0.5 -> "×½" to "Resists"
    0.25 -> "×¼" to "Resists"
    else -> "×0" to "Immune"
}

/** One handoff WeaknessGroup row. An empty [types] list reads "None". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaknessGroup(multiplier: Double, types: List<String>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val grass = LocalPokiTypeColors.current["grass"] // the mock's resist greens are the grass tint pair
    val (label, word) = weaknessLabel(multiplier)
    val (bg, fg) = when (multiplier) {
        4.0 -> c.error to c.onError
        2.0 -> c.errorContainer to c.onErrorContainer
        0.5 -> grass.tint to grass.onTint
        0.25 -> grass.onTint to grass.tint
        else -> c.inverseSurface to c.inverseOnSurface
    }
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = c.surfaceContainer) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.widthIn(min = 52.dp).heightIn(min = 32.dp).background(bg, MaterialTheme.shapes.small).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = fg, style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(word.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                if (types.isEmpty()) Text("None", style = MaterialTheme.typography.bodyMedium)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { TypeChip(it) }
                }
            }
        }
    }
}

@Composable
private fun GroupSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    WeaknessGroup(4.0, listOf("Ice"))
    WeaknessGroup(0.5, listOf("Fire", "Poison", "Rock"))
    WeaknessGroup(0.25, emptyList())
    WeaknessGroup(0.0, listOf("Electric"))
}

@Preview(showBackground = true) @Composable private fun WeaknessLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { GroupSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun WeaknessDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { GroupSamples() } }
```

- [ ] **Step 6: Run the tests and confirm they pass.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.designsystem.*'`
Expected: PASS. That includes `pathDataMatchesViewport` for the new icons.

- [ ] **Step 7: Run the full suite and the build, then commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add app/src/main/res/drawable/ic_star.xml app/src/main/res/drawable/ic_star_fill1.xml app/src/main/res/drawable/ic_compare_arrows.xml app/src/main/res/drawable/ic_visibility_off.xml app/src/main/res/drawable/ic_flare.xml app/src/main/res/drawable/ic_radio_button_checked.xml app/src/main/res/drawable/ic_contrast.xml app/src/main/java/app/pokihelp/core/designsystem/components/StatBar.kt app/src/main/java/app/pokihelp/core/designsystem/components/WeaknessGroup.kt app/src/test/java/app/pokihelp/core/designsystem/IconsTest.kt app/src/test/java/app/pokihelp/core/designsystem/components/WeaknessGroupTest.kt
git commit -m "Add StatBar, WeaknessGroup and the detail icons

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Moves and Abilities tabs with their bottom sheets

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/dex/MoveText.kt`
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailPreviewData.kt`
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailMoves.kt`
- Test: `app/src/test/java/app/pokihelp/feature/dex/MoveTextTest.kt`

**Interfaces:**
- Consumes:
  - Task 1: `DetailUiState`, `DetailInputs`, `DetailTab`, `AbilityRow`, `AbilitySlot`, `MOVE_CATEGORIES`, `displayName`, `moveLearners`, `abilityHolders`, `abilitySlot` and `buildDetail`.
  - Task 2: `DetailActions`.
  - Task 3: `R.drawable.ic_flare`, `ic_radio_button_checked`, `ic_contrast` and `ic_visibility_off`.
  - `moveOptions(data, species): List<MoveOption>` from `app.pokihelp.feature.calc`.
  - `MoveCategoryColors` from `app.pokihelp.core.designsystem`.
  - Components: `TypeChip`, `ChipSize`, `SpriteDisc` and `EmptyState`.
- Produces:
  - In `MoveText.kt`:
    - `fun powerText(move: Move): String`
    - `fun accuracyText(move: Move): String`
    - `fun priorityText(priority: Int): String`
    - `fun targetLabel(target: String): String`
    - `fun spreadNote(target: String): String?`
    - `fun calcSupportNote(data: GameData, species: Species, move: Move): String?`
  - In `DetailPreviewData.kt` (previews only):
    - `internal val previewDetailData: GameData`
    - `internal val previewSamples: List<PokemonSample>`
    - `internal fun previewDetailState(tab: DetailTab = DetailTab.STATS, id: String = "garchomp", shiny: Boolean = false, sp: Stats = Stats.ZERO, plus: Stat? = null): DetailUiState`
  - In `DetailMoves.kt`:
    - `internal fun LazyListScope.movesTab(state: DetailUiState, actions: DetailActions, onOpen: (String) -> Unit)`
    - `@Composable internal fun AbilitiesTab(rows: List<AbilityRow>, megaNotes: List<String>, onOpen: (String) -> Unit)`
    - `@Composable internal fun MoveSheet(move: Move, data: GameData, species: Species, onDismiss: () -> Unit)`
    - `@Composable internal fun AbilitySheet(abilityId: String, data: GameData, species: Species, onDismiss: () -> Unit)`
    - `@Composable internal fun InfoCallout(text: String)`

- [ ] **Step 1: Write the failing tests.** Create `MoveTextTest.kt`:

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveTextTest {
    private val data = RealData.data
    private fun move(id: String) = data.movesById.getValue(id)
    private val garchomp = data.speciesById.getValue("garchomp")

    @Test fun numbers() {
        assertEquals("100", powerText(move("earthquake")))
        assertEquals("—", powerText(move("protect")))
        assertEquals("—", accuracyText(move("protect")))
        assertEquals("90", accuracyText(move("rockslide")))
        assertEquals("+4", priorityText(4))
        assertEquals("0", priorityText(0))
        assertEquals("-3", priorityText(-3))
    }

    @Test fun everyTargetInTheDataHasALabel() {
        assertEquals("All adjacent", targetLabel("allAdjacent"))
        assertEquals("One adjacent Pokémon", targetLabel("normal"))
        assertEquals("User", targetLabel("self"))
        assertEquals("mystery", targetLabel("mystery"))
        data.moves.map { it.target }.distinct().forEach { assertNotEquals("no label for $it", it, targetLabel(it)) }
    }

    @Test fun notes() {
        assertTrue(spreadNote("allAdjacent")!!.contains("its ally too"))
        assertTrue(spreadNote("allAdjacentFoes")!!.contains("both foes"))
        assertNull(spreadNote("normal"))
        assertEquals("The Damage Calc doesn't support this move yet.", calcSupportNote(data, garchomp, move("scaleshot")))
        assertNull(calcSupportNote(data, garchomp, move("earthquake")))
        assertNull(calcSupportNote(data, garchomp, move("protect"))) // status moves never reach the calc
    }
}
```

- [ ] **Step 2: Run it and confirm it fails.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.dex.MoveTextTest'`
Expected: compilation FAILS with "Unresolved reference: powerText".

- [ ] **Step 3: Create `MoveText.kt`.**

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.feature.calc.moveOptions

fun powerText(move: Move): String = if (move.power > 0) move.power.toString() else "—"
fun accuracyText(move: Move): String = move.accuracy?.toString() ?: "—"
fun priorityText(priority: Int): String = if (priority > 0) "+$priority" else priority.toString()

/** Showdown's target ids in plain English; unknown ids are shown as they are. */
fun targetLabel(target: String): String = when (target) {
    "normal" -> "One adjacent Pokémon"
    "adjacentFoe" -> "Adjacent foe"
    "adjacentAlly" -> "Adjacent ally"
    "adjacentAllyOrSelf" -> "User or adjacent ally"
    "any" -> "Any Pokémon"
    "allAdjacent" -> "All adjacent"
    "allAdjacentFoes" -> "All adjacent foes"
    "randomNormal" -> "Random foe"
    "self" -> "User"
    "allies" -> "User and allies"
    "allySide" -> "User's side"
    "allyTeam" -> "User's team"
    "foeSide" -> "Foes' side"
    "all" -> "Whole field"
    "scripted" -> "Varies"
    else -> target
}

/** Handoff §4: a spread move does ×0.75 in Doubles when it hits more than one target. */
fun spreadNote(target: String): String? = when (target) {
    "allAdjacent" -> "Spread move: in Doubles it hits every Pokémon next to the user, its ally too, at 75% power."
    "allAdjacentFoes" -> "Spread move: in Doubles it hits both foes at 75% power."
    else -> null
}

/** Reuses the calc's own move rules, so this sheet and the calc never disagree. */
fun calcSupportNote(data: GameData, species: Species, move: Move): String? {
    val option = moveOptions(data, species).firstOrNull { it.move.id == move.id } ?: return null
    return if (option.supported) null else "The Damage Calc doesn't support this move yet."
}
```

- [ ] **Step 4: Run it and confirm it passes.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.dex.MoveTextTest'`
Expected: PASS.

- [ ] **Step 5: Create `DetailPreviewData.kt`.** The values are copied from the bundled data, and the descriptions are empty there too.

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.PokemonSample
import app.pokihelp.core.data.sample.SampleBuild
import app.pokihelp.core.domain.Stat

// Previews only. Unit tests use the real bundled data.
private val chompMoves = listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum", "scaleshot", "dracometeor", "protect")

internal val previewDetailData = GameData(
    schemaVersion = 1, dataVersion = 0, generatedAt = "", showdownCommit = "", regulation = "Reg M-D",
    rules = Rules(50, 32, 66),
    species = listOf(
        Species(
            "garchomp", 445, "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102),
            Abilities("sandveil", null, "roughskin"), "garchomp", status = "legal", learnset = chompMoves, spriteId = "garchomp",
        ),
        Species(
            "garchompmega", 445, "Garchomp-Mega", listOf("Dragon", "Ground"), Stats(108, 170, 115, 120, 95, 92),
            Abilities("sandforce"), "garchomp", forme = "Mega", megaItem = "garchompite", status = "legal",
            learnset = chompMoves, spriteId = "garchomp-mega", battleOnly = "Garchomp",
        ),
        Species(
            "zeraoramega", 807, "Zeraora-Mega", listOf("Electric"), Stats(88, 157, 75, 147, 80, 153),
            Abilities("voltabsorb"), "zeraora", forme = "Mega", megaItem = "zeraorite", status = "upcoming",
            learnset = emptyList(), spriteId = "zeraora-mega", battleOnly = "Zeraora",
        ),
    ),
    moves = listOf(
        Move("earthquake", "Earthquake", "Ground", "Physical", 100, 100, 10, 0, "allAdjacent", ""),
        Move("dragonclaw", "Dragon Claw", "Dragon", "Physical", 80, 100, 15, 0, "normal", ""),
        Move("rockslide", "Rock Slide", "Rock", "Physical", 75, 90, 10, 0, "allAdjacentFoes", ""),
        Move("stompingtantrum", "Stomping Tantrum", "Ground", "Physical", 75, 100, 10, 0, "normal", ""),
        Move("scaleshot", "Scale Shot", "Dragon", "Physical", 25, 90, 20, 0, "normal", ""),
        Move("dracometeor", "Draco Meteor", "Dragon", "Special", 130, 90, 5, 0, "normal", ""),
        Move("protect", "Protect", "Normal", "Status", 0, null, 5, 4, "self", ""),
    ),
    abilities = listOf(
        Ability("sandveil", "Sand Veil", ""), Ability("roughskin", "Rough Skin", ""),
        Ability("sandforce", "Sand Force", ""), Ability("voltabsorb", "Volt Absorb", ""),
    ),
    items = listOf(Item("lifeorb", "Life Orb", ""), Item("garchompite", "Garchompite", ""), Item("zeraorite", "Zeraorite", "")),
    typeChart = mapOf(
        "Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0),
        "Dragon" to mapOf("Dragon" to 2.0),
        "Fairy" to mapOf("Dragon" to 2.0),
        "Fire" to mapOf("Dragon" to 0.5),
        "Poison" to mapOf("Ground" to 0.5),
        "Rock" to mapOf("Ground" to 0.5),
        "Electric" to mapOf("Ground" to 0.0, "Dragon" to 0.5, "Electric" to 0.5),
        "Grass" to mapOf("Dragon" to 0.5, "Ground" to 2.0),
        "Water" to mapOf("Dragon" to 0.5, "Ground" to 2.0),
    ),
)

internal val previewSamples = listOf(
    PokemonSample("garchomp", "Reg M-D", 18.7, 54.6, 48.8, SampleBuild("lifeorb", "roughskin", listOf("dragonclaw", "rockslide", "stompingtantrum", "protect"))),
)

internal fun previewDetailState(
    tab: DetailTab = DetailTab.STATS,
    id: String = "garchomp",
    shiny: Boolean = false,
    sp: Stats = Stats.ZERO,
    plus: Stat? = null,
): DetailUiState = buildDetail(
    DetailInputs(id, shiny = shiny, tab = tab, sp = sp, plus = plus), previewDetailData, previewSamples,
    favorites = setOf("garchomp"), calcAttackers = setOf("garchomp", "garchompmega"),
)
```

- [ ] **Step 6: Create `DetailMoves.kt`.** Open `detail-moves_*`, `detail-abilities_*`, `sheet-move_*` and `sheet-ability_*` first. Rows are 60dp (handoff MoveRow). The sheets drop the mock's Contact cell and "Lv. up / TM" column, because the data has neither (Global Constraints).

```kotlin
package app.pokihelp.feature.dex

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip

internal fun categoryIcon(category: String): Int = when (category) {
    "Physical" -> R.drawable.ic_flare
    "Special" -> R.drawable.ic_radio_button_checked
    else -> R.drawable.ic_contrast
}

internal fun categoryColor(category: String): Color = when (category) {
    "Physical" -> MoveCategoryColors.Physical
    "Special" -> MoveCategoryColors.Special
    else -> MoveCategoryColors.Status
}

/** Moves tab rows inside the detail LazyColumn. Empty learnsets (Mega Zygarde, Mega Zeraora) get an empty state. */
internal fun LazyListScope.movesTab(state: DetailUiState, actions: DetailActions, onOpen: (String) -> Unit) {
    if (state.moves.isEmpty()) {
        item {
            val upcoming = state.species.isUpcoming
            EmptyState(
                R.drawable.ic_schedule,
                if (upcoming) "Moves not announced yet" else "No moves in the data",
                if (upcoming) "${state.name}'s moves haven't been announced. They'll appear here after a data update."
                else "The game data lists no moves for ${state.name}.",
            )
        }
        return
    }
    item { MoveFilters(state, actions) }
    item { MoveHeader() }
    if (state.shownMoves.isEmpty()) item { EmptyState(R.drawable.ic_search, "No moves match", "Clear a filter to see more moves.") }
    items(state.shownMoves, key = { it.id }) { m -> MoveListRow(m) { onOpen(m.id) } }
}

@Composable
private fun MoveFilters(state: DetailUiState, actions: DetailActions) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            FilterChip(
                selected = state.inputs.moveType != null, onClick = { open = true },
                label = { Text(state.inputs.moveType ?: "All types") },
                trailingIcon = { Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp)) },
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("All types") }, onClick = { actions.onMoveType(null); open = false })
                state.moveTypes.forEach { t ->
                    DropdownMenuItem(text = { Text(t) }, onClick = { actions.onMoveType(t); open = false })
                }
            }
        }
        MOVE_CATEGORIES.forEach { c ->
            FilterChip(
                selected = c in state.inputs.categories, onClick = { actions.onMoveCategory(c) },
                label = { Text(c) },
                leadingIcon = { Icon(painterResource(categoryIcon(c)), null, Modifier.size(18.dp), tint = categoryColor(c)) },
            )
        }
    }
}

@Composable
private fun MoveHeader() {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    // 68dp = 16dp margin + 40dp category disc + 12dp gap, so MOVE lines up with the names.
    Row(Modifier.fillMaxWidth().padding(start = 68.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("MOVE", Modifier.weight(1f), style = style, color = color)
        listOf("PWR", "ACC", "PP").forEach { Text(it, Modifier.width(44.dp), style = style, color = color, textAlign = TextAlign.End) }
    }
}

@Composable
private fun MoveListRow(move: Move, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Open move details", onClick = onClick)
            .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryDisc(move.category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(move.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TypeChip(move.type, size = ChipSize.Sm)
        }
        Row {
            NumCell(powerText(move), if (move.power > 0) "power ${move.power}" else "no set power", bold = true)
            NumCell(accuracyText(move), move.accuracy?.let { "accuracy $it" } ?: "no accuracy check")
            NumCell("${move.pp}", "${move.pp} PP")
        }
    }
}

@Composable
private fun NumCell(text: String, spoken: String, bold: Boolean = false) = Text(
    text, Modifier.width(44.dp).semantics { contentDescription = spoken },
    style = NumberStyle.copy(fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
    textAlign = TextAlign.End,
)

@Composable
private fun CategoryDisc(category: String) {
    Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(categoryIcon(category)), category, Modifier.size(22.dp), tint = categoryColor(category))
    }
}

@Composable
private fun CategoryChip(category: String) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.heightIn(min = 28.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(categoryIcon(category)), null, Modifier.size(16.dp), tint = categoryColor(category))
            Text(category, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun HiddenChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            Modifier.heightIn(min = 24.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(painterResource(R.drawable.ic_visibility_off), null, Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Abilities tab: each ability opens its sheet; the hidden one is marked with icon + word. */
@Composable
internal fun AbilitiesTab(rows: List<AbilityRow>, megaNotes: List<String>, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { r ->
            Surface(
                onClick = { onOpen(r.id) }, modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(Modifier.heightIn(min = 56.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium)
                            if (r.slot == AbilitySlot.HIDDEN) HiddenChip("Hidden")
                        }
                        if (r.desc.isNotBlank()) Text(r.desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(painterResource(R.drawable.ic_chevron_right), null)
                }
            }
        }
        megaNotes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
internal fun InfoCallout(text: String) {
    Surface(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(R.drawable.ic_info), null, Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SheetKicker(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Description(desc: String) {
    // Every desc in the bundled data is empty today; never fill it in by hand.
    if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodyLarge)
    else Text("No description in the game data yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp).semantics(mergeDescendants = true) {}) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SpeciesLine(species: Species, trailing: String?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteDisc(species.spriteId, species.types.first(), 40.dp, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayName(species), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { species.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
        }
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoveSheet(move: Move, data: GameData, species: Species, onDismiss: () -> Unit) {
    val learners = remember(move.id, data) { moveLearners(data, move.id) }
    val notes = remember(move.id, species.id, data) { listOfNotNull(spreadNote(move.target), calcSupportNote(data, species, move)) }
    ModalBottomSheet(onDismissRequest = onDismiss) { MoveSheetBody(move, notes, learners) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveSheetBody(move: Move, notes: List<String>, learners: List<Species>) {
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SheetKicker("MOVE") }
        item { Text(move.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TypeChip(move.type); CategoryChip(move.category) } }
        item {
            FlowRow(
                Modifier.fillMaxWidth(), maxItemsInEachRow = 3,
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "Power" to powerText(move), "Accuracy" to accuracyText(move), "PP" to "${move.pp}",
                    "Priority" to priorityText(move.priority), "Target" to targetLabel(move.target),
                ).forEach { (k, v) -> Fact(k, v, Modifier.weight(1f)) }
            }
        }
        item { Description(move.desc) }
        items(notes) { InfoCallout(it) }
        item {
            Text(
                "Learned by · ${learners.size}", Modifier.padding(top = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(learners, key = { it.id }) { SpeciesLine(it, null) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AbilitySheet(abilityId: String, data: GameData, species: Species, onDismiss: () -> Unit) {
    val ability = data.abilitiesById[abilityId]
    val holders = remember(abilityId, data) { abilityHolders(data, abilityId) }
    val hiddenFor = if (abilitySlot(species, abilityId) == AbilitySlot.HIDDEN) displayName(species) else null
    ModalBottomSheet(onDismissRequest = onDismiss) {
        AbilitySheetBody(ability?.name ?: abilityId, ability?.desc.orEmpty(), hiddenFor, holders)
    }
}

@Composable
internal fun AbilitySheetBody(name: String, desc: String, hiddenFor: String?, holders: List<Pair<Species, AbilitySlot>>) {
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SheetKicker("ABILITY") }
        item { Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
        if (hiddenFor != null) item { HiddenChip("Hidden for $hiddenFor") }
        item { Description(desc) }
        item {
            Text(
                "Pokémon with this ability · ${holders.size}", Modifier.padding(top = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(holders, key = { it.first.id }) { (s, slot) -> SpeciesLine(s, slot.label) }
    }
}

private val previewActions = object : DetailActions {}

@Preview(showBackground = true, heightDp = 900) @Composable private fun MovesLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES), previewActions) {} } } }
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun MovesDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES), previewActions) {} } } }
@Preview(showBackground = true) @Composable private fun MovesUpcomingLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES, "zeraoramega"), previewActions) {} } } }
@Preview(showBackground = true) @Composable private fun AbilitiesLight() = PokiHelpTheme(darkTheme = false, dynamicColor = false) {
    Surface { previewDetailState(DetailTab.ABILITIES).let { AbilitiesTab(it.abilities, it.megaNotes) {} } }
}
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitiesDark() = PokiHelpTheme(darkTheme = true, dynamicColor = false) {
    Surface { previewDetailState(DetailTab.ABILITIES).let { AbilitiesTab(it.abilities, it.megaNotes) {} } }
}

private val previewEq get() = previewDetailData.movesById.getValue("earthquake")
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 800) @Composable private fun MoveSheetLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { MoveSheetBody(previewEq, listOfNotNull(spreadNote("allAdjacent")), listOf(previewChomp)) } }
@Preview(showBackground = true, heightDp = 800, backgroundColor = 0xFF1B1B1F) @Composable private fun MoveSheetDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { MoveSheetBody(previewEq, listOfNotNull(spreadNote("allAdjacent")), listOf(previewChomp)) } }
@Preview(showBackground = true, heightDp = 600) @Composable private fun AbilitySheetLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { AbilitySheetBody("Rough Skin", "", "Garchomp", listOf(previewChomp to AbilitySlot.HIDDEN)) } }
@Preview(showBackground = true, heightDp = 600, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitySheetDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { AbilitySheetBody("Rough Skin", "", "Garchomp", listOf(previewChomp to AbilitySlot.HIDDEN)) } }
```

- [ ] **Step 7: Run the full suite and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL. Open the previews in Android Studio if you can, or check them by eye in Task 5's device run. Nothing calls these composables yet, so expect unused warnings only.

- [ ] **Step 8: Commit.**

```bash
git add app/src/main/java/app/pokihelp/feature/dex/MoveText.kt app/src/main/java/app/pokihelp/feature/dex/DetailPreviewData.kt app/src/main/java/app/pokihelp/feature/dex/DetailMoves.kt app/src/test/java/app/pokihelp/feature/dex/MoveTextTest.kt
git commit -m "Add the detail Moves and Abilities tabs and their sheets

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Detail screen, hero, Stats/Usage/Counters/Matchups tabs, and the route from Home

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailText.kt`
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailTabs.kt`
- Create: `app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/home/HomeScreen.kt`. Pokémon search results open detail.
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt`. Add the `pokemon/{id}` route with no top bar, no nav bar and no Scaffold insets.
- Test: `app/src/test/java/app/pokihelp/feature/dex/DetailTextTest.kt`

**Interfaces:**
- Consumes:
  - Tasks 1–4: `DetailUiState`, `DetailTab`, `StatRow`, `UsageView`, `formLabel`, `dexNumber`, `natureMod`, `DetailActions`, `DetailViewModel`, `movesTab`, `AbilitiesTab`, `MoveSheet`, `AbilitySheet`, `previewDetailState`, `previewDetailData`, `StatBar`, `WeaknessGroup`, `ic_star`, `ic_star_fill1` and `ic_compare_arrows`.
  - `SampleRepository`, `Preferences.favoriteSpecies`, `Preferences.setFavorite` and `LocalAppContainer`.
  - Components: `SegmentedControl`, `SpSlider`, `UsageBar`, `SectionCard`, `EmptyState`, `SpriteDisc`, `TypeChip` and `formatPercent`. Also `LocalPokiTypeColors`, `TypeColor` and `NumberStyle`.
- Produces:
  - In `DetailText.kt`:
    - `fun usageHeadline(percent: Double): String`
    - `fun spHeader(row: StatRow): String`
    - `fun spCaption(spLeft: Int, maxTotal: Int, nature: Nature?): String`
    - `fun spInfo(maxPerStat: Int, maxTotal: Int): String`
  - `@Composable fun DetailScreen(data: GameData, speciesId: String, onBack: () -> Unit, onOpenInCalc: (String) -> Unit, onMessage: (String) -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun DetailContent(state: DetailUiState, data: GameData, actions: DetailActions, onBack: () -> Unit, onOpenInCalc: () -> Unit, onCompare: () -> Unit, modifier: Modifier = Modifier)`
  - `Routes.POKEMON = "pokemon/{id}"` and `Routes.pokemon(id: String): String` in `app.pokihelp.ui`.
  - `HomeScreen(..., onOpenPokemon: (String) -> Unit, modifier)` and `HomeContent(..., modifier, onOpenPokemon: (String) -> Unit = {})`.

- [ ] **Step 1: Write the failing text tests.** Create `DetailTextTest.kt`:

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTextTest {
    @Test fun usageHeadlines() {
        assertEquals("On about 1 in 5 ladder teams", usageHeadline(18.7)) // usage mock headline
        assertEquals("On about 1 in 2 ladder teams", usageHeadline(50.2))
        assertEquals("On fewer than 1 in 100 ladder teams", usageHeadline(0.4))
    }

    @Test fun spTexts() {
        assertEquals("Atk 150 → 200", spHeader(StatRow(Stat.ATK, 200, 150, 130)))
        assertEquals("34 of 66 SP left", spCaption(34, 66, null))
        assertEquals("0 of 66 SP left · Adamant nature", spCaption(0, 66, Nature.ADAMANT))
        val info = spInfo(32, 66)
        assertTrue(info.startsWith("Champions' version of EVs."))
        assertTrue("66 SP" in info && "up to 32" in info)
    }
}
```

- [ ] **Step 2: Run it and confirm it fails.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.dex.DetailTextTest'`
Expected: compilation FAILS with "Unresolved reference: usageHeadline".

- [ ] **Step 3: Create `DetailText.kt`.**

```kotlin
package app.pokihelp.feature.dex

import app.pokihelp.core.domain.Nature
import kotlin.math.roundToInt

/** 18.7 -> "On about 1 in 5 ladder teams". */
fun usageHeadline(percent: Double): String =
    if (percent < 1.0) "On fewer than 1 in 100 ladder teams" else "On about 1 in ${(100 / percent).roundToInt()} ladder teams"

/** "Atk 150 → 200": the stat at 0 SP and neutral nature, then now. */
fun spHeader(row: StatRow): String = "${row.stat.short} ${row.zeroSp} → ${row.value}"

fun spCaption(spLeft: Int, maxTotal: Int, nature: Nature?): String =
    "$spLeft of $maxTotal SP left" + (nature?.let { " · ${it.displayName} nature" } ?: "")

/** Handoff: the SP card's info button expands "Champions' version of EVs…". */
fun spInfo(maxPerStat: Int, maxTotal: Int): String =
    "Champions' version of EVs. Each Pokémon has $maxTotal SP to spend, up to $maxPerStat in one stat. " +
        "At level 50, HP = base + SP + 75, and every other stat = (base + SP + 20) × nature (+10%, neutral or −10%). " +
        "This preview isn't saved."
```

- [ ] **Step 4: Run it and confirm it passes.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.dex.DetailTextTest'`
Expected: PASS.

- [ ] **Step 5: Create `DetailTabs.kt`.** Open `detail-stats_*`, `detail-usage_*`, `detail-counters_*` and `detail-matchups_*` first.

```kotlin
package app.pokihelp.feature.dex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.R
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.UsageBar
import app.pokihelp.core.designsystem.components.WeaknessGroup
import app.pokihelp.core.designsystem.components.formatPercent
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import java.util.Locale

/** Stats tab: level-50 values with bars, base column, BST, and the SP preview card. */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, accent: Color) {
    var info by rememberSaveable { mutableStateOf(false) }
    val selected = state.stats.first { it.stat == state.inputs.spStat }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Level 50 · Champions", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("BASE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.stats.forEach { StatLine(it, accent) }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Base stat total", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${state.bst}", style = NumberStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
        SectionCard(
            "Stat Points (SP)", Modifier.padding(top = 8.dp),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ info = !info }) {
                        Icon(painterResource(R.drawable.ic_info), if (info) "Hide what SP means" else "What are Stat Points?")
                    }
                    Text(spHeader(selected), style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
            },
        ) {
            if (info) Text(spInfo(state.maxSpPerStat, state.maxSpTotal), style = MaterialTheme.typography.bodyMedium)
            StatPicker(state.inputs.spStat, actions::onSpStat)
            SpSlider("SP", state.inputs.sp[state.inputs.spStat], actions::onSp, max = state.maxSpPerStat)
            if (state.inputs.spStat == Stat.HP) {
                Text("Natures never change HP.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SegmentedControl(
                    listOf("−10%", "Neutral", "+10%"), natureMod(state.inputs.plus, state.inputs.minus, state.inputs.spStat) + 1,
                    { actions.onNatureMod(it - 1) }, Modifier.fillMaxWidth(), showCheck = false,
                )
            }
            Text(spCaption(state.spLeft, state.maxSpTotal, state.nature), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatLine(row: StatRow, accent: Color) {
    val raised = row.value > row.zeroSp
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${row.stat.short} ${row.value}, base ${row.base}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(row.stat.short, Modifier.width(36.dp), style = MaterialTheme.typography.bodyMedium)
        Text(
            "${row.value}", Modifier.width(40.dp), style = NumberStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = if (raised) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
        StatBar(row.zeroSp, row.value, Modifier.weight(1f), color = accent)
        Text("${row.base}", Modifier.width(36.dp), style = NumberStyle.copy(fontSize = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Six equal boxes as in the mock; a SegmentedControl ellipsizes "SpA" on 360dp phones. */
@Composable
private fun StatPicker(selected: Stat, onSelect: (Stat) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Stat.entries.forEach { s ->
            val on = s == selected
            Surface(
                selected = on, onClick = { onSelect(s) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
                color = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                contentColor = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(s.short, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else null)
                }
            }
        }
    }
}

/** Usage tab: handoff §5 sample for base Garchomp only; empty states everywhere else. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UsageTab(usage: UsageView?, name: String) {
    if (usage == null) {
        EmptyState(
            R.drawable.ic_insights, "No usage stats for $name yet",
            "Live ladder and tournament numbers arrive with Meta. The design's sample covers base Garchomp only.",
        )
        return
    }
    var source by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(usageHeadline(usage.ladderUsage), style = MaterialTheme.typography.titleMedium)
                Text("When brought, it wins ${formatPercent(usage.winRate)} of its games.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        SampleNote()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(usage.regulation.uppercase(Locale.ROOT), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.width(232.dp), showCheck = false)
        }
        if (source == 1) {
            EmptyState(R.drawable.ic_trophy, "No tournament numbers yet", "Tournament usage for $name arrives with Meta.")
        } else {
            UsageBar("Usage", usage.ladderUsage)
            UsageBar("Brought to battle when on a team", usage.brought)
            UsageBar("Win rate when brought", usage.winRate)
            SectionCard(null) {
                Text("MOST COMMON BUILD", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text("${usage.item} · ${usage.ability}", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    usage.moves.forEach { BuildMove(it) }
                }
                Text("The common SP spread isn't in the sample data.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SectionCard("Usage trend") {
            EmptyState(R.drawable.ic_insights, "Not enough data yet", "The trend line appears once there are a few weeks of live numbers.")
        }
        SectionCard("Common teammates") {
            EmptyState(R.drawable.ic_groups, "Teammates arrive with Meta", "Live team data will show who $name is paired with.")
        }
    }
}

@Composable
private fun SampleNote() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(painterResource(R.drawable.ic_info), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Sample numbers from the design handoff, not live data.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BuildMove(move: Move) {
    val dot = LocalPokiTypeColors.current[move.type].chip // decorative; the name carries the meaning
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(
            Modifier.heightIn(min = 32.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(move.name, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** No counter data exists for any species (handoff §5 gives none), so this is always an empty state. */
@Composable
internal fun CountersTab(name: String, onSeeMatchups: () -> Unit) {
    EmptyState(
        R.drawable.ic_shield, "Counters arrive with Meta data",
        "PokiHelp will rank the Pokémon that beat $name once live usage data is in. Until then, Matchups shows its type weaknesses.",
        action = { OutlinedButton(onClick = onSeeMatchups, modifier = Modifier.heightIn(min = 48.dp)) { Text("See matchups") } },
    )
}

/** Spec 6.2: type-only matchups, with a note that abilities aren't applied. */
@Composable
internal fun MatchupsTab(groups: List<Pair<Double, List<String>>>, name: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Damage taken by $name", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        groups.forEach { (m, types) -> WeaknessGroup(m, types) }
        val neutral = ALL_TYPES.size - groups.sumOf { it.second.size }
        Text(
            "Neutral (×1) from the other $neutral types. Types only: abilities such as Levitate aren't applied.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
```

- [ ] **Step 6: Create `DetailScreen.kt`.** The hero follows the v2 mocks: a type tint with 0/0/28/28 corners, the back, favourite, compare and calc actions, a 120dp disc, the number, the name, the type chips, the status badge and the two segmented controls (selected = type accent).

```kotlin
package app.pokihelp.feature.dex

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.TypeColor
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.domain.Stat
import app.pokihelp.ui.LocalAppContainer

/** Builds the view model for [speciesId]. An unknown id (for example after a data update) shows a not-found state. */
@Composable
fun DetailScreen(
    data: GameData,
    speciesId: String,
    onBack: () -> Unit,
    onOpenInCalc: (String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (speciesId !in data.speciesById) {
        Column(modifier.fillMaxSize().statusBarsPadding()) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
            EmptyState(R.drawable.ic_search, "Pokémon not found", "It isn't in the current game data.")
        }
        return
    }
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val vm: DetailViewModel = viewModel(
        key = "detail-$speciesId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val samples = runCatching {
                    SampleRepository { f -> context.assets.open("sample/$f").bufferedReader().use { it.readText() } }.pokemon()
                }.getOrDefault(emptyList())
                DetailViewModel(data, speciesId, samples, container.preferences.favoriteSpecies, container.preferences::setFavorite)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    DetailContent(
        state, data, vm, onBack,
        onOpenInCalc = {
            if (state.canOpenInCalc) onOpenInCalc(state.species.id)
            else onMessage("${state.name} can't be used in the Damage Calc yet.")
        },
        onCompare = { onMessage("Compare arrives with the Dex") },
        modifier = modifier,
    )
}

@Composable
fun DetailContent(
    state: DetailUiState,
    data: GameData,
    actions: DetailActions,
    onBack: () -> Unit,
    onOpenInCalc: () -> Unit,
    onCompare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var moveSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var abilitySheet by rememberSaveable { mutableStateOf<String?>(null) }
    val accent = LocalPokiTypeColors.current[state.species.types.first()].accent
    // Opaque, so Home doesn't show through during the push and the predictive-back preview.
    LazyColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        item { Hero(state, actions, onBack, onOpenInCalc, onCompare) }
        item { DetailTabRow(state.inputs.tab, actions::onTab) }
        when (state.inputs.tab) {
            DetailTab.STATS -> item { StatsTab(state, actions, accent) }
            DetailTab.USAGE -> item { UsageTab(state.usage, state.name) }
            DetailTab.COUNTERS -> item { CountersTab(state.name) { actions.onTab(DetailTab.MATCHUPS) } }
            DetailTab.MATCHUPS -> item { MatchupsTab(state.matchups, state.name) }
            DetailTab.MOVES -> movesTab(state, actions) { moveSheet = it }
            DetailTab.ABILITIES -> item { AbilitiesTab(state.abilities, state.megaNotes) { abilitySheet = it } }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
    }
    moveSheet?.let { id -> data.movesById[id]?.let { MoveSheet(it, data, state.species) { moveSheet = null } } }
    abilitySheet?.let { id -> AbilitySheet(id, data, state.species) { abilitySheet = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTabRow(selected: DetailTab, onSelect: (DetailTab) -> Unit) {
    PrimaryScrollableTabRow(selectedTabIndex = selected.ordinal, edgePadding = 8.dp) {
        DetailTab.entries.forEach { t ->
            Tab(selected = t == selected, onClick = { onSelect(t) }, text = { Text(t.label, maxLines = 1) })
        }
    }
}

@Composable
private fun Hero(state: DetailUiState, actions: DetailActions, onBack: () -> Unit, onOpenInCalc: () -> Unit, onCompare: () -> Unit) {
    val s = state.species
    val c = LocalPokiTypeColors.current[s.types.first()]
    Column(
        Modifier.fillMaxWidth()
            .background(c.tint, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .statusBarsPadding()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = c.onTint) }
            Spacer(Modifier.weight(1f))
            IconButton(actions::onFavorite) {
                Icon(
                    painterResource(if (state.favorite) R.drawable.ic_star_fill1 else R.drawable.ic_star),
                    if (state.favorite) "Remove from favorites" else "Add to favorites", tint = c.onTint,
                )
            }
            IconButton(onCompare) { Icon(painterResource(R.drawable.ic_compare_arrows), "Compare", tint = c.onTint) }
            // Stays tappable when the calc can't take this Pokémon, so the snackbar can say why.
            IconButton(onOpenInCalc) {
                Icon(
                    painterResource(R.drawable.ic_calculate), "Open in Damage Calc",
                    tint = c.onTint.copy(alpha = if (state.canOpenInCalc) 1f else 0.38f),
                )
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box {
                SpriteDisc(
                    s.spriteId, s.types.first(), 120.dp,
                    shiny = state.inputs.shiny,
                    contentDescription = if (state.inputs.shiny) "${state.name}, shiny" else state.name,
                )
                if (state.inputs.shiny) Icon(painterResource(R.drawable.ic_auto_awesome), null, Modifier.align(Alignment.TopEnd).size(24.dp), tint = c.accent)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(dexNumber(s.num), style = NumberStyle.copy(fontSize = 14.sp), color = c.onTint)
                Text(state.name, style = MaterialTheme.typography.headlineMedium, color = c.onTint, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { s.types.forEach { TypeChip(it) } }
                StatusBadge(s.isUpcoming)
            }
        }
        if (state.group.size <= 2) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShinyControl(state, actions, c, Modifier.weight(1f))
                if (state.group.size == 2) FormControl(state, actions, c, Modifier.weight(1f))
            }
        } else { // three or four forms (Charizard, Tatsugiri) need the full width
            ShinyControl(state, actions, c, Modifier.padding(horizontal = 16.dp).fillMaxWidth())
            FormControl(state, actions, c, Modifier.padding(horizontal = 16.dp).fillMaxWidth())
        }
    }
}

@Composable
private fun ShinyControl(state: DetailUiState, actions: DetailActions, c: TypeColor, modifier: Modifier) = SegmentedControl(
    listOf("Normal", "Shiny"), if (state.inputs.shiny) 1 else 0, { actions.onShiny(it == 1) }, modifier,
    selectedContainerColor = c.accent, selectedContentColor = c.tint, showCheck = false,
)

@Composable
private fun FormControl(state: DetailUiState, actions: DetailActions, c: TypeColor, modifier: Modifier) = SegmentedControl(
    state.group.map(::formLabel), state.group.indexOf(state.species), { actions.onForm(state.group[it].id) }, modifier,
    selectedContainerColor = c.accent, selectedContentColor = c.tint, showCheck = false,
)

@Composable
private fun StatusBadge(upcoming: Boolean) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(
            Modifier.heightIn(min = 28.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(if (upcoming) R.drawable.ic_schedule else R.drawable.ic_check), null, Modifier.size(16.dp))
            Text(if (upcoming) "Upcoming" else "Champions legal", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PreviewDetail(dark: Boolean, state: DetailUiState) = PokiHelpTheme(darkTheme = dark, dynamicColor = false) {
    Surface { DetailContent(state, previewDetailData, object : DetailActions {}, {}, {}, {}) }
}

private val atk32 = Stats(0, 32, 0, 0, 0, 0)

@Preview(showBackground = true, heightDp = 1300) @Composable private fun StatsLight() =
    PreviewDetail(false, previewDetailState(DetailTab.STATS, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1300, backgroundColor = 0xFF1B1B1F) @Composable private fun StatsDark() =
    PreviewDetail(true, previewDetailState(DetailTab.STATS, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1600) @Composable private fun UsageLight() = PreviewDetail(false, previewDetailState(DetailTab.USAGE))
@Preview(showBackground = true, heightDp = 1600, backgroundColor = 0xFF1B1B1F) @Composable private fun UsageDark() = PreviewDetail(true, previewDetailState(DetailTab.USAGE))
@Preview(showBackground = true, heightDp = 900) @Composable private fun CountersLight() = PreviewDetail(false, previewDetailState(DetailTab.COUNTERS))
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun CountersDark() = PreviewDetail(true, previewDetailState(DetailTab.COUNTERS))
@Preview(showBackground = true, heightDp = 1200) @Composable private fun MatchupsLight() = PreviewDetail(false, previewDetailState(DetailTab.MATCHUPS))
@Preview(showBackground = true, heightDp = 1200, backgroundColor = 0xFF1B1B1F) @Composable private fun MatchupsDark() = PreviewDetail(true, previewDetailState(DetailTab.MATCHUPS))
@Preview(showBackground = true, heightDp = 1300) @Composable private fun MegaShinyLight() =
    PreviewDetail(false, previewDetailState(DetailTab.STATS, "garchompmega", shiny = true, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1300, backgroundColor = 0xFF1B1B1F) @Composable private fun MegaShinyDark() =
    PreviewDetail(true, previewDetailState(DetailTab.STATS, "garchompmega", shiny = true, sp = atk32, plus = Stat.ATK))
```

- [ ] **Step 7: Make Pokémon search results open detail.** In `HomeScreen.kt`:
  1. Add `onOpenPokemon: (String) -> Unit,` to `HomeScreen`'s parameters, after `onMessage`. In `HomeScreen`'s call to `HomeContent`, add `onOpenPokemon = onOpenPokemon,` as the last argument (after `modifier,`).
  2. Add `onOpenPokemon: (String) -> Unit = {},` to `HomeContent`'s parameters, after `modifier: Modifier = Modifier,`. The previews don't change.
  3. In `HomeContent`, replace `searchGroups(r, h) { onMessage("Details arrive with the Dex") }` with `searchGroups(r, h, onOpenPokemon) { onMessage("Details arrive with the Dex") }`.
  4. Change the `searchGroups` signature to `private fun androidx.compose.foundation.lazy.LazyListScope.searchGroups(r: SearchResults, h: Modifier, onOpenPokemon: (String) -> Unit, onTap: () -> Unit)`. In its Pokémon block, replace `ResultRow(onTap) {` with `ResultRow({ onOpenPokemon(s.id) }) {`. Moves, abilities and items keep `onTap`.

- [ ] **Step 8: Add the route to `PokiHelpAppUi.kt`.**
  1. Add these imports:

     ```kotlin
     import androidx.compose.foundation.layout.WindowInsets
     import androidx.compose.material3.ScaffoldDefaults
     import androidx.lifecycle.compose.dropUnlessResumed
     import androidx.navigation.NavType
     import androidx.navigation.navArgument
     import app.pokihelp.feature.dex.DetailScreen
     ```

  2. In `object Routes`, after `const val REGULATION = "regulation"`, add:

     ```kotlin
         const val POKEMON = "pokemon/{id}"
         fun pokemon(id: String) = "pokemon/$id"
     ```

  3. The detail hero has its own back button. In `topBar`, replace `) else SubTopBar(if (route == Routes.SETTINGS) "Settings" else "Regulation") { nav.popBackStack() }` with:

     ```kotlin
                         ) else if (route != Routes.POKEMON) SubTopBar(if (route == Routes.SETTINGS) "Settings" else "Regulation") { nav.popBackStack() }
     ```

     The nav bar already hides, because `tab` is null on this route.
  4. In the `Scaffold(...)` arguments, after `snackbarHost = { SnackbarHost(snackbar) },`, add:

     ```kotlin
                     // The detail hero runs under the status bar and pads itself.
                     contentWindowInsets = if (route == Routes.POKEMON) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
     ```

  5. In the `composable(Routes.HOME)` block's `HomeScreen(...)` call, add after the `onMessage = ...` argument:

     ```kotlin
                                     onOpenPokemon = { id -> nav.navigate(Routes.pokemon(id)) },
     ```

  6. After the `composable(Routes.REGULATION) { ... }` line, add the detail destination. "Open in calc" only switches tabs here; Task 6 adds the attacker preset.

     ```kotlin
                         composable(Routes.POKEMON, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                             val id = entry.arguments?.getString("id").orEmpty()
                             data?.let {
                                 DetailScreen(
                                     it, id,
                                     onBack = dropUnlessResumed { nav.popBackStack() }, // a double tap must not pop Home too
                                     onOpenInCalc = { goTop(Routes.CALC) },
                                     onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                 )
                             } ?: LoadingSkeleton()
                         }
     ```

- [ ] **Step 9: Run the full suite and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL. `HomeViewModelTest` is unchanged and still passes.

- [ ] **Step 10: Check it on `cma_16` (debug).**
  - Start the emulator if it isn't running: `$ANDROID_HOME/emulator/emulator -avd cma_16 &`, then `adb wait-for-device`.
  - Install and launch: `adb install -r app/build/outputs/apk/debug/app-debug.apk && adb shell am start -n app.pokihelp/.MainActivity`.
  - Use the Part 2b `tap_text` helper in Git Bash. It taps the last node whose text matches:

    ```bash
    ADB=adb
    tap_text() {
      $ADB shell uiautomator dump /sdcard/ui.xml > /dev/null
      $ADB shell cat /sdcard/ui.xml | grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | tail -1 \
        | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' \
        | { read a b c d; $ADB shell input tap $(( (a + c) / 2 )) $(( (b + d) / 2 )); }
    }
    ```

  - Tap the search field (`tap_text "Search Pokémon, moves, abilities, items"`), run `adb shell input text garch`, wait a second, then `tap_text Garchomp`. Confirm each of these:
    1. There is no top bar and no nav bar. The hero tint runs under the status bar, and the screen reads "#0445", "Garchomp", Dragon and Ground chips and "Champions legal".
    2. Stats shows 183/150/115/100/105/122, base 108/130/95/80/85/102, and "Base stat total 600".
    3. Tap "Atk", drag the slider to the end (`adb shell input swipe <left> <y> <right> <y> 300` across the slider), and tap "+10%". Atk reads 200 in tertiary, the header reads "Atk 150 → 200", and the caption reads "34 of 66 SP left".
    4. Tap "Mega". The title reads "Mega Garchomp", Atk reads 244 and the BST reads 700. Tap "Shiny". The sprite changes and the sparkle shows.
    5. Usage on Mega Garchomp shows "No usage stats for Mega Garchomp yet". Tap "Base": the sample shows 18.7%, 54.6%, 48.8%, "Life Orb · Rough Skin" and the sample note.
    6. Counters shows the empty state. "See matchups" opens Matchups, which shows Ice ×4, Dragon and Fairy ×2, Fire, Poison and Rock ×½, "None" under ×¼, Electric ×0, and "Neutral (×1) from the other 11 types."
    7. Moves: filters work. Earthquake opens a sheet with "All adjacent", the spread note and a "Learned by" list. Scale Shot's sheet shows "The Damage Calc doesn't support this move yet."
    8. Abilities: Rough Skin is marked "Hidden", and the two Mega notes show. Tapping Rough Skin opens its sheet with "Hidden for Garchomp" and Sharpedo listed as "Ability 1".
    9. The star toggles. Compare shows "Compare arrives with the Dex". The back arrow returns to Home with the search still there.
  - Take light and dark screenshots of the Stats tab with `adb exec-out screencap -p > <scratchpad>/detail-t5-light.png`, switching with `adb shell cmd uimode night yes|no`. List the paths in the report.

- [ ] **Step 11: Commit.**

```bash
git add app/src/main/java/app/pokihelp/feature/dex/DetailText.kt app/src/main/java/app/pokihelp/feature/dex/DetailTabs.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt app/src/main/java/app/pokihelp/feature/home/HomeScreen.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/feature/dex/DetailTextTest.kt
git commit -m "Add the Pokémon detail screen and open it from Home search

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Shared-element transition, predictive back and the calc preset

**Files:**
- Create: `app/src/main/java/app/pokihelp/ui/SharedElements.kt`
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt`. Wrap the `NavHost` in `SharedTransitionLayout`, add the detail transitions, and send calc requests.
- Modify: `app/src/main/java/app/pokihelp/feature/home/HomeScreen.kt`. Add shared keys on the result disc and name.
- Modify: `app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt`. Add shared keys on the hero disc and title.
- Modify: `app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt`. Add the `attackerRequests` parameter.
- Modify: `app/src/main/AndroidManifest.xml`. Add `android:enableOnBackInvokedCallback="true"` on `<application>`.
- Test: `app/src/test/java/app/pokihelp/feature/calc/CalcViewModelTest.kt` (append one test)

**Interfaces:**
- Consumes:
  - Task 5: `DetailScreen`, `Routes.POKEMON` and `Routes.pokemon(id)`.
  - `DetailInputs.openedId` (Task 1).
  - `CalcViewModel.onSpecies(CalcSide.ATTACKER, id)` and `Motion.spriteSpring()` / `Motion.standard` / `Motion.standardMs`.
- Produces:
  - In `app.pokihelp.ui`:
    - `val LocalSharedTransitionScope: ProvidableCompositionLocal<SharedTransitionScope?>`
    - `val LocalNavAnimatedScope: ProvidableCompositionLocal<AnimatedVisibilityScope?>`
    - `@Composable fun Modifier.sharedPokemon(key: String, text: Boolean = false): Modifier`
  - `CalcScreen(data: GameData, attackerRequests: Flow<String>, onMessage: (String) -> Unit, modifier: Modifier = Modifier)`.
  - Shared keys: `"sprite-<id>"` and `"name-<id>"`, where `<id>` is the species id the user tapped.

- [ ] **Step 1: Write the calc preset test.** Append inside `class CalcViewModelTest`. It pins the contract "Open in calc" relies on.

```kotlin
    @Test fun detailPresetsTheAttacker() = runTest(dispatcher) {
        val vm = vm()
        vm.onSpecies(CalcSide.ATTACKER, "garchompmega")
        assertEquals("garchompmega", vm.state.value.inputs.attacker.speciesId)
        assertEquals("garchompite", vm.state.value.inputs.attacker.item)
        vm.onSpecies(CalcSide.ATTACKER, "zeraoramega") // upcoming: detail dims its calc button for this reason
        assertEquals("garchompmega", vm.state.value.inputs.attacker.speciesId)
    }
```

- [ ] **Step 2: Run it.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.feature.calc.CalcViewModelTest'`
Expected: PASS. The calc already behaves this way; the test guards it for detail. If it fails, stop and report. Do not change the calc's roster rules here.

- [ ] **Step 3: Create `SharedElements.kt`.** Compose 1.13.1 ships `ExperimentalSharedTransitionApi`, `SharedTransitionLayout`, `BoundsTransform` and `ResizeMode.scaleToBounds()`. If the compiler says the opt-in marker is unknown, delete the `@OptIn` lines.

```kotlin
package app.pokihelp.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Motion

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The current NavHost destination's AnimatedContentScope. */
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Handoff §2: the list sprite disc morphs into the detail hero disc, and the name into the title.
 * Both ends pass the same [key]. Outside a NavHost destination (previews, sheets) it does nothing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPokemon(key: String, text: Boolean = false): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val anim = LocalNavAnimatedScope.current ?: return this
    return with(shared) {
        val state = rememberSharedContentState(key)
        if (text) {
            this@sharedPokemon.sharedBounds(state, anim, resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds())
        } else {
            this@sharedPokemon.sharedElement(state, anim, boundsTransform = BoundsTransform { _, _ -> Motion.spriteSpring() })
        }
    }
}
```

- [ ] **Step 4: Tag both ends.**
  - In `HomeScreen.kt`, add `import app.pokihelp.ui.sharedPokemon`. In `searchGroups`' Pokémon row, replace the two lines

    ```kotlin
                    SpriteDisc(s.spriteId, s.types.first(), 40.dp, contentDescription = null)
                    Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    ```

    with

    ```kotlin
                    SpriteDisc(s.spriteId, s.types.first(), 40.dp, Modifier.sharedPokemon("sprite-${s.id}"), contentDescription = null)
                    Text(s.name, Modifier.weight(1f).sharedPokemon("name-${s.id}", text = true), style = MaterialTheme.typography.bodyLarge)
    ```

  - In `DetailScreen.kt`, add `import app.pokihelp.ui.sharedPokemon`. In `Hero`, replace the `SpriteDisc(...)` call and the name `Text(...)` with these. `openedId` keeps the key on the tapped species when the user switches to Mega:

    ```kotlin
                SpriteDisc(
                    s.spriteId, s.types.first(), 120.dp, Modifier.sharedPokemon("sprite-${state.inputs.openedId}"),
                    shiny = state.inputs.shiny,
                    contentDescription = if (state.inputs.shiny) "${state.name}, shiny" else state.name,
                )
    ```

    ```kotlin
                Text(
                    state.name, Modifier.sharedPokemon("name-${state.inputs.openedId}", text = true),
                    style = MaterialTheme.typography.headlineMedium, color = c.onTint, maxLines = 2,
                )
    ```

- [ ] **Step 5: Let the calc take a preset attacker.** In `CalcScreen.kt`, change the signature to

```kotlin
fun CalcScreen(data: GameData, attackerRequests: Flow<String>, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
```

and add this line right after `val state by vm.state.collectAsStateWithLifecycle()`:

```kotlin
    // "Open in calc" from the detail screen; the calc's own roster rules still apply.
    LaunchedEffect(vm, attackerRequests) { attackerRequests.collect { vm.onSpecies(CalcSide.ATTACKER, it) } }
```

Add `import androidx.compose.runtime.LaunchedEffect` and `import kotlinx.coroutines.flow.Flow` if they are missing.

- [ ] **Step 6: Wire the shell in `PokiHelpAppUi.kt`.**
  1. Add these imports:

     ```kotlin
     import androidx.compose.animation.ExperimentalSharedTransitionApi
     import androidx.compose.animation.SharedTransitionLayout
     import androidx.compose.animation.core.tween
     import androidx.compose.animation.fadeIn
     import androidx.compose.animation.fadeOut
     import androidx.compose.animation.scaleOut
     import app.pokihelp.core.designsystem.Motion
     ```

  2. Add `@OptIn(ExperimentalSharedTransitionApi::class)` above `@Composable fun PokiHelpAppUi`.
  3. Next to `val searchRequests = ...`, add:

     ```kotlin
         // Detail's "Open in calc" hands the species to the Calc tab, which may not be composed yet.
         val calcRequests = remember { Channel<String>(Channel.CONFLATED) }
     ```

  4. Replace the whole Scaffold content lambda, from `) { pad ->` down to its closing `}` (the one right before the `Scaffold`'s own closing `}`), with this block. The Dex, Teams, Meta, Settings and Regulation destinations are unchanged.

     ```kotlin
                 ) { pad ->
                     SharedTransitionLayout(Modifier.padding(pad)) {
                         CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                             NavHost(
                                 nav, startDestination = Routes.HOME,
                                 enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
                             ) {
                                 composable(Routes.HOME) {
                                     CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                         data?.let {
                                             HomeScreen(
                                                 it, remember(searchRequests) { searchRequests.receiveAsFlow() },
                                                 onOpenRegulation = { nav.navigate(Routes.REGULATION) { launchSingleTop = true } },
                                                 onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                                 onOpenPokemon = { id -> nav.navigate(Routes.pokemon(id)) },
                                             )
                                         } ?: LoadingSkeleton()
                                     }
                                 }
                                 composable(Routes.DEX) { ComingSoonScreen(R.drawable.ic_catalog, "Dex arrives soon", "Browse every legal Pokémon, moves and abilities.") }
                                 composable(Routes.CALC) {
                                     data?.let {
                                         CalcScreen(
                                             it, remember(calcRequests) { calcRequests.receiveAsFlow() },
                                             onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                         )
                                     } ?: LoadingSkeleton()
                                 }
                                 composable(Routes.TEAMS) { ComingSoonScreen(R.drawable.ic_groups, "Teams arrive soon", "Build a team and see its weak spots.") }
                                 composable(Routes.META) { ComingSoonScreen(R.drawable.ic_insights, "Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.") }
                                 composable(Routes.SETTINGS) { SettingsScreen(settingsVm, data) }
                                 composable(Routes.REGULATION) { data?.let { RegulationScreen(it.regulation, it.rules) } ?: LoadingSkeleton() }
                                 composable(
                                     Routes.POKEMON,
                                     arguments = listOf(navArgument("id") { type = NavType.StringType }),
                                     enterTransition = { fadeIn(tween(Motion.standardMs, easing = Motion.standard)) },
                                     // Navigation seeks this with the back gesture, so it is also the predictive-back preview.
                                     popExitTransition = {
                                         fadeOut(tween(Motion.standardMs, easing = Motion.standard)) +
                                             scaleOut(tween(Motion.standardMs, easing = Motion.standard), targetScale = 0.9f)
                                     },
                                 ) { entry ->
                                     CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                         val id = entry.arguments?.getString("id").orEmpty()
                                         data?.let {
                                             DetailScreen(
                                                 it, id,
                                                 onBack = dropUnlessResumed { nav.popBackStack() }, // a double tap must not pop Home too
                                                 onOpenInCalc = { sid -> calcRequests.trySend(sid); goTop(Routes.CALC) },
                                                 onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                             )
                                         } ?: LoadingSkeleton()
                                     }
                                 }
                             }
                         }
                     }
                 }
     ```

- [ ] **Step 7: Opt in to predictive back below Android 16.** In `AndroidManifest.xml`, add `android:enableOnBackInvokedCallback="true"` to the `<application>` element. The app targets API 37, where predictive back is already on. This attribute turns it on for Android 13–15 too.

- [ ] **Step 8: Run the full suite and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 9: Check it on `cma_16` (debug).** Install as in Task 5 Step 10.
  1. **Shared transition.** Slow animations down 10× with `adb shell settings put global animator_duration_scale 10`. Search "garch" and tap Garchomp. About one second in, take `adb exec-out screencap -p > <scratchpad>/shared-mid.png`. The disc should be partway between the 40dp result disc and the 120dp hero disc. Restore the speed with `adb shell settings put global animator_duration_scale 1`.
  2. **Predictive back.** Start a slow edge swipe: `adb shell input swipe 2 1200 500 1200 1500`. While it runs, screenshot to `<scratchpad>/predictive-back.png`. Home should show behind a shrinking, fading detail screen. After release you land on Home with the search intact. The system back key works too.
  3. **Open in calc.** Open Garchomp, switch to Mega and tap the calc icon. The Calc tab opens with "Garchomp-Mega" as the attacker and "Garchompite" as its item. Back from Calc goes to Home, as the Calc tab always does.
  4. **Dimmed calc.** Search "zeraora" and open Zeraora-Mega. It shows "Upcoming", has no Base/Mega control, the Moves tab shows "Moves not announced yet", and the dimmed calc icon shows "Mega Zeraora can't be used in the Damage Calc yet."
  5. **Favourite persistence.** Star Garchomp, run `adb shell am force-stop app.pokihelp`, relaunch, and open Garchomp again. The star is still filled. Open Mega Garchomp from search: it is filled too (base-form key). Unstar it to leave the device clean.

- [ ] **Step 10: Commit.**

```bash
git add app/src/main/java/app/pokihelp/ui/SharedElements.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/main/java/app/pokihelp/feature/home/HomeScreen.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt app/src/main/AndroidManifest.xml app/src/test/java/app/pokihelp/feature/calc/CalcViewModelTest.kt
git commit -m "Morph search results into the detail hero, add predictive back and open in calc

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Device check on `cma_16` against the mocks

**Files:**
- No planned file changes. If the check finds a defect, fix it in the file that owns it, add a unit test when the fix is logic (not layout), and commit it.

**Interfaces:**
- Consumes: the finished detail screen from Tasks 1–6, and the 18 mocks in `design/02-pokemon-detail/`.
- Produces: screenshots in the scratchpad and a written comparison in the report. No tag, no push.

- [ ] **Step 1: Fresh build and install.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`. Then:

```bash
adb uninstall app.pokihelp
adb install app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.pokihelp/.MainActivity
```

- [ ] **Step 2: Acceptance values.** Open Garchomp from Home search (Task 5 Step 10's helper) without touching anything else. The screen must show:
  - "#0445", "Garchomp", Dragon and Ground chips, and "Champions legal" with a check icon;
  - Normal and Base selected in the type accent;
  - Stats 183/150/115/100/105/122, base 108/130/95/80/85/102, and "Base stat total 600";
  - the SP card header "Atk 150 → 150" and "66 of 66 SP left".

  If any value differs, stop and report. Do not edit the numbers to match.

- [ ] **Step 3: Screenshots to compare.** Take each in light (`adb shell cmd uimode night no`) and dark (`... yes`). Save them to the scratchpad as `detail-<name>-<light|dark>.png`.
  1. `stats`: Atk at 32 SP and +10%. Compare it with `detail-stats_*.png`.
  2. `usage`: Garchomp's Usage tab. Compare it with `detail-usage_*.png`.
  3. `counters`: compare it with `detail-counters_*.png`.
  4. `matchups`: compare it with `detail-matchups_*.png`.
  5. `moves`: compare it with `detail-moves_*.png`.
  6. `abilities`: compare it with `detail-abilities_*.png`.
  7. `mega-shiny`: Mega and Shiny selected, Atk 32 SP and +10%. Compare it with `detail-mega-shiny_*.png`. It must read "Atk 190 → 244" and BST 700.
  8. `sheet-move`: the Earthquake sheet. Compare it with `sheet-move_*.png`.
  9. `sheet-ability`: the Rough Skin sheet. Compare it with `sheet-ability_*.png`.
  10. `upcoming`: Zeraora-Mega's Moves tab.

- [ ] **Step 4: Compare against the mocks and list the differences.** Open each mock next to its screenshot. Report every visible difference with a reason: fixed, intended, or left for later. Expected, intended differences:
  - **Tier.** There is no "· B tier in M-D". The data has no tier.
  - **Usage.** There is no "Also seen: …" line and no "Common spread". They aren't in handoff §5. The sample note is extra. The trend chart and teammates are empty states, and Tournament is an empty state.
  - **Counters.** The tab is an empty state instead of the mock's ranked list. No counter data exists.
  - **Descriptions.** The abilities list has no description lines, and the sheets show "No description in the game data yet." The bundled data's `desc` fields are empty.
  - **Move sheet.** There is no Contact cell and no "Lv. up / TM" column. "Show all" is replaced by the full list.
  - **v1 headers.** The Moves, Abilities, Matchups and Mega/Shiny screenshots use the v2 header (star, compare, calc; 6 tabs) instead of the v1 header (+, ⋮; 4 tabs), per `design/README.md`.
  - **Sprites.** Real sprites replace the mock's placeholder discs. Missing Showdown sprites (Mega Garchomp Z, Mega Zeraora) show the silhouette.
  - **Move order.** STAB first, then strongest. The mock's order is hand-picked.
  - **Default state.** The screen opens at 0 SP and neutral. The stats mock shows a modified state.

  Fix anything else that is clearly off (spacing, color role, type size, corner radius) in this task. Then re-screenshot.

- [ ] **Step 5: Behaviour sweep on the device.** Repeat Task 6 Step 9 items 1–5 quickly, plus these:
  - Rotate the device (`adb shell settings put system user_rotation 1`, then `0`). The tab, SP values and the open sheet survive, because the ViewModel survives configuration changes and the sheets use `rememberSaveable`.
  - Watch the top bar while opening and closing detail. The shell's top bar hides and shows at the start of each transition, so Home may shift by the bar's height while the detail screen fades. Report how noticeable it is. Moving the top bar into the tab screens is a follow-up, not part of this plan.
  - TalkBack spot check. Run `adb shell uiautomator dump` and confirm these nodes carry content descriptions:
    - "Back", "Add to favorites" or "Remove from favorites", "Compare", and "Open in Damage Calc";
    - the stat line "HP 183, base 108";
    - a move row's "power 100".

- [ ] **Step 6: Crash check.** Run `adb logcat -d | grep -i "FATAL\|AndroidRuntime"`. It must print nothing from `app.pokihelp`.

- [ ] **Step 7: Run the full suite and the build. Commit only if Step 4 or 5 changed files.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`

```bash
git add <the files you changed>
git commit -m "Polish the Pokémon detail screen after the device check

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

Do not tag and do not push. In the report, list all screenshot paths and the difference list from Step 4. The version stays 0.3.0. The controller shows the user the detail screen and asks before any release.

---

## Self-review notes (plan author)

- **Handoff §3 item 2 coverage:**
  - Type-tinted hero with 0/0/28/28 corners, back, favourite, compare and open-in-calc actions, 120dp disc, number, name, type chips, "Champions legal"/"Upcoming" badge, and the Normal/Shiny and Base/Mega controls (selected = type accent): Task 5. Tier: not shown (no data).
  - Scrollable tabs (Stats, Usage, Counters, Matchups, Moves, Abilities): Task 5 (`PrimaryScrollableTabRow`).
  - Stats: level-50 values with StatBar, the base column and BST (Tasks 3 and 5). The SP card has the info expand "Champions' version of EVs…", the stat picker, SpSlider 0–32 and the −10% / Neutral / +10% picker (Task 5). Budget rules come from `withSp` (Task 2).
  - Usage: a plain-English answer, the Ladder/Tournament toggle, % bars, the most common build, the spread, the trend chart and teammates. Sample-backed for base Garchomp only; the spread, trend, teammates and Tournament are empty states (Task 5).
  - Counters: an empty state for every species (Task 5).
  - Matchups: WeaknessGroups from the real chart, all five groups, plus the neutral count and the ability note (Tasks 1, 3 and 5).
  - Moves: type and category filters, and a ModalBottomSheet for move detail (Task 4). "Moves not announced yet" for `zygardemega` and `zeraoramega` (Tasks 2 and 4).
  - Abilities: hidden marked (icon + word), the ability sheet, and the Mega notes (Tasks 1 and 4).
- **Handoff §2:** pushed over the shell with no top bar and no nav bar (Task 5). Predictive back via the detail route's `popExitTransition` plus the manifest flag, and the SharedTransitionLayout disc and name morph (Task 6).
- **Handoff §4:** stat formula. The `Nature` overload is unchanged and delegates to the new plus/minus overload. Both are tested (Task 1). The 32-per-stat and 66-total caps come from `data.rules` through `withSp` (Task 2).
- **Handoff §5:** Garchomp's real values are tested in Tasks 1, 2 and 7. The usage numbers and common build are copied verbatim into `pokemon_sample.json`, with a test that the ids exist and are in Garchomp's learnset (Task 1).
- **Spec 13.1:** no new dependencies, the `feature/dex` package, `viewModelFactory` wiring through `LocalAppContainer`, light and dark previews (Tasks 3, 4 and 5), and sample data in `core/data/sample` JSON loaded through `SampleRepository`.
- **Spec 6.4:** favourites are DataStore ID sets (Task 2). The SP preview isn't saved (state only). The move sheet lists who learns the move, and the ability sheet lists who has the ability (Task 4).
- **Reuse, not duplication:** `attackerRoster`/`calcRoster` decide open-in-calc, `moveOptions` decides the calc note, `withSp` enforces the SP budget, `CalcViewModel.onSpecies` takes the preset, and `GROUP_ORDER` is shared with the domain.
- **Type consistency checked:**
  - `DetailInputs.openedId` (Task 1) feeds the shared keys (Task 6).
  - `DetailActions` method names (Task 2) match every call in Tasks 4 and 5.
  - `previewDetailState(tab, id, shiny, sp, plus)` (Task 4) matches every preview call in Task 5.
  - `CalcScreen`'s new `attackerRequests` parameter (Task 6) is passed in the same task's NavHost block.
  - `HomeScreen`'s `onOpenPokemon` (Task 5) is passed in Task 5 and again in Task 6's replacement block.
- **Placeholder scan:** no TBD or TODO. The only `<...>` tokens are `<scratchpad>` (the executor's scratchpad), `<the files you changed>` in the optional Task 7 commit, and `<left> <y> <right> <y>` for the slider swipe, which depend on the device layout.
- **Not in this plan (and why):**
  - Dex list/grid, live meta, SP Optimizer and Team analysis: out of scope.
  - Compare screen: snackbar placeholder.
  - Calc pickers → detail: a tap there already picks, and a second target per row isn't cheap or clear.
  - Move and ability descriptions: the data pipeline returns empty `desc`. That needs a pipeline fix, flagged for the user.
  - Ability-aware matchups (Levitate): spec 6.2 keeps the tab type-only, with a note.
  - Sticky tab row: dropped. A sticky header would sit under the status bar, because detail draws edge-to-edge.
  - A version bump: the controller asks the user before a release.
