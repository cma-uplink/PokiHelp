package app.pokihelp.core.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing and sprite sizes that pro mode tightens (spec 5.10). Touch targets stay 48dp (the tile may be smaller; the hit area is not) and body text 14sp in both. */
data class DenseTokens(val cardPad: Dp, val cardPadNarrow: Dp, val cardGap: Dp, val headerGap: Dp, val rowMin: Dp,
                       val spriteRowMin: Dp, val listSprite: Dp, val chipTile: Dp, val iconTile: Dp, val emptyArt: Dp, val topBar: Dp,
                       val buttonTile: Dp, val segmentTrack: Dp)

/** = [Dense] today (the density pass tightened it after the spec's numbers were written). */
val StandardDense = DenseTokens(
    Dense.cardPad, Dense.cardPadNarrow, Dense.cardGap, Dense.headerGap, Dense.rowMin, Dense.spriteRowMin, Dense.listSprite,
    Dense.chipTile, Dense.iconTile, Dense.emptyArt, Dense.topBar, Dense.buttonTile, Dense.segmentTrack,
)
val ProDense = DenseTokens(8.dp, 8.dp, 4.dp, 4.dp, 48.dp, 48.dp, 32.dp, 28.dp, 36.dp, 40.dp, 48.dp, 36.dp, 36.dp)
val LocalProMode = staticCompositionLocalOf { false }
val LocalDenseTokens = staticCompositionLocalOf { StandardDense }
