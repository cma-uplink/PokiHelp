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

    @Test fun wordsAbbreviationsAndSummaries() {
        assertEquals("Neutral", attackWord(1.0))
        assertEquals(listOf("Very weak", "Weak", "Resists", "Strongly resists", "Immune"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map(::defendWord))
        val abbrs = app.pokihelp.core.domain.ALL_TYPES.map(::typeAbbr)
        assertEquals("every axis label is unique", 18, abbrs.toSet().size)
        assertEquals("FIG", typeAbbr("Fighting"))
        assertEquals("Fire attacking: ×2 on 4 · ×½ on 4", rowSummary(chart, "Fire"))
        assertEquals("Normal defending: ×2 from 1 · ×0 from 1", columnSummary(chart, "Normal"))
    }

    @Test fun pickerColumnsNeverCutAName() {
        assertEquals(4, gridColumns(379f, 74f, 8f)) // 411dp phone: 4 × 74 + 3 × 8 = 320
        assertEquals(3, gridColumns(300f, 89f, 8f)) // 320dp at font 1.3
        assertEquals(2, gridColumns(200f, 120f, 8f)) // nothing fits: still two
        assertEquals(9, gridColumns(1000f, 90f, 8f))
    }

    @Test fun traceReadoutAndRowSpeech() {
        val fire = app.pokihelp.core.domain.ALL_TYPES.indexOf("Fire")
        val grass = app.pokihelp.core.domain.ALL_TYPES.indexOf("Grass")
        assertEquals("Fire hits Grass ×2: super effective", traceText(chart, fire, grass))
        assertEquals("Fire hits Fire ×½: not very effective", traceText(chart, fire, fire))
        assertEquals(rowSummary(chart, "Fire"), traceText(chart, fire, -1))
        assertEquals(columnSummary(chart, "Grass"), traceText(chart, -1, grass))
        assertEquals("Tap a cell to trace it", traceText(chart, -1, -1))
        assertEquals(
            "Normal attacking. Not very effective on Rock, Steel. No effect on Ghost. Others neutral.",
            rowSpoken(chart, "Normal"),
        )
    }
}
