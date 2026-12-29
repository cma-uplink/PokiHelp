package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The field condition glyphs: HD 32 grid, ink-ringed, inside the 1px margin, each its own drawing. */
class FieldIconsTest {
    private val ink = VoxelIcons.INK.toArgb()

    @Test fun glyphsAreHdInkRingedAndDistinct() {
        val drawn = FieldIcons.all.mapValues { it.value.pixels() }
        assertEquals(27, drawn.size)
        drawn.forEach { (n, px) ->
            assertEquals("$n grid", 32, px.size)
            assertEquals("$n grid", 32, px[0].size)
            assertEquals("$n: fill outside the ink ring", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
            val b = px.bounds()!!
            assertTrue("$n margin ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
            assertTrue("$n is too small", px.opaqueCount() > 200)
            assertTrue("$n is flat: ${px.colours().size} colours", px.colours().size >= 5)
        }
        val list = drawn.toList()
        for (i in list.indices) for (j in i + 1 until list.size) assertTrue("${list[i].first} and ${list[j].first} are the same", !list[i].second.sameAs(list[j].second))
    }

    @Test fun everyWeatherAndTerrainHasAGlyph() {
        assertNull(FieldIcons.of(Weather.NONE))
        assertNull(FieldIcons.of(Terrain.NONE))
        Weather.entries.drop(1).forEach { assertNotNull("$it", FieldIcons.of(it)) }
        Terrain.entries.drop(1).forEach { assertNotNull("$it", FieldIcons.of(it)) }
        assertEquals(4, Weather.entries.mapNotNull(FieldIcons::of).distinct().size)
        assertEquals(4, Terrain.entries.mapNotNull(FieldIcons::of).distinct().size)
    }

    /** Each glyph at 1x and 4x, on the light and the dark background, with the nav and a few type symbols to compare. */
    @Test fun previewSheet() {
        val light = PokiLightColors.background.toArgb(); val dark = PokiDarkColors.background.toArgb()
        fun on(px: Pixels, bg: Int): Pixels = Array(px.size + 8) { y -> IntArray(px[0].size + 8) { x -> px.getOrNull(y - 4)?.getOrNull(x - 4)?.takeIf { it != 0 } ?: bg } }
        fun cell(px: Pixels) = sideBySide(sideBySide(on(px, light), on(px.scaled(4), light)), sideBySide(on(px, dark), on(px.scaled(4), dark)))
        val cells = FieldIcons.all.map { (n, v) -> n to cell(v.pixels()) } +
            listOf("choicescarf", "leftovers").map { "item $it" to cell(ItemIcons.forItem(it).pixels()) } +
            listOf("home", "calc", "meta").map { "nav $it" to cell(WardekoIcons.vector("nav-$it", IconColouring.Light).pixels()) } +
            listOf("grass", "electric", "psychic", "fairy", "ice", "water").map { "type $it" to cell(TypeIcons.paint(it, 32)) }
        assertTrue(ArtPreview.sheet("field-icons.png", cells, 0xFF808080.toInt(), columns = 4).exists())
    }

    /** On a chip the picture stays in its 24dp, so the gap beside it stays: a whole-number scale where one fits, else the box. */
    @Test fun aGlyphInItsBoxIsNeverBigger() {
        assertEquals(24f, sideInBox(24f, 2f), 0.01f)
        assertEquals(64 / 2.625f, sideInBox(24f, 2.625f), 0.01f)
        assertEquals(64 / 3f, sideInBox(24f, 3f), 0.01f)
        assertEquals(24f, sideInBox(24f, 3.5f), 0.01f)
    }
}
