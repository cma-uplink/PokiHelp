package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.contrastRatio
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The 18 type symbols: ink-ringed, in the margins, readable on their chip, and each with its own silhouette on every grid. */
class TypeIconsTest {
    private val ink = VoxelIcons.INK.toArgb()
    private val grids = listOf(16, 24, 32)
    private val phone = 2.625f // the 420dpi check phone
    private val cream = 0xFFF4EEDC.toInt()
    private val dark = 0xFF121430.toInt()

    /** [type]'s symbol as [TypeIcon] draws it in a [dp] box on the check phone. */
    private fun onPhone(type: String, dp: Float): Pixels =
        TypeIcons.fit(dp, phone).let { (grid, k) -> TypeIcons.of(type, grid).pixels().scaled(k) }

    private fun Pixels.on(fill: Int, pad: Int): Pixels =
        Array(size + 2 * pad) { y -> IntArray(this[0].size + 2 * pad) { x -> getOrNull(y - pad)?.getOrNull(x - pad)?.takeIf { it != 0 } ?: fill } }

    @Test fun everyTypeHasItsOwnSymbolOnEveryGrid() {
        for (n in grids) {
            assertEquals(18, TypeIcons.all(n).values.distinct().size)
            TypeIcons.all(n).forEach { (t, v) ->
                val px = v.pixels()
                assertEquals("$t grid", n, px.size)
                assertEquals("$t $n: fill outside the ink ring", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
                assertTrue("$t $n is too small", px.opaqueCount() > n * n * 0.3)
                val b = px.bounds()!!
                if (n == 32) assertTrue("$t margin ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
            }
        }
        assertSame(TypeIcons.of("fire"), TypeIcons.of("Fire"))
        assertSame("an unknown type reads as Normal, like its colours", TypeIcons.of("Normal"), TypeIcons.of("???"))
    }

    /** Colour-blind players tell them apart by outline alone. Any two differ in 19% of the pixels they cover (14% on the tiny 16 grid). */
    @Test fun noTwoSymbolsShareASilhouette() {
        for (n in grids) {
            val shapes = TypeIcons.all(n).mapValues { (_, v) -> v.pixels().flatMap { row -> row.map { it != 0 } } }.toList()
            for (i in shapes.indices) for (j in i + 1 until shapes.size) {
                val (a, b) = shapes[i].second to shapes[j].second
                val apart = a.indices.count { a[it] != b[it] }.toDouble() / a.indices.count { a[it] || b[it] }
                assertTrue("${shapes[i].first} and ${shapes[j].first} on $n differ by only $apart", apart >= if (n == 16) 0.14 else 0.19)
            }
        }
    }

    /** The ink ring stands 3:1 off the chip and the page; where the ground is too dark for that, a quarter of the symbol does. */
    @Test fun symbolsStandOutOnTheirChipAndPage() {
        for (darkTheme in listOf(false, true)) ALL_TYPES.forEach { t ->
            val c = pokiTypeColors(darkTheme)[t]
            val px = TypeIcons.of(t).pixels().flatMap { it.toList() }.filter { it != 0 }
            for (bg in listOf(c.chip, c.tint, Color(if (darkTheme) dark else cream))) {
                val share = px.count { contrastRatio(Color(it), bg) >= 3f }.toDouble() / px.size
                assertTrue("$t on $bg: only $share stands out", contrastRatio(VoxelIcons.INK, bg) >= 3f || share >= 0.25)
            }
        }
    }

    /** Whole-number scales only, and never taller than the space inside the chip's 1dp border. */
    @Test fun symbolsFitTheirChipAtEveryDensity() {
        for (d in listOf(1f, 1.5f, 2f, 2.625f, 2.75f, 3f, 3.5f, 4f)) for (s in ChipSize.entries) {
            val side = TypeIcons.fit(s.symbol.value, d).let { (grid, k) -> grid * k } / d
            assertTrue("$s at $d draws ${side}dp", side >= 10f && side <= s.height.value - 2f)
        }
    }

    @Test fun previewSheets() {
        for ((name, bg) in listOf("cream" to cream, "dark" to dark)) {
            ArtPreview.sheet("type-icons-$name.png", ALL_TYPES.map { it to TypeIcons.of(it).pixels().scaled(4) }, bg, columns = 6)
            val sizes = ALL_TYPES.map { t -> t to sideBySide(sideBySide(onPhone(t, 16f), onPhone(t, 24f)), onPhone(t, 48f)) }
            ArtPreview.sheet("type-icons-sizes-$name.png", sizes, bg, columns = 6)
            val chips = ALL_TYPES.map { t ->
                val fill = pokiTypeColors(bg == dark)[t].chip.toArgb()
                t to sideBySide(sideBySide(onPhone(t, 16f).on(fill, 4), onPhone(t, 24f).on(fill, 4)), onPhone(t, 48f).on(fill, 4))
            }
            ArtPreview.sheet("type-icons-chips-$name.png", chips, bg, columns = 6)
        }
        for (n in listOf(16, 24)) ArtPreview.sheet("type-icons-grid$n.png", ALL_TYPES.map { it to TypeIcons.of(it, n).pixels().on(pokiTypeColors(false)[it].chip.toArgb(), 2).scaled(96 / n) }, cream, columns = 6)
    }

    /** Every chip in both sizes with its real font, border and padding, at [d] px per dp: what [TypeChip] lays out with room. */
    private fun chipSheet(file: String, d: Float, bg: Int) {
        val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, java.io.File("src/main/res/font/departure_mono.otf"))
        val cells = ChipSize.entries.flatMap { s ->
            ALL_TYPES.map { t ->
                val c = pokiTypeColors(bg == dark)[t]
                val art = TypeIcons.fit(s.symbol.value, d).let { (grid, k) -> TypeIcons.of(t, grid).pixels().scaled(k) }
                val f = font.deriveFont((if (s == ChipSize.Sm) 11f else 13f) * d)
                val pad = ((if (s == ChipSize.Sm) 6 else 8) * d).toInt()
                val textX = pad + art.size + (3 * d).toInt()
                val h = (s.height.value * d).toInt()
                val textW = f.getStringBounds(t.uppercase(), java.awt.font.FontRenderContext(null, false, false)).width.toInt()
                val img = java.awt.image.BufferedImage(textX + textW + pad, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                g.color = java.awt.Color(ink)
                g.fillRect(0, 0, img.width, h)
                g.color = java.awt.Color(c.chip.toArgb())
                val line = d.toInt()
                g.fillRect(line, line, img.width - 2 * line, h - 2 * line)
                g.color = java.awt.Color(c.onChip.toArgb())
                g.font = f
                g.drawString(t.uppercase(), textX, (h + f.createGlyphVector(g.fontRenderContext, "H").visualBounds.height.toInt()) / 2)
                g.dispose()
                art.forEachIndexed { y, row -> row.forEachIndexed { x, p -> if (p != 0) img.setRGB(pad + x, (h - art.size) / 2 + y, p) } }
                s.name to Array(h) { y -> IntArray(img.width) { x -> img.getRGB(x, y) } }
            }
        }
        assertTrue(ArtPreview.sheet(file, cells, bg, columns = 6).exists())
    }

    @Test fun chipPreviewSheets() {
        chipSheet("type-chips-420dpi-cream.png", phone, cream)
        chipSheet("type-chips-480dpi-dark.png", 3f, dark)
    }
}
