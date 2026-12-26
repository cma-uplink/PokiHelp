package app.pokihelp.core.domain.pro.advisor

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.pro.Action
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.Belief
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
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item 1 (2026-12-26): the turn ideas respect the Choice lock, Covert Cloak and Shield Dust, Good as Gold, powder and Sucker Punch. */
class MechanicsAdvisorTest {
    private fun known(id: String, ability: String, item: String?, vararg moves: String) = TheirMon(
        id, Belief(id, listOf(Weighted(SetGuess(id, item, ability, Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), false), 1.0)), moves.map { MoveGuess(it, 1.0, true) }, emptyList(), false),
        100.0, TheirSpeedState(), firstTurnOut = true,
    )
    private fun view(a: MyMon, b: MyMon?, x: TheirMon, y: TheirMon?) = BattleView(listOf(a, b), listOf(x, y), emptyList(), FieldState(doubles = true), 1)
    private fun ideas(v: BattleView) = DefaultBattleEngine(data, usage).turnIdeas(v, limit = 10_000)
    private val chomp = known("garchomp", "roughskin", null, "earthquake", "dragonclaw")

    @Test fun aChoiceHolderIsNeverToldToProtect() {
        val scarf = slot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect")
        val all = ideas(view(my(scarf), my(incineroar), chomp, null))
        assertTrue(all.isNotEmpty())
        assertTrue(all.none { idea -> idea.actions.any { it is Action.UseMove && it.user == 0 && it.moveId == "protect" } })
        // Without the Choice item it may.
        assertTrue(ideas(view(my(garchomp), my(incineroar), chomp, null)).any { idea -> idea.actions.any { it is Action.UseMove && it.user == 0 && it.moveId == "protect" } })
    }

    @Test fun fakeOutDoesNotCountIntoACovertCloak() {
        val cloaked = known("garchomp", "roughskin", "covertcloak", "earthquake", "dragonclaw")
        val lines = ideas(view(my(incineroar, firstTurnOut = true), my(garchomp), cloaked, null)).flatMap { it.reasons }
        assertTrue(lines.none { it.text.startsWith("Fake Out on ") })
        assertTrue(ideas(view(my(incineroar, firstTurnOut = true), my(garchomp), chomp, null)).flatMap { it.reasons }.any { it.text.startsWith("Fake Out on ") })
    }

    @Test fun goodAsGoldAndPowderStopMyStatusMoves() {
        val gold = known("gholdengo", "goodasgold", null, "makeitrain", "shadowball")
        val whimsi = slot("whimsicott", "infiltrator", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "taunt", "encore", "moonblast", "protect")
        val lines = ideas(view(my(whimsi), null, gold, null)).flatMap { it.reasons }.map { it.text }
        assertTrue(lines.toString(), lines.any { it == "Taunt fails on Gholdengo: Good as Gold blocks status moves" || it == "Encore fails on Gholdengo: Good as Gold blocks status moves" })
        val venusaur = slot("venusaur", "chlorophyll", "focussash", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "sleeppowder", "gigadrain", "sludgebomb", "protect")
        val rilla = known("rillaboom", "grassysurge", null, "woodhammer", "grassyglide")
        val powder = ideas(view(my(venusaur), null, rilla, null)).flatMap { it.reasons }.map { it.text }
        assertTrue(powder.toString(), "Sleep Powder fails on Rillaboom: Grass types ignore powder moves" in powder)
    }

    @Test fun suckerPunchFailsOnAFoeWithNoAttack() {
        val ambit = slot("kingambit", "defiant", "blackglasses", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "suckerpunch", "protect")
        val support = known("farigiraf", "cudchew", null, "trickroom", "protect")
        val lines = ideas(view(my(ambit), null, support, null)).flatMap { it.reasons }.map { it.text }
        assertTrue(lines.toString(), "Sucker Punch fails on Farigiraf: it isn't attacking" in lines)
    }
}
