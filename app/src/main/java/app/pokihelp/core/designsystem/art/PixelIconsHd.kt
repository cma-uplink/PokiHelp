package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 32x32 HD twins of [PixelIcons] (HD spec H2), under the same contract names. Callers keep passing [PixelIcons]; [HdTwins]
 * swaps a twin in where it draws at least as big (spec ruling 1). Utility twins are single colour (black, tinted at the call
 * site) with 3-art-px strokes; the twins of [PixelIcons.coloured] carry their ramp, lit from the top left, and a 1px ink outline.
 */
internal object PixelIconsHd {
    /** Every twin by contract name. Tasks 2-5 add one batch each. */
    val all: Map<String, ImageVector> by lazy { emptyMap() }
}
