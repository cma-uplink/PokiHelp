package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NavColumnWidthsTest {
    /** The bottom-bar slot's max height is the whole screen: keys that fill the height need a row of its own height,
     *  or the bar takes the screen and the page above it gets no room (phase 1 regression, caught on the emulator). */
    @Test fun barKeysThatFillTheHeightSitInARowWithItsOwnHeight() {
        val src = File("src/main/java/app/pokihelp/core/designsystem/components/PixelNavigationBar.kt").also { assertTrue(it.exists()) }.readText()
        val bar = src.substringAfter("fun PixelNavigationBar(").substringBefore("fun PixelNavigationRail(")
        if (".fillMaxHeight()" in bar) assertTrue("bar row needs a height of its own", ".height(if (isLargeText()) BAR_HEIGHT_LARGE else BAR_HEIGHT)" in bar)
    }
}
