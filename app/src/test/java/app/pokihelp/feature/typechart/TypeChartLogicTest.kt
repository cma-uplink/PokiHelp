package app.pokihelp.feature.typechart

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun attackingPicksUpToFourAndAFifthReplacesTheOldest() {
        assertEquals(listOf("Fire"), toggleAttacking(emptyList(), "Fire"))
        assertEquals(emptyList<String>(), toggleAttacking(listOf("Fire"), "Fire"))
        val four = listOf("Fire", "Ice", "Rock", "Steel")
        assertEquals(MAX_ATTACKING, four.size)
        assertEquals(four, toggleAttacking(four.take(3), "Steel"))
        assertEquals(listOf("Ice", "Rock", "Steel", "Fairy"), toggleAttacking(four, "Fairy"))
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

    @Test fun wordsAndSummaries() {
        assertEquals("Neutral", attackWord(1.0))
        assertEquals(listOf("Weak", "Weak", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map(::defendWord))
        assertEquals("Fire attacking: ×2 on 4 · ×½ on 4", rowSummary(chart, "Fire"))
        assertEquals("Normal defending: ×2 from 1 · ×0 from 1", columnSummary(chart, "Normal"))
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

    @Test fun severalAttackingTypesCountTheBestOne() {
        val groups = attackingGroups(chart, listOf("Ground", "Ice")).toMap()
        assertTrue("Ice" !in groups.getValue(2.0) && listOf("Fire", "Dragon", "Flying").all { it in groups.getValue(2.0) })
        assertNull("Ice reaches what Ground cannot hit", groups[0.0])
        assertEquals(emptyList<Pair<Double, List<String>>>(), attackingGroups(chart, emptyList()))
        assertEquals(listOf("Strong", "Resisted", "No effect", "Neutral"), listOf(2.0, 0.5, 0.0, 1.0).map(::strikeWord))
    }

    @Test fun aFingerFindsItsCell() {
        assertEquals(-1 to -1, matrixCellAt(5f, 5f, 20f)) // the corner
        assertEquals(0 to -1, matrixCellAt(5f, 25f, 20f)) // the name of the first row
        assertEquals(1 to 17, matrixCellAt(379f, 45f, 20f))
        listOf(-1f to 5f, 5f to -1f, 380f to 5f, 5f to 380f).forEach { (x, y) -> assertNull("$x $y", matrixCellAt(x, y, 20f)) }
        assertNull(matrixCellAt(5f, 5f, 0f))
    }

    @Test fun theMovesOfATypeStandStrongestFirst() {
        val moves = typeMoves(RealData.data.moves, "Ground")
        assertTrue(moves.isNotEmpty() && moves.all { it.type == "Ground" })
        assertEquals(moves.map { it.power }.sortedDescending(), moves.map { it.power })
    }
}
