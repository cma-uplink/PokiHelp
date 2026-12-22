package app.pokihelp.feature.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import app.pokihelp.R
import app.pokihelp.core.data.sprites.SpriteSet
import app.pokihelp.core.data.sprites.SpriteStore
import app.pokihelp.core.designsystem.components.opaqueBounds
import java.io.OutputStream
import kotlin.math.floor
import kotlin.math.roundToInt

// Print colours: near-black ink and greys that photocopy cleanly. Muted text on white is about 7:1.
private const val INK = 0xFF1A1A1A.toInt()
private const val MUTED = 0xFF555555.toInt()
private const val BAND = 0xFFE6E6E6.toInt()
private const val SHADE = 0xFFF0F0F0.toInt()

/** The PNG of page 1: 2 px per point (1190 x 1684), so a sprite pixel at 0.5 pt steps lands on whole pixels. */
const val SHEET_PX_PER_PT = 2

/** One paint per style: the phone's sans-serif (regular, or medium for weight 600), or the app's pixel font. Not shared between threads. */
class SheetFonts(context: Context) {
    private val sans = Typeface.DEFAULT
    private val sansSemi = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val mono = context.resources.getFont(R.font.app_pixel)
    private val paints = SheetText.entries.associateWith { st ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (st.mono) mono else if (st.semi) sansSemi else sans
            textSize = st.pt
            color = if (st.muted) MUTED else INK
        }
    }

    fun paint(style: SheetText): Paint = paints.getValue(style)
    val measure: SheetMeasure = { t, st -> paint(st).measureText(t) }
}

/**
 * A sprite cut to its opaque area. [w] x [h] is that area in sprite pixels. Pixel art ([pixel], gen5) is stored already
 * enlarged by a whole number without filtering, so a PDF viewer that smooths images only softens a sliver of each pixel;
 * a HOME render is stored as it is and drawn smoothly.
 */
class SpriteArt(val bitmap: Bitmap, val w: Int, val h: Int, val pixel: Boolean)

/** Pixel sprites are enlarged until the long side is about this many pixels (about 1 MB each). */
private const val SPRITE_UPSCALE_PX = 512

/** The saved file of [set] decoded, cropped and (pixel art) enlarged; null when missing, unreadable or fully clear. */
private fun spriteArt(store: SpriteStore, set: SpriteSet, id: String): SpriteArt? {
    val file = runCatching { store.file(set, id) }.getOrNull()?.takeIf { it.isFile } ?: return null
    val src = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() ?: return null
    val crop = opaqueBounds(src) ?: return null.also { src.recycle() }
    val pixel = set == SpriteSet.Gen5 || set == SpriteSet.Gen5Shiny
    val k = if (pixel) maxOf(1, SPRITE_UPSCALE_PX / maxOf(crop.width(), crop.height())) else 1
    // createBitmap hands back the source itself when nothing changes, so only spare copies are recycled.
    val cut = Bitmap.createBitmap(src, crop.left, crop.top, crop.width(), crop.height())
    val art = if (k == 1) cut else Bitmap.createScaledBitmap(cut, crop.width() * k, crop.height() * k, false)
    if (cut !== art && cut !== src) cut.recycle()
    if (src !== art) src.recycle()
    return SpriteArt(art, crop.width(), crop.height(), pixel)
}

/** Offline sprites only (spec 8.8): the saved gen5 file, else the saved HOME file (also when gen5 won't decode), else none. */
fun loadSheetSprites(store: SpriteStore, ids: List<String>, shinyIds: Set<String> = emptySet()): Map<String, SpriteArt> = ids.distinct().mapNotNull { id ->
    sheetSpriteOrder(id in shinyIds).firstNotNullOfOrNull { spriteArt(store, it, id) }?.let { id to it }
}.toMap()

/** [sheetSpriteSets], then the plain sets for a shiny slot whose shiny pack isn't downloaded, so nothing goes blank. */
internal fun sheetSpriteOrder(shiny: Boolean): List<SpriteSet> = sheetSpriteSets(shiny) + if (shiny) sheetSpriteSets(false) else emptyList()

/** A shiny slot reads the shiny folders (gen5 first, then HOME); everyone else the plain ones. */
internal fun sheetSpriteSets(shiny: Boolean): List<SpriteSet> = if (shiny) listOf(SpriteSet.Gen5Shiny, SpriteSet.HomeShiny) else listOf(SpriteSet.Gen5, SpriteSet.Home)

