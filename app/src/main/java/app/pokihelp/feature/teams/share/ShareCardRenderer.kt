package app.pokihelp.feature.teams.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.FileProvider
import app.pokihelp.BuildConfig
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.art.ItemSheet
import app.pokihelp.core.designsystem.art.OwnSprites
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.domain.ItemSprites
import app.pokihelp.core.domain.Sprites
import app.pokihelp.core.qr.QrCode
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.cancellation.CancellationException

/** Hands the shared PNG to other apps: only `cacheDir/shared/` is exposed (res/xml/share_paths.xml). */
class ShareFileProvider : FileProvider()

/** A sprite and whether it is pixel art (gen5, whole-number scale) or a HOME render (smooth). */
internal class Sprite(val bitmap: Bitmap, val pixel: Boolean)

/** A slow network never holds the card back: a sprite not loaded by then draws the silhouette. */
internal const val SPRITE_TIMEOUT_MS = 4_000L

/** One sprite a card draws; a [CardOp.Sprite]'s member index points into the card's list of these. */
data class CardSprite(val spriteId: String, val shiny: Boolean = false)

/**
 * The team's picture in the light or [dark] theme, [subLine] under its name (see [cardSubLine]), [grade] as its Summary shows it. Off the
 * main thread; a missing sprite draws the silhouette. All placement and colour comes from [cardLayout]: this only draws its ops.
 * Throws [IllegalStateException] when the bitmap can't be made (out of memory).
 */
suspend fun renderTeamCard(context: Context, team: Team, data: GameData, dark: Boolean, subLine: String, grade: CardGrade? = null): Bitmap {
    val members = cardMembers(team, data)
    return renderCard(context, members.map { CardSprite(it.spriteId, it.shiny) }) { measure ->
        // A team too big for a QR code just leaves it off the picture.
        val qr = try { QrCode.encode(encodeTeamCode(team, data)) } catch (e: IllegalArgumentException) { null }
        cardLayout(CardInput(team.name, members, subLine, dark, qr, grade), measure)
    }
}

/** The faces a picture is written in: the app's pixel face, and the phone's own at the design's weights. */
internal class CardFaces(context: Context) {
    private val pixel = Paint().apply { typeface = context.resources.getFont(R.font.app_pixel); isAntiAlias = false }
    private val plain = CardText.entries.map { it.weight }.distinct().filter { it > 0 }.associateWith { w ->
        Paint().apply { typeface = face(w); isAntiAlias = true; fontFeatureSettings = "tnum" }
    }

    private fun face(weight: Int): Typeface =
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, weight, false)
        else Typeface.create(if (weight >= 500) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)

    fun paint(style: CardText, scale: Float = 1f): Paint = (if (style.pixel) pixel else plain.getValue(style.weight)).apply {
        textSize = style.px * scale
        letterSpacing = if (style == CardText.Section) 0.04f else 0f
    }
}

/**
 * Any picture: loads [sprites] (a slow one draws the silhouette), lays the card out with [layout] (given the real text
 * measure) and draws its ops, off the main thread. With [items] it also loads Showdown's item sheet alongside the sprites, so
 * item art draws as the game's icons (the own art when the sheet doesn't come in time). Throws [IllegalStateException] when
 * the bitmap can't be made (out of memory).
 */
