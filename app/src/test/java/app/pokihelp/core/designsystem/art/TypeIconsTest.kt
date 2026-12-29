package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.contrastRatio
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The 18 type symbols: ink-ringed, in the margins, readable on their chip, and each with its own silhouette on every grid. */
class TypeIconsTest {
    private val ink = VoxelIcons.INK.toArgb()
    private val grids = listOf(16, 24, 32)
    private val phone = 2.625f // the 420dpi check phone
    private val cream = 0xFFF4EEDC.toInt()
    private val dark = 0xFF121430.toInt()

    private fun all(grid: Int) = ALL_TYPES.associateWith { TypeIcons.paint(it, grid) }

    /** [type]'s symbol as [TypeIcon] draws it in a [dp] box on the check phone. */
    private fun onPhone(type: String, dp: Float): Pixels =
        TypeIcons.fit(dp, phone).let { (grid, k) -> TypeIcons.paint(type, grid).scaled(k) }

    private fun Pixels.on(fill: Int, pad: Int): Pixels =
        Array(size + 2 * pad) { y -> IntArray(this[0].size + 2 * pad) { x -> getOrNull(y - pad)?.getOrNull(x - pad)?.takeIf { it != 0 } ?: fill } }

    @Test fun everyTypeHasItsOwnSymbolOnEveryGrid() {
        for (n in grids) {
            all(n).forEach { (t, px) ->
                assertEquals("$t grid", n, px.size)
                assertEquals("$t $n: fill outside the ink ring", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
                assertTrue("$t $n is too small", px.opaqueCount() > n * n * 0.3)
                val b = px.bounds()!!
                if (n == 32) assertTrue("$t margin ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
            }
        }
        assertTrue(TypeIcons.paint("fire", 32).sameAs(TypeIcons.paint("Fire", 32)))
        assertTrue("an unknown type reads as Normal, like its colours", TypeIcons.paint("Normal", 32).sameAs(TypeIcons.paint("???", 32)))
    }

    /** Colour-blind players tell them apart by outline alone. Any two differ in 19% of the pixels they cover (14% on the tiny 16 grid). */
    @Test fun noTwoSymbolsShareASilhouette() {
        for (n in grids) {
            val shapes = all(n).mapValues { (_, v) -> v.flatMap { row -> row.map { it != 0 } } }.toList()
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
            for (n in grids) for (bg in listOf(c.chip, c.tint, Color(if (darkTheme) dark else cream))) {
                val px = TypeIcons.paint(t, n).flatMap { it.toList() }.filter { it != 0 }
                val share = px.count { contrastRatio(Color(it), bg) >= 3f }.toDouble() / px.size
                assertTrue("$t $n on $bg: only $share stands out", contrastRatio(VoxelIcons.INK, bg) >= 3f || share >= 0.25)
            }
        }
    }

    /** The bitmap the app draws is the art at a whole-number scale: every art pixel a solid k x k block. */
    @Test fun enlargedArtIsExact() {
        val art = TypeIcons.paint("Dragon", 24)
        val flat = TypeIcons.enlarged(art, 3)
        assertEquals(72 * 72, flat.size)
        assertTrue(Array(72) { y -> IntArray(72) { x -> flat[y * 72 + x] } }.sameAs(art.scaled(3)))
    }

    @Test fun aSymbolInItsBoxIsNeverBigger() {
        assertEquals(24 to 3, TypeIcons.fit(32f, 2f)) // 36dp
        assertEquals(32 to 2, TypeIcons.fit(32f, 2f, inBox = true))
        for (density in listOf(1.5f, 2f, 2.625f, 3f, 3.5f, 4f)) TypeIcons.fit(32f, density, inBox = true).let { (grid, k) -> assertTrue("$density", grid * k <= 32 * density) }
    }

    @Test fun belowTheSmallestGridTheSymbolIsTheSmallestArt() {
        assertEquals(16 to 1, TypeIcons.fit(14f, 0.75f))
        assertEquals(16 to 1, TypeIcons.fit(14f, 1f))
        assertEquals(32 to 1, TypeIcons.fit(14f, phone))
        assertEquals(24 to 2, TypeIcons.fit(16f, phone))
        assertEquals(24 to 2, TypeIcons.fit(14f, 3f))
        assertEquals(24 to 3, TypeIcons.fit(16f, 4f))
    }

    /** Whole-number scales only, and never taller than the space inside the chip's 1dp border. */
    @Test fun symbolsFitTheirChipAtEveryDensity() {
        for (d in listOf(1f, 1.5f, 2f, 2.625f, 2.75f, 3f, 3.5f, 4f)) for (s in listOf(ChipSize.Full)) { // the Symbol size has no border
            val side = TypeIcons.fit(s.symbol.value, d).let { (grid, k) -> grid * k } / d
            assertTrue("$s at $d draws ${side}dp", side >= 10f && side <= s.height.value - 2f)
        }
    }

    @Test fun previewSheets() {
        for ((name, bg) in listOf("cream" to cream, "dark" to dark)) {
            ArtPreview.sheet("type-icons-$name.png", ALL_TYPES.map { it to TypeIcons.paint(it, 32).scaled(4) }, bg, columns = 6)
            val sizes = ALL_TYPES.map { t -> t to sideBySide(sideBySide(onPhone(t, 16f), onPhone(t, 24f)), onPhone(t, 48f)) }
            ArtPreview.sheet("type-icons-sizes-$name.png", sizes, bg, columns = 6)
            val chips = ALL_TYPES.map { t ->
                val fill = pokiTypeColors(bg == dark)[t].chip.toArgb()
                t to sideBySide(sideBySide(onPhone(t, 16f).on(fill, 4), onPhone(t, 24f).on(fill, 4)), onPhone(t, 48f).on(fill, 4))
            }
            ArtPreview.sheet("type-icons-chips-$name.png", chips, bg, columns = 6)
        }
        for (n in listOf(16, 24)) ArtPreview.sheet("type-icons-grid$n.png", ALL_TYPES.map { it to TypeIcons.paint(it, n).on(pokiTypeColors(false)[it].chip.toArgb(), 2).scaled(96 / n) }, cream, columns = 6)
    }

    /** Every chip in both sizes with its real font, border and padding, at [d] px per dp: what [TypeChip] lays out with room. */
    private fun chipSheet(file: String, d: Float, bg: Int) {
        val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, java.io.File("src/main/res/font/app_pixel.ttf"))
        val cells = listOf(ChipSize.Full).flatMap { s ->
            ALL_TYPES.map { t ->
                val c = pokiTypeColors(bg == dark)[t]
                val art = TypeIcons.fit(s.symbol.value, d).let { (grid, k) -> TypeIcons.paint(t, grid).scaled(k) }
                val f = font.deriveFont(13f * d)
                val pad = (8 * d).toInt()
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
