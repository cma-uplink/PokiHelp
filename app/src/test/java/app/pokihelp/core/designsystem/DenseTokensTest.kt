package app.pokihelp.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

class DenseTokensTest {
    @Test fun visibleTilesFitInsideTheTouchTarget() {
        for (d in listOf(Dense.chipTile, Dense.iconTile, Dense.searchHeight)) assertTrue("$d", d <= 48.dp)
    }

    @Test fun rowsKeepTheTouchTarget() {
        assertTrue(Dense.rowMin >= 48.dp)
        assertTrue(Dense.spriteRowMin >= Dense.listSprite + 8.dp)
    }

    @Test fun voxelIconsStayAboveGlyphSize() {
        assertTrue(Dense.voxel >= 24.dp)
        assertTrue(Dense.glyphButton < Dense.voxel)
    }
}
