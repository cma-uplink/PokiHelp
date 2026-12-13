package app.pokihelp.core.domain

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchupsTest {
    private val chart = RealData.data.typeChart

    @Test fun singleTypeSpotChecks() {
        assertEquals(2.0, multiplier(chart, "Fire", listOf("Grass")), 0.0)
        assertEquals(0.5, multiplier(chart, "Fire", listOf("Water")), 0.0)
        assertEquals(0.0, multiplier(chart, "Normal", listOf("Ghost")), 0.0)
        assertEquals(0.0, multiplier(chart, "Dragon", listOf("Fairy")), 0.0)
        assertEquals(2.0, multiplier(chart, "Fairy", listOf("Dragon")), 0.0)
        assertEquals(0.0, multiplier(chart, "Ground", listOf("Flying")), 0.0)
        assertEquals(0.5, multiplier(chart, "Steel", listOf("Steel")), 0.0)
        assertEquals(1.0, multiplier(chart, "Normal", listOf("Normal")), 0.0)
    }

    @Test fun chartShape() {
        assertEquals(ALL_TYPES.toSet(), chart.keys)
        val values = chart.values.flatMap { it.values }.toSet()
        assertTrue(values.all { it in setOf(0.0, 0.5, 2.0) })
    }

    @Test fun garchompMatchups() {
        val m = defensiveMatchups(chart, listOf("Dragon", "Ground"))
        assertEquals(18, m.size)
        assertEquals(4.0, m.getValue("Ice"), 0.0)
        assertEquals(0.0, m.getValue("Electric"), 0.0)
        val groups = weaknessGroups(m)
        assertEquals(
            listOf(
                4.0 to listOf("Ice"),
                2.0 to listOf("Dragon", "Fairy"),
                0.5 to listOf("Fire", "Poison", "Rock"),
                0.0 to listOf("Electric"),
            ),
            groups,
        )
    }

    @Test fun quarterResist() {
        // Steel/Fairy takes Bug at 0.25: Steel resists Bug (0.5) and Fairy resists Bug (0.5).
        val groups = dualTypeDefense(chart, "Steel", "Fairy")
        assertTrue(groups.any { it.first == 0.25 && "Bug" in it.second })
    }

    @Test fun sameTypeTwiceIsNotSquared() {
        val groups = dualTypeDefense(chart, "Fire", "Fire")
        assertTrue(groups.any { it.first == 2.0 && "Water" in it.second })
        assertTrue(groups.none { it.first == 4.0 })
    }

    @Test fun fullTypeChartCounts() {
        val counts = ALL_TYPES.flatMap { a -> ALL_TYPES.map { d -> multiplier(chart, a, listOf(d)) } }.groupingBy { it }.eachCount()
        assertEquals(mapOf(2.0 to 51, 0.5 to 61, 0.0 to 8, 1.0 to 204), counts)
    }

    @Test fun coverageFindsHoles() {
        val r = coverage(chart, listOf("Ice", "Ground"))
        assertEquals(2.0, r.best.getValue("Dragon"), 0.0)
        assertEquals(2.0, r.best.getValue("Electric"), 0.0)
        assertTrue("Water" in r.notVeryEffective)   // Ice 0.5, Ground 1 -> best 1
        assertTrue("Dragon" !in r.notVeryEffective)
    }

    @Test fun emptyCoverageIsAllNeutral() {
        val r = coverage(chart, emptyList())
        assertEquals(ALL_TYPES, r.notVeryEffective)
    }
}
