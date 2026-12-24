package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PokiMotion
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarFillTest {
    @Test fun aFullBarTakesTenBlocks() = assertEquals(BAR_BLOCKS, barSteps(0f, 1f))
    @Test fun halfABarTakesFive() = assertEquals(5, barSteps(0f, 0.5f))
    @Test fun anyChangeTakesAtLeastOneBlock() = assertEquals(1, barSteps(0.40f, 0.41f))
    @Test fun noChangeTakesNone() = assertEquals(0, barSteps(0.3f, 0.3f))
    @Test fun shrinkingCountsTheSame() = assertEquals(3, barSteps(0.8f, 0.5f))

    @Test fun blocksLightOneEveryBlockMs() {
        val ms = PokiMotion.barBlockMs.toLong()
        assertEquals(0.1f, barFillAt(0f, 0.5f, 0), 1e-5f) // the first block at once
        assertEquals(0.1f, barFillAt(0f, 0.5f, ms - 1), 1e-5f)
        assertEquals(0.2f, barFillAt(0f, 0.5f, ms), 1e-5f)
        assertEquals(0.4f, barFillAt(0f, 0.5f, ms * 3), 1e-5f)
    }

    @Test fun itLandsExactlyOnTheTarget() {
        val ms = PokiMotion.barBlockMs.toLong()
        assertEquals(0.37f, barFillAt(0f, 0.37f, ms * 10))
        assertEquals(0.37f, barFillAt(0f, 0.37f, ms * 3)) // 4 blocks: the 4th lights at 3 × blockMs
        assertEquals(0.2f, barFillAt(0.9f, 0.2f, 10_000))
    }

    @Test fun aSmallSliderStepAnswersInTheSameFrame() = assertEquals(0.52f, barFillAt(0.5f, 0.52f, 0))

    @Test fun stepsAreEvenWhenShrinking() {
        val ms = PokiMotion.barBlockMs.toLong()
        assertEquals(0.7f, barFillAt(0.8f, 0.5f, 0), 1e-5f)
        assertEquals(0.6f, barFillAt(0.8f, 0.5f, ms), 1e-5f)
    }

    // Item 12: every bar fills through the one helper, which snaps under reduced motion and is saved against lazy-list recycling.
    @Test fun theBarsUseTheSharedFill() {
        val files = listOf(
            "core/designsystem/components/StatBar.kt", "core/designsystem/components/UsageBar.kt", "feature/dex/DetailUsage.kt",
        )
        assertEquals(emptyList<String>(), files.filterNot { "rememberBarFill(" in File("src/main/java/app/pokihelp/$it").readText() })
        val fill = File("src/main/java/app/pokihelp/core/designsystem/components/BarFill.kt").readText()
        assertTrue("rememberReducedMotion()" in fill && "rememberSaveable" in fill)
    }
}
