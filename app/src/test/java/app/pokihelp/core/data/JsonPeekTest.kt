package app.pokihelp.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JsonPeekTest {
    // Both entry points must agree: the stream one (champions.json) and the text one (the meta files).
    private fun peek(json: String, key: String = "dataVersion"): Long? =
        peekTopLevelLong(json.byteInputStream(), key).also { assertEquals(it, peekTopLevelLong(json, key)) }

    @Test fun findsTheKeyWhereverItSitsAtTopLevel() {
        assertEquals(7L, peek("""{"dataVersion":7,"species":[]}"""))
        assertEquals(202612210L, peek("""{"species":[{"id":"a"}],"typeChart":{"Fire":{"Grass":2}},"dataVersion":202612210,"x":"y"}"""))
        assertEquals(-3L, peek("""{ "dataVersion" : -3 }"""))
    }

    @Test fun ignoresTheSameKeyInsideNestedObjectsAndStrings() {
        assertEquals(5L, peek("""{"a":{"dataVersion":99},"b":[{"dataVersion":98}],"c":"\"dataVersion\":97","dataVersion":5}"""))
        // A string value that spells the key is not a key.
        assertEquals(5L, peek("""{"note":"dataVersion","dataVersion":5}"""))
        // Escaped quotes and backslashes inside strings do not end them early.
        assertEquals(5L, peek("""{"s":"a\\\"b{[","dataVersion":5}"""))
    }

    @Test fun nullWhenMissingOrNotAPlainWholeNumber() {
        assertNull(peek("""{"species":[]}"""))
        assertNull(peek("""{"dataVersion":"5"}"""))
        assertNull(peek("""{"dataVersion":1.5}"""))
        assertNull(peek("""{"dataVersion":1e3}"""))
        assertNull(peek("""{"dataVersion":}"""))
        assertNull(peek("garbage"))
        assertNull(peek(""))
        assertNull(peek("""{"dataVersion":12345678901234567890}""")) // past Long
    }

    @Test fun otherKeysToo() {
        assertEquals(202612151L, peek("""{"schema":1,"version":202612151,"doubles":{"version":1}}""", key = "version"))
        assertNull(peek("""{"schema":1,"versions":5}""", key = "version"))
    }

    @Test fun readsTheBundledFileAcrossBufferEdges() {
        val pad = "x".repeat(20_000)
        assertEquals(42L, peek("""{"pad":"$pad","list":[${(1..3000).joinToString(",")}],"dataVersion":42}"""))
    }
}
