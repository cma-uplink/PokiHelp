package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.art.IconMeaning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 10 Task 2: the menus use the drawn icons, and the rows that open a second list carry a chevron. */
class TeamMenuIconsTest {
    @Test fun theMenusUseTheDrawnIconsAndChevrons() {
        val menu = teamMenu(canRedo = false, note = "", folder = null) {}
        val tools = menu.first { it.label == "Tools" }
        assertEquals(IconMeaning.AllTools, tools.meaning); assertTrue(tools.opensList)
        assertTrue(menu.first { it.label == "Move to folder" }.opensList)
        assertEquals(IconMeaning.TeamSheet, menu.first { it.label == "Print" }.meaning)
        assertEquals(IconMeaning.Meta, toolsMenu("t1", {}, {}, {}).first { it.label == "Meta check" }.meaning)
    }
}
