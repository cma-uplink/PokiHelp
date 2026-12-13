package app.pokihelp.feature.speed

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedLogicTest {
    private val data = RealData.data
    private fun row(id: String) = speedRow(data.speciesById.getValue(id))

    @Test fun garchompChampionsNumbers() {
        val r = row("garchomp") // base 102
        assertEquals(122, r.zero)
        assertEquals(154, r.neutral32)
        assertEquals(169, r.max)
    }

    @Test fun minusNatureLowers() = assertEquals(138, baseSpeed(102, 32, SpeedNature.MINUS))

    @Test fun modifiers() {
        assertEquals(169, effectiveSpeed(169, SpeedMods()))
        assertEquals(338, effectiveSpeed(169, SpeedMods(tailwind = true)))
        assertEquals(253, effectiveSpeed(169, SpeedMods(scarf = true)))
        assertEquals(84, effectiveSpeed(169, SpeedMods(paralyzed = true)))
        assertEquals(253, effectiveSpeed(169, SpeedMods(stage = 1))) // x1.5
        assertEquals(338, effectiveSpeed(169, SpeedMods(stage = 2)))
        assertEquals(112, effectiveSpeed(169, SpeedMods(stage = -1))) // x2/3, floored
    }

    @Test fun orderAndTies() {
        assertEquals(Order.FIRST, orderOf(170, 169, false))
        assertEquals(Order.LAST, orderOf(170, 169, true))
        assertEquals(Order.TIE, orderOf(169, 169, true))
    }

    @Test fun sortAndTrickRoom() {
        val rows = listOf("garchomp", "incineroar", "dragapult").filter { it in data.speciesById }.map(::row)
        val fast = sortTiers(rows, false).map { it.max }
        assertEquals(fast.sortedDescending(), fast)
        assertEquals(fast.reversed().sorted(), sortTiers(rows, true).map { it.max })
    }

    @Test fun pinnedLandsInOrderAndMarksTie() {
        val rows = listOf("garchomp", "incineroar").map(::row)
        val tied = buildEntries(rows, false, data.speciesById.getValue("garchomp"), 169)
        val pinnedAt = tied.indexOfFirst { it is SpeedEntry.Pinned }
        val garchomp = tied.filterIsInstance<SpeedEntry.Tier>().first { it.row.species.id == "garchomp" }
        assertEquals(Order.TIE, garchomp.vsPinned)
        assertTrue(tied[pinnedAt - 1] is SpeedEntry.Tier && (tied[pinnedAt - 1] as SpeedEntry.Tier).row.species.id == "garchomp")
        val fastest = buildEntries(rows, false, data.speciesById.getValue("garchomp"), 999)
        assertTrue(fastest.first() is SpeedEntry.Pinned)
    }

    @Test fun rosterHidesBattleOnlyAndIllegal() {
        val ids = speedRoster(data).map { it.id }.toSet()
        assertTrue("garchomp" in ids)
        assertTrue(data.species.filter { it.status != "legal" || it.isBattleOnly }.none { it.id in ids })
    }

    @Test fun filtersByNameAndType() {
        val rows = speedRoster(data).map(::speedRow)
        val hit = filterRows(rows, "garch", setOf("Dragon"))
        assertTrue(hit.isNotEmpty() && hit.all { "Garchomp" in it.species.name })
        assertFalse(filterRows(rows, "garch", setOf("Water")).isNotEmpty())
    }
}
