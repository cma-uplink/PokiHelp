package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TabSqueezeTest {
    @Test fun sharesTheLeftoverEqually() = assertEquals(listOf(60f, 40f), squeezedTabs(100f, listOf(40f, 20f), 5f))
    @Test fun scrollsWhenTheShareIsTooSmall() = assertNull(squeezedTabs(100f, listOf(50f, 41f), 5f))
    @Test fun scrollsWhenATabWouldBeUnder48() = assertNull(squeezedTabs(200f, listOf(10f, 150f), 5f, 48f))
    @Test fun exactly48Squeezes() = assertNotNull(squeezedTabs(200f, listOf(28f, 132f), 5f, 48f))

    @Test fun fourTabsNeedNoScrollOnASmallPhone() {
        for (tabs in listOf(listOf("Pokémon", "Moves", "Abilities", "Items"), listOf("Usage", "Movers", "Teams", "Watchlist")))
            assertNotNull(squeezedTabs(320f, tabs.map { AppFonts.departure(it, 13f, ChromeMaxFontScale) }, 6f, 48f))
    }
}
