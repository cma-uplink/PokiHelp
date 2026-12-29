package app.pokihelp.core.designsystem

import androidx.compose.animation.core.Easing
import kotlin.math.ceil

/** Motion values from the 14-bit handoff. Everything moves in whole steps; reduced motion swaps in a short cross-fade. */
object PokiMotion {
    /** Snaps to n discrete levels (1/n .. 1) so movement lands on whole steps. */
    fun stepEasing(n: Int): Easing = Easing { f ->
        if (f <= 0f) 0f else if (f >= 1f) 1f else ceil(f * n) / n
    }

    /** A pressed control comes up this long after the finger lifts; the switch knob slides for as long. */
    const val releaseMs = 80

    const val bobDp = 2
    const val bobFrameMs = 600
    const val bobLoopMs = 1200
    const val skeletonFrameMs = 300

    const val sharedElementMs = 200
    const val sharedElementSteps = 4

    const val backScaleFrom = 1f
    const val backScaleTo = 0.92f
    const val backScaleStep = 0.02f

    const val barBlockMs = 30
    const val progressFrameMs = 120

    /** Under reduced motion the indeterminate chunk still steps, one block every half second: no glide, but never looks frozen. */
    const val reducedProgressFrameMs = 500

    /** A step button held down: the first repeat after this long, then one every [repeatMs]. */
    const val repeatStartMs = 400L
    const val repeatMs = 80L

    const val tabFadeMs = 150
    const val sheetInMs = 200
    const val sheetOutMs = 200

    const val dissolveFrames = 4
    const val dissolveFrameMs = 40
    const val dissolveCellDp = 8
    const val blinkMs = 120
    const val blinkGapMinMs = 2500
    const val blinkGapMaxMs = 5000

    const val reducedCrossfadeMs = 100
}
