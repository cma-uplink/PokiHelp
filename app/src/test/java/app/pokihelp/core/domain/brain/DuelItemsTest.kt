package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.Matchup
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Focus Sash and resist Berries work once, on either side of every duel (pair judge plan, Task 4 follow-up). */
class DuelItemsTest {
    private val top50 = MetaBrainFixture.brainAt(50)
    private fun usual(id: String): TeamSlot = MetaBrainFixture.usualSets.getValue(id)
    private fun m(s: TeamSlot): Member = memberFacts(data, s)!!

    private val lucario = m(mon("lucario", "closecombat", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))

    /** A foe with one set, as Whimsicott is on the ladder: its Sash counts as mine does. */
    @Test fun aFoeWithOneSetUsesItsItemOnce() {
        fun uses(item: String) = bestDuelHit(data, lucario, m(usual("kingambit").copy(item = item)), true)!!.uses
        assertEquals(1, uses("blackglasses"))
        assertEquals("one hit never gets past a Sash", 2, uses("focussash"))
        assertEquals("a Berry halves one hit, not every one", 2, uses("chopleberry"))
    }

    @Test fun severalHitsBreakASash() {
        val maushold = m(mon("maushold", "populationbomb", item = "widelens", ability = "technician", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))
        assertEquals(1, bestDuelHit(data, maushold, m(usual("garchomp").copy(item = "focussash")), true)!!.uses)
    }

    /** The scored Top 50: no foe with a Sash falls to one single hit, whatever hits it. */
    @Test fun noScoredFoeLosesItsSash() {
        val sashes = top50.threats.filter { it.slot.item == "focussash" }
        assertTrue("some run one", sashes.any { it.foeSets.size < 2 })
        val one = sashes.flatMap { th -> MetaBrainFixture.usualSets.values.take(60).mapNotNull { s -> bestDuelHit(data, m(s), th, true) } }.filter { it.uses == 1 }
        one.forEach { h -> assertTrue(h.moveId, h.moveId !in listOf("closecombat", "moonblast", "earthquake", "flareblitz")) }
    }

    /** MetaProof's tournament sets go through the same duels. */
    @Test fun tournamentSetsUseTheirItemsOnce() {
        val foes = top50.metaProof!!.foes.filter { it.slot.item == "focussash" }
        assertTrue(foes.isNotEmpty())
        val hits = foes.flatMap { th -> MetaBrainFixture.usualSets.values.take(60).mapNotNull { s ->
            val me = m(s)
            val with = duel(data, me, th, true)
            // Knock Off hits harder because the Sash is held, so taking the Sash away says nothing about it.
            if (with.mine?.sashed == true && with.mine?.moveId != "knockoff") duel(data, me, m(th.slot.copy(item = null)), true).mine!!.uses to DuelCache().cells(data, me, th, true) to with else null
        } }
        assertTrue("a Sash matters somewhere", hits.isNotEmpty())
        hits.forEach { (a, d) ->
            assertEquals("it would fall to one hit", 1, a.first)
            assertArrayEquals(doubleArrayOf(d.value, d.trValue), a.second, 0.0)
        }
    }

    private val hit = DuelHit("earthquake", 2, 100.0, 0, sashed = true)
    private val sasher = m(mon("basculegionf", "wavecrash", "shadowball", item = "focussash", ability = "adaptability", sp = Stats(2, 32, 0, 0, 0, 32)))
    private val slow = m(mon("kingambit", "kowtowcleave", item = "blackglasses", sp = Stats(32, 32, 0, 0, 0, 0)))

    /** Moving first with Wave Crash costs it HP, so its Sash is gone when the answer comes. */
    @Test fun itsOwnRecoilBreaksItsSash() {
        val crash = duelOf(slow, sasher, hit, DuelHit("wavecrash", 2, 80.0, 0))
        assertEquals(Matchup.WINS, crash.matchup)
        assertEquals("moving last it takes the hit at full HP, then hits back once", Matchup.WINS, crash.trMatchup)
        val ball = duelOf(slow, sasher, hit, DuelHit("shadowball", 2, 80.0, 0))
        assertEquals("no recoil, and it moves first", Matchup.LOSES, ball.matchup)
        assertEquals("one hit is enough: it never needs the Sash", Matchup.LOSES, duelOf(slow, sasher, hit, DuelHit("wavecrash", 1, 180.0, 0)).trMatchup)
        assertEquals("the same from its own side", Matchup.LOSES, duelOf(sasher, slow, DuelHit("wavecrash", 2, 80.0, 0), hit).matchup)
    }

    @Test fun roughSkinAndSandBreakItsSash() {
        val chomp = m(mon("garchomp", "earthquake", ability = "roughskin", sp = Stats(32, 32, 0, 0, 0, 0)))
        val fast = m(mon("weavile", "tripleaxel", "knockoff", "icywind", item = "focussash", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32)))
        assertEquals("a contact move into Rough Skin", Matchup.WINS, duelOf(chomp, fast, hit, DuelHit("knockoff", 2, 80.0, 0)).matchup)
        assertEquals("no contact", Matchup.LOSES, duelOf(chomp, fast, hit, DuelHit("icywind", 2, 80.0, 0)).matchup)
        assertEquals("sand after its first move", Matchup.WINS, duelOf(slow, fast, hit, DuelHit("icywind", 2, 80.0, 0), teamWeather = Weather.SAND).matchup)
        assertEquals(Matchup.LOSES, duelOf(slow, fast, hit, DuelHit("icywind", 2, 80.0, 0)).matchup)
    }
}
