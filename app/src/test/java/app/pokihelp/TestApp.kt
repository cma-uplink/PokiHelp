package app.pokihelp

import android.app.Application
import android.graphics.Bitmap
import java.nio.ByteBuffer

/**
 * The application of every Robolectric test: a plain one, without the app's own start. It touches the native buffer code once from this
 * one thread: in Robolectric 4.18.1 the first pictures decoded on several threads at once abort the whole test JVM ("JniConstants: Class not
 * found: java/nio/LongBuffer", robolectric issue 12044). Goes away with the release that has the fix (pull 12047).
 */
class TestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(ByteBuffer.allocate(4))
    }
}
