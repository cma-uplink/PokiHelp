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
        assertTrue("SelectedEdge(PixelShapes.c4)" in read("core/designsystem/components/SegmentedControl.kt"))
        assertTrue("SelectedEdge(PixelShapes.c4)" in read("core/designsystem/components/PixelFilterChip.kt"))
    }

    /** 26dp track - 2 x (1dp outline + 3dp gap) = the 18dp knob. */
    @Test fun switchKnobIsEighteenDp() {
        val src = read("core/designsystem/components/PixelSwitch.kt")
        assertTrue("Modifier.size(44.dp, 26.dp)" in src)
        assertTrue("val inset = b + round(3.dp.toPx())" in src)
    }
}
