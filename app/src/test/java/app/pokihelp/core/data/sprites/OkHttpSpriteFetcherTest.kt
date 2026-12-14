package app.pokihelp.core.data.sprites

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** An application interceptor answers every call, so no request leaves the machine. */
class OkHttpSpriteFetcherTest {
    private val url = SpriteSet.Gen5.url("garchomp")

    private fun answering(code: Int, body: ByteArray = ByteArray(0)) = OkHttpSpriteFetcher(
        OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("test")
                .body(body.toResponseBody()).build()
        }.build(),
    )

    @Test fun okIsTheWholeBody() = runTest {
        val r = answering(200, PNG).fetch(url)
        assertTrue(r is SpriteFetch.Body && r.bytes.contentEquals(PNG))
    }

    @Test fun only404IsNotFound() = runTest {
        assertEquals(SpriteFetch.NotFound, answering(404).fetch(url))
        assertEquals(SpriteFetch.Failed, answering(500).fetch(url))
        assertEquals(SpriteFetch.Failed, answering(403).fetch(url))
    }

    @Test fun networkErrorIsFailed() = runTest {
        val f = OkHttpSpriteFetcher(OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build())
        assertEquals(SpriteFetch.Failed, f.fetch(url))
    }
}
