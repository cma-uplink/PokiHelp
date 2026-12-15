package app.pokihelp.core.domain.replay

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.data.pro.Reveal
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.pro.BattleEngines
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.core.domain.pro.itemShares
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReplayInsightsTest {
    private val data = RealData.data
    private val json = File("src/test/resources/replay/synthetic_doubles.json").readText()
    private val engine = BattleEngines.create(data, ProFixtures.usage)

    @Test fun theirSetsKeepWhatTheLogShowed() {
        val sets = theirSets(parseReplay(json, data, 0)!!, engine.inference, data, null)
        assertEquals(6, sets.size)
        assertEquals(4, sets.count { it.belief != null }) // brought ones first, with a belief
        assertTrue(sets.take(4).all { it.mon.brought })
        val gambit = sets.first { it.mon.speciesId == "kingambit" }
        // Air Balloon isn't in this usage list: it reads as "Other item", and the listed Black Glasses are ruled out.
        assertTrue(gambit.belief!!.itemShares().none { it.value == "blackglasses" && it.p > 0.01 })
        assertTrue(gambit.belief!!.observations.any { it == Observation.MoveSeen("kowtowcleave") })
        assertTrue(gambit.rest.toString(), gambit.rest.none { it.startsWith("Item:") || it.startsWith("Ability:") }) // both were seen
        assertTrue(gambit.rest.toString(), gambit.rest.any { it.startsWith("Moves: ") && "Protect" in it })
        assertTrue(gambit.rest.toString(), gambit.rest.last().startsWith("Most likely build"))
        assertTrue(theirSets(parseReplay(json, data, null)!!, engine.inference, data, null).isEmpty())
    }

    @Test fun itemClauseAndOneMegaReachTheOthers() {
        val incin = theirSets(parseReplay(json, data, 1)!!, engine.inference, data, null).first { it.mon.speciesId == "incineroar" }.belief!!
        assertTrue(incin.observations.any { it == Observation.ItemTaken("charizarditey") })
        assertTrue(incin.observations.any { it == Observation.MegaElsewhere })
    }

    @Test fun aLinkedTeamAddsOrderFactsOnly() {
        val r = parseReplay(json, data, 0)!!
        val whim = ProFixtures.slot("whimsicott", "prankster", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "moonblast")
        val team = Team("t", "Mine", listOf(whim))
        val gambit = theirSets(r, engine.inference, data, team).first { it.mon.speciesId == "kingambit" }.belief!!
        assertEquals(1, gambit.observations.count { it is Observation.Order })
        assertTrue(gambit.observations.none { it is Observation.TookHit || it is Observation.DealtHit })
        assertEquals(whim, slotFor(team, r.mons.first { it.side == 0 && it.speciesId == "whimsicott" }, data))
    }

    @Test fun theMatchTimeIsTheBattleThenTheUploadThenNow() {
        val r = parseReplay(json, data, 0)!!
        assertEquals(1_800_000_000_000L, replayMatchRecord(r, "x", null, now = 5)!!.at)
        assertEquals(1_800_000_300_000L, replayMatchRecord(r.copy(startedAt = 0), "x", null, now = 5)!!.at)
        assertEquals(5L, replayMatchRecord(r.copy(startedAt = 0, uploadedAt = 0), "x", null, now = 5)!!.at) // never 1970
    }

    @Test fun matchRecordFromTheChosenSide() {
        val r = parseReplay(json, data, 0)!!
        val team = Team("t1", "Rain", List(6) { ProFixtures.kingambit })
        val m = replayMatchRecord(r, "id-1", team)!!
        assertEquals("id-1", m.id)
        assertEquals(BattleFormat.DOUBLES, m.format)
        assertEquals(MatchResult.WIN, m.result)
        assertEquals("t1", m.teamId); assertEquals("Rain", m.teamName); assertEquals(teamHash(team.slots), m.teamHash)
        assertEquals(setOf("whimsicott", "charizard", "rillaboom", "incineroar"), m.myBrought.toSet())
        assertEquals(setOf("whimsicott", "charizard"), m.myLeads.toSet())
        assertEquals(listOf("pelipper", "talonflame", "indeedeef", "hatterene", "sneasler", "kingambit"), m.oppPreview)
        assertEquals(setOf("pelipper", "sneasler"), m.oppLeads.toSet())
        assertEquals(Reveal("kingambit", "airballoon", "defiant", listOf("suckerpunch", "knockoff", "kowtowcleave")), m.reveals.first { it.speciesId == "kingambit" })
        assertNull(m.rating) // the fixture has no rating lines
        assertEquals(MatchSource.REPLAY, m.source)
        assertEquals(r.id, m.replayId)
        assertEquals("", m.oppName) // never filled from the replay
        assertEquals(MatchResult.LOSS, replayMatchRecord(parseReplay(json, data, 1)!!, "x", null)!!.result)
        assertNull(replayMatchRecord(parseReplay(json, data, null)!!, "x", null))
        assertNull(replayMatchRecord(r.copy(winner = null), "x", null)) // no result yet
        assertEquals(MatchResult.TIE, replayMatchRecord(r.copy(winner = null, tie = true), "x", null)!!.result)
    }
}
