package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeTilesTest {
    @Test fun defenseCellsTwoARowOnPhones() {
        assertEquals(2, defenseColumns(411f - 32, 180f, 6f))
        assertEquals(1, defenseColumns(360f - 32, 200f, 6f)) // 1.3x at 360 dp: one cell a row
        assertEquals(4, defenseColumns(800f, 180f, 6f))
    }

    // Wave 3 item 12: Offense uses Defense's grid; the edge is red for a gap, teal for two or more, the count is who hits it hard.
    @Test fun offenseTilesShareTheDefenseGrid() {
        val part = offensePart(pageInput(listOf(TeamSlot("garchomp"), handTeam[2])))
        val grid = gridOffense(part)
        assertEquals(18, grid.size)
        assertEquals("Normal", grid.first().type) // type order, as on Defense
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
    }

    @Test fun offenseWordsSayGuesses() {
        val tile = offensePart(pageInput(listOf(TeamSlot("garchomp"), handTeam[2]))).types.single { it.type == "Dragon" }
        assertEquals("Dragon: 2 of 2 hit it super effectively, 1 is a guess", offenseWords(tile))
        assertEquals("Normal: nobody hits it super effectively", offenseWords(offensePart(pageInput()).types.first()))
    }
}
