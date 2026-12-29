package app.pokihelp.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    private val themes: List<Triple<String, ColorScheme, PokiExtendedColors>> = listOf(
        Triple("light", PokiLightColors, PokiLightExtended),
        Triple("dark", PokiDarkColors, PokiDarkExtended),
    )

    private fun surfaces(c: ColorScheme, x: PokiExtendedColors) =
        mapOf("background" to c.background, "cardFill" to x.cardFill, "surfaceContainer" to c.surfaceContainer, "surfaceContainerHigh" to c.surfaceContainerHigh)

    private fun outlineShows(name: String, c: ColorScheme, x: PokiExtendedColors) {
        for ((n, s) in surfaces(c, x)) {
            val r = contrast(c.outline, s)
            assertTrue("$name outline on $n is $r", r >= 3.0)
        }
    }

    @Test fun darkOutlineIsVisible() = outlineShows("dark", PokiDarkColors, PokiDarkExtended)

    @Test fun lightOutlineIsVisible() = outlineShows("light", PokiLightColors, PokiLightExtended)

    @Test fun cardsAreLighterThanThePage() {
        for ((n, c, x) in themes) assertTrue("$n card", x.cardFill.luminance() > c.background.luminance())
    }

    @Test fun raisedIsLighterThanCardInDark() {
        assertTrue(PokiDarkExtended.raisedFill.luminance() > PokiDarkExtended.cardFill.luminance())
    }

    @Test fun textReadsOnEverySurface() {
        for ((n, c, x) in themes) {
            val on = mapOf("background" to c.background, "cardFill" to x.cardFill, "raisedFill" to x.raisedFill, "surfaceContainer" to c.surfaceContainer)
            for ((sn, s) in on) for ((tn, t) in mapOf("onSurface" to c.onSurface, "onSurfaceVariant" to c.onSurfaceVariant)) {
                val r = contrast(t, s)
                assertTrue("$n $tn on $sn is $r", r >= 4.5)
            }
        }
    }

    @Test fun cardEdgesShow() {
        for ((n, c, _) in themes) {
            val r = contrast(c.outlineVariant, c.background)
            assertTrue("$n outlineVariant on page is $r", r >= 1.8)
        }
    }

    @Test fun darkSpriteFramesAreLight() {
        for (t in ALL_TYPES) {
            assertTrue("$t", spriteFrameFill(t, dark = true).luminance() > PokiDarkColors.surfaceContainer.luminance())
        }
    }

    /** Design 0.51 `--t-tint`: the type's own colour at 22% over the card. */
    @Test fun lightSpriteFramesKeepTheTypeTint() {
        for (t in ALL_TYPES) assertTrue(t, spriteFrameFill(t, dark = false) == pokiTypeColors(false)[t].chip.copy(alpha = 0.22f).compositeOver(PokiLightExtended.cardFill))
    }

    @Test fun tilesAreLighterThanTheirCardInDark() {
        assertTrue(PokiDarkExtended.tileFill.luminance() > PokiDarkExtended.cardFill.luminance())
    }

    @Test fun slabSideStaysOffThePage() {
        for ((n, c, x) in themes) {
            val page = contrast(x.slabStep, c.background)
            assertTrue("$n slabStep on page is $page", page >= 1.4)
            val card = contrast(x.slabStep, x.raisedFill)
            assertTrue("$n slabStep on raisedFill is $card", card >= 1.3)
        }
    }
}
