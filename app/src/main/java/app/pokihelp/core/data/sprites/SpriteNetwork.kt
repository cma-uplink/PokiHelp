package app.pokihelp.core.data.sprites

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** One plain GET over the app's client: OkHttp's default user agent, no other headers, nothing about the user. */
class OkHttpSpriteFetcher(private val client: OkHttpClient) : SpriteFetcher {
    override suspend fun fetch(url: String): SpriteFetch = try {
        // Interruptible, so leaving the app cancels the call instead of waiting for the timeout.
        runInterruptible(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                when {
                    r.isSuccessful -> SpriteFetch.Body(r.body.bytes())
                    r.code == 404 -> SpriteFetch.NotFound
                    else -> SpriteFetch.Failed
                }
            }
        }
    } catch (e: IOException) {
        currentCoroutineContext().ensureActive() // an interrupted call is a cancellation, not a failure
        SpriteFetch.Failed
    }
}

/** Unmetered means Wi-Fi-like and validated (spec §3); any other active network is Metered. Needs ACCESS_NETWORK_STATE. */
class AndroidNetworkCheck(context: Context) : NetworkCheck {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    override fun current(): NetworkKind {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetworkKind.None
        val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return if (unmetered) NetworkKind.Unmetered else NetworkKind.Metered
    }
}
