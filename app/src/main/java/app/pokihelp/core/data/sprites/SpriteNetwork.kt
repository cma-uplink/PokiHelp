package app.pokihelp.core.data.sprites

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.IOException
import kotlin.coroutines.resume

private const val MAX_BODY_BYTES = 2L * 1024 * 1024

/** One plain GET over the app's client: OkHttp's default user agent, no other headers, nothing about the user. */
class OkHttpSpriteFetcher(private val client: OkHttpClient) : SpriteFetcher {
    override suspend fun fetch(url: String): SpriteFetch = suspendCancellableCoroutine { cont ->
        val call = client.newCall(Request.Builder().url(url).build())
        cont.invokeOnCancellation { call.cancel() } // leaving the app cancels the call instead of waiting for the timeout
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resume(SpriteFetch.Failed)

            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use { r ->
                        when {
                            r.isSuccessful -> readCapped(r.body)
                            r.code == 404 -> SpriteFetch.NotFound
                            else -> SpriteFetch.Failed
                        }
                    }
                } catch (e: Exception) { // anything thrown here would be rethrown on OkHttp's thread and crash the app
                    SpriteFetch.Failed
                }
                cont.resume(result)
            }
        })
    }

    /** Over the cap is a failure (not a 404): a captive portal or wrong server must not fill memory. */
    private fun readCapped(body: ResponseBody): SpriteFetch {
        if (body.contentLength() > MAX_BODY_BYTES) return SpriteFetch.Failed
        val source = body.source()
        source.request(MAX_BODY_BYTES + 1)
        return if (source.buffer.size > MAX_BODY_BYTES) SpriteFetch.Failed else SpriteFetch.Body(source.readByteArray())
    }
}

/**
 * Unmetered means not metered and with internet; any other active network is Metered. Downloads don't need VALIDATED (some
 * working networks never get it), but only a validated one may say that a picture doesn't exist. Needs ACCESS_NETWORK_STATE.
 */
class AndroidNetworkCheck(context: Context) : NetworkCheck {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    override fun current(): NetworkState {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetworkState(NetworkKind.None, validated = false)
        val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return NetworkState(if (unmetered) NetworkKind.Unmetered else NetworkKind.Metered, caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
    }

    override fun changes(): Flow<NetworkState> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(current()) }
            override fun onLost(network: Network) { trySend(current()) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(current()) }
        }
        trySend(current()) // with no network the callback stays silent, and combine needs a first value
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }
}
