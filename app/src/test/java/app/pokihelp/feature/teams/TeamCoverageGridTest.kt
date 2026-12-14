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

    @Test fun groupsSplitWeakToEvenResistedAndNeutralInListOrder() {
        val g = defenseGroups(sortedForGrid(team(
            cov("Ice", weak = 2, resist = 1), cov("Ground", weak = 1), cov("Fire", weak = 1, resist = 1),
            cov("Rock", weak = 1, immune = 1), cov("Steel", resist = 2), cov("Electric", resist = 1, immune = 1),
        )))
        assertEquals(listOf("Ice", "Ground"), g.weakTo.map { it.type })
        assertEquals(listOf("Fire", "Rock"), g.even.map { it.type })
        assertEquals(listOf("Electric", "Steel"), g.resisted.map { it.type })
        assertEquals(ALL_TYPES - setOf("Ice", "Ground", "Fire", "Rock", "Steel", "Electric"), g.neutral.map { it.type })
    }

    @Test fun anEmptyTeamIsAllNeutral() {
        val g = defenseGroups(neutral)
        assertEquals(ALL_TYPES, g.neutral.map { it.type })
        assertEquals(emptyList<TypeCoverage>(), g.weakTo + g.even + g.resisted)
    }

    @Test fun summaryForAnEmptyTeam() = assertEquals("Add Pokémon to see the summary.", defenseSummary(neutral))

    @Test fun summaryWhenEveryTypeIsAnswered() =
        assertEquals("No weak spots.", defenseSummary(team(cov("Ice", weak = 1, resist = 1), cov("Fire", resist = 2))))

    @Test fun summaryNamesTheBiggestRisk() {
        assertEquals("Biggest risk: Ice, 2 weak and 1 resist.", defenseSummary(team(cov("Fire", weak = 1), cov("Ice", weak = 2, resist = 1))))
        assertEquals("Biggest risk: Ground, 1 weak.", defenseSummary(team(cov("Ground", weak = 1))))
        assertEquals("Biggest risk: Rock, 4 weak, 1 resist and 1 immune.", defenseSummary(team(cov("Rock", 4, 1, 1))))
    }
}
