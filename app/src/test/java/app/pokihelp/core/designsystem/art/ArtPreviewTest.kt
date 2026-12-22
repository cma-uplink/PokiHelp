package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes the art preview sheets under app/build/art-preview for the controller to review (spec ruling 14). */
class ArtPreviewTest {
    private val themes = listOf(
        Triple("light", PokiLightColors.background.toArgb(), PokiLightColors.onSurface.toArgb()),
        Triple("dark", PokiDarkColors.background.toArgb(), PokiDarkColors.onSurface.toArgb()),
    )
    private val phone = 2.625f // the 420dpi check phone

    /** [art] (the small icon or its twin) as PixelIcon draws it: tinted unless the small icon is coloured, multiplied when shaded. */
    private fun icon(small: ImageVector, art: ImageVector, ink: Int): Pixels =
        art.pixels().let { if (PixelIcons.isColoured(small)) it else if (PixelIcons.isShaded(small)) it.multiplied(ink) else it.tinted(ink) }

    /** The small art x8 and, once it exists, its twin x4 beside it: the same size, so the finer grid shows. */
    private fun pair(small: Pixels, hd: Pixels?): Pixels = if (hd == null) small.scaled(8) else sideBySide(small.scaled(8), hd.scaled(4))

    @Test fun iconSheets() {
        for ((name, bg, ink) in themes) {
            val cells = PixelIcons.all.map { (n, v) -> n to pair(icon(v, v, ink), HdTwins.of(v)?.let { icon(v, it, ink) }) }
            assertTrue(ArtPreview.sheet("icons-$name.png", cells, bg, columns = 6).exists())
        }
        // What the check phone draws (spec ruling 1): the 16dp glyph box, then the 24dp button box.
        val (_, bg, ink) = themes[0]
        val device = PixelIcons.all.map { (n, v) ->
            fun at(box: Float): Pixels {
                val art = HdTwins.pick(v, box, phone, nearest = true)
                return icon(v, art, ink).scaled(PixelArt.nearestScale(art.viewportWidth.toInt(), box, phone))
            }
            n to sideBySide(sideBySide(at(12f), at(16f)), at(24f))
        }
        assertTrue(ArtPreview.sheet("icons-device-420dpi.png", device, bg).exists())
    }

    /** Every registry icon (spec F5) at one display size, so the controller can check that no two look alike. */
    @Test fun registrySheets() {
        for ((name, bg, _) in themes) {
            val cells = AppIcons.all.map { (m, v) -> m.name to v.pixels().scaled(192 / v.viewportWidth.toInt()) }
            assertTrue(ArtPreview.sheet("app-icons-$name.png", cells, bg, columns = 8).exists())
        }
    }

    /** The status marks on the fills they sit on (light and dark theme), as the 16dp box draws them on the check phone (x2 to see). */
    @Test fun statusMarkSheets() {
        val marks = listOf("warn", "warnDouble", "shield", "shieldDouble", "immune", "check", "cross", "info")
        for ((name, colors) in listOf("light" to PokiLightColors, "dark" to PokiDarkColors)) {
            val fills = listOf(colors.errorContainer, colors.error, colors.inverseSurface, colors.surface, colors.background).map { it.toArgb() }
            val cells = fills.flatMap { fill ->
                marks.map { n ->
                    val v = PixelIcons.all.getValue(n)
                    val art = HdTwins.pick(v, 16f, phone, nearest = true)
                    val px = art.pixels().scaled(PixelArt.nearestScale(art.viewportWidth.toInt(), 16f, phone))
                    n to Array(px.size + 8) { y -> IntArray(px[0].size + 8) { x -> px.getOrNull(y - 4)?.getOrNull(x - 4)?.takeIf { it != 0 } ?: fill } }.scaled(2)
                }
            }
            assertTrue(ArtPreview.sheet("status-marks-$name.png", cells, colors.background.toArgb(), columns = marks.size).exists())
        }
        val glyphs = listOf("×4", "×2", "×½", "×¼", "×0", "×1*", "4×", "2×", "½", "¼", "0").map { t ->
            t to PixelGlyphs.word(t)!!.pixels().tinted(PokiLightColors.onSurface.toArgb()).scaled(4)
        }
        assertTrue(ArtPreview.sheet("multiplier-glyphs.png", glyphs, PokiLightColors.background.toArgb(), columns = 6).exists())
    }

    /** Every pose and blink at both sizes, with the light rim on the dark page as the app draws it. */
    @Test fun bittoSheets() {
        for ((name, bg, _) in themes) {
            fun drawn(p: BittoPose, size: Int, shut: Boolean) = bittoPixels(stance(p), size, shut).let { px ->
                if (name == "dark") Array(px.size) { y -> IntArray(px[y].size) { x -> if (px[y][x] == Bitto.INK) Bitto.RIM else px[y][x] } } else px
            }
            val cells = BittoPose.entries.filter { it !in UNDRAWN }.flatMap { p -> listOfNotNull(p to false, if (p.blinks) p to true else null) }.map { (p, shut) ->
                p.name + (if (shut) " blink" else "") to
                    sideBySide(drawn(p, Bitto.FULL, shut).scaled(4), drawn(p, Bitto.SMALL, shut).scaled(4))
            }
            assertTrue(ArtPreview.sheet("bitto-$name.png", cells, bg, columns = 4).exists())
        }
    }

    /** The launcher foreground on its background with the 66dp safe zone in red, at 1dp per unit, x4. */
    @Test fun launcherSheet() {
        val red = 0xFFFF0000.toInt()
        val bg = IconXml.cells(IconXml.BG).scaled(IconXml.CELL); val fg = IconXml.cells(IconXml.FG).scaled(IconXml.CELL)
        val canvas = Array(108) { y ->
            IntArray(108) { x ->
                val edge = (x == IconXml.SAFE_MIN || x == IconXml.SAFE_MAX) && y in IconXml.SAFE_MIN..IconXml.SAFE_MAX ||
                    (y == IconXml.SAFE_MIN || y == IconXml.SAFE_MAX) && x in IconXml.SAFE_MIN..IconXml.SAFE_MAX
                if (fg[y][x] != 0) fg[y][x] else if (edge) red else bg[y][x]
            }
        }
        assertTrue(ArtPreview.sheet("launcher-x4.png", listOf("foreground, 66dp safe zone" to canvas.scaled(4)), bg[0][0], columns = 1).exists())
    }
}
