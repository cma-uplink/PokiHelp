package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeTilesTest {
    // Wave 3 item 12: Offense uses Defense's grid; the edge is red for a gap, teal for two or more, the count is who hits it hard.
    @Test fun offenseTilesShareTheDefenseGrid() {
        val part = offensePart(pageInput(listOf(TeamSlot("garchomp"), handTeam[2])))
        val grid = gridOffense(part)
        assertEquals(18, grid.size)
        assertEquals(grid.sortedBy { !it.gap }, grid) // the gaps first, as the open types on Defense
        assertEquals(ALL_TYPES.filter { t -> grid.any { it.type == t && !it.gap } }, grid.filter { !it.gap }.map { it.type })
        grid.forEach { tile ->
            val cell = offenseCell(tile)
            assertEquals(tile.hard, cell.count)
            assertEquals(when { tile.gap -> TileEdge.OPEN; tile.hard >= 2 -> TileEdge.SOLID; else -> TileEdge.PLAIN }, cell.edge)
            assertEquals(offenseWords(tile), cell.spoken)
        }
        val dragon = grid.single { it.type == "Dragon" }
        assertEquals(TileEdge.SOLID, offenseEdge(dragon))
    }

    @Test fun movesOpenAtTheOneThatIsWrong() {
        val rillaboom = RealData.data.speciesById.getValue("rillaboom")
        fun at(vararg m: String?) = moveToFix(TeamSlot("rillaboom", moves = m.toList()), rillaboom)
        assertEquals(1, at("fakeout", "icebeam", null, null))
        assertEquals(2, at("fakeout", "protect", "fakeout", null))
        assertEquals(3, at("fakeout", "protect", "woodhammer", null))
        assertEquals(0, at("fakeout", "protect", "woodhammer", "uturn"))
        // A locked place is passed over, unless it is the wrong one or all are locked.
        fun kept(vararg m: String?, keep: Set<Int>) = moveToFix(TeamSlot("rillaboom", moves = m.toList(), keep = keep), rillaboom)
        assertEquals(1, kept("fakeout", "protect", "woodhammer", "uturn", keep = setOf(0)))
        assertEquals(3, kept("fakeout", "icebeam", "woodhammer", "icebeam", keep = setOf(1)))
        assertEquals(1, kept("fakeout", "icebeam", "woodhammer", null, keep = setOf(1)))
        assertEquals(0, kept("fakeout", "protect", "woodhammer", "uturn", keep = setOf(0, 1, 2, 3)))
    }

    @Test fun offenseWordsSayGuesses() {
        val tile = offensePart(pageInput(listOf(TeamSlot("garchomp"), handTeam[2]))).types.single { it.type == "Dragon" }
        assertEquals("Dragon: 2 of 2 hit it super effectively, 1 is a guess", offenseWords(tile))
        assertEquals("Normal: nobody hits it super effectively", offenseWords(offensePart(pageInput()).types.first()))
    }
}
