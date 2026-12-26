package app.pokihelp.screenshots

import app.pokihelp.feature.teams.page.ItemMovePreview
import org.junit.Test

/** The Item Clause move's confirm, drawn inline in its dialog tile: the suggestion, and the list "Other item" opens. */
class ItemMoveScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun itemMove() = snap("item_move") { ItemMovePreview(look.dark) }
    @Test fun itemMoveOther() = snap("item_move_other") { ItemMovePreview(look.dark, open = true) }
}
