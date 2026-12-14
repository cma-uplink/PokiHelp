package app.pokihelp.feature.typechart

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypeChartLogicTest {
    private val chart = RealData.data.typeChart

    @Test fun defendingPicksUpToTwoAndAThirdReplacesTheOldest() {
        var s = toggleDefending(emptyList(), "Fire")
        assertEquals(listOf("Fire"), s)
        s = toggleDefending(s, "Water")
        assertEquals(listOf("Fire", "Water"), s)
        s = toggleDefending(s, "Grass")
        assertEquals(listOf("Water", "Grass"), s)
        s = toggleDefending(s, "Water")
        assertEquals(listOf("Grass"), s)
    }

    @Test fun attackingPicksOneAndTappingItAgainClears() {
        assertEquals("Fire", toggleAttacking(null, "Fire"))
        assertEquals("Ice", toggleAttacking("Fire", "Ice"))
        assertNull(toggleAttacking("Fire", "Fire"))
    }

    @Test fun defendingGroupsHideEmptyGroups() {
        assertEquals(emptyList<Pair<Double, List<String>>>(), defendingGroups(chart, emptyList()))
        val g = defendingGroups(chart, listOf("Dragon", "Ground"))
        assertEquals(4.0 to listOf("Ice"), g.first())
        assertEquals(0.0 to listOf("Electric"), g.last())
        assertEquals(listOf(4.0, 2.0, 0.5, 0.0), g.map { it.first }) // no ×¼ for Garchomp's types
    }

    @Test fun attackingGroupsListDefendingTypes() {
        assertEquals(
            listOf(2.0 to listOf("Grass", "Ice", "Bug", "Steel"), 0.5 to listOf("Fire", "Water", "Rock", "Dragon")),
            attackingGroups(chart, "Fire"),
        )
        assertEquals(listOf(0.5 to listOf("Rock", "Steel"), 0.0 to listOf("Ghost")), attackingGroups(chart, "Normal"))
        assertEquals("Super effective", attackWord(2.0))
        assertEquals("Not very effective", attackWord(0.5))
        assertEquals("No effect", attackWord(0.0))
    }
}
