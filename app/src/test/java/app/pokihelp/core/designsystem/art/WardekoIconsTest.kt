package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WardekoIconsTest {
    @Test fun everyGridIs16By16WithOnlyDesignKeys() = WardekoIcons.grids.forEach { (n, rows) ->
        assertEquals(n, 16, rows.size); rows.forEach { assertEquals(n, 16, it.length) }
        assertTrue(n, rows.joinToString("").all { it in ".ondgyckps" })
    }

    @Test fun designGridsRegulationAndShiny() {
        assertEquals(32, WardekoIcons.grids.size); assertTrue("tool-regulation" in WardekoIcons.grids); assertTrue("mark-shiny" in WardekoIcons.grids)
    }

    @Test fun shinyMarkUsesTheDesignPaletteAndOutline() {
        val r = WardekoIcons.grids.getValue("mark-shiny")
        assertTrue(setOf('o', 'g', 'y').containsAll(r.joinToString("").toSet() - '.'))
        assertEquals(emptyList<String>(), openOutline(r))
    }

    @Test fun regulationUsesTheDesignPaletteAndOutline() {
        val r = WardekoIcons.grids.getValue("tool-regulation")
        assertEquals(setOf('o', 'n', 'd', 'g', 'y', 'c'), r.joinToString("").toSet() - '.')
        assertEquals(emptyList<String>(), openOutline(r))
    }

    /** 1-px outline: every opaque pixel on the grid edge or next to transparency is 'o'. Returns the pixels that are not. */
    private fun openOutline(r: List<String>): List<String> {
        val bad = mutableListOf<String>()
        for (y in 0..15) for (x in 0..15) {
            val ch = r[y][x]; if (ch == '.') continue
            val edge = listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) -> a !in 0..15 || b !in 0..15 || r[b][a] == '.' }
            if (edge && ch != 'o') bad += "($x,$y)"
        }
        return bad
    }

    /** The design draws nav-meta and tool-settings with a few open edge pixels; they are transcribed as drawn. */
    @Test fun designGridsKeepTheOneOutline() = WardekoIcons.grids.filterKeys { it != "nav-meta" && it != "tool-settings" }
        .forEach { (n, rows) -> assertEquals(n, emptyList<String>(), openOutline(rows)) }

    @Test fun openEdgesOfTheTwoDesignGridsAreAsMeasured() {
        assertEquals(listOf("(13,4)", "(8,7)", "(3,11)"), openOutline(WardekoIcons.grids.getValue("nav-meta")))
        assertEquals(listOf("(4,12)", "(11,12)"), openOutline(WardekoIcons.grids.getValue("tool-settings")))
    }

    @Test fun everyPaletteHasAllNineKeys() = IconColouring.entries.forEach {
        assertEquals(setOf('o', 'n', 'd', 'g', 'y', 'c', 'k', 'p', 's'), WardekoIcons.palette(it).keys)
    }

    @Test fun paletteValuesMatchIconGrids() {
        assertEquals(Color(0xFF2A1F35), WardekoIcons.palette(IconColouring.Light).getValue('o'))
        assertEquals(Color(0xFFA6ABDC), WardekoIcons.palette(IconColouring.Dark).getValue('o'))
        assertEquals(Color(0xFFA6ABDC), WardekoIcons.palette(IconColouring.Unlit).getValue('o'))
        assertEquals(Color(0xFF6A6E9E), WardekoIcons.palette(IconColouring.Unlit).getValue('g'))
        assertEquals(Color(0xFFB8AC8A), WardekoIcons.palette(IconColouring.UnlitLight).getValue('g'))
        assertEquals(Color(0xFF2C3A70), WardekoIcons.palette(IconColouring.Dark).getValue('d'))
        assertEquals(Color(0xFFFFF4D8), WardekoIcons.palette(IconColouring.Unlit).getValue('c'))
    }

    @Test fun everyGridIsDistinct() = assertEquals(32, WardekoIcons.grids.values.toSet().size)

    @Test fun navIconsHaveThreeColouringsAndToolsTwo() {
        val navs = listOf(IconMeaning.Home, IconMeaning.Dex, IconMeaning.Calc, IconMeaning.Teams, IconMeaning.Meta)
        navs.forEach { m ->
            assertNotSame(m.name, WardekoIcons.nav(m, true), WardekoIcons.nav(m, false))
            assertTrue(WardekoIcons.nav(m, true).name.endsWith("-dark")); assertTrue(WardekoIcons.nav(m, false).name.endsWith("-unlit"))
            assertTrue(WardekoIcons.vector(gridFor(m)!!, IconColouring.Light).name.endsWith("-light"))
        }
        // 32 grids x light and dark, plus the 5 nav icons unlit on each bar
        assertEquals(32 * 2 + 10, WardekoIcons.all.size)
        assertEquals(WardekoIcons.all.size, WardekoIcons.all.map { it.name }.toSet().size)
    }

    @Test fun vectorsAreCached() = assertSame(WardekoIcons.vector("nav-home", IconColouring.Light), WardekoIcons.vector("nav-home", IconColouring.Light))

    @Test fun everyMeaningButTheThreeActionsHasAGrid() {
        assertEquals(setOf(IconMeaning.Add, IconMeaning.Update, IconMeaning.Restore), IconMeaning.entries.filter { gridFor(it) == null }.toSet())
        assertEquals(32, IconMeaning.entries.mapNotNull { gridFor(it) }.toSet().size)
    }
}
