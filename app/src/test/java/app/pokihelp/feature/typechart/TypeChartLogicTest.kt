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
        // "Fighting" in body Medium: 56 dp at 1×, 73 dp at 1.3×.
        assertEquals(PickerLayout(4, false), typePickerLayout(379f, 56f)) // 411 dp phone: 4 × 89 + 3 × 4 = 368
        assertEquals(PickerLayout(3, false), typePickerLayout(328f, 56f)) // 360 dp
        assertEquals(PickerLayout(3, false), typePickerLayout(379f, 73f)) // 411 dp at 1.3×: 3 × 106 + 8 = 326
        assertEquals(PickerLayout(3, true), typePickerLayout(288f, 73f))  // 320 dp at 1.3×: the symbol goes above the name
        assertEquals(PickerLayout(2, true), typePickerLayout(200f, 73f))
        assertEquals(PickerLayout(4, false), typePickerLayout(1000f, 56f)) // wide: still four (Q105)
    }

    @Test fun matrixFitsTheWidth() {
        assertEquals(19.95f, matrixCellDp(379f), 0.01f) // 411 dp phone
        assertEquals(17.26f, matrixCellDp(328f), 0.01f) // 360 dp phone
        assertEquals(40f, matrixCellDp(1000f), 0f)      // wide: today's cells, centred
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
