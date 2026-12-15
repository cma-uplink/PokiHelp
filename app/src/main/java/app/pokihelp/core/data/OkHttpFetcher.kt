package app.pokihelp.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** [maxBytes]: a longer body (declared or actual) is a failure, so a huge or endless response can't fill memory. */
class OkHttpFetcher(private val client: OkHttpClient, private val maxBytes: Long = Long.MAX_VALUE) : Fetcher {
    override suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful || r.body.contentLength() > maxBytes) return@use null
                if (maxBytes == Long.MAX_VALUE) return@use r.body.string()
                val source = r.body.source()
                source.request(maxBytes + 1) // reads up to one byte past the cap
                if (source.buffer.size > maxBytes) null else source.buffer.readUtf8()
            }
        }.getOrNull()
    }
}
