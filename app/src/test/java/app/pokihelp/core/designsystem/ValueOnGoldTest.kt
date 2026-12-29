package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gate finding: in dark mode the night teal "100%" on a selected (gold) picker row was nearly invisible. */
class ValueOnGoldTest {
    @Test fun goldTakesTheDayTeal() {
        val gold = PokiDarkColors.primaryContainer
        assertTrue(contrast(PokiLightExtended.value, gold) >= 3.0) // large text (numberMid 18 sp): AA is 3:1; it is about 4.5:1
        assertTrue(contrast(PokiDarkExtended.value, gold) < 1.5) // why the night teal can't sit on gold
    }

    /** UI audit A1: a selected picker row is now the selection fill (ink by day, cream by night), so its share takes the teal that reads there. */
    @Test fun selectionTakesTheTealThatReads() {
        for ((scheme, ext) in listOf(PokiLightColors to PokiLightExtended, PokiDarkColors to PokiDarkExtended)) {
            val fill = selectionLook(scheme).fill
            val teal = ext.selectedValue
            assertTrue("share on $fill is ${contrast(teal, fill)}", contrast(teal, fill) >= 3.0) // large text (numberMid 18 sp)
        }
    }

    @Test fun selectedPickerRowsUseIt() {
        fun src(f: String) = File("src/main/java/app/pokihelp/feature/teams/page/$f").readText()
        // Wave 4: the pinned chosen block is the selection fill, so its share takes the teal that reads there; so do selected tiles.
        assertTrue("if (onSelection) LocalContentColor.current else valueInk(false)" in src("AbilityChooser.kt"))
        // The chosen item's share is in the fill's own ink (board C7), never the page's teal.
        assertTrue("trailing = share?.let { { ChosenShare(it) } }" in src("ItemPicker.kt"))
        // The nature picker's chosen row shows the stats, not a share, so its shares never stand on the selection fill.
        assertFalse("onSelection = true" in src("NaturePicker.kt"))
    }
}
