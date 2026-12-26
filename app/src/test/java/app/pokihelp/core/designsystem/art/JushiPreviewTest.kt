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
 * Jushi v4's hand-placed idle pose ([JushiSprite]) for the owner to approve. Checks the grid, then writes
 * build/jushi/jushi-idle-v4.png: the 32 grid at 12x with a faint pixel grid, at 12x clean, and at phone size (6x for the big slot,
 * 3x for the small one), on the light parchment page and on the dark navy page, where the ink outline turns to the light rim.
 */
class JushiPreviewTest {
    private val ink = JushiSprite.palette.getValue('o')

    @Test fun gridIsWhole() {
        assertEquals(32, JushiSprite.GRID.size)
        JushiSprite.GRID.forEachIndexed { y, row ->
            assertEquals("row $y", 32, row.length)
            row.forEach { c -> assertTrue("row $y: '$c'", c == '.' || c in JushiSprite.palette) }
        }
        assertTrue(JushiSprite.GRID.all { it.last() == '.' })
    }

    @Test fun idlePreview() {
        val grid = JushiSprite.GRID
        val items = listOf(12 to true, 12 to false, 6 to false, 3 to false)
        val pad = 24; val label = 30
        val width = pad + items.sumOf { (k, _) -> 32 * k + pad }
        val height = label + pad + 32 * 12 + pad
        val img = BufferedImage(width, height * 2, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        for ((row, dark) in listOf(false, true).withIndex()) {
            val top = row * height
            g.color = Color(if (dark) 0xFF0C0D26.toInt() else 0xFFFBF6EA.toInt(), true); g.fillRect(0, top, width, height)
            g.color = Color(if (dark) 0xFFF6EEDA.toInt() else 0xFF2A1F35.toInt(), true); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 16)
            g.drawString("Jushi v4 · Idle · ${if (dark) "dark page" else "light page"}   —   32 grid ×12 (pixel grid shown) · ×12 · phone size ×6 (big slot) · ×3 (small slot)", pad, top + 22)
            var x = pad
            for ((k, lines) in items) {
                val y0 = top + label + pad + 32 * 12 - 32 * k
                grid.forEachIndexed { y, r ->
                    r.forEachIndexed { xx, c ->
                        if (c == '.') return@forEachIndexed
                        val argb = JushiSprite.palette.getValue(c).let { if (dark && it == ink) Bitto.RIM else it }
                        g.color = Color(argb, true); g.fillRect(x + xx * k, y0 + y * k, k, k)
                    }
                }
                if (lines) {
                    g.color = if (dark) Color(255, 255, 255, 34) else Color(40, 30, 60, 30)
                    for (i in 0..32) { g.drawLine(x + i * k, y0, x + i * k, y0 + 32 * k); g.drawLine(x, y0 + i * k, x + 32 * k, y0 + i * k) }
                }
                x += 32 * k + pad
            }
        }
        g.dispose()
        val out = File("build/jushi/jushi-idle-v4.png"); out.parentFile.mkdirs()
        ImageIO.write(img, "png", out)
        assertTrue(out.length() > 0)
    }
}
