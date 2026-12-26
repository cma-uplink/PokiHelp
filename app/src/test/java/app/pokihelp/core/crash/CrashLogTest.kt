package app.pokihelp.core.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.URLDecoder

class CrashLogTest {
    @get:Rule val tmp = TemporaryFolder()

    private val facts = CrashFacts(1_798_286_400_000L, "0.39.0", "16", 36, "Google Pixel 8", "main")
    private val stack = "java.lang.IllegalStateException: boom\n\tat app.pokihelp.A.b(A.kt:1)\n\tat app.pokihelp.C.d(C.kt:2)\n"

    @Test fun logHasTheHeaderThenTheStack() {
        val text = crashLogText(facts, stack)
        assertEquals(
            "Crash log\nTime: 2026-12-26T12:00Z\nApp version: 0.39.0\nAndroid: 16 (API 36)\nDevice: Google Pixel 8\nThread: main\n\n$stack",
            text,
        )
    }

    @Test fun aHugeStackIsCutTo64KbAndSaysSo() {
        val huge = "java.lang.StackOverflowError\n" + "\tat app.pokihelp.Ä.loop(Ä.kt:1)\n".repeat(10_000)
        val text = crashLogText(facts, huge)
        assertTrue(text.toByteArray(Charsets.UTF_8).size <= CRASH_LOG_MAX_BYTES)
        assertTrue(text.endsWith("… cut at 64 KB\n"))
        assertTrue(text.startsWith("Crash log\n"))
    }

    @Test fun cuttingNeverSplitsACharacter() {
        assertEquals("aé", cutToBytes("aé😀", 4)) // 1 + 2 bytes; the emoji's 4 don't fit
        assertEquals("aé😀", cutToBytes("aé😀", 7))
        assertEquals("", cutToBytes("😀", 3))
    }

    @Test fun storeKeepsTheNewestThree() {
        val store = CrashLogStore(tmp.root)
        assertNull(store.latest())
        (1L..5L).forEach { assertTrue(store.write("log $it", it * 1000)) }
        assertEquals("log 5", store.latest()!!.text)
        assertEquals(5000L, store.latest()!!.atMs)
        assertEquals(CRASH_LOGS_KEPT, tmp.root.listFiles()!!.count { it.name.startsWith("crash-") })
    }

    @Test fun popUpShowsEachLogOnceAndClearRemovesAll() {
        val store = CrashLogStore(tmp.root)
        assertNull(store.unseen())
        store.write("first", 1000)
        val first = store.unseen()
        assertNotNull(first)
        store.markSeen(first!!)
        assertNull(store.unseen())
        store.write("second", 2000)
        assertEquals("second", store.unseen()!!.text)
        store.clear()
        assertNull(store.latest())
        assertNull(store.unseen())
    }

    @Test fun aMissingFolderIsNoLogAndNoCrash() {
        val store = CrashLogStore(tmp.root.resolve("not-there"))
        assertNull(store.latest())
        assertNull(store.unseen())
        store.clear()
    }

    @Test fun issueNamesTheExceptionClassOnlyAndCarriesTheLog() {
        val url = crashIssueUrl("https://example.org/issues/new", crashLogText(facts, stack))
        val decoded = URLDecoder.decode(url.replace("+", "%2B"), "UTF-8")
        assertTrue(decoded.contains("title=[Crash] IllegalStateException&"))
        assertFalse(decoded.substringBefore("&body=").contains("boom")) // the message stays out of the title
        assertTrue(decoded.contains("at app.pokihelp.C.d(C.kt:2)"))
        assertFalse(decoded.contains(CRASH_LOG_TRIMMED))
    }

    @Test fun aLongLogIsTrimmedToFitTheLink() {
        val log = crashLogText(facts, "java.lang.RuntimeException: x\n" + "\tat app.pokihelp.Some.deep(Some.kt:12)\n".repeat(3000))
        val url = crashIssueUrl("https://example.org/issues/new", log)
        assertTrue(url.length <= CRASH_ISSUE_URL_MAX)
        val decoded = URLDecoder.decode(url, "UTF-8")
        assertTrue(decoded.contains(CRASH_LOG_TRIMMED))
        assertTrue(decoded.contains("Device: Google Pixel 8")) // the header survives: lines go from the end
    }

    @Test fun exceptionClassFallsBackWhenTheLogHasNoStack() {
        assertEquals("IllegalStateException", exceptionClass(crashLogText(facts, stack)))
        assertEquals("App closed", exceptionClass("garbage"))
    }
}
