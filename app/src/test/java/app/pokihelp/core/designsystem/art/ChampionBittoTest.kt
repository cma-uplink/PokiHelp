package app.pokihelp.core.designsystem.art

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ChampionBittoTest {
    /** build/art-preview/bitto-options.png: the three versions for the owner to choose from. */
    @Test fun optionsSheet() = assertTrue(ChampionSheet.write(File(ArtPreview.dir, "bitto-options.png"), BittoHd.idle.pixels()).exists())

    /** Only colours from the material ramps and the ink, in both sizes, and nothing cut off at the top or bottom. */
    @Test fun everyVersionIsCleanPixelArt() {
        val allowed = Mat.entries.flatMap { it.ramp.toList() }.toSet() + Cel.INK
        for (o in ChampionOption.entries) for (size in listOf(96, 48)) {
            val px = Cel(size).apply(o.draw).argb()
            val strays = px.flatMap { row -> row.filter { it ushr 24 == 255 && (it and 0xFFFFFF) !in allowed } }
            assertTrue("$o at $size: ${strays.size} colours off the ramps", strays.isEmpty())
            assertTrue("$o at $size is empty", px.opaqueCount() > size * size / 5)
            assertTrue("$o at $size is cut off", (px.first() + px.last()).all { it == 0 || it and 0xFFFFFF == Cel.INK })
        }
    }
}
