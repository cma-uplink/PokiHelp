package app.pokihelp.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DenseTokensTest {
    @Test fun visibleTilesFitInsideTheTouchTarget() {
        for (d in listOf(Dense.chipTile, Dense.iconTile, Dense.searchHeight)) assertTrue("$d", d <= 48.dp)
    }

    @Test fun proKeepsCompactControls() {
        assertEquals(listOf(40.dp, 48.dp, 48.dp, 48.dp), with(StandardDense) { listOf(chipTile, iconTile, buttonTile, segmentTrack) })
        assertEquals(listOf(28.dp, 36.dp, 36.dp, 36.dp), with(ProDense) { listOf(chipTile, iconTile, buttonTile, segmentTrack) })
        assertEquals(listOf(40.dp, 48.dp, 48.dp, 40.dp, 48.dp), listOf(Dense.chipTile, Dense.iconTile, Dense.buttonTile, Dense.buttonCompact, Dense.segmentTrack))
    }

    @Test fun rowsKeepTheTouchTarget() {
        assertTrue(Dense.rowMin >= 48.dp)
        assertTrue(Dense.spriteRowMin >= Dense.listSprite + 8.dp)
    }

    @Test fun appIconSizesAreTheDesignSteps() {
        assertEquals(listOf(32.dp, 28.dp, 24.dp, 20.dp), listOf(AppIconSize.header, AppIconSize.menu, AppIconSize.tile, AppIconSize.button))
        assertTrue(AppIconSize.button > Dense.glyph)
    }

    @Test fun spacingIsOnTheGrid() { for (d in listOf(Spacing.xs, Spacing.sm, Spacing.md, Spacing.lg, Spacing.xl, Spacing.screen, Rhythm.block, Rhythm.section, Rhythm.header, Rhythm.item, Dense.cardPad, Dense.cardPadNarrow, Dense.cardGap, Dense.headerGap)) assertEquals("$d", 0f, d.value % 4f, 0f) }

    @Test fun proDenseIsOnTheGrid() { with(ProDense) { for (d in listOf(cardPad, cardPadNarrow, cardGap, headerGap)) assertEquals("$d", 0f, d.value % 4f, 0f) } }

    @Test fun threeSpriteSizes() { assertEquals(listOf(32.dp, 40.dp, 56.dp), listOf(Sprites.inline, Sprites.row, Sprites.hero)) }

    @Test fun rowHeights() { assertEquals(listOf(48.dp, 56.dp, 72.dp), listOf(Dense.rowMin, Dense.spriteRowMin, Dense.rowTall)) }
}
