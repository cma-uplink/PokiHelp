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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.FileProvider
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.domain.Sprites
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

private val INK = PokiLightColors.outline.toArgb()
private val PAGE = PokiLightColors.background.toArgb()
private val PANEL = PokiLightColors.surfaceContainerLowest.toArgb()
private val HEADER = PokiLightColors.primaryContainer.toArgb()
private val MUTED = PokiLightColors.onSurfaceVariant.toArgb()
private val SHADOW = Color(0x382A1F35).compositeOver(PokiLightColors.background).toArgb()

/** A sprite and whether it is pixel art (gen5, whole-number scale) or a HOME render (smooth). */
private class Sprite(val bitmap: Bitmap, val pixel: Boolean)

/** A slow network never holds the card back: a sprite not loaded by then draws the silhouette. */
private const val SPRITE_TIMEOUT_MS = 4_000L

/**
 * The team as a 1080 px wide card in the light theme. Off the main thread; a missing sprite draws the silhouette.
 * Throws [IllegalStateException] when the bitmap can't be made (out of memory).
 */
suspend fun renderTeamCard(context: Context, team: Team, data: GameData): Bitmap {
    val members = cardMembers(team, data)
    val sprites = withContext(Dispatchers.IO) {
        coroutineScope { members.map { async { withTimeoutOrNull(SPRITE_TIMEOUT_MS) { loadSprite(context, it.spriteId, it.shiny) } } }.awaitAll() }
    }
    return withContext(Dispatchers.Default) {
        val font = context.resources.getFont(R.font.app_pixel)
        val text = Paint().apply { typeface = font; isAntiAlias = false; color = INK }
        val layout = cardLayout(team.name, members) { t, style -> text.textSize = style.px.toFloat(); text.measureText(t) }
        val bmp = try {
            Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            throw IllegalStateException("not enough memory for the card", e)
        }
        val c = Canvas(bmp)
        c.drawColor(PAGE)
        val fill = Paint()
        steppedBox(c, fill, CardRect(0, 0, layout.width, layout.height), PAGE, INK, shadow = 0) // the card's own edge
        steppedBox(c, fill, layout.header, HEADER, INK)
        val types = pokiTypeColors(dark = false)
        for (p in layout.panels) {
            val m = members[p.member]
            steppedBox(c, fill, p.box, PANEL, INK)
            val t = types[m.type]
            steppedBox(c, fill, p.sprite, t.tint.toArgb(), INK, border = 4, shadow = 0)
            drawSprite(c, p.sprite, sprites[p.member], t.onTint.copy(alpha = 0.45f).toArgb())
            if (m.itemId != null && p.item != null) drawArt(c, ItemIcons.forItem(m.itemId, m.itemMegaTypes), p.item, tint = null)
        }
        for (line in layout.lines) {
            text.textSize = line.style.px.toFloat()
            text.color = if (line.style == CardText.Footer) MUTED else INK
            val fm = text.fontMetricsInt
            val baseline = line.y + (line.style.lineHeight - (fm.descent - fm.ascent)) / 2 - fm.ascent
            c.drawText(line.text, line.x.toFloat(), baseline.toFloat(), text)
        }
        bmp
    }
}

/** Hard pixel shadow, ink border and fill, with one-step corners: no rounding, no blur. */
private fun steppedBox(c: Canvas, p: Paint, r: CardRect, fill: Int, ink: Int, border: Int = CardSpec.BORDER, shadow: Int = CardSpec.SHADOW) {
    fun cross(x: Int, y: Int, w: Int, h: Int, step: Int, color: Int) {
        p.color = color
        c.drawRect(Rect(x + step, y, x + w - step, y + h), p)
        c.drawRect(Rect(x, y + step, x + w, y + h - step), p)
    }
    if (shadow > 0) cross(r.x + shadow, r.y + shadow, r.w, r.h, border, SHADOW)
    cross(r.x, r.y, r.w, r.h, border, ink)
    cross(r.x + border, r.y + border, r.w - 2 * border, r.h - 2 * border, border, fill)
}

/** The files a card asks for, in order: gen5, then HOME when there is one (the shiny folders for a shiny slot). */
internal fun shareSpriteUrls(spriteId: String, shiny: Boolean): List<String> =
    listOf(Sprites.gen5(spriteId, shiny)) + if (Sprites.hasHome(spriteId)) listOf(Sprites.home(spriteId, shiny)) else emptyList()

/** Shiny files first; when they fail (offline, 404) the plain ones, so the card never falls back to the silhouette for a shiny slot. */
internal fun shareSpriteTries(spriteId: String, shiny: Boolean): List<String> =
    shareSpriteUrls(spriteId, shiny) + if (shiny) shareSpriteUrls(spriteId, false) else emptyList()

private suspend fun loadSprite(context: Context, spriteId: String, shiny: Boolean): Sprite? {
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
private fun drawSprite(c: Canvas, box: CardRect, sprite: Sprite?, silhouetteTint: Int) {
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

/** Code-drawn art at the largest whole-number scale that fits [box], unfiltered, centred; [tint] recolours single-colour art. */
private fun drawArt(c: Canvas, art: ImageVector, box: CardRect, tint: Int?) {
    val w = art.viewportWidth.toInt()
    val h = art.viewportHeight.toInt()
    val bmp = Bitmap.createBitmap(vectorPixels(art), w, h, Bitmap.Config.ARGB_8888)
    val k = maxOf(1, minOf(box.w / w, box.h / h))
    val left = box.x + (box.w - w * k) / 2
    val top = box.y + (box.h - h * k) / 2
    val paint = Paint().apply { isFilterBitmap = false; if (tint != null) colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN) }
    c.drawBitmap(bmp, null, Rect(left, top, left + w * k, top + h * k), paint)
    bmp.recycle()
}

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
suspend fun shareTeamCard(context: Context, bitmap: Bitmap, title: String) {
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
    context.startActivity(Intent.createChooser(send, "Share team picture"))
}
