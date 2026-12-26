package app.pokihelp.core.designsystem.art

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jushi's hand-placed idle pose ([JushiSprite]) for the owner to approve before the other poses are drawn. Checks the grids, then
 * writes build/jushi/jushi-idle-v2.png: the 64 grid at 8x with a faint pixel grid, the 64 and the 32 at 8x, and both at 3x (phone
 * size), on the light parchment page and on the dark navy page, where the ink outline turns to the light rim.
 */
class JushiPreviewTest {
    private val ink = JushiSprite.palette.getValue('o')

    private fun checkGrid(grid: List<String>, size: Int) {
        assertEquals(size, grid.size)
        grid.forEachIndexed { y, row ->
            assertEquals("row $y", size, row.length)
            row.forEach { c -> assertTrue("row $y: '$c'", c == '.' || c in JushiSprite.palette) }
        }
        assertTrue(grid.sumOf { r -> r.count { it == 'o' } } > size)
        assertTrue("touches the right or left edge", grid.all { it.first() == '.' || it.first() == 'r' } && grid.all { it.last() == '.' })
    }

    @Test fun gridsAreWhole() {
        checkGrid(JushiSprite.GRID_64, 64)
        checkGrid(JushiSprite.GRID_32, 32)
    }

    @Test fun idlePreview() {
        val k8 = 8; val pad = 24; val label = 30
        val items = listOf(Triple(JushiSprite.GRID_64, k8, true), Triple(JushiSprite.GRID_64, k8, false), Triple(JushiSprite.GRID_32, k8, false),
            Triple(JushiSprite.GRID_64, 3, false), Triple(JushiSprite.GRID_32, 3, false))
        val width = pad + items.sumOf { (g, k, _) -> g.size * k + pad }
        val height = label + pad + 64 * k8 + pad
        val img = BufferedImage(width, height * 2, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY)
        for ((row, dark) in listOf(false, true).withIndex()) {
            val top = row * height
            g.color = Color(if (dark) 0xFF0C0D26.toInt() else 0xFFFBF6EA.toInt(), true); g.fillRect(0, top, width, height)
            g.color = Color(if (dark) 0xFFF6EEDA.toInt() else 0xFF2A1F35.toInt(), true); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 16)
            g.drawString("Jushi · Idle · ${if (dark) "dark page" else "light page"}   —   64 grid ×8 (pixel grid shown) · 64 ×8 · 32 ×8 (redrawn by hand) · phone size: 64 ×3 · 32 ×3", pad, top + 22)
            var x = pad
            for ((grid, k, lines) in items) {
                val y0 = top + label + pad + 64 * k8 - grid.size * k
                grid.forEachIndexed { y, r ->
                    r.forEachIndexed { xx, c ->
                        if (c == '.') return@forEachIndexed
                        val argb = JushiSprite.palette.getValue(c).let { if (dark && it == ink) Bitto.RIM else it }
                        g.color = Color(argb, true); g.fillRect(x + xx * k, y0 + y * k, k, k)
                    }
                }
                if (lines) {
                    g.color = if (dark) Color(255, 255, 255, 34) else Color(40, 30, 60, 30)
                    for (i in 0..grid.size) { g.drawLine(x + i * k, y0, x + i * k, y0 + grid.size * k); g.drawLine(x, y0 + i * k, x + grid.size * k, y0 + i * k) }
                }
                x += grid.size * k + pad
            }
        }
        g.dispose()
        val out = File("build/jushi/jushi-idle-v2.png"); out.parentFile.mkdirs()
        ImageIO.write(img, "png", out)
        assertTrue(out.length() > 0)
    }
}
