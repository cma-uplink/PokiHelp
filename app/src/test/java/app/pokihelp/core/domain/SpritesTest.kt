package app.pokihelp.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SpritesTest {
    @Test fun urls() {
        assertEquals("https://play.pokemonshowdown.com/sprites/home/garchomp.png", Sprites.home("garchomp", shiny = false))
        assertEquals("https://play.pokemonshowdown.com/sprites/home-shiny/garchomp.png", Sprites.home("garchomp", shiny = true))
        assertEquals("https://play.pokemonshowdown.com/sprites/ani-shiny/garchomp.gif", Sprites.animated("garchomp", shiny = true))
    }
}
