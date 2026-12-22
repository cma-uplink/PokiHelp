package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hard rule: a selected control is never marked by colour alone, and control edges are the 1dp ink line (source checks). */
class SelectionCueTest {
    private val src = File("src/main/java/app/pokihelp")
    private fun read(path: String) = File(src, path).also { assertTrue("wrong working directory: $it", it.isFile) }.readText()

    @Test fun quizOptionsHaveInkEdges() {
        assertFalse(Regex("""\boutlineVariant\b""").containsMatchIn(read("feature/home/HomeCards.kt")))
    }

    @Test fun selectedSegmentHasATwoDpEdge() {
        assertTrue(".background(selectedContainerColor, PixelShapes.c2).pixelBorder(width = 2.dp, color = MaterialTheme.colorScheme.onPrimaryContainer, shape = PixelShapes.c2)" in read("core/designsystem/components/SegmentedControl.kt"))
    }

    /** 24dp track - 2 x (1dp outline + 3dp gap) = the 16dp knob of spec §4. */
    @Test fun switchKnobStaysSixteenDp() {
        assertTrue("val inset = b + round(3.dp.toPx())" in read("core/designsystem/components/PixelSwitch.kt"))
    }
}
