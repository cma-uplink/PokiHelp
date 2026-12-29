package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dark mode pass (wave 2): muted ink on a type tint stays readable; the Pokémon page's dex number uses it. */
class QuietInkTest {
    private val types = listOf(
        "normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground",
        "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy",
    )

    @Test fun mutedNumbersReadOnEveryTypeTintInBothThemes() {
        for (dark in listOf(false, true)) for (type in types) {
            val t = pokiTypeColors(dark)[type]
            val ratio = contrast(quietInk(t.onTint, t.tint), t.tint)
            assertTrue("$type dark=$dark: $ratio", ratio >= 4.5)
            // The Pokémon page's header: the sprite frame's fill with the page's ink.
            val fill = spriteFrameFill(type, dark)
            val ink = (if (dark) PokiDarkColors else PokiLightColors).onSurface
            assertTrue("header $type dark=$dark", contrast(ink, fill) >= 4.5 && contrast(quietInk(ink, fill), fill) >= 4.5)
        }
    }

    @Test fun staysAsQuietAsAskedWhenThatAlreadyReads() {
        val ink = Color(0xFF000000)
        val page = Color(0xFFFFFFFF)
        // Black at 70% on white is #4D4D4D, about 8.6:1: no need to step up.
        assertEquals(contrast(Color(0xFF4D4D4D), page), contrast(quietInk(ink, page), page), 0.25)
    }

    @Test fun neverGoesPastFullInk() {
        val grey = Color(0xFF999999)
        assertEquals(grey.toArgb(), quietInk(grey, Color(0xFFAAAAAA)).toArgb())
    }
}
