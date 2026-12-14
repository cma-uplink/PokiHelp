package app.pokihelp.feature.dex

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DexHeaderScrollsTest {
    @Test fun landscapePhoneScrolls() = assertTrue(dexHeaderScrolls(360f))
    @Test fun portraitPhoneStaysPinned() = assertFalse(dexHeaderScrolls(800f))
    @Test fun boundaryIsPinned() = assertFalse(dexHeaderScrolls(480f))
}
