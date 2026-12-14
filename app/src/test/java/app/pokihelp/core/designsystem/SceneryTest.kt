package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.pokihelp.core.designsystem.art.PixelArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SceneryTest {
    private val themes = listOf(false to PokiLightColors, true to PokiDarkColors)

    /** Spec §1 hard rule: every backdrop colour keeps AA with both text colours in its theme. */
    @Test fun everyBackdropColourKeepsAaWithBothTextColours() {
        for ((dark, scheme) in themes) for (scene in BackdropScene.entries) {
            val p = scene.palette(dark)
            for (bg in p.skySteps(scheme.background) + p.groundA + p.groundB) {
                for (fg in listOf(scheme.onSurface, scheme.onSurfaceVariant)) {
                    val r = contrastRatio(fg, bg)
                    assertTrue("$scene dark=$dark $fg on $bg is $r", r >= AA_CONTRAST)
                }
            }
        }
    }

    @Test fun skyStepsRunFromTheSceneSkyTowardThePage() {
        for ((dark, scheme) in themes) for (scene in BackdropScene.entries) {
            val p = scene.palette(dark)
            val steps = p.skySteps(scheme.background)
            assertEquals(SKY_STEPS, steps.size)
            assertEquals("$scene dark=$dark", p.sky, steps[0])
            assertEquals("$scene dark=$dark steps must differ", SKY_STEPS, steps.toSet().size)
        }
    }

    /** Ground tips ('a') are lighter than their bases ('b') by day and by night alike. */
    @Test fun groundALighterThanGroundBInBothThemes() {
        for ((dark, _) in themes) for (scene in BackdropScene.entries) {
            val p = scene.palette(dark)
            assertTrue("$scene dark=$dark", p.groundA.luminance() > p.groundB.luminance())
        }
    }

    @Test fun everySceneHasItsOwnSky() {
        for ((dark, _) in themes) assertEquals(BackdropScene.entries.size, BackdropScene.entries.map { it.palette(dark).sky }.toSet().size)
    }

    @Test fun tilesAre32x16WithOnlyPaletteCharacters() {
        assertEquals(32, TILE_W)
        assertEquals(16, TILE_H)
        for (scene in BackdropScene.entries) {
            assertEquals("$scene rows", TILE_H, scene.tile.size)
            for (row in scene.tile) {
                assertEquals("$scene row width", TILE_W, row.length)
                assertTrue("$scene: only '.', 'a', 'b' in '$row'", row.all { it == '.' || it in GROUND_CHARS })
            }
            assertTrue("$scene draws something", scene.tile.any { row -> row.any { it != '.' } })
        }
    }

    /** HD spec H2 §3: the tiles use the 1dp grid, not today's art doubled. */
    @Test fun tilesAreFinerThanAPlainUpscale() {
        for (scene in BackdropScene.entries) {
            val t = scene.tile
            val doubled = (0 until TILE_H / 2).all { by -> (0 until TILE_W / 2).all { bx ->
                val c = t[2 * by][2 * bx]
                t[2 * by][2 * bx + 1] == c && t[2 * by + 1][2 * bx] == c && t[2 * by + 1][2 * bx + 1] == c
            } }
            assertTrue("$scene is a plain 2x upscale", !doubled)
        }
    }

    /** Arena gravel is single pixels: no two darker pixels below the court line touch, across the wrap too. */
    @Test fun arenaGravelNeverTouches() {
        val t = BackdropScene.Arena.tile
        fun gravel(x: Int, y: Int) = y in 3 until TILE_H && t[y][Math.floorMod(x, TILE_W)] == 'b'
        for (y in 3 until TILE_H) for (x in 0 until TILE_W) if (gravel(x, y)) {
            for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) assertTrue("($x,$y) touches", !gravel(x + dx, y + dy))
        }
        assertEquals("the court line's gap row", "a".repeat(TILE_W), t[2])
    }

    /** Spec ruling 10: an 8dp join of 1dp rows covers 1, 1, 2, 2, 2, 2, 3, 3 of every 4 cells, from any start row. */
    @Test fun joinCoversAQuarterThenThreeQuarters() {
        for (start in listOf(0, 1, 2, 6, 40)) {
            val counts = (0 until JOIN_ROWS).map { j -> (0 until 16).count { col -> joinShowsNext(col, start + j, start) } }
            assertEquals("start=$start", listOf(4, 4, 8, 8, 8, 8, 12, 12), counts)
        }
    }

    @Test fun skyDithersStepByStepIntoThePage() {
        assertEquals(32, SKY_ROWS)
        val perRow = listOf(4, 4, 8, 8, 8, 8, 12, 12)
        for (row in 0 until SKY_ROWS) {
            val step = row / JOIN_ROWS
            val cells = (0 until 16).map { col -> skyStepAt(col, row) }
            assertTrue("row $row: $cells", cells.all { it == step || it == step + 1 })
            assertEquals("row $row", perRow[row % JOIN_ROWS], cells.count { it == step + 1 })
        }
        for (row in SKY_ROWS until SKY_ROWS + 8) for (col in 0 until 16) assertEquals(SKY_STEPS, skyStepAt(col, row))
        assertTrue("the first row is mostly scene sky", (0 until 16).count { skyStepAt(it, 0) == 0 } == 12)
    }

    @Test fun ditherRowShowsExactlyCountOfEveryFourCells() {
        for (row in 0 until 4) for (count in 0..4) assertEquals("row $row count $count", count, (0 until 4).count { ditherRowShows(it, row, count) })
    }

    /** The 50% rows of a join form a true checkerboard. */
    @Test fun halfRowsFormACheckerboard() {
        for (row in 0 until 8) for (col in 0 until 16) assertNotEquals("($col,$row)", ditherRowShows(col, row, 2), ditherRowShows(col, row + 1, 2))
    }

    /** Spec ruling 9: 1dp cells at the nearest whole pixel, in both the backdrop and the hero. */
    @Test fun sceneryCellsAreOneDpAtTheNearestWholePixel() {
        assertEquals(1f, SCENERY_CELL_DP)
        assertEquals(3, PixelArt.nearestScale(1, SCENERY_CELL_DP, 2.625f))
        assertEquals(2, PixelArt.nearestScale(1, SCENERY_CELL_DP, 2f))
        for (f in listOf("Scenery.kt", "HeroBands.kt")) {
            assertTrue(f, File("src/main/java/app/pokihelp/core/designsystem/$f").readText().contains("PixelArt.nearestScale(1, SCENERY_CELL_DP, density)"))
        }
        assertTrue(!File("src/main/java/app/pokihelp/core/designsystem/Scenery.kt").readText().contains("GROUND_CELL_DP"))
    }

    @Test fun contrastRatioMatchesWcag() {
        assertEquals(21f, contrastRatio(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.White), 0.01f)
        assertEquals(1f, contrastRatio(PokiLightColors.background, PokiLightColors.background), 0.0001f)
    }

    /** HD spec §4: light scenes move with the page. */
    @Test fun dayPalettesFollowTheBrighterCream() {
        val expected = mapOf(
            BackdropScene.Meadow to BackdropPalette(Color(0xFFE5F0F5), Color(0xFFDDEAC2), Color(0xFFCADDAC)),
            BackdropScene.Lab to BackdropPalette(Color(0xFFE4F4EB), Color(0xFFF5F0E4), Color(0xFFE5DFCC)),
            BackdropScene.Arena to BackdropPalette(Color(0xFFFAE5CF), Color(0xFFF0E5D1), Color(0xFFE3D2B4)),
            BackdropScene.Camp to BackdropPalette(Color(0xFFF0ECF7), Color(0xFFF6DBD5), Color(0xFFE0D3B6)),
            BackdropScene.Stadium to BackdropPalette(Color(0xFFFBE9BA), Color(0xFFEFE4C9), Color(0xFFDFD0AE)),
        )
        for (scene in BackdropScene.entries) assertEquals("$scene", expected[scene], scene.day)
    }
}