/** Frees the sprites' memory; they must not be drawn afterwards. */
fun recycleSprites(sprites: Map<String, SpriteArt>) = sprites.values.forEach { it.bitmap.recycle() }

/** Rounds to the 0.5 pt grid, which is the PNG's pixel grid. */
private fun snap(v: Float) = (v * SHEET_PX_PER_PT).roundToInt() / SHEET_PX_PER_PT.toFloat()

private fun drawSprite(c: Canvas, box: SheetRect, s: SpriteArt) {
    val cw = s.w.toFloat()
    val ch = s.h.toFloat()
    val (w, h) = if (s.pixel) {
        // Each sprite pixel is a whole number of 0.5 pt steps (whole pixels in the PNG), never filtered.
        val k = maxOf(1f, floor(minOf(box.w * SHEET_PX_PER_PT / cw, box.h * SHEET_PX_PER_PT / ch)))
        cw * k / SHEET_PX_PER_PT to ch * k / SHEET_PX_PER_PT
    } else {
        val f = minOf(box.w / cw, box.h / ch)
        cw * f to ch * f
    }
    val left = snap(box.x + (box.w - w) / 2)
    val top = snap(box.y + (box.h - h) / 2)
    c.save()
    c.clipRect(box.x, box.y, box.right, box.bottom)
    c.drawBitmap(s.bitmap, null, RectF(left, top, left + w, top + h), Paint().apply { isFilterBitmap = !s.pixel })
    c.restore()
}

/** Draws [page] in point units: the PDF page canvas as it is, or a bitmap canvas scaled to [SHEET_PX_PER_PT]. */
fun drawSheetPage(c: Canvas, page: SheetPage, fonts: SheetFonts, sprites: Map<String, SpriteArt>) {
    val fill = Paint()
    val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.75f; color = INK }
    for (r in page.rects) when (r.kind) {
        RectKind.FRAME -> Unit // drawn last, below
        RectKind.BAND -> c.drawRect(r.x, r.y, r.right, r.bottom, fill.apply { color = BAND })
        RectKind.SHADE -> c.drawRect(r.x, r.y, r.right, r.bottom, fill.apply { color = SHADE })
        RectKind.RULE -> c.drawRect(r.x, r.y, r.right, r.bottom, fill.apply { color = INK })
    }
    // Frames go over the bands, so a header band never hides its block's outline.
    page.rects.filter { it.kind == RectKind.FRAME }.forEach { c.drawRect(it.x, it.y, it.right, it.bottom, frame) }
    for (s in page.sprites) sprites[s.spriteId]?.let { drawSprite(c, s.box, it) }
    for (l in page.lines) {
        val p = fonts.paint(l.style)
        val fm = p.fontMetrics
        c.drawText(l.text, l.x, l.y + (l.style.lineHeight - (fm.descent - fm.ascent)) / 2 - fm.ascent, p)
    }
}

/** Every page into one A4 PDF written to [out]. Throws [java.io.IOException] when the write fails. */
fun writeSheetPdf(out: OutputStream, pages: List<SheetPage>, fonts: SheetFonts, sprites: Map<String, SpriteArt>) {
    val doc = PdfDocument()
    try {
        pages.forEachIndexed { i, p ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(SheetSpec.W.toInt(), SheetSpec.H.toInt(), i + 1).create())
            drawSheetPage(page.canvas, p, fonts, sprites)
            doc.finishPage(page)
        }
        doc.writeTo(out)
    } finally {
        doc.close()
    }
}

/** [page] as a white bitmap at [SHEET_PX_PER_PT]. Throws [IllegalStateException] when it can't be made (out of memory). */
fun renderSheetBitmap(page: SheetPage, fonts: SheetFonts, sprites: Map<String, SpriteArt>): Bitmap {
    val bmp = try {
        Bitmap.createBitmap((SheetSpec.W * SHEET_PX_PER_PT).toInt(), (SheetSpec.H * SHEET_PX_PER_PT).toInt(), Bitmap.Config.ARGB_8888)
    } catch (e: OutOfMemoryError) {
        throw IllegalStateException("not enough memory for the sheet", e)
    }
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)
    c.scale(SHEET_PX_PER_PT.toFloat(), SHEET_PX_PER_PT.toFloat())
    drawSheetPage(c, page, fonts, sprites)
    return bmp
}
