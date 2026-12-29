package app.pokihelp.feature.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import kotlin.math.roundToInt

// Print colours: black and greys that photocopy cleanly (V10a), whatever the app's theme.
private const val INK = Color.BLACK
private const val MUTED = 0xFF444444.toInt()
private const val CELL = 0xFF999999.toInt()
private const val HAIR = 0xFFCCCCCC.toInt()

/** An A4 page in points, as a PDF counts it. */
private const val PDF_W = 595
private const val PDF_H = 842

/** The PNG of a page: 1191 x 1685 pixels. */
const val SHEET_PNG_SCALE = 1.5f

/** One paint per style: the phone's sans-serif, regular or medium. Not shared between threads. */
class SheetFonts {
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val paints = SheetText.entries.associateWith { st ->
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = if (st.semi) medium else regular
            textSize = st.px
            color = if (st.muted) MUTED else INK
        }
    }

    fun paint(style: SheetText): Paint = paints.getValue(style)
    val measure: SheetMeasure = { t, st -> paint(st).measureText(t) }
}

/** Draws [page] in CSS pixels on a canvas the caller has scaled. */
fun drawSheetPage(c: Canvas, page: SheetPage, fonts: SheetFonts) {
    val fill = Paint()
    fun solid(x: Float, y: Float, right: Float, bottom: Float, ink: Int) = c.drawRect(x, y, right, bottom, fill.apply { color = ink })
    fun outline(r: SheetRect, ink: Int) {
        solid(r.x, r.y, r.right, r.y + 1f, ink)
        solid(r.x, r.bottom - 1f, r.right, r.bottom, ink)
        solid(r.x, r.y, r.x + 1f, r.bottom, ink)
        solid(r.right - 1f, r.y, r.right, r.bottom, ink)
    }
    for (r in page.rects) when (r.kind) {
        RectKind.FRAME -> Unit // drawn last, over the greys
        RectKind.CELL -> outline(r, CELL)
        RectKind.RULE -> solid(r.x, r.y, r.right, r.bottom, INK)
        RectKind.HAIR -> solid(r.x, r.y, r.right, r.bottom, HAIR)
    }
    page.rects.filter { it.kind == RectKind.FRAME }.forEach { outline(it, INK) }
    for (l in page.lines) {
        val p = fonts.paint(l.style)
        val fm = p.fontMetrics
        c.drawText(l.text, l.x, l.y + (l.style.lineHeight - (fm.descent - fm.ascent)) / 2 - fm.ascent, p)
    }
}

/** Every page into one A4 PDF written to [out]. Throws [java.io.IOException] when the write fails. */
fun writeSheetPdf(out: OutputStream, pages: List<SheetPage>, fonts: SheetFonts) {
    val doc = PdfDocument()
    try {
        pages.forEachIndexed { i, p ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PDF_W, PDF_H, i + 1).create())
            page.canvas.scale(PDF_W / SheetSpec.W, PDF_H / SheetSpec.H)
            drawSheetPage(page.canvas, p, fonts)
            doc.finishPage(page)
        }
        doc.writeTo(out)
    } finally {
        doc.close()
    }
}

/** [page] as a white bitmap at [SHEET_PNG_SCALE]. Throws [IllegalStateException] when it can't be made (out of memory). */
fun renderSheetBitmap(page: SheetPage, fonts: SheetFonts): Bitmap {
    val bmp = try {
        Bitmap.createBitmap((SheetSpec.W * SHEET_PNG_SCALE).roundToInt(), (SheetSpec.H * SHEET_PNG_SCALE).roundToInt(), Bitmap.Config.ARGB_8888)
    } catch (e: OutOfMemoryError) {
        throw IllegalStateException("not enough memory for the sheet", e)
    }
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)
    c.scale(SHEET_PNG_SCALE, SHEET_PNG_SCALE)
    drawSheetPage(c, page, fonts)
    return bmp
}
