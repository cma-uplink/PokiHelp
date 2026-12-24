package app.pokihelp.feature.dex

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.dexNumberCellWidth
import app.pokihelp.core.designsystem.components.RowSize
import app.pokihelp.core.domain.DexSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DexRowsTest {
    @Test fun speedSortNamesItsColumnSpe() {
        assertEquals("Spe", dexValueHead(DexSort.SPEED))
        for (s in DexSort.entries - DexSort.SPEED) assertEquals("BST", dexValueHead(s))
    }

    @Test fun rowsStillSpeakTheirValueLabel() {
        assertEquals("BST 525", dexValueSpoken(DexSort.BST, "525"))
        assertEquals("Speed 102", dexValueSpoken(DexSort.SPEED, "102"))
    }

    @Test fun headsPinOnceTheirRowLeavesTheTop() {
        assertFalse(dexHeadsPinned(0, 0, headsIndex = 1)) // controls on top
        assertFalse(dexHeadsPinned(0, 300, headsIndex = 1)) // controls half gone, heads still in the list
        assertFalse(dexHeadsPinned(1, 0, headsIndex = 1)) // heads exactly at the top
        assertTrue(dexHeadsPinned(1, 1, headsIndex = 1))
        assertTrue(dexHeadsPinned(7, 0, headsIndex = 1))
    }

    @Test fun theDexRowIs48WithA40Sprite() {
        assertEquals(48.dp, RowSize.Dex.height); assertEquals(40.dp, RowSize.Dex.sprite)
        assertEquals(listOf(RowSize.Row, RowSize.Sprite, RowSize.Dex), RowSize.entries.toList())
    }

    @Test fun theNumberCellHoldsFourDigitsAtLargeText() {
        val big = Density(2f, fontScale = 1.3f)
        assertEquals(34.dp, dexNumberCellWidth(40, big)) // narrow text keeps the 34dp floor
        val fourDigitsPx = 96 // about 44dp at 2x density
        assertTrue(dexNumberCellWidth(fourDigitsPx, big) >= (fourDigitsPx / 2f).dp)
    }
}
