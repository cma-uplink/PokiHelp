package app.pokihelp.core.domain

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemSpritesTest {
    @Test fun sheetIsOnTheSpriteHost() {
        assertEquals("https://play.pokemonshowdown.com/sprites/itemicons-sheet.png", Sprites.ITEM_SHEET)
    }

    /** Every item the game data has draws Showdown's icon; an id listed in [ItemSprites.NO_CELL] would draw the app's own art. */
    @Test fun everyChampionsItemHasACell() {
        val items = RealData.data.items
        assertEquals(182, items.size)
        assertEquals(ItemSprites.NO_CELL, items.map { it.id }.filter { ItemSprites.cell(it) == null }.toSet())
        assertTrue(ItemSprites.NO_CELL.isEmpty())
    }

    /** Checked by eye against the downloaded sheet on 2026-12-25 (research/item-cells.png). */
    @Test fun knownCells() {
        val expected = mapOf(
            "lifeorb" to 249, "focussash" to 151, "sitrusberry" to 448, "choicescarf" to 69, "charizarditey" to 586,
            "assaultvest" to 581, "leftovers" to 242, "leek" to 475, "miracleseed" to 292, "quickclaw" to 373,
        )
        for ((id, cell) in expected) assertEquals(id, cell, ItemSprites.cell(id))
    }

    @Test fun unknownIdHasNoCell() {
        assertNull(ItemSprites.cell("someitemfromthefuture"))
        assertNull(ItemSprites.cell(""))
    }

    @Test fun cellOriginOnTheSixteenColumnGrid() {
        assertEquals(0 to 0, ItemSprites.origin(0))
        assertEquals(360 to 0, ItemSprites.origin(15))
        assertEquals(0 to 24, ItemSprites.origin(16))
        assertEquals(216 to 360, ItemSprites.origin(249))
    }

    @Test fun aCellPastTheSheetDoesNotFit() {
        assertTrue(ItemSprites.fits(767, 384, 1152))
        assertFalse(ItemSprites.fits(768, 384, 1152))
        assertFalse(ItemSprites.fits(-1, 384, 1152))
        assertFalse(ItemSprites.fits(15, 380, 1152))
    }

    /** The sheet served on 2026-12-25 is 384 x 1152: 16 columns, 48 rows. */
    @Test fun everyMappedCellFitsTheSheet() {
        assertTrue(ItemSprites.all.size >= 182)
        for ((id, cell) in ItemSprites.all) assertTrue(id, ItemSprites.fits(cell, 384, 1152))
    }

    @Test fun wholeNumberScale() {
        assertEquals(1, ItemSprites.scale(10f, overhang = false))
        assertEquals(1, ItemSprites.scale(44f, overhang = false))
        assertEquals(2, ItemSprites.scale(48f, overhang = false))
        assertEquals(4, ItemSprites.scale(110f, overhang = false))
        // A cell's art sits in about its middle 21 px, so a badge may overhang by up to 1.5 art px a side.
        assertEquals(1, ItemSprites.scale(41f, overhang = true))
        assertEquals(2, ItemSprites.scale(42f, overhang = true))
        assertEquals(2, ItemSprites.scale(44f, overhang = true))
        assertEquals(5, ItemSprites.scale(110f, overhang = true))
        assertEquals(1, ItemSprites.scale(10f, overhang = true))
    }
}
