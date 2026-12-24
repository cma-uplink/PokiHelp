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
            val dark = name == "dark"
            val navs = listOf(IconMeaning.Home, IconMeaning.Dex, IconMeaning.Calc, IconMeaning.Teams, IconMeaning.Meta)
            val cells = IconMeaning.entries.map { m -> AppIcons.get(m, dark).let { v -> m.name to v.pixels().scaled(192 / v.viewportWidth.toInt()) } } +
                navs.flatMap { m -> listOf(true, false).map { lit -> WardekoIcons.nav(m, lit).let { v -> "${m.name} ${if (lit) "lit" else "unlit"}" to v.pixels().scaled(192 / v.viewportWidth.toInt()) } } }
            assertTrue(ArtPreview.sheet("app-icons-$name.png", cells, bg, columns = 8).exists())
        }
    }

    /** One contact sheet of the redesign icons: every grid on the light page and on the dark page, then the five bottom-bar icons lit and unlit. */
    @Test fun wardekoContactSheet() {
        val light = PokiLightColors.background.toArgb(); val dark = PokiDarkColors.background.toArgb()
        fun cell(v: ImageVector, bg: Int): Pixels = v.pixels().scaled(8).let { px -> Array(px.size + 16) { y -> IntArray(px[0].size + 16) { x -> px.getOrNull(y - 8)?.getOrNull(x - 8)?.takeIf { it != 0 } ?: bg } } }
        val navs = listOf("nav-home", "nav-dex", "nav-calc", "nav-teams", "nav-meta")
        val cells = WardekoIcons.grids.keys.map { "$it light" to cell(WardekoIcons.vector(it, IconColouring.Light), light) } +
            WardekoIcons.grids.keys.map { "$it dark" to cell(WardekoIcons.vector(it, IconColouring.Dark), dark) } +
            navs.map { "$it lit" to cell(WardekoIcons.vector(it, IconColouring.Dark), dark) } +
            navs.map { "$it unlit" to cell(WardekoIcons.vector(it, IconColouring.Unlit), dark) }
        assertTrue(ArtPreview.sheet("wardeko-icons.png", cells, light, columns = 8).exists())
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

    /**
     * The update dialog's walk: the four Walking frames and the pose it ends on, the full size x2 beside the small one x4, on the
     * light page then the dark one (with the light rim).
     */
    @Test fun walkSheet() {
        val shown = (0 until BittoPose.Walking.frames).map { BittoPose.Walking to it } + (BittoPose.Celebrating to 0)
        val cells = themes.flatMap { (name, bg, _) ->
            shown.map { (p, f) ->
                fun drawn(size: Int) = bittoPixels(stance(p, f), size).let { px -> if (name == "dark") px.map { r -> r.map { if (it == Bitto.INK) Bitto.RIM else it }.toIntArray() }.toTypedArray() else px }
                val px = sideBySide(drawn(Bitto.FULL).scaled(2), drawn(Bitto.SMALL).scaled(4), gap = 8)
                "$name ${p.name} f$f" to Array(px.size + 16) { y -> IntArray(px[0].size + 16) { x -> px.getOrNull(y - 8)?.getOrNull(x - 8)?.takeIf { it != 0 }?.let { c -> if (c ushr 24 == 255) c else blend(c, bg) } ?: bg } }
            }
        }
        assertTrue(ArtPreview.sheet("walk-frames.png", cells, themes[0].second, columns = shown.size).exists())
    }

    /** [c], a see-through ink pixel, over [bg]. */
    private fun blend(c: Int, bg: Int): Int {
        val a = (c ushr 24) / 255f
        fun ch(s: Int) = (((c shr s) and 0xFF) * a + ((bg shr s) and 0xFF) * (1 - a)).toInt() shl s
        return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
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
