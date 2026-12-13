package app.pokihelp.core.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

fun sha256Hex(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

class ApkDownloader(private val http: OkHttpClient, private val dir: File) {
    suspend fun download(release: AppRelease, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        require(release.apkUrl.startsWith(RELEASE_DOWNLOAD_PREFIX)) { "untrusted download URL" }
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() } // only one pending update at a time
        val part = File(dir, "PokiHelp-${release.versionName}.apk.part")
        http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            val total = r.body.contentLength().takeIf { it > 0 } ?: release.apkSize
            r.body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        coroutineContext.ensureActive()
                        out.write(buf, 0, n); done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        if (release.apkSize > 0 && part.length() != release.apkSize) { part.delete(); throw IOException("size mismatch") }
        release.sha256?.let { if (sha256Hex(part) != it) { part.delete(); throw IOException("checksum mismatch") } }
        File(dir, "PokiHelp-${release.versionName}.apk").also { if (!part.renameTo(it)) throw IOException("couldn't save update") }
    }
}
