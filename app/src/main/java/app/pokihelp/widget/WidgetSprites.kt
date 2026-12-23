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
            val src = BitmapFactory.decodeFile(file.path) ?: return@runCatching null
            val k = (targetPx / src.height.coerceAtLeast(1)).coerceAtLeast(1)
            if (k == 1) src else Bitmap.createScaledBitmap(src, src.width * k, src.height * k, false)
        }.getOrNull()
    }
}
