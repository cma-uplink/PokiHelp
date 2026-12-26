package app.pokihelp.core.designsystem.art

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jushi v3's idle pose ([jushiIdle]) for the owner to approve before the other poses are drawn: the 96 and 48 grids at 6x, then
 * both at 2x (phone size), on the light parchment page and on the dark navy page, where the ink outline turns to the light rim.
 * Written to build/jushi/jushi-idle-v3.png.
 */
class JushiPreviewTest {
    private fun dark(px: Pixels): Pixels = Array(px.size) { y -> IntArray(px[y].size) { x -> if (px[y][x] == Bitto.INK) Bitto.RIM else px[y][x] } }

    @Test fun idlePreview() {
        val big = jushiIdlePixels(Bitto.FULL); val small = jushiIdlePixels(Bitto.SMALL)
        assertTrue(big.sumOf { r -> r.count { it == Bitto.INK } } > Bitto.FULL)
        for (px in listOf(big, small)) {
            val n = px.size
            val top = px.indexOfFirst { r -> r.any { it ushr 24 != 0 } }
            val left = (0 until n).first { x -> px.any { it[x] ushr 24 != 0 } }; val right = (n - 1 downTo 0).first { x -> px.any { it[x] ushr 24 != 0 } }
            println("Jushi $n: top row $top, columns $left..$right")
        }
        val pad = 24; val label = 28
        val items = listOf(big to 6, small to 6, big to 2, small to 2)
        val width = pad + items.sumOf { (px, k) -> px.size * k + pad }
        val height = label + pad + 96 * 6 + pad
        val img = BufferedImage(width, height * 2, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        for ((row, isDark) in listOf(false, true).withIndex()) {
            val top = row * height
            g.color = Color(if (isDark) 0xFF0C0D26.toInt() else 0xFFFBF6EA.toInt(), true); g.fillRect(0, top, width, height)
            g.color = Color(if (isDark) 0xFFF6EEDA.toInt() else 0xFF2A1F35.toInt(), true); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 16)
            g.drawString("Jushi v3 · Idle · ${if (isDark) "dark page" else "light page"}   —   96 grid ×6 · 48 grid ×6 · phone size: 96 ×2 · 48 ×2", pad, top + 20)
            var x = pad
            for ((px, k) in items) {
                val shown = if (isDark) dark(px) else px
                val y0 = top + label + pad + (96 * 6 - px.size * k)
                for (y in px.indices) for (xx in px[y].indices) {
                    val c = shown[y][xx]; if (c ushr 24 == 0) continue
                    g.color = Color(c, true); g.fillRect(x + xx * k, y0 + y * k, k, k)
                }
                x += px.size * k + pad
            }
        }
        g.dispose()
        val out = File("build/jushi/jushi-idle-v3.png"); out.parentFile.mkdirs()
        ImageIO.write(img, "png", out)
        assertTrue(out.length() > 0)
    }
}