suspend fun renderCard(context: Context, sprites: List<CardSprite>, items: Boolean = false, layout: (CardMeasure) -> CardPage): Bitmap {
    val (loaded, sheet) = withContext(Dispatchers.IO) {
        coroutineScope {
            val sheet = if (items) async { withTimeoutOrNull(SPRITE_TIMEOUT_MS) { ItemSheet.await(context) } } else null
            sprites.map { async { withTimeoutOrNull(SPRITE_TIMEOUT_MS) { loadSprite(context, it.spriteId, it.shiny) } } }.awaitAll() to sheet?.await()
        }
    }
    return withContext(Dispatchers.Default) {
        val faces = CardFaces(context)
        val page = layout { t, style -> faces.paint(style).measureText(t) }
        val bmp = try {
            Bitmap.createBitmap(CardSpec.WIDTH, CardSpec.HEIGHT, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            throw IllegalStateException("not enough memory for the card", e)
        }
        val c = Canvas(bmp)
        val fill = Paint()
        for (op in page.ops) when (op) {
            is CardOp.Box -> steppedBox(c, fill, op)
            is CardOp.Fill -> { fill.color = op.color; c.drawRect(op.r.toRect(), fill) }
            is CardOp.Pixels -> if (!drawItemCell(c, sheet, op.itemId, op.r)) drawPixels(c, op.argb, op.w, op.h, op.r, tint = null)
            is CardOp.Sprite -> drawSprite(c, op.r, loaded.getOrNull(op.member), op.silhouette)
            is CardOp.Qr -> drawQr(c, fill, op)
            is CardOp.Text -> {
                val p = faces.paint(op.style, op.scale)
                p.color = op.color
                val fm = p.fontMetricsInt
                val baseline = op.y + (op.style.lineHeight - (fm.descent - fm.ascent)) / 2 - fm.ascent
                c.drawText(op.text, op.x.toFloat(), baseline.toFloat(), p)
            }
        }
        bmp
    }
}

internal fun CardRect.toRect() = Rect(x, y, right, bottom)

/** A stepped frame, its edge line and fill: no rounding, no blur. */
internal fun steppedBox(c: Canvas, p: Paint, b: CardOp.Box) = steppedRects(b) { r, color -> p.color = color; c.drawRect(r.toRect(), p) }

/** The rectangles of [b], in drawing order: the edge's shape, then the fill inside it, each with its corners cut a step a row. */
internal fun steppedRects(b: CardOp.Box, draw: (CardRect, Int) -> Unit) {
    fun shape(r: CardRect, steps: Int, color: Int) {
        for (i in 0..steps) {
            val dx = (steps - i) * b.border
            val dy = i * b.border
            draw(CardRect(r.x + dx, r.y + dy, r.w - 2 * dx, r.h - 2 * dy), color)
        }
    }
    shape(b.r, b.corner, b.edge)
    shape(CardRect(b.r.x + b.border, b.r.y + b.border, b.r.w - 2 * b.border, b.r.h - 2 * b.border), b.corner - 1, b.fill)
}

/** The code's dark modules as runs, on its light quiet zone. */
private fun drawQr(c: Canvas, p: Paint, q: CardOp.Qr) {
    p.color = q.light
    c.drawRect(q.r.toRect(), p)
    p.color = q.dark
    val o = CardSpec.QR_QUIET
    for (y in 0 until q.code.size) {
        var x = 0
        while (x < q.code.size) {
            if (!q.code[x, y]) { x++; continue }
            val start = x
            while (x < q.code.size && q.code[x, y]) x++
            c.drawRect(Rect(q.r.x + (start + o) * q.cell, q.r.y + (y + o) * q.cell, q.r.x + (x + o) * q.cell, q.r.y + (y + o + 1) * q.cell), p)
        }
    }
}

/** The files a card asks for, in order: gen5, then HOME when there is one (the shiny folders for a shiny slot). */
internal fun shareSpriteUrls(spriteId: String, shiny: Boolean): List<String> =
    listOfNotNull(Sprites.gen5(spriteId, shiny).takeUnless { shiny && !Sprites.hasGen5Shiny(spriteId) }) + if (Sprites.hasHome(spriteId)) listOf(Sprites.home(spriteId, shiny)) else emptyList()

/** Shiny files first; when they fail (offline, 404) the plain ones, so the card never falls back to the silhouette for a shiny slot.
 *  A Champions Mega Showdown has no picture for (Mega Raichu X/Y, Mega Staraptor) then tries its base form, as the sprite slot does. */
internal fun shareSpriteTries(spriteId: String, shiny: Boolean): List<String> {
    fun own(id: String) = shareSpriteUrls(id, shiny) + if (shiny) shareSpriteUrls(id, false) else emptyList()
    return own(spriteId) + (OwnSprites.baseOf(spriteId)?.let(::own) ?: emptyList())
}

internal suspend fun loadSprite(context: Context, spriteId: String, shiny: Boolean): Sprite? {
    suspend fun get(url: String): Bitmap? = try {
        val request = ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).allowHardware(false).build()
        (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
    for ((i, url) in shareSpriteTries(spriteId, shiny).withIndex()) {
        val pixel = "/gen5" in url
        if (pixel && Sprites.isGen5Missing(url)) continue
        get(url)?.let { return Sprite(it, pixel) }
    }
    return null
}

/** Pixel sprites at the largest whole-number scale, unfiltered; HOME renders scaled to fit, smoothly; nothing -> the silhouette. */
internal fun drawSprite(c: Canvas, box: CardRect, sprite: Sprite?, silhouetteTint: Int) {
    val inner = Rect(box.x + 4, box.y + 4, box.right - 4, box.bottom - 4)
    if (sprite == null) {
        drawArt(c, SpriteSlotArt.silhouette, CardRect(box.x + box.w / 8, box.y + box.h / 8, box.w * 3 / 4, box.h * 3 / 4), silhouetteTint)
        return
    }
    val b = sprite.bitmap
    val (w, h) = if (sprite.pixel) {
        val k = Sprites.integerScale(maxOf(b.width, b.height), box.w)
        b.width * k to b.height * k
    } else {
        val s = minOf(inner.width().toFloat() / b.width, inner.height().toFloat() / b.height)
        (b.width * s).toInt() to (b.height * s).toInt()
    }
    val left = box.x + (box.w - w) / 2
    val top = box.y + (box.h - h) / 2
    c.save()
    c.clipRect(inner)
    c.drawBitmap(b, null, Rect(left, top, left + w, top + h), Paint().apply { isFilterBitmap = !sprite.pixel })
    c.restore()
}

/**
 * Item [itemId]'s cell from Showdown's [sheet] in [box] at the largest whole-number scale that fits, unfiltered, centred.
 * False, with nothing drawn, when there is no sheet, no item or no cell for it: the caller draws the own art.
 */
internal fun drawItemCell(c: Canvas, sheet: Bitmap?, itemId: String?, box: CardRect): Boolean {
    if (sheet == null || itemId == null) return false
    val n = ItemSprites.cell(itemId)?.takeIf { ItemSprites.fits(it, sheet.width, sheet.height) } ?: return false
    val (x, y) = ItemSprites.origin(n)
    val side = ItemSprites.CELL_PX * ItemSprites.scale(minOf(box.w, box.h).toFloat(), overhang = false)
    val left = box.x + (box.w - side) / 2
    val top = box.y + (box.h - side) / 2
    val src = Rect(x, y, x + ItemSprites.CELL_PX, y + ItemSprites.CELL_PX)
    c.drawBitmap(sheet, src, Rect(left, top, left + side, top + side), Paint().apply { isFilterBitmap = false })
    return true
}

/** [w] x [h] ARGB art drawn into [box] at the largest whole-number scale that fits, unfiltered, centred; [tint] recolours single-colour art. */
internal fun drawPixels(c: Canvas, argb: IntArray, w: Int, h: Int, box: CardRect, tint: Int?) {
    val bmp = Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888)
    val k = maxOf(1, minOf(box.w / w, box.h / h))
    val left = box.x + (box.w - w * k) / 2
    val top = box.y + (box.h - h * k) / 2
    val paint = Paint().apply { isFilterBitmap = false; if (tint != null) colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN) }
    c.drawBitmap(bmp, null, Rect(left, top, left + w * k, top + h * k), paint)
    bmp.recycle()
}

