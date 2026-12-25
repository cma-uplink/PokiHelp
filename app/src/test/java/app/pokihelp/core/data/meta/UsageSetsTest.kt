package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageSetsTest {
    private val data = RealData.data
    private val rules = Rules(50, 32, 66)

    @Test fun parseSpreadReadsNatureAndSp() {
        assertEquals(Nature.ADAMANT to Stats(2, 32, 0, 0, 0, 32), parseSpread("Adamant:2/32/0/0/0/32", rules))
        assertEquals(Nature.TIMID to Stats(0, 0, 0, 32, 2, 32), parseSpread("timid:0/0/0/32/2/32", rules))
    }

    @Test fun parseSpreadRejectsBadNatureSpOverCapAndMalformed() {
        assertNull(parseSpread("Grumpy:2/32/0/0/0/32", rules))
        assertNull(parseSpread("Adamant:33/32/0/0/0/0", rules))   // over the per-stat cap
        assertNull(parseSpread("Adamant:32/32/32/0/0/0", rules))  // over the total
        assertNull(parseSpread("Adamant:2/32/0/0/0", rules))
        assertNull(parseSpread("Adamant", rules))
        assertNull(parseSpread("Adamant:a/32/0/0/0/32", rules))
    }

    @Test fun topSetOfAMegaHoldsTheStoneOnTheBaseSpecies() {
        val m = mon(
            "charizardmegay", 1, 0.2, base = "charizard", items = listOf(Share("charizarditey", 1.0)), abilities = listOf(Share("drought", 1.0)),
            moves = listOf(Share("heatwave", 1.0), Share("solarbeam", 0.9), Share("protect", 0.8), Share("airslash", 0.7)),
            spreads = listOf(SpreadShare("Timid:2/0/0/32/0/32", 0.6)),
        )
        val slot = topSet(m, data)!!
        assertEquals("charizard", slot.speciesId)
        assertEquals("charizarditey", slot.item)
        assertEquals("blaze", slot.ability) // the Mega's own ability can't sit on the team slot: the base's first ability
        assertEquals(Nature.TIMID, slot.nature)
        assertEquals(Stats(2, 0, 0, 32, 0, 32), slot.sp)
        assertEquals(listOf("heatwave", "solarbeam", "protect", "airslash"), slot.moves)
        assertEquals("Mega Charizard Y", threatSets(format(m), data, 5).single().label)
    }

    @Test fun topSetSwapsTheLowestStatusMoveForADamagingOne() {
        val m = mon(
            "garchomp", 1, 0.3, abilities = listOf(Share("sandveil", 0.2), Share("roughskin", 0.8)),
            moves = listOf(Share("protect", 0.9), Share("swordsdance", 0.8), Share("substitute", 0.7), Share("earthquake", 0.6), Share("dragonclaw", 0.5), Share("stoneedge", 0.4)),
        )
        val slot = topSet(m, data)!!
        assertEquals(listOf("protect", "swordsdance", "dragonclaw", "earthquake"), slot.moves)
        assertEquals("roughskin", slot.ability)
        assertEquals(Nature.SERIOUS, slot.nature) // no spread: Champions' one neutral nature
        assertEquals(Stats.ZERO, slot.sp)
    }

    @Test fun topSetSkipsItemsNotInChampionsOrMissing() {
        val m = mon("garchomp", 1, 0.3, items = listOf(Share("darkranite", 0.5), Share("notanitem", 0.3), Share("lifeorb", 0.2)))
        assertEquals("lifeorb", topSet(m, data)!!.item)
        assertNull(topSet(mon("garchomp", 1, 0.3, items = listOf(Share("", 0.6), Share("lifeorb", 0.4))), data)!!.item)
        assertNull(topSet(mon("notamon", 1, 0.3), data))
    }

    @Test fun threatSetsKeepRankOrderSkipUnknownAndStopAtN() {
        val f = format(mon("incineroar", 2, 0.2), mon("notamon", 1, 0.3), mon("garchomp", 3, 0.1), mon("kingambit", 4, 0.05))
        assertEquals(listOf("incineroar", "garchomp"), threatSets(f, data, 2).map { it.mon.id })
    }

    @Test fun previewGroupPutsTheBaseFirstThenMegasByRank() {
        val f = format(mon("charizardmegay", 3, 0.1, base = "charizard"), mon("garchomp", 1, 0.3), mon("charizard", 5, 0.05), mon("charizardmegax", 2, 0.2, base = "charizard"))
        assertEquals(listOf("charizard", "charizardmegax", "charizardmegay"), previewGroup(f, "charizard").map { it.id })
        assertEquals(listOf("garchomp"), previewGroup(f, "garchomp").map { it.id })
    }

    @Test fun moversUseTheThresholds() {
        val f = format(
            mon("a", 1, 0.105, prevUsage = 0.1), mon("b", 2, 0.104, prevUsage = 0.1), mon("c", 3, 0.095, prevUsage = 0.1),
            mon("d", 4, 0.2, prevUsage = 0.1), mon("e", 5, 0.01, prevUsage = null), mon("f", 6, 0.009, prevUsage = null),
        )
        val rows = movers(f)
        assertEquals(listOf("d" to Mover.RISING, "a" to Mover.RISING, "c" to Mover.FALLING, "e" to Mover.NEW), rows.map { it.mon.id to it.kind })
        assertEquals(0.1, rows.first().delta, 1e-9)
    }
}
