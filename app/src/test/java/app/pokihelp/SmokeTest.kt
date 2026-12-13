package app.pokihelp

import org.junit.Assert.assertTrue
import org.junit.Test

class SmokeTest {
    @Test fun dataUrlPointsAtRawGithub() {
        assertTrue(BuildConfig.DATA_URL.startsWith("https://raw.githubusercontent.com/"))
    }
}
