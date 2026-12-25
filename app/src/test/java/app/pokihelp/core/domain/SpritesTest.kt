package app.pokihelp.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SpritesTest {
    @Test fun urls() {
        assertEquals("https://play.pokemonshowdown.com/sprites/home/garchomp.png", Sprites.home("garchomp", shiny = false))
        assertEquals("https://play.pokemonshowdown.com/sprites/home-shiny/garchomp.png", Sprites.home("garchomp", shiny = true))
        assertEquals("https://play.pokemonshowdown.com/sprites/ani-shiny/garchomp.gif", Sprites.animated("garchomp", shiny = true))
    }

    @Test fun gen5Urls() {
        assertEquals("https://play.pokemonshowdown.com/sprites/gen5/garchomp.png", Sprites.gen5("garchomp", shiny = false))
        assertEquals("https://play.pokemonshowdown.com/sprites/gen5-shiny/garchomp.png", Sprites.gen5("garchomp", shiny = true))
    }

    @Test fun integerScale() {
        assertEquals(1, Sprites.integerScale(96, 40))
        assertEquals(1, Sprites.integerScale(96, 96))
        assertEquals(1, Sprites.integerScale(96, 191))
        assertEquals(2, Sprites.integerScale(96, 192))
        assertEquals(4, Sprites.integerScale(96, 400))
    }

    @Test fun pixelScale() {
        assertEquals(0, Sprites.pixelScale(96, 71))
        assertEquals(1, Sprites.pixelScale(96, 72))
        assertEquals(2, Sprites.pixelScale(96, 200))
    }

    @Test fun farigirafShinyGen5IsAPlainCopySoItCountsAsMissing() {
        assertEquals(false, Sprites.hasGen5Shiny("farigiraf"))
        assertEquals(true, Sprites.hasGen5Shiny("garchomp"))
        assertEquals(true, Sprites.isGen5Missing(Sprites.gen5("farigiraf", shiny = true)))
        assertEquals(false, Sprites.isGen5Missing(Sprites.gen5("farigiraf", shiny = false)))
        assertEquals(false, Sprites.isGen5Missing(Sprites.gen5("garchomp", shiny = true)))
    }

    @Test fun missingGen5Set() {
        val u = Sprites.gen5("mega-z-test", shiny = false)
        assertEquals(false, Sprites.isGen5Missing(u))
        Sprites.markGen5Missing(u)
        assertEquals(true, Sprites.isGen5Missing(u))
        assertEquals(false, Sprites.isGen5Missing(Sprites.gen5("mega-z-test", shiny = true)))
        assertEquals(false, Sprites.isGen5Missing(u, now = System.currentTimeMillis() + Sprites.LIVE_404_MS + 1)) // a live 404 is only trusted for a while
        Sprites.clearGen5Missing(u)
        assertEquals(false, Sprites.isGen5Missing(u))
    }
}
