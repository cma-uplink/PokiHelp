package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun sortsOwnedFirstThenByBst() {
        val owned = setOf("garchomp", "charizard") // a Mega is owned through its base species
        val rows = find(listOf("Electric"), FinderMode.IMMUNE, owned = owned, ownedFirst = true)
        assertTrue(rows.first().owned)
        assertEquals("highest BST owned first: the Mega counts as owned", "garchompmega", rows.first().species.id)
        val firstNotOwned = rows.indexOfFirst { !it.owned }
        assertTrue(rows.drop(firstNotOwned).none { it.owned })
        val byBst = find(listOf("Electric"), FinderMode.IMMUNE, owned = owned)
        assertEquals(byBst.map { -it.species.baseStats.total }.sorted(), byBst.map { -it.species.baseStats.total })
        assertTrue(find(listOf("Ground"), FinderMode.IMMUNE, owned = owned).first { it.species.id == "charizardmegay" }.owned)
    }

    @Test fun groupsBestMatchFirstAndExplainEachRow() {
        val resist = groupFinderRows(find(listOf("Fire"), FinderMode.RESIST), FinderMode.RESIST)
        assertEquals("immune, then ¼, then ½", listOf(0.0, 0.25, 0.5), resist.map { it.multiplier })
        assertTrue(resist.all { g -> g.rows.all { matchStrength(it, FinderMode.RESIST) == g.multiplier } })
        val weak = groupFinderRows(find(listOf("Ground"), FinderMode.WEAK), FinderMode.WEAK)
        assertEquals("×4 first", listOf(4.0, 2.0), weak.map { it.multiplier })
        assertTrue("heatran" in weak.first().rows.ids())
        // Two types: a row sits in the group of its weakest resist.
        val two = find(listOf("Fire", "Water"), FinderMode.RESIST)
        val dragon = two.first { it.species.id == "dragonite" }
        assertEquals(0.5, matchStrength(dragon, FinderMode.RESIST), 0.0)
        assertEquals("Dragon/Flying: resists Fire ×½, resists Water ×½", finderReason(dragon))
        assertEquals("Fire/Steel: weak to Ground ×4", finderReason(weak.first().rows.first { it.species.id == "heatran" }))
        assertEquals(listOf("Immune", "Double resist", "Resist", "Weak", "Very weak"), listOf(0.0, 0.25, 0.5, 2.0, 4.0).map(::groupTitle))
        assertTrue(groupFinderRows(emptyList(), FinderMode.RESIST).isEmpty())
    }

    @Test fun sentenceBlanksReadNaturally() {
        assertEquals("pick types", typesPhrase(emptyList()))
        assertEquals("Ground", typesPhrase(listOf("Ground")))
        assertEquals("Fire, Water", typesPhrase(listOf("Fire", "Water"))) // the sentence puts "all of:" before it
        assertEquals("Fire, Water, Ice", typesPhrase(listOf("Fire", "Water", "Ice")))
        assertEquals(listOf("resist", "are immune to", "are weak to"), FinderMode.entries.map { it.phrase })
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
        assertEquals(listOf(0.25), groupFinderRows(listOf(row), FinderMode.RESIST).map { it.multiplier })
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
