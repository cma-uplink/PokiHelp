package app.pokihelp.feature

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Owner rule (2026-12-26, no wasted space): option panels are one labelled line of small chips per group, never an eyebrow over a
 * wrapping block of big chips, no "All" chip and no "Clear" on a line of its own.
 */
class CompactFiltersScanTest {
    private fun src(p: String) = File("src/main/java/app/pokihelp/$p").readText()

    @Test fun everyOptionPanelUsesCompactRows() {
        for (p in listOf(
            "feature/teams/page/MovePicker.kt", "feature/calc/FieldPanel.kt", "feature/tracker/TrackerSheets.kt", "feature/board/BoardScreen.kt",
        )) assertTrue(p, "CompactFilterRow(" in src(p))
        // The Dex and a Pokémon's moves share the one filter sheet of design 0.51.
        assertTrue("MoveFilterSheet(" in src("feature/dex/DexScreen.kt") && "MoveFilterSheet(" in src("feature/dex/DetailMoves.kt"))
    }

    @Test fun theMovePanelHasNoBigChipsAllChipsOrDropDown() {
        val s = src("feature/teams/page/MovePicker.kt")
        // The one chip size since design 0.51; outside the rows only the sort line places its two chips itself.
        assertEquals(1, Regex("""\bPixelFilterChip\(""").findAll(s).count())
        assertTrue("PixelFilterChip(s.label, s == sort" in s)
        assertFalse("OneRowChips(" in s)
        assertFalse("const val ALL" in s)
        assertFalse("tagsOpen" in s)
        assertFalse("SectionLabel(\"Category\")" in s)
    }

    /**
     * Owner (2026-12-26): filter and option rows never scroll sideways and never leave chips off screen; what does not fit is behind
     * "+N ▾", which opens the row's options in a centred pop-up.
     */
    @Test fun noFilterRowScrollsSideways() {
        val row = File("src/main/java/app/pokihelp/core/designsystem/components/CompactFilterRow.kt").readText()
        assertFalse("horizontalScroll" in row)
        assertFalse("FadingChipRow" in row)
        assertTrue("OptionsDialog(" in row)
        assertFalse("ModalBottomSheet" in File("src/main/java/app/pokihelp/core/designsystem/components/OptionsDialog.kt").readText())
        for (p in listOf(
            "feature/teams/page/MovePicker.kt", "feature/calc/FieldPanel.kt", "feature/tracker/TrackerSheets.kt", "feature/board/BoardScreen.kt",
            "feature/dex/DexScreen.kt", "feature/teams/page/SpeedTab.kt", "feature/teams/weakness/MatchFinderScreen.kt",
        )) assertFalse(p, "horizontalScroll" in src(p))
        // The Damage tab's sprite rows still scroll; its conditions are a filter row.
        val damage = src("feature/teams/page/DamageTab.kt")
        assertFalse("horizontalScroll" in damage.substringAfter("private fun ConditionChips(").substringBefore("internal const val CONDITIONS"))
        assertTrue("CompactFilterRow(CONDITIONS" in damage)
        assertTrue("CompactFilterRow(" in src("feature/teams/page/SpeedTab.kt"))
    }

    @Test fun clearIsInTheHeaderNotOnItsOwnLine() {
        assertFalse("PixelButton(\"Clear all\", actions::onClearField" in src("feature/calc/FieldPanel.kt"))
        assertFalse("PixelButton(\"Clear field\"" in src("feature/board/BoardScreen.kt"))
        assertTrue("SheetClearAction(\"Clear\", actions::onClearField" in src("feature/calc/FieldPanel.kt"))
    }
}
