package app.pokihelp.feature.drills

import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.domain.drills.DrillMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Review M1: a run keeps the source its drills were drawn from, so live sets arriving mid-run never relabel Smogon questions. */
class DrillRunSourceTest {
    private val smogon = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon", url = "https://www.smogon.com/stats/")
    private val live = BestUsage(format(mon("garchomp", 1, 0.0)).copy(rankOnly = true), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)

    @Test fun aRunIsLabelledByTheSourceItStartedWith() {
        val run = DrillRun(DrillMode.SPEED, false, 0, emptyList(), source = runSourceOf(smogon))
        val label = drillLabelSource(run, live) // the top 40's live sets arrived after Start
        assertEquals("Smogon", label!!.label)
        assertTrue(label.text.startsWith("Smogon · "))
        assertEquals("Reg M-D", label.regulation)
        assertTrue(drillLabelSource(null, live)!!.text.startsWith(BATTLE_DATA_CREDIT)) // no run: what the next run would use
        assertNull(drillLabelSource(null, live)!!.regulation) // live data has no regulation to compare
        assertNull(drillLabelSource(DrillRun(DrillMode.SPEED, false, 0, emptyList()), live)) // started with no usage at all
        assertNull(runSourceOf(null))
        assertNull(runSourceOf(BestUsage(null, "Smogon")))
    }

    @Test fun theSourceSurvivesTheSavedRun() {
        val run = DrillRun(DrillMode.SPEED, true, 5, emptyList(), source = runSourceOf(live))
        assertEquals(run, GameJson.decodeFromString(DrillRun.serializer(), GameJson.encodeToString(DrillRun.serializer(), run)))
        // A run saved before the source was kept still reads.
        val old = """{"mode":"SPEED","daily":true,"day":5,"drills":[]}"""
        assertNull(GameJson.decodeFromString(DrillRun.serializer(), old).source)
    }
}
