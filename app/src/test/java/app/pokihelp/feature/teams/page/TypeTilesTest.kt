package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeTilesTest {
    /** What a tile needs: padding, gap, border, an 18dp symbol and eight label letters (13sp, capped at 1.15 times). */
    private fun need(fontScale: Float) = 6f * 2 + 4 + 2 + 18 + 13 * minOf(fontScale, 1.15f) * 8 * (7f / 11 + 0.01f)

    @Test fun threeTilesARowOnPhonesTwoWhenSmallWithLargeText() {
        assertEquals(3, tileColumns(411f - 32, need(1f), 8f))
        assertEquals(3, tileColumns(360f - 32, need(1f), 8f))
        assertEquals(2, tileColumns(320f - 24, need(1.3f), 8f))
        assertEquals(6, tileColumns(800f, need(1f), 8f))
        assertEquals(1, tileColumns(150f, need(1.3f), 8f))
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
