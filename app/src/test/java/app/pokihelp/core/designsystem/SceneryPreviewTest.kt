package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.art.ArtPreview
import app.pokihelp.core.designsystem.art.scaled
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes scenery and hero-band preview sheets under app/build/art-preview (spec ruling 14). */
class SceneryPreviewTest {
    private val themes = listOf("day" to PokiLightColors, "night" to PokiDarkColors)

    @Test fun backdropSheets() {
        for ((theme, scheme) in themes) {
            val page = scheme.background.toArgb()
            val cells = BackdropScene.entries.map { scene ->
                val sky = scene.palette(theme == "night").skySteps(scheme.background).map { it.toArgb() }
                scene.name to Array(SKY_ROWS + 8) { y -> IntArray(96) { x -> skyStepAt(x, y).let { if (it < SKY_STEPS) sky[it] else page } } }.scaled(4)
            }
            assertTrue(ArtPreview.sheet("scenery-$theme-x4.png", cells, page, columns = 1).exists())
        }
    }

    @Test fun heroBandSheets() {
        for ((theme, scheme) in themes) {
            val colors = pokiTypeColors(theme == "night")
            val cells = listOf("fire" to null, "water" to "flying", "electric" to null, "grass" to "poison").map { (a, b) ->
                val bands = heroBandColors(colors[a], b?.let { colors[it] }).map { it.toArgb() }
                (if (b == null) a else "$a/$b") to Array(120) { y -> IntArray(96) { x -> bands[heroBandAt(x, y, 120)] } }.scaled(3)
            }
            assertTrue(ArtPreview.sheet("hero-bands-$theme-x3.png", cells, scheme.background.toArgb(), columns = 4).exists())
        }
    }
}
