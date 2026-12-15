package app.pokihelp.feature.home

import androidx.compose.ui.graphics.Color
import app.pokihelp.core.designsystem.art.VoxelIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    private fun tool(label: String, isTab: Boolean) = QuickTool(label, label, VoxelIcons.calc, Color.Black, {}, isTab)
    private val tools = listOf(tool("Calc", true), tool("Tiers", false), tool("Teams", true), tool("Pro", false), tool("Types", false))

    @Test fun allToolsWhenTheirLabelsFit() = assertEquals(5, quickToolsFor(tools) { true }.size)
    @Test fun onlyToolsTheBottomBarLacksWhenTheyDoNot() =
        assertEquals(listOf("Tiers", "Pro", "Types"), quickToolsFor(tools) { it < 5 }.map { it.label })
    @Test fun neverAnEmptyRow() = assertEquals(1, quickToolsFor(listOf(tool("Calc", true))) { false }.size)

    @Test fun oneTeamFillsTheRowAndMoreLetTheNextPeek() {
        assertEquals(300f, teamCardWidth(320f, 10f, 1))
        assertEquals(360f, teamCardWidth(800f, 16f, 1)) // a tablet keeps a card-sized card
        for ((screen, pad) in listOf(320f to 10f, 360f to 16f, 411f to 16f, 800f to 16f)) for (count in 2..6) {
            val w = teamCardWidth(screen, pad, count)
            val peek = screen - pad - w - 8
            assertTrue("$screen/$count: $peek", peek >= 24f)
            assertTrue("$screen/$count: $w", w <= 320f)
        }
    }
}
