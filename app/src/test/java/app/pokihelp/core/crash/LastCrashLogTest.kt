package app.pokihelp.core.crash

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** One crash log for every screen: after Clear the row goes and no report can take the log along. */
class LastCrashLogTest {
    @Test fun clearReachesEveryScreen() = runBlocking {
        val store = CrashLogStore(Files.createTempDirectory("crash").toFile().also(File::deleteOnExit))
        store.write("Crash log", 5)
        val last = LastCrashLog(store, Dispatchers.Unconfined)
        val row = last.log
        last.refresh()
        assertEquals("Crash log", row.value?.text)
        last.clear()
        assertNull(row.value)
        assertNull(store.latest())
        last.refresh()
        assertNull(row.value)
    }
}
