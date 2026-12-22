package app.pokihelp.core.data

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** An application interceptor answers every call, so no request leaves the machine. */
class OkHttpFetcherTest {
    private val url = "https://example.test/champions.json"

    /** A server that never finishes its answer (a trickle that outlasts any read timeout): the call only ends when cancelled. */
    private val hanging = OkHttpClient.Builder().addInterceptor { chain ->
        while (!chain.call().isCanceled()) Thread.sleep(10)
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("test")
            .body("{}".toResponseBody()).build()
    }.build()

    @Test fun everyFetchHasAWholeCallLimit() {
        assertEquals(60_000, OkHttpFetcher(OkHttpClient()).client.callTimeoutMillis)
        assertEquals(90_000, OkHttpFetcher(OkHttpClient(), callTimeout = 90.seconds).client.callTimeoutMillis)
    }

    @Test(timeout = 10_000) fun aCallThatNeverEndsFailsAtTheLimit() = runTest {
        assertNull(OkHttpFetcher(hanging, callTimeout = 200.milliseconds).fetch(url))
    }

    @Test fun okIsTheBody() = runTest {
        val f = OkHttpFetcher(
            OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("test")
                    .body("{\"v\":1}".toResponseBody()).build()
            }.build(),
        )
        assertEquals("{\"v\":1}", f.fetch(url))
    }
}
