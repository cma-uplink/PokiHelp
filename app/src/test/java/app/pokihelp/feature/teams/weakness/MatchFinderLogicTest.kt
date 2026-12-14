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
    private fun find(types: List<String>, mode: FinderMode, abilities: Boolean = true, owned: Set<String> = emptySet(), sort: FinderSort = FinderSort.NUMBER) =
        findByMatchup(data, roster, types, mode, abilities, owned, sort)
    private fun List<FinderRow>.ids() = map { it.species.id }

    @Test fun routeArgumentsKeepKnownTypesInOrderAndDefaultTheMode() {
        assertEquals(listOf("Ground", "Ice"), knownTypes(Routes.typesArg("ground, Ice,,Shadow,GROUND")))
        assertEquals(emptyList<String>(), knownTypes(Routes.typesArg(null)))
        assertEquals(FinderMode.RESIST, FinderMode.parse(null))
        assertEquals(FinderMode.RESIST, FinderMode.parse("sideways"))
        assertEquals(FinderMode.IMMUNE, FinderMode.parse("Immune"))
        assertEquals(FinderMode.WEAK, FinderMode.parse("weak"))
        FinderMode.entries.forEach { assertEquals(it, FinderMode.parse(it.arg)) } // every mode survives the route
        // From a team only the open (first) type starts selected; from the Dex every given type does.
        assertEquals(FinderChoice(FinderMode.RESIST, listOf("Ground")), initialChoice(listOf("Ground", "Ice", "Fire"), "resist", "t1"))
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
        assertEquals("Ground ×0 · Immune with Levitate", finderLine(rotom, FinderMode.IMMUNE))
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

    @Test fun sortsOwnedFirstByNumberOrByBst() {
        val owned = setOf("garchomp", "charizard") // a Mega is owned through its base species
        val rows = find(listOf("Electric"), FinderMode.IMMUNE, owned = owned, sort = FinderSort.OWNED)
        assertTrue(rows.first().owned)
        assertEquals("garchomp", rows.first().species.id)
        val firstNotOwned = rows.indexOfFirst { !it.owned }
        assertTrue(rows.drop(firstNotOwned).none { it.owned })
        val byNum = find(listOf("Electric"), FinderMode.IMMUNE, sort = FinderSort.NUMBER)
        assertEquals(byNum.map { it.species.num }.sorted(), byNum.map { it.species.num })
        val byBst = find(listOf("Electric"), FinderMode.IMMUNE, sort = FinderSort.BST)
        assertEquals(byBst.map { -it.species.baseStats.total }.sorted(), byBst.map { -it.species.baseStats.total })
        assertTrue(find(listOf("Ground"), FinderMode.IMMUNE, owned = owned).first { it.species.id == "charizardmegay" }.owned)
    }
}
