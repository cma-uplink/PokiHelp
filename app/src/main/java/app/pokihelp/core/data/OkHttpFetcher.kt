package app.pokihelp.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * [maxBytes]: a longer body (declared or actual) is a failure, so a huge or endless response can't fill memory.
 * [callTimeout]: a limit on the whole call. Connect and read timeouts only bound each wait, so a server sending a few
 * bytes at a time could hold a check open for ever; running out throws like any network error, so [fetch] answers null.
 */
class OkHttpFetcher(client: OkHttpClient, private val maxBytes: Long = Long.MAX_VALUE, callTimeout: Duration = 60.seconds) : Fetcher {
    internal val client = client.newBuilder().callTimeout(callTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS).build()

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
