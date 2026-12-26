package app.pokihelp.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 2 item 11: Home's team order reads each history's newest stamp without parsing the history. */
class LastVersionAtTest {
    @Test fun readsTheLastVersionsStamp() {
        assertEquals(30L, lastVersionAt("""[{"id":"a","at":10,"team":{"id":"t","name":"x"}},{"id":"b","at":30,"team":{"id":"t","name":"y"}}]"""))
        assertEquals(7L, lastVersionAt("""[{"at":7}]"""))
    }

    @Test fun aQuotedAtInsideTextIsNotTheKey() {
        // A name holding "at": is escaped in JSON, so the scan finds the real key before it.
        assertEquals(5L, lastVersionAt("""[{"id":"a","at":5,"team":{"id":"t","name":"\"at\":99"}}]"""))
    }

    @Test fun anythingOddLeavesItToTheFullParse() {
        assertNull(lastVersionAt(""))
        assertNull(lastVersionAt("""{"at":5}""")) // not an array
        assertNull(lastVersionAt("""[{"id":"a"}]""")) // no stamp
        assertNull(lastVersionAt("""[{"at":"5"}]""")) // not a number
        assertNull(lastVersionAt("""[{"at":-5}]"""))
        assertNull(lastVersionAt("""[{"at":5.5}]"""))
        assertNull(lastVersionAt("""[{"x": "at":5}]"""))
    }
}