/** Code-drawn art at the largest whole-number scale that fits [box]; see [drawPixels]. */
private fun drawArt(c: Canvas, art: ImageVector, box: CardRect, tint: Int?) =
    drawPixels(c, vectorPixels(art), art.viewportWidth.toInt(), art.viewportHeight.toInt(), box, tint)

/** Share files older than this are deleted, keeping the newest [SHARE_FILES_KEPT] anyway. */
private const val SHARE_FILE_MAX_AGE_MS = 60 * 60 * 1000L
internal const val SHARE_FILES_KEPT = 3

/** A new, unique `team-card-*.png` in [dir], so an app still reading an earlier share never sees it overwritten. */
internal fun newShareFile(dir: File): File = File.createTempFile("team-card-", ".png", dir.apply { mkdirs() })

/** Old share files to delete: past [SHARE_FILE_MAX_AGE_MS], or beyond the newest [SHARE_FILES_KEPT]. */
internal fun staleShareFiles(dir: File, now: Long): List<File> {
    val files = dir.listFiles { f -> f.name.startsWith("team-card-") && f.name.endsWith(".png") }.orEmpty().sortedByDescending { it.lastModified() }
    return files.filterIndexed { i, f -> i >= SHARE_FILES_KEPT || now - f.lastModified() > SHARE_FILE_MAX_AGE_MS }
}

/**
 * Writes the card to a new file under `cacheDir/shared/` and opens the system share sheet. Throws [java.io.IOException]
 * when the write fails and [IllegalArgumentException] when the file can't be shared.
 */
suspend fun shareTeamCard(context: Context, bitmap: Bitmap, title: String, chooser: String = "Share team picture") {
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared")
        staleShareFiles(dir, System.currentTimeMillis()).forEach { it.delete() }
        newShareFile(dir).also { f ->
            FileOutputStream(f).use { if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw java.io.IOException("PNG write failed") }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(title, uri) }
    context.startActivity(Intent.createChooser(send, chooser))
}

/**
 * Debug builds only: the last card drawn, as `cacheDir/debug/<name>` (team-card.png, meta-week-card.png, around-card.png), so it can
 * be pulled without opening the share sheet (`adb exec-out run-as <application id> cat cache/debug/team-card.png > card.png`). Not under
 * `shared/`, so no other app can read it.
 */
suspend fun writeDebugCard(context: Context, bitmap: Bitmap, name: String = "team-card.png") {
    if (!BuildConfig.DEBUG) return
    withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "debug").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
