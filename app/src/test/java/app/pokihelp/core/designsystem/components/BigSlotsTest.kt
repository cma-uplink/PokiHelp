package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** HD spec H2 §4 and ruling 12: only the detail hero and the calc cards use the HOME render; lists keep gen5 pixels. */
class BigSlotsTest {
    private val src = File("src/main/java/app/pokihelp")
    private fun smooth(path: String) = Regex("SpriteStyle\\.Smooth").findAll(File(src, path).readText()).count()

    @Test fun onlyTheDetailHeroAndCalcCardsUseTheHomeRender() {
        assertEquals(1, smooth("feature/dex/DetailScreen.kt"))
        assertEquals(1, smooth("feature/calc/CalcCards.kt"))
        val others = src.walkTopDown()
            .filter { it.extension == "kt" && it.name !in setOf("DetailScreen.kt", "CalcCards.kt", "SpriteSlot.kt") }
            .filter { "SpriteStyle.Smooth" in it.readText() }.map { it.name }.toList()
        assertEquals(emptyList<String>(), others)
    }

    /** Ruling 13: HOME is filtered bilinear; gen5 is whole-number scaled and unfiltered. */
    @Test fun homeIsBilinearAndGen5IsUnfiltered() {
        val slot = File(src, "core/designsystem/components/SpriteSlot.kt").readText()
        assertTrue(slot.contains("ContentScale.Fit, FilterQuality.Low"))
        assertTrue(slot.contains("ContentScale.FillBounds, FilterQuality.None"))
    }
}
