package app.pokihelp.feature.teams.share

import app.pokihelp.core.designsystem.art.SpriteSlotArt
import java.awt.Font
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Draws a [cardLayout] with AWT, op for op as ShareCardRenderer does on Android, so the card can be looked at without a phone.
 * Stand-ins: the silhouette for every sprite (no network) and a narrowed SansSerif bold for the phone's condensed sans.
 */
internal class SharePreview {
    private val pixel = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/app_pixel.ttf"))
    private val sans = Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(AffineTransform.getScaleInstance(0.86, 1.0))
    private val g0 = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
    }

    private fun font(style: CardText, scale: Float = 1f) = if (style.pixel) pixel.deriveFont(style.px.toFloat()) else sans.deriveFont(style.px * scale)

    val measure: CardMeasure = { t, style -> font(style).getStringBounds(t, g0.fontRenderContext).width.toFloat() }

    /** Launcher vectors: each path's fill and its 3-unit rectangles ("M48,21h12v3h-12z"). */
    private val launcher: List<Pair<Int, List<IntArray>>> by lazy {
        listOf("ic_launcher_background", "ic_launcher_foreground").flatMap { name ->
            val xml = File("src/main/res/drawable/$name.xml").readText()
            Regex("""fillColor="#([0-9A-F]{6})"\s+android:pathData="([^"]+)"""").findAll(xml).map { m ->
                val rects = Regex("""M(\d+),(\d+)h(\d+)v(\d+)""").findAll(m.groupValues[2]).map { r -> r.groupValues.drop(1).map(String::toInt).toIntArray() }.toList()
                (0xFF000000.toInt() or m.groupValues[1].toInt(16)) to rects
            }.toList()
        }
    }

    fun draw(input: CardInput, file: String): CardLayout {
        val l = cardLayout(input, measure)
        val img = BufferedImage(l.width, l.height, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        fun rect(r: CardRect, argb: Int) { g.color = java.awt.Color(argb, true); g.fillRect(r.x, r.y, r.w, r.h) }
        fun cross(x: Int, y: Int, w: Int, h: Int, step: Int, argb: Int) {
            rect(CardRect(x + step, y, w - 2 * step, h), argb); rect(CardRect(x, y + step, w, h - 2 * step), argb)
        }
        fun art(r: CardRect, w: Int, h: Int, px: IntArray, tint: Int? = null) {
            val k = maxOf(1, minOf(r.w / w, r.h / h))
            val left = r.x + (r.w - w * k) / 2
            val top = r.y + (r.h - h * k) / 2
            for (i in px.indices) if (px[i] ushr 24 != 0) rect(CardRect(left + (i % w) * k, top + (i / w) * k, k, k), tint ?: px[i])
        }
        for (op in l.ops) when (op) {
            is CardOp.Box -> {
                val r = op.r
                if (op.shadow > 0) cross(r.x + op.shadow, r.y + op.shadow, r.w, r.h, op.border, op.shadowColor)
                cross(r.x, r.y, r.w, r.h, op.border, op.edge)
                cross(r.x + op.border, r.y + op.border, r.w - 2 * op.border, r.h - 2 * op.border, op.border, op.fill)
            }
            is CardOp.Fill -> rect(op.r, op.color)
            is CardOp.Pixels -> art(op.r, op.w, op.h, op.argb)
            is CardOp.Sprite -> {
                val b = op.r
                val v = SpriteSlotArt.silhouette
                art(CardRect(b.x + b.w / 8, b.y + b.h / 8, b.w * 3 / 4, b.h * 3 / 4), v.viewportWidth.toInt(), v.viewportHeight.toInt(), vectorPixels(v), op.silhouette)
            }
            is CardOp.AppIcon -> {
                val k = op.r.w / 108.0
                for ((argb, rects) in launcher) for (q in rects) {
                    rect(CardRect(op.r.x + (q[0] * k).toInt(), op.r.y + (q[1] * k).toInt(), (q[2] * k).toInt(), (q[3] * k).toInt()), argb)
                }
            }
            is CardOp.Qr -> {
                rect(op.r, op.light)
                for (y in 0 until op.code.size) for (x in 0 until op.code.size) if (op.code[x, y]) {
                    rect(CardRect(op.r.x + (x + CardSpec.QR_QUIET) * op.cell, op.r.y + (y + CardSpec.QR_QUIET) * op.cell, op.cell, op.cell), op.dark)
                }
            }
            is CardOp.Text -> {
                g.font = font(op.style, op.scale)
                g.color = java.awt.Color(op.color, true)
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, if (op.style.pixel) RenderingHints.VALUE_TEXT_ANTIALIAS_OFF else RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                val fm = g.fontMetrics
                g.drawString(op.text, op.x, op.y + (op.style.lineHeight - (fm.ascent + fm.descent)) / 2 + fm.ascent)
            }
        }
        g.dispose()
        File("build/art-preview").mkdirs()
        ImageIO.write(img, "png", File("build/art-preview/$file"))
        return l
    }
}
