package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reasons name a Pokémon as it fights: Garchomp and Mega Garchomp Z are two foes (pair judge plan, Task 4 follow-up). */
class BattleNamesTest {
    private val chomp = MetaBrainFixture.usualSets.getValue("garchomp")
    private val mega = chomp.copy(item = data.species.first { it.name == "Garchomp-Mega-Z" }.megaItem)

    @Test fun aMegaIsNamedByItsForm() {
        assertEquals("Mega Garchomp Z", memberFacts(data, mega)!!.name)
        assertEquals("Garchomp", memberFacts(data, chomp.copy(item = "choicescarf"))!!.name)
        assertEquals("Mega Garchomp Z", battleName(data, mega))
        assertEquals("", battleName(data, app.pokihelp.core.data.TeamSlot()))
    }

    @Test fun beatsAndLosesLinesNameTheMega() {
        val brain = MetaBrainFixture.brainAt(20)
        val foes = brain.threats.filter { it.isMega }
        assertTrue(foes.size >= 3)
        val lines = foes.flatMap { th -> MetaBrainFixture.usualSets.values.take(60).mapNotNull { s -> beatsLine(brain, memberFacts(data, s)!!, th, false)?.let { th to it } } }
        assertTrue(lines.isNotEmpty())
        lines.forEach { (th, l) -> assertTrue(l, l.startsWith("Beats their ${th.name}: ") && th.name.startsWith("Mega ")) }
    }

    /** "Switches into X, beats it" says so when one of X's common sets turns it round, in the words of a "Beats their X" line. */
    @Test fun aSwitchInNamesTheSetThatTurnsIt() {
        val brain = MetaBrainFixture.brainAt(20)
        val me = MetaBrainFixture.usualSets.values.mapNotNull { memberFacts(data, it) }
        val foe = brain.threats.filter { it.foeSets.size > 1 }
        val notes = foe.flatMap { th -> me.map { m -> Triple(th, m, exceptNote(data, m, th, true, false)) } }
        assertTrue(notes.any { "; not if it holds " in it.third })
        val hit = DuelHit("earthquake", 1, 100.0, 0)
        val p = Pivot(me[0], 20.0, 1.0, null, false, SwitchSafety.SAFE, null, hit, true, "; not if it holds Choice Scarf (28% of sets)")
        assertEquals("${me[0].name} takes 20%, beats it: OHKO with Earthquake; not if it holds Choice Scarf (28% of sets)", pivotPhrase(data, p))
    }
}
