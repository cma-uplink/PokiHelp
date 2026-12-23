package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.AppIcons
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q22: control heights are minimums, so text that grows at 1.3x is never clipped. */
class ControlSizesTest {
    private val names = "chipTile|iconTile|buttonTile|buttonCompact|segmentTrack"
    private val fixed = Regex("""(Modifier\.height|\.height|\.size)\([^)]*\b($names)\b""")

    @Test fun controlSizesAreMinimums() {
        val dir = File("src/main/java/app/pokihelp/core/designsystem/components")
        val files = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("wrong working directory: $dir", files.isNotEmpty())
        val bad = files.filter { fixed.containsMatchIn(it.readText()) }.map { it.name }
        assertTrue("fixed control size in $bad", bad.isEmpty())
    }

    /** Pro mode only compacts if controls read LocalDenseTokens; the static Dense control sizes live in Tokens.kt and ProDensity.kt only. */
    @Test fun staticControlSizesAreReadOnlyInTheTokenFiles() {
        val ref = Regex("""\bDense\.(chipTile|iconTile|buttonTile|segmentTrack)\b""")
        val root = File("src/main/java/app/pokihelp")
        assertTrue("wrong working directory: $root", root.isDirectory)
        val bad = root.walkTopDown().filter { it.extension == "kt" && it.name !in setOf("Tokens.kt", "ProDensity.kt") && ref.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue("static Dense control size read in $bad", bad.isEmpty())
    }

    @Test fun colouredIconsDrawAtTwentyAndGlyphsAtSixteen() {
        assertEquals(20.dp, buttonIconSize(AppIcons.get(IconMeaning.Home, false)))
        assertEquals(16.dp, buttonIconSize(AppIcons.get(IconMeaning.Add, false)))
        assertEquals(16.dp, buttonIconSize(PixelIcons.plus))
    }

    /** In a scrolling page the height is unbounded and fillMaxHeight does nothing, so side-by-side segments must take the
     *  48dp minimum themselves, or the selected chip shrinks to a thin bar over its label (phase 1 regression, seen on the emulator). */
    @Test fun sideBySideSegmentsTakeTheTouchMinimumThemselves() {
        val src = File("src/main/java/app/pokihelp/core/designsystem/components/SegmentedControl.kt").also { assertTrue(it.exists()) }.readText()
        val sideBySide = src.substringAfter("if (sideBySide) {").substringBefore("} else {")
        assertTrue("each segment needs heightIn(min = TARGET)", Regex("""Segment\(i, label, Modifier\.weight\(1f\)[^,]*heightIn\(min = TARGET\)""").containsMatchIn(sideBySide))
    }
}
