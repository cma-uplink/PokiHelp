package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test fun everySceneHasItsOwnSky() {
        for ((dark, _) in themes) assertEquals(BackdropScene.entries.size, BackdropScene.entries.map { it.palette(dark).sky }.toSet().size)
    }

    @Test fun tilesAre16x8WithOnlyPaletteCharacters() {
        for (scene in BackdropScene.entries) {
            assertEquals("$scene rows", TILE_H, scene.tile.size)
            for (row in scene.tile) {
                assertEquals("$scene row width", TILE_W, row.length)
                assertTrue("$scene: only '.', 'a', 'b' in '$row'", row.all { it == '.' || it in GROUND_CHARS })
            }
            assertTrue("$scene draws something", scene.tile.any { row -> row.any { it != '.' } })
        }
    }

    /** An 8dp join on an even start covers 1, 1, 3, 3 of every 4 cells: 25%, 25%, 75%, 75%. */
    @Test fun joinCoversAQuarterThenThreeQuarters() {
        for (start in listOf(0, 2, 6, 40)) {
            val counts = (0 until 4).map { j -> (0 until 16).count { col -> joinShowsNext(col, start + j, start) } }
            assertEquals("start=$start", listOf(4, 4, 12, 12), counts)
        }
    }

    @Test fun skyDithersStepByStepIntoThePage() {
        for (row in 0 until SKY_ROWS) {
            val step = row / 4
            val cells = (0 until 16).map { col -> skyStepAt(col, row) }
            assertTrue("row $row: $cells", cells.all { it == step || it == step + 1 })
            assertEquals("row $row", listOf(4, 4, 12, 12)[row % 4], cells.count { it == step + 1 })
        }
        for (row in SKY_ROWS until SKY_ROWS + 4) for (col in 0 until 16) assertEquals(SKY_STEPS, skyStepAt(col, row))
        assertTrue("the first row is mostly scene sky", (0 until 16).count { skyStepAt(it, 0) == 0 } == 12)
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
