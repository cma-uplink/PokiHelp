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
        for ((screen, pad) in listOf(320f to 10f, 360f to 16f, 411f to 16f)) {
            val peek = screen - pad - teamCardWidth(screen, pad, 3) - 8
            assertTrue("$screen: $peek", peek >= 24f)
        }
    }
}
