package app.pokihelp.feature.teams.share

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** The share card's copy of the Lantern glow can never drift from the owner's grids (docs/brand/src/icons.txt). */
class LanternGlowArtTest {
    private val block: List<String> = File("../docs/brand/src/icons.txt").readLines().let { lines ->
        val start = lines.indexOf("@icon lantern-glow | Lantern glow")
        lines.drop(start + 1).takeWhile { !it.startsWith("@icon") }
    }

    private fun layer(name: String) = block.dropWhile { it != "layer $name" }.drop(1).takeWhile { it.isNotEmpty() && !it.startsWith("layer") }.take(LanternGlowArt.SIZE)

    @Test fun gridsAndColoursMatchTheBrandSource() {
        assertEquals(layer("bg"), LanternGlowArt.BG)
        assertEquals(layer("fg"), LanternGlowArt.FG)
        val palette = block.takeWhile { !it.startsWith("layer") }.filter { '=' in it }.associate { it[0] to (0xFF000000.toInt() or it.substringAfter('=').toInt(16)) }
        assertEquals(palette, LanternGlowArt.PALETTE)
    }

    @Test fun theLanternSitsOnTheGlow() {
        val px = LanternGlowArt.pixels
        assertEquals(LanternGlowArt.SIZE * LanternGlowArt.SIZE, px.size)
        assertEquals(LanternGlowArt.PALETTE['A'], px[0]) // a corner of the glow
        assertEquals(LanternGlowArt.PALETTE['K'], px[7 * LanternGlowArt.SIZE + 16]) // the top of the lantern's handle
    }
}
