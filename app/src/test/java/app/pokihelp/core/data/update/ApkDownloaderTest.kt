package app.pokihelp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ApkDownloaderTest {
    @Test fun sha256OfAbc() {
        val f = File.createTempFile("sha", ".txt").apply { writeText("abc"); deleteOnExit() }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256Hex(f))
    }
}
