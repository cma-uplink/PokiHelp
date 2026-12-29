package app.pokihelp

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.network.NetworkResponse
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import java.io.IOException

/** What the made-up sprite server answers for a shiny picture. */
enum class FakeShiny { THERE, MISSING, OFFLINE }

/** A made-up 96 px creature for tests that need a picture (our own drawing; no request leaves the test): blue, or amber in shiny. */
@OptIn(DelicateCoilApi::class)
fun installFakeSprites(shiny: FakeShiny = FakeShiny.THERE, normalThere: Boolean = true) {
    val context = ApplicationProvider.getApplicationContext<Application>()
    SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined).components {
            add(Interceptor { chain ->
                val url = chain.request.data.toString()
                val isShiny = "-shiny/" in url
                when {
                    isShiny && shiny == FakeShiny.MISSING -> ErrorResult(null, chain.request, HttpException(NetworkResponse(code = 404)))
                    (isShiny && shiny == FakeShiny.OFFLINE) || (!isShiny && !normalThere) -> ErrorResult(null, chain.request, IOException("offline in tests"))
                    else -> SuccessResult(creature(isShiny).asImage(), chain.request, DataSource.MEMORY)
                }
            })
        }.build(),
    )
}

private val CREATURE = listOf(
    "..kk........kk..", ".kbbk......kbbk.", ".kbbbkkkkkkbbbk.", ".kbbbbbbbbbbbbk.", "..kbbbbbbbbbbk..", "..kbwkbbbbwkbk..", "..kbkkbbbbkkbk..", "..kbbbbkkbbbbk..",
    "...kbbbbbbbbk...", "..kkbccccccbkk..", ".kbbbccccccbbbk.", ".kbkbccccccbkbk.", "..k.kbccccbk.k..", "....kbbkkbbk....", "....kbbkkbbk....", "....kkkkkkkk....",
)

/** The colours in the middle of the normal creature: its body, its ink and its belly. */
val FAKE_SPRITE_COLOURS: Set<Int> = setOf(0xFF4A6FC8.toInt(), 0xFF2A1F35.toInt(), 0xFFF4E3C0.toInt())

internal fun creature(shiny: Boolean): Bitmap {
    val body = if (shiny) 0xFFE8873A.toInt() else 0xFF4A6FC8.toInt()
    val colours = mapOf('.' to 0, 'k' to 0xFF2A1F35.toInt(), 'b' to body, 'c' to 0xFFF4E3C0.toInt(), 'w' to 0xFFFFFFFF.toInt())
    return Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until 80) for (x in 0 until 80) setPixel(x + 8, y + 16, colours.getValue(CREATURE[y / 5][x / 5]))
    }
}
