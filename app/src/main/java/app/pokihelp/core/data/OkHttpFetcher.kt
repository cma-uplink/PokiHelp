package app.pokihelp.core.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * [maxBytes]: a longer body (declared or actual) is a failure, so a huge or endless response can't fill memory.
 * [callTimeout]: a limit on the whole call. Connect and read timeouts only bound each wait, so a server sending a few
 * bytes at a time could hold a check open for ever; running out throws like any network error, so [fetch] answers null.
 * Cancelling the coroutine cancels the HTTP call too, so a caller's own deadline (Settings "Check data") really ends it.
 */
class OkHttpFetcher(client: OkHttpClient, private val maxBytes: Long = Long.MAX_VALUE, callTimeout: Duration = 60.seconds) : Fetcher {
    internal val client = client.newBuilder().callTimeout(callTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS).build()

    override suspend fun fetch(url: String): String? = suspendCancellableCoroutine { cont ->
        val call = client.newCall(Request.Builder().url(url).build())
        cont.invokeOnCancellation { call.cancel() } // a blocked read ends now, not at the call timeout
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resume(null)

            // Anything thrown here would be rethrown on OkHttp's thread and crash the app.
            override fun onResponse(call: Call, response: Response) = cont.resume(runCatching { response.use(::read) }.getOrNull())
        })
    }

    private fun read(r: Response): String? {
        if (!r.isSuccessful || r.body.contentLength() > maxBytes) return null
        if (maxBytes == Long.MAX_VALUE) return r.body.string()
        val source = r.body.source()
        source.request(maxBytes + 1) // reads up to one byte past the cap
        return if (source.buffer.size > maxBytes) null else source.buffer.readUtf8()
    }
}
