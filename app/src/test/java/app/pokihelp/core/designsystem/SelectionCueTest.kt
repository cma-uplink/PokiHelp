package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hard rule: a selected control is never marked by colour alone, and control edges are the 1dp ink line (source checks). */
class SelectionCueTest {
    private val src = File("src/main/java/app/pokihelp")
    private fun read(path: String) = File(src, path).also { assertTrue("wrong working directory: $it", it.isFile) }.readText()

    /**
     * Home's controls (cards, tiles, rows, chips) have ink edges, never the faint outlineVariant. The two decorative uses are
     * allowed: the no-grade band in HomeBand.kt and the mascot bubble's tail, neither of which can be selected.
     */
    @Test fun homeControlsHaveInkEdges() {
        val home = File(src, "feature/home").listFiles { f -> f.extension == "kt" }!!.sortedBy { it.name }
        assertTrue("wrong working directory", home.isNotEmpty())
        val faint = home.filter { it.name != "HomeBand.kt" }.flatMap { f ->
            f.readLines().filter { Regex("""\boutlineVariant\b""").containsMatchIn(it) && it.trim() != "Tail(c.outlineVariant)" }.map { "${f.name}: ${it.trim()}" }
        }
        assertTrue("faint edges on Home controls: $faint", faint.isEmpty())
        assertTrue(Regex("""\boutlineVariant\b""").containsMatchIn(read("feature/home/HomeBand.kt"))) // the allowed band is still the one place
    }

    /** UI audit A1: a selected segment or chip is the selection ink with the corner notch, never gold alone. */
    @Test fun selectedSegmentAndChipCarryTheNotch() {
        for (f in listOf("SegmentedControl.kt", "PixelFilterChip.kt", "PixelButton.kt", "TypePickerSheet.kt", "NatureGrid.kt")) {
            val s = read("core/designsystem/components/$f")
            assertTrue("$f draws the notch", "SelectedNotch(" in s)
            assertTrue("$f uses the selection look", "selection" in s)
        }
    }

    /** 26dp track - 2 x (1dp outline + 3dp gap) = the 18dp knob. */
    @Test fun switchKnobIsEighteenDp() {
        val src = read("core/designsystem/components/PixelSwitch.kt")
        assertTrue("Modifier.size(44.dp, 26.dp)" in src)
        assertTrue("val inset = b + round(3.dp.toPx())" in src)
    }
}
