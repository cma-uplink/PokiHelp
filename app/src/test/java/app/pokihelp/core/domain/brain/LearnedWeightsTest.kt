package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchResult.LOSS
import app.pokihelp.core.data.pro.MatchResult.TIE
import app.pokihelp.core.data.pro.MatchResult.WIN
import app.pokihelp.core.data.pro.Reveal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnedWeightsTest {
    private val data = BrainFixtures.data
    private val day = 86_400_000L
    private val now = 1_000 * day
    private var next = 0
    private fun game(result: MatchResult, vararg foes: String, daysAgo: Int = 1, format: BattleFormat = BattleFormat.DOUBLES) =
        MatchRecord("m${next++}", now - daysAgo * day, format, result, oppPreview = foes.toList())
    private fun games(n: Int, result: MatchResult, vararg foes: String, daysAgo: Int = 1, format: BattleFormat = BattleFormat.DOUBLES) =
        List(n) { game(result, *foes, daysAgo = daysAgo, format = format) }
    private fun learn(matches: List<MatchRecord>) = learnedWeights(matches, BattleFormat.DOUBLES, now) { foeSpecies(data, it) }

    @Test fun aFoeLostToMoreOftenThanUsualCountsMore() {
        // Overall 0.5; Sneasler 5 of 5 lost: (5 + 2.5) / 10 = 0.75, so 1.5. Kingambit is never lost to: no factor.
        assertEquals(mapOf("sneasler" to 1.5), learn(games(5, LOSS, "sneasler") + games(5, WIN, "kingambit")))
    }

    @Test fun nothingUnderTenGames() = assertEquals(emptyMap<String, Double>(), learn(games(5, LOSS, "sneasler") + games(4, WIN, "kingambit")))

    @Test fun aFoeSeenTwiceGetsNoFactor() = assertEquals(emptyMap<String, Double>(), learn(games(2, LOSS, "sneasler") + games(8, WIN, "kingambit")))

    @Test fun otherFormatsOldGamesAndEmptyPreviewsDoNotCount() {
        val nine = games(5, LOSS, "sneasler") + games(4, WIN, "kingambit")
        val more = nine + games(9, LOSS, "sneasler", format = BattleFormat.SINGLES) + games(9, LOSS, "sneasler", daysAgo = 61) + games(9, LOSS)
        assertEquals(9, learnableGames(more, BattleFormat.DOUBLES, now).size)
        assertEquals(emptyMap<String, Double>(), learn(more))
        assertEquals("the empty previews change no rate", mapOf("sneasler" to 1.5), learn(more + game(WIN, "kingambit", daysAgo = 60)))
    }

    @Test fun aTieIsHalfALoss() {
        // Overall 2.5 / 10 = 0.25; Sneasler 2.5 of 5: (2.5 + 1.25) / 10 = 0.375, so 1 + 0.125 / 0.75 = 1.17.
        assertEquals(mapOf("sneasler" to 1.2), learn(games(5, TIE, "sneasler") + games(5, WIN, "kingambit")))
    }

    @Test fun allLossesAndAllWinsGiveNothing() {
        assertEquals(emptyMap<String, Double>(), learn(games(12, LOSS, "sneasler")))
        assertEquals(emptyMap<String, Double>(), learn(games(12, WIN, "sneasler")))
    }

    @Test fun aMegaAndItsBaseAreOneFoeSeenOncePerGame() {
        val mixed = List(5) { game(LOSS, "charizardmegay").copy(oppBrought = listOf("charizard"), reveals = listOf(Reveal("charizard"))) }
        assertEquals(mapOf("charizard" to 1.5), learn(mixed + games(5, WIN, "kingambit")))
    }

    @Test fun theFactorStaysWithinItsLimit() {
        val f = learn(games(40, LOSS, "sneasler") + games(60, WIN, "kingambit")).getValue("sneasler")
        assertTrue("$f", f > 1.8 && f <= LEARN_MAX)
    }

    // The brain with factors

    private val plain = MetaBrainFixture.brain
    private fun with(learned: Map<String, Double>, vararg sets: String) = DefaultTeamBrain(
        plain.context.copy(learned = learned, learnedFoes = sets.mapNotNull { MetaBrainFixture.usualSets[it] }), MetaBrainFixture.duels,
    )
    private val outside: List<String> = MetaBrainFixture.usualSets.keys.filter { id -> plain.threats.none { it.slot.speciesId == id } }.take(5)

    @Test fun withoutFactorsTheWeightsAreTheRankWeights() {
        assertEquals(plain.threats.indices.map { threatWeight(it) }, plain.weights.toList())
        assertEquals(plain.threats.size, plain.context.topN)
    }

    @Test fun aFactorMultipliesTheWeightOnceForTheMegaToo() {
        val id = plain.threats[3].slot.speciesId!!
        val b = with(mapOf(id to 1.5))
        b.threats.forEachIndexed { k, m -> assertEquals(threatWeight(k) * (if (m.slot.speciesId == id) 1.5 else 1.0), b.weights[k], 1e-9) }
        assertEquals(b.weights.toList(), switchThreats(b).map { it.weight })
        assertEquals(plain.threatSource.short, b.threatSource.short)
    }

    @Test fun aFactorMovesTheScoreTheSameWayOnTheSearchBrain() {
        val team = MetaBrainFixture.usualTeam("incineroar", "garchomp", "kingambit", "talonflame", "pelipper", "archaludon")
        val beaten = plain.threats.map { it.slot.speciesId!! }.distinct().associateWith { with(mapOf(it to LEARN_MAX)).score(team).total }
        assertTrue("some foe's weight moves the score", beaten.values.any { it != plain.score(team).total })
    }

    @Test fun aHardFoeOutsideTheTopNJoinsWithTheLastWeight() {
        val (a, b, c) = outside
        val brain = with(mapOf(a to 1.3, b to 1.9, c to 1.2), a, b, c)
        assertEquals("the highest factor first, 1.2 stays out", listOf(b, a), brain.threats.drop(20).map { it.slot.speciesId })
        assertEquals(threatWeight(19) * 1.9, brain.weights[20], 1e-9)
        assertTrue(brain.threatSource.short, brain.threatSource.short.endsWith("+ your games"))
        assertEquals(listOf(b to 1.9, a to 1.3), brain.context.learnedShown())
    }

    @Test fun atMostThreeJoinAndOneWithoutASetIsNotAdded() {
        assertEquals(3, with(outside.associateWith { 1.5 }, *outside.toTypedArray()).threats.size - 20)
        assertEquals(20, with(mapOf(outside[0] to 2.0)).threats.size)
    }
}
