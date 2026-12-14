package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hard rule: a selected control is never marked by colour alone, and control edges are the 1dp ink line (source checks). */
class SelectionCueTest {
    private val src = File("src/main/java/app/pokihelp")
    private fun read(path: String) = File(src, path).also { assertTrue("wrong working directory: $it", it.isFile) }.readText()

    @Test fun statPickerSelectionHasAnInkRingAndInkEdges() {
        val tabs = read("feature/dex/DetailTabs.kt")
        val picker = tabs.substring(tabs.indexOf("private fun StatPicker"), tabs.indexOf("internal fun UsageTab"))
        assertTrue("box edge is the ink line", "BorderStroke(PixelLines.outline, MaterialTheme.colorScheme.outline)" in picker)
        assertTrue("selected box adds a 1dp ink ring", Regex("""if \(on\) Modifier\.border\(PixelLines\.outline, MaterialTheme\.colorScheme\.outline\)""").containsMatchIn(picker))
        assertFalse("no faint edge", "outlineVariant" in picker)
        assertFalse("Departure Mono has no bold", "FontWeight.Bold" in picker)
    }

    @Test fun quizOptionsHaveInkEdges() {
        assertFalse(Regex("""\boutlineVariant\b""").containsMatchIn(read("feature/home/HomeCards.kt")))
    }

    @Test fun selectedSegmentHasAnInkRing() {
        assertTrue(".background(selectedContainerColor, PixelShapes.c2).pixelBorder(color = c.outline, shape = PixelShapes.c2)" in read("core/designsystem/components/SegmentedControl.kt"))
    }

    /** 24dp track - 2 x (1dp outline + 3dp gap) = the 16dp knob of spec §4. */
    @Test fun switchKnobStaysSixteenDp() {
        assertTrue("val inset = b + round(3.dp.toPx())" in read("core/designsystem/components/PixelSwitch.kt"))
    }
}
