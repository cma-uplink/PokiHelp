package app.pokihelp.feature

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Owner rule (2026-12-26, no wasted space): option panels are one labelled line of small chips per group, never an eyebrow over a
 * wrapping block of big chips, no "All" chip and no "Clear" on a line of its own.
 */
class CompactFiltersScanTest {
    private fun src(p: String) = File("src/main/java/app/pokihelp/$p").readText()

    @Test fun everyOptionPanelUsesCompactRows() {
        for (p in listOf(
            "feature/teams/page/MovePicker.kt", "feature/calc/FieldPanel.kt", "feature/tracker/TrackerSheets.kt", "feature/board/BoardScreen.kt", "feature/dex/DexScreen.kt",
        )) assertTrue(p, "CompactFilterRow(" in src(p))
    }

    @Test fun theMovePanelHasNoBigChipsAllChipsOrDropDown() {
        val s = src("feature/teams/page/MovePicker.kt")
        assertFalse("PixelFilterChip(" in s)
        assertFalse("OneRowChips(" in s)
        assertFalse("const val ALL" in s)
        assertFalse("tagsOpen" in s)
        assertFalse("SectionLabel(\"Category\")" in s)
    }

    @Test fun clearIsInTheHeaderNotOnItsOwnLine() {
        assertFalse("PixelButton(\"Clear all\", actions::onClearField" in src("feature/calc/FieldPanel.kt"))
        assertFalse("PixelButton(\"Clear field\"" in src("feature/board/BoardScreen.kt"))
        assertTrue("SheetClearAction(\"Clear\", actions::onClearField" in src("feature/calc/FieldPanel.kt"))
    }
}
