package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterScreenTest {
    private val data = RealData.data
    private val roster = attackerRoster(data, calcRoster(data))
    private val teams = listOf(teamOf(weavileSlot).copy(id = "a", name = "A"), teamOf(snorlaxSlot).copy(id = "b", name = "B"))

    @Test fun stateDefaultsToTheFirstTeamAndFollowsTheChoice() {
        val s = buildCounterState(data, "garchomp", teams, teamId = null, doubles = true, roster = roster)
        assertEquals("a", s.team!!.id)
        assertEquals(listOf("weavile"), s.rows.map { it.species.id })
        assertEquals("b", buildCounterState(data, "garchomp", teams, "b", true, roster).team!!.id)
        val none = buildCounterState(data, "notamon", teams, null, true, roster)
        assertNull(none.threat)
        assertTrue(none.rows.isEmpty())
    }

    @Test fun linesReadPlainly() {
        val row = buildCounterState(data, "garchomp", teams, null, true, roster).rows.single()
        assertTrue(dealtLine(row.dealt).startsWith("Triple Axel: "))
        assertTrue(dealtLine(row.dealt).endsWith(" · OHKO"))
        assertTrue(takenLine(row.taken).startsWith("Takes "))
        assertEquals("No damaging move it can use", dealtLine(null))
        assertEquals("Takes no damage", takenLine(null))
    }

    /** [Hit.ko] is the first use with any KO chance; [Hit.uses] the first with at least 50%. The line names both when they differ. */
    @Test fun koAndLikelyKoReadApart() {
        assertEquals("OHKO", koWords(KoResult(1, 1.0), 1))
        assertEquals("60.0% OHKO", koWords(KoResult(1, 0.6), 1))
        assertEquals("7.8% 2HKO · likely KO in 3 uses", koWords(KoResult(2, 0.078), 3))
        assertEquals("1.0% OHKO · likely KO in 2 uses", koWords(KoResult(1, 0.01), 2))
        assertEquals("7.8% 4HKO · no likely KO in 5 uses", koWords(KoResult(4, 0.078), null))
        assertEquals("No KO in 5 uses", koWords(null, null))
    }
}
