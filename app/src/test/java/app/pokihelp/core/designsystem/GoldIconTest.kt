package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.art.IconColouring
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.components.iconColouringDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Gate finding: in dark mode the selected shiny toggle drew the dark colouring's pale outline on gold, barely visible. */
class GoldIconTest {
    @Test fun anIconOnGoldKeepsItsDarkInk() {
        assertFalse(iconColouringDark(darkTheme = true, onGold = true))
        assertTrue(iconColouringDark(darkTheme = true, onGold = false))
        assertFalse(iconColouringDark(darkTheme = false, onGold = false))
        val gold = PokiDarkColors.primaryContainer
        assertTrue(contrast(WardekoIcons.palette(IconColouring.Light).getValue('o'), gold) >= 3.0)
        assertTrue(contrast(WardekoIcons.palette(IconColouring.Dark).getValue('o'), gold) < 3.0) // why gold can't take the dark one
    }

    /** UI audit A1: the selection fill is the inverse surface, so an icon on it takes the other theme's colouring. */
    @Test fun anIconOnTheSelectionTakesTheOtherColouring() {
        assertTrue(iconColouringDark(darkTheme = false, onGold = false, onSelection = true))
        assertFalse(iconColouringDark(darkTheme = true, onGold = false, onSelection = true))
        val dayInk = selectionLook(PokiLightColors).fill
        val nightCream = selectionLook(PokiDarkColors).fill
        assertTrue(contrast(WardekoIcons.palette(IconColouring.Dark).getValue('o'), dayInk) >= 3.0)
        assertTrue(contrast(WardekoIcons.palette(IconColouring.Light).getValue('o'), nightCream) >= 3.0)
    }

    @Test fun theShinyTogglesSayWhenTheyAreSelected() {
        fun src(f: String) = File("src/main/java/app/pokihelp/$f").readText()
        // The full header's chip is the selection ink when on (A1), and so is My Pokémon's toggle. (Wave 3: the compact header
        // no longer has a Shiny toggle; it waits at the top.)
        assertEquals(1, Regex(Regex.escape("appIconVector(IconMeaning.Shiny, onSelection = shinyOn)")).findAll(src("feature/teams/page/SheetHeader.kt")).count())
        assertTrue("appIconVector(IconMeaning.Shiny, onSelection = entry.shiny)" in src("feature/collection/CollectionScreen.kt"))
    }
}
