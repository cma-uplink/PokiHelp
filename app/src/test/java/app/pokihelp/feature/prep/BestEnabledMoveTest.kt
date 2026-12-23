package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BestEnabledMoveTest {
    private val data = RealData.data
    private val threat = ThreatSet(MetaFixtures.mon("incineroar", 1, 0.3), TeamSlot(speciesId = "incineroar"), "Incineroar")

    private fun row(move: String?, max: Double) = MassRow(
        threat, move?.let { CalcCell(it, max - 10, max, null, "", VerdictKind.entries.first()) }, null, SpeedCompare(100, 90, Order.FIRST),
    )

    @Test fun theEnabledMoveThatHitsHardestWins() {
        val rows = listOf(row("earthquake", 80.0), row("dragonclaw", 95.0), row("stoneedge", 70.0))
        assertEquals("dragonclaw", bestEnabledMove(rows, setOf("earthquake", "dragonclaw", "stoneedge"))!!.myHit!!.moveId)
        assertEquals("earthquake", bestEnabledMove(rows, setOf("earthquake", "stoneedge"))!!.myHit!!.moveId)
    }

    @Test fun aTieGoesToTheEarlierMove() {
        val rows = listOf(row("earthquake", 80.0), row("dragonclaw", 80.0))
        assertEquals("earthquake", bestEnabledMove(rows, setOf("earthquake", "dragonclaw"))!!.myHit!!.moveId)
        assertEquals("dragonclaw", bestEnabledMove(rows, setOf("dragonclaw"))!!.myHit!!.moveId)
    }

    @Test fun oneMoveIsItsOwnBestAndNoEnabledHitIsNull() {
        assertEquals("earthquake", bestEnabledMove(listOf(row("earthquake", 50.0)), setOf("earthquake"))!!.myHit!!.moveId)
        assertNull(bestEnabledMove(listOf(row(null, 0.0)), setOf("earthquake")))
        assertNull(bestEnabledMove(emptyList(), setOf("earthquake")))
    }

    @Test fun theLastEnabledMoveCannotBeSwitchedOff() {
        assertEquals(setOf("earthquake"), toggleMove(setOf("earthquake"), "earthquake"))
        assertEquals(setOf("earthquake"), toggleMove(setOf("earthquake", "dragonclaw"), "dragonclaw"))
        assertEquals(setOf("earthquake", "dragonclaw"), toggleMove(setOf("earthquake"), "dragonclaw"))
    }

    @Test fun rowsMergePerThreatAndAThreatNoEnabledMoveHitsKeepsNoHit() {
        val perMove = mapOf("earthquake" to listOf(row("earthquake", 60.0)), "dragonclaw" to listOf(row("dragonclaw", 90.0)))
        val moves = listOf("earthquake", "dragonclaw")
        assertEquals("dragonclaw", mergeMoveRows(perMove, moves, moves.toSet()).single().myHit!!.moveId)
        assertEquals("earthquake", mergeMoveRows(perMove, moves, setOf("earthquake")).single().myHit!!.moveId)
        assertNull(mergeMoveRows(mapOf("" to listOf(row(null, 0.0))), listOf(""), setOf("")).single().myHit)
    }

    @Test fun aCalcStartCarriesTheLiveSetMoves() {
        val live = MetaFixtures.format(MetaFixtures.mon(
            "garchomp", 1, 0.4,
            moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.8), Share("stoneedge", 0.7), Share("protect", 0.6)),
        ))
        val set = prepSetFromCalc(data, defaultInputs(data), live)
        assertEquals("earthquake", set.slot.moves.first())
        assertTrue(set.slot.moves.filterNotNull().containsAll(listOf("dragonclaw", "stoneedge")))
        val moves = slotMoves(data, set.slot)
        assertTrue("more than the calc's one move: $moves", moves.size >= 3)
        assertEquals("From your calc", set.source)
        assertTrue(set.fromUsage)
    }

    // Final review M5: the Optimizer starts from the same prepSetFromCalc (rememberPrepStart, no usage format), so its slot now
    // carries the calc attacker's own set moves, the calc's move first, where it used to hold only that one move.
    @Test fun theOptimizerStartCarriesTheCalcAttackersOwnSet() {
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", app.pokihelp.core.domain.Nature.JOLLY, app.pokihelp.core.data.Stats(0, 32, 0, 0, 2, 32), listOf("dragonclaw", "earthquake", "stoneedge", "protect"))
        val side = app.pokihelp.feature.calc.calcAttackerFromSlot(data, slot)!!.copy(moveId = "earthquake")
        val set = prepSetFromCalc(data, defaultInputs(data).copy(attacker = side))
        assertEquals(listOf("earthquake", "dragonclaw", "stoneedge", "protect"), set.slot.moves)
        assertEquals("From your calc", set.source)
        assertTrue(!set.fromUsage && !set.plain && set.team == null)
        // No set of its own and no usage format: only the calc's one move, as before.
        val bare = prepSetFromCalc(data, defaultInputs(data))
        assertEquals(1, bare.slot.moves.filterNotNull().size)
    }

    @Test fun anotherPokemonStartsFromItsLiveSetElseAPlainBuild() {
        val live = BestUsage(MetaFixtures.format(MetaFixtures.mon("garchomp", 1, 0.4, moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.8)))), "Smogon")
        val set = prepSetFromSpecies(data, "garchomp", live)!!
        assertTrue("dragonclaw" in set.slot.moves)
        val plain = prepSetFromSpecies(data, "incineroar", live)!!
        assertTrue(plain.plain)
        assertEquals("Plain build (no usage data for Incineroar)", plainBuildLine("Incineroar"))
        assertEquals("Smogon · Nov 2026", smogonSetLine(live))
        assertTrue(set.fromUsage && !set.plain)
        assertTrue(slotMoves(data, plain.slot).isNotEmpty())
    }

    @Test fun aPokemonWithNoDamagingMovesHasNoMovesToToggle() {
        val slot = TeamSlot(speciesId = "garchomp", moves = listOf("protect", null, null, null))
        assertTrue(slotMoves(data, slot).isEmpty())
    }
}

