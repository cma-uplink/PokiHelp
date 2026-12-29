package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PokiMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkeletonFramesTest {
    /** The design's fade: full to 55% and back in one round of 1200 ms, never blinking faster than twice a second. */
    @Test fun blocksFadeInTwoStepsAndWrap() {
        assertEquals(listOf(1f, 0.775f, 0.55f, 0.775f, 1f), (0..4).map(::skeletonAlpha))
        assertEquals(1200, 4 * PokiMotion.skeletonFrameMs)
    }

    @Test fun aBlockNeverFadesAway() = assertTrue((0 until 4).all { skeletonAlpha(it) >= 0.55f })
}
