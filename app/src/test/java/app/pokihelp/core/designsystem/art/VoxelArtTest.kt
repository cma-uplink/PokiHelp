package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxelArtTest {
    private val top = Color(0xFFFF0000); private val left = Color(0xFF00FF00); private val right = Color(0xFF0000FF); private val ink = Color.Black

    @Test fun cubeShowsThreeFacesAndAnOutline() {
        val g = VoxelArt.rasterize(listOf(VoxelArt.Prism(0f, 0f, 0f, 1f, 1f, 1f, top, left, right)), 24, ink)
        assertEquals(24, g.size); assertTrue(g.all { it.size == 24 })
        val colors = g.flatten().filterNotNull().toSet()
        assertTrue(colors.containsAll(listOf(top, left, right, ink)))
    }

    @Test fun topFaceSitsAboveTheSideFaces() {
        val g = VoxelArt.rasterize(listOf(VoxelArt.Prism(0f, 0f, 0f, 1f, 1f, 1f, top, left, right)), 24, ink)
        fun firstRow(c: Color) = g.indexOfFirst { row -> row.any { it == c } }
        assertTrue(firstRow(top) < firstRow(left)); assertTrue(firstRow(top) < firstRow(right))
    }

    @Test fun outlineSurroundsTheSilhouette() {
        val g = VoxelArt.rasterize(listOf(VoxelArt.Prism(0f, 0f, 0f, 1f, 1f, 1f, top, left, right)), 24, ink)
        for (y in g.indices) for (x in g[y].indices) {
            val c = g[y][x] ?: continue
            if (c == ink) continue
            for ((dx, dy) in listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)) assertTrue(g.getOrNull(y + dy)?.getOrNull(x + dx) != null)
        }
    }

    @Test fun navIconsAre24AndColourful() {
        for (v in listOf(VoxelIcons.home, VoxelIcons.dex, VoxelIcons.calc, VoxelIcons.teams, VoxelIcons.meta)) {
            assertEquals(24f, v.viewportWidth); assertEquals(24f, v.viewportHeight)
        }
        for (p in listOf(VoxelIcons.homePrisms, VoxelIcons.dexPrisms, VoxelIcons.calcPrisms, VoxelIcons.teamsPrisms, VoxelIcons.metaPrisms)) {
            val distinct = VoxelArt.rasterize(p, 24, VoxelIcons.INK).flatten().filterNotNull().toSet()
            assertTrue(distinct.size >= 4)
        }
    }

    @Test fun everyVoxelIconIs24ColourfulAndDistinct() {
        assertEquals(31, VoxelIcons.all.size) // 17 + the fourteen tool and place icons of spec F5
        assertEquals(VoxelIcons.all.keys, VoxelIcons.prisms.keys)
        VoxelIcons.all.forEach { (n, v) ->
            assertEquals(n, 24f, v.viewportWidth, 0f)
            assertEquals(n, 24f, v.viewportHeight, 0f)
            assertTrue(n, v.root.size >= 4)
        }
        val grids = VoxelIcons.prisms.mapValues { (_, p) -> VoxelArt.rasterize(p, 24, VoxelIcons.INK) }
        grids.forEach { (n, g) ->
            val colours = g.flatten().filterNotNull().toSet()
            assertTrue(n, colours.size >= 4)
            assertTrue(n, VoxelIcons.INK in colours)
        }
        assertEquals("two icons rasterise to the same art", grids.size, grids.values.toSet().size)
    }
}
