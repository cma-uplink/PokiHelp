package app.pokihelp.core.designsystem

import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelLinesTest {
    private val ds = File("src/main/java/app/pokihelp/core/designsystem")

    /** HD spec §2: every outline and bevel line is 1dp; the keyboard focus ring stays 2dp. */
    @Test fun outlinesAreOneDpAndTheFocusRingStaysTwo() {
        assertEquals(1.dp, PixelLines.outline)
        assertEquals(2.dp, PixelLines.focus)
    }

    /** Borders, bevels and the slab highlight all read PixelLines, so no 2dp line is left in the surface drawing. */
    @Test fun surfaceDrawingHasNoTwoDpLine() {
        assertTrue("wrong working directory", ds.isDirectory)
        assertFalse(Regex("""\b2\.dp\b""").containsMatchIn(File(ds, "PixelModifiers.kt").readText()))
    }

    @Test fun barsSwitchSliderAndTrackDrawOneDpOutlines() {
        for (f in listOf("BlockBar.kt", "PixelProgressBar.kt", "PixelSlider.kt", "PixelSwitch.kt", "CalcResultCard.kt", "SegmentedControl.kt", "PixelTabRow.kt")) {
            assertTrue("$f reads PixelLines.outline", "PixelLines.outline" in File(ds, "components/$f").readText())
        }
        assertTrue("slider focus ring reads PixelLines.focus", "PixelLines.focus" in File(ds, "components/PixelSlider.kt").readText())
    }
}
