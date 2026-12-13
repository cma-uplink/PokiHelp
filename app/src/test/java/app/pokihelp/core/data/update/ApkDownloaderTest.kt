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

class TrustedReleaseUrlTest {
    private val base = "https://github.com/cma-uplink/PokiHelp/releases/download/"

    @org.junit.Test fun goodUrlPasses() = org.junit.Assert.assertTrue(isTrustedReleaseUrl(base + "v0.3.0/a.apk"))

    @org.junit.Test fun badUrlsFail() {
        listOf(
            base + "../../../evil/x/raw/a.apk",
            base + "%2e%2e/%2e%2e/%2e%2e/evil/x/raw/a.apk",
            "http://github.com/cma-uplink/PokiHelp/releases/download/v1/a.apk",
            "https://evil.com/cma-uplink/PokiHelp/releases/download/v1/a.apk",
            "https://github.com/other/PokiHelp/releases/download/v1/a.apk",
            "not a url",
        ).forEach { org.junit.Assert.assertFalse(it, isTrustedReleaseUrl(it)) }
    }
}
