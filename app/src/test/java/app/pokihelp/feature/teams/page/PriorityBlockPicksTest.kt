package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.memberFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Fits my team" reasons name priority blockers (owner 2026-12-26). */
class PriorityBlockPicksTest {
    private val data = RealData.data
    private fun m(id: String, ability: String, vararg moves: String) = memberFacts(data, TeamSlot(id, ability, moves = moves.toList() + List(4 - moves.size) { null }))!!

    @Test fun armorTailSaysWhatItDoesForBothInDoubles() {
        val giraf = m("farigiraf", "armortail", "trickroom", "psychic")
        assertEquals("Armor Tail: blocks foe Fake Out and priority for both", guardReason(data, giraf, doubles = true)?.text)
        assertNull(guardReason(data, giraf, doubles = false))
        assertNull(guardReason(data, m("garchomp", "roughskin", "earthquake"), doubles = true))
    }

    @Test fun fakeOutBesideYourPsychicSurgeSaysItFails() {
        val roar = m("incineroar", "intimidate", "fakeout", "flareblitz")
        val need = Reason("fakeout", "Adds Fake Out", 5.0, Tone.GOOD)
        assertEquals("Brings Fake Out", needMet(need, roar, listOf(m("garchomp", "roughskin", "earthquake")), data)?.text)
        assertEquals("Brings Fake Out, but your Psychic Terrain stops it on grounded foes",
            needMet(need, roar, listOf(m("indeedeef", "psychicsurge", "followme")), data)?.text)
    }
}
