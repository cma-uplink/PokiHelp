package app.pokihelp.core.domain.pro

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StubBattleEngineTest {
    private val data = RealData.data
    private val usage = format(
        mon(
            "garchomp", 1, 0.3, items = listOf(Share("lifeorb", 0.5), Share("choicescarf", 0.3), Share("", 0.2), Share("focussash", 0.1)),
            abilities = listOf(Share("roughskin", 0.9), Share("sandveil", 0.1)),
            moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.7), Share("protect", 0.5)),
            spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.6), SpreadShare("Adamant:32/32/2/0/0/0", 0.4)),
        ),
    )
    private val engine = StubBattleEngine(data, usage)

    @Test fun priorIsTopThreeItemsByTopAbilityByTopSpreads() {
        val b = engine.prior("garchomp")
        assertEquals(6, b.sets.size)
        assertEquals(1.0, b.sets.sumOf { it.p }, 1e-9)
        assertEquals(listOf<String?>("lifeorb", "choicescarf", null), b.itemShares().map { it.value })
        assertEquals(0.5 / 1.0, b.itemShares().first().p, 1e-9)
        assertEquals(listOf("roughskin"), b.abilityShares().map { it.value })
        assertEquals(SetGuess("garchomp", "lifeorb", "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), false), b.topGuess())
        assertEquals(listOf("earthquake", "dragonclaw", "protect"), b.moves.map { it.moveId })
        assertEquals(engine.prior("garchomp"), b) // deterministic
    }

    @Test fun noUsageGivesOneWideSet() {
        val b = engine.prior("incineroar")
        assertTrue(b.noUsage)
        assertEquals(Nature.SERIOUS, b.topGuess().nature)
        assertEquals(1, b.moves.size)
    }

    @Test fun updatesFilterSetsAndMarkMoves() {
        val b = engine.prior("garchomp")
        val scarf = engine.update(b, Observation.ItemSeen("choicescarf"))
        assertTrue(scarf.sets.all { it.value.item == "choicescarf" })
        assertEquals(1.0, scarf.sets.sumOf { it.p }, 1e-9)
        assertEquals(1, scarf.observations.size)
        val none = engine.update(b, Observation.AbilitySeen("levitate")) // fits no set: kept as it was
        assertEquals(b.sets, none.sets)
        val seen = engine.update(engine.update(b, Observation.MoveSeen("dragonclaw")), Observation.MoveSeen("stoneedge"))
        assertTrue(seen.moves.first { it.moveId == "dragonclaw" }.revealed)
        assertTrue(seen.moves.first { it.moveId == "stoneedge" }.revealed)
    }

    @Test fun speedSpansTheSets() {
        val r = engine.speed(engine.prior("garchomp"), TheirSpeedState(), FieldState(doubles = true))
        assertTrue(r.min < r.likely && r.likely < r.max) // Adamant 0 Spe < Jolly 32 Spe < Jolly 32 Spe with Scarf
        assertTrue(r.likelyP > 0.0)
    }

    @Test fun matchupsAndOneStubIdea() {
        val mine = MyMon(TeamSlot("kingambit", "defiant", "blackglasses", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("protect", "kowtowcleave", "suckerpunch", null)), false, 175, 175)
        val theirs = TheirMon("garchomp", engine.prior("garchomp"), 100.0, TheirSpeedState())
        val view = BattleView(listOf(mine, null), listOf(theirs, null), emptyList(), FieldState(doubles = true), 1)
        val m = engine.matchups(view).single()
        assertEquals("kowtowcleave", m.myBest?.moveId)
        assertNotNull(m.theirBest)
        assertEquals(1.0, m.theyFirstChance, 0.0) // Jolly Garchomp outspeeds Adamant Kingambit
        val idea = engine.turnIdeas(view).single()
        assertEquals(listOf<Action>(Action.UseMove(0, "kowtowcleave", 0)), idea.actions)
        assertEquals(Risk.MEDIUM, idea.risk)
        assertEquals(STUB_IDEA, idea.reasons.single().text)
        assertEquals(emptyList<TurnIdea>(), engine.turnIdeas(view.copy(mine = listOf(null, null))))
    }

    @Test fun factoryGivesAnEngine() = assertNotNull(BattleEngines.create(data, usage).inference.prior("garchomp"))
}
