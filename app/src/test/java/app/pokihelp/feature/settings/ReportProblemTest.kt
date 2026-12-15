package app.pokihelp.feature.settings

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportProblemTest {
    @Test fun `issue link carries version android and device only`() {
        val url = reportProblemUrl("0.13.0", "15", 35, "Pixel 8")
        assertTrue(url.startsWith("https://github.com/cma-uplink/PokiHelp/issues/new?body="))
        assertFalse(url.contains('+')) // spaces as %20, never "+"
        assertFalse(url.contains(' '))
        val body = URLDecoder.decode(url.substringAfter("body="), "UTF-8")
        assertTrue(body.contains("App version: 0.13.0"))
        assertTrue(body.contains("Android: 15 (API 35)"))
        assertTrue(body.contains("Device: Pixel 8"))
        assertEquals(1, url.count { it == '?' })
    }
}
