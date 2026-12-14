package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Density
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RowPlacementTest {
    private val d = Density(1f)
    private val m = RowMeasure(widest = listOf(80, 60), numberPx = 20, trailingPx = 40, chipsPx = 100)

    @Test fun besideWhenRoomy() = assertFalse(rowPlacement(m, 500, d).below)
    @Test fun forcedBelowEvenWhenRoomy() = assertTrue(rowPlacement(m, 500, d, forceBelow = true).below)
    @Test fun noTrailingNeverForced() = assertFalse(rowPlacement(RowMeasure(listOf(80, 60), 20, 0, 100), 500, d, forceBelow = true).below)
}
