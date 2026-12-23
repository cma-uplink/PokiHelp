package app.pokihelp.core.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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

    /**
     * Settings "Check data" gives up after 20 s: cancelling the coroutine must end the HTTP call then, not at its 60 s limit,
     * so the data lock is free for Retry. Real time: the call runs on OkHttp's thread.
     */
    @Test(timeout = 10_000) fun cancellingTheCoroutineCancelsTheCall() = runBlocking {
        val ended = CountDownLatch(1)
        val stuck = OkHttpClient.Builder().addInterceptor { chain ->
            while (!chain.call().isCanceled()) Thread.sleep(10)
            ended.countDown()
            throw java.io.IOException("canceled")
        }.build()
        assertNull(withTimeoutOrNull(200) { OkHttpFetcher(stuck, callTimeout = 60.seconds).fetch(url) })
        assertTrue("the call was not cancelled", ended.await(5, TimeUnit.SECONDS))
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
