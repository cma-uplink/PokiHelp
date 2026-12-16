package app.pokihelp.feature.teams

import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Test

class TeamCoverageGridTest {
    private fun cov(type: String, weak: Int = 0, resist: Int = 0, immune: Int = 0) = TypeCoverage(type, weak, resist, immune)
    private val neutral = ALL_TYPES.map { cov(it) }
    private fun team(vararg c: TypeCoverage) = neutral.map { n -> c.firstOrNull { it.type == n.type } ?: n }

    @Test fun gridPutsWeakSpotsFirstThenNetDangerThenTypeOrder() {
        val sorted = sortedForGrid(team(cov("Fire", weak = 1), cov("Ice", weak = 2, resist = 1), cov("Grass", weak = 3), cov("Steel", resist = 2)).reversed())
        assertEquals(listOf("Grass", "Ice", "Fire", "Normal", "Water"), sorted.take(5).map { it.type })
        assertEquals("Steel", sorted.last().type)
    }

    @Test fun teamDefenseUsesTheGridOrder() {
        val chart = app.pokihelp.RealData.data.typeChart
        val cov = teamDefense(chart, listOf(listOf("Fire", "Dark"), listOf("Electric", "Water"), listOf("Dragon", "Ground")).map { Defender(it, null) })
        assertEquals(sortedForGrid(cov), cov)
    }

    @Test fun countWordsSkipZeroesAndSayNeutral() {
        assertEquals(listOf("2 weak", "1 resist", "1 immune"), countWords(cov("Ground", 2, 1, 1)))
        assertEquals(listOf("1 resist"), countWords(cov("Fire", resist = 1)))
        assertEquals(listOf("Neutral"), countWords(cov("Normal")))
    }
}
