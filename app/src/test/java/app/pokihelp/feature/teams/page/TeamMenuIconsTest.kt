package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 10 Task 2: the menus use the drawn icons, and the rows that open a second list carry a chevron. */
class TeamMenuIconsTest {
    @Test fun theMenusUseTheDrawnIconsAndChevrons() {
        val menu = teamMenu(canRedo = false) {}
        val tools = menu.first { it.label == "Tools" }
        assertEquals(IconMeaning.AllTools, tools.meaning); assertTrue(tools.opensList)
        assertTrue(menu.none { it.label != "Tools" && it.opensList }) // the others open their sheet or page at once
        assertEquals(Glyphs.printer.icon, menu.first { it.label == "Print" }.icon)
        assertEquals(IconMeaning.Meta, toolsMenu("t1", {}, {}, {}).first { it.label == "Meta check" }.meaning)
    }
}
