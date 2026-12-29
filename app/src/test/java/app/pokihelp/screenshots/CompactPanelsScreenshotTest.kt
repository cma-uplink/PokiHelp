package app.pokihelp.screenshots

import app.pokihelp.feature.dex.DexFilters
import app.pokihelp.feature.dex.DexSortDialog
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.OptionsDialogBody
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.FieldPanel
import app.pokihelp.feature.calc.previewCalcState
import app.pokihelp.feature.tracker.FieldSheet
import app.pokihelp.feature.tracker.TrackerRead
import org.junit.Test

/** Owner rule (2026-12-26, no wasted space): the option panels as one labelled line of small chips per group. */
class CompactPanelsScreenshotTest(look: Look) : ScreenshotTest(look) {
    /** The Calc tab's open Field section on its own. */
    @Test fun calcField() = snap("calc_field") { FieldPanel(previewCalcState.inputs, object : CalcActions {}, initiallyOpen = true) }

    /** The Pokédex list's Sort pop-up: what to sort by, and which way round. */
    @Test fun dexSort() = snapScreen("dex_sort") { DexSortDialog(DexFilters(), {}, {}, {}) }

    /** A row's "+N ▾" pop-up in the middle of the screen: every Type, two picked, "Clear" and "Done". */
    @Test fun filterOptions() = snap("filter_options") {
        val types = listOf("Normal", "Fire", "Water", "Grass", "Electric", "Ice", "Fighting", "Poison", "Ground", "Flying", "Psychic", "Bug", "Rock", "Ghost", "Dragon", "Dark", "Steel", "Fairy")
        PixelDialogSurface {
            OptionsDialogBody("Type", types.map { t -> FilterOption(t, t == "Ground" || t == "Fairy", {}, leading = { TypeIcon(t, size = 14.dp, nameOnLongPress = false) }) }, false, {}, onClear = {})
        }
    }

    /** The battle tracker's Field sheet with nothing on yet. */
    @Test fun trackerField() = snapScreen("tracker_field") {
        FieldSheet(TrackerRead(emptyList(), emptyList(), emptyMap(), 1, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), {}, {})
    }
}
