package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Best 6 plan glyphs: HD 32 grid, ink-ringed, inside the 1px margin, each its own drawing. */
class PlanIconsTest {
    private val icons = with(PlanIcons) {
        mapOf("Trick Room" to trickRoom, "Tailwind" to tailwind, "Sun" to sun, "Rain" to rain, "Sand" to sand, "Snow" to snow, "Attack" to attack, "Bulky" to bulky, "Around" to around)
    }

    @Test fun glyphsAreHdInkRingedAndDistinct() {
        val drawn = icons.mapValues { it.value.pixels() }
        drawn.forEach { (n, px) ->
            assertEquals("$n grid", 32, px.size)
            assertEquals("$n: fill outside the ink ring", emptyList<Pair<Int, Int>>(), px.unoutlined(VoxelIcons.INK.toArgb()))
            val b = px.bounds()!!
            assertTrue("$n margin ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
            assertTrue("$n is too small", px.opaqueCount() > 200)
        }
        val list = drawn.values.toList()
        for (i in list.indices) for (j in i + 1 until list.size) assertTrue("glyphs $i and $j are the same", !list[i].sameAs(list[j]))
    }

    @Test fun previewSheet() {
        val cells = icons.map { (n, v) -> n to v.pixels().scaled(4) }
        ArtPreview.sheet("plan-icons.png", cells, 0xFFF4EEDC.toInt(), columns = 5)
        ArtPreview.sheet("plan-icons-dark.png", cells, 0xFF121430.toInt(), columns = 5)
    }
}
