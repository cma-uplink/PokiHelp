package app.pokihelp.core.domain.pro.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StubMassCalcTest {
    private val data = RealData.data
    private val threats = threatSets(parseUsageFile(File("src/test/resources/meta/sample_usage.json").readText()).doubles!!, data, 10)
    private val mine = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "protect", null))

    @Test fun oneRowPerThreatInOrderBothWays() {
        val rows = StubMassCalc.run(data, mine, threats, MassOptions(doubles = true))
        assertEquals(threats.map { it.mon.id }, rows.map { it.threat.mon.id })
        val incin = rows.first { it.threat.mon.id == "incineroar" }
        assertTrue(incin.myHit!!.maxPercent >= incin.myHit!!.minPercent)
        assertNotNull(incin.theirHit)
        assertEquals(rows, StubMassCalc.run(data, mine, threats, MassOptions(doubles = true))) // deterministic
    }

    @Test fun abilityIntimidateOnlyWhenAskedAndDropsApply() {
        val plain = StubMassCalc.run(data, mine, threats, MassOptions(doubles = true)).first { it.threat.mon.id == "incineroar" }
        val with = StubMassCalc.run(data, mine, threats, MassOptions(doubles = true, abilityIntimidate = true)).first { it.threat.mon.id == "incineroar" }
        assertTrue(plain.myHit!!.maxPercent > with.myHit!!.maxPercent)
        val dropped = StubMassCalc.run(data, mine, threats, MassOptions(doubles = true, myAtkDrop = true)).first { it.threat.mon.id == "incineroar" }
        assertTrue(plain.myHit!!.maxPercent > dropped.myHit!!.maxPercent)
    }

    @Test fun speedComparesScarfAndOrder() {
        val row = StubMassCalc.run(data, mine, threats, MassOptions(doubles = true)).first { it.threat.mon.id == "incineroar" }
        assertTrue(row.speed.mine > row.speed.theirs)
        assertEquals(app.pokihelp.feature.speed.Order.FIRST, row.speed.order)
    }
}
