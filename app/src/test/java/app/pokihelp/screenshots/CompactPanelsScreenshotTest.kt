package app.pokihelp.screenshots

import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.FieldPanel
import app.pokihelp.feature.calc.previewCalcState
import app.pokihelp.feature.dex.COLUMN_SHEET_TITLE
import app.pokihelp.feature.dex.DexColumn
import app.pokihelp.feature.dex.DexOrder
import app.pokihelp.feature.dex.PickGroup
import app.pokihelp.feature.dex.PickSheet
import app.pokihelp.feature.dex.SORT_ORDER_LABEL
import app.pokihelp.feature.tracker.FieldSheet
import app.pokihelp.feature.tracker.TrackerRead
import org.junit.Test

/** Owner rule (2026-12-26, no wasted space): the option panels as one labelled line of small chips per group. */
class CompactPanelsScreenshotTest(look: Look) : ScreenshotTest(look) {
    /** The Calc tab's open Field section on its own. */
    @Test fun calcField() = snap("calc_field") { FieldPanel(previewCalcState.inputs, object : CalcActions {}, initiallyOpen = true) }

    /** The Pokédex list's Sort sheet: the order and the right column, one line each. */
    @Test fun dexSort() = snapScreen("dex_sort") {
        PickSheet(
            listOf(
                PickGroup(SORT_ORDER_LABEL, DexOrder.entries.map { it to it.spoken }, { it == DexOrder.NUMBER }) {},
                PickGroup(COLUMN_SHEET_TITLE, DexColumn.entries.map { it to it.spoken }, { it == DexColumn.BST }) {},
            ),
            {}, title = "Sort",
        )
    }

    /** The battle tracker's Field sheet with nothing on yet. */
    @Test fun trackerField() = snapScreen("tracker_field") {
        FieldSheet(TrackerRead(emptyList(), emptyList(), emptyMap(), 1, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), {}, {})
    }
}
