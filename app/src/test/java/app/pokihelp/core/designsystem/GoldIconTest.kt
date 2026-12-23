package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.art.IconColouring
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.components.iconColouringDark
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

    @Test fun theShinyTogglesSayWhenTheyAreGold() {
        fun src(f: String) = File("src/main/java/app/pokihelp/$f").readText()
        assertTrue("appIconVector(IconMeaning.Shiny, onGold = slot.shiny)" in src("feature/teams/page/PokemonSheet.kt"))
        assertTrue("appIconVector(IconMeaning.Shiny, onGold = entry.shiny)" in src("feature/collection/CollectionScreen.kt"))
    }
}
