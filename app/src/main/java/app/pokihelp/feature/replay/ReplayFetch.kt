package app.pokihelp.feature.replay

import app.pokihelp.core.domain.replay.REPLAY_MAX_BYTES
import app.pokihelp.core.domain.replay.replayJsonUrl
import app.pokihelp.feature.teams.PasteFetch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * GETs the replay JSON for [id] (spec 8.7, the fetchPaste pattern): only replay.pokemonshowdown.com (redirects are not
 * followed), 2 MB cap (declared or actual), 20 s for the whole call, and cancelling the coroutine cancels the call.
 * The text is untrusted: [app.pokihelp.core.domain.replay.parseReplay] validates it.
 */
suspend fun fetchReplay(http: OkHttpClient, id: String): PasteFetch {
    val call = try {
        http.newBuilder().followRedirects(false).followSslRedirects(false).callTimeout(20, TimeUnit.SECONDS).build()
            .newCall(Request.Builder().url(replayJsonUrl(id)).build())
    } catch (e: IllegalArgumentException) {
        return PasteFetch.Failed
    }
    return suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resume(PasteFetch.Failed)
            override fun onResponse(call: Call, response: Response) =
                cont.resume(try { response.use(::readReplay) } catch (e: IOException) { PasteFetch.Failed })
        })
    }
}

private fun readReplay(r: Response): PasteFetch = when {
    r.code == 404 -> PasteFetch.NotFound
    !r.isSuccessful -> PasteFetch.Failed // a redirect lands here too
    r.body.contentLength() > REPLAY_MAX_BYTES -> PasteFetch.Failed
    else -> {
        val src = r.body.source()
        src.request(REPLAY_MAX_BYTES + 1)
        if (src.buffer.size > REPLAY_MAX_BYTES) PasteFetch.Failed else PasteFetch.Text(src.buffer.readUtf8())
    }
}
