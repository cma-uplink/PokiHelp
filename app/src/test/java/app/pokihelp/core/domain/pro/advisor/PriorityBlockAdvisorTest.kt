package app.pokihelp.core.domain.pro.advisor

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.PRANKSTER_DARK_BLOCK
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MoveGuess
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.ProFixtures.data
import app.pokihelp.core.domain.pro.ProFixtures.garchomp
import app.pokihelp.core.domain.pro.ProFixtures.incineroar
import app.pokihelp.core.domain.pro.ProFixtures.my
import app.pokihelp.core.domain.pro.ProFixtures.slot
import app.pokihelp.core.domain.pro.ProFixtures.usage
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.live.BattleContext
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The live battle tools respect priority blockers (owner 2026-12-26): Fake Out, Sucker Punch and Prankster moves. */
class PriorityBlockAdvisorTest {
    private fun known(id: String, ability: String, vararg moves: String) = TheirMon(
        id, Belief(id, listOf(Weighted(SetGuess(id, null, ability, Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), false), 1.0)), moves.map { MoveGuess(it, 1.0, true) }, emptyList(), false),
        100.0, TheirSpeedState(), firstTurnOut = true,
    )
    private fun view(a: MyMon, b: MyMon?, x: TheirMon, y: TheirMon?) = BattleView(listOf(a, b), listOf(x, y), emptyList(), FieldState(doubles = true), 1)
    private val chomp = known("garchomp", "roughskin", "earthquake", "dragonclaw")
    private val giraf = known("farigiraf", "armortail", "psychic", "trickroom")
    private val fake = data.movesById.getValue("fakeout")

    @Test fun myFakeOutMeetsTheFoesArmorTailOnEitherFoe() {
        val ctx = BattleContext(data, view(my(incineroar, firstTurnOut = true), my(garchomp), chomp, giraf))
        val me = ctx.me[0]!!
        assertEquals("ally:armortail", ctx.myPriorityBlock(me, fake, ctx.foes[0]!!.sets.first()))
        assertEquals("armortail", ctx.myPriorityBlock(me, fake, ctx.foes[1]!!.sets.first()))
        assertEquals(0.0, ctx.mine(me, fake, ctx.foes[0]!!.sets.first()).effectiveness, 0.0)
        // Without Farigiraf beside it, Garchomp takes the hit.
        val alone = BattleContext(data, view(my(incineroar, firstTurnOut = true), my(garchomp), chomp, null))
        assertNull(alone.myPriorityBlock(alone.me[0]!!, fake, alone.foes[0]!!.sets.first()))
        // The advisor no longer counts a flinch from it.
        val ideas = DefaultBattleEngine(data, usage).turnIdeas(view(my(incineroar, firstTurnOut = true), my(garchomp), chomp, giraf), limit = 10_000)
        assertTrue(ideas.flatMap { it.reasons }.none { it.text.startsWith("Fake Out on ") })
    }

    @Test fun theFoesFakeOutMeetsMyPartnersArmorTail() {
        val mine = slot("farigiraf", "armortail", "sitrusberry", Nature.RELAXED, Stats(32, 0, 32, 0, 2, 0), "trickroom", "psychic", "protect")
        val ctx = BattleContext(data, view(my(garchomp), my(mine), known("incineroar", "intimidate", "fakeout", "flareblitz"), null))
        val foeSet = ctx.foes[0]!!.sets.first()
        assertEquals("ally:armortail", ctx.theirs(foeSet, fake, ctx.me[0]!!.side).hits.first().blockedBy)
    }

    @Test fun aPranksterThunderWaveFailsOnADarkType() {
        val whimsi = slot("whimsicott", "prankster", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "thunderwave", "moonblast", "tailwind", "protect")
        val ctx = BattleContext(data, view(my(whimsi), null, known("kingambit", "defiant", "kowtowcleave"), null))
        assertEquals(PRANKSTER_DARK_BLOCK, ctx.myPriorityBlock(ctx.me[0]!!, data.movesById.getValue("thunderwave"), ctx.foes[0]!!.sets.first()))
    }
}
