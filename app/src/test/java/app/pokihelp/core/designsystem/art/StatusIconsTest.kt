package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.components.HelpGlyph
import app.pokihelp.core.domain.damage.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The six status glyphs, the Healthy heart and the help "?": HD 32 grid, ink-ringed, inside the 1px margin, each its own drawing. */
class StatusIconsTest {
    private val ink = VoxelIcons.INK.toArgb()

    @Test fun everyStatusHasAGlyphColourAndWord() {
        assertSame(StatusIcons.healthy, StatusIcons.of(Status.NONE))
        assertEquals(Status.entries, StatusIcons.all.keys.toList())
        assertEquals("Badly poisoned", StatusIcons.word(Status.TOXIC))
        assertEquals("Healthy", StatusIcons.word(Status.NONE))
        assertEquals(7, Status.entries.map { StatusIcons.color(it) }.distinct().size)
    }

    @Test fun glyphsAreHdInkRingedAndDistinct() {
        val drawn = StatusIcons.all.mapValues { it.value.pixels() }
        drawn.forEach { (s, px) ->
            assertEquals("$s grid", 32, px.size)
            assertEquals("$s: fill outside the ink ring", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
            val b = px.bounds()!!
            assertTrue("$s margin ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
            assertTrue("$s is too small", px.opaqueCount() > 200)
        }
        val list = drawn.values.toList()
        for (i in list.indices) for (j in i + 1 until list.size) assertTrue("glyphs $i and $j are the same", !list[i].sameAs(list[j]))
    }

    @Test fun helpGlyphIsAnHdUtilityGlyph() {
        val px = HelpGlyph.question.pixels()
        assertEquals(32, px.size)
        assertEquals(1, px.colours().size) // single colour: the button tints it
        assertEquals(emptyList<Pair<Int, Int>>(), px.hairlines())
    }

    @Test fun previewSheet() {
        val cells = StatusIcons.all.map { (s, v) -> s.label to v.pixels().scaled(3) } + ("help" to HelpGlyph.question.pixels().tinted(ink).scaled(3))
        ArtPreview.sheet("status-icons.png", cells, 0xFFF4EEDC.toInt(), columns = 8)
        ArtPreview.sheet("status-icons-dark.png", cells, 0xFF121430.toInt(), columns = 8)
    }
}
