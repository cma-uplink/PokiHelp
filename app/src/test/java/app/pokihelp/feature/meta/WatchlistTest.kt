package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.WeaknessDetail
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.core.designsystem.components.StatusTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchlistTest {
    private val data = RealData.data

    private fun chomp(rank: Int = 1, usage: Double = 0.3, prev: Double? = usage) = mon(
        "garchomp", rank, usage, prevUsage = prev, items = listOf(Share("choicescarf", 1.0)), abilities = listOf(Share("roughskin", 1.0)),
        moves = listOf(Share("earthquake", 1.0), Share("dragonclaw", 0.9), Share("rockslide", 0.8), Share("protect", 0.7)),
        spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 1.0)),
    )

    private fun candidate(id: String, usage: Double, delta: Double, kind: Mover? = null): WatchCandidate {
        val m = mon(id, 1, usage)
        return WatchCandidate(ThreatSet(m, TeamSlot(id), id), kind, delta)
    }

    @Test fun candidatesAreRisingAndNewMoversThenTheTop12EachOnce() {
        val f = format(
            chomp(1, 0.40, prev = 0.30),                                   // rising and top 12: listed once, as rising
            mon("rillaboom", 2, 0.35, prevUsage = 0.40),                   // falling, but top 12
            mon("kingambit", 20, 0.05, prevUsage = null),                 // new
            mon("notapokemon", 3, 0.3, prevUsage = 0.1),                  // not in the data
        )
        val c = watchCandidates(f, data)
        assertEquals(listOf("garchomp", "kingambit", "rillaboom"), c.map { it.id })
        assertEquals(listOf(Mover.RISING, Mover.NEW, null), c.map { it.kind })
    }

    @Test fun onlyThreatsWithOneAnswerOrFewerStayAndRisersComeFirst() {
        val a = candidate("a", 0.10, 0.04, Mover.RISING)
        val b = candidate("b", 0.40, 0.0)
        val c = candidate("c", 0.30, 0.0)
        val d = candidate("d", 0.20, 0.02, Mover.RISING)
        val e = candidate("e", 0.50, 0.0)
        val answers = mapOf(
            "a" to listOf(WatchAnswer(0, "X", Matchup.WINS)),
            "b" to emptyList(),
            "c" to listOf(WatchAnswer(0, "X", Matchup.SPEED_TIE), WatchAnswer(1, "Y", Matchup.SPEED_TIE)), // 0.5 + 0.5 = 1
            "d" to listOf(WatchAnswer(0, "X", Matchup.WINS), WatchAnswer(1, "Y", Matchup.SPEED_TIE)),     // 1.5: answered
            "e" to listOf(WatchAnswer(0, "X", Matchup.WINS), WatchAnswer(1, "Y", Matchup.WINS)),
        )
        val rows = watchlist(listOf(a, b, c, d, e), { answers.getValue(it.id) })
        assertEquals(listOf("a", "b", "c"), rows.map { it.candidate.id })
    }

    @Test fun atMostTenRows() {
        val many = (1..15).map { candidate("m$it", it / 100.0, 0.0) }
        assertEquals(10, watchlist(many, { emptyList() }).size)
        assertEquals("m15", watchlist(many, { emptyList() }).first().candidate.id) // most used first when nothing rose
    }

    @Test fun answerWords() {
        assertEquals("No answer" to StatusTone.BAD, answerText(emptyList()))
        assertEquals("1 answer: Rotom-Wash" to StatusTone.WARN, answerText(listOf(WatchAnswer(0, "Rotom-Wash", Matchup.WINS))))
        assertEquals("Speed tie: Garchomp" to StatusTone.WARN, answerText(listOf(WatchAnswer(0, "Garchomp", Matchup.SPEED_TIE))))
        assertEquals("Speed ties: A, B", answerText(listOf(WatchAnswer(0, "A", Matchup.SPEED_TIE), WatchAnswer(1, "B", Matchup.SPEED_TIE))).first)
    }

    @Test fun anEmptyTeamHasNoAnswersAndTheMirrorTiesOrWins() {
        val slot = topSet(chomp(), data)!!
        assertTrue(answersTo(data, List(6) { TeamSlot() }, slot, doubles = true).isEmpty())
        // The same Garchomp on my side: same Speed and the same best hit each way, so it ties (or wins on a better roll).
        val mirror = answersTo(data, listOf(slot) + List(5) { TeamSlot() }, slot, doubles = true)
        assertEquals(1, mirror.size)
        assertEquals(0, mirror[0].slot)
        assertTrue(mirror[0].matchup != Matchup.LOSES)
    }

    @Test fun aSlowFrailMemberIsNoAnswer() {
        val threat = topSet(chomp(), data)!!
        val weak = TeamSlot("pikachu", "static", null, Nature.HARDY, Stats.ZERO, listOf("thunderbolt", null, null, null))
        assertTrue(answersTo(data, listOf(weak), threat, doubles = true).isEmpty()) // Ground immunity to its only move; dies to Earthquake
    }

    @Test fun stabTypesComeFromTheTopTwoDamagingMoves() {
        val threat = ThreatSet(chomp(), topSet(chomp(), data)!!, "Garchomp")
        assertEquals(listOf("Ground", "Dragon"), stabTypes(data, threat))
    }

    /** Counts weakness calls; the team is weak to Dragon only. */
    private class CountingBrain(base: TeamBrain, val weak: List<String>) : TeamBrain by base {
        val calls = mutableListOf<String>()
        override fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit): WeaknessDetail {
            calls += type
            return WeaknessDetail(type, weak, emptyList(), emptyList(), app.pokihelp.core.domain.brain.WeaknessFixes(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
        }
    }

    @Test fun fixesAskTheBrainOnlyForWeakStabTypes() {
        val threat = ThreatSet(chomp(), topSet(chomp(), data)!!, "Garchomp")
        val stub = StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))
        val dragonOnly = CountingBrain(stub, listOf("Dragon"))
        val groups = watchFixes(dragonOnly, data, List(6) { TeamSlot() }, threat)
        assertEquals(listOf("Dragon"), groups.map { it.type })
        assertEquals(listOf("Ground", "Dragon"), dragonOnly.calls) // the first call says which types are weak

        val neither = CountingBrain(stub, listOf("Ice"))
        assertTrue(watchFixes(neither, data, List(6) { TeamSlot() }, threat).isEmpty())
        assertEquals(listOf("Ground"), neither.calls) // Dragon is not weak, so it is never asked
    }

    @Test fun rowsAreNewOnlyWhenANewerFileBroughtThem() {
        val rows = listOf("a", "b").map { WatchRow(candidate(it, 0.1, 0.0), emptyList()) }
        assertEquals(emptySet<String>(), newRowIds(rows, 2, null, emptySet()))   // first look: nothing is new
        assertEquals(emptySet<String>(), newRowIds(rows, 2, 2, setOf("a")))      // same file
        assertEquals(setOf("b"), newRowIds(rows, 3, 2, setOf("a")))              // newer file brought b
    }
}
