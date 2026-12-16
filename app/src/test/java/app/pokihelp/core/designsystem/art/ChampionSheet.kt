package app.pokihelp.core.designsystem.art

import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.hypot

/** The sheet the owner chooses from: A, B and C large, then at real phone sizes and as launcher icons, beside today's Bitto. */
internal object ChampionSheet {
    private val cream = Color(0xFFF9EC)
    private val navy = Color(0x171A36)
    private const val LEFT = 250
    private const val COL = 540
    private const val BIG = 530
    private const val SMALL = 440

    private fun Graphics2D.art(px: Array<IntArray>, x: Int, y: Int, k: Int) = px.forEachIndexed { j, row ->
        row.forEachIndexed { i, c -> if (c != 0) { color = Color(c, true); fillRect(x + i * k, y + j * k, k, k) } }
    }

    /**
     * The middle 72dp of the adaptive icon at 5 px per dp: gold with a soft glow, the figure's ([cx], [cy]) in the centre, [k] px per art pixel.
     * Columns from [cut] on are left out, so no sliver of a hand shows at the edge.
     */
    private fun icon(px: Array<IntArray>, cx: Int, cy: Int, k: Int, cut: Int): BufferedImage {
        val n = 360
        val img = BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        for (y in 0 until n step 5) for (x in 0 until n step 5) {
            val r = hypot(x + 2.5 - n / 2, y + 2.5 - n * .42)
            g.color = Color(if (r < 95) 0xFFE58A else if (r < 150) 0xFFD75E else 0xFFC83D); g.fillRect(x, y, 5, 5)
        }
        // No floor shadow on an icon: keep solid pixels only.
        g.art(px.map { row -> IntArray(row.size) { if (it < cut && row[it] ushr 24 == 255) row[it] else 0 } }.toTypedArray(), n / 2 - cx * k, n / 2 - cy * k, k)
        g.dispose()
        return img
    }

    private fun Graphics2D.circle(img: BufferedImage, x: Int, y: Int, d: Int) {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        val old = clip
        clip = Ellipse2D.Float(x.toFloat(), y.toFloat(), d.toFloat(), d.toFloat())
        drawImage(if (d == img.width) img else img.getScaledInstance(d, d, java.awt.Image.SCALE_AREA_AVERAGING), x, y, d, d, null)
        clip = old
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF)
    }

    fun write(file: File, today: Array<IntArray>?): File {
        val img = BufferedImage(LEFT + 3 * COL, 2 * BIG + 2 * SMALL, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        fun label(s: String, x: Int, y: Int, size: Int, bg: Color) {
            g.color = if (bg == cream) Color(0x2A1B45) else Color(0xF1ECFF); g.font = Font(Font.SANS_SERIF, Font.BOLD, size); g.drawString(s, x, y)
        }
        val names = mapOf(ChampionOption.A to "A  Compact", ChampionOption.B to "B  Heroic", ChampionOption.C to "C  Sleek")
        val icons = mapOf(ChampionOption.A to Triple(46, 38, 4), ChampionOption.B to Triple(48, 33, 5), ChampionOption.C to Triple(48, 33, 5))
        for ((row, bg) in listOf(cream, navy).withIndex()) {
            val y = row * BIG
            g.color = bg; g.fillRect(0, y, img.width, BIG)
            label("Today", 60, y + 190, 24, bg)
            today?.let { g.art(it, 50, y + 210, 3) }
            for (o in ChampionOption.entries) {
                val x = LEFT + o.ordinal * COL
                label(names.getValue(o), x + 20, y + 36, 28, bg)
                g.art(Cel(96).apply(o.draw).argb(), x + 30, y + 40, 5)
            }
            val sy = 2 * BIG + row * SMALL
            g.color = bg; g.fillRect(0, sy, img.width, SMALL)
            label("On a phone", 20, sy + 60, 22, bg)
            label("48dp, 24dp and", 20, sy + 92, 18, bg); label("the app icon", 20, sy + 116, 18, bg)
            today?.let { g.art(it, 20, sy + 150, 2); g.art(it, 140, sy + 198, 1) }
            for (o in ChampionOption.entries) {
                val x = LEFT + o.ordinal * COL
                val full = Cel(96).apply(o.draw).argb()
                g.art(full, x + 20, sy + 60, 1)
                g.art(Cel(48).apply(o.draw).argb(), x + 44, sy + 190, 1)
                val (cx, cy, k) = icons.getValue(o)
                val ic = icon(full, cx, cy, k, if (o == ChampionOption.A) 96 else 76)
                g.circle(ic, x + 6, sy + 270, 126)
                g.circle(ic, x + 155, sy + 40, 360)
            }
        }
        g.dispose()
        file.parentFile?.mkdirs()
        ImageIO.write(img, "png", file)
        return file
    }
}
