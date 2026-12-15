package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import kotlin.math.abs
import kotlin.math.hypot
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

    private val bittoFrames: List<Pair<String, ImageVector>>
        get() = BittoPose.entries.map { it.name to it.art } +
            listOf("IdleBlink" to Bitto.idleBlink, "ThinkingBlink" to Bitto.thinkingBlink, "SearchingBlink" to Bitto.searchingBlink)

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

    @Test fun bittoSheets() {
        for ((name, bg, _) in themes) {
            val cells = bittoFrames.map { (n, v) -> n to pair(v.pixels(), HdTwins.of(v)?.pixels()) }
            assertTrue(ArtPreview.sheet("bitto-$name.png", cells, bg, columns = 4).exists())
        }
        // The empty-state box (48dp) and the top-bar box (24dp) on the check phone, as PixelImage picks and scales them.
        val (_, bg, _) = themes[0]
        val device = bittoFrames.map { (n, v) ->
            fun at(box: Float): Pixels {
                val art = HdTwins.pick(v, box, phone, nearest = false)
                return art.pixels().scaled(PixelArt.integerScale(art.viewportWidth.toInt(), box, phone))
            }
            n to sideBySide(at(48f), at(24f))
        }
        assertTrue(ArtPreview.sheet("bitto-device-420dpi.png", device, bg, columns = 7).exists())
    }

    /** The launcher foreground on its gold background with the 66dp safe circle in red, at 1dp per pixel, x4. */
    @Test fun launcherSheet() {
        val gold = 0xFFFFC83D.toInt(); val red = 0xFFFF0000.toInt()
        val canvas = Array(108) { y -> IntArray(108) { x -> if (abs(hypot(x + 0.5 - 54, y + 0.5 - 54) - 33) < 0.5) red else gold } }
        BittoHd.idle.pixels().forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c != 0) canvas[IconXml.ICON_ORIGIN + y][IconXml.ICON_ORIGIN + x] = c } }
        assertTrue(ArtPreview.sheet("launcher-x4.png", listOf("foreground, 66dp safe circle" to canvas.scaled(4)), gold, columns = 1).exists())
    }
}
