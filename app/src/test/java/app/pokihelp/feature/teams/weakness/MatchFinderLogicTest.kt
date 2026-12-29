package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.countersAgainst
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFinderLogicTest {
    private val data = RealData.data
    private val roster = calcRoster(data)
    private fun find(types: List<String>, mode: FinderMode, abilities: Boolean = true, owned: Set<String> = emptySet(), ownedFirst: Boolean = false) =
        findByMatchup(data, roster, types, mode, abilities, owned, ownedFirst)
    private fun List<FinderRow>.ids() = map { it.species.id }

    // Final review M3: the chips stay on screen while a pick loads or has types only, so their credit stays too.
    @Test fun theChipsKeepTheirCreditUntilThePickHasItsOwn() {
        val chips = FinderSuggestions(listOf("garchomp"), "Battle data provided by Pokémon Champions Battle Data · Dec 22", live = true)
        assertEquals(chips.source, finderCreditLine(null, chips))
        assertEquals(chips.source, finderCreditLine(FinderPick("garchomp", PickBasis.LOADING), chips))
        assertEquals(chips.source, finderCreditLine(FinderPick("garchomp", PickBasis.TYPES_ONLY), chips))
        assertEquals("Smogon · Nov 2026", finderCreditLine(FinderPick("garchomp", PickBasis.WITH_MOVES, "Smogon · Nov 2026"), chips))
        assertNull(finderCreditLine(FinderPick("garchomp", PickBasis.TYPES_ONLY), FinderSuggestions(emptyList(), "", live = false)))
    }

    @Test fun routeArgumentsKeepKnownTypesInOrderAndDefaultTheMode() {
        assertEquals(listOf("Ground", "Ice"), knownTypes(Routes.typesArg("ground, Ice,,Shadow,GROUND")))
        assertEquals(emptyList<String>(), knownTypes(Routes.typesArg(null)))
        assertEquals(FinderMode.RESIST, FinderMode.parse(null))
        assertEquals(FinderMode.RESIST, FinderMode.parse("sideways"))
        assertEquals(FinderMode.IMMUNE, FinderMode.parse("Immune"))
        assertEquals(FinderMode.WEAK, FinderMode.parse("weak"))
        FinderMode.entries.forEach { assertEquals(it, FinderMode.parse(it.arg)) } // every mode survives the route
        // From a team only the open (first) type starts selected; from the Dex every given type does.
        // Types in the route open the sentence (advanced); the bare screen is Pokémon-first.
        assertEquals(FinderChoice(FinderMode.RESIST, listOf("Ground"), advanced = true), initialChoice(listOf("Ground", "Ice", "Fire"), "resist", "t1"))
        assertEquals(listOf("Ground", "Ice"), initialChoice(listOf("ground", "ice", "bogus"), null, null).selected)
        assertEquals(FinderChoice(FinderMode.RESIST, emptyList()), initialChoice(emptyList(), null, null))
    }

    @Test fun modesUseTheirMultipliers() {
        val immune = find(listOf("Ground"), FinderMode.IMMUNE)
        assertTrue(immune.all { r -> r.multipliers.single().second == 0.0 })
        assertTrue("Flying types", "corviknight" in immune.ids())
        val resist = find(listOf("Ground"), FinderMode.RESIST)
        assertTrue("immune counts as resisting", resist.ids().containsAll(immune.ids()))
        assertTrue(resist.all { it.multipliers.single().second <= 0.5 })
        val weak = find(listOf("Ground"), FinderMode.WEAK)
        assertTrue("heatran" in weak.ids() && "corviknight" !in weak.ids())
        assertTrue(weak.all { it.multipliers.single().second >= 2.0 })
        val both = find(listOf("Ground", "Water"), FinderMode.WEAK)
        assertTrue("every selected type must match", "heatran" in both.ids() && "garchomp" !in both.ids())
        assertTrue(find(emptyList(), FinderMode.RESIST).isEmpty())
    }

    @Test fun countAbilitiesUsesTheSpeciesOwnAbilityAndSaysWhich() {
        val on = find(listOf("Ground"), FinderMode.IMMUNE)
        val rotom = on.first { it.species.id == "rotomwash" }
        assertEquals("Levitate", rotom.ability)
        assertEquals("Levitate: immune to Ground", finderReason(rotom))
        assertEquals(setOf("Ground"), rotom.changed)
        assertEquals("Earth Eater", on.first { it.species.id == "orthworm" }.ability)
        assertNull("Flying needs no ability", on.first { it.species.id == "corviknight" }.ability)
        val off = find(listOf("Ground"), FinderMode.IMMUNE, abilities = false)
        assertFalse("rotomwash" in off.ids())
        assertTrue(off.all { it.ability == null })
        // Orthworm is weak to Ground with Sand Veil; an ability that changes nothing wins, so no "with".
        val weak = find(listOf("Ground"), FinderMode.WEAK)
        assertNull(weak.first { it.species.id == "orthworm" }.ability)
        assertFalse("Levitate is its only ability", "rotomwash" in weak.ids())
        assertTrue("rotomwash" in find(listOf("Ground"), FinderMode.WEAK, abilities = false).ids())
    }

    @Test fun sortsOwnedFirstThenByUseMatchAndBst() {
        val owned = setOf("garchomp", "charizard") // a Mega is owned through its base species
        val rows = find(listOf("Electric"), FinderMode.IMMUNE, owned = owned, ownedFirst = true)
        assertTrue(rows.first().owned)
        assertEquals("highest BST owned first: the Mega counts as owned", "garchompmega", rows.first().species.id)
        val firstNotOwned = rows.indexOfFirst { !it.owned }
        assertTrue(rows.drop(firstNotOwned).none { it.owned })
        // One match strength (immune) and no usage: the base stat total decides.
        val byBst = find(listOf("Electric"), FinderMode.IMMUNE, owned = owned)
        assertEquals(byBst.map { -it.species.baseStats.total }.sorted(), byBst.map { -it.species.baseStats.total })
        assertTrue(find(listOf("Ground"), FinderMode.IMMUNE, owned = owned).first { it.species.id == "charizardmegay" }.owned)
        // With usage the most used lead, whatever their match.
        val used = findByMatchup(data, roster, listOf("Fire"), FinderMode.RESIST, true, emptySet(), false, mapOf("dragonite" to 1, "heatran" to 2))
        assertEquals(listOf("dragonite" to 1, "heatran" to 2), used.take(2).map { it.species.id to it.rank })
        assertTrue(used.drop(2).all { it.rank == null })
    }

    @Test fun theBestMatchLeadsAndEachRowIsExplained() {
        val resist = find(listOf("Fire"), FinderMode.RESIST).map { matchStrength(it, FinderMode.RESIST) }
        assertEquals("immune, then ¼, then ½", listOf(0.0, 0.25, 0.5), resist.distinct())
        assertEquals(resist.sorted(), resist)
        val weak = find(listOf("Ground"), FinderMode.WEAK)
        assertEquals("×4 first", listOf(4.0, 2.0), weak.map { matchStrength(it, FinderMode.WEAK) }.distinct())
        val heatran = weak.first { it.species.id == "heatran" }
        assertEquals(4.0, matchStrength(heatran, FinderMode.WEAK), 0.0)
        assertEquals("Fire/Steel: weak to Ground ×4", finderReason(heatran))
        assertEquals("Weak to Ground ×4", finderWhy(heatran, FinderMode.WEAK))
        // Two types: a row counts with its weakest resist.
        val dragon = find(listOf("Fire", "Water"), FinderMode.RESIST).first { it.species.id == "dragonite" }
        assertEquals(0.5, matchStrength(dragon, FinderMode.RESIST), 0.0)
        assertEquals("Dragon/Flying: resists Fire ×½, resists Water ×½", finderReason(dragon))
        assertEquals("Resists Fire ×½, ×½ Water", finderWhy(dragon, FinderMode.RESIST))
        val rotom = find(listOf("Ground"), FinderMode.IMMUNE).first { it.species.id == "rotomwash" }
        assertEquals("Levitate", finderWhy(rotom, FinderMode.IMMUNE))
        assertEquals("Immune to Ground", finderWhy(find(listOf("Ground"), FinderMode.IMMUNE).first { it.species.id == "corviknight" }, FinderMode.IMMUNE))
    }

    @Test fun hitHardCountsTheirOwnTypes() {
        val rows = find(listOf("Water"), FinderMode.HIT)
        assertTrue(rows.isNotEmpty() && rows.all { r -> "Grass" in r.species.types || "Electric" in r.species.types })
        assertTrue("rotomwash" in rows.ids())
        assertEquals("×2 on Water", finderWhy(rows.first(), FinderMode.HIT))
        assertTrue("every chosen type", find(listOf("Water", "Fire"), FinderMode.HIT).all { r -> r.multipliers.all { it.second >= 2.0 } })
    }

    @Test fun answersToOnePokemonResistItAllOrHitItFourTimes() {
        val foe = data.speciesById.getValue("garchomp") // Dragon and Ground: ×4 to Ice
        val rows = answersTo(data, roster, foe, listOf("Dragon", "Ground"), true, emptySet(), false, emptyMap())
        assertFalse("garchomp" in rows.ids())
        val (back, safe) = rows.partition { it.hitsBack != null }
        assertTrue(back.isNotEmpty() && back.all { it.hitsBack == "Ice" && "Ice" in it.species.types })
        assertEquals("Ice hits it for ×4", answerWhy(back.first(), foe.types))
        assertTrue("a Dragon answer is not safe from Dragon", back.none { "Dragon" in it.species.types })
        assertTrue(safe.all { r -> r.multipliers.all { it.second <= 0.5 } })
        assertEquals("each once", rows.size, rows.ids().distinct().size)
    }

    @Test fun anAnswerSaysWhatItTakesFromTheFoesOwnTypes() {
        val sp = roster.first()
        fun why(vararg ms: Pair<String, Double>, ability: String? = null) = answerWhy(FinderRow(sp, ms.toList(), ability, false), listOf("Dragon", "Ground"))
        assertEquals("Immune to both its types", why("Dragon" to 0.0, "Ground" to 0.0))
        assertEquals("Immune to Ground (Levitate)", why("Dragon" to 0.5, "Ground" to 0.0, ability = "Levitate"))
        assertEquals("Resists Dragon and Ground", why("Dragon" to 0.5, "Ground" to 0.5, "Rock" to 0.5))
        assertEquals("Resists Rock", why("Rock" to 0.5))
    }

    private val usage = parseUsageFile(java.io.File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).asBest(true)

    @Test fun whoKnocksItOutFirstIsAnAnswerToo() {
        val foe = data.speciesById.getValue("sneasler")
        val set = foeSet(data, foe, usage)
        val start = System.nanoTime()
        val kos = knockOuts(data, set, usage, true)
        println("knock-outs of ${usage.format!!.pokemon.size} ranked Pokémon in ${(System.nanoTime() - start) / 1_000_000} ms: $kos")
        assertTrue(kos.isNotEmpty())
        val threat = threatOf(data, set)!!
        for ((id, move) in kos) {
            val m = usage.format!!.pokemon.first { it.id == id }
            val r = countersAgainst(data, listOf(topSet(m, data)!!), threat, true).single()
            assertEquals(move, r.dealt!!.move.name)
            assertEquals(1, r.dealt!!.ko!!.hits)
            assertEquals(Matchup.WINS, r.matchup)
        }
        val types = attackTypesFor(foe, emptyList())
        val rows = answersTo(data, roster, foe, types, true, emptySet(), false, emptyMap(), FoeFacts(mainAttackType(data, foe, usage), kos))
        assertEquals(kos.keys.filter { id -> id != foe.id && roster.any { it.id == id } }.toSet(), rows.filter { it.knocksOut != null }.map { it.species.id }.toSet())
        rows.first { it.knocksOut != null }.let { assertEquals("${kos[it.species.id]} OHKOs it", answerWhy(it, foe.types)) }
        assertEquals("each once", rows.size, rows.ids().distinct().size)
        // A cancelled run stops.
        var n = 0
        assertThrows(IllegalStateException::class.java) { knockOuts(data, set, usage, true) { if (++n > 3) error("stop") } }
    }

    @Test fun whoResistsItsMainAttackIsAnAnswerAndSaysSo() {
        val foe = data.speciesById.getValue("sneasler")
        val main = mainAttackType(data, foe, usage)!!
        assertTrue(main in foe.types)
        val types = foe.types
        val plain = answersTo(data, roster, foe, types, true, emptySet(), false, emptyMap()).ids().toSet()
        val more = answersTo(data, roster, foe, types, true, emptySet(), false, emptyMap(), FoeFacts(main)).filter { it.species.id !in plain }
        assertTrue(more.isNotEmpty())
        val other = foe.types.first { it != main }
        for (r in more) {
            assertTrue(r.species.id, r.multipliers.single().let { it.first == main && it.second <= 0.5 })
            assertTrue("${r.species.id} is weak to $other", app.pokihelp.core.domain.multiplier(data.typeChart, other, r.species.types) <= 1.0)
            assertTrue(answerWhy(r, foe.types).contains(main))
        }
        assertTrue("without that type it is no answer", answersTo(data, roster, foe, types - main, true, emptySet(), false, emptyMap(), FoeFacts(main)).none { r -> r.multipliers.any { it.first == main } && r.hitsBack == null })
        assertNull(mainAttackType(data, foe, BestUsage(null, null)))
    }

    @Test fun sentenceBlanksReadNaturally() {
        assertEquals("Any type", typesPhrase(emptyList()))
        assertEquals("Ground", typesPhrase(listOf("Ground")))
        assertEquals("Fire, Water", typesPhrase(listOf("Fire", "Water"))) // the sentence puts "all of:" before it
        assertEquals("Fire, Water, Ice", typesPhrase(listOf("Fire", "Water", "Ice")))
        assertEquals(listOf("resist", "are immune to", "hit hard", "are weak to"), FinderMode.entries.map { it.phrase })
    }

    @Test fun routeTypesAreCappedAtTheSentenceLimit() {
        val six = listOf("Fire", "Water", "Grass", "Ice", "Rock", "Steel")
        assertEquals(six.take(FINDER_MAX_TYPES), initialChoice(six, null, null).selected)
        assertEquals(listOf("Fire"), initialChoice(six, "resist", "t1").selected)
    }

    @Test fun oddAbilityProductsSnapToTheNearestGroup() {
        assertEquals(0.25, snapMultiplier(0.125), 0.0) // Heatproof on a Fire resist: never "immune"
        assertEquals(2.0, snapMultiplier(2.5), 0.0) // Dry Skin on a Fire weakness
        assertEquals(4.0, snapMultiplier(5.0), 0.0)
        assertEquals(4.0, snapMultiplier(8.0), 0.0) // Fluffy on a ×4
        assertEquals(0.0, snapMultiplier(0.0), 0.0)
        listOf(0.25, 0.5, 1.0, 2.0, 4.0).forEach { assertEquals(it, snapMultiplier(it), 0.0) }
        val sp = roster.first()
        val row = FinderRow(sp, listOf("Fire" to 0.125), "Heatproof", false, setOf("Fire"))
        assertEquals(0.25, matchStrength(row, FinderMode.RESIST), 0.0)
        assertEquals("Heatproof: resists Fire ×¼", finderReason(row))
        assertEquals("Heatproof (×¼ Fire)", finderWhy(row, FinderMode.RESIST))
    }

    @Test fun wonderGuardLetsOnlySuperEffectiveHitsLand() {
        assertEquals(0.0, app.pokihelp.feature.teams.abilityTypeModifier("wonderguard", "Normal", 0.0)!!, 0.0)
        assertEquals(0.0, app.pokihelp.feature.teams.abilityTypeModifier("wonderguard", "Water", 0.5)!!, 0.0)
        assertEquals(0.0, app.pokihelp.feature.teams.abilityTypeModifier("wonderguard", "Bug", 1.0)!!, 0.0)
        assertNull(app.pokihelp.feature.teams.abilityTypeModifier("wonderguard", "Fire", 2.0))
        assertNull("not counted without the hit's multiplier", app.pokihelp.feature.teams.abilityTypeModifier("wonderguard", "Fire"))
        val shedinja = app.pokihelp.feature.teams.Defender(listOf("Bug", "Ghost"), app.pokihelp.core.data.Ability("wonderguard", "Wonder Guard", ""))
        val cov = app.pokihelp.feature.teams.teamDefense(data.typeChart, listOf(shedinja)).associateBy { it.type }
        assertEquals(1, cov.getValue("Fire").weak)
        assertEquals(1, cov.getValue("Rock").weak)
        assertEquals(1, cov.getValue("Water").immune)
        assertEquals(1, cov.getValue("Normal").immune)
        assertEquals(listOf("Wonder Guard"), cov.getValue("Water").immuneBy)
        assertEquals(5, cov.values.count { it.weak == 1 }) // Fire, Flying, Rock, Ghost, Dark
    }
}
