package app.pokihelp.core.domain

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.SpreadShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetaSpeedTest {
    private val data = RealData.data

    // Garchomp 102 base, Jolly 32 Spe -> 169; Rillaboom 85, Adamant 0 Spe -> 105; Incineroar 60, Careful -> 80.
    private val doubles = format(
        mon("garchomp", 1, 0.40, spreads = listOf(SpreadShare("Adamant:2/32/0/0/0/32", 0.2), SpreadShare("Jolly:0/32/0/0/2/32", 0.5))),
        mon("rillaboom", 2, 0.30, spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 0.6))),
        mon("incineroar", 3, 0.25, spreads = listOf(SpreadShare("Careful:32/0/32/0/2/0", 0.7))),
    )
    private val usage = usageFile(doubles = doubles)

    @Test fun splitsTheTopIntoOutspeedsTiesAndOutspedBy() {
        val r = MetaSpeed.outspeedShare(105, doubles = true, data = data, usage = usage)!!
        assertEquals(listOf("incineroar"), r.outspeeds.map { it.id })
        assertEquals(listOf("rillaboom"), r.ties.map { it.id })
        assertEquals(listOf("garchomp"), r.outspedBy.map { it.id })
        assertEquals(1.0 / 3, r.share, 1e-9)
        assertEquals(3, r.total)
        assertEquals(listOf(169, 105, 80), (r.outspedBy + r.ties + r.outspeeds).map { it.speed })
    }

    @Test fun usesTheMostUsedSpreadAndKeepsRankOrder() {
        val r = MetaSpeed.outspeedShare(200, doubles = true, data = data, usage = usage)!!
        assertEquals(1.0, r.share, 1e-9)
        assertEquals(listOf("garchomp", "rillaboom", "incineroar"), r.outspeeds.map { it.id }) // Jolly (0.5) beats Adamant (0.2)
        assertEquals("Garchomp", r.outspeeds[0].name)
    }

    @Test fun topLimitsTheListAndMegasUseTheirOwnForm() {
        val f = format(
            mon("charizardmegay", 1, 0.2, base = "charizard", spreads = listOf(SpreadShare("Timid:2/0/0/32/0/32", 1.0))),
            mon("incineroar", 2, 0.1),
        )
        val r = MetaSpeed.outspeedShare(100, doubles = true, data = data, usage = usageFile(doubles = f), top = 1)!!
        assertEquals(1, r.total)
        assertEquals(167, r.outspedBy.single().speed) // (100 + 32 + 20) x 1.1
        assertEquals("Mega Charizard Y", r.outspedBy.single().name)
    }

    @Test fun noSpreadMeansHardyZeroSpAndUnknownSpeciesAreSkipped() {
        val f = format(mon("notamon", 1, 0.5), mon("incineroar", 2, 0.1))
        val r = MetaSpeed.outspeedShare(80, doubles = true, data = data, usage = usageFile(doubles = f))!!
        assertEquals(listOf("incineroar"), r.ties.map { it.id }) // 60 + 0 + 20
        assertEquals(1, r.total)
    }

    @Test fun nullWithoutDataForTheFormat() {
        assertNull(MetaSpeed.outspeedShare(100, doubles = true, data = data, usage = null))
        assertNull(MetaSpeed.outspeedShare(100, doubles = false, data = data, usage = usage))
        assertNull(MetaSpeed.outspeedShare(100, doubles = true, data = data, usage = usageFile(doubles = format(mon("notamon", 1, 0.5)))))
    }
}
