package app.pokihelp.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import app.pokihelp.core.data.sprites.SpriteSet
import app.pokihelp.core.data.sprites.SpriteStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cached pixel pictures for the widget: only files already on the phone, decoded off the main thread, scaled by whole steps. */
internal object WidgetSprites {
    /** The picture for [spriteId] near [targetPx] tall, or null when the file isn't saved or can't be read. */
    suspend fun load(store: SpriteStore, spriteId: String, targetPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = store.file(SpriteSet.Gen5, spriteId).takeIf { it.isFile } ?: return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(file.path, it) }
            var sample = 1 // decode no larger than needed: halve while the result stays at least the target tall
            while (bounds.outHeight / (sample * 2) >= targetPx) sample *= 2
            val src = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
            val h = src.height.coerceAtLeast(1)
            when {
                h > targetPx -> Bitmap.createScaledBitmap(src, (src.width * targetPx / h).coerceAtLeast(1), targetPx, true).also { if (it !== src) src.recycle() }
                else -> (targetPx / h).coerceAtLeast(1).let { k -> if (k == 1) src else Bitmap.createScaledBitmap(src, src.width * k, h * k, false).also { src.recycle() } }
            }
        }.getOrNull()
    }
}