class AwaitPickedUsageTest {
    private fun best(live: Boolean, withId: Boolean): BestUsage {
        val mons = if (withId) arrayOf(MetaFixtures.mon("garchomp", 1, 0.4, moves = listOf(Share("earthquake", 0.9)))) else arrayOf(MetaFixtures.mon("incineroar", 1, 0.4))
        return BestUsage(MetaFixtures.format(*mons), "Smogon", updated = if (live) "2026-12-22" else null)
    }

    @Test fun waitsForTheLateEmitAfterTheLoadReturns() = kotlinx.coroutines.runBlocking {
        val flow = kotlinx.coroutines.flow.flow { emit(best(false, false)); kotlinx.coroutines.delay(150); emit(best(true, true)) }
        val logs = ArrayList<String>()
        val got = awaitPickedUsage("garchomp", flow, { }, 2000) { m, _ -> logs += m }
        assertTrue(got!!.live)
        assertTrue(logs.isEmpty())
    }

    @Test fun aSmogonSetNeverEndsTheWaitForTheLiveOne() = kotlinx.coroutines.runBlocking {
        val flow = kotlinx.coroutines.flow.flow { emit(best(false, true)); kotlinx.coroutines.delay(1000); emit(best(true, true)) }
        val got = awaitPickedUsage("garchomp", flow, { kotlinx.coroutines.delay(900) }, 3000) { _, _ -> }
        assertTrue("expected live", got!!.live)
    }

    @Test fun aFailedLoadLogsAndKeepsWhatThereIs() = kotlinx.coroutines.runBlocking {
        val logs = ArrayList<String>()
        val got = awaitPickedUsage("garchomp", kotlinx.coroutines.flow.flowOf(best(false, false)), { error("offline") }, 2000) { m, _ -> logs += m }
        assertTrue(!got!!.live)
        assertEquals(1, logs.size)
    }

    @Test fun aHungLoadGivesUpAndLogs() = kotlinx.coroutines.runBlocking {
        val logs = ArrayList<String>()
        val got = awaitPickedUsage("garchomp", kotlinx.coroutines.flow.flowOf(best(false, false)), { kotlinx.coroutines.awaitCancellation() }, 200) { m, _ -> logs += m }
        assertTrue(!got!!.live)
        assertEquals(1, logs.size)
    }

    @Test fun theRowNamesTheMoveBehindItsShownDamage() {
        val t = ThreatSet(MetaFixtures.mon("incineroar", 1, 0.3), TeamSlot(speciesId = "incineroar"), "Incineroar")
        fun r(m: String, max: Double) = MassRow(t, CalcCell(m, 0.0, max, null, "", VerdictKind.OHKO), null, SpeedCompare(1, 1, Order.TIE))
        val row = mergeMoveRows(mapOf("a" to listOf(r("a", 10.0)), "b" to listOf(r("b", 20.0))), listOf("a", "b"), setOf("a", "b")).single()
        assertEquals("b", row.myHit!!.moveId)
        assertEquals(20.0, row.myHit!!.maxPercent, 0.0)
    }
}
